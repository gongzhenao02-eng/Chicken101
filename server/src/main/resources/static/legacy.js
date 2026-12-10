import { me, el, link, cover, button, row, api, say, date } from "./ui.js";

const kindName = { POST: "帖子", SCHEDULE: "日程", FAVORITE: "收藏" };
const archiveUrl = (item) => [item.source, item.kind, item.legacy_id].join("/");

export async function archive(view, path, refresh) {
  view.append(link("返回我的资料", "profile/" + me.id));
  if (path) {
    const item = await api("legacy/" + path);
    const [source] = path.split("/");
    const meta = [
      kindName[item.kind],
      item.author,
      item.created && date(item.created),
    ]
      .filter(Boolean)
      .join(" · ");
    view.append(
      link("返回私人档案", "archive"),
      cover(item.title, meta, item.kind === "SCHEDULE" ? "ticket" : ""),
    );
    if (item.date)
      view.append(
        el(
          "p",
          [item.date, item.start + "–" + item.end, item.location]
            .filter(Boolean)
            .join(" · "),
        ),
      );
    if (item.circle) view.append(el("p", "原圈子 · " + item.circle));
    if (item.image) {
      const img = el("img", "", "attachment");
      img.src = item.image;
      img.alt = "旧帖附图";
      view.append(img);
    }
    if (item.body) view.append(el("p", item.body, "body"));
    if (item.favorite) view.append(el("p", "旧版收藏"));
    if (item.scheduleId)
      view.append(
        link(
          "打开关联日程",
          "archive/" + source + "/SCHEDULE/" + item.scheduleId,
        ),
      );
    if (item.kind === "FAVORITE")
      view.append(
        link("打开原帖副本", "archive/" + source + "/POST/" + item.id),
      );
    for (const comment of item.comments || []) {
      const card = el("article");
      card.append(
        el("small", comment.nickname + " · " + date(comment.publishedAt)),
        el("p", comment.body),
      );
      view.append(card);
    }
    return;
  }
  view.append(cover("私人旧记录", "只有当前在线账号能查看导入的副本。"));
  const sheet = el("section", "", "card");
  const source = el("select");
  source.setAttribute("aria-label", "旧记录来源");
  for (const [value, caption] of [
    ["desktop", "桌面论坛或日程 .properties"],
    ["orbital", "Orbital 帖子备份 .json"],
  ]) {
    const option = el("option", caption);
    option.value = value;
    source.append(option);
  }
  const file = el("input");
  file.type = "file";
  file.accept = ".properties,.json";
  file.setAttribute("aria-label", "选择旧记录备份");
  const result = el("div");
  function payload(selectedSource, selectedFile) {
    const data = new FormData();
    data.set("source", selectedSource);
    data.set("archive", selectedFile);
    return data;
  }
  sheet.append(
    source,
    file,
    button("预览旧记录", async () => {
      const selectedFile = file.files[0],
        selectedSource = source.value;
      if (!selectedFile) throw Error("请先选一个备份文件");
      const preview = await api(
        "legacy/preview",
        "POST",
        payload(selectedSource, selectedFile),
      );
      const list = el("ul");
      for (const item of preview.records)
        list.append(el("li", kindName[item.kind] + " · " + item.title));
      const label = el(
        "label",
        "我确认有权导入这些记录，并保存到 " +
          me.profile.nickname +
          " 的私人档案",
      );
      const agree = el("input");
      agree.type = "checkbox";
      label.prepend(agree);
      result.replaceChildren(
        el("h2", "将导入 " + preview.records.length + " 条"),
        list,
        label,
        button(
          "确认导入",
          async () => {
            if (!agree.checked) throw Error("请先勾选导入确认");
            const data = payload(selectedSource, selectedFile);
            data.set("confirm", "true");
            data.set("sha256", preview.sha256);
            const saved = await api("legacy", "POST", data);
            await refresh();
            say(
              "已导入 " +
                saved.added +
                " 条，略过 " +
                saved.existing +
                " 条重复记录",
            );
          },
          "primary",
        ),
      );
    }),
    result,
  );
  view.append(sheet);
  const items = await api("legacy");
  if (!items.length) view.append(el("p", "没有已导入的记录。"));
  for (const item of items)
    view.append(
      row(
        el("small", kindName[item.kind]),
        link(item.title, "archive/" + archiveUrl(item)),
      ),
    );
}

export async function archiveCalendar(view) {
  if (!me.id) return;
  const items = await api("legacy?kind=SCHEDULE");
  if (!items.length) return;
  const section = el("section", "", "card");
  section.append(el("h2", "导入的私人日程"));
  for (const item of items)
    section.append(row(link(item.title, "archive/" + archiveUrl(item))));
  view.append(section);
}
