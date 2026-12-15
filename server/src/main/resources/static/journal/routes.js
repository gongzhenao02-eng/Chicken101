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
      cover("登录后继续", "登录后可以管理订阅、收藏和消息。"),
      button("登录", () => ctx.login()),
      nav("浏览公开资料", "today"),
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
      cover("使用帮助", "水庭手记 · DKU Online"),
      el("h2", "查资料与参与讨论"),
      el(
        "p",
        "游客可看公开活动、地图和资料。加入频道后再参与话题，成员公告只对本频道开放。收藏活动会加入日历，报名请看主办方的参与说明。",
      ),
      el("h2", "账号与草稿"),
      el(
        "p",
        "草稿按在线账号保存到当前标签页，刷新后可继续。退出登录会清除本机草稿。密码找回请联系服务管理员核实身份。",
      ),
      el("h2", "校园地图"),
      el(
        "p",
        "网页地图支持搜索地名和具体入口。步行校园需要本机已启动 2.5D Web 客户端。使用 WASD 移动，Q 互动，Tab 看地图，Esc 返回。",
      ),
      nav("打开地图", "map"),
    );
  else return false;
  return true;
}

export async function setupComposer(f, r, value, context) {
  const labels = box("context"),
    preview = el("details", "", "compose-preview"),
    result = box("body");
  preview.append(el("summary", "预览发布内容"), result);
  f.querySelector(".draft").before(labels, preview);
  if (r.kind === "TOPIC" && f.elements.question) {
    const data = await atlas();
    const v = picker(
      labels,
      "地点或资料",
      "place",
      Object.values(data).filter((i) => !i.aliasFor || i.id === (value.place ?? context.place)),
      value.place ?? context.place,
    );
    const event = value.event ?? context.event;
    const choices = picker(labels, "活动", "event", eventChoices(event), event);
    await choices.ready;
    const similar = box("similar");
    labels.append(similar);
    let seq = 0;
    async function refresh() {
      const ticket = ++seq,
        q = f.elements.title.value.trim();
      similar.replaceChildren();
      if (!q && !v.value) return;
      const rows = await api(
        "discussions?" + urlParams({ place: v.value, q: q.slice(0, 120) }),
      );
      if (ticket !== seq) return;
      if (rows.length) similar.append(el("small", "先看看相关讨论"));
      rows.slice(0, 3).forEach((t) => threadLine(similar, t));
    }
    f.elements.title.addEventListener("change", () => refresh().catch((e) => say(e.message)));
    v.addEventListener("change", () => refresh().catch((e) => say(e.message)));
    if (context.n && value.notice !== "") {
      const n = context.n;
      const label = box("linked", link("来自公告 · " + n.fields.title, "notices/" + n.id));
      const field = el("input");
      field.type = "hidden";
      field.name = "notice";
      field.value = n.id;
      label.append(
        button("移除关联", () => {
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
    picker(labels, "提及成员", "mention", people(r.channel_id), value.mention);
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
      view.append(nav("来源公告 · " + n.fields.title, "notices/" + n.id));
    } catch {
      view.append(el("small", "来源公告已不可见。"));
    }
  }
  if (e.place_id) {
    const v = (await atlas())[e.place_id];
    if (v?.image) view.prepend(photo(v.image, v.caption || v.title, "site-photo", true));
    if (v) view.append(nav(title(v), "place/" + e.place_id));
    if (e.accepted_id && r.govern && !r.archived)
      for (const remove of [false, true])
        view.append(
          button(remove ? "移出地点指南" : "核实并收进地点指南", async () => {
            const reason = prompt(
              "请输入核实或移除理由。修改原帖或回答后，指南会自动停止引用。",
            );
            if (!reason) return;
            await api("guide/" + e.id, "PUT", { answer: e.accepted_id, reason, remove });
            say(remove ? "已移除引用" : "已核实，保留原帖的可见范围。");
          }),
        );
  }
}
