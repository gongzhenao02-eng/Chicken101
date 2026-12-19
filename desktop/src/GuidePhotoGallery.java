import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;

/** Scrollable print-style images with a bounded decode size and just one active image. */
final class GuidePhotoGallery extends JPanel {
    private static final int MAX_DECODE_SIDE = 1000;
    private static final int CONTROLS_HEIGHT = 32;

    private final JButton previous = new JButton("‹");
    private final JButton next = new JButton("›");
    private final JLabel counter = new JLabel("", SwingConstants.CENTER);

    private List<String> paths = List.of();
    private BufferedImage image;
    private SwingWorker<BufferedImage,Void> loader;
    private int index;
    private boolean promotional;
    private boolean illustration;
    private String caption = "";

    GuidePhotoGallery() {
        setLayout(null);
        setOpaque(false);
        counter.setForeground(CampusTheme.INK);
        previous.getAccessibleContext().setAccessibleName("Previous image");
        next.getAccessibleContext().setAccessibleName("Next image");
        previous.addActionListener(event -> show(index - 1));
        next.addActionListener(event -> show(index + 1));
        add(previous);
        add(next);
        add(counter);
    }

    void setPhotos(List<String> paths, boolean promotional) {
        setPhotos(paths, promotional, "");
    }

    void setPhotos(List<String> paths, boolean promotional, String caption) {
        this.paths = paths;
        this.promotional = promotional;
        this.caption = caption;
        illustration = false;
        show(0);
    }

    void setIllustration(BufferedImage map) {
        cancelLoad();
        paths = List.of();
        index = 0;
        promotional = false;
        illustration = true;
        caption = "游戏地图示意 · 北向上";
        replaceImage(map);
        updateControls();
    }

    private void show(int nextIndex) {
        cancelLoad();
        index = nextIndex;
        replaceImage(null);
        if (!paths.isEmpty()) {
            String path = paths.get(index);
            loader = new SwingWorker<>() {
                @Override protected BufferedImage doInBackground() { return read(path); }
                @Override protected void done() {
                    if (loader != this) return;
                    loader = null;
                    try { replaceImage(get()); }
                    catch (java.util.concurrent.ExecutionException e) { replaceImage(null); }
                    catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                    updateControls();
                }
            };
            loader.execute();
        }
        updateControls();
    }

    private void cancelLoad() {
        if (loader != null) {
            var old = loader;
            loader = null;
            old.cancel(true);
        }
    }

    boolean loading() { return loader != null; }

    private void replaceImage(BufferedImage replacement) {
        if (image != null) image.flush();
        image = replacement;
    }

    private void updateControls() {
        boolean hasMedia = illustration || !paths.isEmpty();
        setVisible(hasMedia);
        boolean multiple = paths.size() > 1;
        previous.setVisible(multiple);
        previous.setEnabled(index > 0);
        next.setVisible(multiple);
        next.setEnabled(index + 1 < paths.size());
        counter.setVisible(hasMedia);
        String label = promotional ? "原表宣传图" : caption;
        if (image == null) label = loading() ? "图片加载中…" : "图片暂不可用";
        if (multiple || promotional && hasMedia) {
            String count = (index + 1) + " / " + paths.size();
            label = label.isEmpty() ? count : label + " · " + count;
        }
        counter.setText(label);
        counter.setToolTipText(label);
        revalidate();
        if (getParent() != null) getParent().revalidate();
        repaint();
    }

    int heightFor(int width) {
        if (!illustration && paths.isEmpty()) return 0;
        if (image == null) return CONTROLS_HEIGHT;
        return Math.min(promotional ? 370 : 248,
                Math.max(1, (int) Math.round(width * image.getHeight() / (double) image.getWidth())))
                + CONTROLS_HEIGHT;
    }

    @Override public Dimension getPreferredSize() {
        return new Dimension(getWidth(), heightFor(getWidth()));
    }

    @Override public void doLayout() {
        int width = getWidth();
        int top = getHeight() - CONTROLS_HEIGHT + 4;
        int inset = paths.size() > 1 ? 48 : 0;
        previous.setBounds(4, top, 36, 24);
        next.setBounds(width - 40, top, 36, 24);
        counter.setBounds(inset, top, Math.max(0, width - 2 * inset), 24);
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (image == null) return;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        int photoHeight = getHeight() - CONTROLS_HEIGHT;
        double scale = Math.min(getWidth() / (double) image.getWidth(), photoHeight / (double) image.getHeight());
        int width = (int) Math.round(image.getWidth() * scale);
        int height = (int) Math.round(image.getHeight() * scale);
        g.drawImage(image, (getWidth() - width) / 2, 0, width, height, null);
        g.dispose();
    }

    private static BufferedImage read(String path) {
        try (var resource = GameAssets.open(path); var source = ImageIO.createImageInputStream(resource)) {
            if (source == null) throw new IOException("Unable to open image stream");
            var readers = ImageIO.getImageReaders(source);
            if (!readers.hasNext()) throw new IOException("Unsupported image format");
            var reader = readers.next();
            try {
                reader.setInput(source, true, true);
                int side = Math.max(reader.getWidth(0), reader.getHeight(0));
                int sample = Math.max(1, (side + MAX_DECODE_SIDE - 1) / MAX_DECODE_SIDE);
                var parameters = reader.getDefaultReadParam();
                parameters.setSourceSubsampling(sample, sample, 0, 0);
                return reader.read(0, parameters);
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            System.err.println("Unable to load guide image " + path + " (" + exception.getMessage() + ")");
            return null;
        }
    }
}
