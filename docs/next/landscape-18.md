# 18 · 水庭时光

2026-12-15 · campus-21-bdcce179d89ab5f6。打开设置中的时光与声音。两端共读 shared/pond/landscape.json。旧光照键 N 仍轮换原四态。跟随上海时间在 05、09、16、19 时分段切换晨雾、正午、金色傍晚和夜游。默认使用旧档亮度。固定拍摄可使用中性档。模拟雨纹只作用于水面。均不改变碰撞或门点。

| 内容 | Web | Godot | 额外资产 |
| --- | --- | --- | --- |
| 日光、环境光、夜窗 | Three.js 灯和发光材质 | Environment、方向光及七组玻璃材质 | 共用 JSON 807 字节 |
| 水 | 两组法线扰动、雨圈，叶片有微风 | water.gdshader，三组水材质，视角与雨圈 | 复用已有模型，无新增贴图或反射缓冲 |
| 声音 | HTMLAudio 独立层 | AudioStreamPlayer | 双端各十段合成 WAV，共 930950 字节，单声道 22050 Hz |

tools/native/pond.py 固定种子合成风声、水岸、球场、室内、步道及四种落脚和按键音。步行按 L/R 落脚触发，快速滑行没有脚步。地表目前按区域估计，未逐三角形识别材质。开启字幕显示声区。两首旧曲按 CreditsPanel.java 原署名保留，Kevin MacLeod 的 [Carefree](https://incompetech.com/music/royalty-free/index.html?isrc=USUAN1400037) 与 [Dream Culture](https://incompetech.com/music/royalty-free/index.html?isrc=USUAN1300046)，原项目有音频转码和淡化，使用 [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)。

shots 中的 tower、library、innovation-building、lake、community-center-e、soccer-field、residence-hall 各有五种光照。Godot 文件前缀 godot-。两端共 70 张定点实拍。点位是仓库目标坐标，湖区锚点在当前模型上可见植物覆盖，不能据此认定亭、双池和连桥的实景精度。录屏 water-court.mp4 无音轨。软件渲染通过，Godot 有原模型 UV 提示，铺地两处 UV2 覆盖仍生效。缺音频设备，未听审。连续光照过渡、局部雾、近水真实倒影、路灯、雨天湿地、叶片与粒子统一预算仍未完备。

图形命令见 tests/pond/README.md 中的 scenes 与 film.gd。输出 views.log、film3.log。回退见 status.md。
