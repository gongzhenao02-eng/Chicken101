# 09 · 双语查找和游戏路线

2026-12-15，feature/campus-07-09。06 起点 6e5d67b，联调实现 b3d0b61。campus-9-11c6ff232c65932c，图修订 9，门修订 6，存档格式 2，在线数据库 V8。配套记录见 people-07.md、identity-08.md。没有发布、合并或推送。

## 体验与判定

独立 Web 包解压后在目录内执行 `python3 -m http.server 8112 --bind 127.0.0.1`，进入 http://127.0.0.1:8112/native/ 。Godot 4.7.2 导入解压后的 project.godot 运行。单机没有在线社区与账号服务。完整联调请把 DKU-Campus-09.zip 解到新目录，JDK 21 执行 `java -jar DKU-Journal-09.jar`。访问 http://127.0.0.1:8080/ 和 /native/index.html。Godot 可连同一台电脑上的该服务。角色、门点及地形仍由原生客户端绘制。

- 初始页、资源与地图共用公开目录。shared/journey/terms.json、tools/native/paths.py、dku-online/design/finder.js、godot/native/finder.gd 和 journal/finder-index.json 共用稳定 ID。仅公开目标进入索引。匹配简称、名称、别名、用途与有限拼写错误，活动取公开接口。未开启基于位置的排名。先显示两项，可展开。近期查询按本机玩家保存并可清除。
- 试搜 LIB east，选择图书馆东门并标记。切语言后对照地图和地面光点。AB1087 只到楼级。摄影社未在 46 项中确认，返回名录查询说明。活动改址时确认新入口，来源保存在当前会话，重启只恢复目标。使用定时刷新，变化有延迟。导航提示为方向、剩余游戏距离、目标门与取消，不含完整的逐路口地标口播。当前无完整的无路替代门推荐。
- 路网来自既有可站立区，13,674 个矩形、24,890 处连接、66 个有效穿门点。按图代价寻路，服从指名门，室内外逐段绘制，偏航时节流重算。距离属于游戏尺度。地点标注、无障碍与现实通行不作保证。没有用未核实的四处候选门补路。

## 实测

- 双端各 56/56 个金标首位命中。queries.tsv 列出 JS 前三位，Godot 独立断言首位。短错缩写、空搜索和虚构教室也有拒绝测试。此为固定回归集，不能推算任意语句命中率。
- Linux x86_64，AMD EPYC 9V74 虚拟机，公开索引 263 条，重复十份至 2,630 条。Node 24.24.0 跑 300 次，P95 为 0.751 ms。Godot 4.7.2 跑 56 次，P95 为 8.87 ms。只测本地匹配，不含输入法、网络和绘制。没有用该结果代替手机端响应测试。
- 每端验证 72 个历史目标到达计划及 72 个回南门计划。66 个启用、6 个跳转。Web 额外检查路径分段的地面采样。routes.tsv 的 out、return 为图代价，包含换层权重。湖心亭 71 必须经 72 上平台。旧走线每端各 127 条，另各 504 个方向用例、72 个旧门存档。原有 10 个室内区仅能同门返回。未逐条以真人操作走完。
- 在隔离 WebKitGTK 窗口 1280×840、1270×840、390×844 和 Godot X11 Mesa 软件渲染下实测。发现小屏导航被旧 HUD 样式拉长、联调包限制加载模型纹理与解码线程，已分别隔离样式、限定漫游资源策略并重测。引擎 glTF 法线 UV 警告仍存在，项目原有两项地面覆盖生效。语言审计另有 17 个复核提示。Chromium 自动化、真实手机、Mac、Windows、独显、生产服务器与远端 Actions 未验证。没有修改学校数据。

## 复现

从项目根目录，依赖同 native-candidate 工作流。Python 3.12、Node 24、Godot 4.7.2。生成独立包后再生成整合包。Java 编译复用现有 server/target/dku-campus-1.0.0.jar 的 Maven 依赖层，如未生成请先用 Maven 在 server 目录打包。升级测试依赖 06 原始 JAR，可通过 JOURNEY_BASE 指向副本。

```sh
bash tools/native/verify.sh
python3 tests/journey/report.py
bash tests/language/server.sh
JOURNAL_OUTPUT=build/journey JOURNAL_NAME=DKU-Journal-09.jar INCLUDE_GAME=build/native/release/DKU-Web-09.zip python3 tests/letters/package.py
python3 tests/journey/release.py
JOURNEY_BASE=build/doors/DKU-Journal-06.jar python3 tests/journey/service.py
python3 tests/journey/app.py
```

图形测试需要独立 X11 会话、WebKitGTK 4.1、FFmpeg 与 Mesa。06 对照需要提前将 06 静态包的 native 内容解到 build/journey/before。当前版可单独拍摄。录像 960×640，15 fps，11 秒，脚本驱动镜头及菜单，未模拟真实活动。

```sh
mkdir -p build/journey/shots
export CAST_SHOTS="$PWD/build/journey/shots" LIBGL_ALWAYS_SOFTWARE=1
export HOME="$(mktemp -d)"
export XDG_DATA_HOME="$HOME" XDG_CONFIG_HOME="$HOME" XDG_CACHE_HOME="$HOME/cache"
python3 tests/journey/compare.py --baseline
python3 tests/journey/compare.py
python3 tests/journey/workbench.py
python3 tests/journey/switch.py
cp tests/journey/film.gd build/native/app/film9.gd
godot --path build/native/app --display-driver x11 --audio-driver Dummy --rendering-driver opengl3 -s film9.gd
```

build/journey 下保存 shots、Campus-09.mp4 和 5 张 TSV。验收包 tests 目录只收录脱敏摘要。若回退本步，从 32b5269 新建工作树。整轮回退使用 `git worktree add --detach ../Chicken101-check-06 6e5d67b`，在该目录运行 `bash tools/native/verify.sh`。仅打开升级前备份库，保留 09 的 var 与本机记录。下一步应核查门点现场证据、活动组织归属、真实移动设备和跨设备计划冲突。
