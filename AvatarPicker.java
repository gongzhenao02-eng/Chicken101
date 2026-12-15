import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.EnumMap;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.swing.*;

/** The same picker is used by registration and the in-game diary. */
final class AvatarPicker extends JPanel {
    private static final String ASSETS = "images/player-selection/";
    private static final EnumMap<PlayableAvatar, Artwork> ART = new EnumMap<>(PlayableAvatar.class);

    private record Artwork(BufferedImage portrait, BufferedImage sprite) { }

    private final EnumMap<PlayableAvatar, JToggleButton> choices = new EnumMap<>(PlayableAvatar.class);
    private final JButton confirm;
    private final JButton back;
    private final JLabel note = CampusTheme.label(" ", 13, CampusTheme.RED, false);
    private final JLabel title = CampusTheme.label(" ", 26, CampusTheme.NAVY, true);
    private final JLabel description = CampusTheme.label(" ", 13, CampusTheme.QUIET, false);
    private final ArtCanvas portrait = new ArtCanvas(true);
    private final ArtCanvas sprite = new ArtCanvas(false);
    private PlayableAvatar selected;

    AvatarPicker(PlayableAvatar initial, String confirmText, Consumer<PlayableAvatar> choose, Runnable cancel) {
        super(new BorderLayout(12, 12));
        CampusTheme.plant(this, BotanicalArt.Plant.CAMELLIA);
        CampusTheme.inset(this, 14);
        setBackground(CampusTheme.CREAM);
        setName("avatar-picker");
        add(new CampusTheme.Header("选择主角", "六位校园探索者", BotanicalArt.Plant.CAMELLIA, true), BorderLayout.NORTH);

        var grid = CampusTheme.panel(new GridLayout(3, 2, 8, 8), CampusTheme.CREAM);
        var group = new ButtonGroup();
        for (var avatar : PlayableAvatar.values()) {
            var art = artwork(avatar);
            var card = new JToggleButton(avatar.label, new ImageIcon(tile(avatar, art.sprite, 112)));
            card.setName("avatar-" + avatar.id);
            card.setToolTipText(avatar.description);
            card.setFont(CampusTheme.font(Font.BOLD, 15));
            card.setBackground(CampusTheme.SURFACE);
            card.setForeground(CampusTheme.INK);
            card.setHorizontalTextPosition(SwingConstants.CENTER);
            card.setVerticalTextPosition(SwingConstants.BOTTOM);
            card.setUI(new CampusTheme.RoundButtonUI());
            card.setBorder(BorderFactory.createEmptyBorder(3,3,3,3));
            card.setFocusPainted(true);
            card.setMargin(new Insets(1, 3, 1, 3));
            card.addActionListener(event -> showAvatar(avatar));
            group.add(card);
            grid.add(card);
            choices.put(avatar, card);
        }
        grid.setPreferredSize(new Dimension(340, 434));

        var preview = CampusTheme.panel(new BorderLayout(4, 4), CampusTheme.SURFACE);
        preview.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(CampusTheme.LINE),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)));
        var identity = CampusTheme.stack();
        identity.add(title);
        identity.add(description);
        preview.add(identity, BorderLayout.NORTH);
        preview.add(portrait, BorderLayout.CENTER);
        var actual = CampusTheme.panel(new FlowLayout(FlowLayout.CENTER, 8, 2), CampusTheme.LEAF);
        actual.add(sprite);
        actual.add(CampusTheme.label("游戏默认镜头 · 1×", 12, CampusTheme.GREEN, true));
        preview.add(actual, BorderLayout.SOUTH);
        add(grid, BorderLayout.WEST);
        add(preview, BorderLayout.CENTER);

        confirm = CampusTheme.button(confirmText, CampusTheme.Action.PRIMARY, () -> choose.accept(selected));
        confirm.setName("avatar-confirm");
        back = CampusTheme.button("返回", CampusTheme.Action.SECONDARY, cancel);
        back.setName("avatar-back");
        var footer = CampusTheme.panel(new BorderLayout(0, 3), CampusTheme.CREAM);
        footer.add(note, BorderLayout.CENTER);
        footer.add(CampusTheme.flow(FlowLayout.TRAILING, back, confirm), BorderLayout.SOUTH);
        add(footer, BorderLayout.SOUTH);
        for (int step:new int[]{-1,1}) {
            String command=step<0?"LEFT":"RIGHT";
            getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(command),command);
            getActionMap().put(command,new AbstractAction(){
                public void actionPerformed(java.awt.event.ActionEvent e){
                    var all=PlayableAvatar.values();
                    var button=choices.get(all[Math.floorMod(selected.ordinal()+step,all.length)]);
                    if(button.isEnabled()){button.doClick(0);button.requestFocusInWindow();}
                }
            });
        }
        var swipe=new java.awt.event.MouseAdapter(){
            int start;
            public void mousePressed(java.awt.event.MouseEvent e){start=e.getX();}
            public void mouseReleased(java.awt.event.MouseEvent e){
                if(Math.abs(e.getX()-start)>44)getActionMap().get(e.getX()<start?"RIGHT":"LEFT").actionPerformed(null);
            }
        };
        portrait.addMouseListener(swipe);
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke("ESCAPE"), "back");
        getActionMap().put("back", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { if (back.isEnabled()) back.doClick(); }
        });
        showAvatar(initial == null ? PlayableAvatar.QINGHE : initial);
    }

    void focusChoice() { choices.get(selected).requestFocusInWindow(); }

    void busy(boolean saving, String message) {
        for (var button : choices.values()) button.setEnabled(!saving);
        confirm.setEnabled(!saving);
        back.setEnabled(!saving);
        note.setText(message == null || message.isBlank() ? " " : message);
        note.setForeground(saving ? CampusTheme.GREEN : CampusTheme.RED);
    }

    private void showAvatar(PlayableAvatar avatar) {
        selected = avatar;
        choices.get(avatar).setSelected(true);
        choices.forEach((choice, card) -> {
            card.setBackground(choice == avatar ? CampusTheme.GREEN : CampusTheme.SURFACE);
            card.setForeground(choice == avatar ? CampusTheme.CREAM : CampusTheme.INK);
        });
        title.setText(avatar.label);
        description.setText(avatar.description);
        portrait.repaint();
        sprite.repaint();
    }

    private static Artwork artwork(PlayableAvatar avatar) {
        return ART.computeIfAbsent(avatar, value -> new Artwork(read(ASSETS + value.id + ".png"),
                read(ASSETS + "scale/" + value.id + ".png")));
    }

    static BufferedImage read(String file) {
        try (var in = GameAssets.open(file)) { return ImageIO.read(in); }
        catch (IOException unavailable) { return null; }
    }

    private static Image tile(PlayableAvatar avatar, BufferedImage sprite, int size) {
        if (sprite == null) return CharacterArt.portrait(avatar.design, size);
        return sprite.getScaledInstance(size, size, Image.SCALE_SMOOTH);
    }

    private final class ArtCanvas extends JComponent {
        private final boolean large;

        ArtCanvas(boolean large) {
            this.large = large;
            setPreferredSize(large ? new Dimension(200, 260) : new Dimension(48, 48));
            setName(large ? "avatar-portrait" : "avatar-game-size");
        }

        @Override protected void paintComponent(Graphics graphics) {
            if (selected == null || getWidth() <= 0 || getHeight() <= 0) return;
            var g = CampusTheme.graphics(graphics);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            if(large){
                int w=getWidth(),h=getHeight(),d=Math.min(w-20,h-14);
                if(d>20) {
                    g.setPaint(new GradientPaint(0,0,new Color(0xf8e6bc),0,h,new Color(0xcbe6db)));
                    g.fillOval((w-d)/2,6,d,d);
                    g.setColor(CampusTheme.GOLD);g.drawOval((w-d)/2-5,1,d+10,d+10);
                    g.setColor(new Color(31,85,82,52));
                    for(int ring=0;ring<3;ring++)g.drawOval(w/2-d/3+ring*12,h-41+ring*5,d*2/3-24*ring,36-10*ring);
                    BotanicalArt.draw(g,BotanicalArt.Plant.values()[selected.ordinal()],w*.04,h*.53,w*.22,h*.36);
                }
            }
            Artwork art = artwork(selected);
            if (large && art.portrait != null) {
                double fit = Math.min((getWidth() - 8.) / art.portrait.getWidth(), (getHeight() - 6.) / art.portrait.getHeight());
                int w = Math.max(1, (int)(art.portrait.getWidth() * fit));
                int h = Math.max(1, (int)(art.portrait.getHeight() * fit));
                g.drawImage(art.portrait, (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, null);
            } else {
                // Draw the actual animated game design at the default 28 logical pixels high.
                double scale = large ? Math.max(1, Math.min(getWidth() / 8., getHeight() / 12.)) : 28. / CharacterArt.STANDING_HEIGHT;
                g.translate(getWidth() / 2., large ? getHeight() * .88 : 40);
                g.scale(scale, scale);
                CharacterArt.draw(g, selected.design, 0, 1, 0, false, false, false);
            }
            g.dispose();
        }
    }
}
