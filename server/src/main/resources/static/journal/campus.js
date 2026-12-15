import {find as ranked} from "./language/finder.js";
import { me, el, link, row, button, api, cover, say, input, date } from "../ui.js";
import {
  nav, placeName,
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

function walk(target) {
  const a = el("a", CampusLocale.word("online.2123215b0"), "action primary");
  a.href = "/native/index.html" + (target?.id ? "?target=" + encodeURIComponent(target.id) : "");
  a.target = "_blank";
  a.rel = "noopener noreferrer";
  a.title = CampusLocale.t("online.ceb1bf6fe");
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
    "aria-label": CampusLocale.t("online.4b4d27dc1"),
  });
  for (const outline of data.paths)
    canvas.append(svg("polygon", { points: outline.map((p) => p.join(",")).join(" ") }));
  for (const v of buildings) {
    const a = svg("a", { href: "#map/" + v.id, "aria-label": placeName(v) });
    a.append(
      svg("circle", { cx: v.x, cy: v.y, r: 18 }),
      svg("text", { x: v.x, y: v.y - 26, "text-anchor": "middle" }),
    );
    const name = placeName(v);
    if (name?.wjKey) {
      CampusLocale.bind(a.lastChild,name.wjKey);
      CampusLocale.bind(a,name.wjKey,'aria-label');
    } else a.lastChild.textContent = name;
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
    const name = placeName(d);
    if (name?.wjKey) {
      CampusLocale.bind(pin.lastChild,name.wjKey);
      CampusLocale.bind(pin,name.wjKey,'aria-label');
    } else pin.lastChild.textContent = name;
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
      button(CampusLocale.word("online.80f8fbcfa"), () => {
        zoom = Math.min(8, zoom * 1.5);
        redraw();
      }),
      button(CampusLocale.word("online.290f68030"), () => {
        zoom = Math.max(1, zoom / 1.5);
        redraw();
      }),
      nav(CampusLocale.word("online.23e60cb4f"), "map"),
      el("small", CampusLocale.word("online.34cbd926e")),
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
    target?.kind === "GATE" ? buildings.find((v) => v.doors.includes(target.replacement || target.id)) : target;
  if (ctx.id && selected?.kind !== "PLACE") throw Error(CampusLocale.t("online.bec0d46fd"));
  const panel = box("schedule"),
    map = mapDrawing({ ...data, items }, buildings, selected, target?.retired ? items[target.replacement] : target);
  view.append(box("section-title", el("h1", CampusLocale.word("online.38d08b702")), walk(target)), box("split", map, panel));
  const selector = picker(panel, CampusLocale.t("online.5b46860a8"), "destination", buildings, selected?.id);
  selector.addEventListener("change", () => (location.hash = "map/" + selector.value));
  if (selected) {
    panel.append(
      el("h2", placeName(selected)),
      target.kind === "GATE" ? el("p", {readCopy:()=>CampusLocale.t("online.3e9dca79a") + placeName(target)}) : "",
      target.kind === "GATE" ? pill(CampusLocale.word(target.retired ? "door.retired" : "door.game")) : "",
    );
    for (const door of selected.doors)
      if (items[door])
        panel.append(
          nav(
            placeName(items[door]),
            "map/" + door,
            door === target.id ? "action primary" : "action",
          ),
        );
    panel.append(
      row(
        nav(CampusLocale.word("online.2966dfd93"), "place/" + selected.id),
        contextLink(CampusLocale.word("online.38744132b"), { place: selected.id }),
      ),
    );
    const events = await api(
      "events?place=" + selected.id + "&day=" + day(ctx.now) + "&days=42",
    );
    for (const e of events) eventLine(map, e, ctx.now);
  } else
    panel.append(
      el("p", CampusLocale.word("online.454a93d3a")),
      nav(CampusLocale.word("online.0249f276f"), "search?kind=RESOURCE"),
    );
}
function related(v, o) {
  return (o.resource?.places || o.profile?.location || "")
    .split("|")
    .map((t) => t.trim())
    .includes(v.title);
}
function description(v, original) {
  const key = "target." + v.id + ".body";
  if (Object.hasOwn(CampusWords,key)) return CampusLocale.word(key);
  return original ? {readCopy:()=>CampusLocale.t("language.original") + " · " + original} : "";
}
function directory(parent, v) {
  return line(
    parent,
    title(v),
    "place/" + v.id,
    description(v, v.resource?.summary || v.profile?.summary || v.summary || v.keywords),
    v.image,
  );
}
export async function place(view, ctx) {
  const items = await atlas(),
    all = Object.values(items),
    v = items[ctx.id];
  const official = (await api("official")).find((i) => i.id === (v?.legacy || ctx.id))?.fields;
  if (!v && !official) throw Error(CampusLocale.t("online.e93964b44"));
  if (!v) {
    view.append(
      cover(official.name, official.text),
      ctx.locationNotes(official.description || ""),
      nav(CampusLocale.word("online.05bc62383"), "go/" + ctx.id),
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
        el("h1", official?.name || placeName(v) || v.title),
        official?.name ? pill(CampusLocale.word("language.original")) : "",
      ),
    ),
    main = box("reading"),
    aside = box("schedule", el("h2", CampusLocale.word("online.91a0f26d2")));
  if (v.kind==="CLUB") view.append(el("p",CampusLocale.t("talk.query")));
  if (/^(npc:|cat-)/.test(v.id)) {
    const {portrait}=await import("./portrait.js");
    await portrait(banner,v.id,v.cn||v.title);
  }
  if (v.image) banner.append(photo(v.image, v.caption || v.title, "landscape", true));
  view.append(link(CampusLocale.word("online.6c0c8e268"), "map"), banner, box("split", main, aside));
  const mark = lib.marks.some((i) => i.target === v.id);
  aside.append(row(toggle(ctx, v.id, mark), contextLink(CampusLocale.word("online.ec9f14e7e"), { place: v.id })));
  if (v.kind === "PLACE") {
    aside.append(nav(CampusLocale.word("online.48ac3b45d"), "map/" + v.id), el("h3", CampusLocale.word("online.b7401ec56")));
    if (!v.doors.length) aside.append(el("p", CampusLocale.word("online.4078de825")));
    for (const d of v.doors)
      if (items[d]) aside.append(nav(placeName(items[d]), "map/" + d, "tab"));
  }
  if (v.kind === "GATE") aside.append(el("p", CampusLocale.word(v.retired ? "door.retired" : "door.game")));
  if (v.kind === "GATE") aside.append(nav(CampusLocale.word("online.4f50b403f"), "map/" + v.id));
  if (v.resource) {
    const r = v.resource;
    main.append(
      pill(r.category),
      el("p", description(v,r.summary), "lead"),
      external(CampusLocale.t("online.1359ea358"), r.url || r.source),
      el(
        "p",
        r.reviewed
          ? CampusLocale.t("online.e29ef7c09") + r.reviewed + CampusLocale.t("online.0ea5e60cf")
          : CampusLocale.t("online.8d1ad145b"),
      ),
    );
    for (const b of all.filter((o) => o.kind === "PLACE" && related(o, v))) directory(aside, b);
  } else {
    const text = official?.summary || v.summary || official?.text || v.profile?.summary;
    if (official?.summary || official?.text) main.append(pill(CampusLocale.word("language.original")),el("p",text,"lead"));
    else if (text) main.append(el("p",description(v,text),"lead"));
    if (v.source_url || official?.link)
      main.append(external(v.source_label || CampusLocale.t("online.209d14597"), official?.link || v.source_url));
  }
  aside.append(
    button(
      CampusLocale.word("online.0f499de41"),
      ctx.guarded(async () => {
        const reason = prompt(CampusLocale.t("online.9519fc060"));
        if (reason) {
          await api("feedback", "PUT", { target: v.id, reason });
          say(CampusLocale.t("online.9f68ade03"));
        }
      }),
    ),
  );
  const resources = all.filter((o) => o.resource && related(v, o)),
    clubs = all.filter((o) => o.profile && (v.id==="place:community-center-e" || v.id==="point:clubs" || related(v, o)));
  if (resources.length) main.append(el("h2", CampusLocale.word("online.e2efc1749")));
  for (const r of resources) directory(main, r);
  if (guide.length) main.append(el("h2", CampusLocale.word("online.d0bce342d")));
  for (const t of guide) threadLine(main, t);
  if (events.length || notes.length) main.append(el("h2", CampusLocale.word("online.3438c56cc")));
  for (const e of events) eventLine(main, e, ctx.now);
  for (const n of notes) noticeLine(main, n);
  if (clubs.length) {
    const list = el("details");
    list.append(el("summary", CampusLocale.t("online.ab126b27a") + clubs.length));
    for (const c of clubs) directory(list, c);
    aside.append(list);
  }
  main.append(el("h2", CampusLocale.word("online.d2a86ceb1")));
  for (const t of threads) threadLine(main, t);
  if (!threads.length) main.append(el("p", CampusLocale.word("online.55945163b")));
  main.append(contextLink(CampusLocale.word("online.4bb90ee6b"), { place: v.id }));
  if (official?.description) main.append(ctx.locationNotes(official.description));
}
export async function search(view, ctx) {
  const { params } = ctx,
    q = params.q || "",
    kind = params.kind || "",
    offset = +params.offset || 0;
  view.append(el("h1", CampusLocale.word("online.f68a15f08")));
  const input = searchForm(view, "search", params, CampusLocale.t("online.3694a977b"));
  const tabs = row();
  view.append(tabs);
  for (const [key, label] of Object.entries({
    "": CampusLocale.t("online.5c55a6793"),
    PLACE: CampusLocale.t("online.253ac66fb"),
    RESOURCE: CampusLocale.t("online.daa6d02a5"),
    CLUB: CampusLocale.t("online.5874287aa"),
    NPC: CampusLocale.t("online.3751e81f3"),
    event: CampusLocale.t("online.9e9bead81"),
    notice: CampusLocale.t("online.069c0ecbf"),
    thread: CampusLocale.t("online.88c0323c5"),
  }))
    tabs.append(
      nav(
        label,
        pageLink("search", { q, kind: key }),
        key === kind ? "action primary" : "action",
      ),
    );
  if (!q && !kind) {
    for (const text of [CampusLocale.t("online.f77f30abd"), CampusLocale.t("online.67f509395"), CampusLocale.t("online.189c977a9")])
      view.append(nav(text, "search?q=" + text, "tab"));
    requestAnimationFrame(() => input.focus());
    return;
  }
  if (ctx.params.schedule === "empty") view.append(el("p",CampusLocale.word("letters.clubs")));
  const index=await fetch('/journal/finder-index.json').then(r=>r.json());
  const hits=ranked(index,q);
  const rank=new Map(hits.map((h,i)=>[h.id,i]));
  if(hits[0]?.id==="events")view.append(nav(CampusLocale.word("talk.today"),"events"));
  if(hits[0]?.photo)view.append(el("p",CampusLocale.t("find.photo")));
  if(hits[0]?.reason==="room")view.append(el("p",CampusLocale.t("find.room")));
  const all = Object.values(await atlas()),
    related = all.filter(
      (v) =>
        !v.aliasFor && !v.retired &&
        (!kind ||
          (kind === "study" && v.id.startsWith("study:")) ||
          kind === v.kind ||
          (kind === "PLACE" && ["POINT", "GATE"].includes(v.kind))) &&
        (rank.has(v.id)||matches(v,q)),
    ).sort((a,b)=>(rank.get(a.id)??1e6)-(rank.get(b.id)??1e6));
  const list = box("reading");
  view.append(list);
  if (/丢了|失物|招领|遗失|lost|found/i.test(q))
    list.append(el("p", CampusLocale.word("online.2c1b655f5")));
  if (related.length) {
    list.append(el("h2", CampusLocale.word("online.7b3d1522c")));
    for (const v of related.slice(offset, offset + (kind ? 30 : 8))) directory(list, v);
    if (kind) more(list, "search", params, related.length - offset, 30);
    else if (related.length > 8)
      list.append(nav(CampusLocale.word("online.f119c9360"), pageLink("search", { q, kind: related[0].kind })));
  }
  for (const [type, endpoint, heading, render, size] of [
    ["event", "events", CampusLocale.t("online.9e9bead81"), eventLine, 50],
    ["notice", "notices", CampusLocale.t("online.069c0ecbf"), noticeLine, 40],
    ["thread", "discussions", CampusLocale.t("online.3cef912ce"), threadLine, 40],
  ]) {
    if (kind && kind !== type) continue;
    const rows = await api(endpoint + "?" + urlParams({ q, offset }));
    if (!rows.length) continue;
    list.append(el("h2", heading));
    for (const v of rows.slice(0, kind ? size : 5)) render(list, v, ctx.now);
    if (kind) more(list, "search", params, rows.length, size);
    else if (rows.length > 5)
      list.append(nav(CampusLocale.t("online.38844b135") + heading, pageLink("search", { q, kind: type })));
  }
  if (!list.children.length)
    list.append(el("p", CampusLocale.word("online.32c977c7c")), contextLink(CampusLocale.word("online.2151f6f15"), { title: q }));
}
export async function community(view, ctx, channels) {
  const [lib, questions, items] = await Promise.all([
    library(),
    api("discussions?filter=open"),
    atlas(),
  ]);
  const left = box("reading", el("h2", CampusLocale.word("online.ed16bd1db"))),
    right = box("schedule", el("h2", CampusLocale.word("online.6c3de7633")));
  if (!questions.length) left.append(el("p", CampusLocale.word("online.3af4efacc")));
  for (const t of questions.slice(0, 5)) threadLine(left, t);
  for (const sub of lib.subscriptions.filter((s) => s.target.startsWith("channel:")))
    right.append(nav(sub.label, "channel/" + sub.target.slice(8), "tab"));
  if (right.children.length === 1) right.append(el("p", CampusLocale.word("online.bc5382eaa")));
  const nearby = picker(
    right,
    CampusLocale.t("online.f5b9a0616"),
    "nearby",
    Object.values(items).filter((v) => v.kind === "PLACE"),
  );
  nearby.addEventListener("change", () => {
    if (nearby.value) location.hash = "place/" + nearby.value;
  });
  view.append(
    box("section-title", el("h1", CampusLocale.word("online.41e447402")), contextLink(CampusLocale.word("online.8de52a81a"), {})),
    box("split", left, right),
    el("h2", CampusLocale.word("online.fab07daaa")),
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
  if (rows.length) view.append(el("h2", CampusLocale.word("online.08f619094")));
  for (const t of rows) threadLine(view, t);
  view.append(
    row(contextLink(CampusLocale.word("online.83e98ca65"), { channel: c.id }), nav(CampusLocale.word("online.e2efc1749"), "search?kind=RESOURCE")),
  );
}

export async function ask(view, ctx) {
  const { place, event, channel, notice, title: subject } = ctx.params;
  let n = notice ? await api("notices/" + notice) : null;
  const attached = event ? await api("events/" + event) : null;
  const rooms = (await api("rooms")).filter(
    (r) =>
      r.kind === "TOPIC" &&
      (!r.owner_only || r.govern) &&
      (!channel || r.channel_id == channel) &&
      (!attached?.channel_id || (r.channel_id===attached.channel_id && (!attached.members_only || !r.public_read))) &&
      (!n?.channel_id || (r.channel_id === n.channel_id && !r.public_read)),
  );
  view.append(el("h1", CampusLocale.word("online.0876b6630")));
  if (!rooms.length) {
    view.append(
      el("p", CampusLocale.word("online.3e9d9fb43")),
      nav(CampusLocale.word("online.6cfc8bc31"), "channels"),
    );
    if (!me.id) view.append(button(CampusLocale.word("online.fb92b8d68"), () => ctx.login()));
    return;
  }
  const selected = rooms.find((r) => r.id == ctx.params.room) || rooms[0];
  if (!ctx.params.room) {
    history.replaceState(null, "", "#" + pageLink("ask", { ...ctx.params, room: selected.id }));
  }
  const select = picker(
    view,
    CampusLocale.t("online.763b4a2c7"),
    "targetRoom",
    rooms.map(roomOption),
    selected.id,
    true,
  );
  select.addEventListener("change", () => {
    if (select.value) location.hash = pageLink("ask", { ...ctx.params, room: select.value });
  });
  const r = rooms.find((v) => v.id == select.value);
  if (!r) throw Error(CampusLocale.t("online.76bf6e848"));
  const f = ctx.composer(r, null, null, { place, event, subject, n });
  view.append(
    el(
      "small",
      r.joined
        ? CampusLocale.t("online.59f5f9b26")
        : CampusLocale.t("online.0ae0c6501"),
    ),
    f,
  );
}
