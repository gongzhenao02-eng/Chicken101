import {editEvent,eventFields,L} from "./life.js";
import { me, el, row, button, api, date, say, input, link } from "../ui.js";
import {
  nav,
  box,
  pill,
  local,
  stamp,
  atlas,
  title,
  picker,
  eventChoices,
  options,
  preserve,
  drafts,
  line,
  threadLine,
  more,
  urlParams,
} from "./tools.js";

const stages = {
  DRAFT: CampusLocale.word("online.2a2fd29bd"),
  SCHEDULED: CampusLocale.word("online.fc1ab8910"),
  PUBLISHED: CampusLocale.word("online.d334724d6"),
  ARCHIVED: CampusLocale.word("online.82395d423"),
  WITHDRAWN: CampusLocale.word("online.0462a8aa7"),
};
const dev = () => me.role === "DEVELOPER";
const publisher = () => dev() || me.profile?.organizes;
function details(parent, label) {
  const d = el("details", "", "sheet");
  d.append(el("summary", label));
  parent.append(d);
  return d;
}
export async function desk(view, ctx) {
  if (!me.id || document.querySelector("#work").hidden) throw Error(CampusLocale.t("online.fe80057c6"));
  const tools = row();
  if (publisher())
    tools.append(nav(CampusLocale.word("online.1cd95c586"), "notice-edit", "action primary"), nav(CampusLocale.word("online.2077b54e1"), "event-edit"));
  if (["ADMIN", "DEVELOPER"].includes(me.role)) tools.append(nav(CampusLocale.word("online.bfe79d996"), "work"));
  view.append(box("section-title", el("h1", CampusLocale.word("online.f9e02d3c1")), tools));
  const [notes, events, queue, questions, channels] = await Promise.all([
    api("desk/notices?" + urlParams({ offset: ctx.params.offset })),
    api("events?manage=true"),
    api("desk/review"),
    api("discussions?filter=open"),
    api("channels"),
  ]);
  const left = box("reading", el("h2", CampusLocale.word("online.4df71f2d6"))),
    right = box("schedule", el("h2", CampusLocale.word("online.999a459c3")));
  view.append(box("split", left, right));
  for (const n of notes) {
    const sub = [n.channel_name || CampusLocale.t("online.910887705"), stages[n.state], date(n.starts_at)].join(" · ");
    if (n.state === "WITHDRAWN") left.append(el("p", CampusLocale.t("online.68e21cc15") + date(n.changed_at)));
    else {
      line(left, n.fields.title, "notice-edit/" + n.id, sub);
      if (
        n.expires_at &&
        n.state === "PUBLISHED" &&
        Date.parse(n.expires_at) - Date.parse(ctx.now) < 604800000
      )
        line(right, n.fields.title, "notice-edit/" + n.id, CampusLocale.t("online.f3169d9e3") + date(n.expires_at));
    }
  }
  if (!notes.length) left.append(el("p", CampusLocale.word("online.ead0152f1")));
  more(left, "desk", ctx.params, notes.length, 40);
  left.append(el("h2", CampusLocale.word("online.a112e391c")));
  for (const e of events)
    line(
      left,
      e.title,
      "event-edit/" + e.id,
      [e.place, e.gate, date(e.starts_at)].join(" · "),
      "",
      e.cancelled ? CampusLocale.t("online.a37778f17") : "",
    );
  for (const c of channels.filter((c) => c.owner_id === me.id && !c.archived))
    right.append(nav(CampusLocale.t("online.74ebfb649") + c.name, "channel/" + c.id, "tab"));
  right.append(nav(CampusLocale.word("online.d93484bbb"), "settings", "tab"));
  for (const issue of queue.links || []) {
    const v = (await atlas())[issue.target];
    if (!v) continue;
    right.append(
      row(
        link(v.title, "place/" + issue.target),
        el("small", issue.reason),
        button(CampusLocale.word("online.4de29b43e"), async () => {
          const reason = prompt(CampusLocale.t("online.b3af889e9"));
          if (reason) {
            await api("feedback", "PUT", { ...issue, reason, resolve: true });
            await ctx.render();
          }
        }),
      ),
    );
  }
  const locations = details(right, CampusLocale.t("online.10ae5d0b5") + queue.locations.length);
  for (const e of queue.locations)
    line(locations, e.title, "event-edit/" + e.id, e.place + " · " + e.gate);
  const todo = details(right, CampusLocale.t("online.ed16bd1db"));
  for (const q of questions.filter(
    (q) => dev() || channels.some((c) => c.owner_id === me.id && q.channel_id === c.id),
  ))
    threadLine(todo, q);
  const audit = details(right, CampusLocale.t("online.b2db0d03b"));
  for (const a of queue.audit)
    audit.append(
      el("p", a.nickname + " · " + a.action + " · " + date(a.occurred_at) + "\n" + a.reason),
    );
}
export async function editor(view, ctx) {
  const event = ctx.type === "event-edit",
    id = ctx.id,
    copy = ctx.params.copy;
  if (!me.id || (!publisher() && !(event && id && me.profile.has_events)))
    throw Error(CampusLocale.t("online.d81753fb3"));
  const apiPath = event ? "events" : "desk/notices",
    load = () => api(apiPath + "/" + (id || copy));
  let record = id || copy ? await load() : {},
    revision = id ? record.revision : 0;
  if (event && id && !dev() && record.creator_id !== me.id) throw Error(CampusLocale.t("online.5a66af241"));
  const items = await atlas(),
    all = Object.values(items),
    places = all.filter((v) => v.kind === "PLACE"),
    channels = (await api("channels")).filter(
      (c) => !c.archived && (c.owner_id === me.id || dev()),
    );
  const f = el("form", "", "sheet editor"),
    preview = box("schedule preview"),
    split = box("split editing", f, preview);
  const heading = event ? (id ? CampusLocale.t("online.b71dd8b95") : CampusLocale.t("online.edb763d96")) : id ? CampusLocale.t("online.83163278a") : CampusLocale.t("online.1cd95c586");
  const mobile = button(
    CampusLocale.word("online.1a113ed40"),
    () => {
      split.classList.toggle("show-preview");
      mobile.textContent = split.classList.contains("show-preview")
        ? CampusLocale.t("online.fd4b9e3b6")
        : CampusLocale.t("online.1a113ed40");
    },
    "mobile-toggle",
  );
  view.append(link(CampusLocale.word("online.ce2f8c926"), "desk"), box("section-title", el("h1", heading), mobile), split);
  f.append(el("h2", CampusLocale.word("online.15491a4fd")));
  const text = event ? record : record.fields || {};
  const add = (label, key, value = "", type = "text", required = false) => {
    const i = input(f, label, key, value ?? "", type);
    i.required = required;
    if (type === "datetime-local") i.step = 60;
    return i;
  };
  let source, place, gate, related;
  if (event) {
    f.append(
      el(
        "p",
        CampusLocale.t("online.9adad0d8d"),
      ),
    );
    add(CampusLocale.word("online.260eb9982"), "organizer", record.organizer || me.profile.nickname, "text", true);
  } else {
    source = options(
      f,
      CampusLocale.t("online.9b145e972"),
      "channel_id",
      [
        ...(dev() ? [["", CampusLocale.t("online.59cf43d73")]] : []),
        ...channels.map((c) => [c.id, c.name + CampusLocale.t("online.0e83c9fdd")]),
      ],
      record.channel_id ?? channels.find((c) => !dev())?.id ?? "",
    );
    if (id) source.disabled = true;
    related = picker(f, CampusLocale.t("online.475ff04ca"), "event_id", eventChoices(record.event_id), record.event_id);
    await related.ready;
  }
  place = picker(f, CampusLocale.t("online.253ac66fb"), "place_id", places, record.place_id);
  if (event) {
    gate = picker(
      f,
      CampusLocale.t("online.1a7930272"),
      "gate_id",
      (items[record.place_id]?.doors || []).map((k) => items[k]).filter(Boolean),
      record.gate_id,
    );
    const location = add(CampusLocale.word("online.1a5fb8ec3"), "place", record.place, "text", true);
    const entrance = add(CampusLocale.word("online.00669dcf6"), "gate", record.gate, "text", false);
    place.addEventListener("change", () => {
      const v = items[place.value];
      location.value = v?.cn || v?.title || "";
      entrance.value = "";
      gate.refill((v?.doors || []).map((k) => items[k]).filter(Boolean));
    });
    gate.addEventListener("change", () => (entrance.value = items[gate.value]?.title || ""));
    location.oninput = () => {
      place.value = "";
      place.update();
      gate.refill([]);
    };
    entrance.oninput = () => {
      gate.value = "";
      gate.update();
    };
  }
  f.append(el("h2", event ? CampusLocale.t("online.91afbd43f") : CampusLocale.t("online.26de66a59")));
  const name = add(CampusLocale.word("online.c3405f8c7"), "title", text.title, "text", true);
  name.maxLength = 120;
  name.readOnly = !!(event && id);
  if (event) {
    add(CampusLocale.word("online.a65d67acf"), "starts_at", local(record.starts_at), "datetime-local", true);
    add(CampusLocale.word("online.f50276449"), "ends_at", local(record.ends_at), "datetime-local");
    add(CampusLocale.word("online.620f1001f"), "deadline", local(record.deadline), "datetime-local");
    add(CampusLocale.word("online.6a21df238"), "participation", text.participation, "textarea", true);
    add(CampusLocale.word("online.e355393d6"), "signup_url", record.signup_url, "url");
    if (id) {
      add(CampusLocale.word("online.7503d273a"), "cancelled", record.cancelled, "checkbox");
      add(CampusLocale.word("online.e1a5e211e"), "reason", "", "textarea", true);
    }
  } else {
    add(CampusLocale.word("online.6746d4671"), "summary", text.summary, "textarea");
    add(CampusLocale.word("online.99dc3230f"), "body", text.body, "textarea");
    options(f, CampusLocale.word("notice.language"), "original_language", [
      ["", CampusLocale.word("notice.unspecified")], ["zh", CampusLocale.word("notice.chinese")],
      ["en", CampusLocale.word("notice.english")],
    ], text.original_language || "");
    for (const key of ["title","summary","body"])
      add(CampusLocale.word("notice.other." + key), "alternate_" + key, text["alternate_" + key], key === "title" ? "text" : "textarea");
    add(CampusLocale.word("online.19f328333"), "url", text.url, "url");
    add(
      CampusLocale.t("online.0567f8bd9"),
      "starts_at",
      copy ? "" : local(record.starts_at),
      "datetime-local",
    );
    add(CampusLocale.word("online.2b526c352"), "remind_until", copy ? "" : local(record.remind_until), "datetime-local");
    add(CampusLocale.word("online.78e5d5fc9"), "expires_at", copy ? "" : local(record.expires_at), "datetime-local");
    add(CampusLocale.word("online.c78a978a4"), "pin_until", copy ? "" : local(record.pin_until), "datetime-local");
    add(CampusLocale.word("online.95e062099"), "important", record.important, "checkbox");
    add(CampusLocale.word("online.56f015512"), "needs_ack", record.needs_ack, "checkbox");
    if (id) add(CampusLocale.word("online.18cc1ed4d"), "cosmetic", false, "checkbox");
  }
  if(event)await editEvent(f,add,channels,record,ctx);
  const draft = preserve(f, ctx.current);
  if (draft.value.base != null) revision = draft.value.base;
  draft.value.base = revision;
  if (id && source) source.value = record.channel_id ?? "";
  if (gate && draft.value.touched)
    gate.refill(
      (items[place.value]?.doors || []).map((k) => items[k]).filter(Boolean),
      draft.value.gate_id,
    );
  const conflict = box("conflict");
  f.append(conflict);
  function values() {
    const d = Object.fromEntries(new FormData(f));
    for (const i of f.elements) if (i.type === "checkbox") d[i.name] = i.checked;
    if (!event) {
      d.channel_id = source.value ? Number(source.value) : null;
      d.event_id = related.value ? Number(related.value) : null;
    }
    for (const i of f.elements) if (i.type === "datetime-local") d[i.name] = stamp(i.value);
    return d;
  }
  function draw() {
    const d = values();
    preview.replaceChildren(
      el("h2", CampusLocale.word("online.dfe68d4d4")),
      pill(event ? CampusLocale.t("online.475ff04ca") : source.selectedOptions[0]?.textContent || CampusLocale.t("online.01a6d9132")),
      el("h2", d.title || CampusLocale.t("online.ff2dbd9fc"), "headline"),
      el("p", d.starts_at ? date(d.starts_at) : event ? CampusLocale.t("online.63ec276c6") : CampusLocale.t("online.d0e5de3e9")),
    );
    if (id && event)
      preview.append(
        el("small", CampusLocale.word("online.acc4d9751")),
        el("del", date(record.starts_at) + " · " + record.place + " · " + record.gate),
      );
    if (event)
      preview.append(
        el(
          "p",
          d.cancelled ? CampusLocale.t("online.1d176587f") : [d.place, d.gate].filter(Boolean).join(" · "),
          "lead",
        ),
        el("p", d.reason || ""),
        el("p", d.participation),
        el("small", CampusLocale.word("online.190001910")),
      );
    else
      preview.append(
        el("p", d.summary, "lead"),
        el("p", d.body, "body"),
        el(
          "p",
          related.value ? related.selectedOptions[0]?.textContent : title(items[d.place_id]),
        ),
        el("small", d.remind_until ? CampusLocale.t("online.cc1ea1397") + date(d.remind_until) : CampusLocale.t("online.5d802a5f5")),
      );
  }
  f.addEventListener("input", draw);
  f.addEventListener("change", draw);
  draw();
  let pending = false;
  async function compare() {
    const newer = await load();
    conflict.replaceChildren(
      el("h3", CampusLocale.word("online.c7ed31697")),
      el("p", CampusLocale.t("online.e40b96e3e") + newer.revision),
      el(
        "p",
        event
          ? [
              date(newer.starts_at),
              newer.place,
              newer.gate,
              newer.participation,
              newer.cancelled ? CampusLocale.t("online.a37778f17") : "",
            ].join(" · ")
          : [newer.fields.title, newer.fields.summary, newer.fields.body].join("\n"),
      ),
      button(CampusLocale.word("online.5d68d6b4d"), () => {
        record = newer;
        revision = newer.revision;
        draft.value.base = revision;
        draft.store();
        conflict.replaceChildren();
        draw();
      }),
    );
    conflict.scrollIntoView({ block: "nearest" });
  }
  if (id && record.revision !== revision) await compare();
  async function submit(stage) {
    if (pending) return;
    if (!["WITHDRAWN", "ARCHIVED"].includes(stage) && !f.reportValidity()) return;
    if (
      stage !== "DRAFT" &&
      !confirm(
        stage === "WITHDRAWN"
          ? CampusLocale.t("online.216157d59")
          : stage === "ARCHIVED"
            ? CampusLocale.t("online.82cb38c1a")
            : event
              ? CampusLocale.t("online.57fab4718")
              : CampusLocale.t("online.3974a331f"),
      )
    )
      return;
    pending = true;
    draft.store();
    draft.status.textContent = CampusLocale.t("online.6bdb44350");
    try {
      const result = await api(
        apiPath + (event && id ? "/" + id : ""),
        event && id ? "PUT" : "POST",
        { ...(event?await eventFields(f,values()):values()), id, revision, stage, clientId: draft.value.clientId },
      );
      drafts.delete(draft.key);
      location.hash = event
        ? "event/" + result.id
        : result.state === "PUBLISHED"
          ? "notices/" + result.id
          : "desk";
    } catch (err) {
      draft.status.textContent = CampusLocale.t("online.c8a8392d4") + err.message + CampusLocale.t("online.e0eb37575");
      if (id && err.status === 409) await compare();
    } finally {
      pending = false;
    }
  }
  f.onsubmit = (e) => {
    e.preventDefault();
    submit("PUBLISHED").catch((e) => say(e.message));
  };
  const controls = row();
  if (!event && (!id || record.state === "DRAFT"))
    controls.append(button(CampusLocale.word("online.5329e3f0e"), () => submit("DRAFT")));
  controls.append(
    el("button", event ? (id ? CampusLocale.t("online.b5258814d") : CampusLocale.t("online.d9463fc6e")) : CampusLocale.t("online.3d9053691"), "primary"),
  );
  if (id && !event) {
    controls.append(nav(CampusLocale.word("online.0efd453d1"), "notice-edit?copy=" + id));
    if (record.state === "PUBLISHED") controls.append(button(CampusLocale.word("online.5292ab1a3"), () => submit("ARCHIVED")));
    controls.append(button(CampusLocale.word("online.6b5819895"), () => submit("WITHDRAWN"), "danger"));
  }
  f.append(controls);
}
