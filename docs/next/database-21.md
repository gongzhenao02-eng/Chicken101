# 21 · 隔离迁移和恢复

2026-12-15 · Spring Boot 3.5.16，OpenJDK 21.0.13.1。开发入口仍为 H2 文件，服务启动见联调包 README。现有 V1 至 V9 未改字节。V1 账号、频道、成员、活动和讨论，V2 图片，V3 私密旧档，V4 公告、订阅、问答与幂等，V5 语言，V6 入口草稿，V7 活动代表，V8 玩家绑定与导入，V9 报名、私人计划、提醒及社团。导出白名单 44 张业务表，含审核和历史。保留 submitted.token 的业务幂等 UUID。HTTP 登录会话、CSRF、房间票和内存在线状态不导出。导入不移植 Flyway 历史，目标空库独立跑原迁移，入口锁由 V6 生成。

## 只在脱敏副本操作

1. 暂停写入，停服并复制整个 var 到受保护目录，另留只读原档与校验值。数据库及导出包含哈希、私人笔记和图片，脱敏在复制前完成。工具不负责自动脱敏。独立的受控存储保管 SHA-256 和备份，禁止提交或上传测试数据。
2. 在全新的隔离工作目录指定三个绝对路径。SOURCE_BASE 指向副本中不含 .mv.db 的库名，ARCHIVE 指向不存在的备份文件，TARGET_BASE 必须是另一个新库名。H2 用户 campus，密码仅通过 DKU_DB_PASSWORD 注入。先用 bash tools/db/run.sh check 自测，再运行以下命令。

```bash
bash tools/db/run.sh export "$ARCHIVE" "$SOURCE_BASE"
bash tools/db/run.sh restore "$ARCHIVE" "$TARGET_BASE"
```

3. 仅限 V9。校验摘要、结构及空库后按依赖顺序写入，自引用讨论先插入再回填。时刻按 UTC 瞬时值比较，二进制按原始字节编码，完整表规范排序后比对。保留主键和所有者。重设 identity 与 queue_order。工具全量载入内存，需事先按脱敏库估算容量。H2 的 DDL 可能隐式提交，序列或切换阶段失败须隔离失败库，从已验快照恢复到另一新路径。没有逐行断点续传，检查点为整份只读快照。
4. 用独立新服务检查四账号权限、组织者交接、附件、收藏及跨日事件。切换前须再次停写并复核增量。切换后若零新写入可回到原服务和原库；若产生写入，冻结两端、各留完整快照，以账号和业务幂等键、版本和审计记录核对新增、删除、权限及二进制附件，补录后重新验收。未核对完不得把流量直接切回旧库。最长恢复时间、允许损失量及签字人待项目方确认。

## PostgreSQL 候选路径

用 Maven 重新构建，不能用本次离线依赖层制作的 H2 联调包。tools/db/dialect.py --check 检查隔离迁移文件与原始版本机械转换的一致性。替换 BLOB、CLOB，增加 locate 函数。Postgres.java 在 JDBC 预编译路径处理 KEY、dateadd、队列序列和时区。SQL 适配只覆盖现有语句，新增 MERGE、命名参数映射、空值唯一性、大小写和时区须在实际 PG 上验证。

仅提供 DKU_PG_URL、DKU_PG_USER、DKU_PG_PASSWORD 变量名。测试 URL 限回环数字端口和全新 pond_test 库。先在隔离环境运行 mvn -B -f server/pom.xml package 和 bash tests/pond/probe.sh。探针写入测试样本并验证启动，不要复用目标。实际演练在另一新建空测试库运行 bash tools/db/run.sh postgres "$ARCHIVE"。启动用 java -jar server/target/dku-campus-1.0.0.jar --spring.profiles.active=postgres。此配置要求非空密码与安全 Cookie，登录需 HTTPS。本机无 PostgreSQL 进程、驱动和 Maven 可执行文件，PG 迁移与登录均未实测。

## 实测和持续集成

- db.log 的 H2 新库重复迁移、故障回滚、全表恢复及验证耗时 60 ms。新 ID 为 84、队列为 103，拒绝非空与损坏备份。restore.log 的应用样本恢复与校验 107 ms，四个测试账号可登录，非成员访问私密频道被拒，原文件 SHA-256 不变。这些耗时不含建库和服务重启。
- upgrade.log 为第 09 版测试库升级至 V9 的九组断言，覆盖附件失败回滚、权限、改址、取消及交接。race.log 的 50 个并发注册请求产生 10 个确认、40 个候补，50 次重试无重复，两次退出顺序递补。
- 核对 [主分支运行 49286735751](https://github.com/gongzhenao02-eng/Chicken101/actions/runs/49286735751)，三平台构建成功，runner 2.338.2 日志提示 setup-java v4 弃用及 punycode 警告。现有两个工作流固定 checkout 6、setup-java 5、setup-node 6、setup-python 6、上传 6、下载 7 对应的 Git 提交。新增只读数据库任务，隔离服务、四账号 Chromium、Godot 软件截图和候选包验证。已解析 YAML，没有推送或运行新远程工作流，警告是否消失待核验。

完整命令见 tests/pond/README.md。无数据库回退需求时按 status.md 创建旧工作树。数据库回退遵循上面的停写与对账步骤。
