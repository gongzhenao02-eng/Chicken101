# 流光校园 24 · 产品与画面验收

`check.py` 核对 Web 与 Godot 的内容版本、校园模型、角色骨骼与新增定位光环。`snapshots.py` 从发布压缩包实际启动浏览器，走查今日、任务、地图和社区的桌面与移动布局。

```bash
bash tools/native/verify.sh
python3 tests/living24/snapshots.py
```

快照输出到 `build/art24/stage3`。性能复验继续使用 `tests/atelier/bench.py`，24 版样本以 `play-24` 和 `wide-24` 命名，与同机保存的 23 版样本比较。
