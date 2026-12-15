# 晴廊复验

在仓库根目录运行。使用 `tests/pond/README.md` 列出的环境和独立测试账号。Linux 图形测试需要可用的 X11 显示，下面的 xvfb-run 可换成本地测试显示。截图和计时使用 Mesa 软件渲染。视频标题需要 Noto Sans CJK，导出需要 FFmpeg 和 ImageMagick 7。构建及回放均使用新的测试存档。

## 当前版快速检查

```bash
bash tools/native/verify.sh
node tests/pond/tasks.mjs
node tests/pond/path.mjs
export XDG_DATA_HOME="$(mktemp -d)"
export XDG_CONFIG_HOME="$XDG_DATA_HOME" XDG_CACHE_HOME="$XDG_DATA_HOME/cache"
export LIBGL_ALWAYS_SOFTWARE=1
export VISTA_OUT="$PWD/build/clear26/shots"
mkdir -p "$VISTA_OUT" build/clear26/metrics
cp tests/clear26/{survey.gd,walk.gd,survey.json} tests/atelier/frames.gd build/native/app/
function capture_campus() {
    xvfb-run -a godot --path "$1" --rendering-method gl_compatibility --audio-driver Dummy --disable-vsync --resolution "$2" -s "$3.gd"
}
EDITION=ci SHOTS=ab,ib,ib-low,ab-west,dorm,ab-wide,lake MASKS=1 capture_campus build/native/app 960x600 survey
python3 tests/clear26/audit.py ci
```

## 同机位对照

另取第 25 版构建出的 `build/native/app`，将该目录的绝对路径赋给环境变量 `OLD_APP`。也可以使用未导入的第 25 版 Godot 工程解压副本。请用测试副本，因为命令会把采集脚本放进工程。每轮计时期间停止其他绘制任务。

```bash
cp tests/clear26/{survey.gd,walk.gd,survey.json} tests/atelier/frames.gd "$OLD_APP/"
for version in 25 26; do
    app=build/native/app
    if [ "$version" = 25 ]; then app="$OLD_APP"; fi
    EDITION="$version" MASKS=1 capture_campus "$app" 1280x800 survey
    EDITION="doors-$version" MASKS=1 ALL=1 capture_campus "$app" 720x450 survey
    EDITION="$version" capture_campus "$app" 960x720 walk
    IRIS_LOG="$PWD/build/clear26/metrics/godot-$version.json" capture_campus "$app" 960x640 frames
done
EDITION=hd HIGH=1 SHOTS=gate,gate-close,ib,ab-west,lib,dorm,lib-gold,ib-evening,room,ad,ab-wide capture_campus build/native/app 1920x1200 survey
xvfb-run -a python3 tests/clear26/web.py
python3 tests/clear26/audit.py
bash tests/clear26/export.sh
```

`survey.gd` 将固定角色放在可走位置。保持姿势不动，分别绘制场景带人物、场景不带人物、只有人物、空背景。后两张圈定人物像素，前两张确认这些像素在场景里仍有贡献。脚下阴影和远景箭头不计入人物像素。每条结果依次记录样本名、可走性、位置、视角、缩放、角色投影中心、每米像素数、画面中可见的轮廓像素、人物单独绘制时的轮廓像素。CI 检查至少 97% 可见并检查异常黑块，实际结果请读计数。

`web.py` 仅在回环测试服务器中暴露取样函数，在 Three.js 绘制后读取 WebGL 缓冲。正式包没有取样接口。静态发布包的手动流程可复用 `tests/portrait25/checkweb.py`，把包名改为 `DKU-Web-26.zip`，并将样本输出目录改为 `build/clear26/packaged`。
