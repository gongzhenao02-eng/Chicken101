# DKU Online 第 03 步 · 入校语言与全端本地化

2026-12-15，分支 `feature/language-03`。从第 02 步 `93e570b` 延续，研究基线 `103332b`。实现提交 `142b8bd`、`c199710`、`f8ff99c`。本地候选，尚未完成图形验收。保留现有启动入口，没有发布、推送、合并或触及正式数据库。

## 先体验

将 DKU-Web-03.zip 解压，在含 index.html 的目录运行下方命令。浏览器打开 http://127.0.0.1:4173/native/ 。直接打开文件会缺少模块和离线缓存。第一次联网完整加载后等到离线包校验成功，再测试断网。在线账号、实时讨论和公告服务需要另外启动 Spring Boot。

```sh
python3 -m http.server 4173 --bind 127.0.0.1
```

使用 Godot 4.7.2 导入 DKU-Godot-03-project.zip 解压后的 project.godot 并按 F5。也可用同版本引擎运行 `godot --main-pack DKU-Native-03.pck`。PCK 是资源包。尚未导出独立桌面安装程序。网页和 Godot 漫游均不依赖 Java 绘图。

验证顺序建议用两个全新的浏览器配置分别选中英文，再用已有游客存档试升级。Tab 开地图，用“图书馆”搜索，切到英文，选择 Library east entrance。进入手记写下未保存的计划，切换语言、关掉面板再返回。在另一窗口打开 /social.html?campus=1，进入 Posts，输入含中文的草稿并切换语言，检查输入、文件、读屏焦点和提交次数。地图直达链接为 /native/?target=door%3Alibrary-east-1ujcrvu 。线上活动仅用隔离库内的有效 ID，打开 /#event/ID 后跟随入口链接到地图。公开页面提供非模态选择条。

## 恢复与复验

第一条恢复命令为 `bash tools/native/verify.sh`。需 Python、Pillow、Node 24 及 Godot 4.7.2。若通过增量 bundle 取回代码，先在已含 103332b 的 Chicken101 仓库里验证并新建独立工作树。已在本分支的工作区无需导入。

```sh
git bundle verify Chicken101-language-03.bundle
git fetch ./Chicken101-language-03.bundle refs/heads/feature/language-03
git worktree add --detach ../Chicken101-03 FETCH_HEAD
cd ../Chicken101-03
bash tools/native/verify.sh
```

服务端使用独立临时库跑测试。下面的 Maven 命令在有 Maven 的开发机或 CI 生成依赖包。只在隔离测试配置启动新版服务，旧版 JAR 不能提供新增路由。

```sh
mvn -B -f server/pom.xml package
bash tests/language/server.sh
java -jar server/target/dku-campus-1.0.0.jar '--spring.datasource.url=jdbc:h2:mem:language03;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1'
```

图形复验在提供 Chromium 的主机进行。在解压的静态包根目录启动上面的 4173 服务，在源码仓库根目录使用 Playwright 执行下面命令。CI 脚本在 .github/workflows/native-candidate.yml。录制仅使用隔离配置。

```sh
NATIVE_BASE=http://127.0.0.1:4173/ node tests/native/browser.cjs
```

## 已运行的检查

- 内容版本 campus-3-21d120ee22e4abea，校园 schema 2，游客存档 v2，Godot 本机语言偏好 v1，Flyway V5。构建环境 Python 3.12.16、Node 24.24.0、Godot 4.7.2、Java 21。
- 在 c199710 运行 bash tools/native/verify.sh，退出码 0。72 门、25 场景、282 目标。Web 与 Godot 各 141 组运动回放，均无门点错误。67 个异门出口通过，继承的 5 个独立通行区仍无第二出口。本轮未更改门坐标或 ID。两端压缩包 CRC、校园清单、背景和网页派生词库核对一致。
- Godot 冷启动先出现语言页，直接退出无泄漏报错。无头测试点击中文按钮，切换英文和中文，检查门名、位置、搜索词、未提交计划、偏好、未读三种形式、音频、奖励和损坏存档保护。工程与 PCK 均输出 READY、2904 个网格节点和两处铺装 UV2 修正。仍有 4 条既有 glTF 多 UV 材质警告，肉眼效果待验。
- Python 审查和 Node 测试通过。1,421 对双语消息、同数的 40% 加长伪本地化字符串、21 个脚本语法通过。包含跨月、美国夏令时、别名、无效链接、偏好冲突、存储拒绝、4,500 字符作者译文与撤回保护。离线测试使用 Service Worker 模拟环境。f8ff99c 增加的入口 DOM 模型测试单独通过，审核脚本在最后一次在线界面改动后重跑通过。模型验证状态，不提供真实浏览器画面。
- bash tests/language/server.sh 通过。本机没有 Maven，利用既有 Spring Boot 包提供依赖，以 JDK 编译器模块重新编译当前全部服务端主源码，使用 H2 内存库从 V4 插入两个旧账号再升 V5，第二次迁移执行 0 项。验证账号隔离、重复设置、访客拒绝、拒绝指定其他账号、无效语言和不完整译文。这些是控制器和数据库测试，没有经过 HTTP 登录或 CSRF 全链路。
- git diff 93e570b --check 通过。测试记录位于 build/verify03.log、build/server03.log、build/browser03.log 和 build/native/ 下的 cold、smoke、gate、language、desktop、pck、replay、replay-godot、save、offline 日志。交付包 evidence 目录保存副本。

## 文案维护与数据边界

- 入口和基础消息在 shared/language/messages.json，线上及页面文案在 pages.json，名称、别名和已提供介绍在 targets.json。数组顺序固定为简体中文、英语。已有 online 和 shell 键保持不变，新增键使用功能域和用途命名。不要以当前译文为持久 ID。所有变量写作 {name}，两个版本需同名且数量一致。
- 任务、收藏、地图实体与动作由 tools/native/locale_catalog.py 和 build.py 在构建时合并。修改后执行 `python3 tools/native/build.py`、`python3 tests/language/audit.py` 和 `node tests/language/check.mjs`。提交源表及 dku-online/design/words.js。不要手改生成物。Godot 在 godot/native/language.gd 安装两份 TranslationServer 资源。
- dku-online/design/language.js 管理本机选择、账号选择、组合输入和消息格式。静态页面只在作者 HTML 解析后、动态脚本前采集固定标签。不得对用户文字做批量替换。Web 漫游见 dku-online/src/native/main.ts，桌面见 godot/native/campus.gd。设置同步调用 PUT /api/me/language，只用会话身份。wj.lang 是访客偏好，wj.lang.user.加账号 ID 是该账号的本机偏好。退出恢复访客语言。Godot 本机偏好 user://language-v1.txt 单独保存。测试清除首选页只移除相应语言项，保留存档和浏览器其他数据。
- 线上公告可标原文语言，填写另一语言的标题、摘要和正文。服务端沿用原稿及修订历史的总长度上限。没有配套译文时保留原文。用户帖子、用户名、账号、私信和草稿不经翻译。活动时间使用 Asia/Shanghai，系统变更标题使用事件原名。旧公告无需批量重写。
- build/native/pages-03.tsv 按来源模块列出键和对照文本，glossary-03.tsv 列出实体与别名，pseudo-03.tsv 是仅开发可用的加长样本。review-03.tsv 的 17 条标记由语言名、旧入口源字符串、搜索正则和既有中文深链等构成，不能解释为已知漏译总数。审查未覆盖全部动态英文、第三方页面、图片内文字或服务端的所有错误详情。
- dku-online/design/watercourt.png 为本轮生成的原创南门湖景插画，1672 × 941，3,003,372 字节，构建预算 3,200,000 字节。只用作主题背景，没有引用外部照片。没有校方授权背书或地理测绘含义，也不作为运行截图。

## 待验收与回退

本机缺少 Playwright Chromium 可执行文件，独立图形显示服务也无法启动。无真实浏览器、读屏、触屏、真机 IME、窄屏 200% 放大、动画录像或桌面图形截图。Linux 只测了无头工程和 PCK。macOS、Windows、手机和原生安装包均未测试。原生离线体验与账号在线服务是独立入口，未验证跨来源同步。旧版演示聊天、资料页、部分动态筛选、拼装提示、图片文字、导出及后台返回细节仍需逐页校对。作者双语编辑已接入公告，普通帖子维持原文。完整 HTTP 服务联调、网络重连、上传中切换、真实聊天保存和旧玩家全流程需在隔离环境补测。未运行远端 Actions。

回退客户端可在原仓库执行 `git worktree add --detach ../Chicken101-before-03 93e570b`，从该目录使用第 02 步命令。现有主分支、上线入口和旧归档均保留。数据库 V5 只增加允许为空的列。不得删除列或改写迁移历史。若后续测试库已升级，旧服务请连接升级前的独立备份。下一轮先补图形和在线验收，再决定是否切换正式入口。
