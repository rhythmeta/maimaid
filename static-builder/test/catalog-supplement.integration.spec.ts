import { afterEach, describe, expect, it, vi } from "vitest";
import { composeBundlePayload, type StaticSourceTarget } from "../src/bundle.js";

const dataUrl = "https://example.com/dxdata.json";
const arcadeUrl = "https://dp4p6x0xfi5o9.cloudfront.net/maimai/data.json";
const lxnsUrl = "https://example.com/lxns-song-list.json";
const sources: StaticSourceTarget[] = [
	{ category: "data_json", activeUrl: dataUrl, fallbackUrls: [] },
	{ category: "arcade_songs", activeUrl: arcadeUrl, fallbackUrls: [] },
	{ category: "lxns_song_list", activeUrl: lxnsUrl, fallbackUrls: [] },
];

const dxdata = {
	updateTime: "2026-08-15T00:00:00Z",
	versions: [{ version: "CiRCLE PLUS", abbr: "CiRCLE+ (廻)", releaseDate: "2026-03-19" }],
	songs: [
		{
			songId: "Existing Song",
			title: "Existing Song",
			artist: "Artist",
			sheets: [
				{
					type: "std",
					difficulty: "master",
					version: "CiRCLE PLUS",
					level: "14",
					internalId: 10,
					internalLevelValue: 14.2,
					regions: { jp: true, cn: false },
				},
			],
		},
	],
};

const arcade = {
	versions: dxdata.versions,
	songs: [
		{
			songId: "Existing Song",
			title: "Existing Song",
			artist: "Artist",
			sheets: [
				{
					type: "std",
					difficulty: "master",
					version: "CiRCLE PLUS",
					level: "14",
					internalId: 10,
					internalLevelValue: 14.1,
					regions: { jp: true, cn: true },
				},
				{
					type: "std",
					difficulty: "remaster",
					version: "CiRCLE PLUS",
					level: "14+",
					internalId: 10,
					regions: { jp: true, cn: true },
				},
			],
		},
		{
			songId: "New Song",
			title: "New Song",
			artist: "New Artist",
			imageName: "new-cover.png",
			sheets: [
				{
					type: "dx",
					difficulty: "master",
					version: "CiRCLE PLUS",
					level: "13+",
					internalId: 2000,
					regions: { jp: true, cn: false },
				},
			],
		},
		{
			songId: "[協]Utage Song",
			title: "[協]Utage Song",
			artist: "Utage Artist",
			version: "CiRCLE PLUS",
			sheets: [
				{
					type: "utage2p",
					difficulty: "【協】",
					level: "13+",
					internalId: 100010,
					regions: { jp: true, cn: false },
				},
			],
		},
	],
};

const lxns = {
	songs: [
		{
			id: 10,
			title: "Existing Song",
			artist: "Artist",
			difficulties: { standard: [{ difficulty: 3 }] },
		},
		{
			id: 2000,
			title: "New Song",
			artist: "New Artist",
			difficulties: { dx: [{ difficulty: 3 }] },
		},
		{
			id: 100010,
			title: "[協]Utage Song",
			artist: "Utage Artist",
			difficulties: { utage: [{ kanji: "協" }] },
		},
	],
};

type Catalog = {
	songs: Array<{
		songId: string;
		version?: string;
		sheets: Array<{
			type: string;
			difficulty: string;
			version?: string;
			levelValue?: number;
			internalLevelValue?: number;
			regions: { jp: boolean; cn: boolean };
		}>;
	}>;
};

const mockSources = (supplement: unknown = arcade, supplementStatus = 200) => {
	vi.spyOn(globalThis, "fetch").mockImplementation(async (input) => {
		const url = String(input);
		if (![dataUrl, arcadeUrl, lxnsUrl].includes(url)) {
			throw new Error(`Unexpected source: ${url}`);
		}
		const payload = url === dataUrl ? dxdata : url === lxnsUrl ? lxns : supplement;
		return new Response(JSON.stringify(payload), {
			status: url === arcadeUrl ? supplementStatus : 200,
			headers: { "content-type": "application/json" },
		});
	});
};

describe("arcade-songs bundle composition", () => {
	afterEach(() => {
		vi.restoreAllMocks();
	});

	it("supplements before regional validation, normalization, and provider ID resolution", async () => {
		mockSources();
		const resolveSelfChartFit = vi.fn(async () => ({ payload: {}, meta: {} }));
		const result = await composeBundlePayload(sources, resolveSelfChartFit);
		const resources = result.payload.resources as Record<string, unknown>;
		const catalog = resources.data_json as Catalog;

		expect(catalog.songs.map((song) => song.songId)).toEqual(["Existing Song", "New Song", "[協]Utage Song"]);
		expect(catalog.songs[0]?.sheets).toEqual([
			expect.objectContaining({
				type: "std",
				difficulty: "master",
				internalLevelValue: 14.2,
				regions: expect.objectContaining({ cn: true }),
			}),
			expect.objectContaining({
				type: "std",
				difficulty: "remaster",
				levelValue: 14.6,
				regions: expect.objectContaining({ cn: false }),
			}),
		]);
		expect(catalog.songs[1]?.sheets[0]).toMatchObject({
			type: "dx",
			levelValue: 13.6,
			regions: { jp: true, cn: true },
		});
		expect(catalog.songs[2]).toMatchObject({
			version: "CiRCLE PLUS",
			sheets: [{ type: "utage", version: "CiRCLE PLUS", regions: { jp: true, cn: true } }],
		});
		expect(resources.songid_json).toEqual([
			{ id: 10, name: "Existing Song" },
			{ id: 12000, name: "New Song" },
			{ id: 100010, name: "[協]Utage Song" },
		]);
		expect(resolveSelfChartFit).toHaveBeenCalledExactlyOnceWith({
			dataJson: catalog,
			songidJson: resources.songid_json,
		});
		expect(resources).not.toHaveProperty("arcade_songs");
		expect(resources).not.toHaveProperty("lxns_song_list");
		expect(result.sourceMeta.arcade_songs).toMatchObject({
			url: arcadeUrl,
			contentType: "application/json",
			addedSongCount: 2,
			addedChartCount: 3,
			matchedSongCount: 1,
			supplementalSongCount: 3,
			supplementalChartCount: 4,
		});
	});

	it("produces the same payload and md5 from identical source contents", async () => {
		mockSources();
		const resolveSelfChartFit = async () => ({ payload: {}, meta: {} });
		const first = await composeBundlePayload(sources, resolveSelfChartFit);
		const second = await composeBundlePayload(sources, resolveSelfChartFit);

		expect(second.payload).toEqual(first.payload);
		expect(second.md5).toBe(first.md5);
	});

	it.each([
		{ name: "an unavailable endpoint", payload: null, status: 503 },
		{ name: "an invalid catalog payload", payload: { songs: "invalid" }, status: 200 },
	])("keeps the primary catalog when the supplement has $name", async ({ payload, status }) => {
		mockSources(payload, status);
		const result = await composeBundlePayload(sources, async () => ({ payload: {}, meta: {} }));
		const baseline = await composeBundlePayload(
			sources.filter((source) => source.category !== "arcade_songs"),
			async () => ({ payload: {}, meta: {} }),
		);

		expect(result.payload).toEqual(baseline.payload);
		expect(result.md5).toBe(baseline.md5);
		expect(result.sourceMeta.arcade_songs).toMatchObject({ error: expect.any(String) });
		expect((result.sourceMeta.arcade_songs as { error: string }).error.length).toBeGreaterThan(0);
		expect(result.payload.resources).not.toHaveProperty("arcade_songs");
	});
});
