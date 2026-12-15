# 南门群像 25 的复验方法

在仓库根目录操作。本次用 Linux、Python 3.12、NumPy、Pillow、Node 24、Godot 4.7.2、WebKitGTK 4.1、GTK3、X11、XTest 和 ffmpeg。网页测试会模拟鼠标，请使用独立的测试显示器和空白配置目录。

## 客户端和独立模型

```bash
bash tools/native/verify.sh
python3 tools/cast/single.py all --out build/portrait25/glb
python3 tests/portrait25/models.py
```

主验证检查两端的人物、校园几何、头像和摄影画幕是否一致，读取权重并验证七个角色的步幅。单独的模型包放在 `build/native/release/DKU-Characters-25.zip`。为便于在 Blender 内预览，独立模型已烘入角色待机姿态和持物约束。人物高度系数保存在 identities.json。

如果修改建模器，先运行主构建，再在带图形显示的终端执行以下命令，重拍头像后重新打包。只想预览几个角色可运行 `python3 tests/portrait25/study.py`，并把 ART05 指向 `build/portrait25/studio`。不要把局部预览装入正式目录。

```bash
python3 tools/cast/export05.py
cp tools/cast/portraits.gd build/native/app/
ART05="$PWD/build/cast" godot --path build/native/app --audio-driver Dummy --rendering-method gl_compatibility --resolution 512x512 -s portraits.gd
python3 tools/cast/install_art.py
bash tools/native/verify.sh
```

## 摄影模式和动作片

以下命令假定已经启用独立的 X11 测试显示。每次运行使用全新本地资料，避免语言选择页被跳过。

```bash
portrait_session() {
  local scratch
  scratch=$(mktemp -d)
  XDG_DATA_HOME="$scratch" XDG_CONFIG_HOME="$scratch" XDG_CACHE_HOME="$scratch/cache" LIBGL_ALWAYS_SOFTWARE=1 "$@"
}
mkdir -p build/portrait25/shots build/portrait25/frames
export CAST_SHOTS="$PWD/build/portrait25/shots"
cp tests/portrait25/{film,studio}.gd build/native/app/
portrait_session python3 tests/portrait25/checkweb.py
portrait_session godot --path build/native/app --audio-driver Dummy --rendering-method gl_compatibility --resolution 1280x720 -s studio.gd
EDITION=25 FILM=1 portrait_session godot --path build/native/app --disable-vsync --audio-driver Dummy --rendering-method gl_compatibility --resolution 1280x720 -s film.gd
ffmpeg -framerate 30 -i build/portrait25/frames/f%04d.jpg -c:v libx264 -preset fast -crf 16 -pix_fmt yuv420p -color_range tv -movflags +faststart -an build/native/release/South-Gate-Motion-25.mp4
EDITION=25 portrait_session godot --path build/native/app --audio-driver Dummy --rendering-method gl_compatibility --resolution 1920x1080 -s film.gd
```

在另一个目录解压第 24 版工程并复制同一 film.gd，改用 EDITION=24 和对应工程路径，可重现同一机位的旧合照。电影测试直接调用游戏骨骼和渲染器，脚本指定角色位置、取景和动画进度。网页测试使用发行 ZIP 启动本机服务，检查中英文、每张头像是否解码、拖动、滚轮、切换背景、恢复行走和窄屏布局。

## 帧间隔

把两个版本的 Godot 工程分别解压到 build/portrait25/old 和 build/portrait25/new，依次用相同分辨率运行。每个镜头重复三次，每次丢弃 15 个预热帧再取 72 帧。

```bash
mkdir -p build/portrait25/metrics
for edition in 24 25
do
  project=build/portrait25/old
  if [ "$edition" = 25 ]; then project=build/portrait25/new; fi
  cp tests/atelier/frames.gd "$project/"
  IRIS_LOG="$PWD/build/portrait25/metrics/godot-$edition.json" portrait_session godot --path "$project" --disable-vsync --audio-driver Dummy --rendering-method gl_compatibility --resolution 960x640 -s frames.gd
done
```

交付样本又按 25、24 的顺序各跑了一遍，第二次的文件使用 repeat- 前缀。每个版本每个镜头合并 432 个样本，以 NumPy 默认线性分位数汇总。两个镜头都测正常校园移动。离线影片按固定时间步渲染，片源帧率不能代替真机测速。
