# rotate 项目 instructions

安卓原生（Kotlin + 原生 Views）旋转方向工具：控制中心双磁贴（循环磁贴 横屏↔竖屏、翻转磁贴标准↔反向），app 内直选（含自动）与方向/外观设置。**开发规范、UI 样式、交付习惯全按 Flutter 应用族全局规矩**（暗色默认双主题 token、柔光背景、像素 logo、设置页卡片、应用内静默更新）；本文件只写本仓库特有的命令、契约与授权。

## 项目级收尾授权（用户 2026-12-16 确认，优先于全局逐次确认铁律）

代码改动任务收尾**自动**执行，无需逐次确认：bump 版本 → verify（lint+单测）→ commit+push → CI 发版 → 版本化 apk 拷到 `~/Downloads/rotate_<ver>.apk`。纯文档/instructions 改动只 commit+push。首版 1.0.0。

## 构建与验证

```bash
export JAVA_HOME=$HOME/Library/Java/JavaVirtualMachines/corretto-21.0.3/Contents/Home
export ANDROID_HOME=$HOME/Library/Android/sdk
./gradlew :app:lintDebug :app:testDebugUnitTest :app:assembleRelease --console=plain
```

- Gradle 9.3.1 wrapper + AGP 9.1.0 + Kotlin 2.4.0（rssReader 同款缓存）；`android.builtInKotlin=false`/`android.newDsl=false` 必须保留。
- Gradle 9 的 settings 脚本**没有 `allprojects`**，仓库声明用 `dependencyResolutionManagement`（曾因此编译失败）。
- 海外依赖走 Clash：`~/.gradle/gradle.properties` 已配 systemProp 代理（127.0.0.1:1087，nonProxyHosts 含 kekeyuyin/aliyuncs）；shell env 代理对 Gradle daemon 无效，别删该文件。
- apk 签名验证用 `apksigner verify --print-certs`（build-tools/36.0.0）；`keytool -printcert -jarfile` 对 v2/v3 签名报「不是已签名的 jar」是误报。
- 版本号唯一真源 `gradle.properties` 的 `rotateVersion`；versionCode = major*10000+minor*100+patch。CI 由该文件变更触发。

## 签名与发布契约

- 正式 keystore 可能只存 CI secrets（部分机器无 `~/.config/rotate-release/`，2026-12-17 实测）：缺 `key.properties` 时 assembleRelease 回退 **debug 签名**，本地包不可交付；交付一律 `gh release download` 取 CI 正式签名包。CI secrets：`ROTATE_KEYSTORE_BASE64`/`ROTATE_KEY_PASSWORD`/`ROTATE_WEBDAV_URL`（webdav 根，不含 /updates）/`ROTATE_WEBDAV_USER`/`ROTATE_WEBDAV_PASS`，经 gh 注入不回显。
- `~/.config/webdav/webdav.env` 含空行：取值必须 `grep -v '^$'` 后按 1=url 2=user 3=pass（曾按裸行号取到空 user，CI 镜像步静默跳过）。
- 发布顺序：**WebDAV 先传 → GitHub release**；双端各只留最新 3 版（CI prune）。`gh release create --generate-notes` 会偶发 HTTP 500（2026-12-17 连续两次实测）：workflow 已内置降级 plain `--notes` + 15s 重试 + 部分创建改 `gh release upload --clobber`；本机 gh token 无 workflow scope，`--target <sha>` 建 tag 会被拒 → 先 `git push origin v<ver>` 再对已有 tag 建 release。仍失败就 `gh run rerun <id> --failed`。
- 镜像布局：`https://webdav.kekeyuyin.com/updates/rotate/<ver>/rotate_<ver>.apk` + 同名 `.sha256` sidecar（dufs `?json` 列举，匿名可读已验证；写需鉴权）。
- 应用内更新（`update_checker.kt`/`update_repository.kt`/`update_flow.kt`）：镜像优先、GitHub 兜底；apk 必须带 sha256 sidecar 才认；静默下载（8s connect/30s read）校验 sha256 后才弹安装框；跳过=记版本+删包；30min 复查；FileProvider 安装，禁 DownloadManager。**手动检查的进度/结果/失败原因走关于卡片内状态文案，不依赖 toast**（HyperOS 可能吞 toast，2026-12-18 用户报「检查更新没反应」）；`promptedVersion` 只在安装框真正弹出时记录，页面销毁不记（否则自动复查永不再弹）。

## 旋转契约

- 系统真源：`Settings.System.ACCELEROMETER_ROTATION`（1=自动）+ `USER_ROTATION`；app 不另存模式，每次从系统读。
- 方向族：横={0,8}、竖={1,9}；默认 横=0 竖=1（用户确认），反向可设。锁定先写 USER_ROTATION 再关自动。
- 双磁贴（用户 2026-12-17 确认）：循环磁贴只横↔竖，自动态首按锁横屏；翻转磁贴把当前**生效**方向标准↔反向（xor 8），只记上次、不改方向设置，自动态 STATE_UNAVAILABLE「锁定后可用」；自动仅 app 内可选。方向记忆（1.2.2，用户「记录上一次的方向」）：方向设置=固定默认（仅 app 内改），`last_landscape`/`last_portrait` 记上次使用（翻转磁贴写、app 改设置同步写），锁族时取上次（脏值/与设置相同回落设置），统一出口 `PrefsStore.effectiveDirections()`；app 设置页显示的是默认值而非生效值。磁贴名带 rotate 前缀（2026-12-18 用户找不到翻转磁贴）：`rotate 横竖屏` / `rotate 翻转方向`，manifest label 与运行时 tile.label 同步改。app 内直选排只横屏/竖屏两按钮（与磁贴两态一致，三按钮会被误读成三态循环），自动=提示行右侧独立小按钮（选中高亮）；app 内切模式后同磁贴一样 ForceLock.reapplyAsync。
- 需 `WRITE_SETTINGS` 特殊授权：未授权磁贴 STATE_UNAVAILABLE+「去授权」，点击拉 MainActivity 授权卡。
- 磁贴 `startActivityAndCollapse`：API≥34 必须 PendingIntent 重载；<34 走 Intent 重载并 `@Suppress("StartActivityAndCollapseDeprecated")`（lint 把它当 Error）。
- 强制全局锁定（1.2.0，opt-in 默认关）：夸克等播放器全屏用 `setRequestedOrientation` 请求传感器旋转，**绕过系统旋转锁定**，普通权限拦不住。`force_lock.kt` 经 `IShizukuService.Stub.asInterface(Shizuku.getBinder()).newProcess` 以 shell 身份跑 `wm set-ignore-orientation-request true/false`（`Shizuku.newProcess` 在 api 13.1.5 是 private，别用；aidl 类经 api 传递依赖可直接编译）：锁定→true、自动→false；onResume（10s 节流）与两磁贴点击后重应用；系统侧 flag 重启即失，Shizuku 就绪后重下发。依赖 `dev.rikka.shizuku:api/provider:13.1.5` + manifest ShizukuProvider（`${applicationId}.shizuku`）。
- 免 Shizuku 按 app 治自转（2026-12-18 用户「不用 Shizuku 自己治夸克」）：compat 开关 `OVERRIDE_ANY_ORIENTATION_TO_USER`=310816437（AOSP ActivityInfo @Overridable），`adb shell am compat enable 310816437 com.quark.browser` 后该 app 强制跟随用户旋转设置（含锁定），一次性、重启不丢、需 force-stop 生效；`tool/fix_quark_rotation.sh [enable|disable]` 一键执行。

## logo

源图 `assets/logo_source.png`（1254×1254，候选 A 青绿框斜平板，用户定稿）；`tool/draw_logo.py` 可重绘源图，`tool/gen_icons.py` 全 NEAREST 生成 mipmap 五档 + `assets/logo.png`（512 r113）。用 `~/.copilot/tools/mongoenv/bin/python`（含 Pillow）。