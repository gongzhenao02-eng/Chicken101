# 花庭 · 美术与性能复验

所有命令从源码根目录执行。测试使用 Linux、Node 24、Python 3.12、NumPy、Pillow、Godot 4.7.2、GTK3、WebKitGTK 4.1、Mesa、ffmpeg 和带 XTest 的独立 X11 测试屏。使用全新测试资料目录。发布包不需要这些测试依赖。

## 发布和回归

```bash
bash tools/native/verify.sh
python3 tests/iris/check.py
```

后一个测试同时解开两个包，核对场景、装饰、模型、眼睛位置、权重和关键帧。在 [联机复验说明](../pond/README.md) 基础上另测服务包、同行、搜索和键盘返回。下例用 xvfb-run 演示隔离方式。已有 Xorg 测试屏时可直接在该屏上运行，仍保留独立空目录。不要在日常工作桌面运行录屏脚本。

```bash
isolated_iris_display() {
  local scratch
  scratch=$(mktemp -d)
  HOME="$scratch" XDG_DATA_HOME="$scratch" XDG_CONFIG_HOME="$scratch" XDG_CACHE_HOME="$scratch/cache" LIBGL_ALWAYS_SOFTWARE=1 xvfb-run -a -s "-screen 0 1920x1080x24" "$@"
}
mkdir -p build/iris/shots
isolated_iris_display python3 tests/iris/demo.py
export CAST_SHOTS="$PWD/build/iris/shots"
cp tests/iris/{film,postcard}.gd build/native/app/
isolated_iris_display godot --path build/native/app --rendering-method gl_compatibility --audio-driver Dummy --resolution 960x640 -s film.gd
isolated_iris_display godot --path build/native/app --rendering-method gl_compatibility --audio-driver Dummy --resolution 1824x1024 -s postcard.gd
```

demo.py 直接解压静态包，使用 4173 本机端口和界面事件。视频为虚拟测试屏采集，帧率由录制器设定。film.gd 固定镜头。postcard.gd 让六位主角和一只猫在引擎内合影。可选的 bench.py scenes 会冻结并定位角色，仅用于检查场景。

## 对比两版帧间隔

在同一台机器和相同图形配置下逐项执行。先在本版根目录调用过 verify.sh，另用 Git 工作树准备第 21 版。空的复制版源码目录需要先按交付说明还原 Git 历史。请保持显示缩放 100%，设备像素比 1，关闭其他图形任务。

```bash
git worktree add --detach ../Chicken101-21 f94d7c0
cp -R tests/iris ../Chicken101-21/tests/
(
  cd ../Chicken101-21
  python3 tools/native/build.py
  python3 tools/native/package.py
  isolated_iris_display python3 tests/iris/bench.py wide-old
  isolated_iris_display python3 tests/iris/bench.py play-old
)
cp ../Chicken101-21/build/iris/{wide-old,play-old}.json build/iris/
cp ../Chicken101-21/build/native/release/DKU-Godot-21-project.zip build/native/release/
for tag in wide-new play-new play-hd
do
  isolated_iris_display python3 tests/iris/bench.py "$tag"
done
for v in 21 22
do
  target=$(mktemp -d)
  unzip -q "build/native/release/DKU-Godot-$v-project.zip" -d "$target"
  cp tests/iris/frames.gd "$target/iris-frames.gd"
  export IRIS_LOG="$PWD/build/iris/godot-$v.json"
  isolated_iris_display godot --path "$target" --disable-vsync --rendering-method gl_compatibility --audio-driver Dummy --resolution 960x640 -s iris-frames.gd
done
python3 tests/iris/report.py
```

WebKit 测试服务器在内存中公开计数器、镜头及测试状态。主循环继续绘制，测试代码按固定路线推进位置，测量相邻 requestAnimationFrame 回调。Godot 取 frame_post_draw 之间的真实时间。每种配置三轮，每轮预热 15 步，记录 72 个间隔。汇总保留全部 216 个间隔，不剪峰值。三轮共用进程与缓存程度因平台而异，只对比同一端的前后版本。

wide 固定 84 米俯视，play 使用各自的步行镜头。两组都固定 960 × 640，play-hd 另测 1171 × 780。各版沿用各自的抗锯齿策略。基准固定中性光、镜头和位置序列，减弱动效，关闭动态缩放，单人场景。它不能测出完整任务时长、网络拥塞、持续高温或用户的 Mac 帧率。证据包的 timings 目录含原始数组，可直接复制到 build/iris 后重新汇总。
