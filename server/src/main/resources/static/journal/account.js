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
      ? photo("cast/" + a.character_key + ".png", a.nickname, "figure", true)
      : el("span", Array.from(a.nickname)[0], "monogram");
  const text = box(
    "",
    el("small", publicPage ? CampusLocale.t("online.45e43a3f4") : CampusLocale.t("online.b6af3eb9a")),
    el("h1", a.nickname),
    el("p", a.bio || CampusLocale.t("online.7c931afbe")),
  );
  if (!publicPage)
    text.append(row(nav(CampusLocale.word("online.6e7ecbfde"), "settings"), nav(CampusLocale.word("online.73ec2fd49"), "public/" + me.id)));
  else if (a.id === me.id) text.append(link(CampusLocale.word("online.28e970f17"), "profile/" + me.id));
  view.append(box("profile-cover", avatar, text));
}
export async function profile(view, ctx) {
  if (ctx.type === "public" || Number(ctx.id) !== me.id) {
    const person = await api("accounts/" + ctx.id);
    profileHeader(view, person, ctx, true);
    view.append(el("h2", CampusLocale.word("online.0de5539bc")));
    const posts = await api("discussions?publicOnly=true&author=" + ctx.id);
    if (!posts.length) view.append(el("p", CampusLocale.word("online.b445eb94a")));
    for (const t of posts) threadLine(view, t);
    return;
  }
  const [replies, events, notices] = await Promise.all([
    api("discussions?filter=replies"),
    api("events?mine=true&day=" + day(ctx.now) + "&days=42"),
    api("notices?filter=inbox"),
  ]);
  profileHeader(view, me.profile, ctx, false);
  const native=el("a",CampusLocale.t("mine.title"),"action primary");
  native.href="/native/index.html#mine";view.append(native);
  const aside = box("aside"),
    main = box("reading", el("h2", CampusLocale.word("online.999a459c3")));
  for (const [label, route] of [
    [CampusLocale.t("online.797c0c6bb"), "inbox"],
    [CampusLocale.t("online.796d20e91"), "saved"],
    [CampusLocale.t("online.cba523dd8"), "events?mine=1"],
    [CampusLocale.t("online.046e1f1b7"), "settings"],
    [CampusLocale.t("online.b525a6604"), "archive"],
  ])
    aside.append(nav(label, route, "tab"));
  aside.append(button(CampusLocale.word("online.f058d2685"), ctx.logout));
  view.append(box("split notices", aside, main));
  for (const n of notices.filter((n) => !n.seen).slice(0, 4)) noticeLine(main, n);
  if (!notices.some((n) => !n.seen)) main.append(el("p", CampusLocale.word("online.e1a4c56fe")));
  main.append(el("h2", CampusLocale.word("online.1ffc8110c")));
  for (const t of replies.slice(0, 5)) threadLine(main, t);
  if (!replies.length) main.append(el("p", CampusLocale.word("online.bb243444f")));
  main.append(el("h2", CampusLocale.word("online.d64171632")));
  for (const e of events.slice(0, 5)) eventLine(main, e, ctx.now);
  if (!events.length) main.append(nav(CampusLocale.word("online.a9f2467ef"), "events"));
  main.append(el("h2", CampusLocale.word("online.123469363")));
  const rows = drafts.all();
  if (!rows.length) main.append(el("p", CampusLocale.word("online.b2564e1d7")));
  for (const [key, d] of rows) {
    const route = key.slice(key.indexOf("|") + 1);
    main.append(
      row(
        link(d.title || CampusLocale.t("online.f5fa87ba2"), route),
        button(CampusLocale.word("online.1dfe58237"), async () => {
          if (confirm(CampusLocale.t("online.2906cbdac"))) {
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
  const state=await api("player"),T=k=>CampusLocale.t("mine."+k);
  const card=el("section","","sheet");
  card.append(el("h2",T("title")));
  const launch=el("a",T("marks"),"action primary");
  launch.href="/native/index.html#mine";
  card.append(row(launch,nav(T("public"),"public/"+me.id)),el("h3",T("sessions")));
  for(const d of state.sessions)card.append(el("p",(d.current?"● ":"")+d.kind+" · "+date(d.since)));
  card.append(row(button(T("other"),async()=>{await api("player/other-sessions","POST",{});location.reload();}),
    button(T("export"),async()=>{
      const response=await api("player/export");
      if(!card.isConnected||response.account!==me.id)return;
      const a=el("a");a.download="campus-export.json";
      a.href=URL.createObjectURL(new Blob([JSON.stringify(response,null,2)],{type:"application/json"}));a.click();
      setTimeout(()=>URL.revokeObjectURL(a.href),1000);
    })));
  for(const t of state.bindings)card.append(row(el("span",t.player.slice(0,8)),button(T("unlink"),async()=>{
    await api("player/unlink","POST",{target:state.account,player:t.player});location.reload();
  })));
  for(const t of state.items){
    const k=t.item_key, plan=k.startsWith("plan:");
    const input=el("input");input.value=t.item_value;input.maxLength=240;
    const update=async remove=>{
      await api("player/item","PUT",{target:state.account,key:k,revision:state.revision,value:input.value,remove});
      location.reload();
    };
    card.append(row(...(plan?[input,button(T("edit"),()=>update(false))]:[nav(CampusLocale.t("target."+k.slice(5)+".title"),"place/"+k.slice(5))]),button(T("remove"),()=>update(true))));
  }
  for(const b of state.batches)if(!b.undone)card.append(button(T("undo")+" · "+b.batch.slice(0,8),async()=>{
    await api("player/undo","POST",{target:state.account,batch:b.batch});location.reload();
  }));
  view.append(card);
  const prefs = el("form", "", "sheet");
  prefs.append(el("h2", CampusLocale.word("online.b63514bf5")));
  options(
    prefs,
    CampusLocale.t("online.b3df9ee71"),
    "home",
    [
      ["today", CampusLocale.t("online.5c9cf5e0d")],
      ["notices", CampusLocale.t("online.069c0ecbf")],
      ["channels", CampusLocale.t("online.5bcd0ddcd")],
      ["events", CampusLocale.t("online.a00f295cf")],
      ["map", CampusLocale.t("online.38d08b702")],
    ],
    a.home,
  );
  input(prefs, CampusLocale.word("online.e9401f917"), "important_only", a.important_only, "checkbox");
  input(prefs, CampusLocale.word("online.9f7cb0895"), "show_bio", a.show_bio, "checkbox");
  const avatars = (await fetch("/journal/map.json").then((r) => r.json())).avatars,
    grid = box("avatars");
  prefs.append(el("h3", CampusLocale.word("online.381187db6")), grid);
  for (const v of [...avatars, { id: "", label: CampusLocale.t("online.fc3ffd80c") }]) {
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
      v.id ? photo("cast/" + v.id + ".png", v.description, "figure") : "",
      v.label,
    );
    grid.append(label);
  }
  prefs.append(el("small", CampusLocale.word("online.b0b985ec7")), el("button", CampusLocale.word("online.c8550237b"), "primary"));
  prefs.append(button(CampusLocale.word("language.sync"), async () => {
    const language = CampusLocale.state.lang;
    await api("me/language", "PUT", {language});
    say(CampusLocale.t("language.synced"));
  }));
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
      say(CampusLocale.t("online.bd03c0aad"));
    } catch (err) {
      say(err.message);
    }
  };
  if (a.has_avatar)
    prefs.append(
      button(CampusLocale.word("online.c0dba7d70"), async () => {
        if (confirm(CampusLocale.t("online.8991a5020"))) {
          await api("me/avatar", "PUT", { image: "" });
          await identity();
          await ctx.render();
        }
      }),
    );
  view.append(prefs, el("h2", CampusLocale.word("online.fb87f3e65")));
  if (!lib.subscriptions.some((s) => s.target === "platform"))
    view.append(
      button(CampusLocale.word("online.223a63b5d"), async () => {
        await api("library", "PUT", { target: "platform", subscribe: true, saved: true });
        await ctx.render();
      }),
    );
  for (const s of lib.subscriptions) {
    view.append(
      row(
        el("strong", s.label),
        button(s.muted ? CampusLocale.t("online.308c6e3a9") : CampusLocale.t("online.7db2e189e"), async () => {
          await api("library", "PUT", { ...s, subscribe: true, saved: true, muted: !s.muted });
          await ctx.render();
        }),
        toggle(ctx, s.target, true, true),
      ),
    );
  }
  const blocked = await api("blocks");
  view.append(el("h2", CampusLocale.word("online.cd9c02a09")));
  if (!blocked.length) view.append(el("p", CampusLocale.word("online.fc78efe46")));
  for (const p of blocked)
    view.append(
      row(
        el("span", p.nickname),
        button(CampusLocale.word("online.2874e980d"), async () => {
          await api("blocks/" + p.id, "PUT", { blocked: false });
          await ctx.render();
        }),
      ),
    );
  const security = form(
    CampusLocale.word("online.2079bd640"),
    [
      [CampusLocale.t("online.a114cfb68"), "current", "", "password"],
      [CampusLocale.t("online.15b1121b0"), "password", "", "password"],
      [CampusLocale.t("online.6fde05a91"), "repeat", "", "password"],
    ],
    CampusLocale.t("online.1aeb4d59b"),
    async (d, f) => {
      if (d.password !== d.repeat) throw Error(CampusLocale.t("online.e3acf74e2"));
      await api("me/security", "PUT", { current: d.current, password: d.password });
      f.reset();
      say(CampusLocale.t("online.c02bffa04"));
    },
  );
  security.elements.current.autocomplete = "current-password";
  for (const key of ["password", "repeat"])
    security.elements[key].autocomplete = "new-password";
  security.append(
    button(CampusLocale.word("online.2c844b390"), async () => {
      await api("me/security", "PUT", {
        current: security.elements.current.value,
        sessionsOnly: true,
      });
      security.reset();
      say(CampusLocale.t("online.7894d2f5e"));
    }),
  );
  view.append(security);
}
export async function inbox(view, ctx) {
  const [notes, threads] = await Promise.all([
    api("notices?filter=inbox&offset=" + (ctx.params.offset || 0)),
    api("discussions?filter=replies&offset=" + (ctx.params.replies || 0)),
  ]);
  view.append(el("h1", CampusLocale.word("online.797c0c6bb")));
  view.append(nav(CampusLocale.word("letters.title"), "notices"));
  for (const [label, change] of [
    [CampusLocale.t("online.41b48fab2"), true],
    [CampusLocale.t("online.b2e9090ef"), false],
  ]) {
    const group = notes.filter((n) => (n.category === "CHANGE") === change);
    view.append(el("h2", label));
    for (const n of group) noticeLine(view, n);
    if (!group.length) view.append(el("p", CampusLocale.word("online.e359b91cf")));
  }
  more(view, "inbox", ctx.params, notes.length, 40);
  view.append(el("h2", CampusLocale.word("online.910c3e4d1")));
  if (!threads.length) view.append(el("p", CampusLocale.word("online.bb243444f")));
  for (const t of threads) {
    const wrap = box("message-row");
    threadLine(wrap, t);
    wrap.append(
      button(t.seen ? CampusLocale.t("online.fe32886b3") : CampusLocale.t("online.71ef3f727"), async () => {
        await api("messages/" + t.id, "PUT", { seen: !t.seen });
        await ctx.render();
      }),
    );
    view.append(wrap);
  }
  if (+ctx.params.replies)
    view.append(nav(CampusLocale.word("online.a6ea98172"), "inbox?replies=" + Math.max(0, +ctx.params.replies - 40)));
  if (threads.length === 40)
    view.append(nav(CampusLocale.word("online.96931b62d"), "inbox?replies=" + (Number(ctx.params.replies || 0) + 40)));
  view.append(el("h2", CampusLocale.word("online.3e05069e7")));
  await reminders(view, ctx);
}
export async function saved(view, ctx) {
  const [data, lib] = await Promise.all([atlas(), library()]);
  const kind = ctx.id || "notice",
    offset = +ctx.params.offset || 0;
  view.append(el("h1", CampusLocale.word("online.796d20e91")));
  const bar = row();
  view.append(bar);
  for (const [key, label] of [
    ["notice", CampusLocale.t("online.069c0ecbf")],
    ["place", CampusLocale.t("online.6c5bfe1ec")],
    ["thread", CampusLocale.t("online.88c0323c5")],
    ["resource", CampusLocale.t("online.daa6d02a5")],
    ["event", CampusLocale.t("online.9e9bead81")],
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
        line(list, title(i), "place/" + i.id, CampusLocale.t("online.63b79857a") + date(v.saved_at), i.image);
    }
  if (!list.children.length) list.append(el("p", CampusLocale.word("online.8855e5ba4")));
}
