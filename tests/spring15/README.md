# 本机复验 10–15

从仓库根目录运行，JDK 21、Python 3.12、Node 24、Godot 4.7.2。沿用 tools/native/verify.sh 的引擎依赖。测试会启动临时回环服务，绝不传入生产地址。先准备 Maven 的依赖层 server/target/dku-campus-1.0.0.jar。若本机没有，使用仓库的 Maven 工具链在 server 构建。测试环境复用了已有依赖层并重新编译了所有 Java 源。

1. 在独立的 09 工作树中以 2a0b809 的 tests/letters/package.py 生成 09 JAR，设置 JOURNAL_NAME=DKU-Journal-09.jar，JOURNAL_OUTPUT 指向本工作树的 build/journey。用于 service.py 升级对照，勿替换为新包。
2. 在 15 工作树运行下列命令。

```sh
bash tools/native/verify.sh
bash tests/spring15/build.sh
bash tests/spring15/legacy.sh
bash tests/language/server.sh
bash tests/spring15/race.sh
python3 tests/spring15/ical.py
python3 tests/spring15/service.py
python3 tests/spring15/release.py
python3 tests/spring15/notices.py
```

3. 画面测试需要 Linux 图形会话、WebKitGTK 4.1、GTK 3、FFmpeg 和支持 WebGL 的驱动。在隔离的 X 显示上执行，宽至少 1360、高至少 960。保留 DISPLAY 与 XAUTHORITY。每次都使用独立的新浏览器配置。

```sh
set -e
for name in screen orbit return_game
do
  profile=$(mktemp -d)
  HOME="$profile" XDG_CONFIG_HOME="$profile" XDG_DATA_HOME="$profile" XDG_CACHE_HOME="$profile/cache" python3 tests/spring15/$name.py
done
python3 tests/spring15/film.py
```

屏幕尺寸是浏览器窗口。测试账号、申请、对话、降雨、活动与时间均为夹具。视频按章组合三个独立临时数据库的运行帧，两个对话者在同一临时库使用不同 cookie 容器。切换浏览器、加载与登录等待未计入视频。结果写到 build/spring15。图形测试不要指向个人桌面档案。
