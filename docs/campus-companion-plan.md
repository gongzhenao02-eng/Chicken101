# Campus Companion 实施记录

基线是 Java 17 Swing 游戏。工作区源文件已存在且本地 Git 没有提交历史，以现有文件为准增量修改。复用 GamePanel、CampusWorld、CampusDoors、BuildingInterior、ResourcePanel、ChatSidebar、ContentEditor 与 Build.java。访客原档 save.properties、开发者原档 developer-save.properties。已有地图双击式探索功能、Q 交互、E 门确认和独立角色档。新增个人数据单独持久化以兼容原档字段和旧地图迁移。

先固定地点、楼翼场景、门和资源的引用，使用既有 NPC、社团 ID。依次接通图书馆资源、异步路径、门与 IT 对话事件，再扩充三条故事、计划、收藏、护照、座位、工作台和导出，由真实游戏动作及隔离档案验证。现实位置及学校规则保留既有校方出处，任务点及布局注明游戏设定。

风险包括跨楼翼通行、室内家具狭窄通道、移动 NPC 改变瞬时通行状态、兼容旧档及个人操作遮罩。路径使用游戏碰撞并重新规划，建筑入口由可达路径决定。
