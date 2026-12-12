# 复核记录 · 2026-12-12

## 版本与工具

- GitHub [main](https://github.com/gongzhenao02-eng/Chicken101/tree/3176853fc7b144188b717e1da2c020103c523841) 为默认游戏和画面依据，精确提交 3176853fc7b144188b717e1da2c020103c523841。
- [feature/campus-channels](https://github.com/gongzhenao02-eng/Chicken101/tree/222483e5996a188b8d63902d278b85596330e137) 包含 main 及另两次提交。工作树从 222483e5996a188b8d63902d278b85596330e137 建立，分支 migration/solo。先提交公共数据与独立服务 a479e3dfe200b7370df5c53dda684c32e1d6467b。最终源码版本见交付目录 migration/HEAD.txt。
- Apple M5，macOS 26.5.1 arm64。Git 2.50.1，Corretto JDK 21.0.13.1+2，javac --release 17，Maven 3.9.11，Node 26.14.0，npm 11.21.3，Playwright 1.66.0，Chromium 160.0.8195.19，pngjs 7.0.0。Godot 4.8.stable.official.6b1d9928d，4.8.stable 匹配模板，OpenGL 兼容渲染。未使用 Blender 生成内容。
- 旧版 main 桌面 JAR、社区分支原桌面和 Spring JAR 分别保存在 rollback/main 和 rollback 下。使用干净工作目录和临时 user.home 驱动测试，数据库仅使用临时副本，未写入用户旧档。Windows 预设位于 godot/export_presets.cfg，没有在 Windows 上实跑。

## 还原构建

从源码根目录执行，下例中 OUT 需为尚不存在的新目录。设置 JAVA_HOME 为 JDK 21，确认其 bin 在 PATH 前部。NODE_LICENSE 指向与本地 Node 二进制相配的 LICENSE。macOS 需要命令行工具、Maven、Python 3、Godot 应用及对应模板。若已安装标准模板，可省略 DKU_TEMPLATES。

```sh
export GODOT=/Applications/Godot.app/Contents/MacOS/Godot
export DKU_TEMPLATES="/path/to/4.8.stable"
export NODE_LICENSE="/path/to/node/LICENSE"
export OUT="$PWD/build/v1-release"
npm ci --prefix tools/migration
export NODE_PATH="$PWD/tools/migration/node_modules"
tools/migration/node_modules/.bin/playwright install chromium
bash tools/flat/release.sh "$OUT"
bash tools/migration/export.sh
python3 tools/migration/pack.py
bash tools/migration/export.sh build/check-pack
python3 tools/migration/pack.py build/check-pack
cmp shared/pack/manifest.json build/check-pack/manifest.json
```

单独构建服务用 `mvn -f server/pom.xml clean package`。独立打包复核只复制 server/pom.xml 和 server/src 到临时目录构建。Spring Boot 3.5.16，服务 1.0.0。启动与隔离备份见 V1.md。Windows 预设命令为 `bash tools/migration/desktop.sh "Windows Desktop" "$PWD/build/DKU Online.exe"`，运行时需将同架构 Windows Java 运行时放在 EXE 旁的 runtime 目录，将两个游戏 JAR 放在 game 目录。

## 实测与复现

如需重新构建两份原始依据，在有本地 Git 历史的仓库从下面两个提交导出。只有源码压缩包时可分别解压上方两个 GitHub 提交。

```sh
export MAIN="$(mktemp -d)" CHANNELS="$(mktemp -d)" EV="$OUT/evidence"
git archive 3176853fc7b144188b717e1da2c020103c523841 | tar -x -C "$MAIN"
git archive 222483e5996a188b8d63902d278b85596330e137 | tar -x -C "$CHANNELS"
(cd "$MAIN" && java tools/Build.java)
(cd "$CHANNELS" && java tools/Build.java && mvn -f server/pom.xml package)
mkdir -p "$OUT/rollback/main" "$EV/godot"
cp "$MAIN/dist/DKU-Online.jar" "$OUT/rollback/main/"
cp "$CHANNELS/dist/DKU-Online.jar" "$CHANNELS/server/target/dku-campus-1.0.0.jar" "$OUT/rollback/"
bash tools/flat/verify-main.sh "$MAIN" > "$EV/primary.log"
bash tools/flat/verify.sh "$EV/candidate" > "$EV/candidate-final.log"
bash tools/flat/online-test.sh "$OUT" > "$EV/cloud-final.log"
bash tools/flat/recovery.sh "$OUT" > "$EV/recovery.log"
bash tools/flat/survey.sh "$MAIN" "$EV/main" "$MAIN/dist/DKU-Online.jar"
bash tools/flat/survey.sh "$MAIN" "$EV/desktop" "$OUT/DKU Online 2.5D.app"
bash tools/flat/survey.sh "$MAIN" "$EV/main-1080" "$MAIN/dist/DKU-Online.jar" 1920
bash tools/flat/survey.sh "$MAIN" "$EV/desktop-1080" "$OUT/DKU Online 2.5D.app" 1920
bash tools/flat/survey.sh "$CHANNELS" "$EV/survey" "$CHANNELS/dist/DKU-Online.jar"
node tools/flat/cameras.cjs '' "$EV/desktop" "$EV/main" compare > "$EV/main-pixels.tsv"
node tools/flat/cameras.cjs '' "$EV/desktop-1080" "$EV/main-1080" compare > "$EV/desktop-1080-pixels.tsv"
bash tools/flat/cameras.sh "$EV"
bash tools/flat/extra.sh "$EV/additional" "$MAIN/dist/DKU-Online.jar" "$OUT/DKU Online 2.5D.app"
DKU_EVIDENCE="$EV/godot" "$GODOT" --always-on-top --path godot --script "$PWD/tools/flat/client-test.gd"
python3 tools/flat/report.py "$OUT"
node tools/flat/check-report.cjs "$EV"
```

浏览器正常入口另测。每次重新启动服务时使用新临时档案，测试完按 Control+C 结束相应服务。以下第一条在一个终端保持运行，另一个终端在源码目录执行测试。第二种触控测试改用 14173 端口和 `node tools/flat/touch.cjs "$EV/touch"`。

```sh
PORT=14174 DKU_TEST_HOME="$(mktemp -d)" DKU_NO_OPEN=1 bash "$OUT/Web/Start-Web.command"
PORT=14174 node tools/flat/web-test.cjs "$EV/web"
```

## 如何读证据

- 逐像素测试使用主分支采集器的脚点、斜俯视、场景时间和 1 倍像素比。每帧按 RGB 三通道严格比较。首批 8 张图包含七个机位和湖心亭。main-pixels.tsv 比较主分支和桌面，另外三份比较社区基线采集器与各端。对照页显示 main，主分支、社区基线和桌面在这组机位完全相同。追加的 6 张图直接对照 main，设定任务单图书馆坐标、南门夜景、图书馆夜景、总图、资源和室内。additional/survey 在此处代表 main。
- 测试代理停止动画计时并推迟地面缓存填充，重现原采集器同一个 Swing 事件内的首次绘制。普通游戏没有注入代理或测试图片。缓存生成后、不同显示缩放或人物移动中的任意时刻不能据此保证零差异。Web 是浏览器画布实际输出，Godot 为运行工程的 2D 视口，桌面为解压后的 .app 内容面板。独立 Godot 包与工程截图分开评估。
- 行走对照包括原版和桌面各 45 帧图书馆、18 帧围栏，分别采集两个分辨率。motion.tsv 逐帧核对 PNG 和 route.csv 中的步数、坐标和房间。录制一轮、预热一轮，再测三轮，每轮 88 帧。只计人物更新和绘制，不计图片编码、Web 传输、Godot 纹理或屏幕合成。固定脚本没有放开后台地面缓存。该基准与玩家实际帧率有区别。
- 旧版 ModelRegistrationTest 要求保留行人视角，V1 测试明确要求改回斜俯视。窗口测试把 F8 断言改成四种平面视角。原始 LibraryPavingTest 使用旧铺砖坐标，未经修改的 main 也会在同一位置失败，详见 paving-old.log。按仓库后续提交中加入装配变换的坐标重新核对原版及候选，均通过。未修改游戏的铺砖。
- 联机社区隔离实测覆盖游客、四个账号、权限及撤回、CSRF、内容校验、跨会话实时消息、重启和备份。云端服务的 community 截图和本机的 candidate 截图区分存放。空白库 GET /api/official 返回 188 项，/api/events 和 /api/channels 返回空列表，/api/me 含 role、csrf、id，未保存具体令牌。
- 早期使用联机分支做默认入口，资源页标题样式与 main 存在 78,662 个差异像素。feature-vs-main-before.tsv 保留原始测量。改为主分支默认、联机入口单独启用后，追加测试的资源页已恢复一致。

## 性能数据

下表的每一行都来自该版本的 route.csv，单位为毫秒。脚点与输入相同。早期联机包和最终默认包在不同系统负载下测试。最终桌面版 1080p 测量期间，系统 1 分钟平均负载曾达到 26.15，进程 CPU 占用率一度降至 1% 以下。运行时采样可见 Java2D 的透明遮罩和图像合成。无法从这些数据把耗时差异归因于游戏代码。目标为 1080p 行走 P95 不超过 33 毫秒，本轮未达标。

| 版本 | 像素 | 中位数 | P95 | 最长 |
| --- | --- | ---: | ---: | ---: |
| main | 1200 × 760 | 16.66 | 20.27 | 62.40 |
| 早期联机包 | 1200 × 760 | 17.39 | 24.81 | 64.02 |
| 最终主包 | 1200 × 760 | 50.59 | 72.01 | 142.80 |
| main | 1920 × 1080 | 54.87 | 57.49 | 119.99 |
| 早期联机包 | 1920 × 1080 | 55.27 | 59.62 | 87.38 |
| 最终主包 | 1920 × 1080 | 128.38 | 1502.76 | 5750.84 |

最终主包来自带空格与中文路径的 ZIP 解压副本。1080p 三轮的 P95 分别为 120.21、1762.04 和 2428.67 毫秒。该采样程序连续占用 Swing 事件线程，未实测全部实际游戏场景。早期结果保留在 evidence/early-channel-build，最终主包保留在 evidence/desktop 与 evidence/desktop-1080。没有降低贴图、减少植被或调整碰撞来改善数字。

## 同机并行复测与数据核对

在上述独立包长停顿后，又以相同 JDK、相同时间段、相同原版测试程序对照两个 1920 × 1080 游戏 JAR。两进程同时启动，每步计时后允许 Swing 处理事件和后台地面缓存，每次都重新发送按键以避免切换测试窗口清空输入。先预热一轮，再测三轮。两份轨迹的 264 行脚点、步号、房间完全一致。main 的中位数和 P95 分别为 59.39 和 105.63 毫秒，V1 为 59.85 和 104.53 毫秒。当前结果反映同机负载下的绘制成本，不能说明 V1 有稳定性能收益。这次测试也没有达到 33 毫秒。独立包的长停顿仍保留为未解决问题。复现用 `bash tools/flat/paired.sh "$MAIN" "$OUT"`，原始轨迹在 evidence/paired 下。

运行 `bash tools/flat/catalog.sh "$OUT"` 将分别从 main、发行桌面包、Web、Godot 包和联机配置构建目录，核对导出数据。279 个目标的 ID、标题、类别、所在场景、坐标、门的优先顺序和资源关联一致。详见 evidence/targets/check.log。每项数据一致的核对与逐端操作验收独立计数。

转换测试的样本取自隔离游客档案。游客文件第一次写入 2 个，重复导入新增 0 个。另建独立本机玩家和两个目标账号，验证地图、手记、私人日程共 3 个文件和单独的共享论坛文件。重复导入新增 0 个，第二个账号仅能看到共享帖子。参见 evidence/transfer.log、profile-transfer.log。以下命令可以在交付目录中复测后一项。

```sh
cp25="$OUT/Web/game/transfer.jar:$OUT/Web/game/DKU-Online.jar"
tmp="$(mktemp -d)"
javac --release 17 -cp "$cp25" -d "$tmp" tools/flat/ProfilePortTest.java
"$OUT/Web/runtime/bin/java" -cp "$cp25:$tmp" ProfilePortTest "$EV/visitor-sample.zip"
```
