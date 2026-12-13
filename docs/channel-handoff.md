# 南门 Orbital 与本机内容工作台

本文记录联网后端建立前的桌面移交。Spring Boot 模块已加入同一开发分支。当前两端启动方式、内容发布及测试见[联网版运行与验收](cloud-campus.md)。

## 版本与运行

本次可运行交付为 Swing 桌面端。基线为 `gongzhenao02-eng/Chicken101` 的 `main`，提交 `3176853fc7b144188b717e1da2c020103c523841`。工作分支为 `feature/campus-channels`。仓库指引见根目录 README、`.github/workflows/build.yml` 和 `tools/Build.java`。该提交未包含 AGENTS.md。

干净环境安装 JDK 17 或更高版本，在检出的工作分支根目录执行下面两条命令。已有 JAR 时只需第二条。

```powershell
java tools/Build.java
java -jar dist/DKU-Online.jar
```

通过本地交付的增量 Git bundle 交接时，先克隆 Chicken101，在克隆目录运行以下命令。bundle 需要上面列出的基线提交。

```powershell
git fetch /path/to/campus-channels.bundle refs/heads/feature/campus-channels
git switch -c feature/campus-channels FETCH_HEAD
```

`Main` 打开南门登录页。`LoginPanel` 和 `LocalProfiles` 管理本机注册、选角与游客进度复制。`PlayerSession` 决定存档位置。`OrbitPortal` 按需启动回环 HTTP 服务，入口为 `http://127.0.0.1:4174/social.html?campus=1`。需要保持游戏运行。

| 数据或代码 | 所属范围 |
| --- | --- |
| `images/`、`music/`、`data/`、`dku-online/` | Build 打入 JAR。新增入口使用包内 HTML、CSS、JS。 |
| `dku-online/social.html` | 南门默认打开原版 Space 星图与 Posts。本机帖子使用 IndexedDB 的 `dku-social-posts-v1`。昵称、加入记录、点赞等存于同一浏览器来源的 localStorage。顶部「校园入口」提供在线频道、地点讨论和日历，沿用原有链接绑定。 |
| `web-prototype/app/` | 单独保留的原型副本，桌面资源打包脚本不读取此目录。 |
| `~/.dku-explorer/` | 本机档案、共享本机论坛及配置。注册玩家的私人日程在各自档案目录。旧游客档可在创建本机玩家时选择复制，原档保留。 |
| 正式网站 | 项目维护者确认 DKU Online 的 GitHub 仓库名为 `gongzhenao02-eng/Chicken101`。2026-12-09 使用已连接的 GitHub 账号在该仓库查找 `web-cloud`，匹配结果为空。逐一检查远端 11 个分支的完整文件树，均未发现 Spring 服务入口、Maven/Gradle 构建文件或 SQL 迁移。`sync/fulcrumlica-web-0685a4f` 包含网页原型。本地 Git 对象库中的 33 个提交也未找到对应服务。可从包含 Spring 源码的提交 SHA 或本机目录接续核验服务端基线。 |

## 将现实地点连到已存在的网站讨论

维护者在运行游戏的账号下创建 UTF-8 文件 `~/.dku-explorer/channel-links.properties`。按实际网站填写公开入口地址和永久路径，文件只保存地址。以下是路由测试样本。交付包默认没有绑定，避免向学生展示样本活动。

```properties
origin=https://campus.example
directory=/channels
point.south-gate-space=/topics/23
club.heart=/topics/23
place.library=/channels/library
```

每次点击都会重新读取配置。键使用 `CampusTargets` 的稳定 ID，将首个冒号改为点号。社团 ID 对应 `data/clubs.tsv` 的第一列。更换显示名无需改键。部署域名使用 HTTPS，本机调试支持 HTTP 的 localhost 或 127.0.0.1。路径以单个斜线开头，无查询串。浏览器进入目标网站后使用该网站自己的会话。正式网站负责鉴权、内容和归档状态。

`ChannelEntryTest` 从打包 JAR 实际发起的请求与响应节选如下。302 验证两个入口指向同一地址。目的站讨论的存在性需要服务端验收。

```http
GET /campus/go/club:heart HTTP/1.1
Host: 127.0.0.1:4174

HTTP/1.1 302 Temporary Redirect
Location: https://campus.example/topics/23
Cache-Control: no-store
Referrer-Policy: no-referrer
```

缺少绑定时返回 404 并提供回南门链接。绑定配置读取或校验失败时返回 503。端口冲突时游戏显示重试提示。在线身份、发帖与消息接口仍须在原 Spring 项目上实现。

## 游戏中可编辑的范围

本机工作台使用已有本机开发者登录。运维人员可在 PowerShell 7 的当前进程以 `$env:DKU_DEVELOPER_PASSWORD = Read-Host -MaskInput` 设置本机口令，然后从该终端启动游戏；登录名沿用 `Worthy`。该身份只作用于本机。学生可在南门注册本机账号或以游客进入。

| 类别 | 当前游戏内可编辑 | 待实现 |
| --- | --- | --- |
| 公告 | 标题、正文、玩家视角预览、恢复默认、本机保存 | 在线发布、撤回、按修订已读 |
| NPC 与社团 | 室内外 NPC 显示名、首次对话、站位；社团代表显示名、简介与站位；工作台自动选中附近人物，社团草稿可预览玩家实际使用的卡片 | 在线字段授权、后续对话节点、社团资料链接、跨场景移动、草稿在地图中的朝向及遮挡预览 |
| 任务与互动 | 校园伴侣的任务标题、描述、步骤指引、目标及启用状态，印章名称、提示及地点 | 通用互动提示、双语模板校验和版本目录 |
| 地点、建筑 | 伴侣工作台中的导航点坐标 | 建筑介绍正文 |
| 界面标签、资源卡 | 此版本沿用随包文本和资源目录 | 游戏内编辑 |

在开发者模式走近人物后点「工作台 · 编辑眼前对象」。在人物页修改首次对话或社团简介。坐标可手填或「使用我的站位」。先点「加入本次修改」再切换人物。「按学生视角预览社团卡」读取独立草稿，可点进绑定讨论。点击「保存到本机」才修改 `campus-content.properties`。保存前沿用室内外碰撞、出生点与入口校验。本机存储沿用原格式，旧文件缺少人物文字时使用原对白或简介。

## 演示与验证

1. 游客从南门进入星环，用 Tab 和 Enter 选择「问组织者」。进入 CCTE 对应社团的资料卡再选「问组织者」。配置同一实际永久链接后，两个入口在浏览器中打开同一地址。切回游戏继续原地探索。
2. 在 Orbital 的常规列表输入「图书馆」。缺少绑定时从说明页返回南门。游戏内的图书馆卡同样提供「问这里的人」。
3. 本机开发者改一条公告、一位 NPC 的首次对话和一段社团简介。先看社团草稿预览，再保存并重新从游戏卡片与对话查看。将坐标改到无效区域，验证原配置保留。

Windows 验证环境使用 JDK 工具和实际 Swing 窗口。以下命令从源码目录复测。浏览器测试额外需要 Node、可解析的 Playwright 包及其 Chromium，已安装 Edge 时可设置 `$env:DKU_TEST_BROWSER='msedge'`。

```powershell
New-Item -ItemType Directory -Force build/tests | Out-Null
javac -encoding UTF-8 -cp dist/DKU-Online.jar -d build/tests (Get-ChildItem tests/*.java).FullName
$cp = 'dist/DKU-Online.jar;build/tests'
java -cp $cp ChannelEntryTest
java -cp $cp DeveloperModeTest
java -cp $cp PlayerEntryWindowTest
node tests/channel-entry-browser.cjs
```

Windows 工作流列出的 29 个 Java 检查在隔离目录执行。首次运行有一项失败：图书馆铺砖的测试点仍引用外移前的位置。根据仓库的校准参数修正采样并保留原有断言，复测通过。另行运行了 PlayerEntryWindowTest 和 Edge 双上下文测试。社团宣传海报属于可选外部资源，本次干净构建中数量为零。

| 验收项 | 已运行的验证 | 仍待验证 |
| --- | --- | --- |
| 01、02、06 | 真实 Swing 窗口自动化验证本机注册、错误口令、切换账号及私密计划隔离。开发者测试覆盖游客拒写及两类本机存档。 | 服务器 D/A/B/C、游客登录回原帖、撤权、移交 |
| 03 | 自动验证公告、社团介绍、首句对白的本机保存与读取、草稿隔离、保留对话选项及无效位置拒绝 | 在线发布、恢复、并发冲突及受限导入 |
| 04、05 | 既有本机论坛、日历和引用持久化回归 | 线上实时消息、延迟、断线补读、问答、附件及治理 |
| 07 | 真实 Edge 内核的两个独立浏览器上下文验证两个入口指向同一测试 URL | 真实活动改期、唯一更正及个人日历同步 |
| 08 | 自动验证六角色、南门星环、楼门通行、原有本机论坛、46 个社团信息卡和图片失败恢复。实际 Swing 窗口跑过南门到图书馆、室内换角和重启。浏览器自动化覆盖键盘、360 像素视口搜索、焦点与空状态返回。 | 旧线上库迁移备份恢复和跨设备回归，人工流畅度验收 |
| 09 | 桌面启动命令、本机入口协议与测试样本如上 | Spring 启动命令、正式 API、线上账号初始化、服务端迁移脚本 |

## 后端接续条件

需要可读取的 web-cloud 检出、含此分支的 Git bundle 或源码归档，以及经脱敏的旧库副本用于迁移演练。取得源码后先核对 Spring Security 的旧 ADMIN 入口、密码编码、会话和迁移版本。首次 DEVELOPER 应由受控命令明确指定账号 ID，旧 ADMIN 的全站权限需逐项复核并转为按 NPC、字段授权。实际库表、备份及恢复命令须依据查到的数据库引擎和迁移工具补齐。此版本没有对服务器或旧库执行迁移。
