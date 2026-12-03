# 高清校园斜俯视与落日

发行包默认以落日照明绘制校园斜俯视。**Shift+N** 切换中性日光，**N** 开关原来的夜间模式。解压后可用包内启动脚本或 `java -jar DKU-Online.jar` 打开。

基线发行版为 `desktop-076920ba8450`。体育馆南门正面使用同一站位 `1549.3699, 668.0354`。近景站位沿同一立面向西，用 `1517.3699, 668.0354` 和最高滚轮倍率 1.8 复现用户截图一类的窗带与白色斜边。默认校园镜头、世界坐标、入口触发与角色比例沿用现有设置。

## 素材和画质

| 指标 | 旧发行包 | 高清白天与落日 |
| --- | --- | --- |
| GLB 航拍纹理 | 原图 3779×2969，烘焙采样先降为 1024×1024 | 保留原始纹理细节量级的 4096×4096 UV 采样，降低航拍颜色与锐利几何轮廓混在一起的程度 |
| 体育馆色图 | 1146×504，7 像素/米 | 6876×3024，42 像素/米，约 20.1 像素/地图单位 |
| 体育馆遮挡图 | 287×126 | 1146×504，按原始世界原点和脚点排序 |
| 放大 | 建筑色图最近邻 | 预乘 Alpha、图块边缘补像素、按 Java2D 设备变换选 7/21/42 像素每米，并做线性采样 |
| 夜景、小地图 | 原图集 | 沿用原夜景图集与小地图，避免改变灯光开关和地图配色 |

默认投影直接画到 Swing 目标 Graphics2D。图块以实际设备变换选片，在模拟 2× 输出中仍会读取高清原图。交互视口的缓存限制在 64 MiB 展开像素。后台线程先加载可见低清图块，再加载可见高清图块和移动方向上的相邻图块。缩放和光照变化会更新待处理请求。图块未就绪时，先用同光照的低清图块；冷启动或资源出错、同光照图块也不可用时，用已加载的原建筑图。地图不读取高清色块。打印和明信片仍使用完整图块。场景光源由西南偏西照来，仰角约 26°。GLB 表面根据法线与材质着色，蓝灰玻璃只接收少量暖反射。地面阴影由建筑平面和最大高度扫出，树与行人阴影向东偏北，水面暖高光限定在一带断开的水纹内。楼层间互相遮光、深檐和玻璃反射为烘焙与美术近似。

## 照片校准范围

- 体育馆朝南、体育馆朝南2、体育馆门口来自《校园细节 2.zip》。大跨连续深檐、浅色支撑墙、成段蓝灰窗带有照片依据。灰平台按测绘轮廓绘制，石板分格及入口踏步为游戏推定。
- 图书馆朝南、木廊、创新楼朝南2、学生公寓向南沿用团队的前庭和修绘位置。原有窗格、雨棚、退台、门框及首层材质按照原测绘坐标重画到高清色图。其他楼体由现有模型原始几何和材质重烘焙。南门、广场及滨水新增的光照为美术设计。
- 独立《校园细节.zip》也用于核对创新楼北向连廊的浅石与蓝灰反射、湖心亭南向的铺石亮暗，以及学生公寓向南的架空入口。模型以外未见实拍的材质和设施位置仍为推定。

## 重建与截图

高清资产由版本化脚本从随仓库提供的 GLB 生成。源码构建如果没有烘焙图，仍可使用原图集。发行构建要求所有组齐全。玩家无需 Node 或 Python。

```sh
python3 -m pip install Pillow==11.3.0
node tools/bake_oblique.mjs --hd
java tools/Build.java --require-hd
javac -cp dist/DKU-Online.jar -d build/survey tools/GoldenSurvey.java
java -Djava.awt.headless=true -cp dist/DKU-Online.jar:build/survey GoldenSurvey build/capture false
```

最后一个参数为 `true` 时输出新版中性光，也可用原发行包作为基线 JAR。记录的 1200×760 与 2400×1520 PNG 来自同一逻辑窗口的 Swing 内容绘制。2× 由 Graphics2D 设备变换模拟。步行测试通过移动键和自动门进入并退出体育馆。


## 性能对照

用同一台机器上的发布 JAR 分别运行以下工具。每种组合至少启动三个独立进程。窗口测试会短暂打开游戏面板，并使用独立档案。

```sh
javac -cp /path/to/DKU-Online.jar -d build/perf-tools tools/CampusRenderBenchmark.java tools/RetinaRenderBenchmark.java tools/CampusVerificationVideo.java
java -Djava.awt.headless=true -cp /path/to/DKU-Online.jar:build/perf-tools CampusRenderBenchmark 1
java -Djava.awt.headless=true -cp /path/to/DKU-Online.jar:build/perf-tools CampusRenderBenchmark 2
java -cp /path/to/DKU-Online.jar:build/perf-tools RetinaRenderBenchmark
```

离屏工具的 2× 是模拟值。实际窗口工具报告 Graphics2D 所用的设备缩放，度量 Swing 绘制处理器耗时，不含显示器呈现时间。加载计数为进程内累计值，阶段差值可用于检查预热、缩放和光照切换。记录视频应另起进程，编码不计入帧耗时。

```sh
java -Djava.awt.headless=true -cp /path/to/DKU-Online.jar:build/perf-tools CampusVerificationVideo |
  ffmpeg -f rawvideo -pixel_format bgr24 -video_size 960x640 -framerate 12 -i - -c:v libx264 -pix_fmt yuv420p campus-verification.mp4
```
