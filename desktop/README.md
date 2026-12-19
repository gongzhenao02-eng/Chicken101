# 经典 Java 桌面端开发指南

[返回项目首页](../README.md) · [Java 源码](src/) · [构建脚本](../tools/Build.java) · [自动化检查](../.github/workflows/build.yml)

## 启动与构建

安装 JDK 17 或更高版本，在**仓库根目录**执行。修改代码后用下列命令重新打包并打开 Swing 窗口。

```sh
java tools/Build.java --run
```

只打包时执行 `java tools/Build.java`。生成的 `dist/DKU-Online.jar` 可用 `java -jar dist/DKU-Online.jar` 运行。[run.sh](../run.sh)、[macOS 启动器](../ClickMeToStart.command) 和 [Windows 启动器](../Start-DKU.bat) 会优先运行已有 JAR。

## 按功能找代码

| 要改的功能 | 从这些文件开始 |
| --- | --- |
| 窗口、登录与游戏循环 | [Main](src/Main.java) 创建窗口，[LoginPanel](src/LoginPanel.java) 选择身份，[GamePanel](src/GamePanel.java) 更新并绘制场景 |
| 移动、碰撞与寻路 | [Input](src/Input.java) 记录按键，[Player](src/Player.java) 处理移动，[CampusWorld](src/CampusWorld.java) 判断室外阻挡，[NavigationService](src/NavigationService.java) 规划路线 |
| 进出建筑 | [CampusDoors](src/CampusDoors.java) 定义门位，[AutomaticDoors](src/AutomaticDoors.java) 检测穿门，[BuildingInterior](src/BuildingInterior.java) 管理室内布局 |
| 地图和视角 | [CampusGeometryData](src/CampusGeometryData.java) 读取楼体轮廓，[ModelCoordinateMapper](src/ModelCoordinateMapper.java) 转换坐标，[ObliqueTiles](src/ObliqueTiles.java) 绘制斜俯视瓦片，[StreetScene](src/StreetScene.java) 绘制行人视角 |
| 对话与任务 | [NPC](src/NPC.java)、[DialogueLibrary](src/DialogueLibrary.java)、[CampusQuests](src/CampusQuests.java) |
| 本机档案与手记 | [LocalProfiles](src/LocalProfiles.java)、[PlayerJournal](src/PlayerJournal.java)、[JournalStore](src/JournalStore.java) |
| 地点照片与音频 | [GameAssets](src/GameAssets.java) 优先读取包内资源，[PlaceInfoPanel](src/PlaceInfoPanel.java) 展示地点，[BackgroundMusic](src/BackgroundMusic.java) 切换昼夜音乐 |

## 改动前留意

- `desktop/src/` 沿用 Java 默认包。构建脚本只枚举这一层的 `*.java`。新增类放在同一层，无需声明 `package`。在 IDE 中将此目录设为源码根，入口类为 `Main`。
- Web 和 Godot 的 [3D 角色生成脚本](../tools/cast/roster.py) 直接解析 [PlayableAvatar](src/PlayableAvatar.java)、[CharacterDesign](src/CharacterDesign.java) 和 [ClubRepresentative](src/ClubRepresentative.java) 的源码。改名、调整外观字段顺序或改写初始化表达式时，同步检查脚本中的路径与匹配规则。
- [3D 构建脚本](../tools/native/build.py) 也读取 [建筑轮廓](../data/campus-model/plans.tsv)、[设施坐标](../data/campus-model/furniture.tsv) 和 [图书馆铺装参数](../data/campus-model/library-paving.properties)。修改共享数据后，请按首页说明复验 Web 和 Godot。

## 验证桌面端

在仓库根目录用 Bash 编译并运行以下检查。Windows 上将 `-cp` 引号内分隔两个路径的冒号换成分号。

```sh
java tools/Build.java
javac -encoding UTF-8 -cp dist/DKU-Online.jar -d build/tests tests/*.java
java -cp "dist/DKU-Online.jar:build/tests" StartupSmokeTest
java -cp "dist/DKU-Online.jar:build/tests" BuildingEntranceTest
java -cp "dist/DKU-Online.jar:build/tests" ModelRegistrationTest
```

[启动检查](../tests/StartupSmokeTest.java) 使用临时用户目录验证照片、音乐、绘制与保存。有图形桌面时可在命令末尾加 `--window`，检查访客进入和关窗保存。[入口检查](../tests/BuildingEntranceTest.java) 覆盖门位可达性和室内外切换，[地图检查](../tests/ModelRegistrationTest.java) 覆盖坐标转换与通行区域。
