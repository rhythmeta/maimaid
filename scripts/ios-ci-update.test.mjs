import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import test from 'node:test';
import { createPublication, publishIpa } from './ios-ci-update.mjs';

function build(runNumber = 173, runAttempt = 1) {
  return {
    ref: 'refs/heads/main',
    ...createPublication({
      ipaPath: 'build/maimaid.ipa', bytes: Buffer.from('ipa'), runId: '47973066148', runNumber, runAttempt, sha: 'a'.repeat(40),
    }),
  };
}

function bucket(latest = null) {
  const calls = [];
  return {
    calls,
    async readLatest() { return latest; },
    async upload(artifact, cacheControl) { calls.push(['upload', artifact.key, cacheControl]); },
    async verify(artifact) { calls.push(['verify', artifact.key]); },
    async writeLatest(manifest) { calls.push(['commit', manifest]); latest = manifest; },
  };
}

test('IPA is verified before the download manifest advances', async () => {
  const publication = build();
  const store = bucket();
  assert.equal(await publishIpa(publication, store), true);
  assert.deepEqual(store.calls.map(([operation]) => operation), ['upload', 'verify', 'commit']);
  assert.deepEqual((await store.readLatest()).artifact, {
    url: 'https://assets.rhythmeta.org/ios/ci/builds/47973066148-1/maimaid.ipa',
    size: 3,
    sha256: createHash('sha256').update('ipa').digest('hex'),
  });
});

test('older or already published runs cannot replace the latest IPA', async () => {
  const store = bucket(build(173, 2).manifest);
  for (const publication of [build(172, 99), build(173, 1), build(173, 2)]) {
    assert.equal(await publishIpa(publication, store), false);
  }
  assert.deepEqual(store.calls, []);
  assert.equal(await publishIpa(build(173, 3), store), true);
  assert.equal(await publishIpa(build(174, 1), store), true);
});

test('failed upload or verification leaves the previous IPA published', async () => {
  const previous = build(172).manifest;
  for (const operation of ['upload', 'verify']) {
    const store = bucket(previous);
    store[operation] = async () => { throw new Error('Failed R2 operation'); };
    await assert.rejects(publishIpa(build(), store), /Failed R2 operation/);
    assert.equal(await store.readLatest(), previous);
  }
});

test('non-main builds skip R2 and unknown existing manifests fail closed', async () => {
  const store = bucket({});
  assert.equal(await publishIpa({ ...build(), ref: 'refs/heads/feature' }, store), false);
  await assert.rejects(publishIpa(build(), store), /Invalid existing iOS CI manifest/);
  assert.deepEqual(store.calls, []);
});
