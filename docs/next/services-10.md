# 10　从办事指南找到学习空间

2026-12-15 · 67409f1 · 入口 /#services 和 /#study。08 的个人数据边界、09 的地点和门 ID 继续使用。

服务数据从 data/campus-resources.tsv、场所与学习空间目录汇入 tools/native/life.py。shared/life/checks.tsv 按 URL 记录可见信息，workflows.tsv 维护八条重点流程。更正后重跑原生构建，同时生成服务端 journal/services.json。三端共用目标与公开说明。角色仍为项目维护。未知受众、材料、登录与有效性必须在来源复核。

56 项分属八类，共 52 个不同入口。45 个读到公开内容或目标，4 个仅有跳转线索，DKUHub、Canvas、住宿系统未确认。查询日只代表公开检查。资源原始审核日与来源保留在 build/spring15/resources.tsv。没有代登录、预约或实时座位接口。图书馆开放桌、1124、2008 可以筛选与对照，未知容量可保留。馆内游戏座椅不影响现实可用性。

测试见 tests/spring15/README.md。legacy.sh 通过目录、学习空间与图片回退断言，26 个地点中有 17 张照片、9 张游戏插图。screen.py 在 WebKit 窗口比较三处，收藏后建计划，模拟公开 JSON 读取失败后命中同源缓存。原生两端 56 条检索均首位命中。证据 shots/study-zh.png、guide-zh.png、study-en-mobile.png。

仅已打开的手记可用缓存回看，整站冷离线启动仍请用原生包。未实际进入校方账号、完成预约、模拟全部慢图与过期组合。八条之外沿用通用办理步骤。下一轮需逐项补材料、适用范围、可公开的最终登录地址。版本、回退与共用验收见 status.md。
