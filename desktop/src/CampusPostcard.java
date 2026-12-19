import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

final class CampusPostcard {
    private CampusPostcard() { }

    static BufferedImage compose(BufferedImage world, String place, String title, String date, String stamp) {
        if (title.codePointCount(0,title.length()) > 60) throw new IllegalArgumentException("短标题最多 60 个字符。");
        int width = world.getWidth(), height = world.getHeight();
        int footer = Math.max(55,width/23);
        BufferedImage card = new BufferedImage(width,height+footer,BufferedImage.TYPE_INT_RGB);
        Graphics2D g = card.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.drawImage(world,0,0,null);
        g.setColor(CompanionView.PAPER);
        g.fillRect(0,height,width,footer);
        g.setColor(CompanionView.GOLD);
        g.fillRect(0,height,width,2);
        g.setColor(CompanionView.INK);
        g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,Math.max(14,footer/3)));
        String headline = title.isBlank() ? "DKU Online" : "DKU Online  ·  " + title.strip();
        int reserved = stamp.isEmpty() ? 26 : footer + 18;
        g.clipRect(20,height,width-20-reserved,footer);
        g.drawString(headline,20,height+footer/2);
        g.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,Math.max(12,footer/5)));
        g.drawString(place+(date.isEmpty()?"":"  ·  "+date),21,height+footer*4/5);
        g.setClip(null);
        if (!stamp.isEmpty()) {
            g.translate(width-footer-8,height+4);
            CampusPassport.draw(g,stamp,true,footer-8);
        }
        g.dispose();
        return card;
    }

    static void write(BufferedImage card, Path target) throws IOException {
        Path file = target.toAbsolutePath();
        Path temporary = Files.createTempFile(file.getParent(),".dku-postcard-",".png");
        try {
            if (!ImageIO.write(card,"png",temporary.toFile())) throw new IOException("PNG 编码不可用");
            JournalStore.replace(temporary,file);
        } finally { Files.deleteIfExists(temporary); }
    }
}
