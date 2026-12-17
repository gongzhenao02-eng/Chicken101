# 走进昆杜的一天 · DKU Online V3.1

## 校园采景 · Web 与 Godot（35）

按 **R** 搜索「红框院落」「跑道替补席」或「蓝伞水岸」并选择「辅助步行」。按 **O** 切换到取景模式。新增 12 个步行目标，原有场景、入口和导航图保持兼容。[采景依据、推定范围、重建与模型导出](docs/fieldwork35.md)。

## 水岸十六景 · 3D 校园（32）

- 按 **O** 打开中英双语取景。方向键选景，拖动调整角度，**T** 鸟瞰，**M** 看当前位置和预计路线，空格自动导览，**P** 保存纯景。点「步行去这里」沿用游戏的寻路与收信规则。原十二封来信和四个入口共用一套镜头表。
- 校园底图、通行网格和手记仍来自 Chicken101。观景交互参考 [Waterwalk](https://zhixinjasmineliu-dku-waterwalk.static.hf.space/)。地图由已有校园平面、树木和楼体轮廓绘制。游戏无需访问参考网站。
- `shared/campus/shore.bin` 是从项目方提供的 Blender 文件中筛选的室外层。源文件指纹、替换对象和分区统计见 `shared/campus/shore.json`。常规运行和构建不依赖 Blender。重新制作该层时，在项目根目录用 Blender 5.2 运行 `blender --background --factory-startup --disable-autoexec /path/to/DKU-Complete-v2-exterior-audited.blend --python-exit-code 1 --python tools/native/extract_shore.py`。
- 从源码运行 `bash tools/native/verify.sh` 构建和测试双端。Godot 使用 4.8。网页独立包解压后运行 `node Start-DKU.cjs`，打开终端打印的地址。数据变更后同步部署同版服务端。地图和距离用于游戏内导航。

## 水庭漫游 · 单机校园（31）

- **I** 打开三本校园手记。选择一站，在实地按互动键收录来信，再导航到下一景。原有十二景进度继续有效。地图上的景点可以点开，**R** 输入 AB1087、IB1046 等教室号可查询楼栋。图书馆另附楼层图入口。
- **Z** 前往田径场西侧的绿金格线，选「开始单圈计时」。可顺时针或逆时针跑，切换滑板、离开场地或跳过路段会中止计时。本机手记只保留个人最佳成绩。手机端可从「今日」或「地图」进入。
- 晴雨和时段会改变校园行人、骑行者和跑步者。时光与声音面板可关闭人流。图书馆、体育馆和雨天有独立环境声，受环境音量和静音控制。高画质下水岸可见游鱼。
- 两端的场地与交互共用 `tools/native/promenade.py` 导出的路线。用 `bash tools/native/verify.sh` 验证运动、旧档、路线、双向整圈、画面资源与分发包。自动化脚本沿用 26 的内部产物名。手记内容见 `shared/campus/walks.json`。

## 水庭照相馆 · 角色与动作（29）

按 U 进水庭衣橱，按 Y 切换心情、动作和双人合拍。选一套「水庭来信」再试「双人 → 击掌」。按 P 会在动作中段保存带花形邮戳的 PNG。F2 保留普通快照。所有入口也可通过 F7 找到。双人排练使用本地角色，衣橱按本机身份与角色分别保存，不上传到房间。

`tools/cast/atelier.py` 生成两端共享的 107 个蒙皮部件、试衣选项、套装和动作分组。原骨架继续驱动角色。场景中的长椅、栏杆和藤墙仅作拍摄布景。客户端分别在 `godot/native/atelier.gd` 与 `dku-online/src/native/atelier.ts` 实现试穿、轮盘与相片。运行 `bash tools/native/verify.sh` 验证两端。需要复拍时，在隔离的测试用户目录运行，将 `tests/native/portraits.gd` 复制到构建好的 `build/native/app` 内，设置绝对输出目录 `VISTA_OUT`，运行 `godot --path build/native/app --resolution 1600x1000 -s portraits.gd`。

## 水庭四时 · 3D 校园（28）

从「今日 → 校园设置 → 时光与声音」切换季节、天气和时段。默认春日晴天。季节可按上海月份切换，天气可手选或播放八分钟的本地模拟循环。时段和活动日程分开计时。轻量绘制保留水色和建筑，减少植被、倒影、阴影采样和粒子。

树冠、落叶、动物与设施由 `tools/native/nature.py`、`tools/native/bloom.py` 生成。水岸、楼高与树高数据来自 `tools/native/atmosphere.py`。两端的地面、鸟翼、雨线和天空使用 `shared/campus/` 中的同一份着色器源文件。场景复查可在完成构建后复制 `tests/native/seasons.gd` 到 `build/native/app`，指定一个已存在的绝对输出目录 `VISTA_OUT`，在有图形显示的环境执行 `godot --path build/native/app --resolution 1440x900 -s seasons.gd`。可设环境变量 `SHOTS=blossoms,orange,ducks,copper,market` 只拍指定机位。

[玩家与组织者使用说明书](docs/next/DKU-Online-Manual.txt) 包含启动方法、游戏操作、手记、账号、多人同行、社团工作台、经典版和地点索引。独立网页包可直接漫游，账号和房间需要同版服务端。

Three.js 与 Godot 4 共用石材、草地、天光和近远两套树木模型。修改景观时编辑 `tools/native/bloom.py`、`tools/native/finish.py` 和 `shared/campus/` 下的着色器。在仓库根目录运行 `bash tools/native/verify.sh` 可重新生成资源，核对两个客户端、入口、导航和服务端的版本。构建目录中的文件名沿用 26。

### 校园十二景

校园内容层在 `shared/campus/moments.json` 中维护。十二个双语观察点覆盖南北门、校园轴线、图书馆、塔楼、湖岸、水亭、创新楼、宿舍、运动场、天文台与西庭。玩家靠近地面的黄铜玉色花叶章后可按互动键阅读场景叙事、观察提示与摄影建议，并将该景收录进手记；地图以金色标示未收录景点、绿色标示已收录景点。完成十二景后获得“校园十二景 / Twelve Campus Views”护照印章。网页 Three.js 与 Godot 4 读取同一组坐标、文字和进度键，构建器会拒绝不可行走或数量不为十二的观察点。

## 逐风 · Three.js 和 Godot 4

新游客从南门以第三人称出发。旧存档沿用原镜头。先朝北走，左侧小径能试台阶和矮栏，沿中间通道可直接去校园。画面和动作在客户端运行。账号、社区写入和同行房间需要配套服务端。

| 操作 | 键鼠 | 触屏 |
| --- | --- | --- |
| 环视、俯仰和缩放 | 左键拖动，滚轮缩放 | 单指拖动，双指捏合 |
| 移动和跑步 | WASD 或方向键，按住 Shift | 推摇杆，推至外圈奔跑 |
| 跳跃和冲刺 | 空格跳跃，C 冲刺 | 跳跃键和带冷却环的冲刺键 |
| 朝北和切换镜头 | Home 回正，T 切换跟随与俯视，F8 轮换 | 罗盘和镜头键 |
| 互动和地图 | Q 互动，M 地图，F 切换滑板 | 靠近时点互动，底部打开地图，顶部切换滑板 |

解压独立 Web 包，在包内执行 `node Start-DKU.cjs`，访问 `http://127.0.0.1:4173/native/`。Godot 工程包在 Godot 4.7.2 中打开 `project.godot`。同一房间内的客户端和服务端须使用同一版校园数据。字体子集与授权位于 [shared/typography](shared/typography/)。

## 经典 Java 版

默认「校园斜俯视」按校园全景构图呈现建筑立面、步道、座椅和树冠。从南门出发可以同时望见广场与地标塔。先前保存为 `OBLIQUE` 的存档也会使用这个视角。在「我的校园 → 设置」可直接选择视角，或按 **F8** 轮换。从校园斜俯视按一次 **F8** 进入「行人视角」，镜头会随角色移动切换朝向，原地可用 **Z / X** 左右转 90°。[行人视角操作说明](docs/pedestrian-view.md)

[查看默认视角下的六处游戏截图](docs/campus-oblique-views.jpg)

小地图下方的「星球讨论区」徽章和南门星环直接打开 Orbital 动态星图。拖动轨道浏览星球，切换 Posts 查看本机帖子。在线版顶部保留「问组织者」「全部公告」，点「校园入口」可以搜索频道和地点讨论。社团卡上的「问组织者」和地点卡上的「问这里的人」使用同一套网站链接配置。切回游戏即可继续原地探索。[频道入口配置、本机编辑与验收记录](docs/channel-handoff.md)

图书馆行人视角的入口玻璃与深色竖框参考[校方图书馆指南封面](https://newstatic.dukekunshan.edu.cn/library/2025/01/21145420/Duke-Kunshan-University-Library-Guide-202501.pdf#page=1)和[设计事务所的校园二期实景](https://perkinswill.com/project/duke-kunshan-university-phase-ii-campus/)。阅览区的浅色书架和桌面阅读细节参考[馆内照片](https://newstatic.dukekunshan.edu.cn/library/2026/08/19111542/2026Aug_LibraryBrochure.pdf#page=1)。

图书馆外侧按南→东→北→西逆时针绘制六排可校准的地砖，东侧分深浅两段，北侧包含横条与长短砖。[铺砖示意与参数说明](docs/library-paving/README.md)。下载的桌面包可直接修改 `data/campus-model/library-paving.properties`，重启后查看变化。

新游戏从杜克大道侧的南门步道开始。沿中央通道向北可进入校园，踏入右侧金色椭圆会打开随游戏附带的 Orbital。图书馆东门、湖心亭石桥、网球场和宿舍门厅均可从步道走到。查看本次的两分钟体验路线、六区同镜头对照与实景资料边界。[校园实景校准](docs/campus-calibration/README.md)

本地版校园场景按两轮实拍绘制。[第二轮同机位画面对比与资料缺口](docs/campus-survey.md)。

## 高密度 2.5D 校园场景

整张可玩校园新增一层固定、可碰撞并参与人物遮挡的环境场景。41 类实际使用的道具由 Java2D
离线绘制，241 个数据点中会根据建筑碰撞和门口净空加载约 190 件。长椅、公告栏、路灯、树池、
自行车架、滨水栏杆、体育器材、宿舍包裹架等均有顶面、立面、接触阴影和合理朝向；广场、步道与
木栈道增加连续铺装。位置保存在 `data/campus-model/garden-scenes.tsv`，打开同一存档不会随机变化。

- 南门：道闸、读卡器、岗亭等候位、导览牌、排水与星环底座。
- 中央广场：保留开阔轴线，在边缘组织树池、座椅、花境、灯具与方向牌。
- 图书馆：入口台阶和地垫、门前阅读花园、遮阴架、滨水栏杆与柳树。
- 创新与教学区：雨棚、等候座、标本树、浅水池边和学习桌。
- 体育区：看台、计分牌、球车、补水点、围网入口和场边休息点。
- 宿舍生活区：不同组团的红色门前、车架、自行车、包裹架、晾晒与庭院座位。

场景以角色脚点为比例尺，门前保留 12 个地图单位宽的无障碍通道。照片能够确认的浅灰大板铺装、
树干白色保护层与支架、滨水木栏杆、宿舍红色门框、创新楼水景和体育馆南立面被转绘；照片没有
给出精确位置的通用家具与花境是同画风推定，不作为真实设施地图使用。

A Java Swing campus exploration game with building photographs, NPC conversations,
cats, a map, day/night soundtracks and automatic saving.

DKU Online 在 GitHub 上的仓库名为 [Chicken101](https://github.com/gongzhenao02-eng/Chicken101)。开发分支中的 `server/` 提供 Spring Boot 校园频道、活动和在线工作台。桌面端可以独立离线探索，也可以配置同一个服务器地址。首次启动、开发者初始化、验收命令和接口示例见[联网版运行与验收](docs/cloud-campus.md)。

[水庭手记](docs/journal.md)沿用 2.5D 校园与同一套在线账号。浏览器从「今天在昆杜」打开，支持活动更正、入口地图、公告订阅、问答和个人日历。

旧游客档的默认主角为 **Agnes Demille**。本机玩家可以从六位新主角中选择，游客也可以从「我的校园 → 设置」更换角色。
室外的 19 位 NPC（含三位校门保安）各有独立的发型、服饰、配色和随身物件；聊天窗口与消息气泡使用对应人物头像。
人物支持方向变化、行走摆动、跑步与轻微待机动作，保留滑板、跑步和草地阅读等特殊姿态。
造型由本地矢量代码绘制，离线可用，不需要下载人物图片；移动速度、碰撞和存档兼容性保留。

每次进入游戏会自动显示公告，背景为 DKU 校徽，内容为 **Hello DKU**。
点击 **Enter Campus**、右上角关闭按钮，或按 **Enter / Esc** 即可返回校园。
右上角小地图下方的长条按钮包括 **公告、自习空间、校园资源、音乐、Credits、新游戏、日历与论坛**；
随时点击 **公告 · Announcements** 可以重新打开公告。公告显示时暂停人物移动和校园互动。

靠近建筑轮廓 **20 个地图单位**内即可按 **Q** 查看介绍，无需走到问号处。
人物也可在 20 单位内按 Q 对话，附近人物和猫优先于建筑，避免墙边无法对话。
建筑介绍页的照片和文字可以一起上下滚动，标题与关闭按钮固定；
支持鼠标滚轮、方向键、Page Up / Page Down、Home / End。
网页链接和邮箱显示为可点击的超链接，点击后由系统浏览器或邮件应用打开。

## 登录与本机编辑 / Sign-in and Local Editing

从南门欢迎页选择 **创建玩家**，填写本机用户名、昵称和密码，再从青禾、墨宁、榛书、星苒、林越、闻澈中选择主角。「选定并进入校园」会保存档案并开始游玩。以后用同一用户名登录即可恢复继续。选择 **我的校园 → 设置 → 更换主角** 可以原地换角色；从同一页可以返回登录页。游戏包需完整解压，macOS 打开 `ClickMeToStart.command`，Windows 打开 `Start-DKU.bat`，Linux 可运行 `bash run.sh`。需要 Java 17 或更新版本。

**游客进入**仍沿用原游客档。创建玩家时可主动复制游客的地图进度、任务、护照、计划和资源收藏，原档保持完整。**开发者入口**保留账号 **Worthy** 和 `DKU_DEVELOPER_PASSWORD` 环境变量。普通注册只创建本机玩家。

本机资料目录为 Java 用户目录下的 `.dku-explorer`。新账号索引在 `players.properties`，每位玩家的数据位于 `players/<UUID>/`。密码以独立加盐的 PBKDF2-HMAC-SHA-256 哈希保存。注册账号用于区分游戏档案，机器账户可直接访问自己的存档文件。备份前先退出游戏，可以复制整个 `.dku-explorer` 目录。

公告可自定义标题和正文，并在发布前预览。人物页覆盖主角出生点、室内外 NPC、校门保安与社团代表，可改名称和站位。在同一场景走到目标位置后点 **使用我的站位**，或直接填 X、Y。改位置的巡游 NPC 会改为驻留。可以恢复某个角色或公告的内置内容。点 **加入本次修改** 暂存当前角色，再编辑下一位，用 **保存并生效** 发布全部更改。

公告和人物配置保存在当前用户的本机资料夹，游客可看到保存结果。角色权限用于离线桌面版，发布联网版本时须改为服务端身份验证和权限检查。

## 校园步行 / Campus Walk

新游戏从南门步道出发，镜头先向北取景，将地标塔、塔前铺装和玩家一起放进第一屏。沿广场东侧向北，在 Academic Avenue 往东可到 CCTE。靠近人物或建筑时出现一条 **Q** 提示，按 **F2** 可隐藏界面拍照，按 **F2** 或 **Esc** 恢复。

社区中心东楼按官方照片画出大挑檐、嵌套入口和横向玻璃，近处才显示门框、石缝和玻璃反光。共用的西北来光、地面纸纹、屋顶明暗与树影应用于其他已开放区域。树冠会轻摆，树干碰撞保持固定。主场景保留清晰的建筑图像，全图仍显示探索进度。

- [DKU 官方校园相册](https://www.dukekunshan.edu.cn/photo-gallery/)的 Community Center 栏目（尤其 cct-2、cct-3）提供东楼体块、入口与玻璃参考。
- [Perkins&Will 的二期项目页](https://perkinswill.com/project/duke-kunshan-university-phase-ii-campus/)和[刊载的建成摄影及一层平面图](https://www.gooood.cn/en/the-duke-kunshan-university-s-phase-ii-campus-china-by-perkins-will.htm)提供东楼、广场铺装及建筑之间的空间关系。
- [DKU 官方校园地图](https://newstatic.dukekunshan.edu.cn/dkumain/wp-content/uploads/2023/05/24114644/DKU-campus-map-PDF.pdf)和[南入口实景](https://news.dukekunshan.edu.cn/campus-news/first-steps-around-duke-kunshans-stunning-new-phase-2-campus/)提供地标塔、广场及轴线依据。塔前铺装和东楼门框为适应俯视角的转绘；屋顶设备、逐棵树和单盏广场灯在参考资料中缺少定位精度。

## 校园总图细节 / Campus Map Details

地标塔位于图书馆与行政楼之间的昆杜广场南端，新档从广场南侧步道开始。广场西侧补入景观小径，创新楼西侧补入可探访的室外篮球场，北侧校园环路衔接至西侧转弯处。主要建筑维持原有轮廓。布局参照用户提供的标注图与 [DKU 官方校园地图](https://gsi-static.dukekunshan.edu.cn/wp-content/uploads/2025/01/21144607/DKU-Campus-Map-2023.pdf)。

按 **Tab** 查看全图，图例包含停车点、单车停放点、救护车停靠位和集合区。按 **G** 开关参考图的标注层。红虚线描出图中绕行线，蓝虚线暂示南门北向标注。标注层用于游戏内对照。取景、球场配色和西广场小径为游戏绘制，设施图标按所在区域定位。

## 建筑出入口 / Building Entrances

走近带有「建筑名＋方位门」标牌的门，两侧门扇会自动滑开。继续用 **WASD** 或方向键走过门槛即可进楼或回到对应室外入口，远离后门会关上。**Q** 用于建筑介绍和人物互动。

可进入的 24 个建筑场景（含宿舍组团、天文台和湖心亭）共设 72 个出入口，每个场景至少两个。屋内可以从能走到的另一扇门离开，断开的楼翼仍通过室外或院落往来。每个场景设一到两位可对话的 NPC，共 36 位，靠近后按 **Q**。旧存档继续记录室外坐标和探索进度。

| 核对区域 | 一层游戏布局 |
| --- | --- |
| 图书馆 | 东门附近设 IT 服务台，安静一侧设自习室和预约小组空间。参考[校方图书馆平面图](https://library.dukekunshan.edu.cn/floor-plan/)与[校方 IT 服务台说明](https://it.dukekunshan.edu.cn/news-and-maintenance/)。 |
| 学术楼、创新楼、研究院 | 学术楼西门有[会务指南](https://newstatic.dukekunshan.edu.cn/wp-content/uploads/lcc/2025/02/17201815/LCC-2025-Conference-Program-2.pdf)支持。创新楼一层设教室、项目交流和西侧打印区，校方列出的 [IB 2049 设计空间](https://ine.dukekunshan.edu.cn/innovation-lab/appointment/)位于二层。研究院以会客和研究会议为主。 |
| 社区中心 | 西楼为取餐、用餐和邮件领取，东楼以活动接待为主。参考[校方餐饮指南](https://gsi.dukekunshan.edu.cn/campus-life/)及[校园资源目录](https://campus-life.dukekunshan.edu.cn/international-student/life-and-community-overview-and-campus-resources/)。 |
| 本科宿舍、学生公寓、研究生中心、教职住区 | 学生住宿区展示公共客厅、厨房、洗衣等公区，教职区域展示会客门厅。参考[校方宿舍指引](https://newstatic.dukekunshan.edu.cn/mainsite/2026/01/22160640/26.01.16-Phase-2-UG-Residence-Hall.pdf)。 |
| 会议中心、综合体育馆、行政楼、服务楼、访客中心、天文台和湖心亭 | 依次侧重会务、场馆服务和热身、行政接待、后勤接洽、校园导览、观测准备和湖景休息。楼体和用途参考[校方校园总图](https://gsi-static.dukekunshan.edu.cn/wp-content/uploads/2025/01/21144607/DKU-Campus-Map-2023.pdf)。 |

校方资料确认了图书馆东门和学术楼西门的方位。其他新增门、湖心亭西侧回廊、房间隔墙与室内人物是基于建筑用途和动线的游戏布置，实际位置仍待平面图或现场照片核对。

## 校园边界与四条街 / Campus Perimeter

按 **Tab** 查看扩大后的校园地图。街道成闭环，可由公开的北门、南门、西门步行到达。校园边界沿已有的一、二期地块绘制，北边是传是路，南边是杜克大道，西边是武汉大学路，虹祺路在扩展地图的东侧，现有校园与东侧道路之间保留三期规划地块。游戏地图的街宽、围栏和路口是简化绘制。

校门方位参考 [DKU 校区总览图](https://gsi-static.dukekunshan.edu.cn/wp-content/uploads/2025/01/21144607/DKU-Campus-Map-2023.pdf) 和 [校方访校指南](https://newstatic.dukekunshan.edu.cn/admissions/sites/3/2024/10/09093818/Parents-Campus-Visit-Guide-2024.pdf)。虹祺路的位置结合 [昆山市二期批复](https://www.ks.gov.cn/kss/zdxmss/201612/540a56785a0e4a9e9b702fd240e426db.shtml) 和 [DKU 二期校园说明](https://news.dukekunshan.edu.cn/zh-hans/campus-news/first-steps-around-duke-kunshans-stunning-new-phase-2-campus/) 处理。岗亭与保安 NPC 贴着三处校门布置，具体站位和岗亭在门的哪一侧需要现场照片确认。

## 校园建筑与比例 / Campus Architecture

第一批实景更新覆盖图书馆、行政楼、访客中心、社区中心东西楼，以及 Academic Avenue 图书馆旁的一段步道。
建筑外观参考 [DKU 二期校园实景照片](https://news.dukekunshan.edu.cn/campus-news/first-steps-around-duke-kunshans-stunning-new-phase-2-campus/)和 [Perkins&Will 项目照片](https://perkinswill.com/project/duke-kunshan-university-phase-ii-campus/)绘制。行道树按[学术大道实景](https://news.dukekunshan.edu.cn/campus-news/first-steps-around-duke-kunshans-stunning-new-phase-2-campus/)与[校园景观总图和航拍](https://s3-ap-southeast-1.amazonaws.com/uploads.judgify.me/uploads/262629/11912_8ea829693d000b1d3a34f9da89e587f0_1716776534360.pdf)中可辨认的种植带布置。步道的位置参考 [DKU 校园地图](https://newstatic.dukekunshan.edu.cn/dkumain/wp-content/uploads/2023/05/24114644/DKU-campus-map-PDF.pdf)，路面还原了草带和两侧石板步道。沿途通用灯位在此版本中按参考资料重新筛查。
室外人物按 **1.70 米参考人高 / 28.24 米地标塔** 的投影比例绘制。滚动鼠标滚轮可放大观察。地图坐标沿用已有存档。

## 校园资源 / Campus Resources

46 位社团代表分布在校园步道两侧，靠近时显示社团的互动提示。按 **Tab** 打开全图，绿点标出社团站位。走到代表附近按 **Q**，即可阅读根据原表整理的简介。GitHub 构建提供全部 46 个社团的文字介绍和原表链接。另行提供的完整离线包包含 26 个社团的 34 张原表宣传图，多图可在卡片里翻页。
主题明确的社团仍分布在相关地标附近，其他代表在 **CCTE 附近**的步道边。最新招募与联络请查看[学生整理的原始社团名单](https://docs.qq.com/sheet/DTGtNaE9VYWVabGpH?tab=BB08J2)。在 `data/clubs.tsv` 中可以维护数据和宣传图的对应关系。

按 **R** 或点击右侧 **校园资源 · Resources** 打开资源目录，支持中英文搜索与类别筛选。
建筑介绍页和人物聊天页的资源按钮会按当前建筑或人物筛选，关闭后回到原来的介绍或对话。

目录覆盖 **56 项**资源，分为学习与教务、图书馆与创作、IT 与校园系统、住宿与生活、
生涯与活动、健康与运动、餐饮与校园服务、出行与访客八类。可直接查找图书馆楼层图、
开放时间、空间和设备预约，也可查询邮件和包裹、宿舍报修、体育场馆、班车及访校安排。

简介随游戏打包，离线可搜索阅读；官网、预约与登录在系统浏览器中打开，需要网络。
每项记录校方来源和核对日期。`data/campus-resources.tsv` 保存目录、网址与地点关联。
`data/campus-places.tsv` 为 26 个地图地点补充校园指南和校方链接。其中 17 个地点展示本地实景照片，
另 9 个地点展示标有方位的游戏地图示意。学校开放、预约、到访与接驳安排以对应的校方页面为准。

## 自习空间 / Study Spaces

进校园后点击右侧 **自习空间**，或按 **R** 搜索「自习」「1124」「Study Room」并点击 **查看自习空间**。可按安静自习或小组讨论筛选。目录离线可读，校方预约需要联网。

- **1124、2008 图书馆研讨室**需要预约，DKU 学生和教职工可以使用。点 **打开官方预约**，用 NetID 在浏览器登录 EMS，选择 **Library Study Space** 模板，按日期、时段和房号查找。余位和确认结果均以 EMS 为准。空间、账号资格和限制见 [图书馆规则](https://library.dukekunshan.edu.cn/library-spaces/)、[DKU IT 预约权限目录](https://it.dukekunshan.edu.cn/who-can-book-what-rooms/)与 [EMS 操作说明](https://it.dukekunshan.edu.cn/book-rooms-and-workshops-via-ems-web-app/)。核对于 2026-11-29。
- **三、四楼开放长桌**适合安静自习，普通开放座位先到先用，现场的预约标识优先。[图书馆自习空间介绍](https://library.dukekunshan.edu.cn/blog/study-spaces-in-dku-library/)
- EMS 确认后，回游戏点 **我已在学校系统完成预约**，输入北京时间的日期、开始及结束时间。事项进入 **我的校园 → 计划**，显示「个人记录 · 用户自行确认」。重复添加会打开已有记录。学校端预约的修改和取消在 EMS 操作。
- 点 **地图导航 · 到图书馆** 启动楼栋路线并在室外打开全图。按 **Esc** 返回所选空间，再点 **返回** 即可沿路线走。房号以空间详情为准。

## Campus Companion · 我的校园一天

游客可以在首条公告关闭后选「开始第一天」或「自由探索」。右侧「任务」随时可打开，
可同时接受三条故事线，并任选一条追踪。**Tab** 开全图并搜索 Library、图书馆、AB、IB 或 CCTE。
点击地图地点或选择「导航至此」后，沿青绿色路线走，穿过自动门即可进楼或离开。室内目标会继续给出下一段路线。
**Q** 在交谈、座椅、设施及观察点之间选择；在任务角色的对话中点故事话题。
**R** 保留资源目录，其详情可收藏、加入计划或导航；纯线上入口提供官网和收藏。

- **我的校园**包含计划、收藏、护照和设置。可让事项无日期，或设日期和起止时间；默认时区是 Asia/Shanghai，
  修改时区保留当地钟点。可选提前 5、15 或 30 分钟提醒，只在游戏运行时提示，关闭应用期间无推送。
  个人计划不会提交到学校预约系统。可在设置中单独清空当前身份的个人数据。
- **校园护照**共六枚印章，从本版起按游戏中的实际行为记录。**N** 切换游戏中的昼夜。
  **F2** 拍照模式中可预览并导出世界视口 PNG，可附个人短标题、日期和获得过的一枚印章。
- **开发者工作台**的「校园伴侣」页可维护地图互动点、任务文字、兼容目标和印章说明，导入或导出本机配置 ZIP。
  用 **F4** 切换开发者专用导航调试。工作台的更改先暂存，保存验证通过后应用于本机两种身份；
  调试获得的印章只写入开发者档案并显示测试标记。

旧版 `~/.dku-explorer/save.properties` 与开发者地图档继续使用原来的迁移逻辑。
任务、计划、收藏、印章、设置、室内安全坐标和导航目标分别保存在 `companion.properties`
及 `developer-companion.properties`。每类个人档保留最近一次有效备份；遇到更新的个人档版本时会保护原文件。
关闭窗口前检查保存结果。离线可使用全部核心功能；访问官方网页仍依赖网络。

[开发内容和资料边界](docs/campus-companion-content.md) · [验证结果](docs/campus-companion-test-report.md)

## 日历与本地论坛

关闭入场公告后，在室外校园右侧点击 **日历与论坛**。

- **日历**支持切换月份、返回今天和跳转至指定月份（如 `2026-11`）。日期格中的数字表示当天日程数。点击日期查看列表，可新增、编辑、删除日程，也可按标题跨月份搜索。开始与结束时间须在同一天，重叠时可选择是否继续保存。
- **本地论坛**支持按分区与标题查找帖子、只看收藏、发帖、编辑、删除以及管理评论。昵称仅用于本机展示。内容仅保存在当前电脑，不会发送给其他用户。
- 在「活动发布」分区发帖时可关联一条已有日程。帖子与日程详情可以互相跳转，修改日程后帖子展示最新信息。删除日程会保留帖子并解除关联。

共用帖子及原游客／开发者日历仍保存在 `~/.dku-explorer/campus-community.properties`。普通玩家的私人日历和论坛收藏写入自己的 `players/<UUID>/private-calendar.properties`。原有帖子可继续展示已经公开关联的旧活动。新玩家的私人日程不能挂到共用帖子。遇到文件损坏，窗口会显示读取错误并保留原数据。「我的校园」计划仍使用原入口。

## DKU 校园植物手记

登录封面用山茶，校园入口用花园，公告用柳枝，资源用蕨，地图用枫叶。日历用竹，新建用兰，编辑和详情用梅。论坛用菊，帖子和留言用银杏，写帖子用玉兰，收藏用桂花。个人校园手记用荷花，开发者工作台用常春藤、蕨和柳枝区分内容。

插画由应用用 Java2D 本地绘制，配色取自 DKU 校园灵感。所有插画随 JAR 打包。界面沿用系统可用的中文字体。想减少原有动态效果，可打开「我的校园 → 设置 → 减少动态效果」。进入校园后可点「音乐」或按 **B** 开启音乐。

## 快速开始 / Play

需要 **Java 17 或更新版本**。你已有的 JDK 21、25 等均可使用。
这是桌面 Java 游戏，请先下载并解压文件，再在电脑上运行。

### 下载已经打包的版本（无需编译）

1. 打开仓库的 **Actions → Build playable game**，选择有 **DKU-Online-playable** 产物的成功运行。
2. 在页面底部 **Artifacts** 下载并解压。需要生成新包时，有仓库写权限的成员可点 **Run workflow**，勾选 **Upload the playable desktop package for download**，等这次运行完成后再下载。新包保留 7 天，日常自动构建只运行编译和测试。
3. 可以直接运行其中的 `DKU-Online.jar`：

   ```sh
   java -jar DKU-Online.jar
   ```

   也可以解压 `DKU-Online.tar.gz` 使用启动脚本：
   - **macOS：**双击 `ClickMeToStart.command`。
   - **Windows：**双击 `Start-DKU.bat`。
   - **Linux：**在该文件夹中运行 `bash run.sh`。

JAR 已包含所有建筑图片和昼夜音乐，单独移动 JAR 也能运行。
如果系统没有关联 JAR 文件，请使用上面的终端命令或启动脚本。

### 从源码启动（需要 JDK 17 或更新版本）

下载整个仓库（Code → Download ZIP）并解压，保留 `images/`、`music/`、`data/` 等文件夹。

- **macOS：**双击根目录中的 `ClickMeToStart.command`。
  如果提示没有执行权限，在项目文件夹的终端执行：

  ```sh
  chmod +x ClickMeToStart.command run.sh
  bash run.sh
  ```

- **Windows：**双击 `Start-DKU.bat`。
- **Linux：**运行 `bash run.sh`。

首次启动会自动编译并生成 `dist/DKU-Online.jar`；之后启动脚本直接打开该 JAR。
**修改源码后**，用以下命令重新编译并启动，避免打开旧的打包版本：

```sh
java tools/Build.java --run
```

只编译和打包：

```sh
java tools/Build.java
```

无需 Maven、Gradle 或额外 Java 库。构建会检查图片和音乐是否齐全；
缺少资源或编译失败时会停止并显示原因。

## Controls

- Move: **WASD / arrow keys**; run: **Shift**.
- Interact with a nearby place, character or cat: **Q**.
- **F6** focuses the campus menu. Use **Tab** to move between controls. On the map, **Tab** opens the full map.
- **N**: day/night; **B**: music; **F11**: fullscreen; **H**: help.
- The on-screen help lists the remaining map controls. **Esc** closes overlays.

Progress is automatically saved in `~/.dku-explorer/save.properties`, independently
of the installation folder. Closing the game saves progress as well.

## Project layout

```text
Main.java, GamePanel.java, ...   Game source files (at the repository root)
images/                        17 campus photographs
                               DKU emblem for the announcement background
music/                         Daytime and nighttime WAV soundtracks
data/campus-resources.tsv       Offline campus resource directory and official sources
tools/Build.java                Dependency-free compiler and JAR packager
tests/StartupSmokeTest.java     Resource, rendering, save and window startup checks
dist/                          Generated playable package (not committed)
```

Resource loading works from the packaged JAR and from compiled classes beside
the source checkout. The older `assets/images/` and `assets/music/` layout is
also accepted by the resource loader.

## Verification

GitHub Actions builds and checks the packaged game on Java 17 on macOS, Windows
and Linux. The check runs from an unrelated folder to catch missing resources,
decodes every building photo and both soundtracks, renders the game and place
panels, and checks saving using a temporary profile. Linux additionally opens
and closes the real `Main` window under a virtual display.

## Credits

Game authors: Zhen'Ao Gong and Xueyao Jiang.
Campus information and photographs: Duke Kunshan University official website.
Music: *Carefree* and *Dream Culture* by Kevin MacLeod (incompetech.com),
licensed under Creative Commons Attribution 4.0. See the in-game **Credits**
panel for original track links and attribution details.

Announcement emblem source: [DKU official website](https://www.dukekunshan.edu.cn/favicon-192x192.png).

