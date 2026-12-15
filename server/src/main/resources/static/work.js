import { me, el, link, row, input, cover, button, say, api, form, date } from "./ui.js";
function section(title, ...items) {
  const d = el("details", "", "sheet");
  d.append(el("summary", title), ...items);
  return d;
}
export function channelTools(c, refresh) {
  const send = async (d) => {
    await api("channels/" + c.id + "/manage", "POST", d);
    say(CampusLocale.t("online.a40624f19"));
    await refresh();
  };
  const settings = section(
    CampusLocale.t("online.ddc7af027"),
    form(
      CampusLocale.word("online.c55780456"),
      [
        [CampusLocale.t("online.d44e9b3d3"), "name", c.name],
        [CampusLocale.t("online.66a66f52a"), "intro", c.intro, "textarea"],
      ],
      CampusLocale.t("online.a3030bf8f"),
      (d) => send({ ...d, action: "edit" }),
    ),
  );
  settings.append(
    form(
      CampusLocale.word("online.399ee6934"),
      [
        [CampusLocale.t("online.d44e9b3d3"), "name"],
        [CampusLocale.t("online.9249ca6c2"), "order", 0, "number"],
      ],
      CampusLocale.t("online.3d49d9fcb"),
      (d) => send({ ...d, action: "group" }),
    ),
  );
  const r = form(
    CampusLocale.word("online.5d6f637da"),
    [
      [CampusLocale.t("online.399ee6934"), "group", c.rooms[0]?.shelf_id, "number"],
      [CampusLocale.t("online.d44e9b3d3"), "name"],
      [CampusLocale.t("online.9249ca6c2"), "order", 0, "number"],
    ],
    CampusLocale.t("online.87a68ca61"),
    (d) =>
      send({
        ...d,
        action: "room",
        public: d.public === "on",
        ownerOnly: d.ownerOnly === "on",
      }),
  );
  const kind = el("select");
  kind.name = "kind";
  for (const [v, t] of [
    ["CHAT", CampusLocale.t("online.e5a0235f1")],
    ["TOPIC", CampusLocale.t("online.caf1c34e9")],
    ["NOTICE", CampusLocale.t("online.72fb1f697")],
  ]) {
    const o = el("option", t);
    o.value = v;
    kind.append(o);
  }
  r.prepend(kind);
  kind.setAttribute("aria-label", CampusLocale.t("online.8b712b39d"));
  if (c.groups.length) r.elements.group.value = c.groups[0].id;
  input(r, CampusLocale.word("online.fc6e09ec8"), "public", "", "checkbox");
  input(r, CampusLocale.word("online.c4df55fda"), "ownerOnly", "", "checkbox");
  settings.append(r);
  const layout = section(CampusLocale.t("online.cf46c0a8a"));
  for (const group of c.groups) {
    layout.append(
      form(
        group.name,
        [
          [CampusLocale.t("online.d7e266bdc"), "name", group.name],
          [CampusLocale.t("online.9249ca6c2"), "order", group.ordering, "number"],
        ],
        CampusLocale.t("online.b1acb7236"),
        (d) => send({ ...d, action: "edit-group", group: group.id }),
      ),
    );
    for (const room of c.rooms.filter((room) => room.shelf_id === group.id)) {
      const edit = form(
        room.name,
        [
          [CampusLocale.t("online.812fc897a"), "name", room.name],
          [CampusLocale.t("online.9249ca6c2"), "order", room.ordering, "number"],
        ],
        CampusLocale.t("online.20c95dd8d"),
        (d) =>
          send({
            ...d,
            action: "edit-room",
            room: room.id,
            public: d.public === "on",
            ownerOnly: d.ownerOnly === "on",
            archived: d.archived === "on",
          }),
      );
      input(edit, CampusLocale.word("online.fc6e09ec8"), "public", "", "checkbox").checked = room.public_read;
      input(edit, CampusLocale.word("online.c4df55fda"), "ownerOnly", "", "checkbox").checked = room.owner_only;
      input(edit, CampusLocale.word("online.1bab2f9ff"), "archived", "", "checkbox").checked = room.archived;
      layout.append(edit);
    }
  }
  settings.append(layout);
  const members = form(
    CampusLocale.word("online.7eca696ec"),
    [
      [CampusLocale.t("online.311bb313f"), "account", "", "number"],
      [CampusLocale.t("online.2cd3e6acb"), "reason"],
      [CampusLocale.t("online.332f83f5d"), "minutes", 60, "number"],
    ],
    CampusLocale.t("online.32c8d373a"),
    (d) => confirm(CampusLocale.t("online.244e176cd")) && send(d),
  );
  const act = el("select");
  act.name = "action";
  for (const [v, t] of [
    ["invite", CampusLocale.t("online.01da0ccbe")],
    ["transfer", CampusLocale.t("online.f91144c9e")],
    ["mute", CampusLocale.t("online.f5b63cab0")],
    ["remove", CampusLocale.t("online.d7e57c297")],
  ]) {
    const o = el("option", t);
    o.value = v;
    act.append(o);
  }
  members.prepend(act);
  act.setAttribute("aria-label", CampusLocale.t("online.7fe772901"));
  const roster = section(CampusLocale.t("online.367c7ecc6"));
  for (const person of c.members)
    roster.append(
      row(
        el("span", person.nickname + " " + (person.removed ? CampusLocale.t("online.2632642f8") : "")),
        button(CampusLocale.word("online.84a20d18b"), () => {
          const select = members.elements.account;
          if (!Array.from(select.options).some((o) => o.value == person.id))
            select.add(new Option(person.nickname, person.id));
          select.value = person.id;
          members.elements.account.focus();
        }),
      ),
    );
  settings.append(roster);
  settings.append(
    members,
    button(
      CampusLocale.word("online.0aab905e4"),
      () => confirm(CampusLocale.t("online.f47a81add")) && send({ action: "archive" }),
    ),
  );
  return settings;
}
export async function workbench(view, refresh, target) {
  view.append(cover(CampusLocale.word("online.5b2580e61"), CampusLocale.t("online.9f96b8d81") + me.profile.nickname));
  if (me.role === "DEVELOPER") {
    view.append(button(CampusLocale.word("door.edit"),async()=>{
      const {openReview}=await import("./review.js");
      await openReview();
    },"action primary"));
    view.append(button(CampusLocale.word("talk.preview"),async()=>{
      const [feed,places]=await Promise.all([api("hosts"),api("landmarks")]);
      const box=section(CampusLocale.t("talk.notice"));box.open=true;
      if(!feed.events.length)box.append(el("p",CampusLocale.t("talk.empty")));
      for(const e of feed.events){
        const pick=el("select");pick.append(new Option("—",""));
        for(const t of Object.values(places))if(t.kind==="CLUB")pick.append(new Option(t.title,t.id));
        pick.value=e.club_id||"";
        const change=async consent=>{
          if(!pick.value)return;
          await api("hosts","PUT",{club:pick.value,event:e.id,revision:e.revision,consent});
          await refresh();
        };
        box.append(el("p",e.title+" · "+(e.gate_id||"—")),pick,button(CampusLocale.word("talk.allow"),()=>change(true)),button(CampusLocale.word("talk.withdraw"),()=>change(false)));
      }
      view.append(box);
    }));
    const create = form(
      CampusLocale.word("online.d33995ad6"),
      [
        [CampusLocale.t("online.d44e9b3d3"), "name"],
        [CampusLocale.t("online.8131eafd0"), "intro", "", "textarea"],
        [CampusLocale.t("online.ae2c0d7c2"), "owner", me.id, "number"],
      ],
      CampusLocale.t("online.cde2cd071"),
      async (d) => {
        const c = await api("channels", "POST", {
          ...d,
          public: d.public === "on",
        });
        location.hash = "channel/" + c.id;
      },
    );
    input(create, CampusLocale.word("online.fc6e09ec8"), "public", "", "checkbox").checked = true;
    view.append(section(CampusLocale.t("online.d33995ad6"), create));
    view.append(
      section(
        CampusLocale.t("online.cc95b4a5a"),
        form(
          "",
          [
            [CampusLocale.t("online.9d16dadf5"), "target"],
            [CampusLocale.t("online.5d6f637da"), "room", "", "number"],
            [CampusLocale.t("online.c5f23ba56"), "entry", "", "number"],
          ],
          CampusLocale.t("online.3dd97f4d2"),
          async (d) => {
            await api("bindings/" + encodeURIComponent(d.target), "PUT", {
              room: Number(d.room),
              entry: d.entry ? Number(d.entry) : null,
            });
            say(CampusLocale.t("online.79387dbcd"));
          },
        ),
      ),
    );
    view.append(
      section(
        CampusLocale.t("online.30598e584"),
        form(
          "",
          [
            [CampusLocale.t("online.311bb313f"), "account", "", "number"],
            [CampusLocale.t("online.8d7aff5a5"), "object"],
            [CampusLocale.t("online.e69541558"), "fields"],
          ],
          CampusLocale.t("online.932a82e81"),
          async (d) => {
            await api("official/grants", "PUT", {
              ...d,
              fields: d.fields
                .split(",")
                .map((x) => x.trim())
                .filter(Boolean),
            });
            say(CampusLocale.t("online.3f7efe7a8"));
          },
        ),
      ),
    );
  }
  const items = await api("official?edit=true");
  if (!items.length) {
    view.append(el("p", CampusLocale.word("online.e754f1338")));
    return;
  }
  const picker = el("select");
  picker.setAttribute("aria-label", CampusLocale.t("online.c8eb42459"));
  for (const o of items) {
    const option = el(
      "option",
      (o.fields.name || o.fields.title || o.fields.text?.slice(0, 30) || CampusLocale.t("online.e46f0efef")) +
        " · " +
        o.category,
    );
    option.value = o.id;
    picker.append(option);
  }
  if (items.some((o) => o.id === target)) picker.value = target;
  const editor = el("div");
  view.append(el("h2", CampusLocale.word("online.9079e2e0e")), picker, editor);
  const labels = {
    name: CampusLocale.t("online.4587cc06a"),
    title: CampusLocale.t("online.c3405f8c7"),
    body: CampusLocale.t("online.d661c3d96"),
    state: CampusLocale.t("online.e26118846"),
    text: CampusLocale.t("online.62f7ea601"),
    link: CampusLocale.t("online.a5d4c3f55"),
    x: CampusLocale.t("online.0ae25a68d"),
    y: CampusLocale.t("online.2c6a42400"),
    summary: CampusLocale.t("online.21c04b2ee"),
    description: CampusLocale.t("online.66a66f52a"),
    zh: CampusLocale.t("online.72726d881"),
    en: "English",
  };
  async function select() {
    const item = items.find((x) => x.id === picker.value);
    const f = form(
      CampusLocale.t("online.4e4a8768b") + item.revision,
      Object.entries(item.fields).map(([k, v]) => [
        labels[k] || k,
        k,
        v,
        ["body", "description", "text", "summary"].includes(k) ? "textarea" : "text",
      ]),
      CampusLocale.t("online.223392f4c"),
      async (d) => {
        const patch = Object.fromEntries(
          Object.entries(d).filter(([k, v]) => v !== item.fields[k]),
        );
        if (!Object.keys(patch).length) {
          say(CampusLocale.t("online.af5d747ce"));
          return;
        }
        const dialog = el("dialog");
        dialog.append(
          cover(
            d.name || d.title || CampusLocale.t("online.e46f0efef"),
            d.text || d.summary || d.body || "",
            item.category === "club" ? "club" : "",
          ),
          el("h3", CampusLocale.word("online.3dc1de1e8")),
        );
        for (const [k, v] of Object.entries(patch))
          dialog.append(el("p", (labels[k] || k) + "：" + item.fields[k] + " → " + v));
        dialog.append(
          row(
            button(CampusLocale.word("online.dc8db8dd4"), () => dialog.close()),
            button(
              item.category === "notice" ? CampusLocale.t("online.b2662f3fd") : CampusLocale.t("online.5c4629988"),
              async () => {
                await api("official/batch", "POST", [
                  { id: item.id, version: item.revision, patch },
                ]);
                dialog.close();
                say(CampusLocale.t("online.c424ab65a"));
                await refresh();
              },
              "primary",
            ),
          ),
        );
        dialog.onclose = () => dialog.remove();
        document.body.append(dialog);
        dialog.showModal();
      },
    );
    editor.replaceChildren(f);
    if (item.id.startsWith("club:")) f.prepend(el("p",CampusLocale.t("talk.preview")));
    if (/^(npc:|cat-)/.test(item.id)) {
      const {portrait}=await import("./journal/portrait.js");
      await portrait(f,item.id,item.fields.name || item.id);
    }
    if (me.role === "DEVELOPER") {
      const history = await api("official/" + encodeURIComponent(item.id) + "/history");
      if (picker.value !== item.id) return;
      for (const h of history)
        editor.append(
          row(
            el("small", CampusLocale.t("online.1c4883995") + h.version + " · " + date(h.created_at)),
            button(CampusLocale.word("online.da149b5d0"), async () => {
              await api("official/" + encodeURIComponent(item.id) + "/restore", "POST", {
                beforeVersion: h.version,
                version: item.revision,
              });
              await refresh();
            }),
          ),
        );
    }
  }
  picker.onchange = () => select().catch((e) => say(e.message));
  await select();
}
