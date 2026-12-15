# Clear Campus 26 · 隔离复验

在仓库根目录执行。使用全新临时 HOME、XDG_DATA_HOME 和测试账号，勿在真实站点运行。Linux 需要 JDK 21、Node 24、Godot 4.7.2、Python 3.12、Pillow、NumPy、websockets 15、WebKitGTK 4.1、GTK3、X11、XTest 和 ffmpeg。先准备带依赖的 Spring Boot jar。已有 server/target/dku-campus-1.0.0.jar 时，本机可以用其依赖层重编 H2 版，PG 驱动需要单独构建。

```bash
mvn -B -f server/pom.xml package
bash tools/native/verify.sh
node tests/pond/tasks.mjs
node tests/pond/path.mjs
INCLUDE_GAME=build/native/release/DKU-Web-26.zip bash tests/pond/build.sh
python3 tests/pond/release.py
python3 tests/pond/dist.py
python3 tests/pond/rooms.py
python3 tests/pond/rooms.py load final
bash tests/spring15/race.sh
python3 tools/db/dialect.py --check
bash tools/db/run.sh check
python3 tests/pond/restore.py
```

隔离图形测试请在提供 Xvfb 和 xauth 的 Linux 上执行。这里实际使用 Xorg 虚拟屏和 Mesa 软件绘制，每个进程独立目录。不要在个人桌面运行键盘自动化。每次测试使用空目录，避免前一次的存档或语言选择影响结果。

```bash
run_isolated_display() {
  local scratch
  scratch=$(mktemp -d)
  HOME="$scratch" XDG_DATA_HOME="$scratch" XDG_CONFIG_HOME="$scratch" XDG_CACHE_HOME="$scratch/cache" xvfb-run -a "$@"
}
mkdir -p build/pond/shots
run_isolated_display python3 tests/pond/together.py
run_isolated_display python3 tests/pond/bench.py after
run_isolated_display python3 tests/pond/bench.py quests
run_isolated_display python3 tests/pond/bench.py keyboard
cp tests/pond/film.gd build/native/app/pond-film.gd
export CAST_SHOTS="$PWD/build/pond/shots"
run_isolated_display godot --path build/native/app --audio-driver Dummy --rendering-method gl_compatibility --resolution 960x640 -s pond-film.gd
```

测速会覆盖本地同名产物。旧帧样本随证据包交付。重采旧版需要先在另一工作树构建 d376a82，再从该工作树运行新版 bench.py before。after 包含定点画面，scenes 可单独运行。旧活动联测脚本复用 tests/spring15/service.py 和 screen.py，仅调整输出目录 build/spring15 为 build/pond、服务文件名 Campus-15.jar 为 Campus-26.jar。服务升级回归另需旧版 build/journey/DKU-Journal-09.jar。

真实网络始终只用本机回环。两端测试只把输入方向替换为 132 帧网格回放，不写服务端位置。录制三条迎新路线时，测试页面在本地插入 lab 并设置检查点坐标，正式包没有 lab。四账号浏览器 CI 路径用 Playwright Chromium，必须先安装对应浏览器并完成 Maven 构建。PG 仅限临时本机 pond_test 库，见 docs/next/database-21.md。
