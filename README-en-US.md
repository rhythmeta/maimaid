# maimai DX static catalog

**[Get the rhymes app](https://github.com/rhythmeta/rhymes)** · [简体中文](README.md)

maimaid and chunithmd have merged into [rhymes](https://github.com/rhythmeta/rhymes). Visit that repository for downloads, documentation and app issues. The [backup/client branch](https://github.com/rhythmeta/maimaid/tree/backup/client) preserves the original maimaid source.

## Build and publish

The main branch maintains the maimai DX static asset pipeline. The [builder](static-builder/src/build.ts) merges dxdata and arcade-songs and uses LXNS for Chinese chart availability and release versions. The workflow also mirrors covers and chart previews. See the [asset publishing guide](static-worker/README.md).

Use Node.js 22 and the pnpm version specified in this repository. Run these commands from the repository root with network access. Output goes to `static-worker/public/`.

~~~sh
pnpm install --frozen-lockfile
pnpm build:static
~~~

[GitHub Actions](.github/workflows/build-static-bundle.yml) builds and deploys to Cloudflare daily and supports manual runs.

[License](LICENSE) · [Chinese translation](LICENSE.zh-CN). Game trademarks and assets belong to SEGA and their respective owners.
