export const page = document.querySelector("#page"),
  me = { id: 0, role: "GUEST" };
export function el(tag, text = "", cls = "") {
  const n = document.createElement(tag);
  if (text !== null) n.textContent = text;
  if (cls) n.className = cls;
  return n;
}
export const link = (text, path) => {
  const a = el("a", text);
  a.href = "#" + path;
  return a;
};
export function button(text, action, cls = "") {
  const b = el("button", text, cls);
  b.type = "button";
  b.onclick = async () => {
    b.disabled = true;
    try {
      await action();
    } catch (e) {
      say(e.message);
    } finally {
      b.disabled = false;
    }
  };
  return b;
}
export function cover(title, sub = "", cls = "") {
  const h = el("section", "", "cover " + cls);
  h.append(el("h1", title));
  if (sub) h.append(el("p", sub));
  return h;
}
export function row(...items) {
  const n = el("div", "", "actions");
  n.append(...items);
  return n;
}
export function input(parent, label, name, value = "", type = "text") {
  const l = el("label", label),
    n = el(type === "textarea" ? "textarea" : "input");
  if (type !== "textarea") n.type = type;
  n.name = name;
  if (type === "checkbox") {
    n.checked = Boolean(value);
    n.value = "on";
  } else n.value = value ?? "";
  l.append(n);
  parent.append(l);
  return n;
}
let timer;
export function say(text) {
  const p = document.querySelector("#status");
  p.textContent = text;
  clearTimeout(timer);
  timer = setTimeout(() => (p.textContent = ""), 4800);
}
export async function api(path, method = "GET", data) {
  const headers = {};
  let body;
  if (method !== "GET") {
    headers["X-CSRF-TOKEN"] = me.csrf;
    if (data instanceof FormData) {
      body = data;
    } else if (data !== undefined) {
      headers["Content-Type"] = "application/json";
      body = JSON.stringify(data);
    }
  }
  const r = await fetch("/api/" + path, {
    method,
    headers,
    body,
    cache: "no-store",
  });
  const t = await r.text();
  let result;
  try {
    result = JSON.parse(t);
  } catch {
    result = null;
  }
  if (!r.ok)
    throw Object.assign(
      Error(
        result?.message ||
          {
            401: "请登录在线账号",
            403: "当前身份没有操作权限",
            404: "找不到可访问的资料",
            409: "内容已变更，请刷新",
            429: "操作太频繁，请稍后重试",
          }[r.status] ||
          "请求失败 " + r.status,
      ),
      { status: r.status },
    );
  return result;
}
export async function identity() {
  const state = await api("me");
  delete me.profile;
  Object.assign(me, state);
  const a = document.querySelector("#identity");
  a.textContent = me.id ? Array.from(me.profile.nickname)[0] : "登录";
  a.title = me.id ? me.profile.nickname + " · 我的手记" : "登录";
  a.setAttribute("aria-label", a.title);
  if (me.profile?.has_avatar) {
    const img = el("img");
    img.alt = "";
    img.src = "/api/accounts/" + me.id + "/avatar";
    a.replaceChildren(img);
  }
  document.querySelector("#work").hidden = !(
    ["DEVELOPER", "ADMIN"].includes(me.role) ||
    me.profile?.organizes ||
    me.profile?.has_events
  );
}
export function form(title, fields, submit, action) {
  const f = el("form", "", "sheet");
  if (title) f.append(el("h3", title));
  for (const [label, name, initial, type] of fields) {
    const i = input(f, label, name, initial, type);
    if (["group", "account", "owner", "target", "room", "entry", "object"].includes(name))
      i.dataset.choose = label;
  }
  const b = el("button", submit, "primary");
  f.append(b);
  f.onsubmit = async (e) => {
    e.preventDefault();
    b.disabled = true;
    try {
      await action(Object.fromEntries(new FormData(f)), f);
    } catch (err) {
      say(err.message);
    } finally {
      b.disabled = false;
    }
  };
  return f;
}
export const date = (v) =>
  v
    ? new Date(v).toLocaleString("zh-CN", {
        timeZone: "Asia/Shanghai",
        year: "numeric",
        month: "numeric",
        day: "numeric",
        hour: "2-digit",
        minute: "2-digit",
        hourCycle: "h23",
      })
    : "时间待定";
export function eventCard(e) {
  const n = el("article", "", "ticket");
  n.append(
    el("h2", e.title),
    el("strong", e.cancelled ? "已取消" : "活动进行安排中"),
    el("p", date(e.starts_at) + " · " + e.place + " · " + e.gate),
    el("p", e.organizer + " · " + e.participation),
    el("small", "修订 " + e.revision),
    row(
      link("查看活动", "event/" + e.id),
      e.gate_id ? link("定位入口", "map/" + e.gate_id) : el("small", "暂无入口定位"),
    ),
  );
  return n;
}
