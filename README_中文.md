# 雾境遗迹 Android 项目（可热更新原型）

这是一个 Android Studio 项目骨架：APK 内置首发游戏，启动时从 HTTPS 更新清单检查游戏资源更新。更新包下载后进行 SHA-256 校验和安全解压，再切换到新版本目录；断网或下载失败时继续运行 APK 内置/上一个已安装版本。

## 重要说明
- 当前环境没有 Android SDK / Gradle，因此这里交付的是可导入 Android Studio 的项目源码，不是已编译、签名的 APK。
- 发布前必须把 `MainActivity.kt` 中的 `manifestUrl` 改成你控制的 HTTPS 地址。
- Web 游戏中的 Three.js 当前从 CDN 加载；若希望真正离线运行，应把 Three.js 文件下载到 `assets/www/` 并把 HTML 的 CDN script 改为本地相对路径。
- 目前是资源热更新机制，不更新 APK 原生代码。原生功能、权限或 WebView 容器变化仍需发布新 APK。
- 生产环境建议再加签名校验（Ed25519 等）、下载大小限制、更新包版本回滚和服务器访问日志。SHA-256 用于传输完整性校验，不等同于发布者身份认证。

## 用 Android Studio 构建
1. 安装 Android Studio（含 Android SDK 35）和 JDK 17。
2. Android Studio 选择 **Open**，打开本项目文件夹。
3. 等待 Gradle Sync 完成。
4. 选择 Build > Build Bundle(s) / APK(s) > Build APK(s)。
5. 测试安装 `app/build/outputs/apk/debug/app-debug.apk`。
6. 正式发布需配置自己的签名密钥，构建 release APK。

## 更新服务器目录
将以下两个文件放到 HTTPS 服务器同一目录：
- `manifest.json`
- `game-1.0.1.zip`

ZIP 内必须是 `www/index.html`（即压缩包根目录下有 www 文件夹）。

清单格式：
```json
{
  "version": "1.0.1",
  "minAppVersion": 1,
  "packageUrl": "https://你的域名/fog-relics/game-1.0.1.zip",
  "sha256": "这里填写ZIP文件的SHA256十六进制值",
  "notes": "修复战斗判定并增加新地图"
}
```

## 如何制作一个游戏热更新包
1. 把新版游戏入口放在 `www/index.html`。
2. 将 `www` 文件夹压缩成 ZIP，确保 ZIP 根目录直接包含 `www/`。
3. 计算 ZIP 的 SHA-256。
4. 上传 ZIP。
5. 更新 HTTPS 上的 `manifest.json` 中的版本号、下载地址和 SHA-256。
6. 玩家下次启动 APK 时会自动检查并安装资源更新。

## 项目结构
- `app/src/main/assets/www/index.html`：内置首发游戏
- `app/src/main/java/.../MainActivity.kt`：WebView 容器与更新器
- `app/build.gradle`：Android 构建配置


## 免费托管方案：GitHub Pages + GitHub Actions

本项目已附带两个工作流：
- `.github/workflows/android-build.yml`：云端编译 Debug APK，并把 APK 作为 Actions artifact 提供下载。
- `.github/workflows/pages.yml`：把 `docs/` 发布到 GitHub Pages，托管热更新清单和 ZIP。

### 你需要手动完成一次 GitHub 设置
1. 注册/登录 GitHub，创建一个 **Public** 仓库，例如 `fog-relics`。
2. 把本项目 ZIP 解压后，上传其中全部文件到仓库根目录并提交到 `main`。
3. 在仓库 Settings → Pages → Build and deployment 中选择 **GitHub Actions**。
4. 修改 `app/src/main/java/com/example/fogrelics/MainActivity.kt` 的 `manifestUrl`：
   `https://YOUR-GITHUB-USERNAME.github.io/YOUR-REPOSITORY/updates/manifest.json`
   替换成你的 GitHub 用户名和仓库名。
5. 修改 `docs/updates/manifest.json` 里的 `packageUrl`，替换成：
   `https://YOUR-GITHUB-USERNAME.github.io/YOUR-REPOSITORY/updates/game-1.0.1.zip`
6. 提交更改。Actions 完成后，Pages 会发布更新文件；Android Build 工作流会生成 APK artifact。
7. 在仓库 Actions → Build Android APK → 最新运行记录 → Artifacts 下载 `fog-relics-debug-apk`。

### 免费方案的边界
- GitHub Pages 适合公开、静态的游戏更新文件，不是数据库或动态服务器。
- Public 仓库内容公开；不要把签名密钥、密码、令牌或个人资料放入仓库。
- Debug APK 仅适合测试，不适合正式商店发布。正式发布需创建并安全保管签名密钥，配置 Release 构建。
- 当前更新器是基础原型：SHA-256 防止文件损坏，但没有验证更新发布者签名。公开上线前建议加入 Ed25519 签名验证、包大小限制、更新回滚与版本保留。
- 首次 APK 内嵌游戏可以离线启动，但目前游戏 HTML 从 CDN 加载 Three.js，首次运行仍需要网络。正式版应把 Three.js 库一并放入 assets。
