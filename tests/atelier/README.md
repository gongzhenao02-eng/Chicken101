# 青年群像 23 · 人物比例与性能复验

所有命令从源码根目录执行。测试使用 Linux、Node 24、Python 3.12、NumPy、Pillow、Godot 4.7.2、GTK3、WebKitGTK 4.1、Mesa、ffmpeg 和带 XTest 的独立 X11 测试屏。发布包本身不需要这些测试依赖。

## 构建和一致性

```bash
bash tools/native/verify.sh
python3 tests/atelier/check.py
```

一致性测试同时读取 Web 与 Godot 包，核对同一份校园数据、人物模型、关节权重和角色配色。普通发型的可见头部约占全身 1/7.4。模型检查会限制头部宽度、眼睛尺寸和人物总高度，避免重新退回大头比例。

## 游戏内快照

图形测试使用空的用户资料目录。不要在日常桌面执行键盘自动化。

```bash
isolated_atelier_display() {
  local scratch
  scratch=$(mktemp -d)
  HOME="$scratch" XDG_DATA_HOME="$scratch" XDG_CONFIG_HOME="$scratch" XDG_CACHE_HOME="$scratch/cache" LIBGL_ALWAYS_SOFTWARE=1 xvfb-run -a -s "-screen 0 1920x1080x24" "$@"
}
mkdir -p build/atelier/shots
isolated_atelier_display python3 tests/atelier/demo.py
export CAST_SHOTS="$PWD/build/atelier/shots"
cp tests/atelier/{film,postcard}.gd build/native/app/
isolated_atelier_display godot --path build/native/app --rendering-method gl_compatibility --audio-driver Dummy --resolution 960x640 -s film.gd
isolated_atelier_display godot --path build/native/app --rendering-method gl_compatibility --audio-driver Dummy --resolution 1824x1024 -s postcard.gd
```

demo.py 直接解压 DKU-Web-23.zip，再通过按键与界面事件完成游玩和录屏。postcard.gd 在引擎内安排六位角色和校园猫，画面用于检查比例及动作，不代表多人联机场景。

## 第 22 与第 23 版帧间隔

先保留第 22 版的两个发布包，再构建第 23 版。所有测试在同一台机器、同一显示缩放和相同软件渲染条件下完成。

```bash
mkdir -p build/atelier
cp build/iris/wide-new.json build/atelier/wide-22.json
cp build/iris/play-new.json build/atelier/play-22.json
for tag in wide-23 play-23 play-23-hd
do
  isolated_atelier_display python3 tests/atelier/bench.py "$tag"
done
for version in 22 23
do
  target=$(mktemp -d)
  unzip -q "build/native/release/DKU-Godot-$version-project.zip" -d "$target"
  cp tests/atelier/frames.gd "$target/atelier-frames.gd"
  export IRIS_LOG="$PWD/build/atelier/godot-$version.json"
  isolated_atelier_display godot --path "$target" --disable-vsync --rendering-method gl_compatibility --audio-driver Dummy --resolution 960x640 -s atelier-frames.gd
done
python3 tests/atelier/report.py
```

每种配置运行三轮，每轮预热十五步并记录七十二个间隔。汇总保留全部二百一十六个数据。WebKit 记录相邻动画回调，Godot 记录相邻渲染完成事件。俯视镜头固定为八十四米，步行镜头采用各版实际设计。该测试不能代替 Mac 真机、持续高温、真实网络或长时间游玩测试。
