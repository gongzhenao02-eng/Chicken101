import { me, el, link, row, input, cover, button, say, api, form, date } from "./ui.js";
function section(title, ...items) {
  const d = el("details", "", "sheet");
  d.append(el("summary", title), ...items);
  return d;
}
export function channelTools(c, refresh) {
  const send = async (d) => {
    await api("channels/" + c.id + "/manage", "POST", d);
    say("频道已更新");
    await refresh();
  };
  const settings = section(
    "频道治理",
    form(
      "频道介绍",
      [
        ["名称", "name", c.name],
        ["介绍", "intro", c.intro, "textarea"],
      ],
      "保存",
      (d) => send({ ...d, action: "edit" }),
    ),
  );
  settings.append(
    form(
      "分组",
      [
        ["名称", "name"],
        ["顺序", "order", 0, "number"],
      ],
      "新建分组",
      (d) => send({ ...d, action: "group" }),
    ),
  );
  const r = form(
    "分区",
    [
      ["分组", "group", c.rooms[0]?.shelf_id, "number"],
      ["名称", "name"],
      ["顺序", "order", 0, "number"],
    ],
    "创建分区",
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
    ["CHAT", "实时文字"],
    ["TOPIC", "图文话题"],
    ["NOTICE", "频道公告"],
  ]) {
    const o = el("option", t);
    o.value = v;
    kind.append(o);
  }
  r.prepend(kind);
  kind.setAttribute("aria-label", "分区类型");
  if (c.groups.length) r.elements.group.value = c.groups[0].id;
  input(r, "公开可读", "public", "", "checkbox");
  input(r, "仅频道主可发", "ownerOnly", "", "checkbox");
  settings.append(r);
  const layout = section("现有分组和分区");
  for (const group of c.groups) {
    layout.append(
      form(
        group.name,
        [
          ["分组名称", "name", group.name],
          ["顺序", "order", group.ordering, "number"],
        ],
        "保存分组",
        (d) => send({ ...d, action: "edit-group", group: group.id }),
      ),
    );
    for (const room of c.rooms.filter((room) => room.shelf_id === group.id)) {
      const edit = form(
        room.name,
        [
          ["分区名称", "name", room.name],
          ["顺序", "order", room.ordering, "number"],
        ],
        "保存分区",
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
      input(edit, "公开可读", "public", "", "checkbox").checked = room.public_read;
      input(edit, "仅频道主可发", "ownerOnly", "", "checkbox").checked = room.owner_only;
      input(edit, "归档分区", "archived", "", "checkbox").checked = room.archived;
      layout.append(edit);
    }
  }
  settings.append(layout);
  const members = form(
    "成员管理",
    [
      ["账号", "account", "", "number"],
      ["治理原因", "reason"],
      ["禁言分钟", "minutes", 60, "number"],
    ],
    "执行",
    (d) => confirm("确认对所选成员执行管理操作？") && send(d),
  );
  const act = el("select");
  act.name = "action";
  for (const [v, t] of [
    ["invite", "邀请或恢复成员"],
    ["transfer", "移交频道主"],
    ["mute", "限时禁言"],
    ["remove", "移除成员"],
  ]) {
    const o = el("option", t);
    o.value = v;
    act.append(o);
  }
  members.prepend(act);
  act.setAttribute("aria-label", "成员管理操作");
  const roster = section("选择现有成员");
  for (const person of c.members)
    roster.append(
      row(
        el("span", person.nickname + " " + (person.removed ? " · 已移除" : "")),
        button("选择此成员", () => {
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
      "归档此频道",
      () => confirm("归档后仅能阅读历史。继续？") && send({ action: "archive" }),
    ),
  );
  return settings;
}
export async function workbench(view, refresh, target) {
  view.append(cover("校园工作台", "当前在线身份 · " + me.profile.nickname));
  if (me.role === "DEVELOPER") {
    const create = form(
      "创建频道",
      [
        ["名称", "name"],
        ["简介", "intro", "", "textarea"],
        ["频道主账号", "owner", me.id, "number"],
      ],
      "创建",
      async (d) => {
        const c = await api("channels", "POST", {
          ...d,
          public: d.public === "on",
        });
        location.hash = "channel/" + c.id;
      },
    );
    input(create, "公开可读", "public", "", "checkbox").checked = true;
    view.append(section("创建频道", create));
    view.append(
      section(
        "校园入口绑定",
        form(
          "",
          [
            ["地点、星球或社团", "target"],
            ["分区", "room", "", "number"],
            ["主题帖", "entry", "", "number"],
          ],
          "绑定",
          async (d) => {
            await api("bindings/" + encodeURIComponent(d.target), "PUT", {
              room: Number(d.room),
              entry: d.entry ? Number(d.entry) : null,
            });
            say("入口已绑定");
          },
        ),
      ),
    );
    view.append(
      section(
        "NPC 字段授权",
        form(
          "",
          [
            ["账号", "account", "", "number"],
            ["人物", "object"],
            ["字段（name、text、link，逗号分隔；清空即撤回）", "fields"],
          ],
          "更新授权",
          async (d) => {
            await api("official/grants", "PUT", {
              ...d,
              fields: d.fields
                .split(",")
                .map((x) => x.trim())
                .filter(Boolean),
            });
            say("授权已更新");
          },
        ),
      ),
    );
  }
  const items = await api("official?edit=true");
  if (!items.length) {
    view.append(el("p", "暂无获授权的资料。"));
    return;
  }
  const picker = el("select");
  picker.setAttribute("aria-label", "选择校园对象");
  for (const o of items) {
    const option = el(
      "option",
      (o.fields.name || o.fields.title || o.fields.text?.slice(0, 30) || "校园资料") +
        " · " +
        o.category,
    );
    option.value = o.id;
    picker.append(option);
  }
  if (items.some((o) => o.id === target)) picker.value = target;
  const editor = el("div");
  view.append(el("h2", "编辑校园资料"), picker, editor);
  const labels = {
    name: "显示名",
    title: "标题",
    body: "正文",
    state: "公告状态（DRAFT / PUBLISHED / WITHDRAWN）",
    text: "对话或社团简介",
    link: "资料链接",
    x: "站位 X",
    y: "站位 Y",
    summary: "摘要",
    description: "介绍",
    zh: "中文",
    en: "English",
  };
  async function select() {
    const item = items.find((x) => x.id === picker.value);
    const f = form(
      "草稿 · 基于修订 " + item.revision,
      Object.entries(item.fields).map(([k, v]) => [
        labels[k] || k,
        k,
        v,
        ["body", "description", "text", "summary"].includes(k) ? "textarea" : "text",
      ]),
      "预览修改",
      async (d) => {
        const patch = Object.fromEntries(
          Object.entries(d).filter(([k, v]) => v !== item.fields[k]),
        );
        if (!Object.keys(patch).length) {
          say("没有修改");
          return;
        }
        const dialog = el("dialog");
        dialog.append(
          cover(
            d.name || d.title || "校园资料",
            d.text || d.summary || d.body || "",
            item.category === "club" ? "club" : "",
          ),
          el("h3", "发布前核对"),
        );
        for (const [k, v] of Object.entries(patch))
          dialog.append(el("p", (labels[k] || k) + "：" + item.fields[k] + " → " + v));
        dialog.append(
          row(
            button("返回草稿", () => dialog.close()),
            button(
              item.category === "notice" ? "提交全校公告修订" : "发布修订",
              async () => {
                await api("official/batch", "POST", [
                  { id: item.id, version: item.revision, patch },
                ]);
                dialog.close();
                say("修订已保存");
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
    if (me.role === "DEVELOPER") {
      const history = await api("official/" + encodeURIComponent(item.id) + "/history");
      if (picker.value !== item.id) return;
      for (const h of history)
        editor.append(
          row(
            el("small", "修订 " + h.version + " · " + date(h.created_at)),
            button("恢复到此修订前", async () => {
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
