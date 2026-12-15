import { me, el, link, cover, button, row, api, say, date } from "./ui.js";

const kindName = { POST: CampusLocale.t("online.88c0323c5"), SCHEDULE: CampusLocale.t("online.a14f23af7"), FAVORITE: CampusLocale.t("online.60a53514e") };
const archiveUrl = (item) => [item.source, item.kind, item.legacy_id].join("/");

export async function archive(view, path, refresh) {
  view.append(link(CampusLocale.word("online.3ba296733"), "profile/" + me.id));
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
      link(CampusLocale.word("online.ec2469a3a"), "archive"),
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
    if (item.circle) view.append(el("p", CampusLocale.t("online.639b030c5") + item.circle));
    if (item.image) {
      const img = el("img", "", "attachment");
      img.src = item.image;
      img.alt = CampusLocale.t("online.d1b493eb8");
      view.append(img);
    }
    if (item.body) view.append(el("p", item.body, "body"));
    if (item.favorite) view.append(el("p", CampusLocale.word("online.0e55879ab")));
    if (item.scheduleId)
      view.append(
        link(
          CampusLocale.word("online.b4e2a3dea"),
          "archive/" + source + "/SCHEDULE/" + item.scheduleId,
        ),
      );
    if (item.kind === "FAVORITE")
      view.append(
        link(CampusLocale.word("online.5eab50baa"), "archive/" + source + "/POST/" + item.id),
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
  view.append(cover(CampusLocale.word("online.06331cdd2"), CampusLocale.t("online.cd1c75687")));
  const sheet = el("section", "", "card");
  const source = el("select");
  source.setAttribute("aria-label", CampusLocale.t("online.dd3d58c25"));
  for (const [value, caption] of [
    ["desktop", CampusLocale.t("online.3edfb4826")],
    ["orbital", CampusLocale.t("online.d32ce662c")],
  ]) {
    const option = el("option", caption);
    option.value = value;
    source.append(option);
  }
  const file = el("input");
  file.type = "file";
  file.accept = ".properties,.json";
  file.setAttribute("aria-label", CampusLocale.t("online.9dd5d3977"));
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
    button(CampusLocale.word("online.ef1d35ce5"), async () => {
      const selectedFile = file.files[0],
        selectedSource = source.value;
      if (!selectedFile) throw Error(CampusLocale.t("online.21e798deb"));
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
        CampusLocale.t("online.1964dfb69") +
          me.profile.nickname +
          CampusLocale.t("online.c77f22539"),
      );
      const agree = el("input");
      agree.type = "checkbox";
      label.prepend(agree);
      result.replaceChildren(
        el("h2", CampusLocale.t("online.00cef15c4") + preview.records.length + CampusLocale.t("online.6fb2840d5")),
        list,
        label,
        button(
          CampusLocale.word("online.4a8d6841b"),
          async () => {
            if (!agree.checked) throw Error(CampusLocale.t("online.93217b671"));
            const data = payload(selectedSource, selectedFile);
            data.set("confirm", "true");
            data.set("sha256", preview.sha256);
            const saved = await api("legacy", "POST", data);
            await refresh();
            say(
              CampusLocale.t("online.2a9010137") +
                saved.added +
                CampusLocale.t("online.a1918352e") +
                saved.existing +
                CampusLocale.t("online.035e0d250"),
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
  if (!items.length) view.append(el("p", CampusLocale.word("online.92b429568")));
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
  section.append(el("h2", CampusLocale.word("online.1687b84cb")));
  for (const item of items)
    section.append(row(link(item.title, "archive/" + archiveUrl(item))));
  view.append(section);
}
