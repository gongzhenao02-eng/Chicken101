import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.awt.*;
import java.awt.geom.*;
import java.io.*;
import java.net.*;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;

/** South Gate doorway to the bundled orbital Space. Coordinates use campus map units. */
final class OrbitPortal {
    // The side bay is inside the south fence, east of the through walk.
    static final double X = CampusPerimeter.SOUTH.x() + 14, Y = CampusPerimeter.SOUTH.y() - 13;
    private static final double RX = 4.4, RY = 2.3;
    private static final Shape THRESHOLD = new Ellipse2D.Double(X-RX,Y-RY,2*RX,2*RY);
    private static final double SENSOR_X = RX + Player.RADIUS, SENSOR_Y = RY + Player.RADIUS;
    private static final Shape SENSOR = new Ellipse2D.Double(X-SENSOR_X,Y-SENSOR_Y,2*SENSOR_X,2*SENSOR_Y);
    private static final Shape FACE = new Ellipse2D.Double(X-4.1,Y-11.8,8.2,11.9);
    private static final Color INDIGO = new Color(36, 39, 80);
    private static final Color GOLD = new Color(245, 205, 131);
    private boolean inside, opening;
    private static HttpServer server;
    private static final int PORT = 4174;
    private static final Map<String,String> TYPES = Map.ofEntries(
        Map.entry("html","text/html; charset=utf-8"), Map.entry("js","text/javascript"),
        Map.entry("css","text/css"), Map.entry("svg","image/svg+xml"), Map.entry("jpg","image/jpeg"),
        Map.entry("png","image/png"), Map.entry("json","application/json"), Map.entry("glb","model/gltf-binary"),
        Map.entry("wasm","application/wasm"), Map.entry("txt","text/plain"), Map.entry("md","text/plain"));

    static Shape silhouette() { return FACE; }
    static Shape threshold() { return THRESHOLD; }

    void settleAt(double x, double y) { inside = SENSOR.contains(x, y); }

    boolean entered(double x, double y) {
        // An extra shoe-length outside the sensor rearms it. Jitter at the rim cannot relaunch.
        double dx = (x-X)/(SENSOR_X+1.7), dy = (y-Y)/(SENSOR_Y+1.7);
        if (dx*dx + dy*dy > 1) inside = false;
        if (inside || !SENSOR.contains(x,y)) return false;
        inside = true;
        return true;
    }

    void draw(Graphics2D screen, Rectangle2D view, double time) {
        draw(screen, view, time, false);
    }

    void draw(Graphics2D screen, Rectangle2D view, double time, boolean night) {
        if (!view.intersects(X-11,Y-14,24,24)) return;
        Graphics2D g = (Graphics2D) screen.create();
        try {
            g.setColor(new Color(43, 55, 83, 64));
            g.fill(new Ellipse2D.Double(X-2,Y-.65,13,4.2));
            g.setColor(new Color(59,61,78,80));
            g.setStroke(new BasicStroke(.72f));
            g.draw(new Ellipse2D.Double(X+.5,Y+.3,10.4,2.9));
            if (night) {
                g.setPaint(new RadialGradientPaint(new Point2D.Double(X,Y), 9,
                        new float[]{0,.45f,1}, new Color[]{new Color(244,203,139,115),
                        new Color(143,147,207,72),new Color(101,111,171,0)}));
                g.fill(new Ellipse2D.Double(X-9,Y-4.5,18,9));
            }
            g.setColor(new Color(183,174,142));
            g.fill(THRESHOLD);
            g.setColor(INDIGO);
            g.setStroke(new BasicStroke(.55f));
            g.draw(THRESHOLD);
            g.setPaint(new GradientPaint((float)X-3,(float)Y-10,INDIGO,
                    (float)X+2,(float)Y,new Color(93,105,161)));
            g.fill(FACE);
            g.setColor(new Color(186,195,226));
            g.setStroke(new BasicStroke(.38f));
            g.draw(FACE);
            g.translate(X,Y);
            g.setColor(new Color(240,228,193));
            for (int i=0; i<8; i++) {
                double px=2.3*Math.sin(4.7*i), py=-5.9+3.6*Math.cos(2.7*i);
                g.fill(new Ellipse2D.Double(px,py,.23,.23));
            }
            g.setColor(GOLD);
            g.draw(new Arc2D.Double(-RX,-RY,2*RX,2*RY,185,170,Arc2D.OPEN));
            g.translate(0,-5.9);
            g.rotate(-.43);
            g.draw(new Ellipse2D.Double(-6,-1.6,12,3.2));
            double phase=time*.65;
            double px=6*Math.cos(phase), py=1.6*Math.sin(phase);
            g.fill(new Ellipse2D.Double(px-.55,py-.55,1.1,1.1));
        } finally { g.dispose(); }
    }

    void open(Consumer<String> notify) {
        open(null, notify);
    }

    void open(String target, Consumer<String> notify) {
        if (opening) return;
        opening = true;
        Thread worker = new Thread(() -> {
            String result;
            try {
                URI uri = target == null ? address() : address().resolve("/campus/go/" + target);
                try {
                    Desktop.getDesktop().browse(uri);
                    result = target == null ? "已打开星球讨论区 · 切回游戏可继续探索" : "已打开校园入口 · 切回游戏可从原处继续探索";
                } catch (IOException | UnsupportedOperationException | SecurityException ex) {
                    result = "请在浏览器打开 " + uri;
                }
            } catch (IOException ex) {
                result = "星球讨论区无法启动，请检查端口 " + PORT + " 是否被占用后重试";
            }
            String message = result;
            SwingUtilities.invokeLater(() -> { opening = false; notify.accept(message); });
        }, "south-gate-space");
        worker.setDaemon(true);
        worker.start();
    }

    static synchronized URI address() throws IOException {
        if (server == null) {
            HttpServer local = HttpServer.create(new InetSocketAddress("127.0.0.1", PORT), 0);
            local.createContext("/", OrbitPortal::serve);
            local.start();
            server = local;
        }
        return URI.create("http://127.0.0.1:"+PORT+"/social.html?campus=1");
    }

    private static void serve(HttpExchange request) throws IOException {
        try (request) {
            String path = request.getRequestURI().getPath();
            if (!"127.0.0.1:4174".equals(request.getRequestHeaders().getFirst("Host"))
                    || path.contains("..")) {
                request.sendResponseHeaders(404,-1); return;
            }
            if (!request.getRequestMethod().equals("GET") && !request.getRequestMethod().equals("HEAD")) {
                request.sendResponseHeaders(405,-1); return;
            }
            if (path.startsWith("/campus/go/")) {
                channelLink(request, path.substring("/campus/go/".length()));
                return;
            }
            if (path.equals("/campus/notices") || path.equals("/campus/today") || path.equals("/campus/events")) {
                String section = path.substring("/campus/".length());
                URI origin;
                try { origin = CampusChannelLinks.server(); }
                catch (IllegalArgumentException badOrigin) { origin = null; }
                if (origin == null) {
                    unavailable(request, 503, "当前未连接在线校园服务。你仍可以返回星图，查看本机帖子。");
                    return;
                }
                request.getResponseHeaders().set("Location", origin.resolve("/#" + section).toASCIIString());
                request.getResponseHeaders().set("Cache-Control", "no-store");
                request.sendResponseHeaders(302, -1);
                return;
            }
            if (!path.matches("/[A-Za-z0-9_./ -]*")) { request.sendResponseHeaders(404,-1); return; }
            if (path.endsWith("/")) path += "index.html";
            String type = TYPES.get(path.substring(path.lastIndexOf('.')+1));
            try (InputStream body = type == null ? null : OrbitPortal.class.getResourceAsStream("/dku-online"+path)) {
                if (body == null) { request.sendResponseHeaders(404,-1); return; }
                request.getResponseHeaders().set("Content-Type",type);
                request.getResponseHeaders().set("X-Content-Type-Options","nosniff");
                boolean head = request.getRequestMethod().equals("HEAD");
                request.sendResponseHeaders(200,head ? -1 : 0);
                if (!head) body.transferTo(request.getResponseBody());
            }
        }
    }

    private static void channelLink(HttpExchange request, String key) throws IOException {
        var headers = request.getResponseHeaders();
        headers.set("Cache-Control", "no-store");
        headers.set("Referrer-Policy", "no-referrer");
        String explanation;
        int status;
        try {
            URI target = CampusChannelLinks.resolve(CampusChannelLinks.path(), key);
            if (target != null) {
                headers.set("Location", target.toASCIIString());
                request.sendResponseHeaders(302, -1);
                return;
            }
            status = 404;
            explanation = "这个校园入口尚未绑定讨论。你可以返回南门查看其他入口，或切回游戏继续探索。";
        } catch (IOException | IllegalArgumentException | SecurityException e) {
            status = 503;
            explanation = "无法读取频道入口配置。请联系维护者，或切回游戏继续探索。";
        }
        unavailable(request, status, explanation);
    }

    private static void unavailable(HttpExchange request, int status, String explanation) throws IOException {
        var headers = request.getResponseHeaders();
        headers.set("Cache-Control", "no-store");
        headers.set("Content-Type", "text/html; charset=utf-8");
        byte[] body = ("<!doctype html><html lang='zh-CN'><meta charset='utf-8'><meta name='viewport' "
                + "content='width=device-width,initial-scale=1'><title>校园频道入口</title>"
                + "<link rel='stylesheet' href='/campus-space.css'><main><h1>校园频道入口</h1><p>"
                + explanation + "</p><a href='/social.html?campus=1'>返回南门 Orbital</a></main></html>")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        boolean head = "HEAD".equals(request.getRequestMethod());
        request.sendResponseHeaders(status, head ? -1 : body.length);
        if (!head) request.getResponseBody().write(body);
    }
}
