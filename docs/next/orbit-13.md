# 13　保留星轨，接入同源讨论

2026-12-15 · 67409f1 · /social.html?tab=space、?tab=posts、/#following。保留原星体、曲面页签、聚焦和本地房间。social-live.js 和 social-live.css 提供同源在线面板。频道搜索不创建新行星。只有已有绑定才能指向具体讨论。手记继续用原有的房间、草稿、回复、表态、举报、游标和流式更新。V9 保留原有请求键。

本地 IndexedDB 的 dku-social-posts-v1/posts 只在原协议、主机和端口可读。dku-social-hearts-v1、dku-profile-v1、dku-space-membership-v1 均是本机声明。不能由名字推断所有权。原站 Posts 可导出 dku-orbital-archive-v1。换端口后在“在线频道 → 本机旧帖”选择 JSON。仅将有权发布的单条复制至新草稿，选择可发帖房间、核对身份和范围、填写图片描述并勾选确认。作者、原赞与旧评论不作为在线行为导入。原帖保留。请求键由当前账号、目标房间、原帖 ID 派生。同一原帖重发返回同条记录。关闭弹窗放弃未发送副本。

orbit.py 使用彼此隔离的 WebKit Cookie 容器，预览后撤销、实际提问和另一身份回复通过。return_game.py 另开干净回环实例，核对 Three.js 存档场景和双坐标。服务层另有同请求重复发帖、撤回历史 URL、屏蔽和移出测试。证据 shots/orbit-zh.png、sky-360-en.png、draft-zh.png、reply-zh.png 和 game-return.png。视频为独立测试片段拼接。

未覆盖四个同时在线的图形会话、所有旧深链、系统级断网重连、每种附件和缓存失效路径。未配置真实频道时面板只显示可访问目录。原本机房间仍保留，不能据其推断真实在线用户。回退见 status.md。
