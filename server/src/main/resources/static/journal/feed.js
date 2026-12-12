import { me, el, link, row, button, api, date, say, input, form, cover } from "../ui.js";
import {
  nav,
  box,
  pill,
  photo,
  day,
  hh,
  local,
  shift,
  formatDay,
  stamp,
  external,
  more,
  searchForm,
  urlParams,
  pageLink,
  line,
  threadLine,
  contextLink,
  toggle,
  library,
} from "./tools.js";

const categories = { PLATFORM: "平台公告", CHANNEL: "频道通知", CHANGE: "活动更正" };
export const source = (n) => n.channel_name || categories[n.category];
const when = (e) =>
  [date(e.starts_at), e.ends_at ? "至 " + date(e.ends_at) : "", e.place, e.gate]
    .filter(Boolean)
    .join(" · ");
const status = (e, now) =>
  e.cancelled
    ? "已取消"
    : Date.parse(e.starts_at) > Date.parse(now)
      ? "即将开始"
      : Date.parse(e.ends_at) > Date.parse(now)
        ? "进行中"
        : e.ends_at
          ? "已结束"
          : "已开始";
function change(n) {
  return box(
    "difference",
    box(
      "before",
      el("small", "原集合点"),
      el("del", n.old_place + " · " + n.old_gate),
      el("small", date(n.old_start)),
    ),
    el("span", "→", "direction"),
    box(
      "after",
      el("small", n.cancelled ? "已取消" : "新集合点"),
      el("strong", n.place + " · " + n.gate),
      el("small", date(n.event_start)),
    ),
  );
}
export function noticeLine(parent, n) {
  return line(
    parent,
    n.fields.title,
    "notices/" + n.id,
    [
      source(n),
      date(n.changed_at),
      n.category === "CHANGE" ? n.gate : "",
      n.revision > 1 ? "第 " + n.revision + " 版" : "",
    ]
      .filter(Boolean)
      .join(" · "),
    "",
    n.state === "ARCHIVED" ? "已归档" : n.pinned ? "置顶" : me.id && !n.seen ? "未读" : "",
  );
}
export function eventLine(parent, e, now) {
  const item = line(parent, e.title, "event/" + e.id, when(e), "", status(e, now));
  if (e.cancelled) item.classList.add("cancelled");
  return item;
}
export async function today(view, ctx) {
  const now = ctx.now,
    d = day(now),
    mine = !!me.id;
  const [changes, deadlines, events, subscriptions, publications] = await Promise.all([
    mine ? api("notices?filter=changes") : [],
    api(
      "events?day=" + d + "&days=7&deadlines=true&upcoming=true" + (mine ? "&mine=true" : ""),
    ),
    api("events?upcoming=true&day=" + d + (mine ? "&mine=true" : "")),
    mine ? api("notices?filter=inbox&unread=1") : [],
    api("notices"),
  ]);
  const upcoming = events.filter(
    (e) => !e.cancelled && Date.parse(e.ends_at || e.starts_at) > Date.parse(now),
  );
  const due = deadlines.filter((e) => Date.parse(e.deadline) > Date.parse(now));
  const header = box(
    "section-title",
    el("h1", "今天在昆杜"),
    box(
      "dateline",
      el(
        "em",
        new Date(now).toLocaleDateString("en-US", {
          weekday: "long",
          month: "long",
          day: "numeric",
          timeZone: "Asia/Shanghai",
        }),
      ),
      el("small", formatDay(d) + " · 昆山"),
    ),
  );
  const hero = box("postcard"),
    copy = box("postcard-text"),
    used = new Set();
  const claim = (n) => (n.event_id ? "event:" + n.event_id : n.id);
  const first = changes[0],
    e = due[0] || upcoming[0],
    notice =
      subscriptions.find((n) => !n.seen) ||
      publications.find((n) => n.category !== "CHANGE" && !n.seen);
  if (first) {
    used.add(claim(first));
    copy.append(
      pill("你关注的活动有变动"),
      el("h2", first.fields.title),
      el("p", first.cancelled ? first.fields.body : first.old_gate + " → " + first.gate),
      el("p", date(first.event_start) + " · " + first.nickname),
      nav("查看更正  →", "notices/" + first.id, "action light"),
    );
  } else if (e) {
    used.add("event:" + e.id);
    copy.append(
      pill(due.length ? "报名即将截止" : mine ? "我的日程" : "今日校园"),
      el("h2", e.title),
      el(
        "p",
        (due.length ? "报名截止 " + date(e.deadline) + "\n" : "") +
          when(e) +
          " · " +
          e.organizer,
      ),
      nav("查看安排  →", "event/" + e.id, "action light"),
    );
  } else if (notice) {
    used.add(claim(notice));
    copy.append(
      pill(source(notice)),
      el("h2", notice.fields.title),
      el("p", notice.fields.summary || notice.fields.body.slice(0, 92)),
      nav("阅读公告  →", "notices/" + notice.id, "action light"),
    );
  } else {
    copy.append(
      pill("校园手记"),
      el("h2", "从湖心亭出发"),
      el("p", "找一间讨论室，看看今天能去哪里。"),
      nav("打开校园地图  →", "map", "action light"),
    );
  }
  hero.append(copy);
  const left = box("reading", el("h2", mine ? "与你有关" : "校园索引")),
    right = box(
      "schedule",
      box("section-title", el("h2", "今日安排"), link("日历 →", "events/" + d)),
    );
  for (const n of [...changes, ...subscriptions, ...publications]) {
    if (
      used.has(claim(n)) ||
      left.children.length > 4 ||
      (!n.changed_for_me && n.category === "CHANGE" && me.id)
    )
      continue;
    used.add(claim(n));
    noticeLine(left, n);
  }
  if (left.children.length < 3) {
    line(left, "找一间研讨室", "search?q=研讨室", "图书馆 · 学习空间与预约", "library.png");
    line(
      left,
      "认识校园社团",
      "search?kind=CLUB",
      "查找社团介绍与参加方式",
      "conference-center.png",
    );
    if (!mine) left.append(button("登录后订阅活动", () => ctx.login()));
  }
  for (const event of upcoming.slice(0, 6)) {
    const item = link("", "event/" + event.id);
    item.className = "time-node";
    item.append(
      el("time", hh(event.starts_at)),
      box("", el("strong", event.title), el("small", event.gate + " · " + status(event, now))),
    );
    right.append(item);
  }
  if (!upcoming.length)
    right.append(
      el("p", mine ? "今天还没有收藏的安排。" : "今天暂无公开安排。"),
      link("浏览活动日历 →", "events"),
    );
  if (events.length === 50) right.append(link("查看完整日程", "events/" + d));
  view.append(header, hero, box("split home", left, right));
}

export async function notifications(view, ctx) {
  const { params, id } = ctx;
  const side = box("aside"),
    reading = box("reading");
  view.append(
    box("section-title", el("h1", "我的公告"), el("small", "校务公告与校园动态")),
    box("split notices", side, reading),
  );
  const filter = params.filter || "";
  for (const [key, label] of [
    ["", "全部公告"],
    ["unread", "未读"],
    ["due", "七日内截止"],
    ["saved", "已收藏"],
    ["archive", "归档"],
    ["personal", "个人提醒"],
  ]) {
    if (!me.id && ["unread", "saved", "personal"].includes(key)) continue;
    side.append(
      nav(
        label,
        pageLink("notices", { ...params, filter: key, offset: 0 }),
        !id && filter === key ? "tab selected" : "tab",
      ),
    );
  }
  side.append(el("h3", "来源"));
  for (const [key, label] of Object.entries({ "": "所有来源", ...categories }))
    side.append(
      nav(
        label,
        pageLink("notices", {
          ...params,
          source: key,
          filter: filter === "personal" ? "" : filter,
          offset: 0,
        }),
        key === params.source ? "tab selected" : "tab",
      ),
    );
  if (!id) {
    if (filter === "personal" && me.id) {
      await reminders(reading, ctx);
      return;
    }
    searchForm(reading, "notices", params, "搜索公告");
    const rows = await api("notices?" + urlParams(params));
    for (const n of rows) noticeLine(reading, n);
    if (!rows.length) reading.append(el("p", "暂时没有符合条件的公告。"));
    more(reading, "notices", params, rows.length, 40);
    return;
  }
  const n = await api("notices/" + id);
  reading.append(
    link("← 全部公告", "notices"),
    row(
      pill(source(n)),
      el("small", n.channel_id ? "仅频道成员" : "公开可读"),
      n.important ? pill("重要") : "",
      n.state === "ARCHIVED" ? pill("已归档") : "",
    ),
    el("h2", n.fields.title, "headline"),
    el("small", [n.nickname || "平台", date(n.changed_at), "修订 " + n.revision].join(" · ")),
  );
  if (n.fields.summary) reading.append(el("p", n.fields.summary, "lead"));
  if (n.category === "CHANGE") reading.append(change(n));
  const content = el("div", "", "body");
  for (const para of n.fields.body.split(/\n\s*\n/))
    content.append(para.startsWith("## ") ? el("h3", para.slice(3)) : el("p", para));
  reading.append(content);
  if (n.remind_until) reading.append(el("p", "停止提醒　" + date(n.remind_until)));
  if (n.expires_at) reading.append(el("p", "归档时间　" + date(n.expires_at)));
  const actions = row();
  if (n.event_id) {
    const e = await api("events/" + n.event_id);
    reading.append(el("h3", "当前活动安排"), el("p", e.cancelled ? "活动已取消" : when(e)));
    actions.append(nav("原活动", "event/" + e.id), saveEvent(ctx, e));
    if (e.gate_id) actions.append(nav("地图上看入口", "map/" + e.gate_id));
    else if (e.place_id) actions.append(nav("查看建筑", "place/" + e.place_id));
  }
  const place = n.event_place || n.place_id;
  if (place) {
    const { atlas } = await import("./tools.js"),
      v = (await atlas())[place];
    if (v?.image) reading.append(photo(v.image, v.caption || v.title, "site-photo"));
    if (!n.event_id) actions.append(nav("地点手记", "place/" + place));
  }
  if (n.fields.url) actions.append(external("相关资料", n.fields.url));
  const available = (await api("rooms")).some(
    (r) =>
      r.kind === "TOPIC" &&
      (!r.owner_only || r.govern) &&
      (!n.channel_id || (r.channel_id === n.channel_id && !r.public_read)),
  );
  if (available)
    actions.append(
      contextLink("参与讨论", {
        place,
        event: n.cancelled ? null : n.event_id,
        channel: n.channel_id,
        notice: id,
      }),
    );
  actions.append(
    toggle(ctx, id, n.saved),
    button("复制链接", async () => {
      await navigator.clipboard.writeText(location.href);
      say("已复制公告链接");
    }),
  );
  reading.append(actions);
  if (me.id) {
    let observer,
      pending = false;
    const mark = async (seen) => {
      if (pending || !ctx.valid()) return;
      pending = true;
      observer?.disconnect();
      try {
        await api("notices/" + id + "/read", "PUT", { version: n.revision, seen });
        n.seen = seen;
        manual.textContent = seen ? "标为未读" : "标记已读";
        ctx.badge();
      } finally {
        pending = false;
      }
    };
    const manual = button(n.seen ? "标为未读" : "标记已读", () => mark(!n.seen));
    actions.append(manual);
    if (n.needs_ack && n.state === "PUBLISHED")
      actions.append(
        n.confirmed
          ? pill("已确认")
          : button("确认已知悉", async () => {
              if (!confirm("仅确认已知悉本版公告，不会报名。")) return;
              await api("notices/" + id + "/read", "PUT", {
                version: n.revision,
                confirm: true,
              });
              await ctx.render();
            }),
      );
    if (!n.seen && window.IntersectionObserver) {
      observer = new IntersectionObserver(([entry]) => {
        if (entry.isIntersecting && !document.hidden && content.isConnected && ctx.valid())
          mark(true).catch((e) => say(e.message));
      });
      observer.observe(content);
      ctx.dispose(() => observer.disconnect());
    }
  }
  const revisions = el("details");
  revisions.append(el("summary", "变更历史"));
  for (const h of n.history)
    revisions.append(
      el("p", "第 " + h.version + " 版 · " + h.nickname + " · " + date(h.created_at)),
    );
  if (n.history.length) reading.append(revisions);
}

function saveEvent(ctx, e) {
  return button(
    e.saved ? "移出我的日历" : "加入我的日历",
    ctx.guarded(async () => {
      if (e.saved && !confirm("将从我的日历移除此活动及私人备注、提醒。继续吗？")) return;
      await api("events/" + e.id + "/save", "PUT", { saved: !e.saved });
      await ctx.render();
      say(e.saved ? "已移出日历" : "已加入日历，报名请按活动说明操作。");
    }),
    "primary",
  );
}
export async function eventDetail(view, ctx) {
  const [e, threads] = await Promise.all([
    api("events/" + ctx.id),
    api("discussions?event=" + ctx.id),
  ]);
  const body = box(
      "reading",
      pill(status(e, ctx.now)),
      el("h1", e.title),
      el("p", when(e), "lead"),
      el("small", e.organizer + " · 发布者 " + e.publisher + " · 修订 " + e.revision),
    ),
    side = box("schedule", el("h2", "参与方式"), el("p", e.participation));
  view.append(link("← 活动日历", "events/" + day(e.starts_at)), box("split", body, side));
  if (e.deadline) side.append(el("p", "报名截止 " + date(e.deadline)));
  if (!e.cancelled && (!e.deadline || Date.parse(e.deadline) > Date.parse(ctx.now)))
    side.append(external("前往报名", e.signup_url));
  side.append(
    row(saveEvent(ctx, e), toggle(ctx, "event:" + e.id, e.following, true)),
    el("small", "收藏和订阅不会自动报名。"),
  );
  if (e.saved)
    side.append(
      form(
        "私人备注与站内提醒",
        [
          ["只有自己可见", "note", e.note, "textarea"],
          ["提醒时间（昆山）", "remind_at", local(e.remind_at), "datetime-local"],
        ],
        "保存备注",
        async (d) => {
          await api("events/" + e.id + "/save", "PUT", {
            saved: true,
            note: d.note,
            ...(e.cancelled ? {} : { remind_at: stamp(d.remind_at) }),
          });
          say("已保存");
        },
      ),
    );
  if (e.creator_id === me.id || me.role === "DEVELOPER")
    side.append(nav("更正或取消活动", "event-edit/" + e.id));
  if (e.gate_id) body.append(nav("定位入口", "map/" + e.gate_id));
  else body.append(el("small", "文字集合点 · 暂无入口定位"));
  if (e.place_id) body.append(nav("地点手记", "place/" + e.place_id));
  if (e.history.length) body.append(el("h2", "更正记录"));
  for (const h of e.history)
    body.append(
      box(
        "revision",
        el("strong", h.reason),
        change({ ...h, place: h.new_place, gate: h.new_gate, event_start: h.new_start }),
        el("small", h.nickname + " · " + date(h.changed_at)),
      ),
    );
  body.append(el("h2", "关联讨论"));
  for (const t of threads) threadLine(body, t);
  if (!threads.length) body.append(el("p", "尚无可见讨论。"));
  if (!e.cancelled) {
    const room = (await api("rooms")).find(
      (r) =>
        r.kind === "TOPIC" &&
        (!r.owner_only || r.govern) &&
        threads.some((t) => t.room_id === r.id),
    );
    body.append(
      contextLink("向组织者提问", { event: e.id, place: e.place_id, room: room?.id }),
    );
  }
}

export async function calendar(view, ctx) {
  const { params } = ctx,
    d = ctx.id || day(ctx.now),
    mode = params.mode || "week",
    mine = !!me.id && params.mine === "1";
  const month = d.slice(0, 7) + "-01",
    start =
      mode === "month"
        ? month
        : mode === "week"
          ? shift(d, -((new Date(d).getUTCDay() + 6) % 7))
          : d;
  const count =
    mode === "month"
      ? new Date(Date.UTC(+d.slice(0, 4), +d.slice(5, 7), 0)).getUTCDate()
      : mode === "week"
        ? 7
        : 1;
  const route = (date, patch = {}) =>
    pageLink("events/" + date, { ...params, offset: 0, ...patch });
  const bar = row();
  for (const [key, label] of [
    ["month", "月"],
    ["week", "周"],
    ["day", "议程"],
  ])
    bar.append(nav(label, route(d, { mode: key }), mode === key ? "action primary" : "action"));
  if (me.id)
    bar.append(nav(mine ? "全部活动" : "我的日历", route(d, { mine: mine ? "" : "1" })));
  if (me.profile?.organizes || me.role === "DEVELOPER")
    bar.append(nav("新建活动", "event-edit"));
  view.append(box("section-title", el("h1", "校园活动日历"), bar));
  const paramsApi = { day: start, days: count, mine, offset: params.offset || 0 },
    deadlines = params.deadlines === "1";
  const events = await api("events?" + urlParams({ ...paramsApi, deadlines }));
  const grid = box("calendar-grid"),
    panel = box("reading"),
    agenda = box("schedule", el("h2", formatDay(d)));
  panel.append(
    box(
      "section-title",
      nav("← 上期", route(shift(start, mode === "month" ? -1 : -count))),
      el("h2", d.slice(0, 7).replace("-", " 年 ") + " 月"),
      nav("下期 →", route(shift(start, count))),
    ),
  );
  for (const w of "一二三四五六日") grid.append(el("small", w));
  for (let i = 0; i < (new Date(start).getUTCDay() + 6) % 7 && mode !== "day"; i++)
    grid.append(el("span"));
  if (mode !== "day")
    for (let i = 0; i < count; i++) {
      const key = shift(start, i),
        cell = nav(+key.slice(-2), route(key), "date-cell" + (key === d ? " selected" : ""));
      cell.setAttribute("aria-label", formatDay(key));
      if (events.some((e) => day(deadlines ? e.deadline : e.starts_at) === key))
        cell.classList.add("occupied");
      grid.append(cell);
    }
  if (mode !== "day") panel.append(grid);
  panel.append(
    row(
      nav("今天", route(day(ctx.now))),
      nav(
        deadlines ? "按活动时间" : "看报名截止",
        route(d, { deadlines: deadlines ? "" : "1" }),
      ),
    ),
    el("h2", deadlines ? "报名截止" : "本期安排"),
  );
  const selected =
    mode === "day" ? events : await api("events?" + urlParams({ day: d, mine, deadlines }));
  for (const e of events) {
    if (deadlines) panel.append(pill("截止 " + date(e.deadline)));
    eventLine(panel, e, ctx.now);
  }
  for (const e of selected) {
    if (
      mine &&
      !e.cancelled &&
      selected.some(
        (v) =>
          !v.cancelled &&
          v.id !== e.id &&
          Date.parse(v.starts_at) < Date.parse(e.ends_at || e.starts_at) + 1 &&
          Date.parse(e.starts_at) < Date.parse(v.ends_at || v.starts_at) + 1,
      )
    )
      agenda.append(pill("日程可能重叠"));
    agenda.append(
      box(
        "time-node",
        el("time", hh(deadlines ? e.deadline : e.starts_at)),
        box(
          "",
          link(e.title, "event/" + e.id),
          el("small", e.gate + " · " + status(e, ctx.now)),
        ),
      ),
    );
  }
  if (!events.length) panel.append(el("p", "本期暂无安排。"));
  if (!selected.length) agenda.append(el("p", "所选日期暂无安排。"));
  more(panel, "events/" + d, params, events.length, 50);
  view.append(box("split", panel, agenda));
}
export async function reminders(view, ctx) {
  const rows = await api("reminders");
  if (!rows.length) view.append(el("p", "当前没有到时的私人提醒。"));
  for (const e of rows)
    view.append(
      row(
        link(e.title, "event/" + e.id),
        el("small", when(e)),
        button(e.seen ? "标为未读" : "知道了", async () => {
          await api("reminders/" + e.id, "PUT", { version: e.reminder_version, seen: !e.seen });
          await ctx.render();
        }),
      ),
    );
}
