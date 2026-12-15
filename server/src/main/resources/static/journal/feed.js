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

const categories = { PLATFORM: CampusLocale.word("online.d29a8a2a1"), CHANNEL: CampusLocale.word("online.32cd7ac4f"), CHANGE: CampusLocale.word("online.b885652da") };
export const source = (n) => n.channel_name || categories[n.category];
const when = (e) =>
  [date(e.starts_at), e.ends_at ? CampusLocale.t("online.83532308e") + date(e.ends_at) : "", e.place, e.gate]
    .filter(Boolean)
    .join(" · ");
const status = (e, now) =>
  e.cancelled
    ? CampusLocale.t("online.a37778f17")
    : Date.parse(e.starts_at) > Date.parse(now)
      ? CampusLocale.t("online.939561e60")
      : Date.parse(e.ends_at) > Date.parse(now)
        ? CampusLocale.t("online.dc9591e56")
        : e.ends_at
          ? CampusLocale.t("online.d79b1d0e5")
          : CampusLocale.t("online.39198d42f");
function change(n) {
  return box(
    "difference",
    box(
      "before",
      el("small", CampusLocale.word("online.b8177f6cd")),
      el("del", n.old_place + " · " + n.old_gate),
      el("small", date(n.old_start)),
    ),
    el("span", "→", "direction"),
    box(
      "after",
      el("small", n.cancelled ? CampusLocale.t("online.a37778f17") : CampusLocale.t("online.5b42672d7")),
      el("strong", n.place + " · " + n.gate),
      el("small", date(n.event_start)),
    ),
  );
}
// Render only a supplied variant. Never interpret an author's strings as message keys or HTML.
function authored(n, field) {
  return {readCopy:()=>CampusLocale.notice(n,field)};
}
export function noticeLine(parent, n) {
  return line(
    parent,
    authored(n, "title"),
    "notices/" + n.id,
    [
      source(n),
      date(n.changed_at),
      n.category === "CHANGE" ? n.gate : "",
      n.revision > 1 ? CampusLocale.t("revision.number",{number:n.revision}) : "",
    ]
      .filter(Boolean)
      .join(" · "),
    "",
    n.state === "ARCHIVED" ? CampusLocale.t("online.82395d423") : n.pinned ? CampusLocale.t("online.173f88d28") : me.id && !n.seen ? CampusLocale.t("online.4d0680f9e") : "",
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
    el("h1", CampusLocale.word("online.3ee1022cf")),
    box(
      "dateline",
      el(
        "em",
        new Date(now).toLocaleDateString(document.documentElement.lang, {
          weekday: "long",
          month: "long",
          day: "numeric",
          timeZone: "Asia/Shanghai",
        }),
      ),
      el("small", formatDay(d) + CampusLocale.t("online.985b43f24")),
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
      pill(CampusLocale.word("online.f5d2bafe5")),
      el("h2", authored(first, "title")),
      el("p", first.cancelled ? first.fields.body : first.old_gate + " → " + first.gate),
      el("p", date(first.event_start) + " · " + first.nickname),
      nav(CampusLocale.word("online.7a848da6d"), "notices/" + first.id, "action light"),
    );
  } else if (e) {
    used.add("event:" + e.id);
    copy.append(
      pill(due.length ? CampusLocale.t("online.fe29ca444") : mine ? CampusLocale.t("online.7aef88866") : CampusLocale.t("online.b39f115f5")),
      el("h2", e.title),
      el(
        "p",
        (due.length ? CampusLocale.t("online.a5f9c8ca5") + date(e.deadline) + "\n" : "") +
          when(e) +
          " · " +
          e.organizer,
      ),
      nav(CampusLocale.word("online.239c007e1"), "event/" + e.id, "action light"),
    );
  } else if (notice) {
    used.add(claim(notice));
    copy.append(
      pill(source(notice)),
      el("h2", authored(notice, "title")),
      el("p", {readCopy:()=>CampusLocale.notice(notice,"summary") || CampusLocale.notice(notice,"body").slice(0,92)}),
      nav(CampusLocale.word("online.8f55cda10"), "notices/" + notice.id, "action light"),
    );
  } else {
    copy.append(
      pill(CampusLocale.word("online.028a4ff53")),
      el("h2", CampusLocale.word("online.47d47e1c4")),
      el("p", CampusLocale.word("online.95f8d1dd5")),
      nav(CampusLocale.word("online.b3ecb4ca0"), "map", "action light"),
    );
  }
  hero.append(copy);
  const left = box("reading", el("h2", mine ? CampusLocale.t("online.7213e4c21") : CampusLocale.t("online.7d1f190fa"))),
    right = box(
      "schedule",
      box("section-title", el("h2", CampusLocale.word("online.8ecc1c995")), link(CampusLocale.word("online.cdd47463e"), "events/" + d)),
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
    line(left, CampusLocale.t("online.c28b3cf4e"), "search?q=研讨室", CampusLocale.t("online.224216fec"), "library.png");
    line(
      left,
      CampusLocale.t("online.473fcc59d"),
      "search?kind=CLUB",
      CampusLocale.t("online.ee265a58c"),
      "conference-center.png",
    );
    if (!mine) left.append(button(CampusLocale.word("online.b620b5d3b"), () => ctx.login()));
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
      el("p", mine ? CampusLocale.t("online.fe96d96bb") : CampusLocale.t("online.c0cc0049c")),
      link(CampusLocale.word("online.b1d95a541"), "events"),
    );
  if (events.length === 50) right.append(link(CampusLocale.word("online.fd7d7d57b"), "events/" + d));
  view.append(header, hero, box("split home", left, right));
}

export async function notifications(view, ctx) {
  const { params, id } = ctx;
  const side = box("aside"),
    reading = box("reading");
  view.append(
    box("section-title", el("h1", CampusLocale.word("online.f9324ecdc")), el("small", CampusLocale.word("online.287abe2c7"))),
    box("split notices", side, reading),
  );
  const filter = params.filter || "";
  for (const [key, label] of [
    ["", CampusLocale.t("online.ecdf21dfb")],
    ["unread", CampusLocale.t("online.4d0680f9e")],
    ["due", CampusLocale.t("online.08bf962c7")],
    ["saved", CampusLocale.t("online.471dd4d7f")],
    ["archive", CampusLocale.t("online.5292ab1a3")],
    ["personal", CampusLocale.t("online.3e05069e7")],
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
  side.append(el("h3", CampusLocale.word("online.a488e93d6")));
  for (const [key, label] of Object.entries({ "": CampusLocale.t("online.396c7932c"), ...categories }))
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
    searchForm(reading, "notices", params, CampusLocale.t("online.11f84fe6c"));
    const rows = await api("notices?" + urlParams(params));
    for (const n of rows) noticeLine(reading, n);
    if (!rows.length) reading.append(el("p", CampusLocale.word("online.5a99ad2b8")));
    more(reading, "notices", params, rows.length, 40);
    return;
  }
  const n = await api("notices/" + id);
  reading.append(
    link(CampusLocale.word("online.cf582bb1d"), "notices"),
    row(
      pill(source(n)),
      el("small", n.channel_id ? CampusLocale.t("online.830067c2c") : CampusLocale.t("online.fc6e09ec8")),
      n.important ? pill(CampusLocale.word("online.a8cd9642a")) : "",
      n.state === "ARCHIVED" ? pill(CampusLocale.word("online.82395d423")) : "",
    ),
    el("h2", authored(n, "title"), "headline"),
    el("small", [n.nickname || CampusLocale.t("online.910887705"), date(n.changed_at), CampusLocale.t("online.1c4883995") + n.revision].join(" · ")),
  );
  reading.append(el("small", authored(n,"language")));
  if (n.fields.summary || n.fields.alternate_summary) reading.append(el("p", authored(n,"summary"), "lead"));
  if (n.category === "CHANGE") reading.append(change(n));
  const content = el("div", "", "body");
  CampusLocale.watch(content,()=>{
    const paragraphs = CampusLocale.notice(n,"body").split(/\n\s*\n/);
    content.replaceChildren(...paragraphs.map(para=>para.startsWith("## ") ? el("h3", para.slice(3)) : el("p", para)));
    const lang=n.fields.original_language;
    if (lang) content.lang = CampusLocale.locale(n.fields.alternate_body ? CampusLocale.state.lang : lang);
  });
  reading.append(content);
  if (n.remind_until) reading.append(el("p", CampusLocale.t("online.9e17f949f") + date(n.remind_until)));
  if (n.expires_at) reading.append(el("p", CampusLocale.t("online.d9d9ce961") + date(n.expires_at)));
  const actions = row();
  if (n.event_id) {
    const e = await api("events/" + n.event_id);
    reading.append(el("h3", CampusLocale.word("online.74db69d46")), el("p", e.cancelled ? CampusLocale.t("online.1d176587f") : when(e)));
    actions.append(nav(CampusLocale.word("online.3a77077ca"), "event/" + e.id), saveEvent(ctx, e));
    if (e.gate_id) actions.append(nav(CampusLocale.word("online.822326ffe"), "map/" + e.gate_id));
    else if (e.place_id) actions.append(nav(CampusLocale.word("online.c329a318e"), "place/" + e.place_id));
  }
  const place = n.event_place || n.place_id;
  if (place) {
    const { atlas } = await import("./tools.js"),
      v = (await atlas())[place];
    if (v?.image) reading.append(photo(v.image, v.caption || v.title, "site-photo"));
    if (!n.event_id) actions.append(nav(CampusLocale.word("online.91a0f26d2"), "place/" + place));
  }
  if (n.fields.url) actions.append(external(CampusLocale.t("online.000d25f98"), n.fields.url));
  const available = (await api("rooms")).some(
    (r) =>
      r.kind === "TOPIC" &&
      (!r.owner_only || r.govern) &&
      (!n.channel_id || (r.channel_id === n.channel_id && !r.public_read)),
  );
  if (available)
    actions.append(
      contextLink(CampusLocale.word("online.b127b483b"), {
        place,
        event: n.cancelled ? null : n.event_id,
        channel: n.channel_id,
        notice: id,
      }),
    );
  actions.append(
    toggle(ctx, id, n.saved),
    button(CampusLocale.word("online.8e86f9b1d"), async () => {
      await navigator.clipboard.writeText(location.href);
      say(CampusLocale.t("online.6de06c1be"));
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
        manual.textContent = seen ? CampusLocale.t("online.fe32886b3") : CampusLocale.t("online.71ef3f727");
        ctx.badge();
      } finally {
        pending = false;
      }
    };
    const manual = button(n.seen ? CampusLocale.t("online.fe32886b3") : CampusLocale.t("online.71ef3f727"), () => mark(!n.seen));
    actions.append(manual);
    if (n.needs_ack && n.state === "PUBLISHED")
      actions.append(
        n.confirmed
          ? pill(CampusLocale.word("online.d56a511f4"))
          : button(CampusLocale.word("online.bf3599500"), async () => {
              if (!confirm(CampusLocale.t("online.b2e1ad13a"))) return;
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
  revisions.append(el("summary", CampusLocale.word("online.454f12ca0")));
  for (const h of n.history)
    revisions.append(
      el("p", CampusLocale.t("online.9552fe3bd") + h.version + CampusLocale.t("online.86d768b2b") + h.nickname + " · " + date(h.created_at)),
    );
  if (n.history.length) reading.append(revisions);
}

function saveEvent(ctx, e) {
  return button(
    e.saved ? CampusLocale.t("online.a407a80c3") : CampusLocale.t("online.a43cfe0d6"),
    ctx.guarded(async () => {
      if (e.saved && !confirm(CampusLocale.t("online.b39924b46"))) return;
      await api("events/" + e.id + "/save", "PUT", { saved: !e.saved });
      await ctx.render();
      say(e.saved ? CampusLocale.t("online.7bf1b8d93") : CampusLocale.t("online.c69a38747"));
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
      el("p", {readCopy:()=>when(e)}, "lead"),
      el("small", e.organizer + CampusLocale.t("online.1cce09717") + e.publisher + CampusLocale.t("online.96bf00637") + e.revision),
    ),
    side = box("schedule", el("h2", CampusLocale.word("online.6a21df238")), el("p", e.participation));
  view.append(link(CampusLocale.word("online.445c5b7df"), "events/" + day(e.starts_at)), box("split", body, side));
  if (!e.cancelled && Date.parse(e.starts_at)>Date.now()) {
    const remaining = el("p");
    const tick=()=>remaining.textContent=CampusLocale.countdown(e.starts_at);
    CampusLocale.watch(remaining,tick);
    const interval=setInterval(tick,15000);
    ctx.dispose(()=>clearInterval(interval));
    side.append(remaining);
  }
  if (e.deadline) side.append(el("p", CampusLocale.t("online.a5f9c8ca5") + date(e.deadline)));
  if (!e.cancelled && (!e.deadline || Date.parse(e.deadline) > Date.parse(ctx.now)))
    side.append(external(CampusLocale.t("online.abc60f359"), e.signup_url));
  side.append(
    row(saveEvent(ctx, e), toggle(ctx, "event:" + e.id, e.following, true)),
    el("small", CampusLocale.word("online.a35036e9d")),
  );
  if (e.saved)
    side.append(
      form(
        CampusLocale.word("online.5ee3dfb8a"),
        [
          [CampusLocale.t("online.e55f565c1"), "note", e.note, "textarea"],
          [CampusLocale.t("online.5ed60b91d"), "remind_at", local(e.remind_at), "datetime-local"],
        ],
        CampusLocale.t("online.4f8b0ab08"),
        async (d) => {
          await api("events/" + e.id + "/save", "PUT", {
            saved: true,
            note: d.note,
            ...(e.cancelled ? {} : { remind_at: stamp(d.remind_at) }),
          });
          say(CampusLocale.t("online.1bd91a7d0"));
        },
      ),
    );
  if (e.creator_id === me.id || me.role === "DEVELOPER")
    side.append(nav(CampusLocale.word("online.c1f11f5fb"), "event-edit/" + e.id));
  if (e.gate_id) body.append(nav(CampusLocale.word("online.88dbf0653"), "map/" + e.gate_id));
  else body.append(el("small", CampusLocale.word("online.77edb4c8c")));
  if (e.place_id) body.append(nav(CampusLocale.word("online.91a0f26d2"), "place/" + e.place_id));
  if (e.history.length) body.append(el("h2", CampusLocale.word("online.179473cdd")));
  for (const h of e.history)
    body.append(
      box(
        "revision",
        el("strong", h.reason),
        change({ ...h, place: h.new_place, gate: h.new_gate, event_start: h.new_start }),
        el("small", h.nickname + " · " + date(h.changed_at)),
      ),
    );
  body.append(el("h2", CampusLocale.word("online.5d822d742")));
  for (const t of threads) threadLine(body, t);
  if (!threads.length) body.append(el("p", CampusLocale.word("online.f6ff5e6e2")));
  if (!e.cancelled) {
    const room = (await api("rooms")).find(
      (r) =>
        r.kind === "TOPIC" &&
        (!r.owner_only || r.govern) &&
        threads.some((t) => t.room_id === r.id),
    );
    body.append(
      contextLink(CampusLocale.word("online.ccf73a5f2"), { event: e.id, place: e.place_id, room: room?.id }),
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
    ["month", CampusLocale.t("online.1625179ba")],
    ["week", CampusLocale.t("online.5c553ec3f")],
    ["day", CampusLocale.t("online.dadfb6925")],
  ])
    bar.append(nav(label, route(d, { mode: key }), mode === key ? "action primary" : "action"));
  if (me.id)
    bar.append(nav(mine ? CampusLocale.t("online.f811fe094") : CampusLocale.t("online.cba523dd8"), route(d, { mine: mine ? "" : "1" })));
  if (me.profile?.organizes || me.role === "DEVELOPER")
    bar.append(nav(CampusLocale.word("online.edb763d96"), "event-edit"));
  view.append(box("section-title", el("h1", CampusLocale.word("online.29239bc3f")), bar));
  const paramsApi = { day: start, days: count, mine, offset: params.offset || 0 },
    deadlines = params.deadlines === "1";
  const events = await api("events?" + urlParams({ ...paramsApi, deadlines }));
  const grid = box("calendar-grid"),
    panel = box("reading"),
    agenda = box("schedule", el("h2", formatDay(d)));
  panel.append(
    box(
      "section-title",
      nav(CampusLocale.word("online.961b23c75"), route(shift(start, mode === "month" ? -1 : -count))),
      el("h2", new Intl.DateTimeFormat(document.documentElement.lang,{year:'numeric',month:'long',timeZone:'Asia/Shanghai'}).format(new Date(d+'T12:00:00+08:00'))),
      nav(CampusLocale.word("online.17c9e17b3"), route(shift(start, count))),
    ),
  );
  for (let i=0;i<7;i++)
    grid.append(el("small",{readCopy:()=>CampusLocale.t("online.80caf9b17")[i]}));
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
      nav(CampusLocale.word("online.d5f5a7a01"), route(day(ctx.now))),
      nav(
        deadlines ? CampusLocale.t("online.5ee943cb2") : CampusLocale.t("online.15924d8ad"),
        route(d, { deadlines: deadlines ? "" : "1" }),
      ),
    ),
    el("h2", deadlines ? CampusLocale.t("online.620f1001f") : CampusLocale.t("online.673a2bfff")),
  );
  const selected =
    mode === "day" ? events : await api("events?" + urlParams({ day: d, mine, deadlines }));
  for (const e of events) {
    if (deadlines) panel.append(pill(CampusLocale.t("online.087290168") + date(e.deadline)));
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
      agenda.append(pill(CampusLocale.word("online.03b9422a6")));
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
  if (!events.length) panel.append(el("p", CampusLocale.word("online.30e08fc5f")));
  if (!selected.length) agenda.append(el("p", CampusLocale.word("online.bfadb5406")));
  more(panel, "events/" + d, params, events.length, 50);
  view.append(box("split", panel, agenda));
}
export async function reminders(view, ctx) {
  const rows = await api("reminders");
  if (!rows.length) view.append(el("p", CampusLocale.word("online.0859dff10")));
  for (const e of rows)
    view.append(
      row(
        link(e.title, "event/" + e.id),
        el("small", when(e)),
        button(e.seen ? CampusLocale.t("online.fe32886b3") : CampusLocale.t("online.de32e2019"), async () => {
          await api("reminders/" + e.id, "PUT", { version: e.reminder_version, seen: !e.seen });
          await ctx.render();
        }),
      ),
    );
}
