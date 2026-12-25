import { expect, it } from "vitest";
import { mergeSimaiHub } from "../src/simaihub.js";
import { mergeSongIdPayload } from "../src/bundle.js";

const row = {
	music_id: 10008,
	name: "Song",
	artist: "Artist",
	bpm: 180,
	category_id: 105,
	version_id: 27009,
	difficulties: { master: { difficulty: 13.9, charter: "Designer" } },
};
const chart = { type: "dx", difficulty: "master", level: "13", internalLevelValue: 13.1, releaseDate: "2026-12-01" };
const song = { title: "Song", sheets: [chart] };

it("uses Japan release midnight and stops preferring a chart exactly 14 days later", () => {
	const at = (time: string) => mergeSimaiHub({ songs: [song] }, [row], Date.parse(time)).catalog.songs[0].sheets;
	expect(at("2026-11-30T14:59:59Z")).toMatchObject([{ internalLevelValue: 13.1 }]);
	expect(at("2026-12-14T14:59:59Z")).toMatchObject([
		{ internalLevelValue: 13.9, internalLevel: "13.9", level: "13+", levelValue: 13.6 },
	]);
	expect(at("2026-12-14T15:00:00Z")).toMatchObject([{ internalLevelValue: 13.1, noteDesigner: "Designer", internalId: 10008 }]);
	expect(chart.internalLevelValue).toBe(13.1);
});

it("ignores ambiguous titles, invalid constants and conflicting IDs", () => {
	for (const songs of [[song, song], [{ ...song, sheets: [{ ...chart, internalId: 10009 }] }]]) {
		expect(mergeSimaiHub({ songs }, [row]).catalog.songs).toEqual(songs);
	}
	expect(mergeSimaiHub({ songs: [song] }, [{ ...row, difficulties: { master: { difficulty: 99 } } }]).catalog.songs).toEqual([
		song,
	]);
});

it("supplements missing songs and keeps standard and DX identifiers separate", () => {
	const versions = Array.from({ length: 28 }, () => ({ version: "MAGiCAL" }));
	const result = mergeSimaiHub({ songs: [], versions }, [{ ...row, music_id: 8, name: "Song [SD]" }, row]);
	expect(result.stats).toMatchObject({ addedSongs: 1, addedSheets: 2 });
	expect(mergeSongIdPayload(result.catalog, [])).toEqual([
		{ id: 8, name: "Song" },
		{ id: 10008, name: "Song" },
	]);
});

it("fills gaps without overriding undated values or reviving retired charts", () => {
	const undated = { ...chart, releaseDate: undefined };
	const retired = { ...chart, regions: { jp: false, cn: false } };
	const merge = (sheet: typeof undated | typeof retired) =>
		mergeSimaiHub({ songs: [{ ...song, sheets: [sheet] }] }, [row]).catalog.songs[0].sheets;
	expect(merge(undated)).toMatchObject([{ internalLevelValue: 13.1, noteDesigner: "Designer" }]);
	expect(merge(retired)).toEqual([retired]);
});
