import {
  page,
  me,
  el,
  link,
  button,
  cover,
  row,
  input,
  say,
  api,
  identity,
  form,
  date,
  eventCard,
} from "./ui.js";
import { workbench, channelTools } from "./work.js";
import { archive, archiveCalendar } from "./legacy.js";
import { drafts, preserve, hydrate, nav } from "./journal/tools.js";
import {L,report} from "./journal/life.js";
import { route, setupComposer, guide } from "./journal/routes.js";
const cleanup = [];
const broadcast = window.BroadcastChannel ? new BroadcastChannel("campus-account") : null;
let generation = 0,
  stream = null,
  pendingLogin = null,
  registering = false,
  activePath = "",
  timer = null;
const positions = new Map(),
  dlg = document.querySelector("#auth"),
  authForm = document.querySelector("#authForm");
function authMode(reg) {
  registering = reg;
  authForm.nickname.required = reg;
  authForm.username.pattern = reg ? "[a-zA-Z0-9_.\\-]{3,48}" : ".+";
  authForm.username.title = CampusLocale.t("online.e3332f282");
  authForm.password.minLength = reg ? 10 : 1;
  authForm.password.autocomplete = reg ? "new-password" : "current-password";
  authForm.password.type = "password";
  document.querySelector("#showPass").textContent = CampusLocale.t("online.ffe21a671");
  document.querySelector("#nickLabel").hidden = !reg;
  authForm.querySelector("h2").textContent = reg ? CampusLocale.t("online.85beda38b") : CampusLocale.t("online.34dbab1a8");
  document.querySelector("#submitAuth").textContent = reg ? CampusLocale.t("online.e1ec379a4") : CampusLocale.t("online.1e2df9c30");
  document.querySelector("#toggleAuth").textContent = reg ? CampusLocale.t("online.e157c8eef") : CampusLocale.t("online.f48d12cf5");
  document.querySelector("#authError").textContent = "";
}
document.querySelector("#showPass").onclick = (e) => {
  const visible = authForm.password.type === "password";
  authForm.password.type = visible ? "text" : "password";
  e.currentTarget.textContent = visible ? CampusLocale.t("online.dd1d07bd9") : CampusLocale.t("online.ffe21a671");
};
function login(done) {
  pendingLogin = { route: location.hash, done };
  authMode(false);
  authForm.reset();
  document.querySelector("#authHint").textContent = done
    ? CampusLocale.t("online.dff3edd11")
    : CampusLocale.t("online.7084408fd");
  dlg.showModal();
  authForm.username.focus();
}
dlg.addEventListener("close", () => {
  authForm.reset();
  pendingLogin = null;
});
document.querySelector("#toggleAuth").onclick = () => authMode(!registering);
document.querySelector("#cancelAuth").onclick = () => dlg.close();
authForm.onsubmit = async (e) => {
  e.preventDefault();
  const b = document.querySelector("#submitAuth");
  b.disabled = true;
  try {
    const data = Object.fromEntries(new FormData(authForm));
    if (registering) {
      await api("register", "POST", data);
      authMode(false);
    }
    const r = await fetch("/login", {
      method: "POST",
      headers: { "X-CSRF-TOKEN": me.csrf },
      body: new URLSearchParams({
        username: data.username,
        password: data.password,
      }),
    });
    if (!r.ok) throw Error(r.status === 429 ? CampusLocale.t("online.4ef92793e") : CampusLocale.t("online.7b56521e7"));
    const pending = pendingLogin;
    await identity();
    positions.clear();
    broadcast?.postMessage("identity");
    dlg.close();
    if (pending?.route === location.hash) {
      const guest = drafts.get("0|" + path());
      if (guest) {
        drafts.set(me.id + "|" + path(), guest);
        drafts.delete("0|" + path());
      }
      try {
        await pending.done?.();
      } catch (err) {
        say(err.message);
      }
    }
    await render();
  } catch (err) {
    document.querySelector("#authError").textContent = err.message;
  } finally {
    b.disabled = false;
  }
};
document.querySelector("#identity").onclick = () =>
  me.id ? (location.hash = "profile/" + me.id) : login();
window.addEventListener("pagehide",resetPrivate);
async function logout() {
  resetPrivate();
  pendingLogin=null;
  await fetch("/logout", {
    method: "POST",
    headers: { "X-CSRF-TOKEN": me.csrf },
  }).then((r) => {
    if (!r.ok) throw Error(CampusLocale.t("online.817762ad1"));
  });
  resetPrivate();
  broadcast?.postMessage("logout");
  positions.clear();
  pendingLogin = null;
  delete me.profile;
  await identity();
  page.replaceChildren();
  location.hash = "today";
  await render();
}
function resetPrivate() {
  generation++;
  stream?.close();
  stream = null;
  clearTimeout(timer);
  cleanup.splice(0).forEach((fn) => fn());
  page.replaceChildren();
  positions.clear();
  drafts.clear();
  document.querySelector("#bell").classList.remove("unread");
  document.querySelector("#status").textContent = "";
  document.querySelectorAll("dialog[open]").forEach((d) => d.close());
}
if (broadcast)
  broadcast.onmessage = () => {
    resetPrivate();
    location.reload();
  };
const guarded = (fn) => () => (me.id ? fn() : login(fn));
const action = async (id, op, more = {}) =>
  api("entries/" + id + "/action", "POST", { action: op, ...more });
const path = () => location.hash.slice(1) || me.profile?.home || "today";
async function badge() {
  const identity = me.id,
    g = generation;
  const bell = document.querySelector("#bell");
  if (!identity) {
    delete bell.dataset.count;
    bell.setAttribute("aria-label",CampusLocale.t("online.4da199fae"));
    bell.classList.remove("unread");
    return;
  }
  try {
    const [notes, replies, reminders] = await Promise.all([
      api("notices?filter=inbox&unread=1"),
      api("discussions?filter=replies&unread=1"),
      api("reminders"),
    ]);
    if (g !== generation || identity !== me.id) return;
    const count = notes.filter(n=>!n.seen).length + replies.length + reminders.filter(e=>!e.seen).length;
    bell.dataset.count = String(count);
    bell.classList.toggle("unread", count > 0);
    bell.setAttribute("aria-label", CampusLocale.unread(count));
  } catch {
    bell.classList.remove("unread");
  }
}
function readPhoto(file) {
  if (!file?.size) return Promise.resolve("");
  if (file.size > 3 * 1024 * 1024) return Promise.reject(Error(CampusLocale.t("online.b92f37723")));
  return new Promise((done, fail) => {
    const r = new FileReader();
    r.onload = () => done(r.result.split(",")[1]);
    r.onerror = () => fail(Error(CampusLocale.t("online.6e0025786")));
    r.readAsDataURL(file);
  });
}
function photo(parent, id, type = "entries", alt = CampusLocale.t("online.7d7f79763")) {
  const image = el("img", "", "attachment");
  image.src = "/api/" + type + "/" + id + "/" + (type === "entries" ? "image" : "avatar");
  image.alt = alt;
  image.loading = "lazy";
  parent.append(image);
  image.onerror = () => image.replaceWith(el("p", CampusLocale.word("online.62cab5eba")));
}
function composer(r, parent = null, replyTarget = null, context = {}) {
  const chat = r.kind === "CHAT",
    f = el("form", "", "sheet");
  f.append(
    el(
      "h3",
      chat
        ? CampusLocale.t("online.295e9ea41")
        : parent
          ? CampusLocale.t("online.f88b7243c")
          : r.kind === "NOTICE"
            ? CampusLocale.t("online.86b25cd48")
            : CampusLocale.t("online.8adc75aad"),
    ),
  );
  if (!chat && !parent) input(f, CampusLocale.word("online.c3405f8c7"), "title");
  const body = input(f, chat ? CampusLocale.t("online.4da199fae") : CampusLocale.t("online.d661c3d96"), "body", "", "textarea");
  body.required = true;
  body.maxLength = chat ? 2000 : 8000;
  if (!chat && !parent && r.kind === "TOPIC") {
    const q = input(f, CampusLocale.word("online.db486a8c2"), "question", "", "checkbox");
    q.value = "yes";
    q.checked = !!context.place || !!context.event || !!context.n || !!context.subject;
    f.elements.title.value = context.subject || "";
  }
  if (r.kind === "TOPIC") {
    const file = input(f, CampusLocale.word("online.7835b4770"), "attachment", "", "file");
    file.accept = "image/png,image/jpeg";
    input(f,L("alt"),"alt");
  }
  const { key, value, store } = preserve(f, path());
  if(Number.isInteger(value.caret))requestAnimationFrame(()=>{body.focus();body.setSelectionRange(value.caret,value.caret);delete value.caret;});
  const ready = chat ? Promise.resolve() : setupComposer(f, r, value, context);
  ready.catch((err) => say(err.message));
  const b = el(
    "button",
    me.id ? (chat ? CampusLocale.t("online.edecf0ae6") : parent ? CampusLocale.t("online.cf945e21d") : CampusLocale.t("online.b61f333b9")) : CampusLocale.t("online.cdfd0860e"),
    "primary",
  );
  f.append(b);
  let composing = false;
  body.oncompositionstart = () => (composing = true);
  body.oncompositionend = () => (composing = false);
  body.onkeydown = (e) => {
    if (
      chat &&
      e.key === "Enter" &&
      !e.shiftKey &&
      !composing &&
      !e.isComposing &&
      e.keyCode !== 229
    ) {
      e.preventDefault();
      f.requestSubmit();
    }
  };
  f.onsubmit = async (e) => {
    e.preventDefault();
    if (b.disabled) return;
    b.disabled = true;
    try {
      await ready;
    } catch (err) {
      say(err.message);
      b.disabled = false;
      return;
    }
    b.disabled = false;
    store();
    if (!me.id) {
      const saved = { ...value, caret:body.selectionStart };
      login(() => {
        drafts.set(me.id + "|" + path(), saved);
        drafts.delete(key);
      });
      return;
    }
    b.disabled = true;
    try {
      if (!r.joined && !r.govern) {
        await api("channels/" + r.channel_id + "/join", "POST");
        r.joined = true;
      }
      const data = Object.fromEntries(new FormData(f));
      const image = await readPhoto(data.attachment);
      delete data.attachment;
      const posted = await api("rooms/" + r.id + "/entries", "POST", {
        ...data,
        image,
        question: data.question === "yes",
        mention: data.mention ? Number(data.mention) : null,
        event: data.event ? Number(data.event) : null,
        parent: replyTarget?.() || parent,
        clientId: value.clientId,
      });
      drafts.delete(key);
      f.reset();
      value.clientId = crypto.randomUUID();
      f.querySelector(".draft").textContent = CampusLocale.t("online.c2a8b1139");
      for (const n of ["body", "title", "event", "place"]) delete value[n];
      say(CampusLocale.t("online.60823aaec"));
      if (chat) {
        body.focus();
      } else if (parent) {
        await render();
      } else {
        location.hash = "entry/" + posted.id;
      }
    } catch (err) {
      say(err.message + CampusLocale.t("online.0cdabc102"));
    } finally {
      b.disabled = false;
    }
  };
  return f;
}
function card(e) {
  const n = el("article");
  n.append(
    link(e.title || e.body.slice(0, 65), "entry/" + e.id),
    el("p", e.nickname + " · " + date(e.edited_at), "meta"),
  );
  if (e.kind === "QUESTION") n.append(el("small", e.accepted_id ? CampusLocale.t("online.b7aae49b5") : CampusLocale.t("online.916bc753a")));
  return n;
}
function controls(e, room, refresh, extra = []) {
  const ops = row(...extra);
  const op = (label, fn) =>
    ops.append(
      button(label, () =>
        me.id
          ? (async () => {
              await fn();
              await refresh();
            })()
          : login(),
      ),
    );
  op(e.my_like ? CampusLocale.t("online.341f41d64") : CampusLocale.t("online.019775423") + e.likes, () => action(e.id, "like", { value: !e.my_like }));
  op(e.my_save ? CampusLocale.t("online.dca60869e") : CampusLocale.t("online.60a53514e"), () => action(e.id, "save", { value: !e.my_save }));
  const emoji = el("select");
  emoji.setAttribute("aria-label", CampusLocale.t("online.afde10458"));
  for (const v of ["", "🌱", "❤️", "👍", "🎉"]) {
    const o = el("option", v || CampusLocale.t("online.10f8ae2c8"));
    o.value = v;
    emoji.append(o);
  }
  emoji.value = e.my_emoji || "";
  emoji.onchange = async () => {
    if (!me.id) {
      login();
      return;
    }
    try {
      await action(e.id, "emoji", { value: emoji.value });
      say(CampusLocale.t("online.dc16ac3ea"));
    } catch (err) {
      say(err.message);
    }
  };
  ops.append(emoji);
  if (me.id === e.author_id) {
    op(CampusLocale.t("online.051836569"), () => {
      const body = prompt(CampusLocale.t("online.2746d275e"), e.body);
      return body === null ? null : action(e.id, "edit", { body });
    });
    op(CampusLocale.t("online.6b5819895"), () => confirm(CampusLocale.t("online.4647d4bb2")) && action(e.id, "withdraw"));
  }
  if (room.govern) {
    for (const [label, name, value] of [
      [e.locked ? CampusLocale.t("online.70fba17ff") : CampusLocale.t("online.ff9872a02"), "lock", !e.locked],
      [e.pinned ? CampusLocale.t("online.c92179b74") : CampusLocale.t("online.173f88d28"), "pin", !e.pinned],
      [CampusLocale.t("online.145219e72"), "hide", true],
    ])
      op(label, () => {
        const reason = prompt(CampusLocale.t("online.2cd3e6acb"));
        return reason && action(e.id, name, { reason, value });
      });
  }
  op(CampusLocale.t("online.d2433b5ad"), () => {
    return report(e.id);
  });
  if (me.id !== e.author_id)
    op(CampusLocale.t("online.2cb429cc1"), () => api("blocks/" + e.author_id, "PUT", { blocked: true }));
  return ops;
}
function locationNotes(description) {
  const notes = el("section", "", "body");
  const tokens = /\[([^\]\n]+)\]\((https?:\/\/[^\s)]+)\)|\*\*([^*\n]+)\*\*/g;
  for (const section of description.trim().split(/\n\s*\n/)) {
    const [first, ...rest] = section.split("\n");
    const heading = /^\*\*(.+)\*\*$/.exec(first.trim());
    if (heading) notes.append(el("h2", heading[1]));
    const text = heading ? rest.join("\n") : section;
    if (!text.trim()) continue;
    const paragraph = el("p");
    let offset = 0;
    for (const match of text.matchAll(tokens)) {
      paragraph.append(text.slice(offset, match.index));
      if (match[3]) paragraph.append(el("strong", match[3]));
      else {
        const anchor = el("a", match[1]);
        anchor.href = match[2];
        anchor.textContent += " ↗ " + anchor.hostname;
        anchor.target = "_blank";
        anchor.rel = "noopener noreferrer";
        paragraph.append(anchor);
      }
      offset = match.index + match[0].length;
    }
    paragraph.append(text.slice(offset));
    notes.append(paragraph);
  }
  return notes;
}

async function render() {
  const g = ++generation;
  cleanup.splice(0).forEach((fn) => fn());
  stream?.close();
  stream = null;
  clearTimeout(timer);
  const current = path();
  if (activePath && activePath !== current) document.querySelector("#status").textContent = "";
  if (activePath) positions.set(activePath, scrollY);
  activePath = current;
  const [routePath, query] = current.split("?");
  const [type, id, anchor] = routePath.split("/");
  const params = Object.fromEntries(new URLSearchParams(query));
  const view = el("div");
  const valid = () => g === generation;
  try {
    page.setAttribute("aria-busy", "true");
    const ctx = {
      id,
      type,
      params,
      current,
      render,
      valid,
      login,
      logout,
      composer,
      guarded,
      locationNotes,
      archiveCalendar,
      badge,
      now: me.now,
      dispose: (fn) => {
        if (valid()) cleanup.push(fn);
        else fn();
      },
    };
    if (
      type === "today" ||
      type === "events" ||
      type === "event" ||
      type === "place" ||
      type === "map" ||
      type === "profile" ||
      type === "desk"
    ) {
      const clock = await api("clock");
      ctx.now = clock.now;
    }
    if (!valid()) return;
    if (await route(view, ctx)) {
      // The journal modules share authentication, routing and the existing composer.
    } else if (type === "channels") {
      const all = await api("channels");
      await (await import("./journal/campus.js")).community(view, ctx, all);
      const search = input(view, CampusLocale.word("online.15b7df959"), "search", "", "search"),
        list = el("div", "", "list");
      function filter() {
        list.replaceChildren();
        for (const c of all.filter((c) => (c.name + c.intro).includes(search.value))) {
          const n = el("article");
          n.append(
            link(c.name, "channel/" + c.id),
            el("p", c.intro || CampusLocale.t("online.6dc38f52d")),
            el("small", c.archived ? CampusLocale.t("online.82395d423") : c.public_read ? CampusLocale.t("online.0af2b6673") : CampusLocale.t("online.fb76becbe")),
          );
          list.append(n);
        }
        if (!list.children.length)
          list.append(el("p", all.length ? CampusLocale.t("online.7c80f3e75") : CampusLocale.t("online.a11353c4d")));
      }
      search.oninput = filter;
      filter();
      view.append(list);
      if (me.role === "DEVELOPER") view.append(link(CampusLocale.word("online.95cc2302a"), "work"));
    } else if (type === "channel") {
      const c = await api("channels/" + id);
      view.append(link(CampusLocale.word("online.704b2a527"), "channels"), cover(c.name, c.intro, "club"));
      view.append(
        row(
          el(
            "small",
            c.archived
              ? CampusLocale.t("online.aa939410f")
              : c.govern
                ? CampusLocale.t("online.8d1a569ec")
                : c.joined
                  ? CampusLocale.t("online.4ac953404")
                  : CampusLocale.t("online.aa98b7bc2"),
          ),
          button(
            c.joined ? CampusLocale.t("online.f017828ab") : CampusLocale.t("online.484f8a427"),
            guarded(async () => {
              await api("channels/" + id + "/" + (c.joined ? "leave" : "join"), "POST");
              await render();
            }),
          ),
        ),
      );
      await (await import("./journal/campus.js")).channelPage(view, ctx, c);
      let prev = null;
      for (const r of c.rooms) {
        if (prev !== r.shelf_id) {
          view.append(el("h2", r.group_name));
          prev = r.shelf_id;
        }
        view.append(
          row(
            link(r.name, "room/" + r.id),
            el("small", { NOTICE: CampusLocale.t("online.069c0ecbf"), CHAT: CampusLocale.t("online.e5a0235f1"), TOPIC: CampusLocale.t("online.9309faf89") }[r.kind]),
          ),
        );
      }
      if (c.govern && !c.archived) {
        view.append(channelTools(c, render));
        await hydrate(view, c);
      }
    } else if (type === "room") {
      const r = await api("rooms/" + id);
      view.append(
        link(CampusLocale.word("online.fb6b14687"), "channel/" + r.channel_id),
        cover(r.name, r.archived ? CampusLocale.t("online.916b26b34") : ""),
      );
      const list = el("section");
      if (r.kind === "CHAT") {
        const state = el("small", CampusLocale.word("online.694186911")),
          more = button(CampusLocale.word("online.37781f751"), async () => {
            const older = await api("rooms/" + id + "/entries?before=" + first);
            older.reverse().forEach((e) => paint(e, true));
            if (older.length < 50) more.hidden = true;
          });
        view.append(state, row(more), list);
        let latest = 0,
          first = Infinity,
          quote = null,
          loading = false,
          pendingRefresh = false;
        const seen = new Set();
        const lastRead = r.last_read;
        let marked = false;
        function paint(e, prepend) {
          if (seen.has(e.id)) return;
          seen.add(e.id);
          first = Math.min(first, e.id);
          latest = Math.max(latest, e.id);
          const n = el("article", "", "message");
          n.append(
            link(e.nickname, "profile/" + e.author_id),
            el("small", " · " + date(e.created_at)),
            el("p", (e.parent_id ? CampusLocale.t("online.6bc0f2ecf") : "") + e.body),
            button(CampusLocale.t("online.0b3113242") + e.nickname, () => {
              quote = e.id;
              state.textContent = CampusLocale.t("online.aaff4af29") + e.nickname;
            }),
          );
          if (me.id) {
            const actions = el("details");
            actions.append(el("summary", CampusLocale.word("online.e2c7b4cfd")));
            actions.append(
              button(e.my_emoji === "🌱" ? CampusLocale.t("online.7f05f6c18") : CampusLocale.t("online.1adc6269a"), async () => {
                e.my_emoji = e.my_emoji === "🌱" ? "" : "🌱";
                await action(e.id, "emoji", { value: e.my_emoji });
                actions.querySelector("button").textContent = e.my_emoji
                  ? CampusLocale.t("online.7f05f6c18")
                  : CampusLocale.t("online.1adc6269a");
              }),
            );
            actions.append(
              button(CampusLocale.word("online.d2433b5ad"), async () => {
                await report(e.id);
              }),
            );
            if (e.author_id === me.id)
              actions.append(
                button(CampusLocale.word("online.6b5819895"), async () => {
                  if (confirm(CampusLocale.t("online.661248f8f"))) {
                    await action(e.id, "withdraw");
                    n.remove();
                  }
                }),
              );
            n.append(actions);
          }
          if (!prepend && !marked && lastRead && e.id > lastRead) {
            n.prepend(el("strong", CampusLocale.word("online.5dd7858e5")));
            marked = true;
          }
          if (prepend) list.prepend(n);
          else list.append(n);
        }
        async function sync() {
          if (!valid()) return;
          if (loading) {
            pendingRefresh = true;
            return;
          }
          loading = true;
          try {
            do {
              pendingRefresh = false;
              let batch;
              do {
                batch = await api("rooms/" + id + "/entries?after=" + latest);
                if (!valid()) return;
                batch.forEach((e) => paint(e, false));
              } while (batch.length === 50);
            } while (pendingRefresh);
            if (me.id && latest && document.visibilityState === "visible")
              await api("rooms/" + id + "/read", "PUT", { id: latest });
          } finally {
            loading = false;
          }
        }
        await sync();
        if (!valid()) return;
        if (!r.archived) view.append(composer(r, null, () => quote));
        stream = new EventSource("/api/rooms/" + id + "/stream");
        stream.onopen = () => (state.textContent = CampusLocale.t("online.5be0323e8"));
        stream.onerror = async () => {
          state.textContent = CampusLocale.t("online.755998827");
          try {
            await api("rooms/" + id);
          } catch (err) {
            if (valid() && [401, 403, 404].includes(err.status)) await render();
          }
        };
        stream.onmessage = () =>
          sync().catch((e) => {
            state.textContent = e.message;
            list.replaceChildren();
            stream?.close();
          });
      } else {
        const q = input(view, CampusLocale.word("online.e7d9341c0"), "search", "", "search");
        const state = el("select");
        state.setAttribute("aria-label", CampusLocale.t("online.e7f92463c"));
        for (const [v, t] of [
          ["", CampusLocale.t("online.f8f34225a")],
          ["open", CampusLocale.t("online.916bc753a")],
          ["solved", CampusLocale.t("online.b7aae49b5")],
        ]) {
          const o = el("option", t);
          o.value = v;
          state.append(o);
        }
        view.append(state, list);
        let before = "",
          seq = 0;
        const more = button(CampusLocale.word("online.af90a08fe"), () => load(false));
        async function load(reset) {
          const ticket = ++seq;
          if (reset) {
            before = "";
            list.replaceChildren();
          }
          const rows = await api(
            "rooms/" +
              id +
              "/entries?q=" +
              encodeURIComponent(q.value) +
              "&state=" +
              state.value +
              before,
          );
          if (ticket !== seq) return;
          for (const e of rows) list.append(card(e));
          if (rows.length)
            before = "&before=" + rows.at(-1).id + "&beforePinned=" + rows.at(-1).pinned;
          else if (reset) list.append(el("p", CampusLocale.word("online.a7e653e29")));
          more.hidden = rows.length < 50;
        }
        q.oninput = () => load(true).catch((e) => say(e.message));
        state.onchange = q.oninput;
        await load(true);
        view.append(more);
        if (!r.archived && (!r.owner_only || r.govern)) view.append(composer(r));
      }
    } else if (type === "entry") {
      const e = await api("entries/" + id),
        r = await api("rooms/" + e.room_id);
      view.append(
        link(CampusLocale.t("online.572cf45ba") + r.name, "room/" + r.id),
        cover(e.title || CampusLocale.t("online.5f900c914"), e.nickname + " · " + date(e.edited_at)),
        el("p", e.body, "body"),
      );
      if(e.edit_count)view.append(el("small",L('edits')+" "+e.edit_count+" · "+date(e.edited_at)));
      if (e.has_image) photo(view,e.id,"entries",e.alt_text||undefined);
      if (e.event) view.append(eventCard(e.event), link(CampusLocale.word("online.995864983"), "events"));
      await guide(view, e, r, ctx);
      if (me.id) await api("messages/" + (anchor || e.id), "PUT", { seen: true });
      if (anchor && !e.replies.some((v) => String(v.id) === anchor)) {
        const target = await api("entries/" + anchor);
        if (target.root_id === e.id) e.replies.unshift(target);
      }
      view.append(controls(e, r, render));
      let replyTo = null;
      const tip = el("small", CampusLocale.word("online.3b85d5351")),
        list = el("div", "", "thread");
      view.append(el("h2", CampusLocale.word("online.3cef912ce")), list);
      function addReply(x) {
        const box = el("article", "", e.accepted_id === x.id ? "accepted" : "");
        box.id = "reply-" + x.id;
        box.append(
          link(x.nickname, "profile/" + x.author_id),
          el("small", (e.accepted_id === x.id ? CampusLocale.t("online.ab1ddf137") : "") + " · " + date(x.created_at)),
          el("p", x.body),
        );
        const ex = [
          button(CampusLocale.t("online.3376176cc") + x.nickname, () => {
            replyTo = x.id;
            tip.textContent = CampusLocale.t("online.3376176cc") + x.nickname;
            tip.scrollIntoView();
          }),
        ];
        if (x.has_image) photo(box, x.id, "entries", x.alt_text||CampusLocale.t("online.b015041b3"));
        if (e.kind === "QUESTION" && me.id === e.author_id)
          ex.push(
            button(e.accepted_id === x.id ? CampusLocale.t("online.f18368c59") : CampusLocale.t("online.8f6eb9ec5"), async () => {
              await action(id, "accept", {
                answer: e.accepted_id === x.id ? null : x.id,
              });
              await render();
            }),
          );
        box.append(controls(x, r, render, ex));
        list.append(box);
      }
      e.replies.forEach(addReply);
      let cursor = e.replies.at(-1)?.id || 0,
        fetching = false;
      const more = button(CampusLocale.word("online.6d1cc8074"), syncReplies);
      async function syncReplies() {
        if (fetching || !valid()) return;
        fetching = true;
        try {
          const data = await api("entries/" + id + "?after=" + cursor);
          if (!valid()) return;
          if (data.event && e.event && data.event.revision > e.event.revision) {
            await render();
            return;
          }
          data.replies.filter((x) => String(x.id) !== anchor).forEach(addReply);
          cursor = data.replies.at(-1)?.id || cursor;
          more.hidden = data.replies.length < 50;
          if (me.id && document.visibilityState === "visible")
            await api("rooms/" + r.id + "/read", "PUT", {
              id: Math.max(e.id, cursor),
            });
        } finally {
          fetching = false;
        }
      }
      more.hidden = e.replies.length < 50;
      view.append(more);
      if (!e.locked && !r.archived)
        view.append(
          tip,
          composer(r, e.id, () => replyTo),
        );
      if (!valid()) return;
      stream = new EventSource("/api/rooms/" + r.id + "/stream");
      stream.onerror = async () => {
        try {
          await api("rooms/" + r.id);
        } catch (err) {
          if (valid() && [401, 403, 404].includes(err.status)) await render();
        }
      };
      stream.onmessage = () =>
        syncReplies().catch((err) => {
          if (valid()) {
            say(err.message);
            stream?.close();
            if ([401, 403, 404, 410].includes(err.status)) render();
          }
        });
    } else if (type === "archive") {
      if (me.id) await archive(view, current.split("/").slice(1).join("/"), render);
      else
        view.append(
          cover(CampusLocale.word("online.06331cdd2"), CampusLocale.t("online.79f265b9a")),
          button(CampusLocale.word("online.1e2df9c30"), () => login()),
        );
    } else if (type === "work") {
      if (!me.id) {
        view.append(
          cover(CampusLocale.word("online.5b2580e61"), CampusLocale.t("online.9efd6ed2b")),
          button(CampusLocale.word("online.33f81f55b"), () => login()),
        );
      } else if (!["ADMIN", "DEVELOPER"].includes(me.role))
        throw Error(CampusLocale.t("online.e05e73db7"));
      else {
        await workbench(view, render, id);
        await hydrate(view);
      }
    } else if (type === "confirm") {
      if (!me.id) {
        view.append(
          cover(CampusLocale.word("online.ed1629be9"), CampusLocale.t("online.8652b2acf")),
          button(CampusLocale.word("online.33f81f55b"), () => login()),
        );
      } else {
        const draft = await api("desktop/drafts/" + id);
        view.append(cover(CampusLocale.word("online.4d7ffa2e4"), CampusLocale.t("online.e0631b3fb") + draft.version + " · " + draft.state));
        const compare = el("div", "", "list");
        for (const [label, fields] of [
          [CampusLocale.t("online.837bc9576"), draft.before],
          [CampusLocale.t("online.0d5ace080"), draft.after],
        ]) {
          const a = el("article");
          a.append(el("small", label), el("h2", fields.title), el("p", fields.body, "body"));
          compare.append(a);
        }
        view.append(compare);
        if (draft.state === "PENDING")
          view.append(
            row(
              button(CampusLocale.word("online.79f17f228"), async () => {
                await api("desktop/drafts/" + id + "/decision", "POST", {
                  publish: false,
                });
                await render();
              }),
              button(
                CampusLocale.word("online.b13a88a4a"),
                async () => {
                  await api("desktop/drafts/" + id + "/decision", "POST", {
                    publish: true,
                  });
                  await render();
                },
                "primary",
              ),
            ),
          );
      }
    } else if (type === "go") {
      if (id === "directory") {
        location.replace("#channels");
        return;
      }
      const b = await api("bindings/" + encodeURIComponent(id)).catch((err) => {
        if (err.status === 404) return null;
        throw err;
      });
      if (!b) {
        if (valid()) location.replace("#place/" + id);
        return;
      }
      if (valid()) {
        const destination = b.entry_id ? "entry/" + b.entry_id : "room/" + b.room_id;
        if (!b.entry_id && /^(place|point|club|npc):/.test(id)) {
          const key = me.id + "|" + destination;
          const draft = drafts.get(key) || { clientId: crypto.randomUUID() };
          if (!draft.place) drafts.set(key, { ...draft, place: id });
        }
        location.replace("#" + destination);
      }
      return;
    } else if (type === "settings") {
      const a = me.profile;
      const heading = cover(CampusLocale.word("online.ca587d98e"), a.nickname, "club");
      view.append(link(CampusLocale.word("online.bdd1977b2"), "profile/" + me.id));
      if (a.has_avatar) photo(heading, a.id, "accounts", a.nickname + CampusLocale.t("online.a72c14d9a"));
      view.append(heading, el("p", a.bio || CampusLocale.t("online.7c931afbe")));
      if (a.id === me.id) {
        const profile = form(
          CampusLocale.word("online.d22631ac5"),
          [
            [CampusLocale.t("online.7a1e2b964"), "nickname", a.nickname],
            [CampusLocale.t("online.8131eafd0"), "bio", a.bio, "textarea"],
          ],
          CampusLocale.t("online.a3030bf8f"),
          async (d) => {
            await api("me", "PUT", d);
            if (d.avatar?.size)
              await api("me/avatar", "PUT", {
                image: await readPhoto(d.avatar),
              });
            await identity();
            await render();
          },
        );
        input(profile, CampusLocale.word("online.d4f8355b2"), "avatar", "", "file").accept = "image/png,image/jpeg";
        view.append(profile);
        await (await import("./journal/account.js")).settings(view, ctx);
        view.append(
          button(CampusLocale.word("online.f058d2685"), logout),
          link(CampusLocale.word("online.fda0b0c0a"), "archive"),
          el("h2", CampusLocale.word("online.1c9d042b2")),
        );
        for (const t of await api("reports"))
          view.append(
            row(
              el("span", t.reason + " · " + t.status),
              t.status === "OPEN" && !t.mine
                ? button(CampusLocale.word("online.e99a6717b"), async () => {
                    const reason = prompt(CampusLocale.t("online.67b3ee9d6"));
                    if (reason) {
                      await api("reports/" + t.id + "/resolve", "POST", {
                        reason,
                      });
                      await render();
                    }
                  })
                : "",
            ),
          );
      }
    } else throw Error(CampusLocale.t("online.6bfa0187b"));
    if (valid()) {
      page.removeAttribute("aria-busy");
      page.replaceChildren(view);
      document.title = (view.querySelector("h1")?.textContent || CampusLocale.t("online.f726b3c38")) + " · DKU Online";
      badge();
      page.focus({ preventScroll: true });
      scrollTo(0, positions.get(current) || 0);
      if (type === "entry" && anchor)
        document.getElementById("reply-" + anchor)?.scrollIntoView({ block: "center" });
    }
  } catch (e) {
    if (valid()) {
      page.removeAttribute("aria-busy");
      if (e.status === 401 && me.id) {
        resetPrivate();
        await identity();
      }
      page.replaceChildren(
        cover(CampusLocale.word("online.a625a2582"), e.message),
        link(CampusLocale.word("online.704b2a527"), "channels"),
        button(CampusLocale.word("online.b8784c8dd"), render),
      );
      if (!me.id) page.append(button(CampusLocale.word("online.3e02cfc4a"), () => login()));
    }
  }
}
CampusLocale.ready.then(() => window.addEventListener("hashchange", render));
document.querySelector(".skip").onclick = (e) => {
  e.preventDefault();
  page.focus();
};
window.addEventListener("pageshow", (e) => {
  if (e.persisted) location.reload();
});
document.addEventListener("visibilitychange", async () => {
  if (document.hidden || dlg.open || document.documentElement.hasAttribute("data-language-pending")) return;
  const previous = me.id;
  try {
    await identity();
    if (previous !== me.id) {
      resetPrivate();
      await render();
      return;
    }
    const selectedFile = [...page.querySelectorAll("input[type=file]")].some(
      (input) => input.files.length,
    );
    if (
      !selectedFile &&
      !page.querySelector("form:focus-within") &&
      !["settings", "work", "confirm", "notice-edit", "event-edit"].includes(
        path().split(/[/?]/)[0],
      )
    )
      await render();
  } catch (err) {
    if (err.status === 401) {
      resetPrivate();
      location.reload();
    } else say(CampusLocale.t("online.a0fb485e6"));
  }
});
window.addEventListener("keydown", (e) => {
  if (e.key === "Escape" && !dlg.open && history.length > 1 && activePath !== "channels")
    history.back();
});
CampusLocale.on(() => {
  const a = document.querySelector("#identity");
  if (!me.id) a.textContent = CampusLocale.t("online.1e2df9c30");
  a.title = me.id ? me.profile.nickname + CampusLocale.t("online.89e058364") : CampusLocale.t("online.1e2df9c30");
  a.setAttribute("aria-label",a.title);
  if (dlg.open) {
    const visible = authForm.password.type === "text";
    const error = document.querySelector("#authError").textContent;
    authMode(registering);
    if (visible) {
      authForm.password.type = "text";
      document.querySelector("#showPass").textContent = CampusLocale.t("online.dd1d07bd9");
    }
    document.querySelector("#authError").textContent = error;
  }
  if (page.querySelector('h1')) document.title = page.querySelector('h1').textContent + ' · DKU Online';
  const bell = document.querySelector("#bell");
  if (bell.dataset.count) bell.setAttribute("aria-label",CampusLocale.unread(+bell.dataset.count));
});
CampusLocale.ready.then(identity)
  .then(render)
  .catch((e) =>
    page.replaceChildren(
      cover(CampusLocale.word("online.276bd8eb7"), e.message),
      button(CampusLocale.word("online.68891ab35"), () => location.reload()),
    ),
  );
