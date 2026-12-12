# 第一版数据与运行方式

## 游戏

默认桌面、Web 和 Godot 2D 读取同一份 `DKU-Online.jar`。三处位置分别为 `DKU Online 2.5D.app/Contents/app/`、`Web/game/` 和 `Godot/DKU Online 2.5D.app/Contents/Resources/campus/game/`。共享 JAR 的 SHA-256 为 `f506c57e5bb5305707b3ff9649516f8bcbcef4b187da35bde4c3e53c7e1f9786`。此值用于识别本次发行包，重新打包可能因 ZIP 时间戳不同而改变。跨构建核对请用 evidence/class-hashes.tsv 和 asset-hashes.tsv。

源工作树基于 `222483e5996a188b8d63902d278b85596330e137`。classic.sh 将 18 个顶层 Java 源文件的反向差异应用到临时副本，恢复 `3176853fc7b144188b717e1da2c020103c523841` 的游戏。与独立构建的 main 比较，296 个原有类中 294 个完全相同，包含 GamePanel、世界、角色、美术、碰撞、导航和资源面板。仅 CampusDepthMode 的循环与 PlayerJournal 的读档视角改变。新增 Desktop25 管理版本目录，FrameHost 接受本机输入并把 Swing 画面绘入 RGBA 缓冲区。游戏数据、图像和音乐共 132 个条目与 main 相同。GLB、Three.js 预览与测试代理未放入第一版运行包。源仓库历史文件和旧版回退包保持可用。

在联机入口，Java 类路径依次读取 `channels.jar` 和主 JAR。前者只含社区分支的 42 个差异类。Web 和 Godot 由 DKU_CHANNELS=1 开启，桌面命令直接指定类路径。社区根地址从 DKU_SERVER_ORIGIN 读取，默认 http://127.0.0.1:8080。联机版本本身有额外入口和样式，不能将普通模式的像素结果套用到联机模式。

## 公共数据和服务

`shared/pack/campus.json` 是从指定社区基线导出的可核对快照。版本字段 schemaVersion 为 1，sourceCommit 锁定导出来源，modelHash 仅记录历史资源指纹。manifest.json 列出 354 个文件的 SHA-256 与字节数。排除导出专用的默认值和站位掩码。两次独立导出的清单哈希均为 `95e6ef596b3eb52b98c3bdb940828cb8aa162ce63f4c76915dcbba6259e96558`。游戏从原版 JAR 读取运行数据，无须加载派生快照。

- `targets` 按游戏 ID 索引。示例 `place:library`，字段包括 scene、x、y、doors、photos、title 和来源。legacy 对照旧键，官方编辑使用 legacyId。参见 catalog.tsv。缺源社团海报 34 张，涉及 26 个社团，逐项列于 missing.json。
- 室外 x 向东、y 向南。east 为 (x − origin[0]) ÷ scale，north 为 (origin[1] − y) ÷ scale。scale 约为 2.09028 个游戏单位每米。南门出生点 (1269.50, 1188.73)，对应 east 166.111、north −242.4573。室内用独立 scene 和局部坐标，地板已按 1.4 倍生成。
- 步行、跑步分别为每秒 90 和 135 个游戏单位，半径 1.65、互动距离 20、猫 16。门的 outside、sill、inner、inside 依次为室外接近点、门槛、内侧中心和室内落脚点。`door:library-east-1ujcrvu` 的 outside 为 (1182.3724, 790.3795)。landings.json 核验 72 扇门。
- 每个场景的 .bin 为行优先位图，每格一个游戏单位，低位在先。值 1 表示玩家可走，已包含半径。游戏继续使用原版的连续碰撞。独立服务改用 `server/src/main/resources/geometry/index.json` 和按场景分开的 .stand 检查站位，每次加载时验证版本与散列。坐标按最近网格近似，边缘结果可能不同于旧连续检测。
- 服务的账号和数据保存在独立 H2 库 var/campus.mv.db，Flyway 版本 3。停止服务后整目录复制，旧库只在副本中测试。资料、密码、数据库和个人相片均不进入公共包。玩家转换包为 DKU25-1 格式，带清单、角色和文件哈希，支持主动导入的游客档、本机玩家档和单独的共享论坛档。

## 本机画面协议

Web 根目录为 Web/site，GET /world.html 载入总图。GET /walk.html 启动 2D 画布，POST /frame 仅接受启动器地址的同源请求。子进程一次处理一批键盘、文字或指针事件，输出 1 字节编辑状态及 1200 × 760 × 4 字节 RGBA。接到实时画面后再请求下一帧。Godot 通过子进程管道直接读同一协议，在工作线程收帧，主线程更新 2D 纹理。帧缓冲增加传输及显示延迟。桌面主包直接显示原来的 Swing 窗口。
