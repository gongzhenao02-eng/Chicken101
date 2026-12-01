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
    static final double X = CampusPerimeter.SOUTH.x(), Y = CampusPerimeter.SOUTH.y() - 8;
    private boolean inside, opening;
    private static HttpServer server;
    private static final int PORT = 4174;
    private static final Map<String,String> TYPES = Map.ofEntries(
        Map.entry("html","text/html; charset=utf-8"), Map.entry("js","text/javascript"),
        Map.entry("css","text/css"), Map.entry("svg","image/svg+xml"), Map.entry("jpg","image/jpeg"),
        Map.entry("png","image/png"), Map.entry("json","application/json"), Map.entry("glb","model/gltf-binary"),
        Map.entry("wasm","application/wasm"), Map.entry("txt","text/plain"), Map.entry("md","text/plain"));

    boolean entered(double x, double y) {
        double distance = Math.hypot(x-X, y-Y);
        if (distance > 8) inside = false;
        if (distance > 4 || inside) return false;
        inside = true;
        return true;
    }

    void draw(Graphics2D screen, Rectangle2D view, double time) {
        if (!view.intersects(X-18,Y-25,36,30)) return;
        Graphics2D g = (Graphics2D) screen.create();
        try {
            g.translate(X,Y);
            g.setColor(new Color(45,45,90,90));
            g.fill(new Ellipse2D.Double(-7,-2,14,4));
            var arch = new Ellipse2D.Double(-5,-14,10,14);
            g.setPaint(new GradientPaint(0,-14,new Color(38,30,83),0,0,new Color(88,109,174)));
            g.fill(arch);
            g.setColor(new Color(188,197,255));
            g.setStroke(new BasicStroke(.65f));
            g.draw(arch);
            g.rotate(-.38,0,-7);
            g.setColor(new Color(223,192,128));
            g.draw(new Ellipse2D.Double(-8,-9.5,16,5));
            double phase = time*.7;
            g.fill(new Ellipse2D.Double(8*Math.cos(phase)-1,-8+2.5*Math.sin(phase),2,2));
            g.rotate(.38,0,-7);
            g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,4));
            String title = "星球讨论区";
            int w = g.getFontMetrics().stringWidth(title);
            g.setColor(new Color(38,30,83)); g.fillRoundRect(-w/2-2,-22,w+4,6,3,3);
            g.setColor(Color.WHITE); g.drawString(title,-w/2,-17);
        } finally { g.dispose(); }
    }

    void open(Consumer<String> notify) {
        if (opening) return;
        opening = true;
        Thread worker = new Thread(() -> {
            String result;
            try {
                URI uri = address();
                try {
                    Desktop.getDesktop().browse(uri);
                    result = "已进入星球讨论区 · 切回游戏即可返回南门";
                } catch (IOException | UnsupportedOperationException | SecurityException ex) {
                    result = "请在浏览器打开 " + uri;
                }
            } catch (IOException ex) {
                result = "星球讨论区无法启动，请检查端口 " + PORT + " 是否被占用，走出光环后再试";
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
        return URI.create("http://127.0.0.1:"+PORT+"/social.html");
    }

    private static void serve(HttpExchange request) throws IOException {
        try (request) {
            String path = request.getRequestURI().getPath();
            if (!"127.0.0.1:4174".equals(request.getRequestHeaders().getFirst("Host"))
                    || !path.matches("/[A-Za-z0-9_./ -]*") || path.contains("..")) {
                request.sendResponseHeaders(404,-1); return;
            }
            if (!request.getRequestMethod().equals("GET") && !request.getRequestMethod().equals("HEAD")) {
                request.sendResponseHeaders(405,-1); return;
            }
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
}
