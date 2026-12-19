# DKU Online · 校园漫游与外景建模

**Chicken101** · [启动校园](#启动校园) · [开发导航](docs/) · [V52 外景导出](docs/alignment52.md) · [校园校准](docs/campus-calibration/) · [Chicken201](https://github.com/gongzhenao02-eng/Chicken201)

<img width="32%" alt="湖心亭" src="dku-online/src/native/gallery/01.webp"> <img width="32%" alt="学术楼" src="dku-online/src/native/gallery/04.webp"> <img width="32%" alt="田径场" src="dku-online/src/native/gallery/14.webp">

在昆山杜克大学的数字校园里自由漫步，寻找教室、参加活动、记录校园手记。本仓库保留 Web、Godot 与经典桌面端，另提供 [V52 七组外景](tools/native/export52.py) 的独立导出工具。需要导览 NPC 或查看 V58 校园整合进度，请到 [Chicken201](https://github.com/gongzhenao02-eng/Chicken201)。

## 启动校园

从 Git 克隆的仓库根目录执行命令。3D 构建使用 Python 3.12、Node.js 24、Pillow 和 NumPy。首次运行请在 Python 虚拟环境中执行 `python3 -m pip install Pillow==11.3.0 numpy==2.3.5`。

| 体验 | 运行命令 | 打开位置 |
| --- | --- | --- |
| 浏览器 3D 漫游 | `bash tools/native/launch.sh web` | [本机 8092 端口的校园](http://127.0.0.1:8092/native/)，保持终端开启 |
| Godot 3D 应用 | `bash tools/native/launch.sh app` | 需可执行的 `godot` 命令，生成工程在 `build/native/app/` |
| 经典 Java 桌面版 | `java tools/Build.java --run` | JDK 17 或以上，[桌面端指南](desktop/) |

已下载独立网页包时，解压后在包含 `Start-DKU.cjs` 的目录运行 `node Start-DKU.cjs`，访问终端显示的网址。已下载桌面 JAR 时，运行 `java -jar DKU-Online.jar`。账号、同步与多人功能另需配套服务端。

## 开发入口

| 工作内容 | 源码与数据 |
| --- | --- |
| 校园建筑、植被、门位 | [场景生成](tools/native/) · [共享校园数据](shared/campus/) · [入口登记](shared/doors/) |
| Web 与 Godot | [TypeScript](dku-online/src/native/main.ts) · [GDScript](godot/native/campus.gd) · [共享数据](shared/) |
| 导出外景模型 | [V52 独立导出](tools/native/export52.py) · [几何与材质](tools/native/alignment52.py) · [往返测试](tests/native/export52_test.py) |
| 角色与动作 | [角色生成](tools/cast/) · [动作与肖像](shared/cast/) |
| 论坛、频道、服务端 | [论坛界面](dku-online/forum/) · [频道](dku-online/channels.js) · [Spring Boot](server/src/main/) |
| 经典版与校园资料 | [Java 源码](desktop/src/) · [地点与社团](data/) · [图片](images/) · [音乐](music/) |

### 导出七组校园外景

在根目录运行 `python3 tools/native/export52.py build/study52 --split`。打开 `build/study52/DKU-V52.glb` 查看共用坐标，或从同目录选取七个独立模型。导入已有场景前先查重。此命令与常规客户端构建分开执行。

## 验证与交接

修改 3D 场景后运行 `bash tools/native/verify.sh`。先看[构建与检查说明](docs/)，再选择对应模块的测试。双端构建会生成 `dku-online/native/` 与 `build/native/`，请在源码目录修改。独立包名称中的 `26` 是兼容旧脚本的编号。

[玩家手册](docs/next/DKU-Online-Manual.txt) · [自动化检查](https://github.com/gongzhenao02-eng/Chicken101/actions) · [待合并工作](https://github.com/gongzhenao02-eng/Chicken101/pulls) · [历版说明](docs/history/)

## 制作与授权

Zhen'ao Gong、Xueyao Jiang 开发。校园资料及照片来源包括昆山杜克大学官网。[校徽来源](https://www.dukekunshan.edu.cn/favicon-192x192.png)。音乐 *Carefree* 和 *Dream Culture* 由 Kevin MacLeod 创作，采用 [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) 授权。原曲链接与完整署名见游戏内 Credits 及[历版说明](docs/history/)。
