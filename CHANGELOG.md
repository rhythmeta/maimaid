# Changelog

## 1.5.0

### 中文

#### 新增

- 首页新增「收藏品查询」。可按名称或 ID 查找称号、头像、姓名框、背景、旅行伙伴和搭档，按稀有度筛选称号，查看获取条件、译文和关联歌曲。
- 在收藏品详情中可直接为当前档案设置称号或头像，长按图片可复制、保存或分享。图片按需下载并缓存，更新曲库时不再批量下载预设头像。
- 国际服档案支持通过 SDGA 导入成绩。可输入实体卡 IDm 或 Access Code，选择机台地区和机厅，并为当前档案保存凭据以便下次快速导入。Android 还支持 NFC 读卡。
- 支持从 AstroDX 存档导入最佳成绩，仅导入能唯一匹配的官方谱面，保留已有的更好成绩。iOS 从「文件」选择 `cache`，Android 可在 Shizuku 授权后读取本机存档或手动选择文件。
- 首页支持快速切换档案：点击切换按钮，或长按当前档案卡片，拖到目标档案后松手。
- DX Score 达到满分的 99% 时显示六星。歌曲详情的难度卡会显示当前星级超出门槛的分数，以及距下一星还差多少分。
- 社区别名新增「已通过」列表，按通过时间倒序排列并标记自己的投稿。管理员可直接通过或拒绝候选别名。
- Android 支持分别设置拉丁字体和中日韩字体，新增顶栏渐进式模糊开关。

#### 变更

- 成绩查询新增版本、分类、谱面类型和 DX 星筛选，选定难度后还可限定定数区间。汇总卡可切换查看评级、星数、连击和同步状态分布。
- Best 表支持按定数区间筛选，先筛选再选取 B35 / B15。单曲 Rating 相同时，依次按达成率、DX Score 得分率从高到低排序。新版导出图片列出筛选条件、计算配置、评级和 DX 星分布。
- 定数表采用新的导出模板，可单独导出宴谱定数表。筛选时可分别设置「仅显示可玩歌曲」和「隐藏删除曲」。
- 牌子进度新增「只看未完成」，版本按完成度从高到低排列。进度卡展示对应的姓名框，iOS 可点击查看收藏品详情。筛选设置会自动保留，并可通过备份跨端恢复。
- 第三方导入页面明确显示目标档案和操作步骤。国服 SGWCMAID 导入的谱面游玩次数会显示在难度卡上，并随成绩一起备份。
- 统一成绩查询、Best 表和吃分推荐的成绩卡片，更新网格角标。收藏夹歌曲卡片显示全部难度的进度点，歌曲详情的 Rating 表可切换「附近」和「全部」。
- Android 谱面预览改用系统分享菜单，可直接分享 `.adx` 或 `.zip` 谱面包。
- 曲库从 arcade-songs 补充缺失的歌曲和谱面，跳过已下架的宴谱。
- iOS 的 main 分支 CI 构建现将 IPA 和更新清单发布到 R2。

#### 修复

- 修复部分国服谱面误用首发版本定数的问题，纠正定数表、B50 和理论 B50 的计算结果。
- 修复 iOS 与 Android 之间恢复备份时丢失部分筛选条件、排序设置和网格列数的问题。
- 修复 iOS 打开 Otogame 授权页时可能卡死，以及深色模式下定数表设置卡片背景显示为纯黑色的问题。
- 修复 Android 进入歌曲详情时选错 DX / STD 谱面、下载音乐时退出谱面预览卡顿，以及返回详情页后封面转场失效的问题。
- 修复 Android 切换底部标签页或在列表与网格之间切换时丢失滚动位置的问题。
- 修复 Android 的 SDGA 导入页未正确计算 Rating，以及桌面小组件将单曲 Rating 误乘以 50 的问题。

### English

#### Added

- Search collectibles from Home by name or ID across titles, icons, nameplates, frames, travel companions, and partners. Filter titles by rarity and see unlock conditions, translations, and related songs.
- Apply a title or icon to the active profile from collectible details. Long-press an image to copy, save, or share it. Images are cached on demand instead of downloading all preset icons during catalog updates.
- International profiles can import scores through SDGA. Enter a card IDm or Access Code, choose a region and arcade, and save credentials for quick imports on that profile. Android also supports reading cards via NFC.
- Import personal bests from an AstroDX save. Only uniquely matched official charts are imported, and better local scores are kept. On iOS, select the `cache` file in Files. On Android, grant Shizuku access, then load the local save or choose a file manually.
- Switch profiles from Home using the switch button, or long-press the current profile card, drag to another profile, and release.
- A DX Score of at least 99% of the maximum now earns six stars. Difficulty cards show how many points you are above the current threshold and how many more you need for the next star.
- Community Aliases now lists approved aliases with the newest approvals first and highlights your submissions. Admins can approve or reject candidates directly.
- Android now offers separate Latin and CJK font settings and an option for progressive top bar blur.

#### Changed

- Score Query adds filters for version, category, chart type, and DX stars. Select a difficulty to narrow the chart constant range. Switch the summary between rank, star, combo, and sync distributions.
- Best 50 now supports a chart constant range and applies filters before selecting B35 and B15. Ties in rating are broken by higher achievement, then higher DX Score percentage. The new export shows filters, calculation settings, and rank and DX star distributions.
- Constant Table has a new image layout and can export a separate table for Utage charts. Playable-only and hide-removed filters can now be set independently.
- Plate Progress adds an “Incomplete Only” filter and lists versions by completion percentage, highest first. The summary shows the matching nameplate. On iOS, tap it to open collectible details. Filter settings persist and transfer across platforms via backups.
- Third-party import screens show the target profile and steps. Chart play counts imported through SGWCMAID appear on difficulty cards and are included in backups.
- Score Query, Best 50, and rating recommendations now share a score card layout. Grid badges have been updated, song collections show progress dots for all difficulties, and the rating table in song details can show nearby thresholds or all rows.
- Android chart preview now opens the system share sheet for `.adx` or `.zip` chart packages instead of downloading them directly.
- The catalog now fills in missing songs and charts from arcade-songs, skipping retired Utage charts.
- iOS CI now publishes main-branch IPAs and the update manifest to R2.

#### Fixed

- Corrected CN charts that used their original release constants instead of current values, affecting Constant Table, B50, and theoretical B50.
- Fixed filters, sort preferences, and grid column counts being lost when restoring backups between iOS and Android.
- Fixed a freeze when opening Otogame authorization on iOS and a black background on the Constant Table settings card in dark mode.
- Fixed Android opening the wrong DX or STD chart, freezing when leaving chart preview during a music download, and losing the cover transition after returning to song details.
- Fixed Android losing the scroll position when switching tabs or moving between list and grid views.
- Fixed incorrect Rating calculations on the Android SDGA import screen and a home screen widget that multiplied a single chart’s rating by 50.

## 1.4.0

### 中文

#### 新增

- 谱面预览（Android / iOS）：新增完整的 maimai 舞台渲染与音乐播放，包含音符、判定、特效、封面盘背景、answer/judge 音效，以及流速、不透明度等设置；支持节奏时间线、BPM 变化闪烁、KPS、屏幕常亮和导出。
- 歌曲详情新增当前成绩 Rating；宴谱支持进度点。进度点在 97%–100% 区间完整显示。

#### 变更

- Best 表重做（Android / iOS）：全新的 Rating 汇总卡展示新曲/旧曲 Rating 占比、平均达成率、DX 分数达成率、DX 星、平均单曲 Rating 和 B50/B15/B35 统计；B15/B35 分区展示；支持临时版本、容量、计算定数、理论 B50 和快速筛选。筛选与理论模式会同步影响汇总、列表和导出图片。理论 B50，按当前版本可用谱面与版本定数计算 35 + 15 的理论最高 Rating。
- 歌曲详情难度卡底部按钮改用 Miuix 默认按钮。
- Android 支持 CMF 调色板；统一 tint badge、筛选 chip 边框、成绩查询汇总卡、发送按钮圆角和歌单阴影等视觉细节，并优化应用内更新流程的交互与错误处理。

#### 修复

- 修复 iOS 社区别名无法正常搜索和展示，以及资源包下载显示的体积不准确。
- 修复 SGWCMAID 在 < Android 13 上的响应解码问题。

### English

#### Added

- Chart preview on Android and iOS: a full maimai stage renderer with music playback, including notes, judgments, effects, the jacket-disc background, and answer/judge SFX, plus note speed, opacity, and other settings. It supports a rhythm timeline, BPM-change flashes, KPS, keep-awake, and export.
- Song details now show the current score rating, and utage charts support progress dots. Progress between 97% and 100% is now fully displayed.

#### Changed

- Redesigned Best 50 screen on Android and iOS: the new Rating summary card shows the new/old rating share, average achievement, DX-score achievement, DX stars, average single-chart rating, and B50/B15/B35 stats. B15/B35 are presented in separate sections/tabs, with support for a temporary version override, capacity, calculation constants, theoretical B50, and quick filters. Filters and theoretical mode affect the summary, list, and exported image. Theoretical B50 calculates the maximum 35 + 15 rating using the selected version's available charts and version constants.
- The buttons at the bottom of the song-detail difficulty card now use the default Miuix button.
- Android now supports the CMF palette; unified visual details including tint badges, filter-chip borders, the Score Query summary card, send-button corner radius, and collection shadows, and improved the interaction and error handling of the in-app update flow.

#### Fixed

- Fixed iOS community aliases not being searchable or displayed correctly, and inaccurate asset bundle download sizes.
- Fixed SGWCMAID response decoding on Android versions below 13.

## 1.3.0

### 中文

- 支持使用国服登录二维码（SGWCMAID）获取游玩数据。

> 没必要解释，绝对的 MAJOR UPDATE，我懂得欣赏。但请注意，使用该功能则代表您允许我们在您的账号上增加一次登录记录但不写入任何游玩记录，which is 不正常在官方机台上，但没必要担心，其他查分器大抵也是同样的逻辑。

### English

- Supports retrieving gameplay data using the Chinese server login QR code (SGWCMAID).

> No need to explain—this is definitely a MAJOR UPDATE, and I appreciate it. Please note, however, that using this feature means you are allowing us to add a login record to your account without logging any gameplay activity—which is unusual on official cabinet—but there’s no need to worry; other score checkers generally operate on the same principle.

## 1.2.9

### 中文

#### 变更与修复

- `4fb6038a` 修复 Android 备份恢复流程，保留备份 protobuf 中未被当前版本识别的字段。
- `7ad1ffe7` 统一 iOS 与 Android 的国服版本识别逻辑，并补充版本计算测试。
- `9cadfcc4` 移除 Android 歌曲详情中不再使用的 `displaySyncStatus` 函数。
- `59ddff29` 修复 iOS 服务截止时间使用错误时区的问题，改用本地时区计算。
- `9eeed947` 修复 Android 容错计算器评级标签的背景颜色。
- `29703d14` Android 导航改用 `miui-nav`，重组应用页面入口和根页面转场。
- `44f917e1` Android 重构导航和页面构建逻辑，引入 chunithmd 风格的歌曲详情封面转场。
- `b8cc602f` 微调 Android 历史成绩卡片的文字字号和徽章布局。
- `1bb0c65e` 优化 Android 牌子进度从歌曲详情返回曲绘时的封面转场，并同步调整定数表和社区别名页面的转场内容。
- `e5fff217` 调整 Android 谱面类型和版本标签的圆角与字体粗细。
- `9d7c4f7f` Android 移植 chunithmd 的网格模式，新增可缩放封面网格、网格列数记忆、滚动定位和网格状态管理。
- `6ace5804` 修复 Android 底部栏的 Backdrop 背景处理。
- `d6ef9163` iOS 移植 chunithmd 的网格模式，歌曲、收藏夹和成绩查询支持封面网格及歌曲详情转场。
- `b83e6643` 调整 Android `ScannerCameraPreview` 的实现方式，使扫描相机预览支持液态玻璃导航栏效果。
- `c6b45d05` 修复 Android 歌曲详情中指示标签的形状，使其使用正确的圆角形状。
- `0efc39ad` Android 移植 chunithmd 的头像裁剪编辑器，改善全屏布局、缩放、旋转、拖动和裁剪预览交互。

### English

#### Changes and Fixes

- `4fb6038a` Fixed Android backup restores dropping protobuf fields unknown to the current app version.
- `7ad1ffe7` Unified CN-version detection between iOS and Android and added version-calculation coverage.
- `9cadfcc4` Removed the unused `displaySyncStatus` function from Android song details.
- `59ddff29` Fixed the iOS server cutoff using the wrong time zone by calculating it in the local time zone.
- `9eeed947` Fixed the rank-chip background color in the Android tolerance calculator.
- `29703d14` Switched Android navigation to `miui-nav` and reorganized root-page entry and transitions.
- `44f917e1` Reworked Android navigation and page construction, adding chunithmd-style cover transitions into song details.
- `b8cc602f` Fine-tuned Android play-history card typography and badge layout.
- `1bb0c65e` Improved the Android transition from song details back to jacket artwork in Plate Progress, along with related transition content in Constant Table and Community Alias.
- `e5fff217` Adjusted the Android chart-type/version badge corner radius and font weight.
- `9d7c4f7f` Transplanted chunithmd's grid mode to Android with zoomable cover grids, remembered column counts, scroll positioning, and grid state management.
- `6ace5804` Fixed the Android bottom-bar Backdrop handling.
- `d6ef9163` Transplanted chunithmd's grid mode to iOS, adding cover grids and song-detail transitions to Songs, Collections, and Score Query.
- `b83e6643` Changed Android `ScannerCameraPreview` implementation so the scanner preview works with the Liquid Glass navigation bar.
- `c6b45d05` Fixed the Android song-detail indication label to use the correct rounded shape.
- `0efc39ad` Transplanted chunithmd's avatar crop editor to Android with improved full-screen layout, zoom, rotation, panning, and crop preview interactions.

## 1.2.8.1

### 中文

#### 新增

- Android 新增应用内 CI 更新：启动时静默检查 main 分支构建，也可在设置「关于」中手动检查；MIUIX 弹窗显示当前与新构建的提交数、分支、提交作者、构建时间和变更记录，并提供 GitHub 完整变更链接。
- 支持下载适合设备 ABI 的 APK、显示下载进度、取消与重试，并在后台继续下载及重启后恢复状态；安装前校验文件完整性、包名、版本和签名，提供未知应用安装授权引导。
- 更新弹窗支持分享 APK 直链，底部改为左侧「分享」、右侧「下载」，点击空白区域关闭。
- main 分支 CI 将四种 ABI 的裸 APK 发布到 R2，提供免登录下载，仅保留最新 main 构建；其他分支继续使用 GitHub Artifacts。

#### 变更

- Android 歌曲列表、详情、Best 50 和吃分推荐等页面的长文本采用边缘渐隐的跑马灯效果。
- Android 新增适配系统主题着色的单色启动图标，移除独立的深色启动图标。
- 移除 Android 吃分推荐页面多余的下拉刷新交互。

#### 修复

- 歌曲 ID 数据改为从 ADX 公开目录生成，避免网站访问限制导致定时构建失败。

### English

#### Added

- Added Android in-app CI updates with silent startup checks for main builds and a manual check in Settings → About. The MIUIX dialog shows current and new commit counts, branch, commit author, build time, changelog, and a link to the full GitHub comparison.
- Added device-compatible APK downloads with progress, cancellation, retries, background downloading, and restoration after reopening the app. File integrity, package name, version, and signing compatibility are checked before installation, with guidance for granting installation permission.
- Added APK direct-link sharing to the update dialog, with Share on the left and Download on the right. Tap outside the dialog to dismiss it.
- Main CI now publishes raw APKs for all four ABIs to R2 for downloads without signing in, retaining only the latest main build. Other branches continue to use GitHub Artifacts.

#### Changed

- Added fading marquee text for long labels across Android song lists, song details, Best 50, rating recommendations, and other screens.
- Added a monochrome Android launcher icon for system theme tinting and removed the separate dark launcher icon.
- Removed the redundant pull-to-refresh interaction from Android rating recommendations.

#### Fixed

- Switched song ID generation to the public ADX catalog so website access restrictions no longer break scheduled builds.

## 1.2.8

### 中文

#### 新增

- 恢复 iOS 与 Android 的水鱼（Diving-Fish）和落雪（LXNS）成绩导入，客户端直接连接对应服务；水鱼支持设备码授权。
- 新增跨平台手动云备份与恢复，备份包含档案、成绩、游玩记录、收藏夹和设置，每个游戏保留最近三份；恢复前保存本地回滚副本。
- 设置页新增后端服务状态显示。

#### 变更

- 账号与云服务迁移到 Rhythmeta，账号网站改为 `dash.rhythmeta.org`。原有账号继续有效，迁移后需重新登录；旧逐条云同步改为手动备份与恢复。
- 收藏夹分享链接改为 `https://dash.rhythmeta.org/collection/MMD2.…`，仅保留 MMD2 快照解析，移除“云端最新”分享和 UUID 导入；网页支持免登录预览和打开 App 导入。
- 统一歌曲详情的当前最佳与历史成绩布局，使用 tint badge 显示星数、FC 和 FS，并调整排序入口；收起谱面卡片时隐藏评级与星数。
- iOS 的 B50 和吃分推荐采用 tint badge；两端吃分推荐补充定数，按“谱面类型、定数”的顺序显示。
- 首页档案的服务器标签改为 tint badge；版本标签在浅色模式下按背景调整文字颜色，深色模式下使用白色文字。
- 拟合定数和定数变化历史移到当前最佳成绩下方，拟合定数显示在前。
- 恢复 iOS 导入页面的完整布局，调整账号、备份和退出登录界面，精简云同步相关文案。
- 移除开字母小游戏。

#### 修复

- 修复旧谱面追加的 Re:MASTER 被错误归入 B15 的问题，使其保留在 B35，并修正历史版本筛选的分类行为。
- 修复 Android 导入历史记录迁移时 ID 冲突和过大导致记录丢失的问题。
- 修复 iOS 当前最佳和历史成绩中的达成率换行问题。
- 修复 Android 容错计算器未使用曲绘取色强调色的问题。
- 修复导入完成提示在退出页面后再次进入时重复显示的问题。

### English

#### Added

- Restored Diving-Fish and LXNS score imports on iOS and Android through direct connections to each provider, with device-code authorization for Diving-Fish.
- Added portable manual cloud backups and restores for profiles, scores, play history, collections, and settings. Each game retains the latest three backups, and a local rollback copy is saved before restoring.
- Added backend service status to Settings.

#### Changed

- Moved accounts and cloud services to Rhythmeta, with the account website at `dash.rhythmeta.org`. Existing accounts remain valid but require signing in again after migration. Manual backups and restores replace the old per-record cloud sync.
- Moved collection links to `https://dash.rhythmeta.org/collection/MMD2.…`. Only MMD2 snapshots are supported; removed latest-cloud sharing and UUID imports. The web page supports public previews and opening collections in the app.
- Unified personal-best and play-history layouts in song details, with tinted star, FC, and FS badges and updated sorting controls. Collapsed chart cards hide ranks and stars.
- Applied tinted badges to iOS B50 and rating recommendations. Recommendations on both platforms now show the chart type followed by the chart constant.
- Applied tinted server badges to home-screen profiles. Version-badge text adapts to its background in light mode and uses white in dark mode.
- Moved fitted constants and constant-change history below the personal best, with fitted constants first.
- Restored the full iOS import-page layout, refined account, backup, and logout screens, and simplified cloud-sync wording.
- Removed the letter game.

#### Fixed

- Fixed appended Re:MASTER charts from older charts being assigned to B15 instead of B35, and corrected classification when selecting historical versions.
- Fixed Android imported-history migration losing records with colliding or oversized IDs.
- Fixed achievement percentages wrapping in iOS personal-best and play-history rows.
- Fixed the Android tolerance calculator ignoring the accent color extracted from the song jacket.
- Fixed import-completion messages appearing again after leaving and reopening the import page.

## 1.2.7.1

### 中文

#### 新增

- 定数表页面支持筛选
- 补全 iOS 侧定数表页面的预览

### English

#### Added

- Constant Table Page now support filter
- Complete the preview for the iOS-side Constant Table Page

## 1.2.7

### 中文

#### 新增

- 开字母小游戏

### Englih

#### Added

- Letter-game

## 1.2.6.2

### 中文

#### 新增

- Android 侧新增完全体主题设置页面

#### 修复

- 修复从定数表打开歌曲详情后返回时列表滚动位置丢失的问题。
- 修复随机歌曲页面打开歌曲详情时返回层级和过渡期间的交互问题。

#### 变更

- 优化 Android 外观设置预览，使用 maimaid 主页的档案卡、Best 50 卡片和双列功能卡布局。
- 预览支持普通底栏和悬浮底栏，并根据底栏玻璃开关显示透明效果；普通底栏贴合设备预览底部。
- Monet 颜色关闭时，预览使用内置静态色板；设备预览采用屏幕比例和圆角样式。
- 页面缩放改为保持系统字体比例，并支持通过弹窗输入 80%–110% 的缩放值。
- 调整歌曲详情页面的信息卡、标签和成绩输入框边框样式。

### English

#### Added

- Android now support full functional theme settings page.

#### Fixed

- Fixed the constant table losing its scroll position after opening and closing a song detail page.
- Fixed navigation layering and interaction issues while opening or returning from song details in Random Song.

#### Changed

- Updated the Android appearance preview with maimaid's profile card, Best 50 card, and two-column function-card layout.
- Added preview states for the standard and floating bottom bars, including the translucent glass treatment and bottom-aligned standard bar.
- The preview uses the built-in static palette when Monet colors are disabled and follows the device aspect ratio and rounded-corner style.
- Improved page scaling by preserving the system font scale and adding a dialog for 80%–110% values.
- Updated borders for song-detail information cards, metadata chips, and score-entry fields.

## 1.2.6.1

### 中文

#### 新增

- 收藏夹新增 MMD2 分享格式，支持通过公开链接分享和导入收藏夹，并可选择分享当前快照或云端最新版本。
- iOS 与 Android 的扫描模型改为按需下载，支持模型清单校验和更新，减少应用初始体积。

#### 变更

- 静态资源、歌曲封面和预设头像统一请求 PNG，提升图片解码兼容性。
- 收藏夹链接导入现在会先显示确认对话框。
- 歌曲详情的收藏按钮改用心形图标。

#### 修复

- 修复 Android 收藏夹页面缺少谱面版本信息的问题。

### English

#### Added

- Added the MMD2 collection-sharing format with public collection links, import support, and choices between sharing the current snapshot or the latest cloud version.
- Added on-demand scanner model downloads on iOS and Android with manifest validation and updates, reducing the initial app size.

#### Changed

- Switched static-asset, song-cover, and preset-avatar requests to PNG for broader image-decoding compatibility.
- Added a confirmation prompt before importing a collection link.
- Replaced the favorite star icon in song details with a heart icon.

#### Fixed

- Fixed missing chart-version information on Android collection pages.

## 1.2.6

### 中文

#### 新增

- iOS 与 Android 新增歌曲收藏功能，支持创建、重命名、删除和排序收藏夹及收藏谱面，并支持通过剪贴板导入和分享导出。
- Otogame 导入现在支持读取 B50 成绩。
- Android 端现在支持暗色 Adaptive Icon。

#### 变更

- 优化 iOS 与 Android 云端备份和恢复流程，按档案增量同步数据并减少重复查询和传输。
- 批量处理成绩历史和同步查询，提升大档案数据关联与同步速度。
- 调整 Rating++ 推荐排序，统一按潜在提升、拟合难度差和目标达成度排序。
- Otogame 导入游玩记录最多读取前四页，降低触发 429 限流的概率。
- 收藏夹数据纳入 iOS 与 Android 云端同步。

#### 修复

- 修复 Android 发布版 R8 移除 WorkManager 无参构造函数导致 Glance 小组件更新任务无法启动的问题。

### English

#### Added

- Added song collections to iOS and Android, with support for creating, renaming, deleting, and reordering collections and chart entries, plus clipboard imports and shared exports.
- Added B50 score imports to Otogame imports.
- Android now support dark Adaptive Icon.

#### Changed

- Improved iOS and Android cloud backup and restore with profile-scoped incremental synchronization and less redundant querying and transfer.
- Batched score-history and synchronization queries to improve large-profile data association and sync speed.
- Updated Rating++ recommendation ordering to consistently use potential gain, fit-difficulty gap, and target achievement.
- Limited Otogame playlog imports to four pages to reduce 429 rate-limit responses.
- Included collection data in iOS and Android cloud synchronization.

#### Fixed

- Fixed Android release builds where R8 removed WorkManager's parameterless constructor and prevented Glance widget update tasks from starting.

## 1.2.5

### 中文

#### 新增

- Android 现在有三种大小的小组件，分别是 2x2, 2x4, 3x4。

#### 修复

- 修复 Android 备份到云端时因一次性构造超大同步请求和全量回拉云端数据导致的内存溢出。
- 修复 DivingFish 导入将成绩快照错误写入游玩历史的问题。
- 清理旧版 DivingFish 导入产生的批量伪游玩记录。

#### 变更

- Android 云端备份改为按档案分批上传，避免大档案占用过多内存。
- iOS 与 Android 云端同步过滤旧版批量伪游玩记录。

### English

#### Added

- Android now offers three sizes of widgets: 2x2, 2x4, and 3x4.

#### Fixed

- Fixed Android cloud backups running out of memory while constructing large sync requests and pulling the entire cloud dataset.
- Fixed Diving Fish imports incorrectly creating play-history records from score snapshots.
- Removed batched fake play records created by legacy Diving Fish imports.

#### Changed

- Changed Android cloud backup to upload profile data in bounded batches.
- Added legacy batched play-record filtering to iOS and Android cloud synchronization.

## 1.2.4.1

### 中文

#### 修复

- 修复 Android 10 静态资源 URL 编码兼容性问题。
- 修复静态数据包同步和 ONNX 模型初始化的内存溢出问题。
- Android 曲绘下载并发数从 6 提升至 12。
- 提升 48 MB 应用堆设备上的启动稳定性。

### English

#### Fixed

- Fixed Android 10 compatibility for static asset URL encoding.
- Fixed out-of-memory failures during static bundle synchronization and ONNX model initialization.
- Increased concurrent Android cover downloads from 6 to 12.
- Improved startup stability on devices with a 48 MB application heap limit.

## 1.2.4

### 中文

#### 新增

- iOS、Android 和 Dashboard 的 Diving Fish 导入改用 OAuth 授权，支持读取成绩并通过 `prober.records.write` 权限将成绩同步回 Diving Fish。
- 后端新增 Diving Fish OAuth 凭证管理、刷新和导入会话支持。

#### 变更

- 静态数据包改由独立静态资源服务提供，客户端根据设备解码能力请求合适的图片格式，并保留原图回退。
- iOS 与 Android 的档案编辑页面移除 B50 容量和凭证设置，已有配置与凭证继续保留。
- 调整 iOS Diving Fish 导入操作的按钮样式，使其与设置页其他更新操作保持一致。
- iOS 与 Android 版本升级至 1.2.4，构建号继续使用 Git 仓库提交数。

#### 修复

- 修复 Diving Fish OAuth 回调可能报告 `invalid code_verifier` 的问题。
- 修复 iOS 新建档案的服务器设置可能回退、档案删除延迟以及操作档案时跳转到其他档案的问题。
- 修复 iOS 新建档案时网络同步阻塞编辑界面的问题；档案现在先在本地提交，再于后台同步。
- 修复 Android 登录和退出图标的自动镜像构建警告。

### English

#### Added

- Replaced Diving Fish imports on iOS, Android, and Dashboard with OAuth authorization, including score reads and score synchronization through the `prober.records.write` scope.
- Added backend support for Diving Fish OAuth credential storage, refresh, and import sessions.

#### Changed

- Moved static bundles to the dedicated static-asset service, with clients requesting image formats supported by each device and retaining original-image fallback.
- Removed B50 capacity and credential settings from profile editors on iOS and Android while preserving existing values.
- Updated the iOS Diving Fish import actions to match other update controls in Settings.
- Updated iOS and Android to version 1.2.4 while continuing to derive build numbers from the Git commit count.

#### Fixed

- Fixed Diving Fish OAuth callbacks reporting `invalid code_verifier`.
- Fixed iOS profile server settings reverting, delayed profile deletion, and operations unexpectedly switching to another profile.
- Fixed network synchronization blocking the iOS editor while creating a profile; profiles now commit locally before background synchronization.
- Fixed Android build warnings for login and logout icons by using auto-mirrored variants.

## 1.2.0

### 中文

#### 新增

- iOS 与 Android 的 Best 50 新增互斥的拟合定数和版本定数模式，导出图片使用当前计算模式对应的定数。
- iOS 与 Android 的歌曲难度卡片新增定数变化历史，按版本从新到旧排列，并通过变化量、方向箭头和颜色标记升降。
- 歌曲新增分谱面类型的加入版本信息；同时包含标准谱面和 DX 谱面的歌曲使用双色版本徽标。

#### 变更

- iOS 与 Android 的 Best 50、推荐、成绩查询、定数表、随机选曲、扫描、段位和牌子进度统一按当前档案所属服务器应用谱面规则和定数。
- 歌曲详情显示当前谱面类型的主难度加入版本；追加难度的加入版本显示在展开后的难度卡片中。
- 静态数据包、歌曲封面和 LXNS 预设头像迁移至 R2，图片优先请求 AVIF，并保留原图回退。
- iOS 与 Android 版本升级至 1.2.0，构建号统一取 Git 仓库提交数。

#### 修复

- 修复谱面定数可能使用非当前档案服务器数据的问题。
- 修复生成静态数据包时宴谱歌曲匹配不准确的问题。
- 修复 Android 歌曲版本徽标超出预期范围的问题。

### English

#### Added

- Added mutually exclusive fitted-constant and version-constant modes to Best 50 on iOS and Android, with image exports using the selected calculation constants.
- Added per-chart constant history to expanded song difficulty cards, ordered from newest to oldest with colored change amounts and direction indicators.
- Added chart-specific release-version details and split-color version badges for songs containing both standard and deluxe charts.

#### Changed

- Applied profile-aware server chart rules and constants across Best 50, recommendations, score queries, constant tables, random song selection, scanning, Dan, and plate progress on iOS and Android.
- Updated song details to show the main release version for the selected chart type and the release version of an appended difficulty inside its expanded card.
- Moved static bundles, song jackets, and LXNS preset avatars to R2-backed delivery with AVIF image requests and original-image fallback.
- Updated iOS and Android to version 1.2.0 and derived their build numbers from the repository commit count.

#### Fixed

- Fixed chart constants being resolved against a server other than the active profile's server.
- Fixed Utage song matching while building static bundles.
- Fixed Android song-version badges stretching beyond their intended bounds.

## 1.1.7

### Added

- Added Simplified Chinese, Traditional Chinese, Japanese variant-character, and compatibility-character matching to song search on iOS and Android.
- Added Utage chart-fit details, including note counts and fitted maximum DX scores, to difficulty details on iOS and Android.
- Added paged Dan chart sections on iOS.

### Changed

- Upgraded Android OCR recognition to the PP-OCRv6 small multilingual model.
- Synchronized Utage chart-stat resolution and score-detail presentation across iOS and Android.

### Fixed

- Fixed Android Utage recognition when multiple charts share the same maximum DX score.
- Fixed Android Utage recognition against stale chart statistics by validating recognized note counts and exact chart data.
- Fixed Android score validation and persistence to honor the recognized Utage maximum DX score.

## 1.1.4

### Added

- Added separate new-song and old-song recommendation pages with incremental loading in groups of 10.
- Added live CN chart-availability validation against the LXNS playable song list during static bundle builds.

### Changed

- Updated Best 50 capacity fields to apply changes after editing finishes.
- Replaced difficulty badges in Best 50 and recommendation rows with compact jacket-side difficulty indicators.
- Limited recommendation candidates to 100 per category, or 50 per category for profiles without scores.
- Updated unsigned IPA builds to use the `MAIMAID_API_URL` repository secret.

### Fixed

- Fixed Japanese and international Best 50 classification from CiRCLE onward to include charts from the current and immediately previous versions in B15.
- Classified CN preview charts in B35 until their version becomes the current CN version.
- Removed the achievement-to-rating table from Utage difficulty cards on iOS and Android.
- Fixed PRiSM and PRiSM PLUS version matching when calculating Best 50 buckets.
- Fixed inflated recommendation gains when a Best 50 bucket has not reached its configured capacity.

## 1.1.3

### Added

- Added live score refresh across the home dashboard, song list, score query, dan, and plate views.
- Added compact stacked rating, FC, and FS badges to score-query grid cells and score-enabled constant-table exports.
- Added CN profile-aware score upload gating for Diving Fish and LXNS integrations.

### Changed

- Updated CN version detection to use a 15-month cutoff and stop at partially released generations.
- Moved static-data refresh and cloud backup to explicit user-triggered flows, with one backup on app launch.
- Removed latest-version and profile identifier details from profile editing.
- Improved profile-list loading and score-save responsiveness.
- Normalized FC/AP status values across score storage, imports, badges, and plate calculations.
- Updated the Android application namespace to `org.rhythmeta.maimaid`.

### Fixed

- Fixed score imports from Diving Fish and LXNS requiring a follow-up cloud restore before appearing in the app.
- Fixed scanner photo capture crashes caused by Photos transaction actor isolation.
- Fixed scanner photo saving for Full Access photo-library authorization.
- Improved scanner camera framing and raised the live preview quality preset.
