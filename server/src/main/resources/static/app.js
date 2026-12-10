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
import { workbench, channelTools, calendar, officialNotices } from "./work.js";
import { archive, archiveCalendar } from "./legacy.js";
let generation = 0,
  stream = null,
  pendingLogin = null,
  registering = false,
  activePath = "",
  timer = null;
const drafts = new Map(),
  positions = new Map(),
  dlg = document.querySelector("#auth"),
  authForm = document.querySelector("#authForm");
function authMode(reg) {
  registering = reg;
  document.querySelector("#nickLabel").hidden = !reg;
  authForm.querySelector("h2").textContent = reg
    ? "创建在线账号"
    : "登录在线校园";
  document.querySelector("#submitAuth").textContent = reg
    ? "注册并登录"
    : "登录";
  document.querySelector("#toggleAuth").textContent = reg
    ? "已有账号"
    : "创建账号";
  document.querySelector("#authError").textContent = "";
}
function login(done) {
  pendingLogin = { route: location.hash, done };
  authMode(false);
  authForm.reset();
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
    if (!r.ok)
      throw Error(r.status === 429 ? "请稍后再试" : "用户名或密码有误");
    const pending = pendingLogin;
    await identity();
    dlg.close();
    if (pending?.route === location.hash) await pending.done?.();
    await render();
  } catch (err) {
    document.querySelector("#authError").textContent = err.message;
  } finally {
    b.disabled = false;
  }
};
document.querySelector("#identity").onclick = () =>
  me.id ? (location.hash = "profile/" + me.id) : login();
async function logout() {
  await fetch("/logout", {
    method: "POST",
    headers: { "X-CSRF-TOKEN": me.csrf },
  }).then((r) => {
    if (!r.ok) throw Error("退出失败");
  });
  drafts.clear();
  positions.clear();
  pendingLogin = null;
  delete me.profile;
  await identity();
  page.replaceChildren();
  location.hash = "channels";
  await render();
}
const guarded = (fn) => () => (me.id ? fn() : login());
const action = async (id, op, more = {}) =>
  api("entries/" + id + "/action", "POST", { action: op, ...more });
const path = () => decodeURIComponent(location.hash.slice(1) || "channels");
function preserve(f) {
  const key = me.id + "|" + path();
  const value = drafts.get(key) || { clientId: crypto.randomUUID() };
  for (const name of ["title", "body", "place", "event"])
    if (f.elements[name] && value[name]) f.elements[name].value = value[name];
  f.oninput = () => {
    Object.assign(value, Object.fromEntries(new FormData(f)));
    drafts.set(key, value);
  };
  return { key, value };
}
function readPhoto(file) {
  if (!file?.size) return Promise.resolve("");
  if (file.size > 3 * 1024 * 1024)
    return Promise.reject(Error("图片大小上限 3 MB"));
  return new Promise((done, fail) => {
    const r = new FileReader();
    r.onload = () => done(r.result.split(",")[1]);
    r.onerror = () => fail(Error("无法读取图片"));
    r.readAsDataURL(file);
  });
}
function photo(parent, id, type = "entries", alt = "帖子附图") {
  const image = el("img", "", "attachment");
  image.src =
    "/api/" + type + "/" + id + "/" + (type === "entries" ? "image" : "avatar");
  image.alt = alt;
  image.loading = "lazy";
  parent.append(image);
  image.onerror = () => image.replaceWith(el("p", "图片暂不可用"));
}
function composer(r, parent = null, replyTarget = null) {
  const chat = r.kind === "CHAT",
    f = el("form", "", "sheet");
  f.append(
    el(
      "h3",
      chat
        ? "文字交流"
        : parent
          ? "回复讨论"
          : r.kind === "NOTICE"
            ? "发布频道公告"
            : "发起话题",
    ),
  );
  if (!chat && !parent) input(f, "标题", "title");
  const body = input(f, chat ? "消息" : "正文", "body", "", "textarea");
  body.required = true;
  body.maxLength = chat ? 2000 : 8000;
  if (!chat && !parent && r.kind === "TOPIC") {
    const q = input(f, "这是一个问题", "question", "", "checkbox");
    q.value = "yes";
    input(f, "地点卡 ID（可选）", "place");
    input(f, "公开活动 ID（可选）", "event", "", "number");
  }
  if (r.kind === "TOPIC") {
    const file = input(
      f,
      "图片（JPEG 或 PNG，可选）",
      "attachment",
      "",
      "file",
    );
    file.accept = "image/png,image/jpeg";
  }
  const { key, value } = preserve(f);
  const b = el(
    "button",
    me.id ? (chat ? "发送" : parent ? "回复" : "发布") : "登录后继续",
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
    if (!me.id) {
      const saved = { ...value, ...Object.fromEntries(new FormData(f)) };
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
        event: data.event ? Number(data.event) : null,
        parent: replyTarget?.() || parent,
        clientId: value.clientId,
      });
      drafts.delete(key);
      f.reset();
      value.clientId = crypto.randomUUID();
      for (const n of ["body", "title", "event", "place"]) delete value[n];
      say("已发送");
      if (chat) {
        body.focus();
      } else if (parent) {
        await render();
      } else {
        location.hash = "entry/" + posted.id;
      }
    } catch (err) {
      say(err.message + "，文字已保留");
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
  if (e.kind === "QUESTION")
    n.append(el("small", e.accepted_id ? "已解决" : "待回答"));
  return n;
}
function controls(e, room, refresh, extra = []) {
  const ops = row(...extra);
  const op = (label, fn) =>
    ops.append(
      button(
        label,
        guarded(async () => {
          await fn();
          await refresh();
        }),
      ),
    );
  op(e.my_like ? "取消赞" : "赞 " + e.likes, () =>
    action(e.id, "like", { value: !e.my_like }),
  );
  op(e.my_save ? "取消收藏" : "收藏", () =>
    action(e.id, "save", { value: !e.my_save }),
  );
  const emoji = el("select");
  emoji.setAttribute("aria-label", "选择表态");
  for (const v of ["", "🌱", "❤️", "👍", "🎉"]) {
    const o = el("option", v || "表态");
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
      say("表态已更新");
    } catch (err) {
      say(err.message);
    }
  };
  ops.append(emoji);
  if (me.id === e.author_id) {
    op("编辑", () => {
      const body = prompt("编辑正文", e.body);
      return body === null ? null : action(e.id, "edit", { body });
    });
    op("撤回", () => confirm("撤回这条内容？") && action(e.id, "withdraw"));
  }
  if (room.govern) {
    for (const [label, name, value] of [
      [e.locked ? "解锁" : "锁定", "lock", !e.locked],
      [e.pinned ? "取消置顶" : "置顶", "pin", !e.pinned],
      ["隐藏", "hide", true],
    ])
      op(label, () => {
        const reason = prompt("治理原因");
        return reason && action(e.id, name, { reason, value });
      });
  }
  op("举报", () => {
    const reason = prompt("举报原因");
    return reason && action(e.id, "report", { reason });
  });
  if (me.id !== e.author_id)
    op("屏蔽作者", () =>
      api("blocks/" + e.author_id, "PUT", { blocked: true }),
    );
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
  stream?.close();
  stream = null;
  clearTimeout(timer);
  const current = path();
  if (activePath && activePath !== current)
    document.querySelector("#status").textContent = "";
  if (activePath && activePath !== current) positions.set(activePath, scrollY);
  activePath = current;
  const [type, id] = current.split("/");
  const view = el("div");
  const valid = () => g === generation;
  try {
    if (type === "channels") {
      const all = await api("channels");
      view.append(cover("校园频道", "从南门开始，找到社团、讨论和校园公告。"));
      const search = input(view, "查找频道", "search", "", "search"),
        list = el("div", "", "list");
      function filter() {
        list.replaceChildren();
        for (const c of all.filter((c) =>
          (c.name + c.intro).includes(search.value),
        )) {
          const n = el("article");
          n.append(
            link(c.name, "channel/" + c.id),
            el("p", c.intro || "暂无频道介绍"),
            el(
              "small",
              c.archived ? "已归档" : c.public_read ? "公开频道" : "成员频道",
            ),
          );
          list.append(n);
        }
        if (!list.children.length)
          list.append(
            el("p", all.length ? "没有匹配的频道。" : "暂无可访问的频道。"),
          );
      }
      search.oninput = filter;
      filter();
      view.append(list);
      if (me.role === "DEVELOPER") view.append(link("创建首个频道", "work"));
    } else if (type === "channel") {
      const c = await api("channels/" + id);
      view.append(
        link("返回频道目录", "channels"),
        cover(c.name, c.intro, "club"),
      );
      view.append(
        row(
          el("small", c.archived ? "仅供查阅" : "频道主 ID " + c.owner_id),
          button(
            c.joined ? "退出频道" : "加入频道",
            guarded(async () => {
              await api(
                "channels/" + id + "/" + (c.joined ? "leave" : "join"),
                "POST",
              );
              await render();
            }),
          ),
        ),
      );
      let prev = null;
      for (const r of c.rooms) {
        if (prev !== r.shelf_id) {
          view.append(el("h2", r.group_name));
          prev = r.shelf_id;
        }
        view.append(
          row(
            link(r.name, "room/" + r.id),
            el(
              "small",
              { NOTICE: "公告", CHAT: "实时文字", TOPIC: "话题 / 问答" }[
                r.kind
              ],
            ),
          ),
        );
      }
      if (c.govern && !c.archived) view.append(channelTools(c, render));
    } else if (type === "room") {
      const r = await api("rooms/" + id);
      view.append(
        link("返回频道", "channel/" + r.channel_id),
        cover(r.name, r.archived ? "已归档 · 可查看历史" : ""),
      );
      const list = el("section");
      if (r.kind === "CHAT") {
        const state = el("small", "正在连接"),
          more = button("更早的消息", async () => {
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
            el("p", (e.parent_id ? "↳ #" + e.parent_id + "  " : "") + e.body),
            button("引用 #" + e.id, () => {
              quote = e.id;
              state.textContent = "正在引用 #" + quote;
            }),
          );
          if (me.id) {
            const actions = el("details");
            actions.append(el("summary", "消息操作"));
            actions.append(
              button(e.my_emoji === "🌱" ? "取消 🌱" : "表态 🌱", async () => {
                e.my_emoji = e.my_emoji === "🌱" ? "" : "🌱";
                await action(e.id, "emoji", { value: e.my_emoji });
                actions.querySelector("button").textContent = e.my_emoji
                  ? "取消 🌱"
                  : "表态 🌱";
              }),
            );
            actions.append(
              button("举报", async () => {
                const reason = prompt("举报原因");
                if (reason) {
                  await action(e.id, "report", { reason });
                  say("已提交举报");
                }
              }),
            );
            if (e.author_id === me.id)
              actions.append(
                button("撤回", async () => {
                  if (confirm("撤回这条消息？")) {
                    await action(e.id, "withdraw");
                    n.remove();
                  }
                }),
              );
            n.append(actions);
          }
          if (!prepend && !marked && lastRead && e.id > lastRead) {
            n.prepend(el("strong", "上次未读"));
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
        stream.onopen = () => (state.textContent = "已连接");
        stream.onerror = () => (state.textContent = "重新连接中…");
        stream.onmessage = () =>
          sync().catch((e) => {
            state.textContent = e.message;
            list.replaceChildren();
            stream?.close();
          });
      } else {
        const q = input(view, "搜索标题和正文", "search", "", "search");
        const state = el("select");
        state.setAttribute("aria-label", "问答状态");
        for (const [v, t] of [
          ["", "全部话题"],
          ["open", "待回答"],
          ["solved", "已解决"],
        ]) {
          const o = el("option", t);
          o.value = v;
          state.append(o);
        }
        view.append(state, list);
        let before = "",
          seq = 0;
        const more = button("加载更多", () => load(false));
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
            before =
              "&before=" +
              rows.at(-1).id +
              "&beforePinned=" +
              rows.at(-1).pinned;
          else if (reset) list.append(el("p", "暂时没有讨论。"));
          more.hidden = rows.length < 50;
        }
        q.oninput = () => load(true).catch((e) => say(e.message));
        state.onchange = q.oninput;
        await load(true);
        view.append(more);
        if (!r.archived && (!r.owner_only || r.govern))
          view.append(composer(r));
      }
    } else if (type === "entry") {
      const e = await api("entries/" + id),
        r = await api("rooms/" + e.room_id);
      view.append(
        link("返回" + r.name, "room/" + r.id),
        cover(e.title || "校园交流", e.nickname + " · " + date(e.edited_at)),
        el("p", e.body, "body"),
      );
      if (e.has_image) photo(view, e.id);
      if (e.event)
        view.append(eventCard(e.event), link("前往活动日历", "events"));
      if (e.place_id) view.append(link("查看地点卡", "place/" + e.place_id));
      view.append(controls(e, r, render));
      let replyTo = null;
      const tip = el("small", "回复本帖"),
        list = el("div", "", "thread");
      view.append(el("h2", "讨论"), list);
      function addReply(x) {
        const box = el("article", "", e.accepted_id === x.id ? "accepted" : "");
        box.id = "reply-" + x.id;
        box.append(
          link(x.nickname, "profile/" + x.author_id),
          el(
            "small",
            (e.accepted_id === x.id ? " · 已采纳" : "") +
              " · " +
              date(x.created_at),
          ),
          el("p", x.body),
        );
        const ex = [
          button("回复 #" + x.id, () => {
            replyTo = x.id;
            tip.textContent = "回复 #" + x.id;
            tip.scrollIntoView();
          }),
        ];
        if (x.has_image) photo(box, x.id, "entries", "回复附图");
        if (e.kind === "QUESTION" && me.id === e.author_id)
          ex.push(
            button(
              e.accepted_id === x.id ? "重新开放" : "采纳回答",
              async () => {
                await action(id, "accept", {
                  answer: e.accepted_id === x.id ? null : x.id,
                });
                await render();
              },
            ),
          );
        box.append(controls(x, r, render, ex));
        list.append(box);
      }
      e.replies.forEach(addReply);
      let cursor = e.replies.at(-1)?.id || 0,
        fetching = false;
      const more = button("更多回复", syncReplies);
      async function syncReplies() {
        if (fetching || !valid()) return;
        fetching = true;
        try {
          const data = await api("entries/" + id + "?after=" + cursor);
          if (!valid()) return;
          data.replies.forEach(addReply);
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
      stream.onmessage = () =>
        syncReplies().catch((err) => {
          if (valid()) {
            say(err.message);
            stream?.close();
          }
        });
    } else if (type === "place") {
      const item = (await api("official")).find((i) => i.id === id);
      if (!item) throw Error("此地点尚无地图资料");
      const building = cover(item.fields.name, item.fields.summary, "building");
      if (id === "place:library") {
        const image = el("img", "", "site-photo");
        image.src = "/api/covers/library";
        image.alt = "DKU 图书馆外景";
        image.onerror = () => image.remove();
        building.prepend(image);
      }
      building.append(link("问这里的人", "go/" + id));
      view.append(building, locationNotes(item.fields.description));
    } else if (type === "events") {
      await calendar(view, render, guarded);
      await archiveCalendar(view);
    } else if (type === "archive") {
      if (me.id)
        await archive(view, current.split("/").slice(1).join("/"), render);
      else
        view.append(
          cover("私人旧记录", "请登录拥有该私人档案的账号。"),
          button("登录", () => login()),
        );
    } else if (type === "notices") await officialNotices(view);
    else if (type === "work") {
      if (!me.id) {
        view.append(
          cover("校园工作台", "请登录有编辑权限的在线账号。"),
          button("在线登录", () => login()),
        );
      } else if (!["ADMIN", "DEVELOPER"].includes(me.role))
        throw Error("此账号没有校园资料维护权限");
      else await workbench(view, render, id);
    } else if (type === "confirm") {
      if (!me.id) {
        view.append(
          cover("确认游戏公告草稿", "请使用在游戏中指定的开发者账号。"),
          button("在线登录", () => login()),
        );
      } else {
        const draft = await api("desktop/drafts/" + id);
        view.append(
          cover(
            "确认全校公告",
            "基于修订 " + draft.version + " · " + draft.state,
          ),
        );
        const compare = el("div", "", "list");
        for (const [label, fields] of [
          ["当前版本", draft.before],
          ["游戏草稿", draft.after],
        ]) {
          const a = el("article");
          a.append(
            el("small", label),
            el("h2", fields.title),
            el("p", fields.body, "body"),
          );
          compare.append(a);
        }
        view.append(compare);
        if (draft.state === "PENDING")
          view.append(
            row(
              button("取消草稿", async () => {
                await api("desktop/drafts/" + id + "/decision", "POST", {
                  publish: false,
                });
                await render();
              }),
              button(
                "确认发布全校公告",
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
      const b = await api("bindings/" + encodeURIComponent(id));
      if (valid()) {
        const destination = b.entry_id
          ? "entry/" + b.entry_id
          : "room/" + b.room_id;
        if (!b.entry_id && id.startsWith("place:")) {
          const key = me.id + "|" + destination;
          const draft = drafts.get(key) || { clientId: crypto.randomUUID() };
          if (!draft.place) drafts.set(key, { ...draft, place: id });
        }
        location.replace("#" + destination);
      }
      return;
    } else if (type === "profile") {
      const a = await api("accounts/" + id);
      const heading = cover(a.nickname, "校园账号 #" + a.id, "club");
      if (a.has_avatar) photo(heading, a.id, "accounts", a.nickname + "的头像");
      view.append(heading, el("p", a.bio || "尚未填写简介。"));
      if (a.id === me.id) {
        const profile = form(
          "编辑我的资料",
          [
            ["昵称", "nickname", a.nickname],
            ["简介", "bio", a.bio, "textarea"],
          ],
          "保存",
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
        input(profile, "头像（可选）", "avatar", "", "file").accept =
          "image/png,image/jpeg";
        view.append(
          profile,
          button("退出在线账号", logout),
          link("导入和查看我的旧记录", "archive"),
          el("h2", "举报记录"),
        );
        for (const t of await api("reports"))
          view.append(
            row(
              el("span", t.reason + " · " + t.status),
              t.status === "OPEN" && t.reporter_id !== me.id
                ? button("处理", async () => {
                    const reason = prompt("处理意见");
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
    } else throw Error("找不到此页面");
    if (valid()) {
      page.replaceChildren(view);
      page.focus({ preventScroll: true });
      scrollTo(0, positions.get(current) || 0);
    }
  } catch (e) {
    if (valid()) {
      page.replaceChildren(
        cover("暂时无法打开", e.message),
        link("返回频道目录", "channels"),
        button("重试", render),
      );
      if (!me.id) page.append(button("登录后重试", () => login()));
    }
  }
}
window.addEventListener("hashchange", render);
window.addEventListener("keydown", (e) => {
  if (
    e.key === "Escape" &&
    !dlg.open &&
    history.length > 1 &&
    activePath !== "channels"
  )
    history.back();
});
identity()
  .then(render)
  .catch((e) =>
    page.replaceChildren(
      cover("校园服务暂不可用", e.message),
      button("重新连接", () => location.reload()),
    ),
  );
