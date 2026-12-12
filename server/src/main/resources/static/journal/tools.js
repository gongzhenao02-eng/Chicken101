import { me, el, link, row, input, button, api, date, say } from "../ui.js";

export const nav = (text, path, cls = "action") =>
  Object.assign(link(text, path), { className: cls });
export const box = (cls, ...children) => {
  const n = el("div", "", cls);
  n.append(...children);
  return n;
};
export const pill = (t) => el("span", t, "pill");
export const title = (v, suffix = "") =>
  [v?.cn, v?.title || v?.name || v?.nickname, suffix].filter(Boolean).join(" · ");
export const local = (v) =>
  v ? new Date(Date.parse(v) + 28800000).toISOString().slice(0, 16) : "";
export const day = (v) => local(v).slice(0, 10);
export const hh = (v) => local(v).slice(11);
export const shift = (d, steps) =>
  new Date(Date.parse(d + "T12:00:00Z") + steps * 86400000).toISOString().slice(0, 10);
export const stamp = (v) => (v ? v + (v.length === 16 ? ":00" : "") + "+08:00" : null);
export const formatDay = (d) =>
  new Date(d + "T12:00:00+08:00").toLocaleDateString("zh-CN", {
    month: "long",
    day: "numeric",
    weekday: "long",
    timeZone: "Asia/Shanghai",
  });
export const urlParams = (values) =>
  new URLSearchParams(Object.entries(values).filter(([, v]) => v !== "" && v != null));
export const pageLink = (path, params) => path + "?" + urlParams(params);
export function external(label, source) {
  try {
    const u = new URL(source);
    if (u.protocol !== "https:" || u.username || u.password) return "";
    return Object.assign(el("a", label + " ↗ " + u.hostname), {
      href: u.href,
      target: "_blank",
      rel: "noopener noreferrer",
    });
  } catch {
    return "";
  }
}
export function photo(name, alt = "", cls = "thumb", eager = false) {
  if (!name) return "";
  return Object.assign(el("img", "", cls), {
    alt,
    src: "/journal/img/" + name,
    loading: eager ? "eager" : "lazy",
    onerror(e) {
      e.target.remove();
    },
  });
}
let data;
export async function atlas() {
  if (!data)
    data = api("landmarks").catch((e) => {
      data = null;
      throw e;
    });
  return data;
}
export const summary = (v) =>
  [
    v.cn,
    v.title,
    v.label,
    v.keywords,
    v.summary,
    v.profile?.location,
    v.resource?.summary,
    v.resource?.category,
    v.resource?.places,
  ]
    .filter(Boolean)
    .join(" ");
export const matches = (v, q) =>
  q
    .trim()
    .toLowerCase()
    .split(/\s+/)
    .every((word) => summary(v).toLowerCase().includes(word));
export function options(parent, label, name, items, value = "") {
  const l = el("label", label),
    select = el("select");
  select.name = name;
  for (const [key, text] of items) select.add(new Option(text, key));
  l.append(select);
  parent.append(l);
  if (value !== "" || items.some(([k]) => k === "")) select.value = value;
  return select;
}

const prefix = "dku.journal.";
const memory = new Map();
function read(key) {
  try {
    return JSON.parse(sessionStorage.getItem(prefix + key)) ?? memory.get(key);
  } catch {
    return memory.get(key);
  }
}
function save(key, val) {
  memory.set(key, val);
  try {
    sessionStorage.setItem(prefix + key, JSON.stringify(val));
  } catch {
    say("浏览器未启用存储，草稿仅保留到页面刷新前。");
  }
}
function keys() {
  try {
    return [
      ...new Set([
        ...memory.keys(),
        ...Object.keys(sessionStorage)
          .filter((k) => k.startsWith(prefix))
          .map((k) => k.slice(prefix.length)),
      ]),
    ];
  } catch {
    return [...memory.keys()];
  }
}
export const drafts = {
  get: read,
  set: save,
  delete(key) {
    memory.delete(key);
    try {
      sessionStorage.removeItem(prefix + key);
    } catch {}
  },
  clear() {
    keys().forEach((k) => this.delete(k));
  },
  all() {
    return keys()
      .filter((k) => k.startsWith(me.id + "|"))
      .map((k) => [k, read(k)])
      .filter(([, v]) => v);
  },
};
export function preserve(f, route) {
  const key = me.id + "|" + route;
  const value = drafts.get(key) || { clientId: crypto.randomUUID() };
  const status = el(
    "small",
    value.touched ? "已恢复本机草稿" : "草稿保存在当前标签页",
    "draft",
  );
  status.setAttribute("role", "status");
  f.append(status);
  for (const i of f.elements) {
    if (!i.name || !(i.name in value) || i.type === "file") continue;
    if (i.type === "checkbox") i.checked = !!value[i.name];
    else i.value = value[i.name] ?? "";
  }
  const store = () => {
    if (!key.startsWith(me.id + "|")) return;
    for (const i of f.elements)
      if (i.name && i.type !== "file" && i.type !== "password")
        value[i.name] = i.type === "checkbox" ? (i.checked ? i.value : "") : i.value;
    value.touched = true;
    drafts.set(key, value);
    status.textContent = "已保存本机草稿 · 尚未发布";
  };
  f.addEventListener("input", store);
  f.addEventListener("change", store);
  return { key, value, store, status };
}

export function picker(parent, label, name, choices, value = "", required = false) {
  const wrap = box("picker"),
    q = input(wrap, "搜索" + label, "", "", "search");
  q.placeholder = "名称、简称或关键词";
  const list = options(wrap, label, name, [], value),
    preview = box("picked");
  list.required = required;
  wrap.append(preview);
  parent.append(wrap);
  let items = [],
    seq = 0;
  const recent = "recent." + me.id + "." + name;
  function show() {
    const item = items.find((x) => String(x.id) === list.value);
    preview.replaceChildren();
    if (item?.image) preview.append(photo(item.image, item.cn || item.title));
    if (item)
      preview.append(el("small", item.detail || item.text || item.keywords || title(item)));
  }
  function draw(rows, selected) {
    items = rows;
    const order = read(recent) || [];
    const score = (x) => (order.includes(String(x.id)) ? order.indexOf(String(x.id)) : 99);
    list.replaceChildren(new Option(required ? "请选择" + label : "不关联" + label, ""));
    const counts = new Map();
    for (const item of [...rows].sort((a, b) => score(a) - score(b))) {
      const text = item.text || title(item);
      const count = (counts.get(text) || 0) + 1;
      counts.set(text, count);
      list.add(
        new Option(
          (score(item) < 99 ? "最近 · " : "") +
            text +
            (count > 1 ? " （同名 " + count + "）" : ""),
          item.id,
        ),
      );
    }
    list.value = String(selected || "");
    if (list.selectedIndex < 0) list.selectedIndex = 0;
    show();
    if (!rows.length) preview.append(el("small", "没有匹配的选项"));
  }
  async function search(selected = list.value) {
    const request = ++seq;
    const rows =
      typeof choices === "function"
        ? await choices(q.value)
        : choices.filter(
            (i) => matches(i, q.value) || i.text?.toLowerCase().includes(q.value.toLowerCase()),
          );
    if (seq === request) {
      const current = list.value;
      draw(rows, selected);
      if (current && list.value !== current)
        list.dispatchEvent(new Event("change", { bubbles: true }));
    }
  }
  q.oninput = () => search().catch((e) => say(e.message));
  q.onkeydown = (e) => {
    if (e.key === "ArrowDown" || e.key === "Enter") {
      e.preventDefault();
      list.focus();
    }
  };
  list.onchange = () => {
    if (list.value)
      save(
        recent,
        [list.value, ...(read(recent) || []).filter((x) => x !== list.value)].slice(0, 5),
      );
    show();
  };
  list.refill = (rows, v = "") => {
    choices = rows;
    q.value = "";
    draw(rows, v);
  };
  list.update = show;
  list.ready = search(value);
  list.ready.catch((e) => say(e.message));
  return list;
}
export const eventOption = (e) => ({
  ...e,
  text: [e.title, date(e.starts_at), e.organizer, e.cancelled ? "已取消" : e.gate].join(" · "),
});
export const eventChoices = (initial) => async (q) => {
  const rows = await api("events?" + urlParams({ q }));
  if (!q && initial && !rows.some((e) => e.id == initial))
    rows.unshift(await api("events/" + initial));
  return rows.map(eventOption);
};
export const roomOption = (r) => ({
  ...r,
  text: [r.channel_name, r.shelf_name, r.name, r.joined ? "成员" : "可浏览"].join(" · "),
});
export const people =
  (channel, invite = false) =>
  async (q) =>
    (await api("people?" + urlParams({ channel, invite, q }))).map((i) => ({
      ...i,
      text: [i.nickname, i.bio?.slice(0, 36)].filter(Boolean).join(" · "),
    }));

export async function hydrate(view, channel) {
  for (const node of view.querySelectorAll("input[data-choose]")) {
    const name = node.name,
      wrap = box("");
    let choices;
    switch (name) {
      case "group":
        choices = channel.groups;
        break;
      case "account":
      case "owner":
        choices = people(channel?.id, !!channel);
        break;
      case "target":
        choices = Object.values(await atlas()).filter(
          (v) => !v.legacy && ["PLACE", "CLUB", "NPC", "POINT"].includes(v.kind),
        );
        break;
      case "object":
        choices = (await api("official?edit=true"))
          .filter((i) => /^(npc|club):/.test(i.id))
          .map((i) => ({
            id: i.id,
            text: i.fields.name || i.fields.text?.slice(0, 50) || "校园人物",
          }));
        break;
      case "room":
        choices = (await api("rooms")).map(roomOption);
        break;
      case "entry": {
        const r = node.form.elements.room;
        choices = async (q) =>
          r.value
            ? (await api("discussions?" + urlParams({ q, room: r.value }))).map((t) => ({
                id: t.id,
                text: t.title + " · " + t.nickname,
              }))
            : [];
        r.addEventListener("change", () =>
          wrap.querySelector("input").dispatchEvent(new Event("input")),
        );
        break;
      }
    }
    const select = picker(
      wrap,
      node.dataset.choose,
      name,
      choices,
      node.value,
      name !== "entry",
    );
    node.closest("label").replaceWith(wrap);
    await select.ready;
  }
}
export function more(parent, path, params, count, size) {
  const offset = Number(params.offset || 0),
    controls = row();
  if (offset)
    controls.append(
      nav("上一页", pageLink(path, { ...params, offset: Math.max(0, offset - size) })),
    );
  if (count >= size)
    controls.append(nav("下一页", pageLink(path, { ...params, offset: offset + size })));
  if (controls.children.length) parent.append(controls);
}
export function searchForm(parent, route, params = {}, label = "搜索校园") {
  const f = el("form", "", "search"),
    q = input(f, label, "q", params.q || "", "search");
  q.maxLength = 120;
  f.append(el("button", "搜索", "primary"), nav("清空", route));
  f.onsubmit = (e) => {
    e.preventDefault();
    location.hash = pageLink(route, { ...params, q: q.value.trim(), offset: 0 });
  };
  parent.append(f);
  return q;
}
export function contextLink(label, values) {
  return nav(label, pageLink("ask", values));
}
export function line(parent, text, path, sub = "", image = "", tag = "") {
  const a = link("", path);
  a.className = "line";
  a.append(
    photo(image),
    box("line-copy", el("strong", text), sub ? el("small", sub) : ""),
    tag ? pill(tag) : "",
    el("span", "›", "arrow"),
  );
  parent.append(a);
  return a;
}
export function threadLine(parent, t) {
  return line(
    parent,
    t.question || t.title || t.excerpt,
    "entry/" + (t.root_id || t.id) + (t.root_id ? "/" + t.id : ""),
    [t.nickname, t.room_name, date(t.created_at), t.root_id ? t.excerpt : ""]
      .filter(Boolean)
      .join(" · "),
    "",
    t.accepted_id ? "已解决" : t.kind === "QUESTION" ? "待回答" : "",
  );
}
export async function library() {
  return me.id ? api("library") : { marks: [], subscriptions: [] };
}
export function toggle(ctx, target, saved, subscribe = false) {
  return button(
    subscribe ? (saved ? "取消订阅" : "订阅") : saved ? "取消收藏" : "收藏",
    ctx.guarded(async () => {
      await api("library", "PUT", { target, saved: !saved, subscribe });
      await ctx.render();
      say(saved ? "已移除" : subscribe ? "已订阅" : "已收藏");
    }),
    saved ? "stamped" : "",
  );
}
