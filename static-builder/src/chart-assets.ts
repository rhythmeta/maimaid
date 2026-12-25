import { createHash, randomUUID } from "node:crypto";
import { mkdir, readFile, readdir, rename, rm, stat, writeFile } from "node:fs/promises";
import path from "node:path";
import { stripMp3MetadataFrame } from "./mp3-seekable.js";
import {
	extractSimaiHubArchive,
	parseSimaiHubCharts,
	parseSimaiHubDownloadUrl,
	simaiHubAssetUrl,
	simaiHubDownloadUrl,
	type SimaiHubChart,
} from "./simaihub-assets.js";

export const CHART_CATALOG_URL = "https://raw.githubusercontent.com/AdingApkgg/adx-dl/main/data/catalog/index.json";
export const CHART_ATTRIBUTION = "ADX 谱面资源 — https://adxdls.saop.cc (catalog metadata: CC BY 4.0)";
export const MAX_STATIC_ASSET_BYTES = 25 * 1024 * 1024;
export const MAX_STATIC_ASSET_FILES = 20_000;

/**
 * Bump when the published audio recipe changes. Cached assets are reused only when the stored
 * pipeline version matches, so a new recipe re-publishes every track exactly once.
 *
 * Version 2 removes the leading Xing/Info metadata frame from constant-bitrate MP3s so the
 * Android extractor seeks with its byte-accurate CBR path instead of the coarse table of
 * contents. See [stripMp3MetadataFrame].
 */
export const CHART_ASSET_PIPELINE_VERSION = 2;

const MAIDATA_HOST = "astrodx-charts-alice.saop.cc";
const AUDIO_HOST = "astrodx-charts.saop.cc";
const CONCURRENCY = 24;
const OUTPUT_DIRECTORY = path.resolve(process.cwd(), "../static-worker/public/chart-assets");
const CACHE_DIRECTORY = path.resolve(process.cwd(), "../static-worker/.chart-assets-cache");

type SourceAsset = {
	type: "maidata" | "audio";
	url: string;
	pathExtension: "txt" | "mp3";
	/**
	 * Advisory byte count from the ADX catalog. The catalog is generated before the final media
	 * upload sometimes lands, so this value can lag behind the CDN; see [reportDeclaredSizeDrift].
	 */
	expectedBytes: number | null;
	/** Present only when this asset is supplied by SimaiHub instead of the ADX catalog. */
	simaiHubId?: number;
};

type SourceEntry = {
	id: number;
	title: string;
	assets: SourceAsset[];
};

type RemoteMetadata = {
	etag: string | null;
	lastModified: string | null;
	contentLength: number | null;
};

type CachedAsset = RemoteMetadata & {
	sourceUrl: string;
	path: string;
	sha256: string;
	size: number;
	/** Published-file recipe that produced this entry. */
	pipeline?: number;
	/** True when the published audio is smaller than the source, i.e. its metadata frame was removed. */
	strippedAudio?: boolean;
};

/** Converts downloaded chart audio bytes into the published bytes. */
export type ChartAudioPreparer = (source: Buffer, sourceUrl: string) => Promise<Buffer>;

type CacheFile = { schemaVersion: 1; assets: Record<string, CachedAsset> };

export type PublishedAsset = {
	path: string;
	sourceUrl: string;
	size: number;
	sha256: string;
};

export type ChartAssetIndex = {
	schemaVersion: 1;
	generatedAt: string;
	source: {
		name: "ADX 谱面资源";
		catalogUrl: string;
		attribution: string;
		metadataLicense: "CC BY 4.0";
		mediaRights: "Original rights holders; redistributed under maimaid authorization.";
	};
	entries: Array<{
		id: number;
		title: string;
		files: Partial<Record<"maidata" | "audio", PublishedAsset>>;
	}>;
};

export type MirrorChartAssetsResult = {
	index: ChartAssetIndex;
	reused: number;
	downloaded: number;
	/** Assets republished from cache because the upstream host was unavailable. */
	stale: number;
	/** Assets served from the optional SimaiHub supplement instead of the ADX catalog. */
	supplemented: number;
	/** Newly catalogued chart IDs left out of the index because an asset was unavailable and uncached. */
	skipped: number[];
	changed: boolean;
};

/**
 * The upstream host could not serve the asset right now (network failure, 429, or 5xx), as
 * opposed to the asset being gone (404/410) or the served bytes failing validation. Only this
 * failure kind may fall back to the cached copy: an outage should not block publishing every
 * other asset, but a removed or corrupt asset must not be silently resurrected from cache.
 */
class UpstreamUnavailableError extends Error {}

const isUnavailableStatus = (status: number): boolean => status === 429 || status >= 500;

const isRecord = (value: unknown): value is Record<string, unknown> =>
	typeof value === "object" && value !== null && !Array.isArray(value);

const positiveBytes = (value: unknown): number | null =>
	typeof value === "number" && Number.isSafeInteger(value) && value > 0 ? value : null;

const remoteMetadata = (headers: Headers): RemoteMetadata => {
	const contentLengthHeader = headers.get("content-length");
	const parsedLength = contentLengthHeader === null ? undefined : Number(contentLengthHeader);
	return {
		etag: headers.get("etag"),
		lastModified: headers.get("last-modified"),
		contentLength: parsedLength !== undefined && Number.isSafeInteger(parsedLength) && parsedLength > 0 ? parsedLength : null,
	};
};

const hasUsefulValidator = (metadata: RemoteMetadata): boolean =>
	metadata.contentLength !== null && (metadata.etag !== null || metadata.lastModified !== null);

const sameMetadata = (left: RemoteMetadata, right: RemoteMetadata): boolean =>
	left.etag === right.etag && left.lastModified === right.lastModified && left.contentLength === right.contentLength;

const compatibleMetadata = (expected: RemoteMetadata, observed: RemoteMetadata): boolean =>
	(expected.etag === null || observed.etag === null || expected.etag === observed.etag) &&
	(expected.lastModified === null || observed.lastModified === null || expected.lastModified === observed.lastModified) &&
	(expected.contentLength === null || observed.contentLength === null || expected.contentLength === observed.contentLength);

const assetKey = (id: number, type: SourceAsset["type"]): string => `${id}:${type}`;

/**
 * The catalog's `file_bytes` is generated ahead of the final media upload, so it can lag behind
 * what the CDN serves. Only the sizes the CDN reports itself can prove a transfer went wrong, so a
 * declared-size mismatch is reported and the served bytes are published.
 */
const reportDeclaredSizeDrift = (asset: SourceAsset, servedBytes: number | null): void => {
	if (asset.expectedBytes === null || servedBytes === null || asset.expectedBytes === servedBytes) return;
	console.warn(
		`[chart-assets] catalog size drift for ${asset.url}: declared ${asset.expectedBytes}, served ${servedBytes}; publishing the served bytes`,
	);
};

const trustedAssetURL = (rawUrl: unknown, type: SourceAsset["type"]): URL => {
	if (typeof rawUrl !== "string" || !rawUrl.trim()) throw new TypeError(`Chart ${type} URL is empty`);
	const url = new URL(rawUrl);
	const expectedHost = type === "maidata" ? MAIDATA_HOST : AUDIO_HOST;
	const expectedExtension = type === "maidata" ? ".txt" : ".mp3";
	if (
		url.protocol !== "https:" ||
		url.hostname !== expectedHost ||
		url.username ||
		url.password ||
		url.search ||
		url.hash ||
		!url.pathname.toLowerCase().endsWith(expectedExtension) ||
		url.pathname.split("/").some((part) => part === "." || part === "..")
	) {
		throw new TypeError(`Unexpected ${type} URL: ${rawUrl}`);
	}
	return url;
};

export const parseChartCatalog = (raw: unknown): SourceEntry[] => {
	if (!isRecord(raw) || !Array.isArray(raw.entries)) throw new TypeError("ADX catalog must contain an entries array");
	if (raw.entries.length === 0) throw new TypeError("ADX catalog must not be empty");
	const seenIds = new Set<number>();
	const entries: SourceEntry[] = [];
	for (const [index, value] of raw.entries.entries()) {
		if (!isRecord(value)) throw new TypeError(`ADX catalog entry ${index} must be an object`);
		const rawId = typeof value.slug === "string" ? value.slug : "";
		if (!/^\d+$/u.test(rawId)) throw new TypeError(`ADX catalog entry ${index} has an invalid numeric slug`);
		const id = Number(rawId);
		if (!Number.isSafeInteger(id) || id <= 0) throw new TypeError(`ADX catalog entry ${index} has an invalid numeric slug`);
		const versionId = value.versionid;
		if (!Number.isSafeInteger(versionId) || Number(versionId) < 0) {
			throw new TypeError(`ADX catalog entry ${index} has an invalid versionid`);
		}
		if (seenIds.has(id)) throw new Error(`Duplicate chart ID ${id}`);
		seenIds.add(id);
		const title = typeof value.title === "string" && value.title.trim() ? value.title.trim() : String(id);
		const files = isRecord(value.files) ? value.files : {};
		const declaredSizes = isRecord(value.file_bytes) ? value.file_bytes : {};
		const assets: SourceAsset[] = [];
		for (const type of ["maidata", "audio"] as const) {
			const rawUrl = files[type];
			if (typeof rawUrl !== "string" || !rawUrl.trim()) continue;
			const url = trustedAssetURL(rawUrl, type);
			const segments = url.pathname.split("/").filter(Boolean);
			const expectedFile = type === "maidata" ? "maidata.txt" : "track.mp3";
			if (segments.length !== 3 || segments[0] !== String(versionId) || segments[1] !== rawId || segments[2] !== expectedFile) {
				throw new TypeError(`Unexpected ${type} path for chart ${id}: ${rawUrl}`);
			}
			assets.push({
				type,
				url: url.href,
				pathExtension: type === "maidata" ? "txt" : "mp3",
				expectedBytes: positiveBytes(declaredSizes[type]),
			});
		}
		if (assets.length !== 2) throw new TypeError(`ADX catalog entry ${id} must provide both maidata and audio assets`);
		entries.push({ id, title, assets });
	}
	return entries.sort((left, right) => left.id - right.id);
};

const readCache = async (cachePath: string): Promise<CacheFile> => {
	try {
		const value: unknown = JSON.parse(await readFile(cachePath, "utf8"));
		if (!isRecord(value) || value.schemaVersion !== 1 || !isRecord(value.assets)) return { schemaVersion: 1, assets: {} };
		return { schemaVersion: 1, assets: value.assets as Record<string, CachedAsset> };
	} catch {
		return { schemaVersion: 1, assets: {} };
	}
};

const writeJSONAtomically = async (filePath: string, value: unknown): Promise<void> => {
	await mkdir(path.dirname(filePath), { recursive: true });
	const temporaryPath = `${filePath}.${process.pid}.${randomUUID()}.tmp`;
	try {
		await writeFile(temporaryPath, `${JSON.stringify(value, null, 2)}\n`, "utf8");
		await rename(temporaryPath, filePath);
	} catch (error) {
		await rm(temporaryPath, { force: true });
		throw error;
	}
};

const retry = async <T>(operation: () => Promise<T>, attempts = 3): Promise<T> => {
	let lastError: unknown;
	for (let attempt = 1; attempt <= attempts; attempt++) {
		try {
			return await operation();
		} catch (error) {
			lastError = error;
			if (attempt < attempts) await new Promise((resolve) => setTimeout(resolve, attempt * 500));
		}
	}
	throw lastError;
};

const hashFile = async (filePath: string): Promise<{ sha256: string; size: number }> => {
	const bytes = await readFile(filePath);
	return { sha256: createHash("sha256").update(bytes).digest("hex"), size: bytes.byteLength };
};

/** Drops the Xing/Info frame when the track is CBR; leaves anything else byte-identical. */
export const makeSeekableMp3: ChartAudioPreparer = async (source) => {
	const result = stripMp3MetadataFrame(source);
	if (result.status === "stripped") return result.bytes;
	if (result.reason === "not-cbr") {
		console.warn("[chart-assets] audio is not constant bitrate; keeping its Xing/Info frame");
	}
	return source;
};

const isValidCacheEntry = (value: unknown): value is CachedAsset => {
	if (!isRecord(value)) return false;
	return (
		typeof value.sourceUrl === "string" &&
		typeof value.path === "string" &&
		value.pipeline === CHART_ASSET_PIPELINE_VERSION &&
		/^chart-assets\/files\/[0-9a-f]{64}\.(txt|mp3)$/u.test(value.path) &&
		typeof value.sha256 === "string" &&
		/^[0-9a-f]{64}$/u.test(value.sha256) &&
		positiveBytes(value.size) !== null &&
		(typeof value.etag === "string" || value.etag === null) &&
		(typeof value.lastModified === "string" || value.lastModified === null) &&
		(value.contentLength === null || positiveBytes(value.contentLength) !== null)
	);
};

const cachedFilePath = (publicDirectory: string, value: CachedAsset): string =>
	path.join(path.dirname(publicDirectory), value.path);

const probeRemote = async (url: string, fetcher: typeof fetch): Promise<RemoteMetadata | null> => {
	let response: Response;
	try {
		response = await retry(() => fetcher(url, { method: "HEAD", signal: AbortSignal.timeout(60_000) }));
	} catch (error) {
		throw new UpstreamUnavailableError(`Failed to probe ${url}: ${error instanceof Error ? error.message : String(error)}`);
	}
	if (response.status === 404 || response.status === 410) throw new Error(`Upstream asset is missing: ${url}`);
	// A 429/5xx HEAD says nothing about the asset itself; return no metadata so the download is
	// still attempted, and let its outcome decide between fresh bytes and the cached copy.
	if (!response.ok) return null;
	return remoteMetadata(response.headers);
};

const verifyCachedFile = async (publicDirectory: string, value: CachedAsset): Promise<boolean> => {
	try {
		const filePath = cachedFilePath(publicDirectory, value);
		const metadata = await stat(filePath);
		if (!metadata.isFile() || metadata.size !== value.size) return false;
		const actual = await hashFile(filePath);
		return actual.size === value.size && actual.sha256 === value.sha256;
	} catch {
		return false;
	}
};

const mapConcurrent = async <T>(items: T[], limit: number, operation: (item: T) => Promise<void>): Promise<void> => {
	let cursor = 0;
	const worker = async () => {
		while (true) {
			const index = cursor++;
			if (index >= items.length) return;
			await operation(items[index] as T);
		}
	};
	await Promise.all(Array.from({ length: Math.min(limit, items.length) }, worker));
};

export type MirrorChartAssetsOptions = {
	catalogUrl?: string;
	catalogPath?: string;
	/** Optional SimaiHub origin, e.g. https://simaihub.dev. Supplementing is disabled when omitted. */
	simaiHubApiUrl?: string;
	publicDirectory?: string;
	cacheDirectory?: string;
	fetcher?: typeof fetch;
	concurrency?: number;
	/** Prepares downloaded audio before it is published. Defaults to [makeSeekableMp3]. */
	prepareAudio?: ChartAudioPreparer;
	/** Per-file limit of the static asset host. Defaults to [MAX_STATIC_ASSET_BYTES]. */
	maxAssetBytes?: number;
};

export const mirrorChartAssets = async (options: MirrorChartAssetsOptions = {}): Promise<MirrorChartAssetsResult> => {
	const catalogUrl = options.catalogUrl ?? CHART_CATALOG_URL;
	const outputDirectory = options.publicDirectory ?? OUTPUT_DIRECTORY;
	const cacheDirectory = options.cacheDirectory ?? CACHE_DIRECTORY;
	const fetcher = options.fetcher ?? fetch;
	const prepareAudio = options.prepareAudio ?? makeSeekableMp3;
	const maxAssetBytes = options.maxAssetBytes ?? MAX_STATIC_ASSET_BYTES;
	const concurrency =
		options.concurrency !== undefined && Number.isSafeInteger(options.concurrency) && options.concurrency > 0
			? options.concurrency
			: CONCURRENCY;
	const loadCatalog = async () => {
		if (options.catalogPath) return JSON.parse(await readFile(options.catalogPath, "utf8"));
		const response = await retry(() => fetcher(catalogUrl, { headers: { Accept: "application/json" } }));
		if (!response.ok) throw new Error(`Failed to fetch ADX catalog: HTTP ${response.status}`);
		return response.json();
	};
	const entries = parseChartCatalog(await loadCatalog());
	const simaiHubBaseUrl = options.simaiHubApiUrl?.trim().replace(/\/+$/u, "") || null;
	let simaiHubCharts = new Map<number, SimaiHubChart>();
	if (simaiHubBaseUrl) {
		try {
			const response = await retry(
				() =>
					fetcher(`${simaiHubBaseUrl}/api/charts`, {
						headers: { Accept: "application/json" },
						signal: AbortSignal.timeout(30_000),
					}),
				2,
			);
			if (!response.ok) throw new Error(`HTTP ${response.status}`);
			const rows = parseSimaiHubCharts(await response.json());
			simaiHubCharts = new Map(rows.map((chart) => [chart.id, chart]));
		} catch (error) {
			console.warn(
				`[chart-assets] SimaiHub chart list unavailable; preview supplement disabled: ${error instanceof Error ? error.message : String(error)}`,
			);
		}
	}
	const simaiHubAsset = (id: number, type: SourceAsset["type"]): SourceAsset => {
		if (!simaiHubBaseUrl) throw new Error("SimaiHub API URL is not configured");
		return {
			type,
			url: simaiHubAssetUrl(simaiHubBaseUrl, id, type),
			pathExtension: type === "maidata" ? "txt" : "mp3",
			expectedBytes: null,
			simaiHubId: id,
		};
	};
	if (simaiHubBaseUrl) {
		const adxIds = new Set(entries.map((entry) => entry.id));
		for (const chart of simaiHubCharts.values()) {
			if (!chart.hasBase || adxIds.has(chart.id)) continue;
			entries.push({
				id: chart.id,
				title: chart.title,
				assets: [simaiHubAsset(chart.id, "maidata"), simaiHubAsset(chart.id, "audio")],
			});
		}
		entries.sort((left, right) => left.id - right.id);
	}
	const cachePath = path.join(cacheDirectory, "source-cache.json");
	const oldCache = await readCache(cachePath);
	const nextCache: CacheFile = { schemaVersion: 1, assets: {} };
	const expectedCacheKeys = new Set<string>();
	const indexEntries = new Map<number, ChartAssetIndex["entries"][number]>();
	for (const entry of entries) indexEntries.set(entry.id, { id: entry.id, title: entry.title, files: {} });
	const tasks = entries.flatMap((entry) => entry.assets.map((asset) => ({ entry, asset })));
	let reused = 0;
	let downloaded = 0;
	let stale = 0;
	let supplemented = 0;
	let audioSeekable = 0;
	let audioUnchanged = 0;
	const failures: string[] = [];
	const skippedIds = new Set<number>();
	// Charts the previous run already published. A chart outside this set is newly catalogued, so
	// an unavailable, uncached asset means its media has not landed yet rather than data loss.
	const knownIds = new Set(
		Object.keys(oldCache.assets)
			.map((key) => Number(key.split(":")[0]))
			.filter((id) => Number.isSafeInteger(id)),
	);
	const simaiHubDownloadUrls = new Map<number, Promise<string>>();
	const simaiHubProbes = new Map<number, Promise<RemoteMetadata | null>>();
	const simaiHubArchives = new Map<number, Promise<{ maidata: Buffer; audio: Buffer; responseMetadata: RemoteMetadata }>>();

	const resolveSimaiHubArchive = (id: number): Promise<string> => {
		let pending = simaiHubDownloadUrls.get(id);
		if (!pending) {
			pending = (async () => {
				if (!simaiHubBaseUrl) throw new Error("SimaiHub API URL is not configured");
				let response: Response;
				try {
					response = await retry(() =>
						fetcher(simaiHubDownloadUrl(simaiHubBaseUrl, id), {
							method: "POST",
							headers: { Accept: "application/json", "Content-Type": "application/json" },
							body: JSON.stringify({ pv: false }),
							signal: AbortSignal.timeout(30_000),
						}),
					);
				} catch (error) {
					throw new UpstreamUnavailableError(
						`Failed to resolve SimaiHub archive for chart ${id}: ${error instanceof Error ? error.message : String(error)}`,
					);
				}
				if (!response.ok) {
					const message = `Failed to resolve SimaiHub archive for chart ${id}: HTTP ${response.status}`;
					throw isUnavailableStatus(response.status) ? new UpstreamUnavailableError(message) : new Error(message);
				}
				try {
					return parseSimaiHubDownloadUrl(await response.json());
				} catch (error) {
					if (error instanceof UpstreamUnavailableError) throw error;
					throw new Error(
						`Invalid SimaiHub download response for chart ${id}: ${error instanceof Error ? error.message : String(error)}`,
					);
				}
			})();
			simaiHubDownloadUrls.set(id, pending);
		}
		return pending;
	};
	const probeSimaiHubArchive = (id: number): Promise<RemoteMetadata | null> => {
		let pending = simaiHubProbes.get(id);
		if (!pending) {
			pending = resolveSimaiHubArchive(id).then((url) => probeRemote(url, fetcher));
			simaiHubProbes.set(id, pending);
		}
		return pending;
	};
	const fetchSimaiHubArchive = (id: number): Promise<{ maidata: Buffer; audio: Buffer; responseMetadata: RemoteMetadata }> => {
		let pending = simaiHubArchives.get(id);
		if (!pending) {
			pending = (async () => {
				const url = await resolveSimaiHubArchive(id);
				const remote = await probeSimaiHubArchive(id);
				const fetched = await fetchBytes(url, fetcher);
				validateServedBytes(url, fetched.bytes, remote, fetched.responseMetadata);
				const files = extractSimaiHubArchive(fetched.bytes, maxAssetBytes);
				return { ...files, responseMetadata: fetched.responseMetadata };
			})();
			simaiHubArchives.set(id, pending);
		}
		return pending;
	};

	const publishCached = (entry: SourceEntry, asset: SourceAsset, key: string, cached: CachedAsset): void => {
		nextCache.assets[key] = cached;
		indexEntries.get(entry.id)!.files[asset.type] = {
			path: `/${cached.path}`,
			sourceUrl: asset.url,
			size: cached.size,
			sha256: cached.sha256,
		};
	};

	const syncAsset = async (entry: SourceEntry, asset: SourceAsset): Promise<void> => {
		const key = assetKey(entry.id, asset.type);
		expectedCacheKeys.add(key);
		const oldValue = oldCache.assets[key];
		try {
			const remote =
				asset.simaiHubId === undefined ? await probeRemote(asset.url, fetcher) : await probeSimaiHubArchive(asset.simaiHubId);
			if (
				remote &&
				hasUsefulValidator(remote) &&
				isValidCacheEntry(oldValue) &&
				oldValue.sourceUrl === asset.url &&
				sameMetadata(oldValue, remote) &&
				oldValue.contentLength === remote.contentLength &&
				(await verifyCachedFile(outputDirectory, oldValue))
			) {
				publishCached(entry, asset, key, oldValue);
				if (asset.simaiHubId === undefined) reportDeclaredSizeDrift(asset, remote.contentLength);
				reused += 1;
				return;
			}
			const fetched =
				asset.simaiHubId === undefined
					? await fetchBytes(asset.url, fetcher).then((result) => {
							validateServedBytes(asset.url, result.bytes, remote, result.responseMetadata);
							return result;
						})
					: await fetchSimaiHubArchive(asset.simaiHubId).then((archive) => ({
							bytes: asset.type === "maidata" ? archive.maidata : archive.audio,
							responseMetadata: archive.responseMetadata,
						}));
			const value = await publishAsset(
				asset,
				remote,
				outputDirectory,
				fetched.bytes,
				fetched.responseMetadata,
				prepareAudio,
				maxAssetBytes,
			);
			nextCache.assets[key] = value;
			indexEntries.get(entry.id)!.files[asset.type] = {
				path: `/${value.path}`,
				sourceUrl: asset.url,
				size: value.size,
				sha256: value.sha256,
			};
			downloaded += 1;
			if (asset.type === "audio") {
				if (value.strippedAudio) audioSeekable += 1;
				else audioUnchanged += 1;
			}
		} catch (error) {
			// Stale-while-error: an unavailable upstream host republishes the last verified copy
			// instead of failing the whole bundle. Assets without a valid cached copy, assets the
			// upstream reports as gone, and bytes that fail validation still fail the run.
			if (
				error instanceof UpstreamUnavailableError &&
				isValidCacheEntry(oldValue) &&
				oldValue.sourceUrl === asset.url &&
				(await verifyCachedFile(outputDirectory, oldValue))
			) {
				publishCached(entry, asset, key, oldValue);
				stale += 1;
				console.warn(`[chart-assets] ${error.message}; republishing cached asset`);
				return;
			}
			throw error;
		}
	};

	await mapConcurrent(tasks, Math.max(1, concurrency), async ({ entry, asset }) => {
		let primaryError: unknown;
		try {
			await syncAsset(entry, asset);
			if (asset.simaiHubId !== undefined) supplemented += 1;
			return;
		} catch (error) {
			primaryError = error;
		}

		const simaiHubChart = simaiHubCharts.get(entry.id);
		if (asset.simaiHubId === undefined && simaiHubBaseUrl && simaiHubChart?.hasBase) {
			try {
				await syncAsset(entry, simaiHubAsset(entry.id, asset.type));
				supplemented += 1;
				console.log(`[chart-assets] supplemented chart ${entry.id} ${asset.type} from SimaiHub`);
				return;
			} catch (fallbackError) {
				console.warn(
					`[chart-assets] SimaiHub fallback failed for chart ${entry.id} ${asset.type}: ${fallbackError instanceof Error ? fallbackError.message : String(fallbackError)}`,
				);
			}
		}

		if (primaryError instanceof UpstreamUnavailableError && !knownIds.has(entry.id)) {
			skippedIds.add(entry.id);
			console.warn(`[chart-assets] ${primaryError.message}; skipping new chart ${entry.id} for this run`);
			return;
		}
		failures.push(`${asset.url}: ${primaryError instanceof Error ? primaryError.message : String(primaryError)}`);
	});

	if (failures.length > 0) {
		throw new Error(
			`Failed to mirror ${failures.length} chart asset(s):\n${failures.slice(0, 10).join("\n")}${failures.length > 10 ? `\n... and ${failures.length - 10} more` : ""}`,
		);
	}

	const skipped = [...skippedIds].sort((left, right) => left - right);
	for (const id of skipped) {
		indexEntries.delete(id);
		// A sibling asset may have downloaded before the other one failed; drop it from the cache
		// too so the entry is retried whole next run and its file is pruned below.
		delete nextCache.assets[assetKey(id, "maidata")];
		delete nextCache.assets[assetKey(id, "audio")];
	}
	if (indexEntries.size === 0) {
		throw new Error("Refusing to publish an empty chart asset index: every catalogued chart was skipped");
	}
	if (skipped.length > 0) {
		console.warn(`[chart-assets] skipped ${skipped.length} new chart(s) with unavailable assets: ${skipped.join(", ")}`);
	}

	const index: ChartAssetIndex = {
		schemaVersion: 1,
		generatedAt: new Date().toISOString(),
		source: {
			name: "ADX 谱面资源",
			catalogUrl,
			attribution: supplemented > 0 ? CHART_ATTRIBUTION + " | SimaiHub — https://simaihub.dev" : CHART_ATTRIBUTION,
			metadataLicense: "CC BY 4.0",
			mediaRights: "Original rights holders; redistributed under maimaid authorization.",
		},
		entries: [...indexEntries.values()],
	};
	await mkdir(outputDirectory, { recursive: true });
	const removedCacheEntries = Object.keys(oldCache.assets).filter((key) => !expectedCacheKeys.has(key)).length;
	await writeJSONAtomically(cachePath, nextCache);
	await writeJSONAtomically(path.join(outputDirectory, "index.json"), index);
	await pruneUnusedAssets(outputDirectory, new Set(Object.values(nextCache.assets).map((value) => value.path)));
	console.log(
		`[chart-assets] ${reused} reused, ${downloaded} downloaded, ${stale} stale from cache, ` +
			`${supplemented} supplemented from SimaiHub, ${skipped.length} new chart(s) skipped, ${tasks.length} total`,
	);
	if (downloaded > 0) {
		console.log(
			`[chart-assets] audio rebuilt this run: ${audioSeekable} without a Xing/Info frame, ` +
				`${audioUnchanged} byte-identical`,
		);
	}
	return { index, reused, downloaded, stale, supplemented, skipped, changed: downloaded > 0 || removedCacheEntries > 0 };
};

const fetchBytes = async (url: string, fetcher: typeof fetch) => {
	let response: Response;
	try {
		response = await retry(() => fetcher(url, { signal: AbortSignal.timeout(180_000) }));
	} catch (error) {
		throw new UpstreamUnavailableError(`Failed to download ${url}: ${error instanceof Error ? error.message : String(error)}`);
	}
	if (!response.ok) {
		const message = `Failed to download ${url}: HTTP ${response.status}`;
		throw isUnavailableStatus(response.status) ? new UpstreamUnavailableError(message) : new Error(message);
	}
	const responseMetadata = remoteMetadata(response.headers);
	let bytes: Buffer;
	try {
		bytes = Buffer.from(await response.arrayBuffer());
	} catch (error) {
		throw new UpstreamUnavailableError(`Failed to download ${url}: ${error instanceof Error ? error.message : String(error)}`);
	}
	return { bytes, responseMetadata };
};

const validateServedBytes = (
	url: string,
	bytes: Buffer,
	remote: RemoteMetadata | null,
	responseMetadata: RemoteMetadata,
): void => {
	// Only the sizes the CDN reports for this transfer can prove it was truncated; the catalog's
	// declared size is advisory and reported separately below.
	const servedLengths = [remote?.contentLength, responseMetadata.contentLength].filter(
		(value): value is number => value !== null,
	);
	if (servedLengths.some((value) => value !== bytes.byteLength)) {
		throw new Error(
			`Chart asset byte count mismatch for ${url}: downloaded ${bytes.byteLength}, expected ${servedLengths.join(" / ")}`,
		);
	}
	if (remote && hasUsefulValidator(remote) && !compatibleMetadata(remote, responseMetadata)) {
		throw new Error(`Chart asset changed between HEAD and GET: ${url}`);
	}
};

const publishAsset = async (
	asset: SourceAsset,
	remote: RemoteMetadata | null,
	outputDirectory: string,
	bytes: Buffer,
	responseMetadata: RemoteMetadata,
	prepareAudio: ChartAudioPreparer,
	maxAssetBytes: number,
): Promise<CachedAsset> => {
	if (bytes.byteLength === 0) throw new Error(`Empty chart asset: ${asset.url}`);
	if (bytes.byteLength > maxAssetBytes) throw new Error(`Chart asset exceeds Workers limit: ${asset.url}`);
	reportDeclaredSizeDrift(asset, bytes.byteLength);
	let published: Buffer<ArrayBufferLike> = bytes;
	if (asset.type === "audio") {
		published = await prepareAudio(bytes, asset.url);
		if (published.byteLength === 0) throw new Error(`Empty prepared chart audio: ${asset.url}`);
		if (published.byteLength > maxAssetBytes) {
			throw new Error(`Prepared chart audio exceeds Workers limit: ${asset.url}`);
		}
	}
	const sha256 = createHash("sha256").update(published).digest("hex");
	const relativePath = `chart-assets/files/${sha256}.${asset.pathExtension}`;
	const destination = path.join(path.dirname(outputDirectory), relativePath);
	await mkdir(path.dirname(destination), { recursive: true });
	const temporaryPath = `${destination}.${process.pid}.${randomUUID()}.tmp`;
	try {
		await writeFile(temporaryPath, published);
		await rename(temporaryPath, destination);
	} catch (error) {
		await rm(temporaryPath, { force: true });
		throw error;
	}
	return {
		sourceUrl: asset.url,
		etag: responseMetadata.etag ?? remote?.etag ?? null,
		lastModified: responseMetadata.lastModified ?? remote?.lastModified ?? null,
		contentLength:
			responseMetadata.contentLength ?? remote?.contentLength ?? (asset.simaiHubId === undefined ? bytes.byteLength : null),
		path: relativePath,
		sha256,
		size: published.byteLength,
		pipeline: CHART_ASSET_PIPELINE_VERSION,
		strippedAudio: published.byteLength !== bytes.byteLength,
	};
};

const pruneUnusedAssets = async (outputDirectory: string, activePaths: Set<string>): Promise<void> => {
	const filesDirectory = path.join(outputDirectory, "files");
	let names: string[];
	try {
		names = await readdir(filesDirectory);
	} catch {
		return;
	}
	await Promise.all(
		names
			.filter((name) => !activePaths.has(`chart-assets/files/${name}`))
			.map((name) => rm(path.join(filesDirectory, name), { force: true })),
	);
};

export type VerifyChartAssetsOptions = { publicDirectory?: string; maxFiles?: number };

export const verifyChartAssets = async (options: VerifyChartAssetsOptions = {}): Promise<void> => {
	const outputDirectory = options.publicDirectory ?? OUTPUT_DIRECTORY;
	const maxFiles = options.maxFiles ?? MAX_STATIC_ASSET_FILES;
	const indexPath = path.join(outputDirectory, "index.json");
	const index = JSON.parse(await readFile(indexPath, "utf8")) as ChartAssetIndex;
	if (index.schemaVersion !== 1 || !Array.isArray(index.entries)) throw new Error("Invalid chart asset index");
	const referenced = new Set<string>();
	const chartIds = new Set<number>();
	await mapConcurrent(index.entries, 6, async (entry) => {
		if (!Number.isSafeInteger(entry.id) || entry.id <= 0) throw new Error(`Invalid chart ID in index: ${entry.id}`);
		if (chartIds.has(entry.id)) throw new Error(`Duplicate chart ID in index: ${entry.id}`);
		chartIds.add(entry.id);
		if (!entry.files.maidata || !entry.files.audio) throw new Error(`Chart ${entry.id} is missing maidata or audio`);
		for (const asset of Object.values(entry.files)) {
			if (!asset) continue;
			const relativePath = asset.path.replace(/^\//u, "");
			if (!/^chart-assets\/files\/[0-9a-f]{64}\.(txt|mp3)$/u.test(relativePath)) {
				throw new Error(`Invalid chart asset path: ${asset.path}`);
			}
			if (!/^[0-9a-f]{64}$/u.test(asset.sha256)) throw new Error(`Invalid SHA-256 for ${asset.path}`);
			const filePath = path.join(path.dirname(outputDirectory), relativePath);
			const metadata = await stat(filePath);
			if (!metadata.isFile() || metadata.size !== asset.size || metadata.size > MAX_STATIC_ASSET_BYTES) {
				throw new Error(`Invalid chart asset size: ${asset.path}`);
			}
			const actual = await hashFile(filePath);
			if (actual.sha256 !== asset.sha256 || path.basename(relativePath).split(".")[0] !== actual.sha256) {
				throw new Error(`Invalid chart asset hash: ${asset.path}`);
			}
			referenced.add(relativePath);
		}
	});
	const allFiles = await listFiles(path.dirname(outputDirectory));
	if (allFiles.length > maxFiles)
		throw new Error(`Workers static asset file count ${allFiles.length} exceeds limit ${maxFiles}`);
	console.log(`[chart-assets] verified ${referenced.size} referenced files; Worker tree has ${allFiles.length} files`);
};

const listFiles = async (directory: string): Promise<string[]> => {
	const entries = await readdir(directory, { withFileTypes: true });
	const nested = await Promise.all(
		entries.map(async (entry) => {
			const fullPath = path.join(directory, entry.name);
			if (entry.isDirectory()) return listFiles(fullPath);
			return entry.isFile() ? [fullPath] : [];
		}),
	);
	return nested.flat();
};
