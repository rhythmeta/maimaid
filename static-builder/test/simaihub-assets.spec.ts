import { describe, expect, it } from "vitest";
import {
	extractSimaiHubArchive,
	parseSimaiHubCharts,
	parseSimaiHubDownloadUrl,
	simaiHubAssetUrl,
} from "../src/simaihub-assets.js";
import { createZip } from "./zip-fixture.js";

describe("SimaiHub chart catalog parsing", () => {
	it("keeps unique positive IDs and tracks whether a base archive exists", () => {
		expect(
			parseSimaiHubCharts([
				{ music_id: 12077, name: " What's up? Pop! ", has_base: true },
				{ music_id: 12077, name: "duplicate" },
				{ music_id: 8, name: "", has_base: false },
				{ music_id: -1, name: "invalid" },
			]),
		).toEqual([
			{ id: 8, title: "8", hasBase: false },
			{ id: 12077, title: "What's up? Pop!", hasBase: true },
		]);
		expect(() => parseSimaiHubCharts({})).toThrow("must be an array");
	});

	it("only accepts HTTPS archive URLs and keeps provenance fragments stable", () => {
		expect(parseSimaiHubDownloadUrl({ base_url: "https://storage-cdn.simaihub.dev/8/base.zip", pv_url: null })).toBe(
			"https://storage-cdn.simaihub.dev/8/base.zip",
		);
		expect(() => parseSimaiHubDownloadUrl({ base_url: "http://storage-cdn.simaihub.dev/8/base.zip" })).toThrow(
			"Unexpected SimaiHub base archive URL",
		);
		expect(() => parseSimaiHubDownloadUrl({ base_url: null })).toThrow("has no base archive");
		expect(simaiHubAssetUrl("https://simaihub.dev/", 8, "maidata")).toBe("https://simaihub.dev/api/chart/8#maidata.txt");
	});
});

describe("SimaiHub base archive extraction", () => {
	it("extracts and validates nested deflate and stored entries", () => {
		const maidata = Buffer.from("&title=Song\n&inote_1=(120)E\n");
		const audio = Buffer.from("simulated mp3 bytes");
		const archive = createZip([
			{ name: "bg.png", data: "ignored" },
			{ name: "chart/maidata.txt", data: maidata, compress: true },
			{ name: "chart/track.mp3", data: audio, compress: false },
		]);
		const extracted = extractSimaiHubArchive(archive, 1024);
		expect(extracted.maidata.equals(maidata)).toBe(true);
		expect(extracted.audio.equals(audio)).toBe(true);
	});

	it("rejects missing, oversized, corrupted and duplicate entries", () => {
		expect(() => extractSimaiHubArchive(createZip([{ name: "maidata.txt", data: "x" }]), 1024)).toThrow(
			"must contain maidata.txt and track.mp3",
		);
		const oversized = createZip([
			{ name: "maidata.txt", data: "12345" },
			{ name: "track.mp3", data: "abcd" },
		]);
		expect(() => extractSimaiHubArchive(oversized, 4)).toThrow("Invalid SimaiHub archive entry size");

		const valid = createZip([
			{ name: "maidata.txt", data: "&title=Song" },
			{ name: "track.mp3", data: "audio", compress: false },
		]);
		const corrupted = Buffer.from(valid);
		const audioOffset = corrupted.indexOf("audio");
		corrupted[audioOffset] ^= 0xff;
		expect(() => extractSimaiHubArchive(corrupted, 1024)).toThrow("CRC mismatch");

		const duplicate = createZip([
			{ name: "a/maidata.txt", data: "one" },
			{ name: "b/maidata.txt", data: "two" },
			{ name: "track.mp3", data: "audio" },
		]);
		expect(() => extractSimaiHubArchive(duplicate, 1024)).toThrow("Duplicate SimaiHub archive entry");
	});
});
