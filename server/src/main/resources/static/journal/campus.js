import { me, el, link, row, button, api, cover, say, input, date } from "../ui.js";
import {
  nav,
  box,
  pill,
  title,
  photo,
  atlas,
  matches,
  external,
  picker,
  roomOption,
  library,
  toggle,
  more,
  searchForm,
  pageLink,
  urlParams,
  line,
  threadLine,
  contextLink,
  day,
} from "./tools.js";
import { noticeLine, eventLine } from "./feed.js";

function walk() {
  const a = el("a", "进入步行校园 ↗", "action primary");
  a.href = "http://127.0.0.1:4173/walk.html";
  a.target = "_blank";
  a.rel = "noopener noreferrer";
  a.title = "需要在本机启动 Web 2.5D 校园";
  return a;
}
const svg = (tag, attrs) => {
  const node = document.createElementNS("http://www.w3.org/2000/svg", tag);
  for (const [k, v] of Object.entries(attrs)) node.setAttribute(k, v);
  return node;
};
function mapDrawing(data, buildings, selected, target) {
  const canvas = svg("svg", {
    viewBox: "0 0 " + data.w + " " + data.h,
    role: "group",
    "aria-label": "校园建筑平面图",
  });
  for (const outline of data.paths)
    canvas.append(svg("polygon", { points: outline.map((p) => p.join(",")).join(" ") }));
  for (const v of buildings) {
    const a = svg("a", { href: "#map/" + v.id, "aria-label": v.cn });
    a.append(
      svg("circle", { cx: v.x, cy: v.y, r: 18 }),
      svg("text", { x: v.x, y: v.y - 26, "text-anchor": "middle" }),
    );
    a.lastChild.textContent = v.cn;
    if (selected?.id === v.id) a.classList.add("active");
    canvas.append(a);
  }
  let zoom = selected ? 2.6 : 1;
  const focus = target || selected || { x: data.w / 2, y: data.h / 2 };
  for (const door of selected?.doors || []) {
    const d = data.items[door];
    if (!d) continue;
    const pin = svg("a", {
      href: "#map/" + door,
      "aria-label": d.title,
      class: door === focus.id ? "door active" : "door",
    });
    pin.append(svg("circle", { cx: d.x, cy: d.y, r: 12 }), svg("title", {}));
    pin.lastChild.textContent = d.title;
    canvas.append(pin);
  }
  function redraw() {
    const w = data.w / zoom,
      h = data.h / zoom;
    canvas.setAttribute(
      "viewBox",
      [
        Math.max(0, Math.min(data.w - w, focus.x - w / 2)),
        Math.max(0, Math.min(data.h - h, focus.y - h / 2)),
        w,
        h,
      ].join(" "),
    );
    if (zoom > 3) canvas.classList.add("near");
    else canvas.classList.remove("near");
  }
  redraw();
  return box(
    "plan",
    canvas,
    row(
      button("放大", () => {
        zoom = Math.min(8, zoom * 1.5);
        redraw();
      }),
      button("缩小", () => {
        zoom = Math.max(1, zoom / 1.5);
        redraw();
      }),
      nav("全图", "map"),
      el("small", "北 ↑　建筑与入口示意图"),
    ),
  );
}
export async function map(view, ctx) {
  const [items, data] = await Promise.all([
    atlas(),
    fetch("/journal/map.json").then((r) => r.json()),
  ]);
  const buildings = Object.values(items).filter((v) => v.kind === "PLACE"),
    target = items[ctx.id];
  const selected =
    target?.kind === "GATE" ? buildings.find((v) => v.doors.includes(target.id)) : target;
  if (ctx.id && selected?.kind !== "PLACE") throw Error("未找到可定位的建筑");
  const panel = box("schedule"),
    map = mapDrawing({ ...data, items }, buildings, selected, target);
  view.append(box("section-title", el("h1", "逛校园"), walk()), box("split", map, panel));
  const selector = picker(panel, "建筑", "destination", buildings, selected?.id);
  selector.addEventListener("change", () => (location.hash = "map/" + selector.value));
  if (selected) {
    panel.append(
      el("h2", selected.cn),
      el("p", target.kind === "GATE" ? "已定位 · " + target.title : selected.title),
    );
    for (const door of selected.doors)
      if (items[door])
        panel.append(
          nav(
            items[door].title,
            "map/" + door,
            door === target.id ? "action primary" : "action",
          ),
        );
    panel.append(
      row(
        nav("打开地点手记", "place/" + selected.id),
        contextLink("提问", { place: selected.id }),
      ),
    );
    const events = await api(
      "events?place=" + selected.id + "&day=" + day(ctx.now) + "&days=42",
    );
    for (const e of events) eventLine(map, e, ctx.now);
  } else
    panel.append(
      el("p", "选择建筑查看入口与近期活动。仅使用虚拟校园坐标。"),
      nav("查找学校资源", "search?kind=RESOURCE"),
    );
}
function related(v, o) {
  return (o.resource?.places || o.profile?.location || "")
    .split("|")
    .map((t) => t.trim())
    .includes(v.title);
}
function directory(parent, v) {
  return line(
    parent,
    title(v),
    "place/" + v.id,
    v.resource?.summary || v.profile?.summary || v.summary || v.keywords,
    v.image,
  );
}
export async function place(view, ctx) {
  const items = await atlas(),
    all = Object.values(items),
    v = items[ctx.id];
  const official = (await api("official")).find((i) => i.id === (v?.legacy || ctx.id))?.fields;
  if (!v && !official) throw Error("暂无此地点资料");
  if (!v) {
    view.append(
      cover(official.name, official.text),
      ctx.locationNotes(official.description || ""),
      nav("查找讨论", "go/" + ctx.id),
    );
    return;
  }
  const [lib, threads, guide, events, notes] = await Promise.all([
    library(),
    api("discussions?place=" + v.id),
    api("discussions?filter=guide&place=" + v.id),
    v.kind === "PLACE" ? api("events?place=" + v.id + "&day=" + day(ctx.now) + "&days=42") : [],
    api("notices?place=" + v.id),
  ]);
  const banner = box(
      "location-cover",
      box(
        "",
        el("h1", v.cn || official?.name || v.title),
        el("p", v.cn ? official?.name || v.title : v.keywords),
      ),
    ),
    main = box("reading"),
    aside = box("schedule", el("h2", "地点手记"));
  if (v.image) banner.append(photo(v.image, v.caption || v.title, "landscape", true));
  view.append(link("← 逛校园", "map"), banner, box("split", main, aside));
  const mark = lib.marks.some((i) => i.target === v.id);
  aside.append(row(toggle(ctx, v.id, mark), contextLink("问这里的人", { place: v.id })));
  if (v.kind === "PLACE") {
    aside.append(nav("在地图中查看", "map/" + v.id), el("h3", "可用入口"));
    if (!v.doors.length) aside.append(el("p", "暂无已核实的入口坐标。"));
    for (const d of v.doors)
      if (items[d]) aside.append(nav(items[d].title + " →", "map/" + d, "tab"));
  }
  if (v.kind === "GATE") aside.append(nav("查看入口", "map/" + v.id));
  if (v.resource) {
    const r = v.resource;
    main.append(
      pill(r.category),
      el("p", r.summary, "lead"),
      external("查阅原始说明", r.url || r.source),
      el(
        "p",
        r.reviewed
          ? "资料核对于 " + r.reviewed + "，最新安排以来源页面为准。"
          : "待核实 · 使用前请查看来源页面。",
      ),
    );
    for (const b of all.filter((o) => o.kind === "PLACE" && related(o, v))) directory(aside, b);
  } else {
    const text = official?.summary || v.summary || official?.text || v.profile?.summary;
    if (text) main.append(el("p", text, "lead"));
    if (v.source_url || official?.link)
      main.append(external(v.source_label || "查看来源", official?.link || v.source_url));
  }
  aside.append(
    button(
      "反馈错误或失效链接",
      ctx.guarded(async () => {
        const reason = prompt("请说明需要核实的地方，请勿填写个人联系方式。");
        if (reason) {
          await api("feedback", "PUT", { target: v.id, reason });
          say("已提交给资料维护者");
        }
      }),
    ),
  );
  const resources = all.filter((o) => o.resource && related(v, o)),
    clubs = all.filter((o) => o.profile && related(v, o));
  if (resources.length) main.append(el("h2", "常用资料"));
  for (const r of resources) directory(main, r);
  if (guide.length) main.append(el("h2", "经维护者核实的同学经验"));
  for (const t of guide) threadLine(main, t);
  if (events.length || notes.length) main.append(el("h2", "近期动态"));
  for (const e of events) eventLine(main, e, ctx.now);
  for (const n of notes) noticeLine(main, n);
  if (clubs.length) {
    const list = el("details");
    list.append(el("summary", "附近的社团 · " + clubs.length));
    for (const c of clubs) directory(list, c);
    aside.append(list);
  }
  main.append(el("h2", "同学问答"));
  for (const t of threads) threadLine(main, t);
  if (!threads.length) main.append(el("p", "还没有可见的讨论。"));
  main.append(contextLink("提出问题", { place: v.id }));
  if (official?.description) main.append(ctx.locationNotes(official.description));
}
export async function search(view, ctx) {
  const { params } = ctx,
    q = params.q || "",
    kind = params.kind || "",
    offset = +params.offset || 0;
  view.append(el("h1", "搜索校园"));
  const input = searchForm(view, "search", params, "地名、房间、活动或讨论");
  const tabs = row();
  view.append(tabs);
  for (const [key, label] of Object.entries({
    "": "全部",
    PLACE: "地点",
    RESOURCE: "资源",
    CLUB: "社团",
    NPC: "校园人物",
    event: "活动",
    notice: "公告",
    thread: "帖子",
  }))
    tabs.append(
      nav(
        label,
        pageLink("search", { q, kind: key }),
        key === kind ? "action primary" : "action",
      ),
    );
  if (!q && !kind) {
    for (const text of ["找三个人能讨论的地方", "社团开放日怎么参加", "丢了东西去哪里找"])
      view.append(nav(text, "search?q=" + text, "tab"));
    requestAnimationFrame(() => input.focus());
    return;
  }
  const all = Object.values(await atlas()),
    related = all.filter(
      (v) =>
        !v.aliasFor &&
        (!kind ||
          kind === v.kind ||
          (kind === "PLACE" && ["POINT", "GATE"].includes(v.kind))) &&
        matches(v, q),
    );
  const list = box("reading");
  view.append(list);
  if (/丢了|失物|招领|遗失/.test(q))
    list.append(el("p", "请通过学校资源页查找相应支持。不要在讨论区公开联系方式或认领凭据。"));
  if (related.length) {
    list.append(el("h2", "校园目录"));
    for (const v of related.slice(offset, offset + (kind ? 30 : 8))) directory(list, v);
    if (kind) more(list, "search", params, related.length - offset, 30);
    else if (related.length > 8)
      list.append(nav("更多目录结果", pageLink("search", { q, kind: related[0].kind })));
  }
  for (const [type, endpoint, heading, render, size] of [
    ["event", "events", "活动", eventLine, 50],
    ["notice", "notices", "公告", noticeLine, 40],
    ["thread", "discussions", "讨论", threadLine, 40],
  ]) {
    if (kind && kind !== type) continue;
    const rows = await api(endpoint + "?" + urlParams({ q, offset }));
    if (!rows.length) continue;
    list.append(el("h2", heading));
    for (const v of rows.slice(0, kind ? size : 5)) render(list, v, ctx.now);
    if (kind) more(list, "search", params, rows.length, size);
    else if (rows.length > 5)
      list.append(nav("更多" + heading, pageLink("search", { q, kind: type })));
  }
  if (!list.children.length)
    list.append(el("p", "没有找到匹配内容。"), contextLink("去提问", { title: q }));
}
export async function community(view, ctx, channels) {
  const [lib, questions, items] = await Promise.all([
    library(),
    api("discussions?filter=open"),
    atlas(),
  ]);
  const left = box("reading", el("h2", "等待回答")),
    right = box("schedule", el("h2", "我订阅的"));
  if (!questions.length) left.append(el("p", "暂时没有待回答的问题。"));
  for (const t of questions.slice(0, 5)) threadLine(left, t);
  for (const sub of lib.subscriptions.filter((s) => s.target.startsWith("channel:")))
    right.append(nav(sub.label, "channel/" + sub.target.slice(8), "tab"));
  if (right.children.length === 1) right.append(el("p", "加入频道后可以订阅成员通知。"));
  const nearby = picker(
    right,
    "附近的地点",
    "nearby",
    Object.values(items).filter((v) => v.kind === "PLACE"),
  );
  nearby.addEventListener("change", () => {
    if (nearby.value) location.hash = "place/" + nearby.value;
  });
  view.append(
    box("section-title", el("h1", "校园社区"), contextLink("发起提问", {})),
    box("split", left, right),
    el("h2", "校园频道"),
  );
}
export async function channelPage(view, ctx, c) {
  if (c.joined || me.role === "DEVELOPER") {
    const lib = await library();
    view.append(
      toggle(
        ctx,
        "channel:" + c.id,
        lib.subscriptions.some((s) => s.target === "channel:" + c.id),
        true,
      ),
    );
  }
  const notes = await api("notices?channel=" + c.id);
  for (const n of notes) noticeLine(view, n);
  const rows = await api("discussions?filter=activities&channel=" + c.id);
  if (rows.length) view.append(el("h2", "关联活动"));
  for (const t of rows) threadLine(view, t);
  view.append(
    row(contextLink("在这里提问", { channel: c.id }), nav("常用资料", "search?kind=RESOURCE")),
  );
}

export async function ask(view, ctx) {
  const { place, event, channel, notice, title: subject } = ctx.params;
  let n = notice ? await api("notices/" + notice) : null;
  const rooms = (await api("rooms")).filter(
    (r) =>
      r.kind === "TOPIC" &&
      (!r.owner_only || r.govern) &&
      (!channel || r.channel_id == channel) &&
      (!n?.channel_id || (r.channel_id === n.channel_id && !r.public_read)),
  );
  view.append(el("h1", "向同学提问"));
  if (!rooms.length) {
    view.append(
      el("p", "当前没有可发帖的话题分区。请加入合适的频道，或联系频道主开放话题分区。"),
      nav("浏览频道", "channels"),
    );
    if (!me.id) view.append(button("登录后查看成员分区", () => ctx.login()));
    return;
  }
  const selected = rooms.find((r) => r.id == ctx.params.room) || rooms[0];
  if (!ctx.params.room) {
    history.replaceState(null, "", "#" + pageLink("ask", { ...ctx.params, room: selected.id }));
  }
  const select = picker(
    view,
    "话题分区",
    "targetRoom",
    rooms.map(roomOption),
    selected.id,
    true,
  );
  select.addEventListener("change", () => {
    if (select.value) location.hash = pageLink("ask", { ...ctx.params, room: select.value });
  });
  const r = rooms.find((v) => v.id == select.value);
  if (!r) throw Error("请重新选择话题分区");
  const f = ctx.composer(r, null, null, { place, event, subject, n });
  view.append(
    el(
      "small",
      r.joined
        ? "发帖前请检查所选频道和可见范围。"
        : "发送时将加入所选频道。登录后仍须确认发布。",
    ),
    f,
  );
}
