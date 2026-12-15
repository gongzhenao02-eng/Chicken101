import {eventTools} from "./life.js";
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
  const rain=CampusPost.identify(n)==="rain";
  return box(
    "difference",
    box(
      "before",
      el("small", CampusLocale.word("online.b8177f6cd")),
      el("del", rain ? CampusLocale.word("letters.lake") : n.old_place + " · " + n.old_gate),
      el("small", {readCopy:()=>date(n.old_start)}),
    ),
    el("span", "→", "direction"),
    box(
      "after",
      el("small", CampusLocale.word(n.cancelled ? "online.a37778f17" : "online.5b42672d7")),
      el("strong", rain ? CampusLocale.word("letters.libraryGate") : n.place + " · " + n.gate),
      el("small", {readCopy:()=>date(n.event_start)}),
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
    {readCopy:()=>CampusPost.identify(n)?CampusLocale.t("letters.demo")+" · "+CampusPost.title(n):CampusPost.title(n)},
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
    hero.classList.add("wc-welcome");
    copy.append(
      pill(CampusLocale.word("letters.empty")),
      el("h2", CampusLocale.word("guide.south.title")),
      el("p", CampusLocale.word("guide.south.summary")),
      nav(CampusLocale.word("letters.title"), "notices?guide=guide.south", "action light"),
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

function guideAction(a) {
  const destinations={
    "door:library-east-1ujcrvu":"map/"+a.id,
    "resource:library":"place/"+a.id,
    study:"search?kind=study",saved:"saved/place",
    space:"go/point:south-gate-space"
  };
  if(a.id==="events")return button("",async()=>{
    const events=await api("events?upcoming=true");
    location.hash=events.length?"event/"+events[0].id:"search?kind=CLUB&schedule=empty";
  });
  return link("",destinations[a.id]);
}
function offlineLetters(view,ctx,params) {
  const P=CampusPost;
  const choice=CampusLetters.guides.find(g=>g.slug===params.guide);
  const board=P.layout(view,{detail:!!choice,state:"failed",current:choice?.slug,owner:me.id});
  board.controls.append(button(CampusLocale.word("letters.retry"),ctx.render));
  P.guide(board.reading,choice||CampusLetters.guides[0],guideAction);
}
export async function notifications(view, ctx) {
  const {id}=ctx, {guide,...params}=ctx.params, P=CampusPost;
  const choice=CampusLetters.guides.find(g=>g.slug===guide);
  const query=urlParams(params).toString(), suffix=query?"?"+query:"";
  const filtered=Object.entries(params).some(([k,v])=>v&&!(k==="offset"&&v==="0"));
  let rows,n,unread;
  try{
    [rows,n,unread]=await Promise.all([
      params.filter==="personal"?[]:api("notices"+suffix),
      id?api("notices/"+encodeURIComponent(id)):null,
      me.id?api("notices/unread-count"):null,
    ]);
  }catch(e){
    if(e.status===403||e.status===404||e.status===401) throw e;
    offlineLetters(view,ctx,ctx.params);
    return;
  }
  const state=rows.length||id?null:filtered?"none":"empty";
  const board=P.layout(view,{current:choice?.slug||(!rows.length&&!filtered&&!id?CampusLetters.guides[0].slug:null),
    detail:!!(id||choice||params.filter==="personal"),state,count:unread,filtered,params:suffix,owner:me.id});
  const side=box("wc-options"), filters=el("details","","wc-filter");
  filters.append(el("summary",CampusLocale.word("letters.filter")),side);
  board.section.append(filters);
  searchForm(filters,"notices",params,CampusLocale.t("online.11f84fe6c"));
  const oldPosition=history.state?.lettersPosition;
  if(oldPosition) requestAnimationFrame(()=>{
    if(ctx.valid())board.index.scrollTop=oldPosition;
  });
  board.index.addEventListener("click",e=>{
    const a=e.target.closest(".wc-card");
    if(a)history.replaceState({...history.state,lettersPosition:board.index.scrollTop},"");
  });
  for(const item of rows.sort((a,b)=>P.priority(a)-P.priority(b))){
    board.letters.append(P.item(item,id===item.id,suffix,!!me.id));
  }
  if(rows.length||+params.offset)more(board.controls,"notices",params,rows.length,40);
  const filter = params.filter || "";
  for (const [key, label] of [
    ["", CampusLocale.word("online.ecdf21dfb")],
    ["unread", CampusLocale.word("online.4d0680f9e")],
    ["due", CampusLocale.word("online.08bf962c7")],
    ["saved", CampusLocale.word("online.471dd4d7f")],
    ["archive", CampusLocale.word("online.5292ab1a3")],
    ["personal", CampusLocale.word("online.3e05069e7")],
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
  for (const [key, label] of Object.entries({ "": CampusLocale.word("online.396c7932c"), ...categories }))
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
    if(filter==="personal"&&me.id&&!choice){
      await reminders(board.reading,ctx);
    }else if(rows.length&&!choice){
      const first=rows[0],art=P.identify(first);
      if(art)board.reading.append(P.hero(art,"letters."+art+".alt",art==="walk"?"D01":art==="rain"?"D02":"D03"));
      const article=box("wc-writing",pill(art?CampusLocale.word("letters.demo"):source(first)),
        el("h2",{readCopy:()=>P.title(first)},"wc-title"),el("p",{readCopy:()=>CampusLocale.notice(first,"summary")||CampusLocale.notice(first,"body").slice(0,150)},"wc-lead"),
        box("wc-actions",link(CampusLocale.word("online.8f55cda10"),"notices/"+first.id+suffix)));
      board.reading.append(article);
    }else P.guide(board.reading,choice||CampusLetters.guides[0],guideAction);
    return;
  }
  const art=P.identify(n);
  if(art)board.reading.append(P.hero(art,"letters."+art+".alt",art==="walk"?"D01":art==="rain"?"D02":"D03"));
  const reading=box("wc-writing");
  board.reading.append(reading);
  if(n.state==="ARCHIVED")board.reading.classList.add("wc-archived");
  if(me.id&&!n.seen){
    board.reading.classList.add("wc-first");
    board.reading.append(P.node("span","wc-decor",P.node("i","wc-seal")));
  }
  reading.append(
    link(CampusLocale.word("online.cf582bb1d"), "notices"+suffix),
    row(
      pill(art?CampusLocale.word("letters.demo"):source(n)),
      el("small", CampusLocale.word(n.channel_id ? "online.830067c2c" : "online.fc6e09ec8")),
      n.important ? pill(CampusLocale.word("online.a8cd9642a")) : "",
      n.state === "ARCHIVED" ? pill(CampusLocale.word("online.82395d423")) : "",
    ),
    el("h2",{readCopy:()=>P.title(n)}, "headline"),
    el("small", {readCopy:()=>[art?CampusLocale.t(art==="club"?"letters.desk":"letters.photographers"):n.nickname || CampusLocale.t("online.910887705"), date(n.changed_at), CampusLocale.t("online.1c4883995") + n.revision].join(" · ")}),
  );
  if(!art)reading.append(el("small", authored(n,"language")));
  if (n.fields.summary || n.fields.alternate_summary) reading.append(el("p", authored(n,"summary"), "lead"));
  if (n.category === "CHANGE") reading.append(change(n));
  const content = el("div", "", "body");
  CampusLocale.watch(content,()=>{
    const copy=art==="rain"?CampusLocale.t("letters.rain.body"):CampusLocale.notice(n,"body");
    const paragraphs = copy.split(/\n\s*\n/);
    content.replaceChildren(...paragraphs.map(para=>para.startsWith("## ") ? el("h3", para.slice(3)) : el("p", para)));
    const lang=n.fields.original_language;
    if (lang) content.lang = CampusLocale.locale(n.fields.alternate_body ? CampusLocale.state.lang : lang);
  });
  reading.append(content);
  if(n.fields.body?.length>1800){
    const toc=el("details","","wc-toc");
    toc.append(el("summary",CampusLocale.word("letters.toc")));
    for(const [i,part] of Array.from(content.children).entries()){
      if(part.tagName==="H3"||i%5===0)toc.append(button(part.textContent.slice(0,30),()=>content.children[i]?.scrollIntoView({block:"center"})));
    }
    reading.insertBefore(toc,content);
  }
  if (n.remind_until) reading.append(el("p", CampusLocale.t("online.9e17f949f") + date(n.remind_until)));
  if (n.expires_at) reading.append(el("p", CampusLocale.t("online.d9d9ce961") + date(n.expires_at)));
  const actions = row(), main=box("wc-actions");
  if (n.event_id) {
    const e = await api("events/" + n.event_id);
    if(art==="walk"){
      const whenAndWhere=()=>{
        const lead=day(e.starts_at)===shift(day(new Date().toISOString()),1)?CampusLocale.t("letters.soon")+" · ":"";
        const place=CampusLocale.t(e.gate_id==="door:library-east-1ujcrvu"?"letters.libraryGate":"letters.lake");
        return lead+date(e.starts_at)+" · "+place;
      };
      reading.insertBefore(el("p",{readCopy:whenAndWhere},"wc-lead"),content);
      if(e.revision>1)reading.insertBefore(link(CampusLocale.word("letters.change"),"notices/notice:event-"+e.id),content);
    }else if(!art)reading.append(el("h3", CampusLocale.word("online.74db69d46")), el("p", e.cancelled ? CampusLocale.t("online.1d176587f") : when(e)));
    const saving=saveEvent(ctx,e);
    actions.append(nav(CampusLocale.word("online.3a77077ca"), "event/" + e.id));
    if(art==="walk"&&!e.saved&&!e.cancelled){
      saving.replaceChildren();
      CampusLocale.bind(saving,"letters.add");
    }
    if(n.category==="CHANGE"&&e.gate_id&&!e.cancelled)main.append(link(CampusLocale.word("letters.gate"),"map/"+e.gate_id));
    if(!e.cancelled)(main.childElementCount?actions:main).append(saving);
    if (e.gate_id&&n.category!=="CHANGE") actions.append(nav(CampusLocale.word("online.822326ffe"), "map/" + e.gate_id));
    else if (e.place_id) actions.append(nav(CampusLocale.word("online.c329a318e"), "place/" + e.place_id));
  }
  const place = n.event_place || n.place_id;
  if (place) {
    const { atlas } = await import("./tools.js"),
      v = (await atlas())[place];
    if (!art&&v?.image){
      const image=photo(v.image,v.caption||v.title,"site-photo");
      image.onerror=()=>image.replaceWith(el("small",CampusLocale.word("letters.image")));
      reading.append(image);
    }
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
    main.append(
      contextLink(CampusLocale.word("letters.reply"), {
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
  if(!main.childElementCount)main.append(actions.firstChild);
  if(art==="club"&&place)main.prepend(link(CampusLocale.word("ui.action.showOnMap"),"map/"+place));
  const extra=el("details","","wc-extra");
  extra.append(el("summary",CampusLocale.word("letters.more")),actions);
  reading.append(main,extra);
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
        const entry=Array.from(board.letters.children).find(c=>c.dataset.notice===id);
        if(entry)entry.replaceWith(P.item(n,true,suffix,true));
        const count=await api("notices/unread-count");
        const counter=board.card.querySelector(".wc-counter");
        if(counter)CampusLocale.watch(counter,()=>counter.textContent=CampusLocale.t("letters.unread",{count}));
        manual.textContent = seen ? CampusLocale.t("online.fe32886b3") : CampusLocale.t("online.71ef3f727");
        ctx.badge();
      } finally {
        pending = false;
      }
    };
    const manual = button({readCopy:()=>CampusLocale.t(n.seen ? "online.fe32886b3" : "online.71ef3f727")}, () => mark(!n.seen));
    actions.append(manual);
    if(n.category==="CHANGE"&&!n.needs_ack&&!n.seen){
      const got=button(CampusLocale.word("letters.ok"),async()=>{await mark(true);got.remove();});
      main.append(got);
    }
    if (n.needs_ack && n.state === "PUBLISHED")
      main.prepend(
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
      const retry=()=>{if(!n.seen&&ctx.valid()&&content.isConnected){observer.disconnect();observer.observe(content);}};
      window.addEventListener("online",retry);
      ctx.dispose(() => {observer.disconnect();window.removeEventListener("online",retry);});
    }
  }
  const revisions = el("details");
  revisions.append(el("summary", CampusLocale.word("online.454f12ca0")));
  for (const h of n.history)
    revisions.append(
      el("p", {readCopy:()=>CampusLocale.t("online.9552fe3bd") + h.version + CampusLocale.t("online.86d768b2b") + h.nickname + " · " + date(h.created_at)}),
    );
  if (n.history.length) extra.append(revisions);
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
  await eventTools(e,body,side,ctx);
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
    row(saveEvent(ctx, e), e.members_only?"":toggle(ctx, "event:" + e.id, e.following, true)),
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
        (e.channel_id ? r.channel_id===e.channel_id&&(!e.members_only||!r.public_read) : threads.some((t) => t.room_id === r.id)),
    );
    body.append(
      contextLink(CampusLocale.word("online.ccf73a5f2"), { event: e.id, place: e.place_id, room: room?.id,channel:e.channel_id }),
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
