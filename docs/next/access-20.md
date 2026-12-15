# 20 · 输入与无障碍

2026-12-15 · 同版本双端设置存于 dku.pond21.prefs 与 user://pond.cfg。游客档 v2 不变。Web 的 M 打开地图，Q 互动，F6 切入底栏。画布焦点下保留旧 Tab 地图键，进入界面后 Tab 正常移动，Esc 退一层。Web 左手选项把方向键移动到右边，便于左手点菜单。两端可在 Q/E/G/J/K/L 之间轮换互动键、恢复偏好、调大文字、设置高对比、减动效、音量和字幕。Web 设置入口在今日，Godot 也可走个人设置。星轨官方目录可按文字筛选频道、项目和社团。改动路径包括原生主界面、climate、social-hub.js、social-live.css 与在线 life.css。

| 重要度 | 覆盖范围 | 实测结果及剩余风险 |
| --- | --- | --- |
| 高 | X11 注入真实按键，WebKitGTK | M → Tab 到搜索框 → library → 选 Library → 收藏 → Esc 恢复同一结果及原检索词 → Esc 回画布，通过。图形程序启动和进入单人由夹具负责 |
| 高 | 活动与个人计划 | WebKit 登录、比较、收藏、新建、改址、英语窄屏与断网服务入口通过。此为脚本点击，不代表手指实测 |
| 中 | 320、360、390、430、844×390 | 中英设置弹窗 scrollWidth 与 clientWidth 差均为零。仅测可视窗口，不代表安全区、软键盘和地址栏动画 |
| 高 | 硬件及读屏 | 无 iOS、Android、VoiceOver、TalkBack 或实体触屏。Godot 留有英文窄屏图，原生朗读、焦点顺序、全部 44 像素热区和逐项对比度未验收 |

证据为 keyboard.log、screen.log、views.log 和 shots/keyboard-return.png、width-*、other-*、agenda-*、godot-sound-*。运行 tests/pond/README.md 中的 keyboard、scenes 和业务页脚本。浏览器触控矩阵放在 tests/pond/accounts.py，Chromium 可执行文件缺失，本机未运行。200% 字号、中文输入法、多指拖动、全面改键、纯键盘活动改址、真机和人工读屏保留为发布阻断项。回退见 status.md。
