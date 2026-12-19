# 寻记 XunJi

一个界面完全由 [Miuix](https://github.com/compose-miuix-ui/miuix)（Compose Multiplatform 上的小米 HyperOS 风格 UI 框架）构建的本地笔记应用。

- 包名：`com.xunji.note`
- 应用名：寻记
- minSdk 33 / targetSdk 36 / compileSdk 37.2

## 功能

- **笔记 / 待办双形态**：文本笔记与待办清单，同一套编辑器
- **列表页**：置顶区 + 按日期（今天 / 昨天 / 12 月 15 日）自动分组，彩色卡片，长按进入多选批量置顶 / 删除
- **编辑器**：标题 + 正文自动保存（400ms 防抖），底部显示创建 / 修改时间与字数
- **笔记操作**：置顶、收藏、7 种卡片配色、复制笔记、移到回收站
- **待办页**：汇总所有清单项，勾选状态与笔记双向同步
- **收藏页**：星标笔记聚合
- **搜索**：标题、正文、清单项、标签全文检索
- **标签**：按标签聚合查看笔记
- **回收站**：还原 / 彻底删除 / 清空
- **坚果云备份（WebDAV）**：手动备份、云端备份列表、合并恢复 / 覆盖恢复、自动备份（距上次超过 12 小时触发）、保留最近 10 份
- **导出**：全部笔记导出为 Markdown 到系统 Download 目录（走 MediaStore，无需存储权限）
- **外观**：跟随系统 / 浅色 / 深色 / Monet 动态取色（跟随·浅·深）六种模式，内容预览开关、排序方式、默认新建类型
- **底栏**：普通底栏 / 悬浮底栏两种形态，每种都能选实心白、高斯模糊、玻璃三种材质（模糊与玻璃实时采样页面内容）
- **关于页**：流光渐变背景 + 应用图标 + 卡片式信息行

## 数据位置

- 笔记 `/data/data/com.xunji.note/files/xunji/notes.json`
- 文件夹 `…/folders.json`
- 设置 `…/settings.json`

全部为本地 JSON，写入采用「临时文件 + 重命名」的原子替换，避免进程被杀导致文件损坏。

## 技术栈

| 组件 | 版本 |
| --- | --- |
| Kotlin | 2.5.0 |
| AGP | 9.5.3（`android.builtInKotlin=false` + `android.newDsl=false`，使用外部 KGP） |
| Gradle | 9.9.4 |
| Miuix | 0.9.5-rc06（ui / preference / nav / icons-symbol / squircle） |
| kotlinx.serialization | 1.13.0 |
| OkHttp | 4.12.0（手写 WebDAV：PROPFIND / MKCOL / PUT / GET / DELETE） |

> AGP 9 默认内置 Kotlin（2.2.10），版本低于 Miuix 所需（2.5.0 元数据），
> 因此项目显式关闭 `android.builtInKotlin` 与 `android.newDsl`，继续使用 `org.jetbrains.kotlin.android` 插件。

## 构建

```bash
# Android SDK：platform android-37.2 + build-tools 37.0.0
# local.properties 内写 sdk.dir=<Android SDK 路径>
./build-apk.sh                       # 等价于 gradle :app:assembleDebug
```

构建产物：`app/build/outputs/apk/debug/app-debug.apk`

一键打包（APK + 源码包，并复制到手机 Download 目录）：

```bash
./build-apk.sh          # 只构建 debug APK
./package.sh            # 构建 release（R8 精简，体积小）+ 源码包（默认）
./package.sh debug      # 构建 debug + 源码包
```

源码包排除了 `build/`、`.gradle/`、`local.properties` 等本地产物，解压后可直接用 Android Studio 打开或按本文档的命令行方式构建。

### 两个构建变体的体积差异（实测）

| 变体 | 体积 | 说明 |
| --- | --- | --- |
| debug | 48.4 MiB | 未混淆、dex 未压缩并带调试信息，另有约 14.5 MiB 的对齐/预留空间 |
| release（R8 + 资源压缩） | 3.3 MiB | 移除未使用代码与资源，dex 不再保留调试信息 |

release 版在本项目中沿用 debug 签名，可直接覆盖安装。

### 在 ARM64 (aarch64) Linux 上构建的特别说明

Google 只为 `aapt2` 发布 linux-x86_64 版本，ARM64 主机无法直接执行，本项目采用如下方案：

1. 安装 `qemu-user-static`，并准备 x86_64 的 glibc sysroot
   （从 `libc6:amd64`、`libstdc++6:amd64`、`libgcc-s1:amd64`、`zlib1g:amd64`、`libexpat1:amd64` 的 deb 中解包）。
2. 编译 aarch64 的 C 包装器 `tools/aarch64-aapt2/aapt2-wrapper.c`，
   它在设置 `QEMU_LD_PREFIX` / `LD_LIBRARY_PATH` 后 `execv` 调用
   `qemu-x86_64-static <x86_64 aapt2>`。
3. 包装器文件名**必须以 `aapt2` 结尾**（AGP 内部用 `override.endsWith("aapt2")` 校验），
   然后通过 Gradle 属性传入：

```bash
./gradlew :app:assembleDebug -Pandroid.aapt2FromMavenOverride=/path/to/aapt2
```

实测：资源编译 + 链接（aapt2 compile/link）在 qemu 转译下正常工作，语言资源、自适应图标均可正常打包。

## 目录结构

```
app/src/main/kotlin/com/xunji/note/
├── MainActivity.kt / XunjiApplication.kt
├── data/          # 数据模型、JSON 存储、仓库、WebDAV、备份
├── ui/
│   ├── XunjiApp.kt        # 主题 + 导航装配（Miuix NavDisplay）
│   ├── nav/               # 路由（Miuix NavKey）与导航封装
│   ├── components/        # 笔记卡片、底部栏、列表项、确认按钮
│   ├── home/              # 笔记页 / 待办页 / 收藏页
│   ├── editor/            # 编辑器
│   ├── search/            # 搜索
│   ├── tags/              # 标签聚合
│   ├── trash/             # 回收站
│   ├── settings/          # 设置 / 坚果云备份
│   ├── about/             # 关于
│   └── theme/             # 主题包装
└── util/          # 时间格式化
```
