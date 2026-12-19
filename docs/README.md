# Chicken101 开发导航

[首页](../README.md) · [玩家与组织者手册](next/DKU-Online-Manual.txt) · [项目演进](next/) · [原版说明与资料出处](history/)

## 我想改什么

| 任务 | 编辑位置 | 检查方式 |
| --- | --- | --- |
| 建筑、地面和树木 | [生成脚本](../tools/native/)、[场景数据](../shared/campus/)、[地图参数](../data/campus-model/) | 运行双端构建，在同一地点核对外形和通行 |
| 门、室内出入口与导航 | [门位定义](../shared/doors/)、[入口登记器](../tools/doors/registry.py)、[导航脚本](../tools/native/travel.py) | 查看[门位测试](../tests/doors/)与[路线测试](../tests/journey/) |
| Web 画面和交互 | [主循环](../dku-online/src/native/main.ts)、[视图](../dku-online/src/native/view.ts)、[样式](../dku-online/src/native/style.css) | 重建后访问 `/native/`，检查键盘与触屏 |
| Godot 画面和交互 | [主场景](../godot/native/campus.tscn)、[入口](../godot/native/campus.gd)、[世界](../godot/native/world.gd) | 从生成的 `build/native/app/` 运行 |
| 角色、对话与动作 | [角色外观源](../tools/cast/roster.py)、[动作](../shared/cast/)、[对话与活动](../shared/life/) | 完成构建后执行 `python3 tests/cast/check.py` |
| 论坛、频道与日历 | [门户](../dku-online/)、[频道交接](channel-handoff.md)、[日历说明](next/agenda-12.md)、[服务端](../server/src/main/) | 区分浏览器本机数据与在线账户数据，使用测试账户 |
| 校园地点与社团 | [地点目录](../data/campus-places.tsv)、[校园资源](../data/campus-resources.tsv)、[社团](../data/clubs.tsv) | 复核名称、地点 ID 与[办事指南](next/services-10.md) |
| Java 桌面端 | [类与入口对照表](../desktop/)、[源码](../desktop/src/)、[资源打包](../tools/Build.java) | 独立运行 JAR，再检查资源与建筑入口 |
| 视觉语言与图标 | [设计数据](../design/)、[生成器](../design/build.py)、[产物清单](next/01-asset-manifest.md) | 按清单复查多端生成物和 `desktop/src/JournalData.java` |

## 构建和检查

在仓库根目录使用 Bash。自动化环境的具体版本见 [3D 工作流](../.github/workflows/native-candidate.yml)。在本机确保 `python3`、`node` 和 `godot` 可执行。安装依赖的命令见[首页](../README.md)。

| 目标 | 命令或入口 | 结果 |
| --- | --- | --- |
| 生成 Web 和 Godot | `python3 tools/native/build.py` | `dku-online/native/` 与 `build/native/app/` |
| 生成独立包 | 构建后执行 `python3 tools/native/package.py` | `build/native/release/` 下的 Web 和 Godot 工程 ZIP |
| 双端回归及打包 | `bash tools/native/verify.sh` | 入口、角色、回放、离线与导出等测试，日志位于 `build/native/` |
| Spring Boot | JDK 21 和 Maven 环境下执行 `mvn -B -f server/pom.xml package` | `server/target/dku-campus-1.0.0.jar`，另见[联机与数据检查](../.github/workflows/pond.yml) |
| Java 桌面版 | `java tools/Build.java` | `dist/DKU-Online.jar`，另见[三平台检查](../.github/workflows/build.yml) |

构建时生成器也可能更新服务端几何与共享资料。提交前运行 `git status --short`，只选取本次任务所需的文件。需要独立打包经典桌面端时请用干净工作区，以免把本机的 Web 构建目录一起装入 JAR。

## 场景与版本记录

- [外景导出与检查](alignment52.md) 包含一份整体模型和七份局部模型。这个版本的构建入口与独立导出脚本分开，请先确认目标场景里是否已有相应构件。
- [实景校准](campus-calibration/) · [模型配准](model-calibration/) · [步行采样](campus-walk/) · [图书馆铺砖](library-paving/) · [地图性能](campus-render-performance.md)
- [门与活动](next/entrances-06.md) · [多人房间](next/rooms-16.md) · [数据存储](next/database-21.md) · [权限与治理](next/governance-14.md)

## 容易混淆的目录

- [dku-online/src/native/](../dku-online/src/native/) 存放 3D 网页源码。[dku-online/](../dku-online/) 的门户与 [web-prototype/](../web-prototype/) 的早期原型有各自的入口。
- [godot/native/](../godot/native/) 存放 3D 应用源码。[godot/](../godot/) 顶层工程保留早期兼容入口。首次运行 3D 应用请从首页的构建命令开始。
- [migration/](../migration/) 保留迁移对照与验收记录。旧记录里无目录前缀的 Java 类名现在对应 `desktop/src/`。服务端 Java 代码仍在 [server/src/main/java/](../server/src/main/java/)。
- [历史说明](history/) 归档了早期操作、素材出处与历版功能。定位工程版本时以仓库名、分支和提交号为准。

历史命令对应的两处路径更新

| 原说明 | 当前用法 |
| --- | --- |
| 图书馆铺装文档中的编译参数 `*.java` | 改为 `desktop/src/*.java`，仍从仓库根目录运行 |
| 设计清单中用于 `git diff` 的 `JournalData.java` | 改为 `desktop/src/JournalData.java`，其余参数保持原样 |

## 协作交接

1. 开工前确认仓库名和目标分支，先看[进行中的 PR](https://github.com/gongzhenao02-eng/Chicken101/pulls)，避免两次移植同一功能。
2. 在个人分支按功能提交。建筑改动说明地点、观察方向和门位，附同机位的前后截图。对话改动列明 NPC 标识和触发条件。
3. 写清本机系统、运行命令、已通过的检查及未验证项。涉及两端共享数据时，同时列出 Web 和 Godot 的结果。
