# 第 04 步 · 水庭来信

2026-12-15 · Asia/Shanghai · 本地候选 `feature/letters-04`。研究基线为 `103332b`，接续第 03 步 `9cf4833`。功能提交 `31cf52e`、`f430bcd`、`c2c5831`，补测 `029562f`。数据包 `campus-4-04643ac8cc6b4082`，漫游 schema 2，指南内容 v1，服务端 H2 / Flyway V5。没有新增迁移或改动旧迁移。未合并、未部署、未给真实用户投递消息。

## 先看结果

- 新装的在线手记在“公告”页显示“目前没有新公告”，右侧展示第一封指南。新用户可以直接标出图书馆东门、看资源、查自习空间或找社团。指南不写入公告表，不生成未读。通知出现时，优先展示与本人相关的变更及待处理事项。
- 三封产品指南是 G01 南门、G02 自习、G03 社团。正文可选择复制。指南按账号记住折叠状态。左侧目录和右侧阅读区在窄屏切为单列。对照图见 G01-zh、G02-zh、G03-en、mobile-index 和 mobile-G03-en。
- 独立本地演示提供 D01 摄影散步、D02 雨天改址和 D03 社团桌。D03 只发给测试频道，使用频道讨论，不创建公开活动或假报名。D02 使用原活动第二版，已读与需确认的回执分开。指南不会冒充校方发信。
- Godot 和 Three.js 在离线漫游中读同一批指南。在线收件、订阅和发布使用原有 Spring 服务，离线客户端不会私自缓存或显示个人通知。查看在线公告需可用的服务地址。

## 运行入口

1. 在新目录解压 DKU-Campus-Letters-04.zip。用 JDK 21 在该目录运行 `java -jar DKU-Journal-04.jar`，访问 http://127.0.0.1:8080/#notices ，首次选择中文或 English。此启动方式演示开关默认关闭。Java 只运行服务端。默认数据写入当前目录下的 var，请勿在旧数据目录里试跑。
2. 在解压后的 DKU-Web-04.zip 根目录执行 `python3 -m http.server 4173 --bind 127.0.0.1`，打开 http://127.0.0.1:4173/native/#notices 。本机 HTTP 模式的在线入口指向 127.0.0.1 的 8080 端口。正式站点须提供既有 /campus/notices 桥接。
3. 解压 DKU-Godot-04-project.zip，用 Godot 4.7.2 导入 project.godot 并运行，进入今日菜单的公告。在线入口使用已配置的 HTTPS 校园站点。未随包提供已签名应用或公共服务器。
4. 在服务包目录运行 `python3 demo.py open`，使用打印的本机随机端口地址与临时读者账号。访问 D01，登录后可看 D03。按 Ctrl+C 停止，再执行 `python3 demo.py rain` 打开同一批数据并改址。再次停止后可执行 `python3 demo.py withdraw` 撤回 D03。先停止演示再执行 `python3 demo.py reset`，它仅重命名带本批标记的 watercourt-demo-04 目录。首次初始化的上海日期保存在里面，重启不滚动。勿分享该目录、密码或日志。Python 需带 zoneinfo 和时区数据。

## 原因和修正

旧本地 AnnouncementPanel 与 CampusContent 不能为新客户端提供常驻可读内容。新库里的 notice:campus 草稿不能当已发布公告。今日、铃铛和直接打开的 notices 路径原本依赖业务数据，离线漫游仅有在线跳转。新增产品内容层，保留原公告 ID 和权限。今日空态通往第一封指南，铃铛收件页通往公告。南门仍使用原有绑定、讨论和地点页。未改写 Posts。

| 情况 | 处理与验证 |
| --- | --- |
| 空库 | 正式模式启动并核对公告及活动为零。WebKit 新库与两个漫游端均渲染指南。 |
| 未开始 | 定时条目在发布前不可由普通读者通过深链获取。 |
| 过滤无结果 | 保留筛选并提供“查看全部公告”。filtered 快照可见。 |
| 已过期 | 常规列表排除，归档页可查。 |
| 成员权限 | 游客和非成员不能搜索或打开 D03。撤回后成员、发布者、开发者也无法从读者入口读取。 |
| 请求失败 | 明示读取失败并可重试。权限与失效深链走原错误路径。 |
| 服务未连接 | 停掉服务后在已经打开的手记切换指南实测。离线漫游单独注明未同步。 |
| 旧缓存 | 资源清单更新版本，离线 worker 模拟覆盖损坏更新和回退。未在真实旧设备上等待缓存自然轮换。 |
| 语言缺失 | 使用原文回退，双语指南逐键校验。英文热切换后对 D02 可见正文与时间进行断言。 |

内容在 shared/letters/book.json、messages.json，由 tools/native 生成字典和客户端资源。网页组件和样式在 dku-online/design/letters.js、letters.css，接入 dku-online/src/native、godot/native/campus.gd 及 server 静态 journal 下的 feed.js、account.js、campus.js。Bulletins.java 负责受众、排序、未读统计与演示开关。版本校验、撤回、活动变更、收藏和历史仍使用原服务。梳理后的入口包含 #notices、#notices?guide=guide.south、#notices/公告ID、#map/door:library-east-1ujcrvu。

## 美术记录

dku-online/design/letters.png 是本次为 DKU Online 生成的原创六景插画图集，1536 × 1024，2 列 3 行，4,163,922 字节，预算 5,500,000 字节。按顺序为晨光南门、灯下自习、星轨、摄影散步、雨后东门和玉兰社团桌。postmark.svg 为本项目手绘路径，100 × 100 视框。随本项目提供使用，未引入第三方图片许可。插画为艺术表达，校园定位以数据中的目标 ID 为准。票根、印章、纸纹、标签和文字独立渲染。网页支持减动效。Godot 采用原生控件和对应插画，版式及动效与网页有差异。

## 回归和复现

第一条恢复命令为 `bash tools/native/verify.sh`。以下从仓库根目录执行。

- `python3 tests/letters/content.py` 在接入前复现 Missing offline letters，见 build/letters/red.log。修正后通过 3 封指南、6 景、6 组动作、ID 和预算检查。
- `bash tools/native/verify.sh` 成功。Node 24.24.0、Python 3.12、Godot 4.7.2，1,483 对文案，17 处待人工语言审读。72 门、282 目标、25 场景，网页与 Godot 各 141 组回放，0 门错误。游客档、恢复、离线模拟、Godot 冷启动与 PCK 启动通过。打包 296 个网页文件、50 个 Godot 工程文件。见 native-final.log。
- 本环境没有 Maven。使用 `python3 tests/letters/package.py` 从源码重新编译，用现有 server/target/dku-campus-1.0.0.jar 提供依赖层。常规 CI 使用 `mvn -B -f server/pom.xml package`，再将输出 JAR 复制为 build/letters/DKU-Journal-04.jar。未在本地执行 Maven 全套或远程 Actions。
- `bash tests/language/server.sh` 通过 Flyway V4 到 V5、重复启动、账户偏好隔离、无效输入及双语公告。用 `python3 tests/letters/upgrade.py server/target/dku-campus-1.0.0.jar` 实测此前的 JAR 创建临时 H2 库，再由新 JAR 打开。既有公告 ID、版本、时间、内容与分账号已读一致。此命令的参数必须是保留的旧包。
- `python3 tests/letters/demo.py test` 通过真实 HTTP、登录、受众拒绝、重复初始化、同一活动修订、历史、私密备注、并发旧版拒绝、两次独立登录的已读、过期、归档、撤回、搜索、确认及退出检查。证据见 demo-final.log、upgrade.log。
- 在 Linux 独立 X11 会话安装 GTK 3、WebKitGTK 4.1、ffmpeg 和中文字体，逐次执行 `python3 tests/letters/capture.py`、`python3 tests/letters/links.py`、`python3 tests/letters/native_capture.py`。覆盖实际在线入口、Three.js 漫游入口、语言切换、390 宽下返回及原滚动位置、六个指南动作、改址、撤回、断网。检查资源页确有 HTTPS 外链，未提交外部预约。快照为 1360 × 960 及 390 × 844。new-visitor.mp4 8 秒，returning-reader.mp4 7 秒，均为 15 fps 实际窗口画面。
- Godot 截图在上述构建后运行下方命令。Linux Mesa llvmpipe 实际窗口 1200 × 760，断言地图标记为图书馆东门。虚拟环境音频设备不可用，Godot 自动回退空音频驱动。未验证物理扬声器。

```bash
mkdir -p build/letters/shots
cp tests/letters/godot_capture.gd build/native/app/
tmp=$(mktemp -d)
LETTER_SHOTS="$PWD/build/letters/shots" HOME="$tmp" XDG_DATA_HOME="$tmp" XDG_CONFIG_HOME="$tmp" godot --path build/native/app --display-driver x11 --rendering-driver opengl3 -s godot_capture.gd
```

## 证据、边界与回退

快照目录为 build/letters/shots。交付包在 build/native/release。证据包中的 Git bundle 以 103332b 为前提，含第 02 至 04 步的本地分支历史。可在已有此基线的仓库执行 `git bundle verify Chicken101-letters-04.bundle`，再执行 `git fetch ./Chicken101-letters-04.bundle refs/heads/feature/letters-04:refs/heads/review-letters-04` 创建独立审查分支。

回退时停止测试进程。用 `git worktree add --detach ../Chicken101-before-04 9cf4833` 新建上一步的工作树，使用独立数据目录和浏览器配置，不清库。不要将演示目录带到正式站点。

尚未实测 macOS、Windows、实体移动设备、真实跨设备同步、屏幕阅读器、Chrome/Safari 独立浏览器、真实跨日等待或校方外部系统。长文目录目前按 1,800 字符阈值启用，仍需在极端字号下按实际屏高复查。离线重试针对页面仍打开时的读回执，不含跨重启待发送队列。下一步先在目标设备和配置好 HTTPS 桥接的测试站复核，正式内容由有权限的组织者发布。
