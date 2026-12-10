import java.awt.Desktop;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.function.Consumer;

import javax.swing.*;

final class OnlineCampus {
    private static Properties snapshot = new Properties();
    private static boolean loaded;

    private OnlineCampus() {}

    static URI origin() {
        try {
            return CampusChannelLinks.server();
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    static synchronized Properties content() {
        if (!loaded) {
            loaded = true;
            URI server = origin();
            if (server != null) {
                try (var reader = Files.newBufferedReader(cache(), StandardCharsets.UTF_8)) {
                    snapshot.load(reader);
                    if (!server.toString().equals(snapshot.getProperty("origin"))) snapshot.clear();
                } catch (IOException | IllegalArgumentException ignored) {
                    snapshot.clear();
                }
            }
        }
        Properties copy = new Properties();
        copy.putAll(snapshot);
        return copy;
    }

    private static Path cache() {
        return PlayerSession.root().resolve("online-campus.properties");
    }

    static CampusContent applyPublishedActors(CampusContent local, Properties data) {
        CampusContent result = local.copy();
        var ids = new TreeSet<String>();
        for (String key : data.stringPropertyNames()) {
            if (key.startsWith("official.npc:") || key.startsWith("official.club:"))
                ids.add(key.substring(9, key.lastIndexOf('.')));
        }
        for (String id : ids) {
            String prefix = "official." + id + ".";
            CampusContent.Edit old = local.edit(id);
            String name = data.getProperty(prefix + "name", old == null ? null : old.name());
            String text = data.getProperty(prefix + "text", old == null ? null : old.text());
            String x = data.getProperty(prefix + "x"), y = data.getProperty(prefix + "y");
            CampusContent.Position point = old == null ? null : old.position();
            try {
                if (x != null && y != null)
                    point =
                            new CampusContent.Position(
                                    Double.parseDouble(x), Double.parseDouble(y));
                result.setEdit(id, new CampusContent.Edit(name, point, text));
            } catch (IllegalArgumentException ignored) {
                /* Keep the current local actor for an invalid snapshot. */
            }
        }
        return result;
    }

    static void refresh(Consumer<Properties> refreshed) {
        URI server = origin();
        if (server == null) return;
        new SwingWorker<Properties, Void>() {
            @Override
            protected Properties doInBackground() throws Exception {
                String reply =
                        request(client(), server.resolve("/api/desktop/content"), null, null);
                Properties next = new Properties();
                next.load(new StringReader(reply));
                next.setProperty("origin", server.toString());
                next.setProperty("updated", java.time.Instant.now().toString());
                Path output = cache();
                Files.createDirectories(output.getParent());
                Path temp = Files.createTempFile(output.getParent(), "online-content-", ".tmp");
                try {
                    try (var writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                        next.store(writer, "DKU Online");
                    }
                    try {
                        Files.move(
                                temp,
                                output,
                                StandardCopyOption.ATOMIC_MOVE,
                                StandardCopyOption.REPLACE_EXISTING);
                    } catch (AtomicMoveNotSupportedException e) {
                        Files.move(temp, output, StandardCopyOption.REPLACE_EXISTING);
                    }
                } finally {
                    Files.deleteIfExists(temp);
                }
                synchronized (OnlineCampus.class) {
                    snapshot = next;
                    loaded = true;
                }
                return next;
            }

            @Override
            protected void done() {
                try {
                    refreshed.accept(get());
                } catch (java.util.concurrent.ExecutionException ignored) {
                    /* Keep the last complete snapshot. */
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    static void activity(String target, Consumer<String> display) {
        URI server = origin();
        if (server == null || !target.matches("(place|club|npc|point):[A-Za-z0-9_-]+")) return;
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                return request(
                        client(), server.resolve("/api/desktop/activity/" + target), null, null);
            }

            @Override
            protected void done() {
                try {
                    display.accept(get());
                } catch (java.util.concurrent.ExecutionException e) {
                    display.accept("暂时无法更新活动，可从讨论入口重试。");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    static void confirmNotice(
            String user, String title, String body, Consumer<String> notice, Runnable updated) {
        URI server = origin();
        if (server == null) {
            notice.accept("未配置 DKU_SERVER_ORIGIN。草稿仍在工作台。");
            return;
        }
        notice.accept("正在向校务服务提交草稿…");
        var worker =
                new SwingWorker<String, String>() {
                    @Override
                    protected String doInBackground() throws Exception {
                        var client = client();
                        String csrf =
                                request(
                                        client,
                                        server.resolve("/api/desktop/drafts/session"),
                                        null,
                                        null);
                        String[] tickets =
                                request(
                                                client,
                                                server.resolve("/api/desktop/drafts"),
                                                "username="
                                                        + encode(user)
                                                        + "&title="
                                                        + encode(title)
                                                        + "&body="
                                                        + encode(body),
                                                csrf)
                                        .strip()
                                        .split("\\R");
                        UUID id = UUID.fromString(tickets[0]),
                                receipt = UUID.fromString(tickets[1]);
                        URI review = server.resolve("/#confirm/" + id);
                        try {
                            Desktop.getDesktop().browse(review);
                            publish("请在浏览器核对并确认公告。");
                        } catch (IOException | UnsupportedOperationException e) {
                            publish("请打开 " + review);
                        }
                        for (int i = 0; i < 65 && !isCancelled(); i++) {
                            String result =
                                    request(
                                                    client,
                                                    server.resolve(
                                                            "/api/desktop/drafts/"
                                                                    + id
                                                                    + "/status"),
                                                    "receipt=" + receipt,
                                                    csrf)
                                            .strip();
                            if (!result.equals("PENDING")) return result;
                            Thread.sleep(4800);
                        }
                        return "EXPIRED";
                    }

                    @Override
                    protected void process(List<String> items) {
                        notice.accept(items.get(items.size() - 1));
                    }

                    @Override
                    protected void done() {
                        try {
                            String state = get();
                            notice.accept(
                                    switch (state) {
                                        case "PUBLISHED" -> "全校公告已发布。";
                                        case "CANCELLED" -> "已取消发布。本机草稿保留。";
                                        case "EXPIRED" -> "确认已过期。本机草稿保留。";
                                        default -> "发布失败。本机草稿保留。";
                                    });
                            if (state.equals("PUBLISHED")) updated.run();
                        } catch (java.util.concurrent.ExecutionException e) {
                            notice.accept("线上确认连接失败。请检查浏览器结果，本机草稿保留。");
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                    }
                };
        Thread thread = new Thread(worker, "campus-announcement-confirmation");
        thread.setDaemon(true);
        thread.start();
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    private static HttpClient client() {
        return HttpClient.newBuilder()
                .cookieHandler(new CookieManager())
                .connectTimeout(Duration.ofSeconds(3))
                .build();
    }

    private static String request(HttpClient client, URI uri, String form, String csrf)
            throws IOException, InterruptedException {
        var builder = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(6));
        if (form != null)
            builder.header("X-CSRF-TOKEN", csrf)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form));
        var response =
                client.send(
                        builder.build(),
                        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200 || response.body().length() > 2_000_000)
            throw new IOException("校园服务请求失败");
        return response.body();
    }
}
