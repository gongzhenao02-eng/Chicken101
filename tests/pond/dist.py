from pathlib import Path
import zipfile, json
r=Path('build/native/release')
o=Path('build/pond')
with zipfile.ZipFile(o/'Campus-26.jar') as jar:
 revision=json.loads(jar.read('BOOT-INF/classes/static/native/pack/campus.json'))['contentRevision']
readme=f"""DKU Online   |   水庭照相馆 29 · 本机联调版   |   2026-12-16

解压到新的可写目录。Mac 可在终端输入 cd 和一个空格，拖入该文件夹并按回车。已安装 Temurin 21 的 Mac 可运行

  "$(/usr/libexec/java_home -v 21)/bin/java" -jar Campus-26.jar

其他已配置 Java 21 的电脑可用 java -jar Campus-26.jar。等到服务启动完成后，用浏览器打开

  http://127.0.0.1:8080/#study             自习空间
  http://127.0.0.1:8080/#services          办事指南
  http://127.0.0.1:8080/#events            活动
  http://127.0.0.1:8080/#agenda            私人日程与导出
  http://127.0.0.1:8080/social.html        星轨、频道与本机旧帖
  http://127.0.0.1:8080/#organize          组织者工作台
  http://127.0.0.1:8080/native/index.html  Three.js 校园

本版试用
拖动场景转向，滚轮或双指缩放。T 切换第三人称与俯视，Home 或点罗盘朝北。空格键跳跃，C 键沿移动方向冲刺。触屏可同时用摇杆和动作键。南门出生点左前方设有台阶和矮栏。
在教学楼、创新楼背面行走时，前景墙面和楼顶会局部让出视野。远景的金色箭头标记本人。可从画质菜单切换高清、动态和省电模式。
按 Esc 打开今日，从设置进入角色选择。按 F7 选待机或挥手等动作，可以切换水庭画幕和校园实景。左右拖动看造型，滚轮拉近，H 隐藏界面，移动恢复行走。
在“我的校园”中使用两个已加入同一频道的测试账号。网页和 Godot 工程默认都指向本机 8080 端口。分别打开“叶舟 · 与同学同行”，一个账号创建房间，另一个输入邀请码。进入后从南门出发。V 在网页挥手，两端也可点同行面板中的挥手。关闭联机可在启动命令末尾加入 --campus.pond.enabled=false。
“今日 → 设置 → 时光与声音”中可切换时段、静音、高对比和画质。F 切换步行和滑板，Shift 加速，F8 切换镜头，M 打开地图，Q 互动。手记里选择探索任务，读完指南要点确认。没有可用的网络时照常单人探索。数据版本 {revision}。画面基准仍待真机复核。
这是本机 H2 候选包。PostgreSQL 需要从源码重新用 Maven 打包后在独立测试环境验证。本包不含 PostgreSQL 驱动。

仅本机回环。关闭时在启动窗口按 Ctrl+C。JVM 负责服务，浏览器负责绘制。无需 Maven、Homebrew 或 Godot 启动此包。单独的 Web 与 Godot 包可独立漫游，不能单独运行多人业务。
默认库位于工作目录 var/campus。请勿覆盖已有数据库。升级前应先停服并完整备份 var。旧版只能配合旧库副本恢复。此包不附带任何学生数据、测试账号、开发者密码或演示活动。新库不会自动出现视频中的组织和讨论，项目方需先配置频道并审核负责人。
旧帖仅在原浏览器、主机与端口可读。请在原站 Posts 导出，再在新站“在线频道 → 本机旧帖”选择文件。仅在本人有权发布时将单条内容作为新草稿。导出备份可能包含他人内容，请勿公开分享。
所有入口与位置供游戏和办事索引使用。学校系统自行登录，现场条件请向学校核实。本地计划、报名、学校预约互相独立。合成视频与快照仅为隔离测试。
"""
with zipfile.ZipFile(r/'DKU-Campus-26.zip','w') as z:
 z.write(o/'Campus-26.jar','Campus-26.jar')
 z.writestr('README.txt',readme)
with zipfile.ZipFile(r/'DKU-Campus-26.zip') as z:assert z.testzip() is None
