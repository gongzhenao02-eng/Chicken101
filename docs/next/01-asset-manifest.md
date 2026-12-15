# 第 01 项视觉资产清单

## 原创可编辑资产

下列源图形全部由本轮在 `design/paths.json` 以 SVG 路径形式原创绘制，归本项目使用。`design/build.py` 生成 Web SVG、Java PNG 图集和 Godot 资源。

| 分类 | 资产 | 源尺寸 | 派生尺寸 | 预算 |
| --- | --- | ---: | ---: | ---: |
| 校园标志 | 南门塔章、桥、湖心亭 | 24×24 viewBox | 64×64 SVG | 单图约 0.2–0.4 KB |
| 植物 | 银杏、玉兰、菊、荷、桂、梅、兰、竹 | 24×24 viewBox | 64×64 SVG | 单图约 0.2–0.4 KB |
| 手记物件 | 信封、书扣、灯、日期、旗、铃 | 24×24 viewBox | 64×64 SVG | 单图约 0.2–0.4 KB |
| 导航 | 今日、地图、手记、资源、社区、互动、搜索、语言等 | 24×24 viewBox | 64×64 SVG | 单图约 0.2–0.4 KB |
| 粒子 | 星点、漂叶、水色点 | 48×16 SVG | CSS 图集 | 0.3 KB 内 |
| Java 图集 | 24 个动作图标 | SVG 源 | 1536×64 PNG | 28 KB |

## 已有项目资产

南门照片、校园地图、图书馆照片、角色立绘和建筑图块继续使用仓库原有文件及原有来源登记。本轮没有下载新照片，也没有以截图替代可交互页面。

## 字体

本轮不打包第三方字体文件。标题回退使用 `Songti SC`、`Noto Serif CJK SC`、`Georgia` 和系统 serif。正文回退使用 `PingFang SC`、`Noto Sans CJK SC`、系统 UI 和 sans-serif。因此新增字体文件预算为 0。

## 生成与核对

```sh
python3 design/build.py
identify dku-online/design/atlas.png
git diff --exit-code -- JournalData.java dku-online/design godot/journal_data.gd godot/journal.tres server/src/main/resources/static/journal/design
```

在 1× 和 2× 使用 SVG 或高 DPI 原生文字，界面图标不会从整屏低分辨率画面放大。复杂校园图片仍按原项目加载策略和分辨率预算执行。
