import { AppError } from "./errors.js";
import { normalizeChartType } from "./compat.js";

type CatalogRecord = Record<string, unknown>;

export type CatalogSupplementStats = {
	supplementalSongCount: number;
	supplementalChartCount: number;
	matchedSongCount: number;
	addedSongCount: number;
	addedChartCount: number;
	skippedRetiredSongCount: number;
	skippedRetiredChartCount: number;
};

const toRecord = (value: unknown): CatalogRecord | null =>
	typeof value === "object" && value !== null && !Array.isArray(value) ? (value as CatalogRecord) : null;

const isMissing = (value: unknown) => value === undefined || value === null || value === "";

/** Fill gaps recursively, keeping false, zero, and primary array ordering intact. */
const fillMissingFields = (primary: CatalogRecord, supplement: CatalogRecord): CatalogRecord => {
	const merged = { ...primary };
	for (const [key, value] of Object.entries(supplement)) {
		// Display levels and constants are coherent groups. Mixing a primary value
		// with the other source's numeric/text representation can change its meaning.
		if ((key === "level" || key === "levelValue") && (!isMissing(primary.level) || !isMissing(primary.levelValue))) {
			continue;
		}
		if (
			(key === "internalLevel" || key === "internalLevelValue") &&
			(!isMissing(primary.internalLevel) || !isMissing(primary.internalLevelValue))
		) {
			continue;
		}
		if (isMissing(merged[key])) {
			if (!isMissing(value)) merged[key] = value;
			continue;
		}
		const primaryRecord = toRecord(merged[key]);
		const supplementalRecord = toRecord(value);
		if (primaryRecord && supplementalRecord) {
			merged[key] = fillMissingFields(primaryRecord, supplementalRecord);
		}
	}
	return merged;
};

const sheetKey = (sheet: CatalogRecord) => {
	const type = normalizeChartType(typeof sheet.type === "string" ? sheet.type : undefined);
	const difficulty = typeof sheet.difficulty === "string" ? sheet.difficulty.trim().toLocaleLowerCase() : "";
	return `${type}|${difficulty}`;
};

const withSongVersion = (sheet: CatalogRecord, song: CatalogRecord): CatalogRecord =>
	isMissing(sheet.version) && !isMissing(song.version) ? { ...sheet, version: song.version } : sheet;

/**
 * Old banquet archives use different IDs from their later revivals. Importing
 * these retired identities creates duplicate songs and can attach pre-revival
 * versions/dates to current charts. Only explicit unavailability counts here;
 * absent region data cannot establish that a chart has been retired.
 */
const isRetiredUtageSong = (sheets: CatalogRecord[]): boolean =>
	sheets.length > 0 &&
	sheets.every((sheet) => {
		if (normalizeChartType(typeof sheet.type === "string" ? sheet.type : undefined) !== "utage") return false;
		const regions = toRecord(sheet.regions);
		return regions !== null && Object.keys(regions).length > 0 && Object.values(regions).every((value) => value === false);
	});

const supplementalSongs = (root: CatalogRecord | null): CatalogRecord[] => {
	if (!Array.isArray(root?.songs) || root.songs.length === 0) {
		throw new AppError(502, "static_source_invalid_payload", "arcade-songs is missing songs.");
	}
	const ids = new Set<string>();
	return root.songs.map((rawSong) => {
		const song = toRecord(rawSong);
		if (!song || typeof song.songId !== "string" || !song.songId || !Array.isArray(song.sheets)) {
			throw new AppError(502, "static_source_invalid_payload", "arcade-songs contains an invalid song.");
		}
		if (ids.has(song.songId)) {
			throw new AppError(502, "static_source_invalid_payload", "arcade-songs contains duplicate song IDs.");
		}
		ids.add(song.songId);
		for (const rawSheet of song.sheets) {
			const sheet = toRecord(rawSheet);
			if (!sheet || ["type", "difficulty", "level"].some((key) => typeof sheet[key] !== "string" || !sheet[key])) {
				throw new AppError(502, "static_source_invalid_payload", "arcade-songs contains an invalid sheet.");
			}
		}
		return song;
	});
};

const mergeMetadata = (primary: unknown, supplement: unknown, key: string): unknown => {
	if (!Array.isArray(supplement)) return primary;
	if (!Array.isArray(primary)) return supplement;
	const merged = [...primary];
	const indices = new Map(primary.map((item, index) => [toRecord(item)?.[key], index]));
	for (const item of supplement) {
		const record = toRecord(item);
		if (!record || typeof record[key] !== "string") continue;
		const index = indices.get(record[key]);
		if (index === undefined) {
			indices.set(record[key], merged.length);
			merged.push(item);
		} else {
			merged[index] = fillMissingFields(toRecord(merged[index]) ?? {}, record);
		}
	}
	// A newly announced generation must precede later ones for release-date
	// lookups and client version ranges, even if only the supplement knows it.
	if (key === "version") {
		merged.sort((left, right) =>
			String(toRecord(left)?.releaseDate ?? "").localeCompare(String(toRecord(right)?.releaseDate ?? "")),
		);
	}
	return merged;
};

/**
 * arcade-songs shares dxdata's stable song IDs and sheet schema. Keep dxdata's
 * identities, constants/history, and availability; add missing songs, sheets,
 * metadata, and fields before the usual region and catalog normalization.
 * Supplement-only retired banquet archives are excluded, including former
 * identities of revived charts; existing primary entries are always retained.
 */
export const mergeArcadeSongsCatalog = (
	primaryPayload: unknown,
	supplementalPayload: unknown,
): { dataJson: CatalogRecord; stats: CatalogSupplementStats } => {
	const primary = toRecord(primaryPayload);
	if (!primary || !Array.isArray(primary.songs)) {
		throw new AppError(502, "static_source_invalid_payload", "dxdata is missing songs for catalog supplementation.");
	}
	const supplement = toRecord(supplementalPayload);
	const extraSongs = supplementalSongs(supplement);
	const songs = [...primary.songs];
	const indices = new Map(songs.map((song, index) => [toRecord(song)?.songId, index]));
	const stats: CatalogSupplementStats = {
		supplementalSongCount: extraSongs.length,
		supplementalChartCount: 0,
		matchedSongCount: 0,
		addedSongCount: 0,
		addedChartCount: 0,
		skippedRetiredSongCount: 0,
		skippedRetiredChartCount: 0,
	};

	for (const extraSong of extraSongs) {
		const extraSheets = extraSong.sheets as CatalogRecord[];
		stats.supplementalChartCount += extraSheets.length;
		const index = indices.get(extraSong.songId);
		if (index === undefined) {
			if (isRetiredUtageSong(extraSheets)) {
				stats.skippedRetiredSongCount += 1;
				stats.skippedRetiredChartCount += extraSheets.length;
				continue;
			}
			indices.set(extraSong.songId, songs.length);
			songs.push({ ...extraSong, sheets: extraSheets.map((sheet) => withSongVersion(sheet, extraSong)) });
			stats.addedSongCount += 1;
			stats.addedChartCount += extraSheets.length;
			continue;
		}

		stats.matchedSongCount += 1;
		const song = toRecord(songs[index]) ?? {};
		const mergedSong = fillMissingFields(song, extraSong);
		const sheets = Array.isArray(song.sheets) ? [...song.sheets] : [];
		for (const extraSheet of extraSheets) {
			const key = sheetKey(extraSheet);
			const sheetIndex = sheets.findIndex((rawSheet) => {
				const sheet = toRecord(rawSheet);
				return sheet !== null && sheetKey(sheet) === key;
			});
			if (sheetIndex === -1) {
				sheets.push(withSongVersion(extraSheet, mergedSong));
				stats.addedChartCount += 1;
			} else {
				sheets[sheetIndex] = fillMissingFields(toRecord(sheets[sheetIndex]) ?? {}, extraSheet);
			}
		}
		songs[index] = { ...mergedSong, sheets };
	}

	const dataJson: CatalogRecord = { ...primary, songs };
	for (const [collection, key] of [
		["categories", "category"],
		["versions", "version"],
		["types", "type"],
		["difficulties", "difficulty"],
		["regions", "region"],
	]) {
		const metadata = mergeMetadata(primary[collection], supplement?.[collection], key);
		if (metadata !== undefined) dataJson[collection] = metadata;
	}
	// updateTime deliberately remains dxdata's: regional constants are selected
	// from its history relative to that timestamp. Supplemental freshness is meta.
	return { dataJson, stats };
};
