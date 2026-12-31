# 琉璃 Lucent · 抖音 / 小红书 / B站 / 微信视频号 无水印解析 (Android)

<p align="center">
  <b>真·实时 120fps 液态玻璃美学 × 四大平台无水印多档位画质解析 × 一键直存手机相册 × 多通道国内直连在线更新</b>
</p>

## ✨ 核心特性

### 1. 真·液态玻璃光学引擎 (Real-Time Liquid Glass)
- **双层实时光学采样架构**：
  - 背景层采样 **4 套 AGSL 程序化立体丝绸工作室壁纸**（深海丝绸 / 晨雾梨白 / 暮光琥珀 / 苍穹翡翠）。
  - 页面层实时采样**整个可滚动页面（封面图片、卡片、文字）**，悬浮底部液态玻璃导航栏与弹窗在页面滚动时实时产生 **凸透镜弯曲折射 + 七色棱镜色散 + Fresnel 双层定向高光**。
- **iOS 26 风格可拖拽液态玻璃导航栏**：支持点按与水平拖拽滑动，触发 0dp 晶透放大透镜、速度弹性形变与指尖光晕反馈。
- **原生 `Modifier.Node` 120fps 优化**：零滚动重组、空闲零 GPU 功耗、遵循 Apple Liquid Glass HIG 避免嵌套冗余模糊层。

### 2. 四大平台无水印多画质解析
- **抖音**：支持 `v.douyin.com` 短链、分享口令、网页链接与 ID，四层容错引擎（SSR `_ROUTER_DATA` → ItemInfo → 内置 WebView → 可选备用接口），支持 4K / 1080P / 720P / 540P 多档位无水印视频（含 ExoPlayer 原画预览）与无水印图文。
- **小红书**：支持 `xhslink.com` 短链与 `xiaohongshu.com` 完整链接（自动保留 `xsec_token`），支持提取 `originVideoKey` 无水印主视频、无水印高清 JPEG 图集及 **Live Photo 实况动态视频**，遇风控自动切入本机 WebView 兜底。
- **B站（哔哩哔哩）**：支持 `b23.tv` 短链、`bilibili.com/video/BV...` / `av...` 与多 P 分集 `?p=N`，免登录直连提取音画合一渐进式 MP4（720P / 360P），支持在设置中可选登录 B站账号解锁 1080P+。
- **微信视频号**：支持 `weixin.qq.com/sph/...` 短链、`channels.weixin.qq.com` 与 `finder.video.qq.com` 直链，内置液态玻璃网页授权窗口一键登录腾讯元宝（凭据仅存本机，随时可清除），支持提取原画无水印、H.264 高清版、H.265 省流版与视频号图文。
- **一键复制作品文案**：独立液态玻璃文案卡片支持 **一键复制完整文案**、**去 `#话题` 纯文案复制**、**展开/收起全文** 与 **长按自由划选**，自动补齐 B站简介并清理小红书 `[话题]` 标记；解析记录列表同样支持一键快捷复制。
- 支持 **剪贴板自动识别平台**、**解析记录分平台分类筛选** 与系统 **「分享 → 更多 → 琉璃」** 直达解析。

### 3. 一键直存系统相册 (MediaStore)
- 通过 Android 原生 `MediaStore` (`IS_PENDING` 原子写入) 将无水印视频写入 `Movies/Lucent`，将无水印原图与封面写入 `Pictures/Lucent`，Android 10–15 零权限弹窗，支持进度与瞬时网速展示。

### 4. 国内免代理多通道在线自动更新
- 自动容灾轮询 6 条线路：`GitHub API` / `testingcf.jsdelivr.net` (`update.json`) / `gh-proxy.com` / `releases.atom` 镜像 / `cdn.jsdelivr.net` / `ghproxy.net`。
- APK 下载自动在多镜像与直连间切换，配合 `FileProvider` 实现应用内无缝升级。

---

## 🚀 后续推送新版本流程

1. 修改 `app/build.gradle.kts` 中的 `versionCode` 与 `versionName`（例如 `1.2.0`）。
2. 使用同一份本地签名密钥打包：`gradle assembleRelease`。
3. 同步更新仓库根目录 `update.json`（让国内免代理 CDN 节点瞬间感知新版本），并在 GitHub 新建 Release（Tag `v1.2.0`）上传新版 APK 与更新说明。

---

## 🙏 开源致谢

- **[Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)** (Apache License 2.0)：AGSL SDF 圆角矩形光学折射、色散、交互光晕与液态组件设计灵感。
- **[JoeanAmier/XHS-Downloader](https://github.com/JoeanAmier/XHS-Downloader)**：小红书 `__INITIAL_STATE__`、`originVideoKey` 及无水印原图提取参考。
- **[ga-ven/douyin-wx-video-download](https://github.com/ga-ven/douyin-wx-video-download)** / **[ltaoo/wx_channels_download](https://github.com/ltaoo/wx_channels_download)** / **[QinGeneral/wx-downloader](https://github.com/QinGeneral/wx-downloader)** (MIT)：微信视频号 `weixin.qq.com/sph` 两步解析协议参考。
- **[BSY-shuo/douyin-dl](https://github.com/BSY-shuo/douyin-dl)** (MIT) & **[noctiro/DouyinDL](https://github.com/noctiro/DouyinDL)**：抖音无水印解析与 MediaStore 相册保存参考。
