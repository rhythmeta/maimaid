import { createHash } from "node:crypto";
import { mkdir, mkdtemp, readFile, stat, writeFile } from "node:fs/promises";
import { tmpdir } from "node:os";
import path from "node:path";
import { describe, expect, it, vi } from "vitest";
import { mirrorChartAssets, parseChartCatalog, verifyChartAssets } from "../src/chart-assets.js";
import { createZip } from "./zip-fixture.js";

const response = (body: string | object, headers: Record<string, string> = {}) =>
	new Response(typeof body === "string" ? body : JSON.stringify(body), { status: 200, headers });

describe("chart asset catalog validation", () => {
	it("accepts only trusted numeric chart IDs and media hosts", () => {
		const entries = parseChartCatalog({
			entries: [
				{
					slug: "30",
					versionid: 21,
					title: "Song",
					files: {
						maidata: "https://astrodx-charts-alice.saop.cc/21/30/maidata.txt",
						audio: "https://astrodx-charts.saop.cc/21/30/track.mp3",
					},
				},
			],
		});
		expect(entries[0]?.id).toBe(30);
		expect(() =>
			parseChartCatalog({ entries: [{ slug: "30", versionid: 21, files: { audio: "https://example.com/a.mp3" } }] }),
		).toThrow("Unexpected audio URL");
		expect(() =>
			parseChartCatalog({
				entries: [
					{
						slug: "30",
						versionid: 21,
						files: {
							maidata: "https://astrodx-charts-alice.saop.cc/21/30/maidata.txt",
							audio: "https://astrodx-charts.saop.cc/21/30/track.mp3",
						},
					},
					{
						slug: "30",
						versionid: 21,
						files: {
							maidata: "https://astrodx-charts-alice.saop.cc/21/30/maidata.txt",
							audio: "https://astrodx-charts.saop.cc/21/30/track.mp3",
						},
					},
				],
			}),
		).toThrow("Duplicate chart ID 30");
	});
});

describe("chart asset mirroring", () => {
	it("writes content-addressed files and reuses validated cache metadata", async () => {
		const root = await mkdtemp(path.join(tmpdir(), "maimaid-chart-assets-"));
		const publicDirectory = path.join(root, "public", "chart-assets");
		const cacheDirectory = path.join(root, "cache");
		const catalogUrl = "https://catalog.test/index.json";
		const maidataUrl = "https://astrodx-charts-alice.saop.cc/21/30/maidata.txt";
		const audioUrl = "https://astrodx-charts.saop.cc/21/30/track.mp3";
		const maidata = "&title=Song;\n";
		const audio = "audio bytes";
		let gets = 0;
		const fetcher: typeof fetch = async (url, init) => {
			const method = init?.method ?? "GET";
			if (url === catalogUrl)
				return response({
					entries: [{ slug: "30", versionid: 21, title: "Song", files: { maidata: maidataUrl, audio: audioUrl } }],
				});
			const body = url === maidataUrl ? maidata : audio;
			const headers = { etag: `"${url === maidataUrl ? "m1" : "a1"}"`, "content-length": String(Buffer.byteLength(body)) };
			if (method === "HEAD") return response("", headers);
			gets += 1;
			return response(body, headers);
		};

		const first = await mirrorChartAssets({ catalogUrl, publicDirectory, cacheDirectory, fetcher, concurrency: 1 });
		expect(first.index.entries[0]?.files.maidata?.sha256).toBe(createHash("sha256").update(maidata).digest("hex"));
		const firstGets = gets;
		await mirrorChartAssets({ catalogUrl, publicDirectory, cacheDirectory, fetcher, concurrency: 1 });
		expect(gets).toBe(firstGets);
		const stalePath = path.join(root, "public", "chart-assets", "files", "stale.txt");
		await writeFile(stalePath, "stale");
		await mirrorChartAssets({ catalogUrl, publicDirectory, cacheDirectory, fetcher, concurrency: 1 });
		await expect(stat(stalePath)).rejects.toThrow();
		await verifyChartAssets({ publicDirectory });
		await expect(verifyChartAssets({ publicDirectory, maxFiles: 2 })).rejects.toThrow("exceeds limit 2");
		await expect(stat(path.join(publicDirectory, "index.json"))).resolves.toBeTruthy();
		await expect(readFile(path.join(cacheDirectory, "source-cache.json"), "utf8")).resolves.toContain('"schemaVersion": 1');
	});

	it("refreshes changed validators and does not reuse assets without remote validators", async () => {
		const root = await mkdtemp(path.join(tmpdir(), "maimaid-chart-asset-refresh-"));
		const publicDirectory = path.join(root, "public", "chart-assets");
		const cacheDirectory = path.join(root, "cache");
		const catalogUrl = "https://catalog.test/index.json";
		const maidataUrl = "https://astrodx-charts-alice.saop.cc/21/30/maidata.txt";
		const audioUrl = "https://astrodx-charts.saop.cc/21/30/track.mp3";
		const catalog = {
			entries: [{ slug: "30", versionid: 21, title: "Song", files: { maidata: maidataUrl, audio: audioUrl } }],
		};
		let body = "first version";
		let etag = '"v1"';
		let getCount = 0;
		const fetcher: typeof fetch = async (url, init) => {
			if (url === catalogUrl) return response(catalog);
			if ((init?.method ?? "GET") === "HEAD") {
				return response("", etag ? { etag, "content-length": String(Buffer.byteLength(body)) } : {});
			}
			getCount += 1;
			return response(body, etag ? { etag, "content-length": String(Buffer.byteLength(body)) } : {});
		};
		const options = { catalogUrl, publicDirectory, cacheDirectory, fetcher, concurrency: 1 };

		const first = await mirrorChartAssets(options);
		const originalPath = first.index.entries[0]?.files.maidata?.path;
		body = "changed version";
		etag = '"v2"';
		const second = await mirrorChartAssets(options);
		expect(second.index.entries[0]?.files.maidata?.path).not.toBe(originalPath);
		expect(getCount).toBe(4);

		etag = "";
		await mirrorChartAssets(options);
		await mirrorChartAssets(options);
		expect(getCount).toBe(8);
	});

	it("republishes cached assets when the upstream host is unavailable", async () => {
		const root = await mkdtemp(path.join(tmpdir(), "maimaid-chart-asset-stale-"));
		const publicDirectory = path.join(root, "public", "chart-assets");
		const cacheDirectory = path.join(root, "cache");
		const catalogUrl = "https://catalog.test/index.json";
		const maidataUrl = "https://astrodx-charts-alice.saop.cc/21/30/maidata.txt";
		const audioUrl = "https://astrodx-charts.saop.cc/21/30/track.mp3";
		let mode: "ok" | "unavailable" | "missing" = "ok";
		const fetcher: typeof fetch = async (url, init) => {
			if (url === catalogUrl)
				return response({
					entries: [{ slug: "30", versionid: 21, title: "Song", files: { maidata: maidataUrl, audio: audioUrl } }],
				});
			if (mode === "unavailable") return new Response("error code: 1033", { status: 530 });
			if (mode === "missing") return new Response("gone", { status: 404 });
			const headers = { etag: '"v1"', "content-length": "5" };
			if ((init?.method ?? "GET") === "HEAD") return response("", headers);
			return response("chart", headers);
		};
		const options = { catalogUrl, publicDirectory, cacheDirectory, fetcher, concurrency: 1 };
		const first = await mirrorChartAssets(options);
		expect(first.stale).toBe(0);

		mode = "unavailable";
		const warn = vi.spyOn(console, "warn").mockImplementation(() => {});
		try {
			const second = await mirrorChartAssets(options);
			expect(second.stale).toBe(2);
			expect(second.downloaded).toBe(0);
			expect(second.changed).toBe(false);
			expect(second.index.entries[0]?.files).toEqual(first.index.entries[0]?.files);
			expect(warn).toHaveBeenCalledWith(expect.stringContaining("republishing cached asset"));
			await verifyChartAssets({ publicDirectory });
		} finally {
			warn.mockRestore();
		}

		// An asset the upstream reports as gone must not be resurrected from cache.
		mode = "missing";
		await expect(mirrorChartAssets(options)).rejects.toThrow("Upstream asset is missing");
	});

	it("skips a newly catalogued chart whose assets are unavailable, then picks it up later", async () => {
		const root = await mkdtemp(path.join(tmpdir(), "maimaid-chart-asset-skip-"));
		const publicDirectory = path.join(root, "public", "chart-assets");
		const cacheDirectory = path.join(root, "cache");
		const catalogUrl = "https://catalog.test/index.json";
		const filesFor = (slug: string) => ({
			maidata: `https://astrodx-charts-alice.saop.cc/21/${slug}/maidata.txt`,
			audio: `https://astrodx-charts.saop.cc/21/${slug}/track.mp3`,
		});
		let includeNewEntry = false;
		let newEntryAvailable = false;
		const fetcher: typeof fetch = async (url, init) => {
			if (url === catalogUrl)
				return response({
					entries: [
						{ slug: "30", versionid: 21, title: "Song", files: filesFor("30") },
						...(includeNewEntry ? [{ slug: "31", versionid: 21, title: "New", files: filesFor("31") }] : []),
					],
				});
			// Only the new chart's maidata host is down; its audio downloads fine and must not be
			// published or cached without the chart.
			if (String(url).includes("/31/") && String(url).endsWith("maidata.txt") && !newEntryAvailable)
				return new Response("error code: 1033", { status: 530 });
			const headers = { etag: '"v1"', "content-length": "5" };
			if ((init?.method ?? "GET") === "HEAD") return response("", headers);
			return response("chart", headers);
		};
		const options = { catalogUrl, publicDirectory, cacheDirectory, fetcher, concurrency: 1 };
		await mirrorChartAssets(options);
		includeNewEntry = true;
		const warn = vi.spyOn(console, "warn").mockImplementation(() => {});
		try {
			const skippedRun = await mirrorChartAssets(options);
			expect(skippedRun.skipped).toEqual([31]);
			expect(skippedRun.index.entries.map((entry) => entry.id)).toEqual([30]);
			await verifyChartAssets({ publicDirectory });
			const cache = await readFile(path.join(cacheDirectory, "source-cache.json"), "utf8");
			expect(cache).not.toContain('"31:');
		} finally {
			warn.mockRestore();
		}

		newEntryAvailable = true;
		const recovered = await mirrorChartAssets(options);
		expect(recovered.skipped).toEqual([]);
		expect(recovered.index.entries.map((entry) => entry.id)).toEqual([30, 31]);
		await verifyChartAssets({ publicDirectory });
	});

	it("fails instead of skipping a previously published chart whose cache was lost", async () => {
		const root = await mkdtemp(path.join(tmpdir(), "maimaid-chart-asset-cache-loss-"));
		const publicDirectory = path.join(root, "public", "chart-assets");
		const cacheDirectory = path.join(root, "cache");
		const catalogUrl = "https://catalog.test/index.json";
		const maidataUrl = "https://astrodx-charts-alice.saop.cc/21/30/maidata.txt";
		const audioUrl = "https://astrodx-charts.saop.cc/21/30/track.mp3";
		let unavailable = false;
		const fetcher: typeof fetch = async (url, init) => {
			if (url === catalogUrl)
				return response({
					entries: [{ slug: "30", versionid: 21, title: "Song", files: { maidata: maidataUrl, audio: audioUrl } }],
				});
			if (unavailable) return new Response("error code: 1033", { status: 530 });
			const headers = { etag: '"v1"', "content-length": "5" };
			if ((init?.method ?? "GET") === "HEAD") return response("", headers);
			return response("chart", headers);
		};
		const options = { catalogUrl, publicDirectory, cacheDirectory, fetcher, concurrency: 1 };
		const first = await mirrorChartAssets(options);
		const oldIndex = await readFile(path.join(publicDirectory, "index.json"), "utf8");
		// Lose the cached maidata file, then take the upstream down: no stale copy to republish,
		// and the chart was published before, so it must not be silently skipped.
		const maidataPath = first.index.entries[0]?.files.maidata?.path ?? "";
		await writeFile(path.join(root, "public", maidataPath), "corrupted");
		unavailable = true;
		await expect(mirrorChartAssets(options)).rejects.toThrow("Failed to mirror 1 chart asset");
		expect(await readFile(path.join(publicDirectory, "index.json"), "utf8")).toBe(oldIndex);
	});

	it("refuses to publish an empty index when every chart is skipped", async () => {
		const root = await mkdtemp(path.join(tmpdir(), "maimaid-chart-asset-empty-"));
		const publicDirectory = path.join(root, "public", "chart-assets");
		const cacheDirectory = path.join(root, "cache");
		const catalogUrl = "https://catalog.test/index.json";
		const fetcher: typeof fetch = async (url) => {
			if (url === catalogUrl)
				return response({
					entries: [
						{
							slug: "30",
							versionid: 21,
							title: "Song",
							files: {
								maidata: "https://astrodx-charts-alice.saop.cc/21/30/maidata.txt",
								audio: "https://astrodx-charts.saop.cc/21/30/track.mp3",
							},
						},
					],
				});
			return new Response("error code: 1033", { status: 530 });
		};
		const warn = vi.spyOn(console, "warn").mockImplementation(() => {});
		try {
			await expect(mirrorChartAssets({ catalogUrl, publicDirectory, cacheDirectory, fetcher, concurrency: 1 })).rejects.toThrow(
				"empty chart asset index",
			);
		} finally {
			warn.mockRestore();
		}
		await expect(stat(path.join(publicDirectory, "index.json"))).rejects.toThrow();
	});

	it("publishes the served bytes when the catalog declares a stale size", async () => {
		const root = await mkdtemp(path.join(tmpdir(), "maimaid-chart-asset-drift-"));
		const publicDirectory = path.join(root, "public", "chart-assets");
		const cacheDirectory = path.join(root, "cache");
		const catalogUrl = "https://catalog.test/index.json";
		const maidataUrl = "https://astrodx-charts-alice.saop.cc/27/12066/maidata.txt";
		const audioUrl = "https://astrodx-charts.saop.cc/27/12066/track.mp3";
		const maidata = "&title=Song;\n";
		const audio = "served audio bytes";
		let audioGets = 0;
		const fetcher: typeof fetch = async (url, init) => {
			if (url === catalogUrl)
				return response({
					entries: [
						{
							slug: "12066",
							versionid: 27,
							title: "Song",
							file_bytes: { maidata: 1, audio: 1 },
							files: { maidata: maidataUrl, audio: audioUrl },
						},
					],
				});
			const body = url === maidataUrl ? maidata : audio;
			const headers = {
				etag: `"${url === maidataUrl ? "m1" : "a1"}"`,
				"content-length": String(Buffer.byteLength(body)),
			};
			if ((init?.method ?? "GET") === "HEAD") return response("", headers);
			if (url === audioUrl) audioGets += 1;
			return response(body, headers);
		};
		const warn = vi.spyOn(console, "warn").mockImplementation(() => {});
		try {
			const options = { catalogUrl, publicDirectory, cacheDirectory, fetcher, concurrency: 1 };
			const first = await mirrorChartAssets(options);
			expect(first.index.entries[0]?.files.audio?.size).toBe(Buffer.byteLength(audio));
			expect(warn).toHaveBeenCalledWith(expect.stringContaining(`catalog size drift for ${audioUrl}`));

			const firstAudioGets = audioGets;
			await mirrorChartAssets(options);
			expect(audioGets).toBe(firstAudioGets);
			await verifyChartAssets({ publicDirectory });
		} finally {
			warn.mockRestore();
		}
	});

	it("rejects a transfer that is shorter than the served HTTP length", async () => {
		const root = await mkdtemp(path.join(tmpdir(), "maimaid-chart-asset-truncated-"));
		const publicDirectory = path.join(root, "public", "chart-assets");
		const cacheDirectory = path.join(root, "cache");
		const catalogUrl = "https://catalog.test/index.json";
		const maidataUrl = "https://astrodx-charts-alice.saop.cc/21/30/maidata.txt";
		const audioUrl = "https://astrodx-charts.saop.cc/21/30/track.mp3";
		const maidata = "&title=Song;\n";
		const fetcher: typeof fetch = async (url, init) => {
			if (url === catalogUrl)
				return response({
					entries: [{ slug: "30", versionid: 21, title: "Song", files: { maidata: maidataUrl, audio: audioUrl } }],
				});
			const headers =
				url === maidataUrl
					? { etag: '"m1"', "content-length": String(Buffer.byteLength(maidata)) }
					: { etag: '"a1"', "content-length": "10" };
			if ((init?.method ?? "GET") === "HEAD") return response("", headers);
			return response(url === maidataUrl ? maidata : "short", headers);
		};
		await expect(mirrorChartAssets({ catalogUrl, publicDirectory, cacheDirectory, fetcher, concurrency: 1 })).rejects.toThrow(
			"Chart asset byte count mismatch",
		);
	});

	it("publishes CBR audio without its Xing/Info frame", async () => {
		const root = await mkdtemp(path.join(tmpdir(), "maimaid-chart-asset-seekable-"));
		const publicDirectory = path.join(root, "public", "chart-assets");
		const cacheDirectory = path.join(root, "cache");
		const catalogUrl = "https://catalog.test/index.json";
		const maidataUrl = "https://astrodx-charts-alice.saop.cc/21/30/maidata.txt";
		const audioUrl = "https://astrodx-charts.saop.cc/21/30/track.mp3";
		const maidata = "&title=Song;\n";
		const frame = (marker: number, metadata?: string) => {
			const bytes = Buffer.alloc(768, marker);
			bytes[0] = 0xff;
			bytes[1] = 0xfb;
			bytes[2] = 0xd4;
			bytes[3] = 0x00;
			if (metadata) bytes.write(metadata, 36, "latin1");
			return bytes;
		};
		const tag = Buffer.alloc(110);
		tag.write("ID3", 0, "latin1");
		tag[6] = 0;
		tag[7] = 0;
		tag[8] = 0;
		tag[9] = 100;
		const metadata = frame(0x11, "Info");
		const audio = Buffer.concat([frame(0x22), frame(0x33)]);
		const published = Buffer.concat([tag, audio]);
		const source = Buffer.concat([tag, metadata, audio]);
		const bytesResponse = (body: Buffer, headers: Record<string, string>) =>
			new Response(new Uint8Array(body), { status: 200, headers });
		const fetcher: typeof fetch = async (url, init) => {
			if (url === catalogUrl)
				return response({
					entries: [{ slug: "30", versionid: 21, title: "Song", files: { maidata: maidataUrl, audio: audioUrl } }],
				});
			const body = url === maidataUrl ? Buffer.from(maidata) : source;
			const headers = { etag: `"${url === maidataUrl ? "m1" : "a1"}"`, "content-length": String(body.length) };
			if ((init?.method ?? "GET") === "HEAD") return response("", headers);
			return bytesResponse(body, headers);
		};
		const result = await mirrorChartAssets({
			catalogUrl,
			publicDirectory,
			cacheDirectory,
			fetcher,
			concurrency: 1,
		});
		const entry = result.index.entries[0]?.files.audio;
		expect(entry?.path).toMatch(/\.mp3$/u);
		expect(entry?.sha256).toBe(createHash("sha256").update(published).digest("hex"));
		expect(entry?.size).toBe(published.length);
		await verifyChartAssets({ publicDirectory });
	});
});

describe("SimaiHub chart asset supplement", () => {
	const apiUrl = "https://simaihub.dev";
	const archiveUrl = "https://storage-cdn.simaihub.dev/30/base.zip";
	const adxMaidataUrl = "https://astrodx-charts-alice.saop.cc/21/30/maidata.txt";
	const adxAudioUrl = "https://astrodx-charts.saop.cc/21/30/track.mp3";

	it("replaces an unavailable ADX asset from a SimaiHub archive and reuses both caches", async () => {
		const root = await mkdtemp(path.join(tmpdir(), "maimaid-simaihub-fallback-"));
		const publicDirectory = path.join(root, "public", "chart-assets");
		const cacheDirectory = path.join(root, "cache");
		const catalogPath = path.join(root, "catalog.json");
		await writeFile(
			catalogPath,
			JSON.stringify({
				entries: [
					{
						slug: "30",
						versionid: 21,
						title: "Song",
						files: { maidata: adxMaidataUrl, audio: adxAudioUrl },
					},
				],
			}),
		);
		const simaiHubMaidata = "&title=Song\n&inote_1=(120)E\n";
		const simaiHubAudio = "simaihub audio bytes";
		const adxAudio = "adx audio bytes";
		const archive = createZip([
			{ name: "maidata.txt", data: simaiHubMaidata },
			{ name: "track.mp3", data: simaiHubAudio },
		]);
		let archiveGets = 0;
		let archiveDown = false;
		const fetcher: typeof fetch = async (url, init) => {
			const target = String(url);
			const method = init?.method ?? "GET";
			if (target === `${apiUrl}/api/charts`) {
				return response([{ music_id: 30, name: "Song", has_base: true }]);
			}
			if (target === `${apiUrl}/api/chart/30/download`) {
				expect(method).toBe("POST");
				expect(JSON.parse(String(init?.body))).toEqual({ pv: false });
				return response({ base_url: archiveUrl, pv_url: null });
			}
			if (target === archiveUrl) {
				if (archiveDown) return new Response("error code: 1033", { status: 530 });
				const headers = {
					etag: '"zip-v1"',
					"last-modified": "Wed, 18 Nov 2026 06:29:02 GMT",
					"content-length": String(archive.length),
				};
				if (method === "HEAD") return response("", headers);
				archiveGets += 1;
				return new Response(new Uint8Array(archive), { status: 200, headers });
			}
			if (target === adxMaidataUrl) return new Response("error code: 1033", { status: 530 });
			if (target === adxAudioUrl) {
				const headers = { etag: '"audio-v1"', "content-length": String(Buffer.byteLength(adxAudio)) };
				if (method === "HEAD") return response("", headers);
				return response(adxAudio, headers);
			}
			throw new Error(`Unexpected request: ${method} ${target}`);
		};
		const options = {
			catalogPath,
			simaiHubApiUrl: apiUrl,
			publicDirectory,
			cacheDirectory,
			fetcher,
			concurrency: 1,
			prepareAudio: async (bytes: Buffer) => bytes,
		};

		const first = await mirrorChartAssets(options);
		expect(first.index.entries.map((entry) => entry.id)).toEqual([30]);
		expect(first.index.entries[0]?.files.maidata?.sourceUrl).toBe(`${apiUrl}/api/chart/30#maidata.txt`);
		expect(first.index.entries[0]?.files.audio?.sourceUrl).toBe(adxAudioUrl);
		expect(first.index.source.attribution).toContain("SimaiHub");
		expect(first).toMatchObject({ downloaded: 2, reused: 0, stale: 0, supplemented: 1 });
		expect(archiveGets).toBe(1);

		const second = await mirrorChartAssets(options);
		expect(second).toMatchObject({ downloaded: 0, reused: 2, stale: 0, supplemented: 1, changed: false });
		expect(archiveGets).toBe(1);

		archiveDown = true;
		const warn = vi.spyOn(console, "warn").mockImplementation(() => {});
		try {
			const third = await mirrorChartAssets(options);
			expect(third).toMatchObject({ downloaded: 0, reused: 1, stale: 1, supplemented: 1, changed: false });
			await verifyChartAssets({ publicDirectory });
		} finally {
			warn.mockRestore();
		}
	});

	it("adds SimaiHub-only charts without replacing complete ADX entries", async () => {
		const root = await mkdtemp(path.join(tmpdir(), "maimaid-simaihub-new-"));
		const publicDirectory = path.join(root, "public", "chart-assets");
		const cacheDirectory = path.join(root, "cache");
		const catalogPath = path.join(root, "catalog.json");
		await writeFile(
			catalogPath,
			JSON.stringify({
				entries: [
					{
						slug: "30",
						versionid: 21,
						title: "Existing",
						files: { maidata: adxMaidataUrl, audio: adxAudioUrl },
					},
				],
			}),
		);
		const newArchiveUrl = "https://storage-cdn.simaihub.dev/10042/base.zip";
		const newArchive = createZip([
			{ name: "maidata.txt", data: "&title=New\n&inote_1=(150)E\n" },
			{ name: "track.mp3", data: "new audio" },
		]);
		let newArchiveGets = 0;
		const fetcher: typeof fetch = async (url, init) => {
			const target = String(url);
			const method = init?.method ?? "GET";
			if (target === `${apiUrl}/api/charts`) {
				return response([
					{ music_id: 30, name: "Existing", has_base: true },
					{ music_id: 10042, name: "New", has_base: true },
					{ music_id: 10043, name: "No base", has_base: false },
				]);
			}
			if (target === `${apiUrl}/api/chart/10042/download`) return response({ base_url: newArchiveUrl, pv_url: null });
			if (target === newArchiveUrl) {
				const headers = { etag: '"new-v1"', "content-length": String(newArchive.length) };
				if (method === "HEAD") return response("", headers);
				newArchiveGets += 1;
				return new Response(new Uint8Array(newArchive), { status: 200, headers });
			}
			const body = target === adxMaidataUrl ? "&title=Existing\n" : "adx audio";
			const headers = {
				etag: `"${target === adxMaidataUrl ? "m" : "a"}-v1"`,
				"content-length": String(Buffer.byteLength(body)),
			};
			if (method === "HEAD") return response("", headers);
			return response(body, headers);
		};
		const options = {
			catalogPath,
			simaiHubApiUrl: apiUrl,
			publicDirectory,
			cacheDirectory,
			fetcher,
			concurrency: 1,
			prepareAudio: async (bytes: Buffer) => bytes,
		};

		const first = await mirrorChartAssets(options);
		expect(first.index.entries.map((entry) => entry.id)).toEqual([30, 10042]);
		expect(first.index.entries[0]?.files.audio?.sourceUrl).toBe(adxAudioUrl);
		expect(first.index.entries[1]?.files.audio?.sourceUrl).toBe(`${apiUrl}/api/chart/10042#track.mp3`);
		expect(first).toMatchObject({ downloaded: 4, supplemented: 2 });
		expect(newArchiveGets).toBe(1);

		const second = await mirrorChartAssets(options);
		expect(second).toMatchObject({ downloaded: 0, reused: 4, supplemented: 2, changed: false });
		expect(newArchiveGets).toBe(1);
		await verifyChartAssets({ publicDirectory });
	});

	it("keeps the ADX-only build when the SimaiHub chart list is unavailable", async () => {
		const root = await mkdtemp(path.join(tmpdir(), "maimaid-simaihub-outage-"));
		const publicDirectory = path.join(root, "public", "chart-assets");
		const cacheDirectory = path.join(root, "cache");
		const catalogPath = path.join(root, "catalog.json");
		await writeFile(
			catalogPath,
			JSON.stringify({
				entries: [
					{
						slug: "30",
						versionid: 21,
						title: "Song",
						files: { maidata: adxMaidataUrl, audio: adxAudioUrl },
					},
				],
			}),
		);
		const fetcher: typeof fetch = async (url, init) => {
			const target = String(url);
			if (target === `${apiUrl}/api/charts`) return new Response("unavailable", { status: 503 });
			const body = target === adxMaidataUrl ? "&title=Song\n" : "adx audio";
			const headers = {
				etag: `"${target === adxMaidataUrl ? "maidata" : "audio"}"`,
				"content-length": String(Buffer.byteLength(body)),
			};
			if ((init?.method ?? "GET") === "HEAD") return response("", headers);
			return response(body, headers);
		};
		const warn = vi.spyOn(console, "warn").mockImplementation(() => {});
		try {
			const result = await mirrorChartAssets({
				catalogPath,
				simaiHubApiUrl: apiUrl,
				publicDirectory,
				cacheDirectory,
				fetcher,
				concurrency: 1,
				prepareAudio: async (bytes: Buffer) => bytes,
			});
			expect(result).toMatchObject({ downloaded: 2, supplemented: 0 });
			expect(result.index.source.attribution).not.toContain("SimaiHub");
			expect(warn).toHaveBeenCalledWith(expect.stringContaining("SimaiHub chart list unavailable"));
		} finally {
			warn.mockRestore();
		}
		await verifyChartAssets({ publicDirectory });
	});
});
