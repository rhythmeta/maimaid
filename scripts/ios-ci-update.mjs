import { execFileSync } from 'node:child_process';
import { createHash, randomUUID } from 'node:crypto';
import { mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';
import { setTimeout } from 'node:timers/promises';
import { pathToFileURL } from 'node:url';

const ASSETS_ORIGIN = 'https://assets.rhythmeta.org';
const BUCKET = 'maimaid-assets';
const LATEST_KEY = 'ios/ci/main/latest.json';
const MAIN_REF = 'refs/heads/main';
const R2_DIRECTORY = new URL('../static-builder/', import.meta.url);

const sha256 = (bytes) => createHash('sha256').update(bytes).digest('hex');
const isPositiveInteger = (value) => Number.isSafeInteger(value) && value > 0;

export function createPublication({ ipaPath, bytes, runId, runNumber, runAttempt, sha }) {
  if (!/^\d+$/.test(runId) || !isPositiveInteger(runNumber) || !isPositiveInteger(runAttempt) || !/^[a-f0-9]{40}$/.test(sha)) {
    throw new Error('Invalid iOS CI build identity');
  }
  if (bytes.length === 0) throw new Error('Empty iOS CI artifact');

  const key = `ios/ci/builds/${runId}-${runAttempt}/maimaid.ipa`;
  const artifact = { url: `${ASSETS_ORIGIN}/${key}`, size: bytes.length, sha256: sha256(bytes) };
  return {
    manifest: { schemaVersion: 1, branch: 'main', runNumber, runAttempt, sha, artifact },
    ipa: { key, file: ipaPath, contentType: 'application/octet-stream', disposition: 'attachment; filename="maimaid.ipa"', ...artifact },
  };
}

export async function publishIpa({ ref, manifest, ipa }, { readLatest, upload, verify, writeLatest }) {
  if (ref !== MAIN_REF) return false;

  const current = await readLatest();
  if (current !== null) {
    if (current?.schemaVersion !== 1 || current.branch !== 'main' || !isPositiveInteger(current.runNumber) || !isPositiveInteger(current.runAttempt)) {
      throw new Error('Invalid existing iOS CI manifest');
    }
    if (current.runNumber > manifest.runNumber || (current.runNumber === manifest.runNumber && current.runAttempt >= manifest.runAttempt)) {
      return false;
    }
  }

  await upload(ipa, 'public, max-age=31536000, immutable');
  await verify(ipa);
  await writeLatest(manifest);
  return true;
}

function remoteFetch(key) {
  return fetch(`${ASSETS_ORIGIN}/${key}?publication=${randomUUID()}`, {
    cache: 'no-store',
    redirect: 'error',
    signal: AbortSignal.timeout(60_000),
  });
}

async function readLatest() {
  const response = await remoteFetch(LATEST_KEY);
  if (response.status === 404) return null;
  if (!response.ok) throw new Error(`Unable to read iOS CI manifest: HTTP ${response.status}`);
  return response.json();
}

function upload({ key, file, contentType, disposition }, cacheControl) {
  const args = ['exec', 'wrangler', 'r2', 'object', 'put', `${BUCKET}/${key}`, '--remote', '--file', file,
    '--content-type', contentType, '--cache-control', cacheControl];
  if (disposition) args.push('--content-disposition', disposition);
  execFileSync('pnpm', args, { cwd: R2_DIRECTORY, stdio: 'inherit' });
}

async function verify({ key, size, sha256: expectedHash }) {
  for (let attempt = 1; ; attempt++) {
    try {
      const response = await remoteFetch(key);
      if (!response.ok) throw new Error(`HTTP ${response.status}`);
      const bytes = Buffer.from(await response.arrayBuffer());
      if (bytes.length !== size || sha256(bytes) !== expectedHash) throw new Error('Size or SHA-256 mismatch');
      return;
    } catch (error) {
      if (attempt >= 4) throw new Error(`Anonymous verification failed for ${key}`, { cause: error });
      await setTimeout(1000 * attempt);
    }
  }
}

async function main() {
  const ref = process.env.GITHUB_REF;
  if (ref !== MAIN_REF) return;

  const ipaPath = resolve(process.argv[2] ?? 'build/maimaid.ipa');
  const publication = createPublication({
    ipaPath,
    bytes: await readFile(ipaPath),
    runId: process.env.GITHUB_RUN_ID,
    runNumber: Number(process.env.GITHUB_RUN_NUMBER),
    runAttempt: Number(process.env.GITHUB_RUN_ATTEMPT),
    sha: process.env.GITHUB_SHA,
  });

  const advanced = await publishIpa({ ...publication, ref }, {
    readLatest,
    upload,
    verify,
    writeLatest: async (manifest) => {
      const directory = await mkdtemp(join(tmpdir(), 'maimaid-ios-ci-'));
      try {
        const file = join(directory, 'latest.json');
        await writeFile(file, `${JSON.stringify(manifest)}\n`);
        upload({ key: LATEST_KEY, file, contentType: 'application/json' }, 'no-store, max-age=0');
      } finally {
        await rm(directory, { recursive: true, force: true });
      }
    },
  });
  console.log(advanced ? 'Published main IPA.' : 'Main IPA is already current.');
}

if (process.argv[1] && import.meta.url === pathToFileURL(resolve(process.argv[1])).href) {
  main().catch((error) => { console.error(error); process.exitCode = 1; });
}
