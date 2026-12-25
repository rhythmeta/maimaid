import { crc32, inflateRawSync } from "node:zlib";

export type SimaiHubAssetType = "maidata" | "audio";

export type SimaiHubChart = {
	id: number;
	title: string;
	hasBase: boolean;
};

const isRecord = (value: unknown): value is Record<string, unknown> =>
	typeof value === "object" && value !== null && !Array.isArray(value);

const normalizeApiBaseUrl = (value: string): string => value.trim().replace(/\/+$/u, "");

export const simaiHubDownloadUrl = (apiBaseUrl: string, id: number): string =>
	`${normalizeApiBaseUrl(apiBaseUrl)}/api/chart/${id}/download`;

/**
 * Stable provenance URL recorded in the chart asset index/cache. The actual bytes come from the
 * ZIP returned by the download endpoint; keeping the fragment in this URL makes the two assets
 * of one chart distinct candidates while making subsequent runs hit the same cache entries.
 */
export const simaiHubAssetUrl = (apiBaseUrl: string, id: number, type: SimaiHubAssetType): string =>
	`${normalizeApiBaseUrl(apiBaseUrl)}/api/chart/${id}#${type === "maidata" ? "maidata.txt" : "track.mp3"}`;

export const parseSimaiHubCharts = (raw: unknown): SimaiHubChart[] => {
	if (!Array.isArray(raw)) throw new TypeError("SimaiHub charts must be an array");
	const charts = new Map<number, SimaiHubChart>();
	for (const value of raw) {
		if (!isRecord(value)) continue;
		const id = value.music_id;
		if (typeof id !== "number" || !Number.isSafeInteger(id) || id <= 0 || charts.has(id)) continue;
		const name = typeof value.name === "string" ? value.name.trim() : "";
		charts.set(id, { id, title: name || String(id), hasBase: value.has_base !== false });
	}
	return [...charts.values()].sort((left, right) => left.id - right.id);
};

export const parseSimaiHubDownloadUrl = (raw: unknown): string => {
	if (!isRecord(raw) || typeof raw.base_url !== "string" || !raw.base_url.trim()) {
		throw new TypeError("SimaiHub download response has no base archive");
	}
	const url = new URL(raw.base_url);
	if (url.protocol !== "https:" || url.username || url.password) {
		throw new TypeError(`Unexpected SimaiHub base archive URL: ${raw.base_url}`);
	}
	return url.href;
};

const EOCD_SIGNATURE = 0x06054b50;
const CENTRAL_DIRECTORY_SIGNATURE = 0x02014b50;
const LOCAL_HEADER_SIGNATURE = 0x04034b50;

const findEndOfCentralDirectory = (archive: Buffer): number => {
	const minimum = Math.max(0, archive.length - 0xffff - 22);
	for (let offset = archive.length - 22; offset >= minimum; offset -= 1) {
		if (archive.readUInt32LE(offset) !== EOCD_SIGNATURE) continue;
		const commentLength = archive.readUInt16LE(offset + 20);
		if (offset + 22 + commentLength === archive.length) return offset;
	}
	throw new Error("Invalid SimaiHub archive: missing end of central directory");
};

/**
 * Extracts only the two preview assets from a SimaiHub base ZIP. Parsing the central directory
 * ourselves lets us reject ZIP64, unsupported compression and oversized entries before inflating,
 * and verify each entry's declared size and CRC32.
 */
export const extractSimaiHubArchive = (archive: Uint8Array, maxAssetBytes: number): Record<SimaiHubAssetType, Buffer> => {
	const buffer = Buffer.from(archive.buffer, archive.byteOffset, archive.byteLength);
	const end = findEndOfCentralDirectory(buffer);
	const entryCount = buffer.readUInt16LE(end + 10);
	const directorySize = buffer.readUInt32LE(end + 12);
	const directoryOffset = buffer.readUInt32LE(end + 16);
	if (
		entryCount === 0xffff ||
		directorySize === 0xffffffff ||
		directoryOffset === 0xffffffff ||
		directoryOffset + directorySize > buffer.length
	) {
		throw new Error("Invalid SimaiHub archive: unsupported ZIP64 or central directory");
	}

	const found = new Map<SimaiHubAssetType, Buffer>();
	let cursor = directoryOffset;
	for (let index = 0; index < entryCount; index += 1) {
		if (cursor + 46 > buffer.length || buffer.readUInt32LE(cursor) !== CENTRAL_DIRECTORY_SIGNATURE) {
			throw new Error("Invalid SimaiHub archive: malformed central directory");
		}
		const flags = buffer.readUInt16LE(cursor + 8);
		const compression = buffer.readUInt16LE(cursor + 10);
		const expectedCrc = buffer.readUInt32LE(cursor + 16);
		const compressedSize = buffer.readUInt32LE(cursor + 20);
		const uncompressedSize = buffer.readUInt32LE(cursor + 24);
		const nameLength = buffer.readUInt16LE(cursor + 28);
		const extraLength = buffer.readUInt16LE(cursor + 30);
		const commentLength = buffer.readUInt16LE(cursor + 32);
		const localOffset = buffer.readUInt32LE(cursor + 42);
		const next = cursor + 46 + nameLength + extraLength + commentLength;
		if (next > buffer.length) throw new Error("Invalid SimaiHub archive: truncated central directory entry");
		const name = buffer.subarray(cursor + 46, cursor + 46 + nameLength).toString("utf8");
		const baseName = name.replace(/\\/gu, "/").split("/").at(-1) ?? "";
		const type = baseName === "maidata.txt" ? "maidata" : baseName === "track.mp3" ? "audio" : null;
		if (type) {
			if (flags & 1) throw new Error(`Encrypted SimaiHub archive entry: ${name}`);
			if (
				compressedSize === 0xffffffff ||
				uncompressedSize === 0xffffffff ||
				localOffset === 0xffffffff ||
				uncompressedSize === 0 ||
				uncompressedSize > maxAssetBytes
			) {
				throw new Error(`Invalid SimaiHub archive entry size: ${name}`);
			}
			if (found.has(type)) throw new Error(`Duplicate SimaiHub archive entry: ${name}`);
			if (localOffset + 30 > buffer.length || buffer.readUInt32LE(localOffset) !== LOCAL_HEADER_SIGNATURE) {
				throw new Error(`Invalid SimaiHub archive local header: ${name}`);
			}
			const localNameLength = buffer.readUInt16LE(localOffset + 26);
			const localExtraLength = buffer.readUInt16LE(localOffset + 28);
			const dataOffset = localOffset + 30 + localNameLength + localExtraLength;
			if (dataOffset + compressedSize > buffer.length) {
				throw new Error(`Truncated SimaiHub archive entry: ${name}`);
			}
			const compressed = buffer.subarray(dataOffset, dataOffset + compressedSize);
			let bytes: Buffer;
			if (compression === 0) {
				bytes = Buffer.from(compressed);
			} else if (compression === 8) {
				bytes = inflateRawSync(compressed, { maxOutputLength: maxAssetBytes });
			} else {
				throw new Error(`Unsupported SimaiHub archive compression ${compression}: ${name}`);
			}
			if (bytes.byteLength !== uncompressedSize) {
				throw new Error(`SimaiHub archive size mismatch for ${name}`);
			}
			if (crc32(bytes) >>> 0 !== expectedCrc) {
				throw new Error(`SimaiHub archive CRC mismatch for ${name}`);
			}
			found.set(type, bytes);
		}
		cursor = next;
	}
	const maidata = found.get("maidata");
	const audio = found.get("audio");
	if (!maidata || !audio) throw new Error("SimaiHub archive must contain maidata.txt and track.mp3");
	return { maidata, audio };
};
