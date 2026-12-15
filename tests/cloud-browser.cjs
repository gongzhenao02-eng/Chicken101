const assert = require("node:assert/strict");
const fs = require("node:fs/promises");
const os = require("node:os");
const path = require("node:path");
const { spawn } = require("node:child_process");
const { once } = require("node:events");
const { randomUUID } = require("node:crypto");
const { chromium } = require("playwright");

const java = process.env.JAVA_HOME ? path.join(process.env.JAVA_HOME, "bin", "java") : "java";
const jar = path.resolve("server/target/dku-campus-1.0.0.jar");
const password = randomUUID();
const timeout = 15000;
let server;
async function start(cwd) {
  server = spawn(java, ["-jar", jar, "--server.address=127.0.0.1", "--server.port=0"], {
    cwd,
    windowsHide: true,
  });
  return await new Promise((resolve, reject) => {
    let logs = "";
    const timer = setTimeout(() => reject(Error("Server startup timed out\n" + logs)), timeout);
    server.stdout.on("data", (part) => {
      logs += part;
      const port = /Tomcat started on port (\d+)/.exec(logs)?.[1];
      if (port && /Started Campus in/.test(logs)) {
        clearTimeout(timer);
        resolve("http://127.0.0.1:" + port);
      }
    });
    server.on("exit", (code) => {
      clearTimeout(timer);
      reject(Error("Server exited " + code + "\n" + logs));
    });
  });
}
async function stop() {
  if (server?.exitCode === null && server.signalCode === null) {
    const done = once(server, "exit");
    server.kill();
    await done;
  }
}
async function request(client, origin, route, method = "GET", data, status = 200) {
  const headers = {};
  if (method !== "GET") {
    const r = await client.get(origin + "/api/me");
    headers["X-CSRF-TOKEN"] = (await r.json()).csrf;
  }
  const opts = { method, headers };
  if (route === "login") opts.form = data;
  else if (data !== undefined) opts.data = data;
  const r = await client.fetch(origin + "/" + route, opts);
  const body = await r.text();
  assert.equal(r.status(), status, method + " " + route + " " + body);
  return body ? JSON.parse(body) : undefined;
}
async function main() {
  let portal, portalUrl;
  const root = await fs.mkdtemp(path.join(os.tmpdir(), "campus-cloud-e2e-"));
  const browser = await chromium.launch({
    channel: process.env.DKU_TEST_BROWSER || undefined,
  });
  try {
    const guest = await browser.newContext({
      viewport: { width: 360, height: 782 },
    });
    const owner = await browser.newContext();
    const staff = await browser.newContext();
    const member = await browser.newContext();
    for (const c of [guest,owner,staff,member])
      await c.addInitScript(()=>localStorage.setItem('wj.lang','zh'));
    let origin = await start(root);
    const names = [
      ["dku-dev", "开发者", staff],
      ["club-owner", "CCTE 组织者", owner],
      ["new-student", "新同学", guest],
      ["other-member", "同学 B", member],
    ];
    const ids = [];
    for (const [username, nickname, c] of names) {
      const registered = await request(c.request, origin, "api/register", "POST", {
        username,
        nickname,
        password,
        role: "DEVELOPER",
      });
      assert.equal(registered.role, "USER");
      ids.push(registered.id);
    }
    const forbidden = await guest.request.post(origin + "/api/register", {
      data: { username: "csrf-absent", nickname: "x", password },
    });
    assert.equal(forbidden.status(), 403);
    await stop();
    const promote = spawn(java, ["-jar", jar, "--promote-developer", "--account=dku-dev"], {
      cwd: root,
      windowsHide: true,
      stdio: "inherit",
    });
    assert.equal((await once(promote, "exit"))[0], 0);
    origin = await start(root);
    for (const [username, , c] of names.filter((_, i) => i !== 2))
      await request(c.request, origin, "login", "POST", { username, password }, 204);
    const d = staff.request,
      a = owner.request,
      b = member.request,
      c = guest.request;
    const channel = await request(d, origin, "api/channels", "POST", {
      name: "CCTE 开放日",
      owner: ids[1],
      public: true,
    });
    const topic = channel.rooms.find((x) => x.kind === "TOPIC").id;
    const chat = channel.rooms.find((x) => x.kind === "CHAT").id;
    const event = await request(a, origin, "api/events", "POST", {
      title: "社团开放日",
      starts_at: "2027-01-05T13:00:00+08:00",
      place: "CCTE",
      gate: "东门",
      organizer: "社团代表",
      participation: "现场参加",
    });
    const put = (ctx, room, data) =>
      request(ctx, origin, "api/rooms/" + room + "/entries", "POST", {
        clientId: randomUUID(),
        ...data,
      });
    const post = await put(a, topic, {
      title: "问组织者",
      body: "社团开放日安排",
      event: event.id,
    });
    for (const entry of ["point:south-gate-space", "club:heart"])
      await request(d, origin, "api/bindings/" + entry, "PUT", {
        room: topic,
        entry: post.id,
      });
    await request(d, origin, "api/official/batch", "POST", [
      {
        id: "notice:campus",
        version: 0,
        patch: {
          title: "迎新通告",
          body: "开放日在 CCTE 举办",
          state: "PUBLISHED",
        },
      },
    ]);
    const student = await guest.newPage(),
      organizer = await owner.newPage();
    const evidence = process.env.DKU_EVIDENCE_DIR;
    async function capture(page, name) {
      assert.equal(
        await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth),
        true,
        name + " fits width",
      );
      if (evidence) {
        await fs.mkdir(evidence, { recursive: true });
        await page.screenshot({
          path: path.join(evidence, name + ".png"),
          animations: "disabled",
          fullPage: true,
        });
      }
    }
    if (process.env.DKU_TEST_DESKTOP_PORTAL === "1") {
      const cp = ["dist/DKU-Online.jar", "build/tests"]
        .map((p) => path.resolve(p))
        .join(path.delimiter);
      portal = spawn(java, ["-Duser.home=" + root, "-cp", cp, "ChannelEntryTest", "--serve"], {
        cwd: root,
        env: { ...process.env, DKU_SERVER_ORIGIN: origin },
        windowsHide: true,
        stdio: ["pipe", "pipe", "inherit"],
      });
      const [ready] = await Promise.race([
        once(portal.stdout, "data"),
        once(portal, "exit").then(() => {
          throw Error("桌面入口启动失败");
        }),
      ]);
      portalUrl = ready.toString().trim();
      await student.goto(portalUrl);
      await student.getByRole("link", { name: /^(校务公告|全部公告)$/ }).click();
    } else await student.goto(origin + "/#notices");
    await student.getByRole("link", { name: /迎新通告/ }).click();
    await student.getByRole("heading", { name: "迎新通告" }).waitFor();
    await capture(student, "web-01-campus-notice");
    await student.goto(origin + "/#go/point:south-gate-space");
    await student.getByLabel("正文", { exact: true }).fill("请问需要报名吗？");
    await student.getByRole("button", { name: "登录后继续" }).click();
    await student.getByLabel("用户名").fill("new-student");
    await student.getByLabel("密码", { exact: true }).fill(password);
    await student
      .getByRole("dialog")
      .getByRole("button", { name: "登录", exact: true })
      .click();
    await student.getByRole("button", { name: "回复", exact: true }).last().waitFor();
    assert.equal(
      await student.getByLabel("正文", { exact: true }).inputValue(),
      "请问需要报名吗？",
    );
    await student.getByRole("button", { name: "回复", exact: true }).last().click();
    await student.getByText("请问需要报名吗？", { exact: true }).waitFor();
    await organizer.goto(origin + "/#go/club:heart");
    await organizer.getByText("请问需要报名吗？", { exact: true }).waitFor();
    await organizer.getByLabel("正文", { exact: true }).fill("现场参加即可。");
    await organizer.getByRole("button", { name: "回复", exact: true }).last().click();
    await student.getByText("现场参加即可。", { exact: true }).waitFor();
    await capture(student, "web-02-thread");
    await request(c, origin, "api/events/" + event.id + "/save", "PUT", {
      saved: true,
    });
    const changed = await request(a, origin, "api/events/" + event.id, "PUT", {
      ...event,
      gate: "南门",
    });
    await request(a, origin, "api/events/" + event.id, "PUT", { ...event, gate: "南门" }, 409);
    assert.equal((await request(c, origin, "api/events?mine=true"))[0].gate, "南门");
    assert.equal(
      (await request(c, origin, "api/rooms/" + topic + "/entries")).filter(
        (e) => e.kind === "CORRECTION",
      ).length,
      1,
    );
    assert.equal(changed.revision, 2);
    await request(d, origin, "api/bindings/place:library", "PUT", {
      room: topic,
    });
    // Journal regression data lives only in the disposable cloud-browser database.
    await request(d, origin, "api/channels", "POST", {
      name: "无关频道",
      owner: ids[3],
      public: true,
    });
    const photography = {
      title: "摄影散步",
      organizer: "摄影社",
      participation: "现场集合",
      starts_at: "2027-01-09T19:00:00+08:00",
      ends_at: "2027-01-10T00:30:00+08:00",
      place: "湖心亭",
      gate: "石桥",
      clientId: randomUUID(),
    };
    const outing = await request(a, origin, "api/events", "POST", photography);
    assert.equal((await request(a, origin, "api/events", "POST", photography)).id, outing.id);
    const route = "api/events/" + outing.id;
    await request(c, origin, route + "/save", "PUT", { saved: true, note: "带上相机" });
    await request(c, origin, "api/library", "PUT", {
      target: "event:" + outing.id,
      subscribe: true,
      saved: true,
    });
    await request(b, origin, route, "PUT", { ...outing, gate: "其他门" }, 403);
    await request(
      b,
      origin,
      "api/desk/notices",
      "POST",
      { title: "越权", body: "越权", stage: "PUBLISHED" },
      403,
    );
    const move = {
      ...outing,
      place: "图书馆",
      gate: "图书馆东门",
      place_id: "place:library",
      gate_id: "door:library-east-1ujcrvu",
      reason: "雨天更换入口",
      clientId: randomUUID(),
    };
    const moved = await request(a, origin, route, "PUT", move);
    assert.equal(moved.revision, 2);
    assert.equal((await request(a, origin, route, "PUT", move)).revision, 2);
    await request(a, origin, route, "PUT", { ...move, clientId: randomUUID() }, 409);
    const calendarRows = await request(c, origin, "api/events?mine=true&day=2027-01-10");
    assert.equal(calendarRows.length, 1);
    assert.equal(calendarRows[0].gate_id, move.gate_id);
    assert.equal(calendarRows[0].note, "带上相机");
    const inbox = await request(c, origin, "api/notices?filter=inbox");
    const corrections = inbox.filter((n) => n.event_id === outing.id);
    assert.equal(corrections.length, 1);
    assert.equal(corrections[0].old_gate, "石桥");
    const reader = "api/notices/" + corrections[0].id + "/read";
    await request(c, origin, reader, "PUT", { version: 1 }, 409);
    await request(c, origin, reader, "PUT", { version: 2 });
    await request(a, origin, route, "PUT", {
      ...moved,
      cancelled: true,
      clientId: randomUUID(),
    });
    await request(c, origin, reader, "PUT", { version: 2 }, 409);
    assert.ok(
      (await request(c, origin, "api/notices?filter=changes")).some(
        (n) => n.event_id === outing.id && n.cancelled && !n.seen,
      ),
    );
    const note = {
      channel_id: channel.id,
      title: "社员备注",
      body: "只限成员的补充安排",
      stage: "PUBLISHED",
      event_id: outing.id,
      clientId: randomUUID(),
    };
    const published = await request(a, origin, "api/desk/notices", "POST", note);
    assert.equal((await request(a, origin, "api/desk/notices", "POST", note)).id, published.id);
    await request(b, origin, "api/notices/" + published.id, "GET", undefined, 404);
    assert.equal(
      (await request(c, origin, "api/notices/" + published.id)).fields.body,
      note.body,
    );
    assert.equal(
      (await request(b, origin, "api/notices?q=" + encodeURIComponent(note.title))).length,
      0,
    );
    assert.ok(
      !(await (await b.get(origin + "/api/desktop/content")).text()).includes(published.id),
    );
    await request(c, origin, route + "/save", "PUT", { saved: false });
    const libraryPage = await guest.newPage();
    await libraryPage.goto(origin + "/#go/place:library");
    await libraryPage.getByRole("combobox", { name: "地点或资料", exact: true }).waitFor();
    assert.equal(
      await libraryPage.getByRole("combobox", { name: "地点或资料", exact: true }).inputValue(),
      "place:library",
    );
    await libraryPage.close();
    const canceled = await request(a, origin, "api/events/" + event.id, "PUT", {
      ...changed,
      cancelled: true,
    });
    assert.equal(canceled.cancelled, true);
    assert.equal((await request(c, origin, "api/events?mine=true"))[0].cancelled, true);
    await request(d, origin, "api/official/grants", "PUT", {
      account: ids[1],
      object: "club:heart",
      fields: ["text"],
    });
    await request(
      a,
      origin,
      "api/official/batch",
      "POST",
      [{ id: "club:heart", version: 0, patch: { x: "0" } }],
      403,
    );
    await request(a, origin, "api/official/batch", "POST", [
      { id: "club:heart", version: 0, patch: { text: "社团介绍已更新" } },
    ]);
    await request(d, origin, "api/official/grants", "PUT", {
      account: ids[1],
      object: "club:heart",
      fields: [],
    });
    await request(
      a,
      origin,
      "api/official/batch",
      "POST",
      [{ id: "club:heart", version: 1, patch: { text: "越权修改" } }],
      403,
    );
    await request(
      d,
      origin,
      "api/official/batch",
      "POST",
      [{ id: "club:heart", version: 0, patch: { text: "过期修订" } }],
      409,
    );
    await request(
      d,
      origin,
      "api/official/batch",
      "POST",
      [{ id: "club:heart", version: 1, patch: { x: "0", y: "0" } }],
      400,
    );
    await request(d, origin, "api/official/club:heart/restore", "POST", {
      beforeVersion: 1,
      version: 1,
    });
    const csrfText = await (await c.get(origin + "/api/desktop/drafts/session")).text();
    const stage = await c.post(origin + "/api/desktop/drafts", {
      headers: { "X-CSRF-TOKEN": csrfText },
      form: {
        username: "dku-dev",
        title: "游戏出版验证",
        body: "从桌面预览后确认。",
      },
    });
    assert.equal(stage.status(), 200);
    const [draft, receipt] = (await stage.text()).trim().split(/\r?\n/);
    await request(a, origin, "api/desktop/drafts/" + draft, "GET", undefined, 403);
    const reviewer = await staff.newPage();
    await reviewer.goto(origin + "/#confirm/" + draft);
    await reviewer.getByRole("button", { name: "确认发布全校公告" }).click();
    await reviewer.getByText("基于修订 1 · PUBLISHED").waitFor();
    const result = await c.post(origin + "/api/desktop/drafts/" + draft + "/status", {
      headers: { "X-CSRF-TOKEN": csrfText },
      form: { receipt },
    });
    assert.equal(await result.text(), "PUBLISHED");
    assert.match(await (await c.get(origin + "/api/desktop/content")).text(), /游戏出版验证/);
    assert.match(
      await (await c.get(origin + "/api/desktop/activity/club:heart")).text(),
      /活动已取消/,
    );
    const chatPage = await owner.newPage();
    chatPage.on("pageerror", (e) => console.error(e.message));
    chatPage.on("response", (r) => {
      if (r.url().includes("/stream") && r.status() !== 200)
        console.error("stream " + r.status());
    });
    await chatPage.goto(origin + "/#room/" + chat);
    try {
      await chatPage.getByText("已连接", { exact: true }).waitFor({ timeout: 6000 });
    } catch (e) {
      throw Error(
        "连接前页面：" + (await chatPage.locator("#page").innerText()) + "\n" + e.message,
      );
    }
    const startTime = performance.now();
    const posted = await put(c, chat, { body: "从另一台设备发来的消息" });
    await chatPage
      .getByText("从另一台设备发来的消息", { exact: true })
      .waitFor({ timeout: 5000 });
    console.log(
      "SSE 已确认单条跨会话消息，端到端 " + Math.round(performance.now() - startTime) + " ms",
    );
    const concurrentAt = performance.now();
    await Promise.all(
      [a, c].map(async (client, sender) => {
        for (let i = 1; i <= 10; i++)
          await put(client, chat, { body: "批量交流 " + sender + "-" + i });
      }),
    );
    await chatPage.getByText("批量交流 1-10", { exact: true }).waitFor({ timeout: 5000 });
    const chatRecords = await request(c, origin, "api/rooms/" + chat + "/entries");
    assert.equal(chatRecords.filter((e) => e.body.startsWith("批量交流")).length, 20);
    assert.deepEqual(
      chatRecords.map((e) => e.id),
      chatRecords.map((e) => e.id).sort((x, y) => x - y),
    );
    console.log(
      "两个账号各发 10 条并跨浏览器显示，共 " +
        Math.round(performance.now() - concurrentAt) +
        " ms",
    );
    const payload = { clientId: randomUUID(), body: "重试去重" };
    const first = await request(c, origin, "api/rooms/" + chat + "/entries", "POST", payload);
    const second = await request(c, origin, "api/rooms/" + chat + "/entries", "POST", payload);
    assert.equal(first.id, second.id);
    await request(a, origin, "api/channels/" + channel.id + "/manage", "POST", {
      action: "mute",
      account: ids[2],
      reason: "验收测试",
      minutes: 10,
    });
    await request(
      c,
      origin,
      "api/rooms/" + chat + "/entries",
      "POST",
      { ...payload, clientId: randomUUID() },
      403,
    );
    await request(b, origin, "api/channels/" + channel.id + "/join", "POST");
    const photo =
      "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jB50AAAAASUVORK5CYII=";
    const question = await put(b, topic, {
      title: "三个人在哪讨论",
      body: "靠近图书馆有可预约空间吗？",
      image: photo,
      question: true,
      place: "place:library",
    });
    const image = await c.get(origin + "/api/entries/" + question.id + "/image");
    assert.equal(image.status(), 200);
    assert.equal(image.headers()["content-type"], "image/png");
    const answer = await put(a, topic, {
      body: "可以查看馆内小组学习区。",
      parent: question.id,
    });
    await request(b, origin, "api/entries/" + question.id + "/action", "POST", {
      action: "accept",
      answer: answer.id,
    });
    await request(b, origin, "api/entries/" + answer.id + "/action", "POST", {
      action: "like",
      value: true,
    });
    await request(b, origin, "api/entries/" + answer.id + "/action", "POST", {
      action: "emoji",
      value: "👍",
    });
    await request(b, origin, "api/entries/" + answer.id + "/action", "POST", {
      action: "emoji",
      value: "🌱",
    });
    assert.equal(
      (await request(b, origin, "api/entries/" + question.id)).replies[0].my_emoji,
      "🌱",
    );
    await request(a, origin, "api/guide/" + question.id, "PUT", {
      answer: answer.id,
      reason: "已对照资料核实",
    });
    const guides = () => request(b, origin, "api/discussions?filter=guide&place=place:library");
    assert.ok((await guides()).some((row) => row.id === answer.id));
    await request(a, origin, "api/entries/" + answer.id + "/action", "POST", {
      action: "withdraw",
    });
    assert.equal((await request(b, origin, "api/entries/" + question.id)).accepted_id, null);
    assert.ok(!(await guides()).some((row) => row.id === answer.id));
    await request(b, origin, "api/entries/" + post.id + "/action", "POST", {
      action: "report",
      reason: "频道主本人举报流转",
    });
    assert.equal((await request(a, origin, "api/reports")).length, 0);
    assert.equal((await request(d, origin, "api/reports")).length, 1);
    await request(d, origin, "api/channels", "POST", {
      name: "私密频道测试",
      owner: ids[1],
      public: false,
    }).then(async (privateChannel) => {
      const rid = privateChannel.rooms.find((x) => x.kind === "TOPIC").id;
      const hidden = await put(a, rid, {
        title: "仅成员内容",
        body: "私密内容",
        image: photo,
      });
      await request(c, origin, "api/entries/" + hidden.id, "GET", undefined, 404);
      assert.equal(
        (await c.get(origin + "/api/entries/" + hidden.id + "/image")).status(),
        404,
      );
    });
    await request(a, origin, "api/channels/" + channel.id + "/manage", "POST", {
      action: "transfer",
      account: ids[3],
    });
    await request(
      a,
      origin,
      "api/channels/" + channel.id + "/manage",
      "POST",
      { action: "archive" },
      403,
    );
    const scheduleId = randomUUID(),
      postId = randomUUID(),
      commentId = randomUUID();
    const desktopProperties = [
      "version=1",
      "schedules=" + scheduleId,
      "posts=" + postId,
      "personalFavorites=" + postId,
      ...Object.entries({
        title: "私密图书馆计划",
        description: "可迁移的验证副本",
        date: "2027-01-06",
        start: "13:00",
        end: "14:00",
        location: "图书馆东门",
        category: "PERSONAL",
      }).map(([k, v]) => "schedule." + scheduleId + "." + k + "=" + v),
      ...Object.entries({
        title: "旧论坛帖子",
        body: "旧版帖子内容",
        nickname: "旧作者",
        section: "EVENTS",
        publishedAt: "2026-11-08T09:30:00Z",
        scheduleId,
        favorite: "true",
        comments: commentId,
      }).map(([k, v]) => "post." + postId + "." + k + "=" + v),
      ...Object.entries({
        nickname: "旧评者",
        body: "旧版评论",
        publishedAt: "2026-11-09T09:30:00Z",
      }).map(([k, v]) => "post." + postId + ".comment." + commentId + "." + k + "=" + v),
    ].join("\n");
    const cloudArchive = await guest.newPage();
    await cloudArchive.goto(origin + "/#archive");
    const upload = cloudArchive.getByLabel("选择旧记录备份");
    await upload.setInputFiles({
      name: "private-calendar.properties",
      mimeType: "text/plain",
      buffer: Buffer.from(desktopProperties),
    });
    const previewResponse = cloudArchive.waitForResponse((response) =>
      response.url().endsWith("/api/legacy/preview"),
    );
    await cloudArchive.getByRole("button", { name: "预览旧记录" }).click();
    const previewResult = await previewResponse;
    assert.equal(previewResult.status(), 200, await previewResult.text());
    await cloudArchive.getByRole("heading", { name: "将导入 3 条" }).waitFor();
    await cloudArchive.getByRole("checkbox", { name: /我确认有权导入/ }).check();
    await capture(cloudArchive, "web-06-import-preview");
    await cloudArchive.getByRole("button", { name: "确认导入" }).click();
    await cloudArchive.getByRole("link", { name: "旧论坛帖子" }).click();
    await cloudArchive.getByText("旧版评论", { exact: true }).waitFor();
    await cloudArchive.getByRole("link", { name: "打开关联日程" }).click();
    await cloudArchive.getByRole("heading", { name: "私密图书馆计划" }).waitFor();
    await capture(cloudArchive, "web-07-archived-schedule");
    const postArchive = await request(c, origin, "api/legacy/desktop/POST/" + postId);
    assert.equal(postArchive.author, "旧作者");
    assert.equal(postArchive.comments[0].nickname, "旧评者");
    assert.equal(postArchive.scheduleId, scheduleId);
    assert.equal(postArchive.favorite, true);
    await request(a, origin, "api/legacy/desktop/POST/" + postId, "GET", undefined, 404);
    async function retryArchive(source, name, content) {
      const { csrf } = await (await c.get(origin + "/api/me")).json(),
        headers = { "X-CSRF-TOKEN": csrf };
      const archive = {
        name,
        mimeType: "text/plain",
        buffer: Buffer.from(content),
      };
      const preview = await c.post(origin + "/api/legacy/preview", {
        headers,
        multipart: { source, archive },
      });
      assert.equal(preview.status(), 200, await preview.text());
      const { sha256 } = await preview.json();
      const body = { source, archive, sha256, confirm: "true" };
      const rejected = await c.post(origin + "/api/legacy", {
        headers,
        multipart: { ...body, confirm: "false" },
      });
      assert.equal(rejected.status(), 400);
      const saved = await c.post(origin + "/api/legacy", {
        headers,
        multipart: body,
      });
      assert.equal(saved.status(), 200, await saved.text());
      return saved.json();
    }
    assert.deepEqual(
      await retryArchive("desktop", "private-calendar.properties", desktopProperties),
      { added: 0, existing: 3 },
    );
    let orbitalJson;
    if (portalUrl) {
      const prototype = await guest.newPage();
      await prototype.goto(new URL("/social.html", portalUrl).href);
      await prototype.locator('button[data-tab="posts"]').click();
      await prototype.getByRole("button", { name: "Create a post" }).click();
      await prototype.getByLabel("Title").fill("旧星图手记");
      await prototype.getByLabel("Story").fill("旧 Orbital 正文");
      await prototype.locator('input[name="photo"]').setInputFiles({
        name: "old.png",
        mimeType: "image/png",
        buffer: Buffer.from(photo, "base64"),
      });
      await prototype.getByRole("button", { name: "Publish post" }).click();
      await prototype.getByRole("heading", { name: "旧星图手记" }).waitFor();
      const download = prototype.waitForEvent("download");
      await prototype.getByRole("button", { name: "导出本机帖子备份" }).click();
      orbitalJson = await fs.readFile(await (await download).path(), "utf8");
      await prototype.close();
    } else {
      const oldPost = {
        id: randomUUID(),
        created: Date.now(),
        title: "旧星图手记",
        body: "旧 Orbital 正文",
        author: "本人旧昵称",
        owner: "本人",
        circle: null,
        image: photo,
      };
      orbitalJson = JSON.stringify({
        format: "dku-orbital-archive-v1",
        posts: [oldPost],
      });
    }
    const [oldPost] = JSON.parse(orbitalJson).posts;
    assert.equal(JSON.parse(orbitalJson).posts.length, 1);
    assert.equal(
      (await retryArchive("orbital", "dku-orbital-backup-1.json", orbitalJson)).added,
      1,
    );
    assert.match(
      (await request(c, origin, "api/legacy/orbital/POST/" + oldPost.id)).image,
      /^data:image\/(png|jpeg);base64,/,
    );
    assert.equal((await request(a, origin, "api/legacy")).length, 0);
    for (const [route, heading, file] of [
      ["events", "校园活动日历", "web-03-calendar"],
      ["profile/" + ids[2], "新同学", "web-04-profile"],
      ["place/place:library", "图书馆", "web-05-place"],
    ]) {
      await cloudArchive.goto(origin + "/#" + route);
      await cloudArchive
        .getByRole("heading", { name: new RegExp(heading, "i") })
        .first()
        .waitFor();
      if (route === "place/place:library") {
        const hours = cloudArchive.getByRole("link", {
          name: /official library hours/i,
        });
        assert.match(
          await hours.getAttribute("href"),
          /^https:\/\/library\.dukekunshan\.edu\.cn\//,
        );
      }
      await capture(cloudArchive, file);
    }
    await browser.close();
    await stop();
    const backup = await fs.mkdtemp(path.join(os.tmpdir(), "campus-cloud-restore-"));
    await fs.cp(path.join(root, "var"), path.join(backup, "var"), {
      recursive: true,
    });
    origin = await start(backup);
    const restored = await chromium.launch({
      channel: process.env.DKU_TEST_BROWSER || undefined,
    });
    try {
      const context = await restored.newContext();
      const messages = await request(context.request, origin, "api/rooms/" + chat + "/entries");
      assert.ok(messages.some((row) => row.id === posted.id));
      const thread = await request(context.request, origin, "api/entries/" + post.id);
      assert.equal(thread.event.gate, "南门");
      assert.equal(thread.replies.length, 2);
      await request(
        context.request,
        origin,
        "login",
        "POST",
        { username: "new-student", password },
        204,
      );
      assert.equal((await request(context.request, origin, "api/legacy")).length, 4);
    } finally {
      await restored.close();
    }
    console.log(
      "PASS: 4 accounts, CSRF, guest draft handoff, shared topic, correction, field grants, invalid placement, ownership, SSE, idempotency and file restore",
    );
  } finally {
    await browser.close();
    await stop();
    if (portal?.exitCode === null) {
      const done = once(portal, "exit");
      portal.stdin.end("\n");
      await done;
    }
  }
}
main().catch((e) => {
  console.error(e.message);
  process.exitCode = 1;
});
