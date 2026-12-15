export const page = document.querySelector("#page"),
  me = { id: 0, role: "GUEST" };
export function el(tag, text = "", cls = "") {
  const n = document.createElement(tag);
  if (typeof text?.readCopy === "function") CampusLocale.watch(n,()=>n.textContent=text.readCopy());
  else if (text?.wjKey) CampusLocale.bind(n, text.wjKey);
  else if (text !== null) n.textContent = text;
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
  }).catch(() => { throw Error(CampusLocale.t("auth.network")); });
  const t = await r.text();
  let result;
  try {
    result = JSON.parse(t);
  } catch {
    result = null;
  }
  if (!r.ok) {
    const reason = {400:'invalid',401:'login',403:'denied',404:'missing',409:'changed',429:'rate'}[r.status] || 'failed';
    const message = (CampusLocale.state.lang === 'zh' && result?.message) ||
      CampusLocale.t('auth.' + reason, { code:r.status });
    throw Object.assign(Error(message), {status:r.status});
  }
  return result;
}
let firstIdentity = true;
export async function identity() {
  const state = await api("me");
  delete me.profile;
  Object.assign(me, state);
  CampusLocale.identify(Number(me.id) || 0, me.profile?.ui_language, firstIdentity);
  firstIdentity = false;
  const a = document.querySelector("#identity");
  a.textContent = me.id ? Array.from(me.profile.nickname)[0] : CampusLocale.t("online.1e2df9c30");
  a.title = me.id ? me.profile.nickname + CampusLocale.t("online.89e058364") : CampusLocale.t("online.1e2df9c30");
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
    ? CampusLocale.date(v)
    : CampusLocale.t("online.b10b29ca4");
export function eventCard(e) {
  const n = el("article", "", "ticket");
  n.append(
    el("h2", e.title),
    el("strong", e.cancelled ? CampusLocale.t("online.a37778f17") : CampusLocale.t("online.35cbe2567")),
    el("p", date(e.starts_at) + " · " + e.place + " · " + e.gate),
    el("p", e.organizer + " · " + e.participation),
    el("small", CampusLocale.t("online.1c4883995") + e.revision),
    row(
      link(CampusLocale.word("online.6a355d587"), "event/" + e.id),
      e.gate_id ? link(CampusLocale.word("online.88dbf0653"), "map/" + e.gate_id) : el("small", CampusLocale.word("online.38329baad")),
    ),
  );
  return n;
}
