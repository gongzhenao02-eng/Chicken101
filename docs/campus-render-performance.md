# 高清园区渲染性能复测

基线为 `desktop-7f3812ea713b`。发行目录中的启动脚本优先加载同目录的 `DKU-Online.jar`。请将两个发行包分别解压到独立目录，避免启动到上一次的 JAR。

暖缓存的 JFR 采样主要落在 Java2D 的图像变换，尤其是地面图、高清建筑图块、前庭图和小地图。图块解码已有后台线程和有界缓存，静态落日阴影已有空间索引。定期存档已有队列。本轮减少了实际绘制工作量。

- 无动态水面的室外高清斜俯视在倍率稳定时按原设备像素滚动复用静态地面，每次只用现有图层重画视口新露出的窄带。两块原生设备像素缓冲复用，每块上限 850 万像素。建筑、阴影、树、自动门与人物仍按原层级直接绘制。缓存地面只对齐设备像素，误差最多半个设备像素。
- 小地图的地面与建筑底图按投影、庭院发现状态及设备缩放缓存一次。迷雾、玩家、导航、收藏与标记仍实时绘制。前庭图片只去掉完全透明的边缘并保留两像素采样余量。
- 滚轮调整倍率时继续使用当前清晰度和插值绘制。水面、夜景、落日、原有缩放上限和适配逻辑均可复测。

## 复现

```sh
mkdir -p build/bench
javac -encoding UTF-8 -cp dist/DKU-Online.jar -d build/bench tools/{CampusRenderBenchmark,RetinaRenderBenchmark,CampusPlayBenchmark}.java
java -Djava.awt.headless=true -cp dist/DKU-Online.jar:build/bench CampusRenderBenchmark 2
java -Djava.awt.headless=true -cp dist/DKU-Online.jar:build/bench CampusPlayBenchmark build/results 2
java -Dsun.java2d.uiScale=2 -Ddku.benchmark.fullscreen=true -cp dist/DKU-Online.jar:build/bench CampusPlayBenchmark build/window-results 2
```

CampusPlayBenchmark 由游戏自己的 Swing Timer 更新，正常窗口通过 Robot 发出键盘与滚轮事件。无窗口模式使用同一 Swing 输入动作和 repaint 请求，在 EDT 合并后画到缓冲。两种路径都报告绘制回调，和显示器实际刷新时间有区别。传入第三个参数可在计时结束后附加两张全分辨率静态图。

启用 `-Ddku.profileFrames=true -XX:StartFlightRecording=filename=campus.jfr,settings=profile` 后，`dku.CampusFrame` 事件记录前一 tick、回调间隔、静态地面、建筑、建筑投影、动态阴影、设施、人物、HUD 与小地图，以及累计图块解码和淘汰，便于和 JFR 的 GC 暂停放在一起分析。该事件默认关闭。
