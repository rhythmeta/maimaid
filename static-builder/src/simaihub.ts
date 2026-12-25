import { normalizeChartType, metadataForInternalLevel } from "./compat.js";

type Row = Record<string, unknown>;
const record = (value: unknown): value is Row => !!value && typeof value === "object" && !Array.isArray(value);
const categories = [
	"",
	"POPS＆アニメ",
	"niconico＆ボーカロイド",
	"東方Project",
	"ゲーム＆バラエティ",
	"maimai",
	"オンゲキ＆CHUNITHM",
	"宴会場",
];
// SimaiHub version identifiers have non-uniform steps before DX. DX adds 500 per release.
const generations = [10000, 11000, 12000, 13000, 14000, 15000, 16000, 17000, 18000, 18500, 19000, 19500, 19900];
const versionNames = [
	"maimai",
	"maimai PLUS",
	"GreeN",
	"GreeN PLUS",
	"ORANGE",
	"ORANGE PLUS",
	"PiNK",
	"PiNK PLUS",
	"MURASAKi",
	"MURASAKi PLUS",
	"MiLK",
	"MiLK PLUS",
	"FiNALE",
	"maimaiでらっくす",
	"maimaiでらっくす PLUS",
	"Splash",
	"Splash PLUS",
	"UNiVERSE",
	"UNiVERSE PLUS",
	"FESTiVAL",
	"FESTiVAL PLUS",
	"BUDDiES",
	"BUDDiES PLUS",
	"PRiSM",
	"PRiSM PLUS",
	"CiRCLE",
	"CiRCLE PLUS",
	"MAGiCAL",
];
const titleKey = (name: string) => name.normalize("NFKC").trim();
const missing = (value: unknown) => value == null || value === "" || value === "-";

function recent(date: unknown, now: number) {
	if (typeof date !== "string") return false;
	const age = now - Date.parse(/^\d{4}-\d{2}-\d{2}$/u.test(date) ? date + "T00:00:00+09:00" : date);
	return age >= 0 && age < 14 * 86400000;
}

export function mergeSimaiHub(input: unknown, rows: unknown, now = Date.now()) {
	if (!record(input) || !Array.isArray(input.songs) || !Array.isArray(rows) || !rows.length)
		throw new TypeError("Invalid SimaiHub supplement or catalog");
	const songs: Row[] = input.songs.map((song: Row) => ({
		...song,
		sheets: Array.isArray(song.sheets) ? song.sheets.map((sheet: Row) => ({ ...sheet })) : [],
	}));
	const versions = Array.isArray(input.versions) ? input.versions : [];
	const byId = new Map<number, Row>();
	const byTitle = new Map<string, Row | null>();
	function indexSong(song: Row) {
		const key = titleKey(String(song.title));
		byTitle.set(key, byTitle.has(key) ? null : song);
		for (const sheet of song.sheets as Row[]) {
			const id = Number(sheet.internalId);
			if (id > 0) byId.set(id < 10000 && sheet.type === "dx" ? id + 10000 : id, song);
		}
	}
	songs.forEach(indexSong);
	const stats = { addedSongs: 0, addedSheets: 0, preferredSheets: 0 };
	const seen = new Set<number>();
	for (const row of rows) {
		if (!record(row) || typeof row.name !== "string" || !record(row.difficulties)) continue;
		const id = row.music_id;
		if (typeof id !== "number" || !Number.isSafeInteger(id) || id <= 0 || seen.has(id)) continue;
		seen.add(id);
		const title = row.name.replace(/ \[(SD|DX)\]$/u, "").trim();
		const type = id >= 100000 ? "utage" : id >= 10000 ? "dx" : "standard";
		const marker = title.match(/^\[([^\]]+)\]/u)?.[1];
		const difficulties = Object.entries(row.difficulties).filter(
			([key, info]) =>
				(type === "utage" ? key === "utage" && marker : ["basic", "advanced", "expert", "master", "remaster"].includes(key)) &&
				record(info) &&
				typeof info.difficulty === "number" &&
				info.difficulty > 0 &&
				info.difficulty <= 15,
		);
		if (!title || !difficulties.length) continue;
		let song = byId.get(id) ?? byTitle.get(titleKey(title));
		if (song === null) continue; // Ambiguous title without a matching provider ID.
		const generation = Number(row.version_id);
		const versionIndex =
			generation >= 20000
				? 13 + Math.floor((generation - 20000) / 500)
				: generations.findLastIndex((value) => value <= generation);
		const version =
			versionNames[versionIndex] ??
			(versionIndex >= versionNames.length && versions[0]?.version === "maimai" ? versions[versionIndex]?.version : undefined);
		if (!song) {
			const category = categories[Number(row.category_id) - 100];
			if (!category || !version || typeof row.artist !== "string") continue;
			song = { songId: title, title, category, artist: row.artist, imageName: "", isNew: false, isLocked: false, sheets: [] };
			songs.push(song);
			indexSong(song);
			stats.addedSongs++;
		}
		const sheets = song.sheets as Row[];
		const sameType = sheets.filter((sheet) => normalizeChartType(String(sheet.type)) === type);
		if (
			sameType.some(
				(sheet) =>
					Number(sheet.internalId) > 0 &&
					Number(sheet.internalId) !== id &&
					!(type === "dx" && Number(sheet.internalId) + 10000 === id),
			)
		)
			continue;
		if (
			sameType.length &&
			sameType.every(
				(sheet) =>
					record(sheet.regions) &&
					Object.values(sheet.regions).length &&
					Object.values(sheet.regions).every((flag) => flag === false),
			)
		)
			continue;
		const preferSong = recent(song.releaseDate ?? sheets[0]?.releaseDate, now);
		if ((preferSong || !Number(song.bpm)) && typeof row.bpm === "number" && row.bpm > 0) song.bpm = row.bpm;
		if ((preferSong || missing(song.artist)) && typeof row.artist === "string" && row.artist.trim()) song.artist = row.artist;
		for (const [key, raw] of difficulties) {
			const info = raw as Row;
			const difficulty = key === "utage" ? `【${marker}】` : key;
			let sheet = sameType.find((item) => item.difficulty === difficulty || type === "utage");
			if (!sheet) {
				if (!version) continue;
				sheet = {
					type: type === "standard" ? "std" : type,
					difficulty,
					version,
					isSpecial: type === "utage",
					regions: { jp: true, intl: false, usa: false, cn: false },
					regionOverrides: {},
					noteCounts: { tap: null, hold: null, slide: null, touch: null, break: null, total: null },
				};
				sheets.push(sheet);
				stats.addedSheets++;
			}
			if (!Number(sheet.internalId)) sheet.internalId = id;
			const prefer = recent(sheet.releaseDate ?? song.releaseDate, now);
			if (prefer) stats.preferredSheets++;
			const levels = metadataForInternalLevel(Number(info.difficulty));
			if (type === "utage") levels.level += "?";
			if (prefer || !(Number(sheet.internalLevelValue) > 0 || Number(sheet.internalLevel) > 0)) {
				if (prefer || missing(sheet.level)) Object.assign(sheet, levels);
				else Object.assign(sheet, { internalLevel: levels.internalLevel, internalLevelValue: levels.internalLevelValue });
			}
			if ((prefer || missing(sheet.noteDesigner)) && typeof info.charter === "string" && !missing(info.charter.trim()))
				sheet.noteDesigner = info.charter.trim();
		}
	}
	if (!seen.size) throw new TypeError("No valid SimaiHub IDs");
	return { catalog: { ...input, songs }, stats };
}
