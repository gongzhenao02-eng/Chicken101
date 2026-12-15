# DKU Online · 05 角色与行进验收记录

2026-12-15，分支 `feature/characters-05`。研究起点 `103332b`，实际接续 `6e061f6`。功能 `e0a0947`，四足骨架校验 `111af8d`，导出和回归 `a037910`，转向及门测试 `3b4f290`。校园包 `campus-5-935f9dce330bfe7e`，角色数据版本 1。保留原账号、访客、存档结构与地点键。当前是本地候选，未切换生产入口。

## 先玩起来

- Web 版解压到空目录，在该目录运行 `python3 -m http.server 4173 --bind 127.0.0.1`，打开 http://127.0.0.1:4173/native/ 。请使用 HTTP，直接双击 HTML 无法加载模型。
- Godot 工程解压后用 Godot 4.7.2 导入根目录的 project.godot，按 F5。另可在解压目录执行 `godot --path .`。这是工程包，未签名导出 Mac 或 Windows 安装包。
- 进入校园后按 F7，或选择「今日 → 动作图鉴」。先点「切换为自然漫步」，再开「人物近景」。WASD 或方向键移动，Shift 跑步。选择动作可预览，移动取消。重开默认快速穿行。两端均可脱离 JVM 漫游。
- 在线手记可选。将独立服务包解压到新目录，以 JDK 21 执行 `java -jar DKU-Journal-05.jar`，访问 http://127.0.0.1:8080/ 。首次启动会在当前目录建立 var/campus 本地库。请勿将演示服务指向实际账号库。

## 画质和实现范围

早期 CharacterArt 的 STANDING_HEIGHT 为 9，WALK_PHASE_PER_UNIT 为 0.32，Player 按位移计相位，旧帧桥 1200×760。04 原生客户端早已独立运行，近看仍受 192×192 正面透明图、贴片比例和固定视角限制。旧 Three.js 精灵高 6.2 个世界单位，通过整体缩放和偏移模拟姿态。显示器采样、可见像素和角色朝向会共同影响辨识，未单独归因于压缩、UV 或 mip。

同一出生点、视角 2、缩放 0.65 / 1.65 / 4，另有夜间 4 倍。WebKit 的 960×640 视口模拟 DPR 1 与 2，检查绘制缓冲分别为 960×640、1920×1280。4 倍时旧人物约 110 px，新人物约 48 px 高，近景约 335 px。正常镜头按约 1.8 米人物恢复建筑比例，所以小地图上人物更小。角色近景单独改变相机。南门脚下原来的空白增加局部铺地，未改变碰撞。对比图中的地面也会变化。独立 512×512 透明头像替代旧小图，未做全屏锐化。DPR 由测试页设置，并非两块实体屏。

- tools/cast/roster.py 读取项目中的配色、造型及实体 ID。7 个玩家身份包括原访客，19 个室外、36 个室内 NPC、46 名社团代表及 4 只猫共 112 个。共享身份样式存在相似脸型，未逐一手雕。shared/cast/portraits/index.json 保存旧键映射。
- tools/cast/mesh.py、clips.py、export05.py 和 portraits.gd 是本轮自制可重建的造型、动画和头像源。沿用本项目人物和校园素材的使用范围，未下载新的人物、动作或贴图。角色以顶点色、法线及 UV 蒙皮表现，未使用外部 2K 贴图或共用头像图集。人形 29 骨、猫 14 骨，分别共用一种绑定，实例有独立姿态。玩家远中近 1520–2084、5014–6082、15844–18744 三角面，其他角色两级。LOD 滞回 24/32、105/131 像素。两份运行时 GLB 约 36 MiB，头像单张小于 200 KB。
- dku-online/src/native 和 godot/native 中的 cast、motion、view 或 world 读取同一批 GLB 和剪辑曲线。37 个人形片段、7 个猫片段带循环、触点、事件、取消窗口和优先级。动作图鉴可逐个查看。主循环按碰撞后位移推相位，由代码驱动位置。自然漫步约 1.44 m/s、跑步约 3.54 m/s，旧 90/135 单位每秒改用滑行和滑板。常规步态用起停和走跑混合，部分独立片段如倒退、手机、阅读和拍照仅有图鉴演示。转身有最短角旋转及头胸叠加，未完成全身支撑脚枢轴和全量优先级调度。
- tools/cast/ground.py 从原场景铺地和台阶面取 135471 个间隔 25 cm 的抬高点。根位置用双线性插值，沿朝向两点采样坡度并限制倾角。未覆盖所有旋转网格与室内台阶，没有逐脚地形 IK。猫有独立四足姿态。眼镜、书、相机和背包有不同持物与挂点，二级运动以关键帧为主。
- server 下的 journal、工作台及 pom 复用头像，无新数据库迁移。未读取真实用户存档。测试运行于临时目录，未向外发布。

## 验收结果

Linux，Python 3.12.16，Node 24.24.0，Godot 4.7.2，OpenJDK 21。完整 verify 退出 0。1538 对文案，伪本地化仍有 17 处人工检查提示。Web 和 Godot 各 141 组通行回放，72 门、67 个异门出口，门错误 0，保留原有 5 个无另一出口的区域。282 个目标、25 个场景。通过离线缓存模拟、访客旧档重入及归属拒绝、损坏回退、图鉴、全角色切换、音频、手记、工程和 PCK 启动。Web 包 406 个文件，Godot 工程 160 个文件。Godot 导入原校园材质有 UV 通道警告，原有两处地面覆盖检查通过。

| 支撑段水平漂移 / 脚长 | 各帧率中位数范围 | 最高 P95 |
|---|---:|---:|
| Web 曲线，走 | 0.078–0.099% | 0.222% |
| Web 曲线，跑 | 0.151–0.179% | 0.251% |
| Godot 骨骼，走 | 0.194–0.227% | 0.437% |
| Godot 骨骼，跑 | 0.190–0.215% | 0.430% |

青禾，8 向 × 走跑 × 每条 10 秒 × 30/60/120 回放，60 Hz 物理，120 的重复物理帧不重复计样。以踝下接触中心相对同一支撑段首样的水平位移除以 0.284 m 鞋长。Web 额外测出生点含阻挡路线，共 96 条，剔除被截短的步长并单测撞墙。Godot 48 条用真实导入骨架在通畅区独立测算。直行最大值约 0.453%，没有超过 5% 的样本，日志留最差方向及帧号。首版跑步中位数超过 11%，调整触地曲线后复测。结果不覆盖转弯、切换、斜坡或高速滑行。

独立 transitions.gd 在运行场景断言移动取消、模拟失焦停钟及清键、左右 45/90/180 度、刹停、两处实际铺地边缘的坡度分档和会议中心西门进出。进门先走出 3 单位防重触范围再返回。坡度验证仅确认状态和根高度。手记用真实本地服务与 WebKit 验证六头像、公开 NPC、受限工作台、五类访客及权限、重复初始化、旧修订拒绝、跨账号已读、撤回与退出。环境缺 Maven，服务使用既有 Boot 依赖层重新编译打包。

图形录制为 Linux Mesa llvmpipe 软件渲染。960×640、CCTE 附近 19 个角色实例含主角，15 次取样丢弃首帧。WebKit WebGL2 含 gl.finish 中位 225 ms，Godot 等待 frame_post_draw 中位 84.79 ms。计时边界不同，存在并发任务，不能据此预测笔记本帧率。视频是相同路径每 5 个物理步录一帧，左右各 198 帧，12 fps、16.5 秒。前 8 秒走，后 8 秒跑，最后半秒停。两端各触发 37 次脚步。光照和地面颜色有可见差异。

## 复现和证据

从仓库根目录执行。图形脚本需要 Linux 图形会话、WebKitGTK 4.1、GTK3、Godot OpenGL 和 FFmpeg。先在空白测试用户环境运行，避免覆盖个人设置。工具生成物留在忽略目录。

```bash
bash tools/native/verify.sh
mkdir -p build/cast/shots build/letters
python3 tools/cast/export05.py
python3 tools/cast/single.py all
export ART05="$PWD/build/cast" CAST_SHOTS="$PWD/build/cast/shots"
export HOME="$(mktemp -d)"
export XDG_DATA_HOME="$HOME" XDG_CONFIG_HOME="$HOME"
cp tests/cast/{transitions,film}.gd build/native/app/
godot --headless --path build/native/app -s transitions.gd
godot --path build/native/app --audio-driver Dummy --rendering-driver opengl3 -s "$PWD/tools/cast/portraits.gd"
godot --path build/native/app --audio-driver Dummy --rendering-driver opengl3 -s "$PWD/tests/cast/sheets.gd"
godot --path build/native/app --audio-driver Dummy --rendering-driver opengl3 -s film.gd
python3 tests/cast/web.py after
python3 tests/cast/web.py record
bash tests/cast/movies.sh
JOURNAL_OUTPUT=build/cast JOURNAL_NAME=DKU-Journal-05.jar python3 tests/letters/package.py
python3 tests/cast/service.py
```

旧画面保留在独立的 before 文件中。重拍需在 6e061f6 独立工作树构建旧客户端并用同一 web.py 的 before 模式，不能拿当前客户端重写。新头像经检查后方可用 tools/cast/install_art.py 写回源目录。单个模型运行 `python3 tools/cast/single.py 01-qinghe`，在 Blender 导入 build/cast/glb/C000.glb。模型附动画，未在 Blender 里另行打开实测。

build/cast/roster.tsv、motions.json、shots、各项日志和 build/native/release 的录屏与包对应本次验收。review-01 至 16 每页七个身份，可按模型编号检索。图鉴合照为 Godot 同灯光渲染，web 和 godot 前缀为客户端实拍。

下一轮需要在普通笔记本、macOS、Windows、手机和实际 Safari / Chromium 上测试；还需逐帧复核转身脚锁、窄桥、地表落差、树影下姓名、道具穿衣和相机贴脸。轮廓和服装目前偏风格化，手指没有独立抓握骨架。尚未逐人逐动作完成全部视觉签收。未合并、推送、部署或替换旧版本。回退用 `git worktree add --detach ../Chicken101-before-05 6e061f6`，切到该目录运行 `bash tools/native/verify.sh` 即可重建 04，原工作树和数据保留。
