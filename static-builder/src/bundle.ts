import { mergeSimaiHub } from "./simaihub.js";
import { readFile } from "node:fs/promises";
import { createHash } from "node:crypto";
import { parse as parseYaml } from "yaml";
import { AppError } from "./errors.js";
import { lxnsSongIdToLocal, difficultyByLevelIndex, metadataForInternalLevel, normalizeChartType } from "./compat.js";
import { mergeChartStatsPayloads } from "./chart-fit.js";
import { mergeArcadeSongsCatalog } from "./catalog-supplement.js";

/**
 * Pure half of the static bundle build: fetch upstream sources, normalize them,
 * and hash the result. Nothing here touches the database.
 *
 * Assembling a bundle parses and re-serializes ~15 MB of JSON several times over,
 * which is the heaviest thing the API process ever did. A second implementation
 * for CI would be free to drift, and a drifting md5 means every client
 * re-downloads a bundle whose contents did not change.
 */

export type FetchedStaticSource = {
	url: string;
	contentType: string | null;
	content: unknown;
};

export type StaticSourceTarget = {
	category: string;
	activeUrl: string;
	fallbackUrls: string[];
};

export type StaticBundleArtifact = {
	version: string;
	md5: string;
	createdAt: string;
	payload: Record<string, unknown>;
	sourceMeta: Record<string, unknown>;
};

const STATIC_BUNDLE_MD5_PATTERN = /^[0-9a-f]{32}$/u;
const STATIC_BUNDLE_VERSION_PATTERN = /^bundle-\d+$/u;

export const assertStaticBundleMd5 = (md5: string) => {
	if (!STATIC_BUNDLE_MD5_PATTERN.test(md5)) {
		throw new AppError(400, "static_bundle_invalid_md5", "Bundle md5 must be 32 lowercase hex characters.");
	}
};

export const assertStaticBundleVersion = (version: string) => {
	if (!STATIC_BUNDLE_VERSION_PATTERN.test(version)) {
		throw new AppError(400, "static_bundle_invalid_version", "Bundle version has an invalid format.");
	}
};

export const createStaticBundleArtifact = (
	version: string,
	md5: string,
	createdAt: Date,
	payload: Record<string, unknown>,
	sourceMeta: Record<string, unknown>,
): StaticBundleArtifact => {
	assertStaticBundleVersion(version);
	assertStaticBundleMd5(md5);
	return {
		version,
		md5,
		createdAt: createdAt.toISOString(),
		payload,
		sourceMeta,
	};
};

export const parseStaticBundleArtifact = (raw: string, expected: { version: string; md5: string }): StaticBundleArtifact => {
	let decoded: unknown;
	try {
		decoded = JSON.parse(raw);
	} catch {
		throw new AppError(400, "static_bundle_artifact_invalid", "Static bundle artifact is not valid JSON.");
	}

	const record = toRecord(decoded);
	const version = typeof record?.version === "string" ? record.version : "";
	const md5 = typeof record?.md5 === "string" ? record.md5 : "";
	const createdAt = typeof record?.createdAt === "string" ? record.createdAt : "";
	const payload = toRecord(record?.payload);
	const sourceMeta = toRecord(record?.sourceMeta);
	assertStaticBundleVersion(version);
	assertStaticBundleMd5(md5);
	if (version !== expected.version || md5 !== expected.md5) {
		throw new AppError(
			400,
			"static_bundle_artifact_mismatch",
			"Static bundle artifact metadata does not match the publish request.",
		);
	}
	if (!Number.isFinite(Date.parse(createdAt)) || !payload || !sourceMeta) {
		throw new AppError(400, "static_bundle_artifact_invalid", "Static bundle artifact is missing required fields.");
	}
	return { version, md5, createdAt, payload, sourceMeta };
};

export type DanSection = {
	title?: string;
	description?: string;
	sheets: string[];
	sheetDescriptions?: string[];
};

export type DanCategory = {
	title: string;
	id: string;
	sections: DanSection[];
};

export const toRecord = (value: unknown): Record<string, unknown> | null =>
	typeof value === "object" && value !== null ? (value as Record<string, unknown>) : null;

/** `df_chart_fit` is the historical name for `chart_fit`. */
export const normalizeSourceCategory = (category: string) => (category === "df_chart_fit" ? "chart_fit" : category);

type CatalogVersionRecord = {
	version: string;
	releaseDate: number;
};

const releaseDateMillis = (value: unknown): number | null => {
	if (typeof value !== "string" || !value.trim()) {
		return null;
	}
	const millis = Date.parse(value);
	return Number.isFinite(millis) ? millis : null;
};

const levelValueForDisplayLevel = (value: unknown): number | null => {
	if (typeof value !== "string") {
		return null;
	}
	const match = value.trim().match(/^(\d+)(\+)?/u);
	if (!match) {
		return null;
	}
	const base = Number(match[1]);
	return Number.isFinite(base) ? base + (match[2] ? 0.6 : 0) : null;
};

const dxDataProviderSongId = (internalId: unknown, chartType: unknown): number | null => {
	const numericId = Number(internalId);
	if (!Number.isSafeInteger(numericId) || numericId <= 0) {
		return null;
	}
	if (normalizeChartType(typeof chartType === "string" ? chartType : undefined) === "dx" && numericId < 10000) {
		return numericId + 10000;
	}
	return numericId;
};

const catalogVersions = (value: unknown): CatalogVersionRecord[] => {
	if (!Array.isArray(value)) {
		return [];
	}
	return value
		.map((item) => {
			const record = toRecord(item);
			const version = typeof record?.version === "string" ? record.version.trim() : "";
			const releaseDate = releaseDateMillis(record?.releaseDate);
			return version && releaseDate !== null ? { version, releaseDate } : null;
		})
		.filter((item): item is CatalogVersionRecord => item !== null)
		.sort((left, right) => left.releaseDate - right.releaseDate);
};

/**
 * dxdata announces a version before its official kanji is published in the
 * version history, so its `abbr` ships as a bare display name (for example
 * `CiRCLE+`). Clients render `abbr` verbatim in version badges and derive the
 * plate prefix from the trailing `(kanji)`, so the known kanji is filled in here
 * until upstream catches up. Entries already carrying a kanji stay untouched.
 */
const catalogVersionKanji = new Map([["CiRCLE PLUS", "廻"]]);

const withCatalogVersionKanji = (versions: unknown[]): unknown[] =>
	versions.map((item) => {
		const record = toRecord(item);
		const version = typeof record?.version === "string" ? record.version.trim() : "";
		const kanji = catalogVersionKanji.get(version);
		if (!record || !kanji) {
			return item;
		}
		const abbr = typeof record.abbr === "string" ? record.abbr.trim() : "";
		if (!abbr || /[()（）]/.test(abbr)) {
			return item;
		}
		return { ...record, abbr: `${abbr} (${kanji})` };
	});

const versionedRegions = ["intl", "cn"] as const;
type VersionedRegion = typeof versionedRegions[number];

const versionAtMonthLag = (versions: CatalogVersionRecord[], referenceDate: number | null, monthLag: number): string | null => {
	if (versions.length === 0 || referenceDate === null) {
		return null;
	}
	const cutoff = new Date(referenceDate);
	cutoff.setUTCMonth(cutoff.getUTCMonth() - monthLag);
	return versions.filter((version) => version.releaseDate <= cutoff.getTime()).at(-1)?.version ?? versions[0]?.version ?? null;
};

const versionedInternalLevel = (payload: unknown, targetVersion: string | null): number | null => {
	const values = toRecord(payload);
	if (!values || !targetVersion) {
		return null;
	}
	const matchingVersion = Object.keys(values).find(
		(version) => version.toLocaleLowerCase() === targetVersion.toLocaleLowerCase(),
	);
	const value = Number(matchingVersion ? values[matchingVersion] : undefined);
	return Number.isFinite(value) && value > 0 ? value : null;
};

const positiveNumber = (value: unknown): number | null => {
	const numeric = Number(value);
	return Number.isFinite(numeric) && numeric > 0 ? numeric : null;
};

/**
 * A region's constant comes from dxdata's version history: the value of the version
 * the region currently runs, then the sheet's own value. `multiverInternalLevelValue`
 * only records the versions whose constant differs from the current one, so an absent
 * version means "unchanged", never "unknown": filling it from the chart's release
 * version would pin every revised chart back to its release constant (TEmPTaTiON's
 * Master went 13.8 at release to 14.7 while CN was already on the newer value).
 * CN's own numbers arrive as its region override `levelValue` (from LXNS) and take
 * precedence there, matching dxdata's own regional resolver.
 */
const applyDxDataRegionConstants = (sheet: Record<string, unknown>, regionVersions: Record<VersionedRegion, string | null>) => {
	const multiverInternalLevelValue = sheet.multiverInternalLevelValue;
	const regions = toRecord(sheet.regions);
	const existingOverrides = toRecord(sheet.regionOverrides) ?? {};
	const regionOverrides = { ...existingOverrides };
	const currentInternalLevel = positiveNumber(sheet.internalLevelValue);

	for (const region of versionedRegions) {
		if (regions?.[region] !== true) {
			continue;
		}
		const existing = toRecord(existingOverrides[region]) ?? {};
		const versionValue = versionedInternalLevel(multiverInternalLevelValue, regionVersions[region]);
		let internalLevel: number | null;
		if (region === "cn") {
			internalLevel = positiveNumber(existing.levelValue) ?? versionValue ?? currentInternalLevel;
			// An override that restates the sheet's own value carries no information; keep
			// dxdata's own fields (such as a region version) and let clients fall back.
			if (internalLevel !== null && currentInternalLevel !== null && Math.abs(internalLevel - currentInternalLevel) < 1e-9) {
				continue;
			}
		} else {
			internalLevel = versionValue;
		}
		if (internalLevel === null) {
			continue;
		}
		regionOverrides[region] = {
			...existing,
			...metadataForInternalLevel(internalLevel),
		};
	}

	return Object.keys(regionOverrides).length > 0 ? { ...sheet, regionOverrides } : sheet;
};

export const versionForCatalogReleaseDate = (
	releaseDate: unknown,
	fallbackVersion: unknown,
	versions: CatalogVersionRecord[],
): string | null => {
	const fallback = typeof fallbackVersion === "string" ? fallbackVersion.trim() : "";
	const chartDate = releaseDateMillis(releaseDate);
	if (chartDate === null) {
		return fallback || null;
	}

	let matched: CatalogVersionRecord | undefined;
	for (const version of versions) {
		if (version.releaseDate > chartDate) {
			break;
		}
		matched = version;
	}
	const fallbackReleaseDate = versions.find((version) => version.version === fallback)?.releaseDate;
	if (matched && fallbackReleaseDate !== undefined && fallbackReleaseDate > chartDate) {
		return fallback;
	}
	return matched?.version ?? (fallback || null);
};

const declaredVersion = (value: unknown): string | null => {
	const version = typeof value === "string" ? value.trim() : "";
	return version || null;
};

const versionForCatalogSheet = (sheet: Record<string, unknown>, versions: CatalogVersionRecord[]): string | null => {
	const version = declaredVersion(sheet.version);
	const difficulty = typeof sheet.difficulty === "string" ? sheet.difficulty.trim().toLocaleLowerCase() : "";
	if (difficulty !== "remaster") {
		return version ?? versionForCatalogReleaseDate(sheet.releaseDate, null, versions);
	}
	return versionForCatalogReleaseDate(sheet.releaseDate, version, versions);
};

const earliestCatalogVersion = (sheets: Record<string, unknown>[], versions: CatalogVersionRecord[]): string | null => {
	const candidates = sheets
		.map((sheet) => declaredVersion(sheet.version))
		.filter((version): version is string => version !== null);
	if (candidates.length === 0) {
		return null;
	}

	const order = new Map(versions.map((version, index) => [version.version.toLocaleLowerCase(), index]));
	return candidates.reduce((earliest, candidate) => {
		const earliestOrder = order.get(earliest.toLocaleLowerCase()) ?? Number.MAX_SAFE_INTEGER;
		const candidateOrder = order.get(candidate.toLocaleLowerCase()) ?? Number.MAX_SAFE_INTEGER;
		return candidateOrder < earliestOrder ? candidate : earliest;
	});
};

/**
 * Normalizes dxdata's chart release metadata into the catalog contract.
 * Main difficulties use `sheet.version` as their release generation. An
 * appended Re:MASTER uses `sheet.releaseDate` to determine its addition.
 */
export const normalizeDxDataCatalog = (payload: unknown, cnReleaseId?: number): Record<string, unknown> => {
	const root = toRecord(payload);
	const songs = Array.isArray(root?.songs) ? root.songs : null;
	if (!root || !songs) {
		throw new AppError(502, "static_source_invalid_payload", "dxdata is missing songs.");
	}

	const versions = catalogVersions(root.versions);
	const referenceDate = releaseDateMillis(root.updateTime) ?? versions.at(-1)?.releaseDate ?? null;
	const regionVersions: Record<VersionedRegion, string | null> = {
		intl: versionAtMonthLag(versions, referenceDate, 4),
		cn: cnReleaseId == null ? null : versions[cnReleaseId]?.version ?? null,
	};
	const normalizedSongs = songs.map((rawSong) => {
		const song = toRecord(rawSong);
		if (!song) {
			return rawSong;
		}

		const rawSheets = Array.isArray(song.sheets) ? song.sheets : [];
		const normalizedSheets = rawSheets.map((rawSheet) => {
			const sheet = toRecord(rawSheet);
			if (!sheet) {
				return rawSheet;
			}
			const version = versionForCatalogSheet(sheet, versions);
			const existingLevelValue = Number(sheet.levelValue);
			const levelValue =
				Number.isFinite(existingLevelValue) && existingLevelValue > 0
					? existingLevelValue
					: levelValueForDisplayLevel(sheet.level);
			const chartType = normalizeChartType(typeof sheet.type === "string" ? sheet.type : undefined);
			return applyDxDataRegionConstants(
				{
					...sheet,
					...(chartType === "utage" ? { type: "utage" } : {}),
					...(version ? { version } : {}),
					...(levelValue !== null ? { levelValue } : {}),
				},
				regionVersions,
			);
		});

		const allSongCharts = normalizedSheets.map(toRecord).filter((sheet): sheet is Record<string, unknown> => sheet !== null);
		const standardSongCharts = allSongCharts.filter(
			(sheet) => typeof sheet.type !== "string" || !sheet.type.toLocaleLowerCase().includes("utage"),
		);
		const songCharts = standardSongCharts.length > 0 ? standardSongCharts : allSongCharts;
		const mainSongCharts = songCharts.filter(
			(sheet) => typeof sheet.difficulty !== "string" || sheet.difficulty.toLocaleLowerCase() !== "remaster",
		);
		const versionCharts = mainSongCharts.length > 0 ? mainSongCharts : songCharts;
		const firstReleasedChart = songCharts
			.map((sheet) => ({
				releaseDate: sheet.releaseDate,
				millis: releaseDateMillis(sheet.releaseDate),
				version: sheet.version,
			}))
			.filter(
				(item): item is { releaseDate: string; millis: number; version: unknown } =>
					typeof item.releaseDate === "string" && item.millis !== null,
			)
			.sort((left, right) => left.millis - right.millis)[0];
		const firstReleaseDate = firstReleasedChart?.releaseDate;
		const version =
			earliestCatalogVersion(versionCharts, versions) ??
			versionForCatalogReleaseDate(song.releaseDate || firstReleaseDate, song.version || firstReleasedChart?.version, versions);

		const imageName = typeof song.imageName === "string" ? song.imageName.trim() : "";
		return {
			...song,
			...(imageName && !imageName.toLocaleLowerCase().endsWith(".png") ? { imageName: `${imageName}.png` } : {}),
			...(version ? { version } : {}),
			...(song.releaseDate || !firstReleaseDate ? {} : { releaseDate: firstReleaseDate }),
			sheets: normalizedSheets,
		};
	});

	return {
		...root,
		...(Array.isArray(root.versions) ? { versions: withCatalogVersionKanji(root.versions) } : {}),
		songs: normalizedSongs,
	};
};

export const mergeSongIdPayload = (catalogPayload: unknown, existingPayload: unknown): Array<{ id: number; name: string }> => {
	const rows = new Map<number, string>();
	const existingRows = Array.isArray(existingPayload) ? existingPayload : [];
	for (const item of existingRows) {
		const record = toRecord(item);
		const id = Number(record?.id);
		const name = preserveNonEmptyText(record?.name);
		if (Number.isFinite(id) && id > 0 && name) {
			rows.set(Math.trunc(id), name);
		}
	}

	const catalog = toRecord(catalogPayload);
	const songs = Array.isArray(catalog?.songs) ? catalog.songs : [];
	for (const rawSong of songs) {
		const song = toRecord(rawSong);
		const name = preserveNonEmptyText(song?.title);
		if (!name || !Array.isArray(song?.sheets)) {
			continue;
		}
		for (const rawSheet of song.sheets) {
			const sheet = toRecord(rawSheet);
			const id = dxDataProviderSongId(sheet?.internalId, sheet?.type);
			if (id !== null) {
				rows.set(id, rows.get(id) ?? name);
			}
		}
	}

	return Array.from(rows.entries())
		.sort(([left], [right]) => left - right)
		.map(([id, name]) => ({ id, name }));
};

export const tryParseText = (raw: string, contentType: string | null) => {
	const normalizedType = (contentType ?? "").toLowerCase();
	const maybeJson = normalizedType.includes("json") || raw.trimStart().startsWith("{") || raw.trimStart().startsWith("[");
	if (!maybeJson) {
		return raw;
	}
	try {
		return JSON.parse(raw) as unknown;
	} catch {
		return raw;
	}
};

export const normalizeResourcePayload = (category: string, parsed: unknown, raw: string) => {
	if (category !== "dan_info") {
		return parsed;
	}
	return parseDanInfoPayload(parsed, raw);
};

export const fetchStaticSourceByUrl = async (category: string, url: string): Promise<FetchedStaticSource> => {
	if (url.startsWith("file:")) {
		const raw = await readFile(new URL(url), "utf8");
		return { url, contentType: "application/json", content: normalizeResourcePayload(category, JSON.parse(raw), raw) };
	}
	const response = await fetch(url, { method: "GET", signal: AbortSignal.timeout(category === "simaihub" ? 12000 : 60000) });
	if (!response.ok) {
		throw new AppError(502, "static_source_fetch_failed", `Static source fetch failed: ${category}`, {
			category,
			url,
			error: `HTTP_${response.status}`,
		});
	}

	const contentType = response.headers.get("content-type");
	const raw = await response.text();
	const parsed = tryParseText(raw, contentType);
	return {
		url,
		contentType,
		content: normalizeResourcePayload(category, parsed, raw),
	};
};

export const fetchStaticSourceFromTargets = async (category: string, targets: string[]): Promise<FetchedStaticSource> => {
	let fetchError: string | null = null;
	for (const url of targets) {
		try {
			return await fetchStaticSourceByUrl(category, url);
		} catch (error) {
			fetchError = error instanceof Error ? error.message : "unknown_error";
		}
	}

	throw new AppError(502, "static_source_fetch_failed", `Static source fetch failed: ${category}`, {
		category,
		error: fetchError,
	});
};

export const normalizeBundleResources = (resources: Record<string, unknown>) => {
	const normalized = { ...resources };
	if (normalized.chart_fit === undefined && normalized.df_chart_fit !== undefined) {
		normalized.chart_fit = normalized.df_chart_fit;
	}
	delete (normalized as Record<string, unknown>).df_chart_fit;
	normalized.lxns_aliases = normalizeLxnsAliasesPayload(resources.lxns_aliases, resources.songid_json);
	return normalized;
};

export const normalizeLxnsAliasesPayload = (lxnsPayload: unknown, songIdPayload: unknown) => {
	const aliases = extractLxnsAliasRows(lxnsPayload);
	if (aliases.length === 0) {
		return lxnsPayload;
	}

	const knownSongIds = extractSongIdSet(songIdPayload);
	const merged = new Map<number, Set<string>>();

	for (const row of aliases) {
		const canonicalSongId = resolveCanonicalLxnsSongId(row.song_id, knownSongIds);
		const existing = merged.get(canonicalSongId) ?? new Set<string>();
		for (const alias of row.aliases) {
			const trimmed = alias.trim();
			if (!trimmed) {
				continue;
			}
			existing.add(trimmed);
		}
		merged.set(canonicalSongId, existing);
	}

	const normalizedAliases = Array.from(merged.entries())
		.sort((left, right) => left[0] - right[0])
		.map(([songId, aliasSet]) => ({
			song_id: songId,
			aliases: Array.from(aliasSet).sort(),
		}));

	return {
		aliases: normalizedAliases,
	};
};

// Keep CN release boundaries and chart IDs without shipping the full LXNS response.
function cnCatalog(payload: unknown) {
	const root = toRecord(payload);
	if (!Array.isArray(root?.versions) || !Array.isArray(root.songs)) return undefined;
	const releases = root.versions.map(value => {
		const row = toRecord(value);
		return { id: Number(row?.id), title: String(row?.title ?? ""), version: Number(row?.version),
			charts: [] as number[], exceptions: [] as string[] };
	}).sort((a, b) => a.version - b.version);
	// Base date is the song debut. Additional charts can arrive on different days.
	const dates: Record<string, string> = {};
	const releaseFor = (value: unknown) => releases.findLast(r => r.version <= Number(value));
	for (const raw of root.songs) {
		const song = toRecord(raw);
		const difficulties = toRecord(song?.difficulties);
		if (!song || !difficulties) continue;
		for (const type of ["standard", "dx", "utage"]) {
			const rows = difficulties[type];
			if (!Array.isArray(rows) || !rows.length) continue;
			const id = lxnsSongIdToLocal(Number(song.id), type);
			const first = releaseFor(toRecord(rows[0])?.version ?? song.version);
			if (!first) continue;
			first.charts.push(id);
			if (typeof song.release_date === "string" && song.release_date) dates[id] = song.release_date;
			for (const row of rows) {
				const chart = toRecord(row);
				const release = releaseFor(chart?.version);
				const key = id + ":" + chart?.difficulty;
				if (release && release !== first) release.exceptions.push(key);
				if (typeof chart?.release_date === "string" && chart.release_date && chart.release_date !== dates[id]) {
					dates[key] = chart.release_date;
				}
			}
		}
	}
	return releases.length ? { releases, dates } : undefined;
}

type LxnsPlayableSong = {
	artist: string;
	charts: Set<string>;
};

export type LxnsCnRegionMergeStats = {
	lxnsSongCount: number;
	lxnsChartCount: number;
	catalogChartCount: number;
	matchedChartCount: number;
};

const normalizeCatalogIdentity = (value: unknown) => {
	if (typeof value !== "string") {
		return "";
	}

	const normalized = value.normalize("NFKC").replace(/\s+/gu, " ").trim().toLocaleLowerCase();
	// A single full-width space is a valid maimai title. Keep a stable key for
	// whitespace-only titles so LXNS and dxdata can still match it.
	return normalized || (value.length > 0 ? " " : "");
};

const preserveNonEmptyText = (value: unknown) => {
	if (typeof value !== "string") {
		return "";
	}
	const trimmed = value.trim();
	return trimmed || (value.length > 0 ? value : "");
};

const lxnsChartKey = (chartType: string, difficulty: string) => `${chartType}|${difficulty}`;

const normalizeUtageMarker = (value: unknown) => {
	const normalized = normalizeCatalogIdentity(value);
	const bracketed = normalized.match(/^(?:\[|【)(.+?)(?:\]|】)$/u);
	return bracketed?.[1]?.trim() ?? normalized;
};

const utageMarkerFromTitle = (value: unknown) => {
	const normalized = normalizeCatalogIdentity(value);
	const prefixed = normalized.match(/^(?:\[|【)(.+?)(?:\]|】)/u);
	return prefixed?.[1]?.trim() ?? "";
};

/**
 * Treats the LXNS CN song list as authoritative for chart availability.
 * Constants come from dxdata's CN overrides and version history during normalization.
 */
export const mergeLxnsCnRegions = (
	dataJson: unknown,
	lxnsSongList: unknown,
): { dataJson: Record<string, unknown>; stats: LxnsCnRegionMergeStats } => {
	const dataRoot = toRecord(dataJson);
	const dataSongs = Array.isArray(dataRoot?.songs) ? dataRoot.songs : null;
	if (!dataRoot || !dataSongs) {
		throw new AppError(502, "static_source_invalid_payload", "data_json is missing songs for CN region merge.");
	}

	const lxnsRoot = toRecord(lxnsSongList);
	const lxnsSongs = Array.isArray(lxnsRoot?.songs) ? lxnsRoot.songs : null;
	if (!lxnsSongs || lxnsSongs.length === 0) {
		throw new AppError(502, "static_source_invalid_payload", "LXNS song list is missing songs.");
	}

	const playableByTitle = new Map<string, LxnsPlayableSong[]>();
	const playableUtageByInternalId = new Map<number, Set<string>>();
	let lxnsChartCount = 0;

	for (const rawSong of lxnsSongs) {
		const song = toRecord(rawSong);
		const title = normalizeCatalogIdentity(song?.title);
		if (!song || !title) {
			continue;
		}
		// LXNS keeps songs removed from CN in the list and marks them disabled
		// instead of dropping them; they must not count as CN-playable.
		// (locked only means unlock-required and stays playable.)
		if (song.disabled === true) {
			continue;
		}

		const difficulties = toRecord(song.difficulties);
		const charts = new Set<string>();
		for (const chartType of ["standard", "dx"] as const) {
			const rawCharts = difficulties?.[chartType];
			if (!Array.isArray(rawCharts)) {
				continue;
			}

			for (const rawChart of rawCharts) {
				const chart = toRecord(rawChart);
				if (!chart) {
					continue;
				}
				const difficultyIndex = Number(chart.difficulty);
				if (!Number.isInteger(difficultyIndex)) {
					continue;
				}
				const difficulty = difficultyByLevelIndex(difficultyIndex);
				if (!difficulty) {
					continue;
				}
				charts.add(lxnsChartKey(chartType, difficulty));
			}
		}

		const rawUtageCharts = difficulties?.utage;
		if (Array.isArray(rawUtageCharts)) {
			for (const rawChart of rawUtageCharts) {
				const chart = toRecord(rawChart);
				if (!chart) {
					continue;
				}
				const marker = normalizeUtageMarker(chart.kanji) || utageMarkerFromTitle(song.title);
				if (marker) {
					charts.add(lxnsChartKey("utage", marker));
					const internalId = Number(song.id);
					if (Number.isSafeInteger(internalId) && internalId > 0) {
						const markers = playableUtageByInternalId.get(internalId) ?? new Set<string>();
						markers.add(marker);
						playableUtageByInternalId.set(internalId, markers);
					}
				}
			}
		}

		if (charts.size === 0) {
			continue;
		}

		lxnsChartCount += charts.size;
		const candidates = playableByTitle.get(title) ?? [];
		candidates.push({
			artist: normalizeCatalogIdentity(song.artist),
			charts,
		});
		playableByTitle.set(title, candidates);
	}

	if (lxnsChartCount === 0) {
		throw new AppError(502, "static_source_invalid_payload", "LXNS song list contains no playable charts.");
	}

	let catalogChartCount = 0;
	let matchedChartCount = 0;
	const mergedSongs = dataSongs.map((rawSong) => {
		const song = toRecord(rawSong);
		if (!song || !Array.isArray(song.sheets)) {
			return rawSong;
		}

		const titleCandidates = playableByTitle.get(normalizeCatalogIdentity(song.title)) ?? [];
		const artist = normalizeCatalogIdentity(song.artist);
		const artistCandidates = titleCandidates.filter((candidate) => candidate.artist === artist);
		const candidates = titleCandidates.length === 1 ? titleCandidates : artistCandidates;

		const sheets = song.sheets.map((rawSheet) => {
			const sheet = toRecord(rawSheet);
			if (!sheet) {
				return rawSheet;
			}

			const chartType = normalizeChartType(typeof sheet.type === "string" ? sheet.type : undefined);
			if (chartType !== "standard" && chartType !== "dx" && chartType !== "utage") {
				return rawSheet;
			}

			catalogChartCount += 1;
			const difficulty =
				chartType === "utage"
					? normalizeUtageMarker(sheet.difficulty) || utageMarkerFromTitle(song.title)
					: normalizeCatalogIdentity(sheet.difficulty);
			const key = lxnsChartKey(chartType, difficulty);
			const internalId = Number(sheet.internalId);
			const matchesUtageId =
				chartType === "utage" &&
				Number.isSafeInteger(internalId) &&
				(playableUtageByInternalId.get(internalId)?.has(difficulty) ?? false);
			const isPlayableInCn = matchesUtageId || candidates.some((candidate) => candidate.charts.has(key));
			if (isPlayableInCn) {
				matchedChartCount += 1;
			}

			return {
				...sheet,
				regions: {
					...(toRecord(sheet.regions) ?? {}),
					cn: isPlayableInCn,
				},
			};
		});

		return {
			...song,
			sheets,
		};
	});

	if (catalogChartCount > 0 && matchedChartCount === 0) {
		throw new AppError(502, "static_source_invalid_payload", "LXNS song list did not match any catalog charts.");
	}

	return {
		dataJson: {
			...dataRoot,
			songs: mergedSongs,
		},
		stats: {
			lxnsSongCount: lxnsSongs.length,
			lxnsChartCount,
			catalogChartCount,
			matchedChartCount,
		},
	};
};

export const extractLxnsAliasRows = (payload: unknown) => {
	const sourceArray = Array.isArray(payload) ? payload : ((toRecord(payload)?.aliases as unknown[] | undefined) ?? []);

	const rows: Array<{ song_id: number; aliases: string[] }> = [];
	for (const item of sourceArray) {
		const record = toRecord(item);
		if (!record) {
			continue;
		}
		const songId = Number(record.song_id);
		if (!Number.isFinite(songId)) {
			continue;
		}
		const aliasesRaw = Array.isArray(record.aliases)
			? record.aliases.filter((entry: unknown): entry is string => typeof entry === "string")
			: [];
		rows.push({
			song_id: Math.trunc(songId),
			aliases: aliasesRaw,
		});
	}
	return rows;
};

export const extractSongIdSet = (payload: unknown) => {
	const set = new Set<number>();
	if (!Array.isArray(payload)) {
		return set;
	}
	for (const item of payload) {
		const record = toRecord(item);
		if (!record) {
			continue;
		}
		const id = Number(record.id);
		if (!Number.isFinite(id)) {
			continue;
		}
		set.add(Math.trunc(id));
	}
	return set;
};

export const resolveCanonicalLxnsSongId = (songId: number, knownSongIds: Set<number>) => {
	if (knownSongIds.size === 0) {
		return songId;
	}

	if (songId > 0 && songId < 10000) {
		const dxCandidate = songId + 10000;
		if (!knownSongIds.has(songId) && knownSongIds.has(dxCandidate)) {
			return dxCandidate;
		}
	}

	const candidates = buildLxnsSongIdCandidates(songId);
	for (const candidate of candidates) {
		if (knownSongIds.has(candidate)) {
			return candidate;
		}
	}
	return songId;
};

export const buildLxnsSongIdCandidates = (songId: number) => {
	const candidates: number[] = [];
	const push = (value: number) => {
		if (!Number.isFinite(value) || value <= 0) {
			return;
		}
		if (!candidates.includes(value)) {
			candidates.push(value);
		}
	};

	push(songId);

	if (songId > 0 && songId < 10000) {
		push(songId + 10000);
	}

	if (songId > 10000 && songId < 100000) {
		const baseId = songId % 10000;
		if (baseId > 0) {
			push(baseId);
			push(baseId + 10000);
		}
	}

	if (songId >= 100000) {
		const baseId = songId % 100000;
		if (baseId > 0) {
			push(baseId);
			if (baseId < 10000) {
				push(baseId + 10000);
			}
		}
	}

	return candidates;
};

export const parseDanInfoPayload = (parsed: unknown, raw: string) => {
	let candidate = parsed;
	if (typeof candidate === "string") {
		try {
			candidate = parseYaml(raw);
		} catch (error) {
			throw new AppError(502, "static_source_invalid_payload", "Dan info YAML parse failed.", {
				error: error instanceof Error ? error.message : "unknown_error",
			});
		}
	}

	return sanitizeDanCategories(candidate);
};

export const sanitizeDanCategories = (value: unknown): DanCategory[] => {
	if (!Array.isArray(value)) {
		return [];
	}

	const rows: DanCategory[] = [];

	for (let index = 0; index < value.length; index += 1) {
		const item = value[index];
		if (typeof item !== "object" || item === null) {
			continue;
		}

		const record = item as Record<string, unknown>;
		const titleRaw = typeof record.title === "string" ? record.title : "";
		const title = titleRaw.trim();
		if (!title) {
			continue;
		}

		const lowerTitle = title.toLocaleLowerCase();
		if (lowerTitle.includes("test") || lowerTitle.includes("author's choice")) {
			continue;
		}

		const sectionItems = Array.isArray(record.sections) ? record.sections : [];
		const cleanedSections = sectionItems
			.map((section) => sanitizeDanSection(section))
			.filter((section): section is NonNullable<typeof section> => section !== null);
		if (cleanedSections.length === 0) {
			continue;
		}

		const idRaw = typeof record.id === "string" ? record.id.trim() : "";
		rows.push({
			title,
			id: idRaw || fallbackDanCategoryId(title, index),
			sections: cleanedSections,
		});
	}

	return rows;
};

export const sanitizeDanSection = (section: unknown): DanSection | null => {
	if (typeof section !== "object" || section === null) {
		return null;
	}

	const record = section as Record<string, unknown>;
	const rawSheets = Array.isArray(record.sheets)
		? record.sheets.filter((item): item is string => typeof item === "string")
		: [];
	if (rawSheets.length === 0) {
		return null;
	}

	const validSheetIndexes = new Set<number>();
	const cleanedSheets: string[] = [];
	for (let index = 0; index < rawSheets.length; index += 1) {
		const rawSheet = rawSheets[index]!;
		if (!isValidDanRawSheetRef(rawSheet)) {
			continue;
		}
		validSheetIndexes.add(index);
		cleanedSheets.push(rawSheet.trim());
	}
	if (cleanedSheets.length === 0) {
		return null;
	}

	let cleanedSheetDescriptions: string[] | undefined;
	if (Array.isArray(record.sheetDescriptions)) {
		const descriptions = record.sheetDescriptions.filter((item): item is string => typeof item === "string");
		const paired: string[] = [];
		const pairCount = Math.min(rawSheets.length, descriptions.length);
		for (let index = 0; index < pairCount; index += 1) {
			if (!validSheetIndexes.has(index)) {
				continue;
			}
			const description = descriptions[index]!;
			paired.push(description);
		}
		cleanedSheetDescriptions = paired.length > 0 ? paired : undefined;
	}

	const title = typeof record.title === "string" ? record.title.trim() : "";
	const description = typeof record.description === "string" ? record.description.trim() : "";

	const cleanedSection: DanSection = {
		sheets: cleanedSheets,
	};
	if (title) {
		cleanedSection.title = title;
	}
	if (description) {
		cleanedSection.description = description;
	}
	if (cleanedSheetDescriptions && cleanedSheetDescriptions.length > 0) {
		cleanedSection.sheetDescriptions = cleanedSheetDescriptions;
	}
	return cleanedSection;
};

export const isValidDanRawSheetRef = (raw: string) => {
	const trimmed = raw.trim();
	if (!trimmed) {
		return false;
	}

	const parts = trimmed.split("|");
	if (parts.length < 3) {
		return false;
	}

	const title = (parts[0] ?? "").trim();
	const type = (parts[1] ?? "").trim().toLocaleLowerCase();
	const difficulty = (parts[2] ?? "").trim().toLocaleLowerCase();
	if (!title || !type || !difficulty) {
		return false;
	}

	if (type.includes("utage") || difficulty.includes("utage")) {
		return false;
	}

	const validTypes = new Set(["dx", "std"]);
	if (!validTypes.has(type)) {
		return false;
	}

	const validDifficulties = new Set(["basic", "advanced", "expert", "master", "remaster"]);
	return validDifficulties.has(difficulty);
};

export const fallbackDanCategoryId = (title: string, index: number) => {
	const normalized = title
		.normalize("NFKC")
		.toLocaleLowerCase()
		.replace(/\s+/gu, "-")
		.replace(/[^\p{L}\p{N}_-]/gu, "");
	return normalized || `category-${index + 1}`;
};

export const normalizeForStableHash = (value: unknown): unknown => {
	if (value === null || value === undefined) {
		return null;
	}

	if (value instanceof Date) {
		return value.toISOString();
	}

	if (Array.isArray(value)) {
		return value.map((item) => normalizeForStableHash(item));
	}

	if (typeof value === "object") {
		const record = value as Record<string, unknown>;
		const normalized: Record<string, unknown> = {};
		for (const key of Object.keys(record).sort()) {
			normalized[key] = normalizeForStableHash(record[key]);
		}
		return normalized;
	}

	return value;
};

export const stableStringify = (value: unknown) => JSON.stringify(normalizeForStableHash(value));

/**
 * Hashes only `payload.resources`, so bundle-level bookkeeping (version strings,
 * timestamps) cannot change the md5 and force every client to re-download.
 */
export const computeBundleMd5 = (payload: Record<string, unknown>) => {
	const hashMaterial = payload.resources ?? {};
	return createHash("md5").update(stableStringify(hashMaterial)).digest("hex");
};

export const mapWithConcurrency = async <TInput, TResult>(
	inputs: TInput[],
	concurrency: number,
	worker: (input: TInput) => Promise<TResult>,
) => {
	if (inputs.length === 0) {
		return [];
	}

	const normalizedConcurrency = Math.max(1, Math.min(concurrency, inputs.length));
	const results = new Array<TResult>(inputs.length);
	let cursor = 0;

	const runWorker = async () => {
		while (true) {
			const current = cursor;
			cursor += 1;
			if (current >= inputs.length) {
				return;
			}
			results[current] = await worker(inputs[current]!);
		}
	};

	await Promise.all(Array.from({ length: normalizedConcurrency }, () => runWorker()));
	return results;
};

export type ChartFitMergeInput = {
	primaryPayload: unknown;
	primaryResolvedUrl: string | null;
	primaryContentType: string | null;
	primaryFetchError: string | null;
	extraUrl: string | null;
	extraResolvedUrl: string | null;
	extraFetchError: string | null;
	secondaryPayload: unknown;
};

/**
 * Fetch the `chart_fit` source and its one optional extra URL. Split out of the
 * build so CI and the API agree on which failures are tolerated: a primary fetch
 * failure is recorded in `sourceMeta` and the build continues on the secondary
 * payload, because diving-fish is the least reliable upstream and a bundle
 * without fresh chart stats is far better than no bundle.
 */
export const fetchChartFitSources = async (
	source: StaticSourceTarget,
	selfChartFitPayload: unknown,
): Promise<ChartFitMergeInput> => {
	if (source.fallbackUrls.length > 1) {
		throw new AppError(400, "static_source_invalid_fallback_urls", "chart_fit supports at most one extra URL.");
	}

	let primaryPayload: unknown = {};
	let primaryResolvedUrl: string | null = null;
	let primaryContentType: string | null = null;
	let primaryFetchError: string | null = null;

	try {
		const primary = await fetchStaticSourceByUrl("chart_fit", source.activeUrl);
		primaryPayload = primary.content;
		primaryResolvedUrl = primary.url;
		primaryContentType = primary.contentType;
	} catch (error) {
		primaryFetchError = error instanceof Error ? error.message : "unknown_error";
	}

	const extraUrl = source.fallbackUrls[0] ?? null;
	let secondaryPayload: unknown = selfChartFitPayload;
	let secondaryResolvedUrl: string | null = null;
	let secondaryFetchError: string | null = null;

	if (extraUrl) {
		try {
			const secondary = await fetchStaticSourceByUrl("chart_fit", extraUrl);
			secondaryPayload = secondary.content;
			secondaryResolvedUrl = secondary.url;
		} catch (error) {
			secondaryFetchError = error instanceof Error ? error.message : "unknown_error";
		}
	}

	return {
		primaryPayload,
		primaryResolvedUrl,
		primaryContentType,
		primaryFetchError,
		extraUrl,
		extraResolvedUrl: secondaryResolvedUrl,
		extraFetchError: secondaryFetchError,
		secondaryPayload,
	};
};

export type SelfChartFit = {
	payload: unknown;
	meta: Record<string, unknown>;
};

/**
 * Resolves the service's own chart stats. This is the one part of a bundle build
 * that needs the database (it aggregates every `best_scores` row), so the two
 * callers supply it differently: the API queries Prisma directly, and CI posts
 * the song-id mapping it derived from `data_json`/`songid_json` to the API and
 * gets the aggregate back. The mapping is a few hundred KB, versus several MB for
 * the source files it came from.
 */
export type SelfChartFitResolver = (input: { dataJson: unknown; songidJson: unknown }) => Promise<SelfChartFit>;

export type ComposedBundle = {
	payload: Record<string, unknown>;
	sourceMeta: Record<string, unknown>;
	md5: string;
};

/**
 * The whole compute half of a bundle build: fetch every enabled source, merge
 * chart stats, normalize, and hash. No database access except through
 * `resolveSelfChartFit`.
 */
export const composeBundlePayload = async (
	sources: StaticSourceTarget[],
	resolveSelfChartFit: SelfChartFitResolver,
): Promise<ComposedBundle> => {
	if (sources.length === 0) {
		throw new AppError(400, "static_source_empty", "No enabled static source.");
	}

	const normalizedSources = sources.map((source) => ({
		...source,
		category: normalizeSourceCategory(source.category),
	}));
	const chartFitSource = normalizedSources.find((source) => source.category === "chart_fit");
	const commonSources = normalizedSources.filter((source) => source.category !== "chart_fit");

	const sourceMeta: Record<string, unknown> = {};
	const resources: Record<string, unknown> = {};

	const common = mapWithConcurrency(commonSources, 10, async (source) => {
		try {
			return {
				source,
				fetched: await fetchStaticSourceFromTargets(source.category, [source.activeUrl, ...source.fallbackUrls]),
				error: null,
			};
		} catch (error) {
			// A supplementary catalog outage must not block the primary catalog.
			if (source.category !== "arcade_songs" && source.category !== "simaihub") throw error;
			return { source, fetched: null, error: error instanceof Error ? error.message : "unknown_error" };
		}
	});
	// Remote statistics are independent of the local song-ID mapping.
	const [commonFetched, remoteFit] = await Promise.all([
		common,
		chartFitSource ? fetchChartFitSources(chartFitSource, undefined) : undefined,
	]);
	for (const item of commonFetched) {
		if (!item.fetched) {
			sourceMeta[item.source.category] = { url: item.source.activeUrl, contentType: null, error: item.error };
			continue;
		}
		resources[item.source.category] = item.fetched.content;
		sourceMeta[item.source.category] = {
			url: item.fetched.url,
			contentType: item.fetched.contentType,
		};
	}

	if (resources.arcade_songs !== undefined) {
		const metadata = toRecord(sourceMeta.arcade_songs) ?? {};
		try {
			const supplemental = mergeArcadeSongsCatalog(resources.data_json, resources.arcade_songs);
			resources.data_json = supplemental.dataJson;
			sourceMeta.arcade_songs = {
				...metadata,
				updateTime: toRecord(resources.arcade_songs)?.updateTime ?? null,
				...supplemental.stats,
				error: null,
			};
		} catch (error) {
			sourceMeta.arcade_songs = { ...metadata, error: error instanceof Error ? error.message : "unknown_error" };
		}
		delete resources.arcade_songs;
	}

	if (resources.simaihub !== undefined) {
		const metadata = toRecord(sourceMeta.simaihub);
		try {
			const result = mergeSimaiHub(resources.data_json, resources.simaihub);
			resources.data_json = result.catalog;
			sourceMeta.simaihub = { ...metadata, ...result.stats };
		} catch (error) {
			sourceMeta.simaihub = { ...metadata, error: String(error) };
		}
		delete resources.simaihub;
	}

	if (resources.lxns_song_list === undefined) {
		throw new AppError(502, "static_source_missing", "LXNS song list source is required for CN region validation.");
	}
	const cnRegionMerge = mergeLxnsCnRegions(resources.data_json, resources.lxns_song_list);
	const cn = cnCatalog(resources.lxns_song_list);
	// LXNS release IDs index the chronological DXData version list, including PLUS.
	resources.data_json = normalizeDxDataCatalog(cnRegionMerge.dataJson, cn?.releases.at(-1)?.id);
	resources.songid_json = mergeSongIdPayload(resources.data_json, resources.songid_json);
	if (cn) {
		resources.cn_releases = cn.releases;
		resources.cn_dates = cn.dates;
	}
	delete resources.lxns_song_list;
	const lxnsSongListMeta = toRecord(sourceMeta.lxns_song_list) ?? {};
	sourceMeta.lxns_song_list = {
		...lxnsSongListMeta,
		...cnRegionMerge.stats,
	};

	// Depends on data_json/songid_json above, so it cannot run in the same batch.
	const selfChartFit = await resolveSelfChartFit({
		dataJson: resources.data_json,
		songidJson: resources.songid_json,
	});

	if (remoteFit) {
		const merged = remoteFit;
		resources.chart_fit = mergeChartStatsPayloads(
			merged.primaryPayload,
			merged.extraResolvedUrl ? merged.secondaryPayload : selfChartFit.payload,
			{
				secondaryMinCnt: 1000,
			},
		);
		sourceMeta.chart_fit = {
			url: merged.primaryResolvedUrl,
			contentType: merged.primaryContentType,
			primaryFetchError: merged.primaryFetchError,
			extraUrl: merged.extraUrl,
			extraResolvedUrl: merged.extraResolvedUrl,
			extraFetchError: merged.extraFetchError,
			selfGeneratedAt: selfChartFit.meta.generatedAt ?? null,
		};
	}

	const payload: Record<string, unknown> = {
		resources: normalizeBundleResources(resources),
	};

	return {
		payload,
		sourceMeta,
		md5: computeBundleMd5(payload),
	};
};
