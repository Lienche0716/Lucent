# 琉璃 Lucent · 抖音无水印极速解析 (Android)

<p align="center">
  <b>液态玻璃光学美学 × 多引擎抖音无水印解析 × 一键直存手机相册 × GitHub Releases 在线自更新</b>
</p>

## ✨ 核心特性

### 1. 真·液态玻璃美学 (Liquid Glass Optics)
- **实时光学折射与七色棱镜色散 (Android 13+ / API 33+)**：基于 Jetpack Compose `GraphicsLayer` 实时采样底层流动极光与封面漫反射背景，通过原生 `RenderEffect` 串联 **Vibrancy 色彩提亮 → 高斯磨砂模糊 → AGSL SDF 圆角凸透镜折射 & 7 通道光谱色散 → Fresnel 定向高光边缘**。
- **全版本优雅降级**：Android 12 自动启用原生 `RenderEffect` 实时背景磨砂；Android 8–11 自动降级为多层通透高光玻璃质感。
- **封面光晕联动 (Ambient Cover Bloom)**：解析成功后，作品封面自动柔化并绽放为流动背景极光，整个界面随之呼吸律动。
- **双主题 + 实时调参**：内置「暗夜极光 / 冰川晨光 / 跟随系统」主题，支持实时调节液态折射强度与棱镜色散开关。

### 2. 多引擎抖音无水印解析
- **智能链接识别**：粘贴整段杂乱抖音分享口令、短链 (`v.douyin.com`)、网页链接或作品 ID 均可自动提取；支持 **剪贴板自动感知** 与 **抖音系统「分享 → 更多」直达解析**。
- **四层容错解析引擎**：
  1. **直连 SSR 引擎**：解析 `iesdouyin.com` 分享页 `window._ROUTER_DATA`，优先按分辨率/码率提取最高清晰度无水印流 (`playwm → play`)。
  2. **直连 API 引擎**：自动回退 `iesdouyin` iteminfo 接口。
  3. **内置离线 WebView 兜底引擎**：当直连触发 JS 骨架或反爬校验时，由本机 Chromium 静默完成渲染提取，不依赖第三方中转。
  4. **可选备用云端接口**：在设置中可自由开关。
- **全面支持视频 & 无水印图文 (图集)**：既支持高清无水印视频（支持应用内 ExoPlayer 无水印原画预览），也支持抖音图文多图预览与一键全存。

### 3. 一键直存手机相册 (MediaStore)
- 通过 Android 原生 `MediaStore` (`IS_PENDING` 原子写入机制) 将无水印视频直接存入 `Movies/Lucent`，将封面与无水印图文存入 `Pictures/Lucent`。
- **Android 10–15 零存储权限弹窗**，下载实时展示进度条、已下载体积与瞬时网速，支持随时取消并自动清理残余占位记录。

### 4. 在线版本更新 (GitHub Releases)
- 内置 `GitHubUpdateManager`，自动查询 `https://api.github.com/repos/Lienche0716/Lucent/releases/latest`。
- 支持语义化版本比对、液态玻璃弹窗展示 Release Notes 版本说明、应用内流式下载 APK 并通过 `FileProvider` 调起系统安装器完成覆盖升级。
- 内置 **GitHub 加速通道开关** 与 **自定义更新仓库配置**，后续推送新版本只需在 GitHub 创建新 Release（例如 `v1.1.0`）并上传签名 APK 即可全自动推送到手机端。

---

## 🚀 后续如何推送新版本（在线更新工作流）

1. 修改 `app/build.gradle.kts` 中的 `versionCode`（+1）和 `versionName`（如 `"1.1.0"`）。
2. 使用**同一份签名密钥**（本地 `keystore/lucent-release.jks`，请务必妥善备份，切勿上传到公开仓库）执行打包：
   ```bash
   ./gradlew assembleRelease
   ```
3. 在 GitHub 仓库 `Lienche0716/Lucent` 新建一个 Release：
   - Tag 填写 `v1.1.0`
   - Release 正文填写更新说明（将直接展示在 App 更新弹窗中）
   - 上传编译好的 `Lucent-v1.1.0-release.apk`
4. 已安装旧版本的手机打开 App 后（或在「设置 → 立即检查更新」），即可收到弹窗并一键在线下载安装。

---

## 🙏 开源致谢

- **[Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)** (Apache License 2.0)：AGSL SDF 圆角矩形光学折射、7 通道色散与定向高光着色器数学模型。
- **[BSY-shuo/douyin-dl](https://github.com/BSY-shuo/douyin-dl)** (MIT License) & **[noctiro/DouyinDL](https://github.com/noctiro/DouyinDL)**：抖音分享链接解析与 MediaStore 相册写入设计参考。

## 📄 License

本项目代码基于 **MIT License** 开源，AGSL 液态玻璃着色器数学模型沿用 Apache License 2.0 声明。仅供个人学习与技术交流使用，请尊重原创作者版权。
