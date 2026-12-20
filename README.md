# Vape 4.21 Product Recovery

> **语言 / Language:** 中文 | [English](README_EN.md)
>
> 发布页：[Releases](https://github.com/RSSeeker/Vape-v4/releases)
>
> 源代码来源：[OpenVapeCN/OpenVape](https://github.com/OpenVapeCN/OpenVape)
> （本项目基于该公开仓库的源代码进行恢复、整理与本地化）。

Vape 4.21 的 Java 层与 Windows x64 原生桥接层研究性恢复工程，附带完整中文本地化。

## 免责声明与版权说明

本项目为**教育研究性质**的逆向工程恢复项目，旨在进行软件兼容性分析与技术研究。

- 仅限教育、研究与自有授权环境测试用途
- 使用本项目前，**必须已拥有 Vape 的合法授权**
- 使用者需自行确保遵守当地法律、软件许可协议及服务器规则
- 项目作者不对使用者的违规行为承担任何责任
- 本项目是[OpenVape原版](https://gitee.com/OpenVape/VapeV4.21)的一个分支，基于[单文件版](https://github.com/RSSeeker/Vape-v4)改造

## 独立性声明

本项目为个人自发进行的独立研究工作：

- 未接受任何形式的外部资助、赞助或商业合作
- 不代表、不隶属于任何组织、团体或个人
- 与任何政治立场、意识形态或商业利益无关
- 项目内容仅反映作者个人的技术研究兴趣

项目由个人独立发起并维护，所有观点与成果仅代表技术研究层面，不涉及任何其他立场。

## 安全性声明

本项目仅通过本 GitHub 仓库与 B站账号 [ZIHui_CN](https://space.bilibili.com/3546644811352293) 视频附带资源发布源码与构建产物，以上渠道发布的文件可保证安全性。
任何在其他 GitHub 仓库、Discord、QQ群、Telegram群、第三方网站或网盘等渠道发布的 "Vape" 相关程序安全性均无法保证。本项目不对这些程序及其可能造成的损失承担任何责任。

## 主要产物

| 文件 | 说明 |
| --- | --- |
| `Vape-v4.21.*.exe` | GUI 单文件加载器（内嵌完整 DLL 与 Java 载荷 + 图标） |
| `Vape-v4-Service.jar` | 独立进程版服务端（REST + Zeus，自包含，`java -jar` 直接运行；跟随客户端主版本号 v4 命名） |

**可选外部 DLL**：exe 旁放置 `Vape-v4.21Native.dll` 时**优先加载外部 DLL**（便于自行替换/更新原生层）；无外部 DLL 时自动解压内嵌版本，免附带文件。

**使用方式**：

- 双击运行 → GUI 界面（窗口标题「Vape v4」），直接选择 Minecraft 进程注入，无需登录
- 命令行注入器：`Vape-v4.21.*.exe -nogui [pid]` —— 不带 pid 弹出进程选择器，带 pid 直接注入
- 注入完成后游戏中按 右Shift（默认）打开功能界面
- 多台机器共享账号 / 好友 / 小队数据时，单独启动 `Vape-v4-Service.jar`
  并在加载器里切换到「自建服务端」，见 [自建服务端](#自建服务端独立进程--多机共享)

## 构建

**GitHub Actions（推荐，本地不必装 MSVC / CMake）**

| 工作流 | 触发 | 产物去向 |
| --- | --- | --- |
| `build.yml` 构建（仅下载） | 手工触发 / 推送 `main` / PR | artifact，保留 30 天 |
| `release.yml` 构建并发布 | 手工触发（可填 Release 标签与「作者提醒」） | Release 资产 |

两条都跑在 `windows-latest`，MSVC v143 + CMake + Windows SDK 由镜像自带；
JDK 17 负责 Gradle 与 Java 载荷，JDK 8 只提供原生层的 JNI / JVMTI 头。

两条工作流在构建注入包的同时，还会用嵌套构建（`service/`，独立的 settings 与 build 脚本）
额外产出服务端 `Vape-v<主版本>-Service.jar`（当前为 `Vape-v4-Service.jar`，跟随客户端主版本号命名）：
`build.yml` 挂在 artifact `vape-service` 里，`release.yml` 直接作为 Release 资产发布。

**独立服务端**可以单独构建（不需要 MSVC / CMake）：

```powershell
.\gradlew.bat -p service fatJar
```

产物在 `service/build/libs/`。它只编译 `gg/vape/service/**`，源码仍取自 `src/main/java`，
用 netty 4.1.118 + gson 2.11.0 打成自包含 jar；注入载荷那边不受影响（仍是 netty 4.0.23 + Java 8）。

**本地 MSVC + CMake**：见 [`native/README.md`](native/README.md)。

**MinGW（实验性）**：`native/build_mingw.sh` 可在没有 MSVC / CMake 的情况下产出
`Vape-v4.21Native.dll` 与控制台 `injector.exe`。这条路径未经完整注入验证，不用于发布，
GUI 加载器也不在其覆盖范围内。

## 特性

**GUI 加载器**

- 集成上游 VapeLoader 图形界面（GDI+ 自绘，全中文）：进程选择 / 注入进度 / 加载完成
- 去掉登录页与缓存询问页：启动即选进程注入，本地生成 token
- **支持加载外部 DLL**：exe 旁存在 `Vape-v4.21Native.dll` 时优先注入外部 DLL；否则从 exe 内嵌资源解压注入，两种模式均免附带文件
- 窗口标题「Vape v4」，图标与产品一致
- 文件落盘全部收拢进 exe 旁隐藏的 `.vapeclient` 目录（解压的 DLL/JAR、日志、配置、服务数据、纹理缓存）

**注入方式**

- 默认走 **`CreateRemoteThread` + `LoadLibraryW`** 注入：不预先解包内嵌 JAR，也不做节映射与重定位，注入完成最快，适合自动注入
- **失败自动回退到 manual map（内存手工映射）**：LoadLibrary 任一步失败时，注入器改为把 DLL 内容写入目标进程并自行完成节映射、重定位、导入解析与节权限设置，再调用入口点，**不经过 `LoadLibrary`**——此时 Minecraft 进程的模块表里看不到本 DLL（Process Explorer、`EnumProcessModules` 均枚举不到）。两种方式加载的是同一份 DLL，游戏内功能与版本兼容性一致，差别只在模块表可见性与注入耗时
- 实际走了哪条路径会记在 `.vapeclient\loadlibrary.txt` / `manual-map.txt` / `manual-map-failed.txt`，便于排查
- 与「编译时类名混淆」叠加使用（自行编译时默认开启）：注入痕迹 + 随机类名，降低按特征匹配的概率；发布包不混淆，详见常见问题第 10 条

**动态模糊（MotionBlur）**

- **HUD 模块「动态模糊」**（显示/Game 分组，与方块彩色边框同区域）：帧混合后处理，开启后根据视角移动产生残影拖尾效果
- 可调项：模糊强度（默认 5，×2 强度，上限 0.95）、速度自适应（随镜头移动速度增强）、柔和模糊、帧率调制、灰度拖影、菜单 / 游戏菜单中是否生效
- 支持 **1.17+ 至 26.1** 的 Vanilla / Forge / NeoForge / Fabric 运行时（26.2 的渲染管线无帧末钩子暂不支持）
- 渲染时机与 GL 状态经专门适配：在 `RenderTarget.blitToScreen` 出口（画面已呈现到屏幕、swap 前）执行，并同步游戏 `GlStateManager` 缓存，避免字体/贴图采样错乱

**功能集成**

- 内嵌 **VapeService**（HTTP 8080 + Zeus TCP 8091 配套服务），游戏内自动后台启动：
  - 账号 / 设置 / 配置档 / 好友 / 小队 / 位置共享等在线功能本地跑通
  - 服务数据存于 exe 旁 `.vapeclient\vape-service.json`，与本地配置（`.vapeclient\config.json`）分离存储，互不冲突
  - 端口占用自动向上探测空闲端口；启动失败静默降级，不影响游戏
  - 支持环境变量配置（见下文「内嵌服务配置」）

**本地化**

- 语言包扩充至 2600+ 键，模块名、值名、提示、教程、确认框、药水/物品名全覆盖
- 默认语言为中文；语言选项精简为「中文 / English」
- 模块搜索同时匹配英文名与中文翻译名，中文可直接搜到模块
- 分类导航显示「其他」分类，Other 分类模块（如不释放物品）可直接浏览

**字体与显示**

- `noto.ttf` 为覆盖全部翻译字符的 Noto Sans SC 静态子集（SemiBold 600 字重）
- 注入器控制台中文化并启用 UTF-8 输出

**工程与稳定性**

- **26.2 图形后端**：26.2 引入 Vulkan 后端，Vape 基于 OpenGL，需将图形 API 切换为 OpenGL 后使用（详见下方兼容性说明）
- 新增 1.21.0+ / 26.x 渲染管线适配（`blitToScreen` 帧末钩子），动态模糊等后处理可跨版本工作
- 版本探测增强：区分 Vanilla / Forge / NeoForge / Fabric 运行时，避免旧版 Fabric 误判（1.20.1-Fabric 除外，见兼容性表）
- 配置本地持久化：模块设置、配置档、好友、框架位置保存至 `.vapeclient\config.json`，自动保存 + 退出兜底
- 原生日志与 Java 日志统一到 `.vapeclient\log\`，每次注入生成独立日志文件
- 单文件注入器：`Vape-v4.21.*.exe` 内嵌完整 DLL 与 Java 载荷

### 它不是 Vape 官方源码、原始发布包或厂商签名产物，也不保证具备与原产品完全一致的行为。

> 本项目用于软件恢复、兼容性分析和自有环境测试。仅应在你拥有并获准测试的隔离实例中
> 使用，并自行确认当地法律、软件许可和服务器规则。

## 脚本扩展

客户端内嵌 Mozilla Rhino 1.7.15（重定位到 `gg.vape.shaded.org.mozilla`，解释执行、不生成字节码），可从 `.vapeclient\scripts\` 加载自定义模块脚本：

```text
.vapeclient/
  scripts/
    example.json      模块描述（必需）
    example.js        脚本入口（默认与 json 同名，可用 main 指定）
    mylib.js          其他脚本，用 load("mylib.js") 引入
    data/             storage 持久化数据（每个脚本一个 json）
  extension.log       脚本加载 / 运行 / 报错日志
```

- 首次启动自动生成 `example.json` + `example.js` 示例，脚本模板随版本升级自动重写
- 脚本能力：读写模块与设置项（含颜色、快捷键）、玩家与实体查询（含实体 `id`）、屏幕绘制、
  `inv` 完整物品栏（41 格：热栏 / 背包 / 装备 / 副手，可查、可切、可装备）、`world`（时间 / 方块）、
  `attack()` / `swing()` / `useItem()` / `util.*`，以及
  `onEnable` / `onDisable` / `onTick` / `onRender2D` / `onKeyPress` / `onChat` / `onAttack` /
  `onMove` / `onWorldChange` / `onPacketSend` / `onPacketReceive` 回调、`storage` 持久化、
  `after()` 定时器、`load()` 多文件
- 内置**脚本控制台**（扩展分类侧边栏）：临时执行任意 JS 表达式、翻历史、打印结果；作用域与脚本模块隔离，带指令预算防死循环
- 「重新加载脚本」模块可热重载：重新编译已有脚本、注册新增 json、禁用已删除 json 对应的模块
- 脚本加载或运行出错会在游戏内弹提示，并写入 `.vapeclient\extension.log`

完整开发文档（JSON 字段、全部 API、示例、版本白名单、限制与安全）见
[`docs/scripting.md`](docs/scripting.md)。

> ⚠️ **安全警告：脚本没有沙箱。** 当前版本使用 Rhino 的完整标准对象集加载脚本，脚本可以访问
> `Packages.java.*`，等价于在 Minecraft 进程（即你当前 Windows 用户权限）里执行任意 Java 代码——
> 起进程、读写任意文件、加载原生库等。**只运行你自己写的或完全信任的脚本**；从网络下载的第三方
> 脚本等同于运行来源不明的程序。

## Minecraft 兼容性

| Minecraft | Vanilla | Forge | Fabric |
| --- | :---: | :---: | :---: |
| 1.7.10 | ✓ | ✓ | - |
| 1.8.9 | ✓ | ✓ | - |
| 1.12.2 | ✓ | ✓ | - |
| 1.16.5 | △ 实验性 | - | - |
| 1.20.1 | △ 实验性 | △ 实验性 | - |
| 1.21.1 | △ 实验性 | △ 实验性 | - |
| 1.21.10 | △ 实验性 | △ 实验性 | - |
| 1.21.11 | ✓ | ✓ | ✓ |
| 26.1.2 | ✓ | ✓ | ✓ |
| 26.2 | △ 实验性 | △ 实验性 | △ 实验性 |

**1.21.10 的 Forge 60.x / NeoForge / 原版均为实验性适配，功能可能不完整（NeoForge 与 Forge 同属一行）；Fabric 不支持**。

**1.16.5 为实验性适配，可能存在以下问题**：

- 部分映射、渲染和模块功能可能无法正常工作
- 1.16.5 原版仅暴露 getInstance() 单例（无静态 instance 字段），部分静态字段映射可能缺失
- 若遇崩溃请反馈日志

**1.20.1 / 1.21.1 为实验性适配，可能存在以下问题**：

- 1.20.1 / 1.21.1 的 **Fabric 运行时不受支持**（Fabric Knot 类加载隔离 + slf4j 冲突），
  请使用对应版本的 Forge / NeoForge
- 部分 HUD 覆盖层（如生命值覆盖层）定位可能异常（渲染位置偏移，如出现在右下角）
- 若遇崩溃请反馈日志

## 已知难以修复的问题

4.21.41 已修掉 1.20.1 的接线问题（投影矩阵映射、混合状态、绘制顺序）：**ESP 2D/3D 方框、射线（Tracers）、箭头方向、GUI 黑底均已恢复**。
下列问题仍然存在，根因主要是 **1.20.1 的映射与代码目标版本（1.21.x / 26.x）差异较大**（文字组件构造、方块实体表、模型 getter 等），**修复难度高、暂未解决**：

**1.20.1（Forge / NeoForge）**
- **世界文字不显示**：物品标签框内文字、NameTags（名牌）、Indicators 与箭头的距离文字。文字组件构造桥在 1.20.1 取不到，当前改为「取不到就不画字、不抛异常」，后续按屏幕空间 2D 绘制补齐
- **箱子ESP（StorageESP）与寻找方块（Search）不显示**：容器 ESP 依赖的方块实体表映射在 1.20.1 取不到，渲染异常被静默吞掉
- **药水图标 / 盔甲（装备）图标不显示**：`getBakedModel` / `getSpriteTexture` 等映射在 1.20.1 失效，当前以优雅跳过处理（不崩、不卡，但不显示）

**26.2 为实验性适配，可能存在以下问题**：

- 注入后首条通知（"按右Shift打开GUI"）文字可能显示为方块，打开 ClickGUI 后字体恢复正常
- 26.2（Fabric）使用 RT 光线追踪渲染管线时，部分渲染钩子行为可能不稳定
- 部分 HUD 覆盖层 / 渲染元素位置可能略有偏差
- 若遇崩溃请反馈日志

**26.2 必须使用 OpenGL 图形后端**：

- 26.2 首次引入 Vulkan 图形后端。Vape 基于 OpenGL 渲染管线，**在 Vulkan 后端下无法工作**：
  注入时 GL 初始化会触发 JVM 致命错误（"No context is current"），或注入完成后 GUI 无法打开
- 请在视频设置中把「图形 API」切换为 **OpenGL**（或编辑版本目录下 `options.txt`，将
  `preferredGraphicsBackend` 改为 `"opengl"`），然后重启游戏再注入
- 26.1.2 及更早版本无此选项，不受影响

**对于 26.1.2 与 26.2 版本，请在进入服务器或单人世界后注入。**

所有目标实例均须使用 64 位 JVM。

## 常见问题

### 1. Loader 看不到游戏

Loader 依赖 Java 进程和可见窗口标题来发现游戏，只有窗口标题包含 `Minecraft`、`Lunar` 或 `Feather` 的进程才会被列出。

请等待游戏进入主菜单，确认使用 64 位 JVM，并核对所选 PID、游戏版本与运行环境。支持 1.7.10、1.8.9、1.12.2、1.21.11 和 26.2 的 Vanilla，1.21.10 的 Forge / NeoForge（该版本各加载器均为实验性支持），以及 1.21.11 / 26.2 的 Fabric。不要向标题相似的启动器辅助 JVM 或其他 Java 程序注入。

### 2. Loader 选择游戏进程后卡死

若该 Minecraft 进程已被注入过 Vape，无论第一次 Vape 是否加载成功，第二次注入同一进程时 Loader 都会卡死。

若第一次注入失败，请重启 Minecraft 后重新注入。

### 3. Loader 提示 Vape421Native.dll was not found beside the Loader

该提示指的是 Loader 同目录下的 `Vape-v4.21Native.dll`（即「主要产物」一节所述的可选外部 DLL）：DLL 必须与 Loader 放在同一目录下。

### 4. Loader 提示 Product DLL did not acknowledge… 或 Unexpected…

Vape 4.21 支持 1.7.10、1.8.9、1.12.2、1.21.11 和 26.2 的 Vanilla，1.21.10 的 Forge / NeoForge（该版本各加载器均为实验性支持），以及 1.21.11 / 26.2 的 Fabric；其他 Fabric 版本、以及 1.21.10 的 Fabric 不在当前支持范围。

出现该提示说明 Vape 注入失败：请确认 Minecraft 是否为受支持的版本，重启游戏后重新注入。若问题依旧，请检查 `vape421-native.log` 并反馈问题。

### 5. Loader 显示 Finished Loading，但游戏中没有出现 Finished Loading 提示

说明 Vape 注入失败：请确认 Minecraft 是否为受支持的版本，重启游戏后重新注入。若问题依旧，请检查 `vape421-native.log` 并反馈问题。

### 6. 出现 injection error code，或字段 / 方法映射失败、客户端崩溃

请确认 Minecraft 是否为受支持的版本，重启游戏后重新注入。若问题依旧，请检查 `vape421-native.log` 并反馈问题。

### 7. ClickGUI 能打开，但无法点击、鼠标位置错误或按键卡住

请提交 Issue 反馈，并详细描述问题出现的时机与复现步骤。

### 8. Render 模块导致 OpenGL 1283、HUD 消失、画面损坏或崩溃

Minecraft 1.16.5 及其他未列出的 1.16+ 版本兼容性仍然不佳。请使用下列已验证的组合：

- 1.21.11 Forge：Forge 61.0.8（已验证）
- 1.21.11 Fabric：Fabric Loader 0.19.3
- 26.2 Forge：Forge 65.1.0（已验证）
- 26.2 Fabric：Fabric Loader 0.19.3

### 9. 配置消失、保存失败、好友或小队（Party）状态异常

VapeService 使用单个本地 JSON 文件保存账户与配置，数据路径相对于启动目录 —— 换目录启动会看起来像创建了全新账户。文件损坏、无写权限、磁盘已满、同时运行多个 Service 实例或异常退出都可能影响保存。同一账户的新 Zeus 连接会替换旧连接；Service 重启、系统休眠或网络切换后，高频在线状态也不会自动恢复。

建议始终使用明确的 `--data-file` 路径并定期备份，同时避免两个 Service 实例写同一文件。当前 Service 是实验性兼容层：部分公共配置、评论、举报、标签和分页行为为简化实现，连接成功不等于所有原版 Online 功能完整可用。

### 10. Release 里的类名为什么不是随机的？

Release 发布包按原类名编译，**不做类名混淆**，方便核对与排查。想要每次构建都得到随机的包名与类名，请自行编译：本地执行 `gradlew.bat build verifyInjectionPayload prepareInjectionBundle` 时默认开启编译时混淆（所有自有的 `gg.vape.*` 类会重命名为随机 16 位名字，被 native 硬编码的三个类保留原名），每次构建结果都不同，映射表写入 `build/rename-mapping.txt`，用于反混淆崩溃日志。

## 内嵌服务配置

VapeService 在游戏内自动启动，默认监听 `127.0.0.1:8080`（HTTP）与 `127.0.0.1:8091`（Zeus TCP）。
可通过环境变量调整：

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `VAPE_BIND_ADDRESS` | `127.0.0.1` | 绑定地址；设为 `0.0.0.0` 可允许局域网访问 |
| `VAPE_HTTP_PORT` | `8080` | HTTP 端口 |
| `VAPE_ZEUS_PORT` | `8091` | Zeus TCP 端口 |
| `VAPE_DATA_FILE` | `<exe>/.vapeclient/vape-service.json` | 服务数据文件路径 |

客户端侧已有 `VAPE_ONLINE_BASE_URL` / `VAPE_ZEUS_ADDRESS` 覆盖服务地址，与上述变量配合
可实现局域网多端互联。

上表描述的是**进程内模式**：服务随游戏一起启动，只有本机能用，端口冲突会自动向后试探。

要让多台机器共用同一份账号库，改用**独立进程模式**——单独跑一个服务端进程，
所有客户端连它。完整步骤见 [自建服务端](#自建服务端独立进程--多机共享)。

## 自建服务端（独立进程 / 多机共享）

默认的 VapeService 跑在游戏进程内，只服务于本机。把服务端拎出来单独运行后，多台机器
（或同一台机器的多个客户端）可以共用同一份账号、好友、小队与公共配置。

### 1. 拿到 jar

- Release 资产里的 `Vape-v<主版本>-Service.jar`（当前为 `Vape-v4-Service.jar`）
- 或自己构建（不需要 MSVC / CMake）：`.\gradlew.bat -p service fatJar`，产物在 `service/build/libs/`

jar 是 Java 17 字节码，自包含（netty 4.1.118 + gson 已打进去），运行时除 JDK 外无依赖。
JDK 17 / 21 / 25 都能跑；JDK 8 会报 `UnsupportedClassVersionError`。
在 JDK 24+ 上启动会打印几条 `sun.misc.Unsafe::allocateMemory` 警告，不影响功能。

### 2. 启动

```bash
# 单端口（推荐）：REST 与 Zeus 都在 8080，只需对外开放一个口
java -jar Vape-v4-Service.jar --http-port 8080 --zeus-port 8080

# 双端口（与进程内模式的默认布局一致）
java -jar Vape-v4-Service.jar
java -jar Vape-v4-Service.jar --http-port 9080 --zeus-port 9091
```

| 参数 | 等价环境变量 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `--bind-address` | `VAPE_BIND_ADDRESS` | `127.0.0.1` | 绑定地址。对外提供服务必须改 `0.0.0.0` |
| `--http-port` | `VAPE_HTTP_PORT` | `8080` | REST / 登录端口 |
| `--zeus-port` | `VAPE_ZEUS_PORT` | `8091` | Zeus 长连接端口。**与 HTTP 端口相同即启用单端口模式** |
| `--data-file` | `VAPE_DATA_FILE` | `data/vape-service.json` | 账号与配置数据，相对**当前工作目录** |

- 支持 `--opt value` 和 `--opt=value` 两种写法，命令行优先于环境变量
- `--help` 打印用法
- 启动成功的标志（没有这一行就是失败，会直接退出）：

```
Vape experimental service started: http+zeus://0.0.0.0:8080 (single port), data=/path/vape-service.json
```

> 双端口模式启动时日志是 `http://...:8080, zeus://...:8091`；单端口模式会带 `(single port)`。

### 3. 加载器侧配置

1. 打开加载器，底部「连接方式」下拉框从「本地使用」切到「自建服务端」
2. 中部面板填五项：账号、密码、服务器地址、HTTP 端口、Zeus 端口
3. 点「验证」：先 `GET /health` 探活，再 `POST /loader/login` 换 token；成功后状态变绿，
   右侧回显解析结果 `http://<地址>:<端口> | zeus://<地址>:<端口>`
4. 选 Minecraft 进程注入。注入时这两个地址会写入 bootstrap，游戏内的 REST 与 Zeus 都指向它，
   客户端配置一个字都不用改

几个细节：

- **单端口模式下两个端口必须填同一个值**，填成不一样会按双端口去连
- 地址栏容错：`1.2.3.4`、`http://1.2.3.4`、`1.2.3.4/`、`1.2.3.4:8080` 都能正确解析
- 改动地址或端口会立刻清掉「已验证」标记，需要重新验证
- 未验证就点进程**不会注入**，会弹回面板并提示先验证
- 账号名 1–16 个字符、别用中文；首次登录自动建号（默认已授权、已注册）

### 4. 单端口是怎么做到的

netty 独占该端口，pipeline 最前面是一个协议嗅探器，只读**前 4 字节**：命中 HTTP 方法前缀
（`GET ` / `POST` / `HEAD` / `PUT ` / `DELE` / `OPTI` / `PATC` / `CONN` / `TRAC`）就装上
HTTP 编解码器与聚合器，否则按 Zeus 帧解析。

判定不会误判：Zeus 帧第 2 字节是 packetId 的 varint（服务端最大 31），而所有 HTTP 方法的
第 2 字节都 ≥ `0x41`，两边不可能撞。分流后残余字节会转交给新挂上的处理器。

两种协议共用同一套路由代码，`/health`、`/loader/login`、`/api/v1/*`、`/admin/*` 的行为
与双端口模式完全一致。

单端口模式下**端口被占用会直接启动失败**（不会像进程内模式那样向后试探）。

### 5. 部署到面板 / 容器（与 MC 服共存）

服务端是前台常驻进程。如果和 Minecraft 服务端挤在同一个容器里，启动脚本必须让它后台运行、
让 MC 保持前台，否则 MC 启动命令之后的语句永远不会执行：

```bash
#!/bin/bash
JAVA="./zulu25/bin/java"

"$JAVA" -Xmx256M -jar "./modsdata/Vape-v4-Service.jar" \
  --http-port 15487 --zeus-port 15487 \
  --bind-address 0.0.0.0 \
  --data-file "./modsdata/vape-service.json" \
  > "./modsdata/vape.log" 2>&1 &

exec "$JAVA" -Xms128M -Xmx16G -jar fabric-server-....jar nogui
```

- `&` 让它脱离前台；`exec` 让 MC 顶替 shell 成为主进程，面板 `stop` / 容器 SIGTERM
  才能正常触发 MC 优雅关服存档
- `--bind-address 0.0.0.0` 是必须的，默认只监听容器内的回环，面板映射出去也连不上
- 日志单独重定向，别混进 MC 主日志（面板靠 `Done (x.xxxs)!` 判断开服成功）
- 服务端起失败只写自己的日志，不影响 MC 开服
- 面板「控制台」是 MC 的 stdin 转发，不是 shell；临时调试请用「终端 / SSH」

### 6. 排错

| 现象 | 原因 |
| --- | --- |
| `BindException: Address already in use` | 端口被占用，换端口或先停旧实例 |
| `Unable to access jarfile` | 路径不对，注意工作目录与引号 |
| 日志有启动行，但外部连不上 | 没加 `--bind-address 0.0.0.0`，或面板没映射该端口 |
| 加载器验证失败 `无法连接` | 地址 / 端口填错，或防火墙 / 映射未生效；先在服务器上 `curl 127.0.0.1:<port>/health` |
| 账号数据"消失" | `--data-file` 是相对路径，换工作目录就改了文件；固定写绝对路径并备份 |

### 7. 安全提醒

这个服务端**没有任何鉴权**：`/loader/login` 只认用户名、不校验密码，`/admin/*` 完全开放，
数据文件是一份明文 JSON。一旦绑 `0.0.0.0` 并对公网可达，任何人都能读走整份账号库。

- 只在可信内网使用，或在前面加来源 IP 白名单 / 鉴权反代
- `vape-service.json` 定期备份，容器重置会丢
- 同一份数据文件不要被两个服务端实例同时写

## 环境要求

仅编译和校验 Java 层需要：

- JDK 17，用作 Gradle toolchain；输出默认编译为 Java 17 字节码，传
  `-PtargetRelease=8` 可输出 Java 8 字节码（CI 构建即采用该参数）
- 项目自带的 Gradle Wrapper；构建脚本固定要求 Gradle 8.8
- 可访问 Maven Central 和 Gradle Plugin Portal 的网络连接

构建 native bundle 还需要：

- Windows x64
- Visual Studio 2022 C++ x64 工具链及 Windows SDK
- CMake 3.21 或更高版本
- 一套包含 JNI/JVMTI 头文件的 JDK；面向 1.7.10、1.8.9 和 1.12.2 测试时建议使用 JDK 8

## 快速开始

在 PowerShell 中进入仓库根目录：

```powershell
.\gradlew.bat clean build verifyInjectionPayload
```

该命令会完成以下工作：

1. 编译恢复源码并处理全部资源。
2. 检查源码数量以及残留的致命 CFR 反编译标记。
3. 生成包含运行时依赖的 injection JAR。
4. 确认载荷包含必要包，且所有 class 均可由 Java 8 加载。

主要 Java 产物位于 `build/libs/`。如需生成 IntelliJ IDEA 工程配置，可运行：

```powershell
.\gradlew.bat idea
```

## 构建原生测试包

```powershell
.\gradlew.bat prepareInjectionBundle -PtargetRelease=8 `
  -PnativeJavaHome="C:\Program Files\Java\jdk1.8.0_301"
```

完整测试包输出到 `build/injection/`（文件名随项目版本号变化，如 `Vape-v4.21.*.exe`）：

```text
Vape-v4.21.*.exe   GUI 单文件加载器（内嵌 DLL 与全部资源）
README.md
```

DLL 将 Java injection JAR 作为 `RCDATA` 嵌入，不要求另行放置 payload。原生桥接层恢复
样本的 `RegisterNatives` 接口表，另将样本未实现声明的 native 方法注册为安全占位桩，
避免 `UnsatisfiedLinkError`。更多细节见 [`native/README.md`](native/README.md)。

## 隔离环境运行

启动使用 64 位 JVM 的受支持 Minecraft 实例（包括 1.21.11、26.1.2、26.2 Fabric）后，直接运行 `Vape-v4.21.*.exe` 打开 GUI，选择 Minecraft 进程点击注入（无登录、
无外部 DLL）。

也可用命令行方式注入：

```powershell
# 指定进程 ID 注入
.\Vape-v4.21.*.exe -nogui <pid>
# 不带 pid：弹出自动刷新的 Java 窗口选择器（↑/↓ 选择，回车注入，Esc 退出）
.\Vape-v4.21.*.exe -nogui
```

注入器仅执行 `LoadLibraryW`。DLL 加载后会等待 JVM 与 Minecraft `Client thread`，通过其
上下文 ClassLoader 加载内嵌 JAR；Fabric 实例会通过 Fabric Launcher API 将载荷加入 Knot
ClassLoader。随后 DLL 注册原生方法，并调用
`gg.vape.runtime.NativeBridge.start()`。每次注入的日志位于注入器 EXE 同目录的
`.vapeclient\log\vape421-native-<pid>-<时间戳>.log`。

## 常用校验任务

| 命令 | 用途 |
| --- | --- |
| `.\gradlew.bat check` | 编译、源码覆盖与恢复质量检查 |
| `.\gradlew.bat injectionJar` | 构建自包含 Java 注入载荷 |
| `.\gradlew.bat verifyInjectionPayload` | 检查依赖完整性与 Java 8 字节码版本 |
| `.\gradlew.bat buildNative` | 构建 x64 DLL 和注入器 |
| `.\gradlew.bat prepareInjectionBundle` | 汇总可供隔离测试的 native bundle |
| `.\gradlew.bat -p service fatJar` | 构建独立进程版服务端 jar（`service/build/libs/`） |

## 贡献者

- **Vinject**（[Bilibili](https://space.bilibili.com/3747587773433948)）：Vape GUI 界面设计。
  4.21.60 的加载器无边框窗口（透明外缘、圆角面板、自绘 −/× 按钮与可拖动标题区）参考了他的 UI 方案。
- 其他贡献见提交记录与 [CHANGELOG.md](CHANGELOG.md)。

## 许可证

本仓库以 [CC0 1.0 Universal](LICENSE) 方式提供。在适用范围内，CC0 仅覆盖仓库贡献者
有权作出处分的内容；第三方库、商标、字体、纹理以及其他既有材料仍受其各自权利约束。

## 版本更新日志

详见 [CHANGELOG.md](CHANGELOG.md)。
