# DKU Online 当前开发状态

更新时间为 2026-12-15。当前本地分支为 `feature/characters-05`，接续第 04 步 `6e061f6`。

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
