import {L,life,dock,club} from "./life.js";
import { me, el, link, input, button, api, say, cover } from "../ui.js";
import {
  nav,
  box,
  atlas,
  photo,
  picker,
  eventChoices,
  people,
  title,
  threadLine,
  urlParams,
  hydrate,
} from "./tools.js";

export async function route(view, ctx) {
  const { type, id } = ctx;
  if(["services","study","agenda","organize","reports","following"].includes(type)){
    await life(view,ctx);return true;
  }
  if(["today","events","channels","desk","settings","search","profile"].includes(type))view.append(dock());
  if(type==="place"&&id?.startsWith("resource:"))view.append(nav(L("guide"),"services/"+id));
  if(type==="place"&&id?.startsWith("club:"))await club(view,ctx);
  const active =
    {
      event: "events",
      "event-edit": "events",
      "notice-edit": "notices",
      room: "channels",
      entry: "channels",
      channel: "channels",
      ask: "channels",
      place: "map",
    }[type] || type;
  if (["events","notices","channels","map","profile","saved","desk"].includes(active)) view.dataset.leaf=active;
  else delete view.dataset.leaf;
  for (const a of document.querySelectorAll("nav a")) {
    if (a.hash === "#" + active) a.setAttribute("aria-current", "page");
    else a.removeAttribute("aria-current");
  }
  if (
    ["inbox", "saved", "settings", "desk", "notice-edit", "event-edit"].includes(type) &&
    !me.id
  ) {
    view.append(
      cover(CampusLocale.word("online.cdfd0860e"), CampusLocale.t("online.980c9db96")),
      button(CampusLocale.word("online.1e2df9c30"), () => ctx.login()),
      nav(CampusLocale.word("online.646b61a78"), "today"),
    );
    return true;
  }
  if (["today", "events", "event", "notices"].includes(type)) {
    const feeds = await import("./feed.js");
    await feeds[
      { today: "today", events: "calendar", event: "eventDetail", notices: "notifications" }[
        type
      ]
    ](view, ctx);
    if (type === "events") await ctx.archiveCalendar(view);
  } else if (["map", "search", "place", "ask"].includes(type))
    await (await import("./campus.js"))[type](view, ctx);
  else if (["public", "profile", "inbox", "saved"].includes(type))
    await (await import("./account.js"))[type === "public" ? "profile" : type](view, ctx);
  else if (["notice-edit", "event-edit", "desk"].includes(type))
    await (await import("./desk.js"))[type === "desk" ? "desk" : "editor"](view, ctx);
  else if (type === "help")
    view.append(
      cover(CampusLocale.word("online.df01e14de"), CampusLocale.t("online.64b336ae6")),
      el("h2", CampusLocale.word("online.8aa0c5132")),
      el(
        "p",
        CampusLocale.t("online.d6bcba74a"),
      ),
      el("h2", CampusLocale.word("online.a41a3bfa3")),
      el(
        "p",
        CampusLocale.t("online.94807c654"),
      ),
      el("h2", CampusLocale.word("online.ea6ae9188")),
      el(
        "p",
        CampusLocale.t("online.c590d6498"),
      ),
      nav(CampusLocale.word("online.803fec1ce"), "map"),
    );
  else return false;
  return true;
}

export async function setupComposer(f, r, value, context) {
  const labels = box("context"),
    preview = el("details", "", "compose-preview"),
    result = box("body");
  preview.append(el("summary", CampusLocale.word("online.ae1d1be03")), result);
  f.querySelector(".draft").before(labels, preview);
  if (r.kind === "TOPIC" && f.elements.question) {
    const data = await atlas();
    const v = picker(
      labels,
      CampusLocale.t("online.77d90f5fa"),
      "place",
      Object.values(data).filter((i) => !i.aliasFor || i.id === (value.place ?? context.place)),
      value.place ?? context.place,
    );
    const event = value.event ?? context.event;
    const choices = picker(labels, CampusLocale.t("online.9e9bead81"), "event", eventChoices(event), event);
    await choices.ready;
    const similar = box("similar");
    labels.append(similar);
    let seq = 0;
    async function refresh() {
      const ticket = ++seq,
        q = f.elements.title.value.trim();
      similar.replaceChildren();
      if (!q && !v.value && !choices.value) return;
      const rows = await api(
        "discussions?" + urlParams({ filter:"guide",place:choices.value?null:v.value,event:choices.value,q:!v.value&&!choices.value?q.slice(0,120):"" }),
      );
      if (ticket !== seq) return;
      if (rows.length) similar.append(el("small", CampusLocale.word("online.5407d6e14")));
      rows.slice(0, 3).forEach((t) => {threadLine(similar,t);similar.append(el("small",L(t.source_kind)+" · "+t.checked_at.slice(0,10)+" → "+t.due_at.slice(0,10)));});
    }
    f.elements.title.addEventListener("change", () => refresh().catch((e) => say(e.message)));
    choices.addEventListener("change", () => refresh().catch((e) => say(e.message)));
    v.addEventListener("change", () => refresh().catch((e) => say(e.message)));
    if (context.n && value.notice !== "") {
      const n = context.n;
      const label = box("linked", link(CampusLocale.t("online.1781926c1") + n.fields.title, "notices/" + n.id));
      const field = el("input");
      field.type = "hidden";
      field.name = "notice";
      field.value = n.id;
      label.append(
        button(CampusLocale.word("online.2d32ab1cd"), () => {
          field.value = "";
          label.remove();
          field.dispatchEvent(new Event("input", { bubbles: true }));
        }),
      );
      labels.prepend(label, field);
    }
    await refresh();
  }
  if (r.joined && r.kind === "TOPIC")
    picker(labels, CampusLocale.t("online.ef2f58033"), "mention", people(r.channel_id), value.mention);
  const draw = () =>
    (result.textContent = [f.elements.title?.value, f.elements.body.value]
      .filter(Boolean)
      .join("\n\n"));
  preview.ontoggle = draw;
  f.addEventListener("input", draw);
}
export async function guide(view, e, r, ctx) {
  if (e.notice_id) {
    try {
      const n = await api("notices/" + e.notice_id);
      view.append(nav(CampusLocale.t("online.f5e31491e") + n.fields.title, "notices/" + n.id));
    } catch {
      view.append(el("small", CampusLocale.word("online.894b5f1d7")));
    }
  }
  if (e.place_id||e.event_id) {
    const v = (await atlas())[e.place_id];
    if (v?.image) view.prepend(photo(v.image, v.caption || v.title, "site-photo", true));
    if (v) view.append(nav(title(v), "place/" + e.place_id));
    if (e.accepted_id && r.govern && !r.archived)
      for (const remove of [false, true])
        view.append(
          button(remove ? CampusLocale.t("online.12eae7616") : CampusLocale.t("online.4f995dbbf"), async () => {
            const reason = prompt(
              CampusLocale.t("online.0898e4d9f"),
            );
            if (!reason) return;
            const sourceKind=remove?"PEER":prompt("PEER · "+L("PEER")+" / ORGANIZER · "+L("ORGANIZER")+" / SCHOOL · "+L("SCHOOL"),e.event_id?"ORGANIZER":"PEER");
            if(!sourceKind)return;
            const source=sourceKind==="SCHOOL"?prompt("https://"):"";
            await api("guide/" + e.id, "PUT", { answer: e.accepted_id, reason, remove,sourceKind,source });
            say(remove ? CampusLocale.t("online.a40ff7833") : CampusLocale.t("online.ff9cd0ec9"));
          }),
        );
  }
}
