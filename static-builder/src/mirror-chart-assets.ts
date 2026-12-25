import { appendFile } from "node:fs/promises";
import { mirrorChartAssets } from "./chart-assets.js";

try {
	const result = await mirrorChartAssets({
		catalogPath: process.env.ADX_CATALOG_PATH,
		simaiHubApiUrl: process.env.SIMAIHUB_API_URL ?? "https://simaihub.dev",
	});
	if (process.env.GITHUB_OUTPUT) {
		await appendFile(
			process.env.GITHUB_OUTPUT,
			`reused=${result.reused}\ndownloaded=${result.downloaded}\nstale=${result.stale}\nsupplemented=${result.supplemented}\nskipped=${result.skipped.length}\nchanged=${result.changed}\n`,
		);
	}
} catch (error) {
	console.error("[chart-assets] failed:", error instanceof Error ? error.message : error);
	throw error;
}
