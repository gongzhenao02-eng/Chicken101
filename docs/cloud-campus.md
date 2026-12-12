# DKU Online 联网版

此版在 Chicken101 的 `feature/campus-channels` 分支内实现。桌面基线为 `3176853fc7b144188b717e1da2c020103c523841`，Spring 后端是在既有仓库中新增的 `server/` 模块。它从仓库的真实地图、NPC、社团、资源和任务目录初始化资料。频道、活动、账号和学生内容从空库开始。

## 两端启动

从仓库根目录运行，需 JDK 17 或更新版本与 Maven。

```powershell
mvn -f server/pom.xml package
java -jar server/target/dku-campus-1.0.0.jar --server.address=127.0.0.1
```

浏览器打开 `http://127.0.0.1:8080`。在另一个终端运行桌面端。

```powershell
$env:DKU_SERVER_ORIGIN = 'http://127.0.0.1:8080'
java tools/Build.java
java -jar dist/DKU-Online.jar
```

南门、地点和 NPC 的讨论链接默认使用服务端绑定。如果本机已有 `~/.dku-explorer/channel-links.properties`，它会优先提供讨论地址。多设备访问可使用同一 HTTPS 源，从各设备启动桌面端时使用同一个 `DKU_SERVER_ORIGIN`。Spring 默认使用文件数据库 H2、Flyway 版本迁移和 Spring Security HTTP 会话。桌面本机账号与浏览器在线身份各自登录，本机口令无法修改数据库角色。

## 首次初始化和演示

1. 在网页创建四个测试账号 D、A、B、C，注册页只会建立 USER。在工作台用昵称查找账号。退出服务后，在第一次启动使用的同一个工作目录运行以下命令。参数是刚注册的 D 的用户名。

   ```powershell
   java -jar server/target/dku-campus-1.0.0.jar --promote-developer --account=dku-dev
   java -jar server/target/dku-campus-1.0.0.jar --server.address=127.0.0.1
   ```

2. D 在工作台的「维护校园资料」中创建两个频道，把所有权交给 A、B。选择 `club:heart` 并授予 A 的 `text` 字段权限。D 在工作台可给 `notice:campus` 添加正文并将状态设为 `PUBLISHED`。
3. A 在活动日历创建一场公开活动，再在话题分区发布引用该活动 ID 的帖子。D 将 `point:south-gate-space` 和 `club:heart` 都绑定到该帖子及其分区。图书馆入口使用 `place:library`，可以指向话题分区而不指定帖子。
4. 进入南门星环，浏览校务公告和「问组织者」。在帖子中写下问题后点登录，以 C 身份回来继续。A 用独立会话回复。A 修改活动时间、集合门口或状态，查看原帖、C 的活动收藏和自动生成的更正记录。
5. 游戏中用本机开发者工作台起草公告，点「全校公告 · 浏览器确认」，输入 D 的在线用户名。浏览器以 D 登录，核对差异再确认。桌面端会显示处理结果。草稿确认窗口为五分钟。地点门卡可用下拉框高亮门口，社团手记按 Esc 回到原对话。浏览器遵循系统的减少动态效果设置，桌面端也可加 `-Ddku.reduceMotion=true`。

## API

| 功能 | 路由 |
| --- | --- |
| 在线账号与权限 | `GET /api/me`、`POST /api/register`、`POST /login`、`POST /logout` |
| 校园资料、版本和字段授权 | `GET /api/official`、`GET /api/official?edit=true`、`POST /api/official/batch`、`GET /api/official/{id}/history`、`POST /api/official/{id}/restore`、`PUT /api/official/grants` |
| 地点入口和频道目录 | `GET /api/bindings/{target}`、`GET /api/channels`、`GET /api/channels/{id}` |
| 话题和回复 | `GET /api/entries/{id}`、`POST /api/rooms/{id}/entries`、`POST /api/entries/{id}/action` |
| 实时与补读 | `GET /api/rooms/{id}/stream`、`GET /api/rooms/{id}/entries?after={id}`、`PUT /api/rooms/{id}/read` |
| 活动与个人收藏 | `GET /api/events`、`GET /api/events?mine=true`、`PUT /api/events/{id}`、`PUT /api/events/{id}/save` |

写请求使用同一会话的 `GET /api/me` 返回的 `csrf` 值作为 `X-CSRF-TOKEN` 请求头。登录使用表单格式，其他常规写请求使用 JSON。发送消息时生成 `clientId` UUID，并在重试时重用。SSE 发送变更通知，客户端随后请求当前有权限读取的条目。这个请求在端到端测试的数据中可执行。

```http
GET /api/bindings/club:heart HTTP/1.1

HTTP/1.1 200
Content-Type: application/json

{"target":"club:heart","room_id":2,"entry_id":1}
```

## 数据和验收

默认数据库文件为 Spring 启动目录下的 `var/campus.mv.db`。停止服务后复制整个 `var` 目录到备份目录。恢复演练可以在另一个目录使用同一个 JAR 和备份副本，避免覆盖现用数据。Flyway 会从数据库里记录的版本继续。

旧记录拥有者可以在「我的资料 → 导入和查看我的旧记录」选择备份、预览项目并确认导入。桌面端可使用已另存的 `campus-community.properties` 或 `private-calendar.properties`。旧 Orbital 的帖子页提供「导出本机帖子备份」，仅导出 IndexedDB 中自己设备保存的帖子。导入保留旧 ID、作者显示名、时间、评论、收藏和日程关联，原文件及浏览器原记录仍可用。导入的日程也能从个人日历打开。副本属于确认导入的账号，原帖不会自动发布到频道，旧作者昵称也不会变成线上身份。重复上传同一批旧 ID 会跳过已归档项目。演练使用旧格式的测试副本，不涉及实际学生档案或旧线上账号。

端到端测试使用打包后端、临时文件数据库、随机密码及真实的 Edge/Chromium 浏览器会话。安装 Playwright 后从仓库根目录运行下面的测试。用本机 Edge 时将 `DKU_TEST_BROWSER` 设置为 `msedge`。

```powershell
node tests/cloud-browser.cjs
```

准备好桌面 JAR 并编译桌面测试后，将 `DKU_TEST_DESKTOP_PORTAL` 设为 `1`。测试会用打包的 Orbital 打开本次临时 Spring 实例的全校公告。

测试覆盖四个账号、游客草稿、CSRF、频道主移交、禁言、举报升级、图片权限、采纳的回答撤回、无效站位、发布冲突、授权撤回、游戏公告浏览器确认和文件副本恢复。桌面回归覆盖本机论坛、图书馆进出、门口选择、CCTE 社团卡及分层 Esc。生产界面从实际授权和记录读取内容。

桌面在线公告会在后台刷新并保留上次成功读取的副本。NPC 发布内容进入该副本后，新开桌面会话会载入室外 NPC 更新，进入室内场景时会载入室内 NPC 更新。

连续桌面路线使用 `PlayerEntryWindowTest`：从南门沿可走路径到图书馆，按 Q、选择门口、按 Esc 回到地图，继续步行至 CCTE 社团代表，打开手记并逐层返回。使用测试命令的截图参数可保留各页证据。物理双设备网络验收按项目维护者要求跳过，实时消息仍以本地独立浏览器会话验证。
