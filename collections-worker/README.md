# maimaid 收藏品资源

在仓库根目录运行。两个参数分别指向含有 data 和 images 的目录。原包和生成的图片不提交到 Git。

```sh
uv run --python 3.12 --with unitypy==1.25.4 collection-web/build.py /path/to/maimaiDX-Collection --partners /path/to/maimaiDX-Partner-Only --worker
pnpm --dir static-builder exec wrangler deploy --config ../collections-worker/wrangler.jsonc --dry-run
pnpm --dir static-builder exec wrangler deploy --config ../collections-worker/wrangler.jsonc
```

独立 Worker 只匹配 `maimaid-assets.rhythmeta.org/collections/*`。保留主 Worker 的自定义域名绑定。每日曲库构建不会删除这里的图片。先发布收藏品，再构建主静态数据。

- [index.json](https://maimaid-assets.rhythmeta.org/collections/index.json) 提供 schemaVersion、revision 和 items。revision 为序列化 items 的 SHA-256。主键是 kind 和 id 的组合。image 是相对路径，缺失时只显示文字。名称和条件保留原文，称号 258147 的原文为全角空格。
- [icons.json](https://maimaid-assets.rhythmeta.org/collections/icons.json) 为头像列表。静态构建器保留旧协议的 lxns_icon_list 字段和 lxns-icons 镜像路径，源数据与 PNG 来自此 Worker。
- 头像使用 PNG，其他图片使用 WebP。旅行伙伴以启用的 CharaData 为准，跳过无记录的资源和停用条目。头像、姓名框、背景保留缺少名称的图片 ID。索引数据按需同步，图片无需随索引整包下载。
- translations.jsonl 按 kind:id 记录原文字段和 zh-Hans、zh-Hant、en 译文。构建时仅将原文匹配的译文写入对应条目的 translations。日语直接显示原文。
