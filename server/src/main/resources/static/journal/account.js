import {
  me,
  el,
  row,
  button,
  api,
  date,
  say,
  identity,
  form,
  input,
  cover,
  link,
} from "../ui.js";
import {
  nav,
  box,
  pill,
  photo,
  atlas,
  title,
  options,
  drafts,
  line,
  threadLine,
  library,
  toggle,
  day,
  more,
} from "./tools.js";
import { noticeLine, eventLine, reminders } from "./feed.js";

function profileHeader(view, a, ctx, publicPage) {
  const avatar = a.has_avatar
    ? Object.assign(el("img", "", "portrait"), {
        src: "/api/accounts/" + a.id + "/avatar",
        alt: a.nickname,
      })
    : a.character_key
      ? photo("player-selection/" + a.character_key + ".png", a.nickname, "figure", true)
      : el("span", Array.from(a.nickname)[0], "monogram");
  const text = box(
    "",
    el("small", publicPage ? "公开主页" : "我的手记"),
    el("h1", a.nickname),
    el("p", a.bio || "尚未填写简介。"),
  );
  if (!publicPage)
    text.append(row(nav("编辑资料", "settings"), nav("别人看到的我", "public/" + me.id)));
  else if (a.id === me.id) text.append(link("返回我的手记", "profile/" + me.id));
  view.append(box("profile-cover", avatar, text));
}
export async function profile(view, ctx) {
  if (ctx.type === "public" || Number(ctx.id) !== me.id) {
    const person = await api("accounts/" + ctx.id);
    profileHeader(view, person, ctx, true);
    view.append(el("h2", "贡献"));
    const posts = await api("discussions?publicOnly=true&author=" + ctx.id);
    if (!posts.length) view.append(el("p", "暂无可见的贡献。"));
    for (const t of posts) threadLine(view, t);
    return;
  }
  const [replies, events, notices] = await Promise.all([
    api("discussions?filter=replies"),
    api("events?mine=true&day=" + day(ctx.now) + "&days=42"),
    api("notices?filter=inbox"),
  ]);
  profileHeader(view, me.profile, ctx, false);
  const aside = box("aside"),
    main = box("reading", el("h2", "待处理"));
  for (const [label, route] of [
    ["我的消息", "inbox"],
    ["收藏夹", "saved"],
    ["我的日历", "events?mine=1"],
    ["订阅和安全", "settings"],
    ["旧记录", "archive"],
  ])
    aside.append(nav(label, route, "tab"));
  aside.append(button("退出在线账号", ctx.logout));
  view.append(box("split notices", aside, main));
  for (const n of notices.filter((n) => !n.seen).slice(0, 4)) noticeLine(main, n);
  if (!notices.some((n) => !n.seen)) main.append(el("p", "没有待阅的订阅动态。"));
  main.append(el("h2", "最近回复与提及"));
  for (const t of replies.slice(0, 5)) threadLine(main, t);
  if (!replies.length) main.append(el("p", "还没有收到回复。"));
  main.append(el("h2", "近期活动"));
  for (const e of events.slice(0, 5)) eventLine(main, e, ctx.now);
  if (!events.length) main.append(nav("去看看近期活动", "events"));
  main.append(el("h2", "本机草稿"));
  const rows = drafts.all();
  if (!rows.length) main.append(el("p", "没有未发出的草稿。"));
  for (const [key, d] of rows) {
    const route = key.slice(key.indexOf("|") + 1);
    main.append(
      row(
        link(d.title || "继续撰写", route),
        button("删除草稿", async () => {
          if (confirm("确定删除这份本机草稿？")) {
            drafts.delete(key);
            await ctx.render();
          }
        }),
      ),
    );
  }
}
export async function settings(view, ctx) {
  const a = me.profile,
    lib = await library();
  const prefs = el("form", "", "sheet");
  prefs.append(el("h2", "首页与隐私"));
  options(
    prefs,
    "打开时显示",
    "home",
    [
      ["today", "今日"],
      ["notices", "公告"],
      ["channels", "社区"],
      ["events", "日历"],
      ["map", "逛校园"],
    ],
    a.home,
  );
  input(prefs, "只接收重要订阅动态", "important_only", a.important_only, "checkbox");
  input(prefs, "在公开主页展示简介", "show_bio", a.show_bio, "checkbox");
  const avatars = (await fetch("/journal/map.json").then((r) => r.json())).avatars,
    grid = box("avatars");
  prefs.append(el("h3", "选择手记角色"), grid);
  for (const v of [...avatars, { id: "", label: "不显示" }]) {
    const label = el("label"),
      radio = el("input");
    Object.assign(radio, {
      type: "radio",
      name: "character_key",
      value: v.id,
      checked: (a.character_key || "") === v.id,
    });
    label.append(
      radio,
      v.id ? photo("player-selection/" + v.id + ".png", v.description, "figure") : "",
      v.label,
    );
    grid.append(label);
  }
  prefs.append(el("small", "已上传的头像优先展示。"), el("button", "保存设置", "primary"));
  prefs.onsubmit = async (e) => {
    e.preventDefault();
    try {
      const v = Object.fromEntries(new FormData(prefs));
      await api("me/settings", "PUT", {
        ...v,
        important_only: !!v.important_only,
        show_bio: !!v.show_bio,
      });
      await identity();
      say("设置已保存");
    } catch (err) {
      say(err.message);
    }
  };
  if (a.has_avatar)
    prefs.append(
      button("移除上传头像", async () => {
        if (confirm("确定移除当前头像？")) {
          await api("me/avatar", "PUT", { image: "" });
          await identity();
          await ctx.render();
        }
      }),
    );
  view.append(prefs, el("h2", "管理订阅"));
  if (!lib.subscriptions.some((s) => s.target === "platform"))
    view.append(
      button("订阅平台公告", async () => {
        await api("library", "PUT", { target: "platform", subscribe: true, saved: true });
        await ctx.render();
      }),
    );
  for (const s of lib.subscriptions) {
    view.append(
      row(
        el("strong", s.label),
        button(s.muted ? "解除静音" : "静音", async () => {
          await api("library", "PUT", { ...s, subscribe: true, saved: true, muted: !s.muted });
          await ctx.render();
        }),
        toggle(ctx, s.target, true, true),
      ),
    );
  }
  const blocked = await api("blocks");
  view.append(el("h2", "屏蔽列表"));
  if (!blocked.length) view.append(el("p", "没有已屏蔽的账号。"));
  for (const p of blocked)
    view.append(
      row(
        el("span", p.nickname),
        button("解除屏蔽", async () => {
          await api("blocks/" + p.id, "PUT", { blocked: false });
          await ctx.render();
        }),
      ),
    );
  const security = form(
    "账号安全",
    [
      ["当前密码", "current", "", "password"],
      ["新密码（至少 10 个字符）", "password", "", "password"],
      ["确认新密码", "repeat", "", "password"],
    ],
    "更改密码并退出其他会话",
    async (d, f) => {
      if (d.password !== d.repeat) throw Error("两次输入的新密码不同");
      await api("me/security", "PUT", { current: d.current, password: d.password });
      f.reset();
      say("已修改密码，其他会话已失效");
    },
  );
  security.elements.current.autocomplete = "current-password";
  for (const key of ["password", "repeat"])
    security.elements[key].autocomplete = "new-password";
  security.append(
    button("仅退出其他会话", async () => {
      await api("me/security", "PUT", {
        current: security.elements.current.value,
        sessionsOnly: true,
      });
      security.reset();
      say("其他会话已失效");
    }),
  );
  view.append(security);
}
export async function inbox(view, ctx) {
  const [notes, threads] = await Promise.all([
    api("notices?filter=inbox&offset=" + (ctx.params.offset || 0)),
    api("discussions?filter=replies&offset=" + (ctx.params.replies || 0)),
  ]);
  view.append(el("h1", "我的消息"));
  for (const [label, change] of [
    ["活动变动", true],
    ["订阅更新", false],
  ]) {
    const group = notes.filter((n) => (n.category === "CHANGE") === change);
    view.append(el("h2", label));
    for (const n of group) noticeLine(view, n);
    if (!group.length) view.append(el("p", "暂无新动态。"));
  }
  more(view, "inbox", ctx.params, notes.length, 40);
  view.append(el("h2", "回复与提及"));
  if (!threads.length) view.append(el("p", "还没有收到回复。"));
  for (const t of threads) {
    const wrap = box("message-row");
    threadLine(wrap, t);
    wrap.append(
      button(t.seen ? "标为未读" : "标记已读", async () => {
        await api("messages/" + t.id, "PUT", { seen: !t.seen });
        await ctx.render();
      }),
    );
    view.append(wrap);
  }
  if (+ctx.params.replies)
    view.append(nav("较新回复", "inbox?replies=" + Math.max(0, +ctx.params.replies - 40)));
  if (threads.length === 40)
    view.append(nav("较早回复", "inbox?replies=" + (Number(ctx.params.replies || 0) + 40)));
  view.append(el("h2", "个人提醒"));
  await reminders(view, ctx);
}
export async function saved(view, ctx) {
  const [data, lib] = await Promise.all([atlas(), library()]);
  const kind = ctx.id || "notice",
    offset = +ctx.params.offset || 0;
  view.append(el("h1", "收藏夹"));
  const bar = row();
  view.append(bar);
  for (const [key, label] of [
    ["notice", "公告"],
    ["place", "地点与社团"],
    ["thread", "帖子"],
    ["resource", "资源"],
    ["event", "活动"],
  ])
    bar.append(nav(label, "saved/" + key, key === kind ? "action primary" : "action"));
  const list = box("reading");
  view.append(list);
  const route = {
    notice: "notices?filter=saved",
    thread: "discussions?filter=saved",
    event: "events?mine=true",
  }[kind];
  if (route) {
    const results = await api(route + "&offset=" + offset);
    for (const r of results)
      ({ notice: noticeLine, thread: threadLine, event: eventLine })[kind](list, r, ctx.now);
    more(list, "saved/" + kind, ctx.params, results.length, kind === "event" ? 50 : 40);
  } else
    for (const v of lib.marks) {
      const i = data[v.target];
      if (i && (i.kind === "RESOURCE") === (kind === "resource"))
        line(list, title(i), "place/" + i.id, "收藏于 " + date(v.saved_at), i.image);
    }
  if (!list.children.length) list.append(el("p", "这里还没有收藏。"));
}
