# 寻记 XunJi

一个完全本地运行、界面由 [Miuix](https://github.com/compose-miuix-ui/miuix)（HyperOS 风格 Compose UI 框架）从零构建的 Android 笔记应用。
**打开即写，自动保存，不联网、不打扰** —— 没有账号、没有广告、没有埋点。

- 应用名：寻记 ｜ 包名：`com.xunji.note`
- 适配 Android 13+（minSdk 33 ／ targetSdk 36 ／ compileSdk 37.2）

## 界面

<p align="center">
  <img src="docs/screenshots/home.jpg" width="30%" alt="主页（网格视图）">
  <img src="docs/screenshots/settings.jpg" width="30%" alt="设置">
  <img src="docs/screenshots/appearance.jpg" width="30%" alt="外观与主题">
</p>

| 截图 | 说明 |
| --- | --- |
| **主页（网格视图）** | 大标题 + 常驻搜索框 → 文件夹筛选条（「文件夹管理 · 生活 · 娱乐 · 密码」）→ 两列卡片。预览直接渲染 Markdown（标题/加粗/列表/引用都画成样式，不显示 `#`、`**` 这类标记）；卡片等高、日期贴底对齐 |
| **设置** | 云备份、外观与主题、笔记与提醒、标签管理、文件夹分组、综合功能、回收站、数据统计、关于 |
| **外观与主题** | 深浅模式、主题色、底栏样式、触感反馈、**应用材质效果（柔光玻璃 / 液态玻璃 / 清透磨砂 / 无材质）**、顶栏渐进式模糊、液态滑块回弹、渐进模糊样式 |
| **笔记与提醒** | 列表与编辑器偏好：隐藏日期、内容预览、横滑选行、Markdown 渲染、版本历史、快捷输入栏、自动首行缩进、快速开始、提醒相关 |

## 功能

### 笔记与编辑

- **文本笔记 / 待办清单双形态**，同一套编辑器，可互相转换
- **编辑器**：标题 + 正文，自动保存（400ms 防抖）；撤销 / 重做（覆盖图片、录音、格式美化等非文本改动，并恢复撤销前光标位置）
- **Markdown 内联渲染**：标题、列表、引用、围栏代码块、表格（真网格绘制）、待办、行内样式、自动识别链接
- **链接**：画成主题色下划线；**长按打开**（短按只放光标，避免编辑时误跳浏览器）
- **表格**：全屏表格编辑器（增删行列、对齐），正文中按真网格绘制
- **格式美化**：消除空行 / 留一个空行（代码围栏与表格行自动跳过）
- **大纲**：把正文标题列成目录，点一下跳到那一段
- **查找与替换**：顶栏常驻，支持上下跳转、替换 / 全部替换
- **划词浮层**：复制、剪切、粘贴、全选、格式、摘录、转待办、朗读（TTS）、分享、删除
- **横滑选行**：在行上左右滑动即可选中一行（可扩展到整段）
- **版本历史**：自动留版本，可回退
- **快捷输入栏**（可选）：底栏上方独立一条，光标微移 + 常用符号
- **自动首行缩进**（可选）、**快速开始模板**（可选，新建空笔记时给「会议记录 / 读书笔记 / 周计划 / 购物清单」骨架）
- **图片 / 拍照 / 录音 / 手绘涂鸦 / PDF 附件**，录音带播放控制
- **导出**：PDF、HTML（含代码高亮）、长图（自绘，存相册）、纯文本 `.txt`、Markdown；**导入** `.md` / `.txt`

### 组织与查找

- **文件夹**：支持**多层级**（父子文件夹、拖拽排序、隐藏）、移动到任意文件夹或「全部」；移动面板里可直接**新建**文件夹
- **标签**：聚合查看、重命名、删除、批量打标签
- **搜索**：标题 / 正文 / 待办 / 标签全文检索 + 搜索历史
- **三种视图**：列表 / 网格 / 画廊
- **排序与筛选**：按时间 / 标题 / 自定义拖动排序；全部 / 置顶 / 收藏 / 待办
- **多选批量操作**：置顶、收藏、移动、标签、分享、私密、删除
- **回收站**：自动清理（可设保留天数）、多选还原 / 彻底删除 / 清空

### 提醒与桌面

- **笔记提醒**：日期 + 时间选择器、**重复**（每天 / 每周 / 每月 / 每年）、到点**锁屏全屏提醒**、**稍后提醒**（5 分钟 / 30 分钟 / 明天 8:00）
- **待办常驻通知**、**桌面小组件 ×4**、**应用快捷方式**、长按图标快捷新建
- **添加到系统日历**（ACTION_INSERT，无需日历权限）

### 隐私与数据

- **私密空间**：指纹 / 人脸解锁、切后台自动上锁、防截屏
- **本地 JSON 存储**：临时文件 + 重命名原子替换
- **坚果云 WebDAV 备份**：手动备份、定时自动备份、云端列表、合并 / 覆盖恢复、保留份数轮转
- **备份加密**（可选）：整包 AES-256-GCM（PBKDF2-HMAC-SHA256 派生），口令只存本机
- **导出到本机**：一键把完整备份包存到 `Download/xunji-backup/`
- **剪贴板速记**、**系统分享接收**

### 外观

- 主题：跟随系统 / 浅色 / 深色、Monet 动态取色、自定义主题色、字号缩放
- **材质四档**：柔光玻璃 / 液态玻璃 / 清透磨砂 / 无材质
- **顶栏渐进式模糊**：默认（AGSL 双 pass）/ COUI 样式
- **液态档果冻滑块底栏**、**触感反馈**、**界面小字可隐藏**
- 应用图标可切换（蓝色钢笔 / 紫色搜索 / 青色纸页 / 深金 …）

## 数据位置

- 笔记 `/data/data/com.xunji.note/files/xunji/notes.json`
- 文件夹 `…/folders.json`
- 设置 `…/settings.json`
- 图片 / 字体 / 录音：`…/images`、`…/fonts`、`…/audios`

## 技术栈

| 组件 | 版本 |
| --- | --- |
| Kotlin | 2.5.0 |
| AGP | 9.5.3（`android.builtInKotlin=false` + `android.newDsl=false`，使用外部 KGP） |
| Gradle | 9.9.4 |
| Miuix | 0.9.5-rc06（ui / preference / nav / icons-symbol / squircle） |
| SoftGlass 0.1.9 + NexioUI 0.1.11 | 玻璃渲染与 Mass 控件 |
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
| release（R8 + 资源压缩） | ≈4.7 MB | 移除未使用代码与资源，dex 不再保留调试信息 |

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
├── MainActivity.kt / XunjiApplication.kt / ReminderActivity.kt
├── data/          # 数据模型、JSON 存储、仓库、WebDAV、备份、启动守卫
├── util/          # 时间格式化、导出（PDF/HTML/长图）、导入、加密、提醒、录音、PDF 存储…
├── widget/        # 桌面小组件（4 个 provider）
└── ui/
    ├── XunjiApp.kt        # 主题 + 导航装配（Miuix NavDisplay）
    ├── nav/               # 路由（Miuix NavKey）与导航封装
    ├── material/          # 材质四档、渐进模糊、玻璃安全检查
    ├── components/        # 笔记卡片、底栏、列表项、弹层、表格编辑器…
    ├── home/              # 笔记页 / 待办页 / 收藏页
    ├── editor/            # 编辑器
    ├── folders/           # 文件夹（多层级）
    ├── tags/              # 标签聚合与管理
    ├── search/            # 搜索
    ├── history/           # 版本历史
    ├── timeline/          # 时间轴
    ├── private/           # 私密空间
    ├── trash/             # 回收站
    ├── pdf/               # PDF 列表与阅读器
    ├── settings/          # 设置 / 外观 / 备份 / 统计 / 日志…
    ├── about/             # 关于
    └── theme/             # 主题包装
```

---

## 另见

- [`介绍.md`](介绍.md) —— 更详细的产品介绍（是什么、为什么这样做）
