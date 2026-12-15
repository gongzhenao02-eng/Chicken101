# DKU Online 当前开发状态

## 第 26 步 · 晴廊

2026-12-15。本地分支 `feature/clear-campus-26` 同步更新网页版和 Godot 版。前景楼体为本机角色局部让出视野，远景增加定位箭头。建筑与铺地使用同一套近景材质。66 个可用入口各测两种机位，旧版 55 个机位完全遮挡，新版 132 个机位均显示完整轮廓。

[改动、实测与限制](clear-26.md) · [复验命令](../../tests/clear26/README.md)

## 第 25 步 · 南门群像

2026-12-15。本地分支 `feature/portrait-25` 使用新的脸部、衣装和人体骨架，重拍了选角与对话头像。按 F7 可以在水庭插画和校园实景之间切换，查看角色穿搭与动作。数据版本 `campus-25-981f55de744ff434`。尚未推送、合并或部署。

[角色改动与实测](portrait-25.md) · [复现命令](../../tests/portrait25/README.md)

## 第 24 步 · 流光校园

2026-12-15。本地分支 `feature/living-campus-24` 将产品从“可走动地图”重构为以空间为入口的校园生活操作台。首屏、情境 HUD、今日、探索任务、地图和社区被统一为瓷白、湖绿、蜜金的植物玻璃系统；Three.js 与 Godot 同步加入轻量定位光环、冷暖补光和分时氛围。版本 `campus-24-0e1cbede38c85d3f`，未推送、合并或部署。

[第 24 版产品、美术、性能和限制](living-campus-24.md) · [复现命令](../../tests/living24/README.md)

## 第 23 步 · 青年群像

2026-12-15。本地分支 `feature/atelier-proportions` 将人物从大头玩偶比例改为约 7.4 头身的青年插画比例，缩小五官、手掌和袖筒，并让头发、眼镜及头部附件与头骨共用同一比例变换。Web 与 Godot 继续读取完全相同的 `people05.bin`，没有引入外部角色模型、品牌标志或贴图。版本 `campus-23-0e1cbede38c85d3f`，未推送、合并或部署。

[第 23 版人物设计、性能和限制](atelier-23.md) · [复现命令](../../tests/atelier/README.md)

## 第 22 步 · 花庭

2026-12-15。[第 22 版美术、启动和帧耗时报告](iris-22.md) 记录本地分支 feature/iris-art 和两端验证。[测试操作](../../tests/iris/README.md) 说明如何复现。运行客户端请以第 22 版发布包为准。

## 第 16–21 步 · 本地验证候选

2026-12-15。feature/campus-16-21 从 d376a82 继续，功能 f1222fb 及数据 92a23dc。版本 campus-21-bdcce179d89ab5f6，协议 1，个人档 v2，Flyway V9。未推送、合并或连接生产库。

[16 联机](rooms-16.md) · [17 迎新](welcome-17.md) · [18 景观](landscape-18.md) · [19 性能](performance-19.md) · [20 无障碍](access-20.md) · [21 恢复](database-21.md)

入口为本机服务 /native/index.html、/social.html、/#agenda 和 Godot 工程。复验从 bash tools/native/verify.sh 开始，详见 [测试操作](../../tests/pond/README.md)。本轮发布目录 build/native/release，证据在 build/pond，原始样本及截图另行打包。完整客户端检查通过 504 次方向探测、72 个旧档、127 条回放、144 段进出和 48 组 Godot 骨架路线。Web 与 Godot 真实进程完成挥手、分开、入馆重逢和离开。三条任务录屏使用定位夹具。键盘搜索收藏及焦点返回通过。九组负载和 H2 独立恢复已测。

本机结果不满足帧时间目标。后续优先核验 PG、远端 CI、真机无障碍和长时间运行，补齐室内隐私场景、季节效果和自然步行验收。尚不具备正式运营验收条件。若需回看旧版，先停服务，将原档独立备份，再从仓库根执行下方命令。仅在新目录使用匹配的旧版数据副本，保留现有分支和新写入。

```bash
git worktree add --detach ../Chicken101-review15 d376a82
```

## 第 10–15 步 · 本机联调版

2026-12-15。feature/campus-10-15 从 2a0b809 继续。功能与回归 67409f1。数据 campus-15-5bbfdcae23f0133d，Flyway V9，游戏存档仍为 v2。未合并、推送或部署。没有触达真实用户。先读以下验收记录。

[10 服务](services-10.md) · [11 活动](events-11.md) · [12 日程](agenda-12.md) · [13 南门](orbit-13.md) · [14 治理](governance-14.md) · [15 组织者上手](organizers-15.md)

构建与复验见 tests/spring15/README.md。Linux 本地 JDK 21 只提供服务。Three.js 与 Godot 4.7.2 继续原生绘制，业务表单以同源手记为准，Godot 可由本机服务打开网页。运行 java -jar Campus-15.jar 后访问 http://127.0.0.1:8080/#study。默认空库无测试组织。纯 Web 静态包和 Godot 工程单独使用时不提供多人服务。

实测 56 项服务、八条重点流程、46 条社团目录，门点往返 144 段、旧走线 127 条、双端检索各 56/56。50 并发争 10 席、重复请求与两次递补通过。V8 数据升级、迁移重复执行、撤权、移出、批次回滚、换账号、重启、取消、CCTE 代表改址、指南失效与申诉均有断言。接口与图形界面在隔离回环服务验收。语言审计 1910 对字符串、17 个需人工复查的项目。没有添加外来美术文件，沿用项目星轨与地图，新增装饰用 CSS。证据位于 build/spring15，发布包位于 build/native/release。

仍需验证实体设备、四会话持续断网恢复、校方登录与来源、社团授权、长时间负载和正式部署环境。局部浏览器缓存不保证完全离线。没有实测 macOS、Safari、Chrome、Windows、手机端或外网 CI。大规模验收结论以各节列出的实际覆盖为限。

### 回退与恢复

升级前停止服务，并对当前工作目录的整个 var 文件夹做离线副本，另存原版安装包。用独立目录运行，禁止同时打开同一库。若升级中断，保留未成功的目录用于排查。通过 git worktree add --detach ../Chicken101-before-15 2a0b809 取出原版。使用 09 发布包和升级前 V8 备份副本重新启动。勿对已更新的 V9 文件直接执行旧服务或删除迁移历史。回退不会自动带回 V9 新增的私人记录。先保存新库和本人授权导出。

### 前序记录

更新于 2026-12-15。本地分支 `feature/campus-07-09`，从 06 的 `6e5d67b` 继续，未合并、推送或部署。

## 第 07–09 步 · 双端联调候选

`ca77cd6` [角色职责和社团名录](people-07.md)，`32b5269` [本机玩家与项目账号](identity-08.md)，`b3d0b61` [搜索、路径及复现](finder-09.md)。数据 `campus-9-11c6ff232c65932c`，Flyway V8。

46 个组织、0 个固定代表。两端各 56 个搜索首位正确、144 段规划、127 条旧走线通过。预览导入、同机换号、过期修订、撤销保护、重启及管理员页面访问拒绝通过。下一条复现命令为 `bash tools/native/verify.sh`。门点为游戏坐标，不能据以判断现场通行。未测真实移动终端和生产环境。

## 第 06 步 · 校园入口校准候选

实现 `a9a6935`，数据 `campus-6-897d0006dc7abd66`。72 个稳定 ID，66 个启用，6 个兼容跳转，4 个候选隔离。4 处移位，1 处保留原开间。双端各 127 条回放、504 个方向用例和 72 个旧档通过。10 个室内连通区仅验证原门返回。V5→V6 升级、角色权限、草稿冲突、公告与资料链接通过。在线发布关闭，未推送。详见[验收记录与回退](entrances-06.md)。

## 第 05 步 · 角色与行进候选

`e0a0947`、`111af8d`、`a037910`、`3b4f290`。校园包 `campus-5-935f9dce330bfe7e`。112 个身份，37 个人形动作和 7 个猫动作。进入校园按 F7 开自然漫步及人物近景。两端各 141 组回放、Web 96 条与 Godot 48 条步态路线及在线头像权限冒烟通过。截图在 build/cast/shots。普通笔记本性能、复杂地形脚锁及道具接触仍待验证。未部署或合并。

恢复命令为 `bash tools/native/verify.sh`。详见[第 05 步验收与复现](characters-05.md)。

## 第 04 步 · 水庭来信候选

`31cf52e`、`f430bcd`、`c2c5831`、`029562f`。三封指南在在线手记、Three.js 和 Godot 可读，三封演示信只通过独立测试库初始化。数据包 `campus-4-04643ac8cc6b4082`。旧库升级、未读隔离、改址、撤回、双端回放和实际窗口验收通过。快照及录屏在 build/letters/shots。未实测实体手机、macOS、Windows 或生产服务。未合并、未部署。

恢复命令为 `bash tools/native/verify.sh`。详见[独立验收与运行说明](letters-04.md)。

## 第 03 步 · 语言选择候选

已提交 `142b8bd`、`c199710`、`f8ff99c`。Godot 与网页共用 1,421 对文案、282 个目标和 72 门。冷启动、热切换、存档与 141 组双端运动回放通过。服务端账号偏好和公告双语字段已在 H2 隔离测试中核验。未完成真实图形、在线全链路和旧演示页面逐页复核。继续保留原入口，无发布、无合并。

恢复命令为 `bash tools/native/verify.sh`。见[第 03 步独立验收记录](language-03.md)。

## 第 02 步 · 候选未切换

Godot 4 与 Three.js 独立入口、共享校园包和迁移工具已在本地提交。实现 `ad7a4ef`，测试 `cfc59d1`。运行 `bash tools/native/verify.sh` 可重建并复验。141 组双端运动回放一致，含 72 个同门和 67 个异门测试。工程和 PCK 已无头启动。五个门区缺少连通的第二出口，浏览器和图形实测、三平台导出、完整旧档和在线业务仍待验收。未更换旧版下载、入口或主分支。

见 [第 02 步独立验收记录](native-02.md)。

## 第 01 步留档

第 01 项「全端游戏界面与水庭手记美术总设计」已完成可运行实现，正在本分支独立验收。没有推送远端，也没有合并 `main`。

已完成的核心改动如下。

- 桌面游戏取消右上角最多十二枚按钮按数量重新排位的布局，改为固定的「今日、地图、手记、资源、社区」五槽手记。
- 左上加入访客或玩家人物牌，右上保留地图与公告入口，右下仅在附近存在真实目标时显示互动按钮。
- 「今日」「手记」「资源」「社区」「我的校园」均使用已有功能和数据，增加功能搜索，不复制业务状态。
- 首次登录提供中英文选择。本轮完成壳层、登录、固定导航和关键动作的双语文案，长内容的完整翻译留给第 03 项。
- Web 漫游使用 DOM 原生 HUD，Godot 使用 `CanvasLayer`、`Button` 和 Theme。两端通过 `journal1` 协议传递位标志和动作 ID，协议不包含用户名、密码或正文。
- Swing 独立入口保留同等入口。打开弹层、地图、聊天或编辑时会清理移动输入，Esc 每次只退一层。
- 南门首屏、星轨、手机今日页、图书馆地点卡、登录和角色选择接入统一水庭手记视觉。
- 建立设计令牌、动作表、原创 SVG、粒子图集和生成脚本。Java、Web 和 Godot 的派生资源由同一份源数据生成。

## 运行入口

| 入口 | 当前实现 |
| --- | --- |
| Swing 桌面 | `Main` → `LoginPanel` → `GamePanel` → `JournalHud` |
| 本地网页 | `dku-online/index.html`、`walk.html`、`social.html` 等 |
| Godot | `godot/main.tscn` → `main.gd` → `fieldbook.gd` |
| 在线业务页 | `server/src/main/resources/static/index.html` 与 `journal/*` |

## 数据与协议版本

| 项目 | 版本 | 说明 |
| --- | --- | --- |
| 动作表 | 1 | `design/actions.json`，动作 ID 1–24 保持稳定 |
| 主题令牌 | 1 | `design/tokens.json`，包含日间、夜间、高对比和减透明 |
| HUD 传输 | `journal1` | 一字节版本和一字节状态位，不传敏感字段 |
| 玩家存档 | 沿用现有版本 | 没有做迁移或清库 |
| 在线数据库 | 沿用 schema 4 | 本轮只改静态展示层 |

## 已执行验收

以下命令在隔离的临时用户目录执行。

```sh
bash tools/flat/build.sh
javac --release 17 -encoding UTF-8 -cp dist/DKU-Online.jar -d build/tests tests/*.java
java -cp dist/DKU-Online.jar:build/tests AnnouncementTest ../evidence/after
java -cp dist/DKU-Online.jar:build/tests PlayerEntryWindowTest ../evidence/after
java -cp dist/DKU-Online.jar:build/tests CampusCommunityTest --window --evidence=../evidence/after
godot --headless --path godot --script tests/journal-godot.gd
node tests/journal-browser.cjs
```

最近一次复验通过了公告与五槽 HUD、开发者权限、自习空间、资源目录、六角色与独立存档、图书馆完整路线、陪伴系统、高清建筑、建筑互动、三组校门、星轨入口和启动冒烟。浏览器与实际窗口证据由前一执行环境生成并保存在 `../evidence/after`。

## 性能样本

以下数据是同机 Java2D 软件绘制的 CPU 样本，不代表所有设备的帧率。

| 画板 | 基线 P95 | 新版 P95 | 新 HUD 单独 P95 |
| --- | ---: | ---: | ---: |
| 1024×768 | 50.863 ms | 46.941 ms | 1.581 ms |
| 1440×900 | 75.229 ms | 68.009 ms | 1.701 ms |

固定 HUD 没有使整体绘制 P95 退化。浏览器和真实 GPU 的帧时间仍需在目标 Mac、Windows 和手机上记录。

## 证据

- 前后截图位于 `../evidence/before` 和 `../evidence/after`
- 四组对照图位于 `../evidence/delivery`
- 证据短片位于 `../evidence/delivery/water-journal-01-evidence.mp4`
- 完整界面验收记录见 `docs/next/01-water-journal-ui-acceptance.md`
- 入口与动作对照见 `docs/next/01-interface-entry-audit.md`
- 资产来源和预算见 `docs/next/01-asset-manifest.md`

## 已知差距

- 当前 Web 和 Godot 已使用原生界面，但世界画面仍来自 Java `FrameHost`。彻底移除 Java 世界绘制属于第 02 项迁移，不能在本轮伪装为完成。
- 公告仍使用现有真实内容和空状态。第 04 项负责补充正式公告内容。
- 全站长内容尚未全部翻译。第 03 项负责完整本地化、复数、日期和内容键。
- 本轮没有在实体 iPhone、Android、Windows 或 macOS 安装包上验证。Godot 只在 Linux headless 与真实 `FrameHost` 路径验收。
- 2026-12-15 的新执行环境缺少可运行 Chromium 和 JDK 编译器。现有浏览器截图、Godot 输出和编译产物来自环境切换前的同一工作树。Java 无窗口回归已在环境切换后再次通过。最终提交没有声称新环境完成浏览器复跑。

## 回退

本地提交完成后可用以下命令查看范围或生成逆向补丁。不要在含有其他未提交改动的工作树直接执行破坏性回退。

```sh
git show --stat ui/water-journal-01
git show --format= --binary HEAD > ../evidence/delivery/water-journal-01.patch
git revert <本轮提交号>
```

## 下一步依赖

第 02 项应读取 `design/actions.json`、`design/tokens.json` 和 `journal1` 的行为测试，把世界渲染替换为 Godot 4 与 Three.js 共用数据实现。完成后可以删除帧画面传输，同时保持动作 ID、深链和存档兼容。
