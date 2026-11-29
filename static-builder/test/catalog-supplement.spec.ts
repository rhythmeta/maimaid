import { describe, expect, it } from "vitest";
import { mergeArcadeSongsCatalog } from "../src/catalog-supplement.js";

type Sheet = Record<string, unknown>;
type Song = Record<string, unknown> & { songId: string; sheets: Sheet[] };

const chart = (fields: Sheet = {}): Sheet => ({ type: "dx", difficulty: "master", level: "13", ...fields });
const song = (songId: string, sheets = [chart()], fields: Record<string, unknown> = {}): Song => ({
	songId,
	title: songId,
	sheets,
	...fields,
});
const songsFrom = (dataJson: Record<string, unknown>): Song[] => dataJson.songs as Song[];

describe("mergeArcadeSongsCatalog", () => {
	it("adds new songs and charts while preserving primary identities, ordering, and authoritative values", () => {
		const primary = {
			updateTime: "2026-11-21T07:00:22Z",
			songs: [
				song("Existing", [
					chart({
						internalId: 12345,
						level: "13+",
						levelValue: 13.6,
						internalLevel: "13.9",
						internalLevelValue: 13.9,
						multiverInternalLevelValue: { CiRCLE: 13.8, "CiRCLE PLUS": 13.9 },
						regions: { jp: true, intl: false, cn: false },
						isSpecial: false,
						noteCounts: { tap: 0, total: 500 },
					}),
				]),
				song("Second"),
			],
		};
		const supplement = {
			updateTime: "2026-11-27T01:18:30Z",
			songs: [
				song("New"),
				song("Existing", [
					chart({
						internalId: 54321,
						level: "14",
						levelValue: 14,
						internalLevel: "14.2",
						internalLevelValue: 14.2,
						multiverInternalLevelValue: { CiRCLE: 14.1 },
						regions: { jp: false, intl: true, cn: true },
						isSpecial: true,
						noteCounts: { tap: 20, total: 600 },
					}),
					chart({ difficulty: "remaster", level: "14+" }),
				]),
			],
		};

		const result = mergeArcadeSongsCatalog(primary, supplement);
		const songs = songsFrom(result.dataJson);

		expect(songs.map((item) => item.songId)).toEqual(["Existing", "Second", "New"]);
		expect(songs[0].sheets.map((item) => item.difficulty)).toEqual(["master", "remaster"]);
		expect(songs[0].sheets[0]).toEqual(primary.songs[0].sheets[0]);
		expect(result.dataJson.updateTime).toBe(primary.updateTime);
		expect(result.stats).toEqual({
			supplementalSongCount: 2,
			supplementalChartCount: 3,
			matchedSongCount: 1,
			addedSongCount: 1,
			addedChartCount: 2,
			skippedRetiredSongCount: 0,
			skippedRetiredChartCount: 0,
		});
	});

	it("fills nested missing values without replacing zero, false, or primary arrays", () => {
		const result = mergeArcadeSongsCatalog(
			{
				songs: [
					song(
						"Existing",
						[
							chart({
								noteDesigner: null,
								noteCounts: { tap: 0, hold: null },
								regions: { jp: false },
								regionOverrides: { intl: { noteDesigner: "", noteCounts: { total: null } } },
							}),
						],
						{ artist: "", bpm: null, searchAcronyms: ["OLD"] },
					),
				],
			},
			{
				songs: [
					song(
						"Existing",
						[
							chart({
								noteDesigner: "Designer",
								noteCounts: { tap: 100, hold: 10, total: 110 },
								regions: { jp: true, intl: true },
								regionOverrides: { intl: { noteDesigner: "Intl Designer", noteCounts: { total: 105 } } },
							}),
						],
						{ artist: "Artist", bpm: 180, searchAcronyms: ["NEW"], comment: null },
					),
				],
			},
		);
		const [merged] = songsFrom(result.dataJson);

		expect(merged).toMatchObject({ artist: "Artist", bpm: 180, searchAcronyms: ["OLD"] });
		expect(merged.sheets[0]).toMatchObject({
			noteDesigner: "Designer",
			noteCounts: { tap: 0, hold: 10, total: 110 },
			regions: { jp: false, intl: true },
			regionOverrides: { intl: { noteDesigner: "Intl Designer", noteCounts: { total: 105 } } },
		});
		expect(merged).not.toHaveProperty("comment");
	});

	it.each([
		{ retained: { level: "13+" }, incoming: { level: "14", levelValue: 14 }, absent: "levelValue" },
		{ retained: { level: null, levelValue: 13.6 }, incoming: { level: "14", levelValue: 14 }, absent: "level" },
		{
			retained: { internalLevel: "13.9" },
			incoming: { internalLevel: "14.2", internalLevelValue: 14.2 },
			absent: "internalLevelValue",
		},
		{
			retained: { internalLevelValue: 13.9 },
			incoming: { internalLevel: "14.2", internalLevelValue: 14.2 },
			absent: "internalLevel",
		},
		{
			retained: { internalLevelValue: 0 },
			incoming: { internalLevel: "14.2", internalLevelValue: 14.2 },
			absent: "internalLevel",
		},
	])("keeps level representations coherent when the primary retains $retained", ({ retained, incoming, absent }) => {
		const primarySheet = chart(retained);
		const result = mergeArcadeSongsCatalog(
			{ songs: [song("Existing", [primarySheet])] },
			{ songs: [song("Existing", [chart(incoming)])] },
		);
		const merged = songsFrom(result.dataJson)[0].sheets[0];

		expect(merged).toMatchObject(retained);
		expect(merged[absent]).toBe(primarySheet[absent]);
	});

	it("fills both constant representations together, including in regional overrides", () => {
		const incoming = {
			internalLevel: "13.9",
			internalLevelValue: 13.9,
			regionOverrides: { intl: { level: "13+", levelValue: 13.6, internalLevel: "13.8", internalLevelValue: 13.8 } },
		};
		const result = mergeArcadeSongsCatalog(
			{ songs: [song("Existing", [chart({ internalLevel: null, internalLevelValue: null, regionOverrides: { intl: {} } })])] },
			{ songs: [song("Existing", [chart(incoming)])] },
		);

		expect(songsFrom(result.dataJson)[0].sheets[0]).toMatchObject(incoming);
	});

	it("matches exact song IDs without conflating equal titles or normalizing fullwidth spaces", () => {
		const result = mergeArcadeSongsCatalog(
			{ songs: [song("First", [chart()], { title: "Same Title" }), song("A B")] },
			{
				songs: [
					song("Second", [chart({ difficulty: "expert" })], { title: "Same Title" }),
					song("A\u3000B", [chart({ difficulty: "expert" })]),
					song("First", [chart({ noteDesigner: "Designer" })], { title: "Renamed Title" }),
				],
			},
		);
		const songs = songsFrom(result.dataJson);

		expect(songs.map((item) => item.songId)).toEqual(["First", "A B", "Second", "A\u3000B"]);
		expect(songs[0]).toMatchObject({ title: "Same Title", sheets: [{ noteDesigner: "Designer" }] });
		expect(songs[1].sheets).toHaveLength(1);
		expect(result.stats.matchedSongCount).toBe(1);
	});

	it("matches standard and double-player utage aliases while preserving distinct utage markers", () => {
		const result = mergeArcadeSongsCatalog(
			{
				songs: [
					song("Existing", [
						chart({ type: "std", internalId: 123 }),
						chart({ type: "utage2p", difficulty: "【協】", internalId: 456 }),
					]),
				],
			},
			{
				songs: [
					song("Existing", [
						chart({ type: "standard", noteDesigner: "Standard Designer" }),
						chart({ type: "utage", difficulty: "【協】", noteDesigner: "Utage Designer" }),
						chart({ type: "utage", difficulty: "【奏】" }),
					]),
				],
			},
		);
		const sheets = songsFrom(result.dataJson)[0].sheets;

		expect(sheets).toEqual([
			chart({ type: "std", internalId: 123, noteDesigner: "Standard Designer" }),
			chart({ type: "utage2p", difficulty: "【協】", internalId: 456, noteDesigner: "Utage Designer" }),
			chart({ type: "utage", difficulty: "【奏】" }),
		]);
		expect(result.stats.addedChartCount).toBe(1);
	});

	it("gives new songs and appended charts their parent version while retaining explicit chart versions", () => {
		const result = mergeArcadeSongsCatalog(
			{ songs: [song("Existing", [chart()], { version: "MAGiCAL" })] },
			{
				songs: [
					song("Existing", [chart({ difficulty: "expert" })], { version: "MAGiCAL" }),
					song("New", [chart(), chart({ difficulty: "remaster", version: "Future" })], { version: "MAGiCAL" }),
				],
			},
		);
		const songs = songsFrom(result.dataJson);

		expect(songs[0].sheets[1].version).toBe("MAGiCAL");
		expect(songs[1].sheets.map((item) => item.version)).toEqual(["MAGiCAL", "Future"]);
	});

	it("uses the existing parent version when an appended chart and its supplemental song omit it", () => {
		const result = mergeArcadeSongsCatalog(
			{ songs: [song("Existing", [chart()], { version: "MAGiCAL" })] },
			{ songs: [song("Existing", [chart({ difficulty: "expert" })])] },
		);

		expect(songsFrom(result.dataJson)[0].sheets[1].version).toBe("MAGiCAL");
	});

	it("adds metadata identities, fills their missing fields, and orders versions by release date", () => {
		const result = mergeArcadeSongsCatalog(
			{
				songs: [],
				categories: [{ category: "Existing", name: "Primary" }],
				versions: [
					{ version: "Early", releaseDate: "2025-01-01", abbr: "E" },
					{ version: "Late", releaseDate: "2026-09-17" },
				],
				types: [{ type: "dx", name: "DX" }],
			},
			{
				songs: [song("New")],
				categories: [{ category: "Existing", name: "Supplement", icon: "icon.png" }, { category: "New" }],
				versions: [
					{ version: "Late", releaseDate: "2026-09-17", abbr: "L" },
					{ version: "Middle", releaseDate: "2026-03-19", abbr: "M" },
				],
				types: [{ type: "utage", name: "宴" }],
				difficulties: [{ difficulty: "master", name: "MASTER" }],
				regions: [{ region: "jp", name: "日本版" }],
			},
		);

		expect(result.dataJson.categories).toEqual([
			{ category: "Existing", name: "Primary", icon: "icon.png" },
			{ category: "New" },
		]);
		expect(result.dataJson.versions).toEqual([
			{ version: "Early", releaseDate: "2025-01-01", abbr: "E" },
			{ version: "Middle", releaseDate: "2026-03-19", abbr: "M" },
			{ version: "Late", releaseDate: "2026-09-17", abbr: "L" },
		]);
		expect(result.dataJson.types).toEqual([
			{ type: "dx", name: "DX" },
			{ type: "utage", name: "宴" },
		]);
		expect(result.dataJson.difficulties).toEqual([{ difficulty: "master", name: "MASTER" }]);
		expect(result.dataJson.regions).toEqual([{ region: "jp", name: "日本版" }]);
	});

	it("does not mutate either input when filling nested records or sorting versions", () => {
		const primary = {
			songs: [song("Existing", [chart({ noteCounts: { tap: 0 }, regionOverrides: { intl: {} } })])],
			versions: [{ version: "Late", releaseDate: "2026-09-17" }],
		};
		const supplement = {
			songs: [
				song("Existing", [
					chart({ noteCounts: { tap: 20, hold: 10 }, regionOverrides: { intl: { noteDesigner: "Designer" } } }),
				]),
			],
			versions: [{ version: "Early", releaseDate: "2026-03-19" }],
		};
		const primaryBefore = structuredClone(primary);
		const supplementBefore = structuredClone(supplement);

		mergeArcadeSongsCatalog(primary, supplement);

		expect(primary).toEqual(primaryBefore);
		expect(supplement).toEqual(supplementBefore);
	});

	it.each([
		null,
		[],
		{},
		{ songs: [] },
		{ songs: [null] },
		{ songs: [{ songId: "", sheets: [] }] },
		{ songs: [{ songId: 123, sheets: [] }] },
		{ songs: [{ songId: "Missing Sheets" }] },
		{ songs: [{ songId: "Invalid Sheet", sheets: [null] }] },
		{ songs: [{ songId: "Invalid Sheet", sheets: [{ difficulty: "master", level: "13" }] }] },
		{ songs: [{ songId: "Invalid Sheet", sheets: [chart({ difficulty: "" })] }] },
		{ songs: [{ songId: "Invalid Sheet", sheets: [chart({ level: 13 })] }] },
		{ songs: [song("Duplicate"), song("Duplicate")] },
	])("rejects malformed supplemental payloads: %j", (supplement) => {
		expect(() => mergeArcadeSongsCatalog({ songs: [] }, supplement)).toThrow();
	});
});
