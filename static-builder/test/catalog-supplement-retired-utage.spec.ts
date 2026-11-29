import { describe, expect, it } from "vitest";
import { normalizeDxDataCatalog } from "../src/bundle.js";
import { mergeArcadeSongsCatalog } from "../src/catalog-supplement.js";

type SheetFixture = {
	type: string;
	difficulty: string;
	level: string;
	version?: string;
	releaseDate?: string;
	comment?: string;
	internalId?: number;
	noteDesigner?: string;
	regions?: unknown;
};

type SongFixture = {
	songId: string;
	title: string;
	artist: string;
	version?: string;
	releaseDate?: string;
	comment?: string;
	sheets: SheetFixture[];
};

const retiredRegions = { jp: false, intl: false, usa: false, cn: false };
const activeRegions = { jp: true, intl: true, usa: true, cn: false };

const currentSong = (
	songId: string,
	title: string,
	artist: string,
	difficulty: string,
	version: string,
	releaseDate: string,
	level: string,
	comment: string,
): SongFixture => ({
	songId,
	title,
	artist,
	sheets: [{ type: "utage", difficulty, version, releaseDate, level, comment, regions: activeRegions }],
});

const retiredSong = (
	songId: string,
	title: string,
	artist: string,
	difficulty: string,
	version: string,
	releaseDate: string,
	comment: string,
): SongFixture => ({
	songId,
	title,
	artist,
	version,
	releaseDate,
	comment,
	sheets: [{ type: "utage", difficulty, level: "*", regions: retiredRegions }],
});

describe("retired supplementary utage", () => {
	it("excludes all six retired Wonderland variants while preserving the five current variants", () => {
		const artist = "「童話」は、全て「戦記」だった";
		const variants = ["BASIC", "ADVANCED", "EXPERT", "MASTER", "Re:MASTER"];
		const primary = {
			songs: variants.map((variant, index) =>
				currentSong(
					`[宴]Wonderland Wars　オープニング (${variant})`,
					"[宴]Wonderland Wars　オープニング",
					artist,
					"【宴】",
					"CiRCLE PLUS",
					"2026-04-01",
					`${10 + index}?`,
					"BASIC（当時は宴という枠が無かった）",
				),
			),
		};
		const supplement = {
			songs: ["EASY", ...variants].map((variant) =>
				retiredSong(
					`(宴) Wonderland Wars オープニング (${variant})`,
					"Wonderland Wars オープニング",
					artist,
					"【宴】",
					"FiNALE",
					"2019-04-01",
					`${variant}(当時は宴という枠が)`,
				),
			),
		};

		const result = mergeArcadeSongsCatalog(primary, supplement);

		expect(result.dataJson).toEqual(primary);
		expect(result.stats).toMatchObject({
			addedSongCount: 0,
			addedChartCount: 0,
			matchedSongCount: 0,
			skippedRetiredSongCount: 6,
			skippedRetiredChartCount: 6,
		});
	});

	it("excludes the five retired Garakuta arrangements without enriching their renamed rereleases", () => {
		const arrangements = [
			{ number: 1, marker: "J", comment: "Jackの現代風アレンジ版", version: "BUDDiES PLUS" },
			{ number: 2, marker: "は", comment: "はっぴーの若干ストイック気味版", version: "BUDDiES" },
			{ number: 3, marker: "r", comment: "rioNのスライド筋マシマシ版", version: "BUDDiES PLUS" },
			{ number: 4, marker: "玉", comment: "玉子豆腐のチュウニリスペクト版", version: "BUDDiES PLUS" },
			{ number: 5, marker: "某", comment: "パリピS氏のやべーやつ版", version: "BUDDiES PLUS" },
		];
		const primary = {
			songs: arrangements.map(({ marker, comment, version }) =>
				currentSong(
					`[${marker}]Garakuta Doll Play`,
					`[${marker}]Garakuta Doll Play`,
					"t+pazolite",
					`【${marker}】`,
					version,
					marker === "は" ? "2023-12-25" : "2024-03-21",
					marker === "玉" || marker === "某" ? "14+?" : "14?",
					comment,
				),
			),
		};
		const supplement = {
			songs: arrangements.map(({ number, comment }) =>
				retiredSong(
					`(宴) Garakuta Doll Play (${number})`,
					"Garakuta Doll Play",
					"t+pazolite",
					"【宴】",
					number === 1 ? "MiLK PLUS" : "MiLK",
					number === 1 ? "2018-06-22" : "2018-04-01",
					comment,
				),
			),
		};

		const result = mergeArcadeSongsCatalog(primary, supplement);

		expect(result.dataJson).toEqual(primary);
		expect(result.stats).toMatchObject({
			addedSongCount: 0,
			addedChartCount: 0,
			skippedRetiredSongCount: 5,
			skippedRetiredChartCount: 5,
		});
	});

	it.each([
		{
			title: "Love You",
			artist: "Q;indivi [cover]",
			marker: "協",
			version: "BUDDiES",
			date: "2023-09-14",
			level: "12?",
			comment: "リア充専用譜面だよ！リア充向けだってば！",
			oldVersion: "MURASAKi PLUS",
			oldDate: "2017-12-05",
			oldComment: "リア充（２人）譜面 ○は左の人☆は右の人",
		},
		{
			title: "Oshama Scramble!",
			artist: "t+pazolite",
			marker: "宴",
			version: "BUDDiES",
			date: "2023-10-12",
			level: "13?",
			comment: "Let's Party Night !",
			oldVersion: "MURASAKi",
			oldDate: "2017-03-09",
			oldComment: "Let's Party Night!",
		},
		{
			title: "Oshama Scramble! (Cranky Remix)",
			artist: "Cranky",
			marker: "宴",
			version: "BUDDiES PLUS",
			date: "2024-05-24",
			level: "14+?",
			comment: "ぼくらのかんがえたさいきょうのまいまい",
			oldVersion: "FiNALE",
			oldDate: "2018-12-13",
			oldComment: "ぼくらのかんがえたさいきょうのまいまい",
		},
	])("does not leak historical metadata into the revived $title chart", (fixture) => {
		const { title, artist, marker, version, date, level, comment, oldVersion, oldDate, oldComment } = fixture;
		const primary = {
			songs: [
				currentSong(`[${marker}]${title}`, `[${marker}]${title}`, artist, `【${marker}】`, version, date, level, comment),
			],
		};
		const supplement = {
			songs: [retiredSong(`(宴) ${title}`, title, artist, `【${marker}】`, oldVersion, oldDate, oldComment)],
		};

		const result = mergeArcadeSongsCatalog(primary, supplement);
		const normalized = normalizeDxDataCatalog(result.dataJson);

		expect(result.dataJson).toEqual(primary);
		expect((normalized.songs as SongFixture[])[0]).toMatchObject({
			songId: `[${marker}]${title}`,
			version,
			releaseDate: date,
			sheets: [{ type: "utage", difficulty: `【${marker}】`, version, releaseDate: date, level, comment }],
		});
		expect((normalized.songs as SongFixture[])[0]).not.toHaveProperty("comment");
	});

	it("adds an active missing arrangement despite another marker sharing its base title", () => {
		const primarySong = currentSong(
			"[は]Garakuta Doll Play",
			"[は]Garakuta Doll Play",
			"t+pazolite",
			"【は】",
			"BUDDiES",
			"2023-12-25",
			"14?",
			"はっぴーの若干ストイック気味版",
		);
		const newSong = currentSong(
			"[J]Garakuta Doll Play",
			"[J]Garakuta Doll Play",
			"t+pazolite",
			"【J】",
			"BUDDiES PLUS",
			"2024-03-21",
			"14?",
			"Jackの現代風アレンジ版",
		);
		const result = mergeArcadeSongsCatalog({ songs: [primarySong] }, { songs: [newSong] });

		expect(result.dataJson.songs).toEqual([primarySong, newSong]);
		expect(result.stats).toMatchObject({
			addedSongCount: 1,
			addedChartCount: 1,
			skippedRetiredSongCount: 0,
			skippedRetiredChartCount: 0,
		});
	});

	it("preserves primary retired entries and fills missing fields on an exact retired song ID match", () => {
		const existing = retiredSong(
			"(宴) Love You",
			"Love You",
			"Q;indivi [cover]",
			"【協】",
			"MURASAKi PLUS",
			"2017-12-05",
			"リア充（２人）譜面 ○は左の人☆は右の人",
		);
		const untouched = retiredSong(
			"(宴) Oshama Scramble!",
			"Oshama Scramble!",
			"t+pazolite",
			"【宴】",
			"MURASAKi",
			"2017-03-09",
			"Let's Party Night!",
		);
		const result = mergeArcadeSongsCatalog(
			{ songs: [existing, untouched] },
			{ songs: [{ ...existing, sheets: [{ ...existing.sheets[0], noteDesigner: "Chart Designer" }] }] },
		);

		expect(result.dataJson.songs).toEqual([
			{ ...existing, sheets: [{ ...existing.sheets[0], noteDesigner: "Chart Designer" }] },
			untouched,
		]);
		expect(result.stats).toMatchObject({
			matchedSongCount: 1,
			addedSongCount: 0,
			skippedRetiredSongCount: 0,
			skippedRetiredChartCount: 0,
		});
	});

	it.each([
		{ name: "missing regions", regions: undefined },
		{ name: "empty regions", regions: {} },
		{ name: "null regions", regions: null },
		{ name: "an unknown region value", regions: { jp: null, intl: false } },
		{ name: "an active region", regions: { jp: true, intl: false } },
	])("keeps supplementary utage with $name", ({ regions }) => {
		const song = {
			...retiredSong("New Arrangement", "New Arrangement", "Artist", "【奏】", "MAGiCAL", "2026-11-27", "New chart"),
			sheets: [{ type: "utage", difficulty: "【奏】", level: "13?", regions }],
		};
		const result = mergeArcadeSongsCatalog({ songs: [] }, { songs: [song] });

		expect((result.dataJson.songs as SongFixture[]).map((item) => item.songId)).toEqual([song.songId]);
		expect(result.stats).toMatchObject({ addedSongCount: 1, skippedRetiredSongCount: 0, skippedRetiredChartCount: 0 });
	});

	it("counts every retired utage and utage2p sheet in a skipped supplementary song", () => {
		const song = {
			songId: "Retired Arrangements",
			title: "Retired Arrangements",
			sheets: [
				{ type: "utage", difficulty: "【宴】", level: "*", regions: { jp: false } },
				{ type: "utage2p", difficulty: "【協】", level: "*", regions: retiredRegions },
			],
		};
		const result = mergeArcadeSongsCatalog({ songs: [] }, { songs: [song] });

		expect(result.dataJson.songs).toEqual([]);
		expect(result.stats).toMatchObject({
			addedSongCount: 0,
			addedChartCount: 0,
			skippedRetiredSongCount: 1,
			skippedRetiredChartCount: 2,
		});
	});

	it.each([
		{ name: "an active utage sheet", type: "utage", regions: activeRegions },
		{ name: "an utage sheet with unknown regions", type: "utage2p", regions: {} },
		{ name: "a standard sheet", type: "std", regions: retiredRegions },
	])("keeps a song containing $name alongside a retired utage sheet", ({ type, regions }) => {
		const song = {
			songId: "Mixed Arrangements",
			title: "Mixed Arrangements",
			sheets: [
				{ type: "utage", difficulty: "【宴】", level: "*", regions: retiredRegions },
				{ type, difficulty: "master", level: "13", regions },
			],
		};
		const result = mergeArcadeSongsCatalog({ songs: [] }, { songs: [song] });

		expect(result.dataJson.songs).toEqual([song]);
		expect(result.stats).toMatchObject({ addedSongCount: 1, addedChartCount: 2, skippedRetiredSongCount: 0 });
	});
});
