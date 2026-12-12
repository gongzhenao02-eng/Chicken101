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
  DRAFT: "草稿",
  SCHEDULED: "定时发布",
  PUBLISHED: "已发布",
  ARCHIVED: "已归档",
  WITHDRAWN: "已撤回",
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
  if (!me.id || document.querySelector("#work").hidden) throw Error("当前账号没有工作台权限");
  const tools = row();
  if (publisher())
    tools.append(nav("写公告", "notice-edit", "action primary"), nav("创建活动", "event-edit"));
  if (["ADMIN", "DEVELOPER"].includes(me.role)) tools.append(nav("维护校园资料", "work"));
  view.append(box("section-title", el("h1", "工作台"), tools));
  const [notes, events, queue, questions, channels] = await Promise.all([
    api("desk/notices?" + urlParams({ offset: ctx.params.offset })),
    api("events?manage=true"),
    api("desk/review"),
    api("discussions?filter=open"),
    api("channels"),
  ]);
  const left = box("reading", el("h2", "公告与草稿")),
    right = box("schedule", el("h2", "待处理"));
  view.append(box("split", left, right));
  for (const n of notes) {
    const sub = [n.channel_name || "平台", stages[n.state], date(n.starts_at)].join(" · ");
    if (n.state === "WITHDRAWN") left.append(el("p", "已撤回 · " + date(n.changed_at)));
    else {
      line(left, n.fields.title, "notice-edit/" + n.id, sub);
      if (
        n.expires_at &&
        n.state === "PUBLISHED" &&
        Date.parse(n.expires_at) - Date.parse(ctx.now) < 604800000
      )
        line(right, n.fields.title, "notice-edit/" + n.id, "即将归档 · " + date(n.expires_at));
    }
  }
  if (!notes.length) left.append(el("p", "暂无可管理的公告。"));
  more(left, "desk", ctx.params, notes.length, 40);
  left.append(el("h2", "我管理的活动"));
  for (const e of events)
    line(
      left,
      e.title,
      "event-edit/" + e.id,
      [e.place, e.gate, date(e.starts_at)].join(" · "),
      "",
      e.cancelled ? "已取消" : "",
    );
  for (const c of channels.filter((c) => c.owner_id === me.id && !c.archived))
    right.append(nav("管理 · " + c.name, "channel/" + c.id, "tab"));
  right.append(nav("查看并处理举报", "settings", "tab"));
  for (const issue of queue.links || []) {
    const v = (await atlas())[issue.target];
    if (!v) continue;
    right.append(
      row(
        link(v.title, "place/" + issue.target),
        el("small", issue.reason),
        button("完成核实", async () => {
          const reason = prompt("请输入核实结果");
          if (reason) {
            await api("feedback", "PUT", { ...issue, reason, resolve: true });
            await ctx.render();
          }
        }),
      ),
    );
  }
  const locations = details(right, "待核实的入口 · " + queue.locations.length);
  for (const e of queue.locations)
    line(locations, e.title, "event-edit/" + e.id, e.place + " · " + e.gate);
  const todo = details(right, "等待回答");
  for (const q of questions.filter(
    (q) => dev() || channels.some((c) => c.owner_id === me.id && q.channel_name === c.name),
  ))
    threadLine(todo, q);
  const audit = details(right, "操作记录");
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
    throw Error("没有编辑权限");
  const apiPath = event ? "events" : "desk/notices",
    load = () => api(apiPath + "/" + (id || copy));
  let record = id || copy ? await load() : {},
    revision = id ? record.revision : 0;
  if (event && id && !dev() && record.creator_id !== me.id) throw Error("仅活动组织者可修改");
  const items = await atlas(),
    all = Object.values(items),
    places = all.filter((v) => v.kind === "PLACE"),
    channels = (await api("channels")).filter(
      (c) => !c.archived && (c.owner_id === me.id || dev()),
    );
  const f = el("form", "", "sheet editor"),
    preview = box("schedule preview"),
    split = box("split editing", f, preview);
  const heading = event ? (id ? "更正活动" : "新建活动") : id ? "编辑公告" : "写公告";
  const mobile = button(
    "切换学生预览",
    () => {
      split.classList.toggle("show-preview");
      mobile.textContent = split.classList.contains("show-preview")
        ? "继续编辑"
        : "切换学生预览";
    },
    "mobile-toggle",
  );
  view.append(link("← 工作台", "desk"), box("section-title", el("h1", heading), mobile), split);
  f.append(el("h2", "来源和受众"));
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
        "活动信息公开。更正会同步到关联讨论及关注者的消息。频道附言请单独在成员公告中发布。",
      ),
    );
    add("组织者", "organizer", record.organizer || me.profile.nickname, "text", true);
  } else {
    source = options(
      f,
      "发布来源",
      "channel_id",
      [
        ...(dev() ? [["", "平台 · 所有人"]] : []),
        ...channels.map((c) => [c.id, c.name + " · 仅成员"]),
      ],
      record.channel_id ?? channels.find((c) => !dev())?.id ?? "",
    );
    if (id) source.disabled = true;
    related = picker(f, "公开活动", "event_id", eventChoices(record.event_id), record.event_id);
    await related.ready;
  }
  place = picker(f, "地点", "place_id", places, record.place_id);
  if (event) {
    gate = picker(
      f,
      "入口",
      "gate_id",
      (items[record.place_id]?.doors || []).map((k) => items[k]).filter(Boolean),
      record.gate_id,
    );
    const location = add("集合建筑或文字地点", "place", record.place, "text", true);
    const entrance = add("具体集合点（无匹配入口时不定位）", "gate", record.gate, "text", true);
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
  f.append(el("h2", event ? "活动安排" : "写清变化"));
  const name = add("标题", "title", text.title, "text", true);
  name.maxLength = 120;
  name.readOnly = !!(event && id);
  if (event) {
    add("出发时间（昆山）", "starts_at", local(record.starts_at), "datetime-local", true);
    add("结束时间", "ends_at", local(record.ends_at), "datetime-local");
    add("报名截止", "deadline", local(record.deadline), "datetime-local");
    add("参与方式", "participation", text.participation, "textarea", true);
    add("报名链接（HTTPS）", "signup_url", record.signup_url, "url");
    if (id) {
      add("取消活动", "cancelled", record.cancelled, "checkbox");
      add("更正原因", "reason", "", "textarea", true);
    }
  } else {
    add("首段 · 变化和下一步", "summary", text.summary, "textarea");
    add("公告正文", "body", text.body, "textarea");
    add("资料链接（HTTPS）", "url", text.url, "url");
    add(
      "开始展示（昆山，留空立即发布）",
      "starts_at",
      copy ? "" : local(record.starts_at),
      "datetime-local",
    );
    add("停止提醒", "remind_until", copy ? "" : local(record.remind_until), "datetime-local");
    add("自动归档", "expires_at", copy ? "" : local(record.expires_at), "datetime-local");
    add("置顶至", "pin_until", copy ? "" : local(record.pin_until), "datetime-local");
    add("标为重要", "important", record.important, "checkbox");
    add("需要单独确认", "needs_ack", record.needs_ack, "checkbox");
    if (id) add("仅勘误或调整排版，延续原已读状态", "cosmetic", false, "checkbox");
  }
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
      el("h2", "学生视角"),
      pill(event ? "公开活动" : source.selectedOptions[0]?.textContent || "请选择来源"),
      el("h2", d.title || "尚未填写标题", "headline"),
      el("p", d.starts_at ? date(d.starts_at) : event ? "待定" : "发布后立即展示"),
    );
    if (id && event)
      preview.append(
        el("small", "原安排"),
        el("del", date(record.starts_at) + " · " + record.place + " · " + record.gate),
      );
    if (event)
      preview.append(
        el(
          "p",
          d.cancelled ? "活动已取消" : [d.place, d.gate].filter(Boolean).join(" · "),
          "lead",
        ),
        el("p", d.reason || ""),
        el("p", d.participation),
        el("small", "收藏与订阅者收到一次变更提醒。"),
      );
    else
      preview.append(
        el("p", d.summary, "lead"),
        el("p", d.body, "body"),
        el(
          "p",
          related.value ? related.selectedOptions[0]?.textContent : title(items[d.place_id]),
        ),
        el("small", d.remind_until ? "停止提醒 " + date(d.remind_until) : "未设置提醒截止"),
      );
  }
  f.addEventListener("input", draw);
  f.addEventListener("change", draw);
  draw();
  let pending = false;
  async function compare() {
    const newer = await load();
    conflict.replaceChildren(
      el("h3", "版本冲突 · 你的文字仍在表单中"),
      el("p", "服务器最新版本 " + newer.revision),
      el(
        "p",
        event
          ? [
              date(newer.starts_at),
              newer.place,
              newer.gate,
              newer.participation,
              newer.cancelled ? "已取消" : "",
            ].join(" · ")
          : [newer.fields.title, newer.fields.summary, newer.fields.body].join("\n"),
      ),
      button("保留表单，基于新版继续编辑", () => {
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
          ? "撤回后无法再次查看正文，继续吗？"
          : stage === "ARCHIVED"
            ? "归档后停止提醒，继续吗？"
            : event
              ? "确认公开当前安排并同步关联讨论？"
              : "确认按预览中的受众和时间发布？",
      )
    )
      return;
    pending = true;
    draft.store();
    draft.status.textContent = "正在保存…";
    try {
      const result = await api(
        apiPath + (event && id ? "/" + id : ""),
        event && id ? "PUT" : "POST",
        { ...values(), id, revision, stage, clientId: draft.value.clientId },
      );
      drafts.delete(draft.key);
      location.hash = event
        ? "event/" + result.id
        : result.state === "PUBLISHED"
          ? "notices/" + result.id
          : "desk";
    } catch (err) {
      draft.status.textContent = "保存失败 · " + err.message + "。已保留表单。";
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
    controls.append(button("保存草稿", () => submit("DRAFT")));
  controls.append(
    el("button", event ? (id ? "确认更正" : "发布活动") : "确认发布或预约", "primary"),
  );
  if (id && !event) {
    controls.append(nav("另存为新稿", "notice-edit?copy=" + id));
    if (record.state === "PUBLISHED") controls.append(button("归档", () => submit("ARCHIVED")));
    controls.append(button("撤回", () => submit("WITHDRAWN"), "danger"));
  }
  f.append(controls);
}
