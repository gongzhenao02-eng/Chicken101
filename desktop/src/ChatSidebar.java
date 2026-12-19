import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

/** Displays chat history and options; DialogueSession handles node transitions. */
public class ChatSidebar extends JPanel {
    private static final Color BACKGROUND = CampusTheme.CREAM;
    private static final Color HEADER_BACKGROUND = CampusTheme.LEAF;
    private static final Color SELF_BUBBLE = CampusTheme.SKY;
    private static final Color OTHER_BUBBLE = CampusTheme.SURFACE;
    private static final int BUBBLE_WIDTH = 205;
    private static final int NPC_MESSAGE_DELAY_MS = 900;

    private final List<NPC> npcs;
    private final List<Conversation> conversations = new ArrayList<>();
    private final JLabel characterLabel = new JLabel();
    private final JLabel characterPortrait = new JLabel();
    private final JButton campusTopic = new JButton();
    private final JButton campusNavigate = new JButton("导航至此");
    private java.util.function.Function<NPC,String> companionTopic = npc -> "";
    private java.util.function.Predicate<NPC> campusLocation = npc -> false;
    private java.util.function.Consumer<NPC> ordinaryTopic = npc -> {};
    private final JButton resourceButton = new JButton("相关校园资源 · Resources");
    private java.util.function.Consumer<NPC> resourceAction = npc -> { };
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel cards = new JPanel(cardLayout);
    private final JPanel optionsPanel = new JPanel();
    private final JLabel optionHint = new JLabel("Choose an option · Esc: close");
    private final JScrollPane optionsScroll = new JScrollPane(optionsPanel);
    private final JButton backButton = new JButton("Back");
    private final JButton restartButton = new JButton("Restart");
    private final Runnable closeAction;
    private final Runnable releaseGameKeys;
    private String playerName = Player.NAME;
    private CharacterDesign playerDesign = CharacterDesign.AGNES;

    void setPlayerDesign(CharacterDesign design) { playerDesign = design; }
    private int selectedIndex = -1;
    private Timer messageTimer;
    private long messageGeneration;

    private static class Conversation {
        final JPanel messages;
        final JScrollPane scroll;
        final DialogueSession session;
        boolean opened;
        boolean topicPending;
        List<String> pendingMessages = List.of();
        int nextMessage;

        Conversation(JPanel messages, JScrollPane scroll, NPC npc) {
            this.messages = messages;
            this.scroll = scroll;
            session = new DialogueSession("start", npc.dialogue);
        }
    }

    public ChatSidebar(List<NPC> npcs, Runnable closeAction, Runnable releaseGameKeys) {
        this.npcs = new ArrayList<>(npcs);
        this.closeAction = closeAction;
        this.releaseGameKeys = releaseGameKeys;
        CampusTheme.plant(this, BotanicalArt.Plant.IVY);
        setFocusable(true);
        setLayout(new BorderLayout());
        setBackground(BACKGROUND);
        setBorder(BorderFactory.createLineBorder(CampusTheme.LINE));

        JPanel header = new JPanel(new BorderLayout(8, 8));
        header.setBackground(HEADER_BACKGROUND);
        header.setBorder(new EmptyBorder(10, 10, 10, 10));
        JPanel titleRow = new JPanel(new BorderLayout());
        titleRow.setOpaque(false);
        JLabel title = CampusTheme.section("Campus Chat", BotanicalArt.Plant.IVY);
        JButton closeButton = CampusTheme.button(new JButton("×"), CampusTheme.Action.SECONDARY);
        closeButton.setToolTipText("Close chat (Esc)");
        closeButton.addActionListener(e -> closeAction.run());
        titleRow.add(title, BorderLayout.WEST);
        titleRow.add(closeButton, BorderLayout.EAST);
        header.add(titleRow, BorderLayout.NORTH);
        characterLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        JPanel identity = new JPanel(new BorderLayout(10, 0));
        identity.setOpaque(false);
        characterPortrait.setPreferredSize(new Dimension(64, 64));
        characterPortrait.setVerticalAlignment(SwingConstants.TOP);
        identity.add(characterPortrait, BorderLayout.WEST);
        identity.add(characterLabel, BorderLayout.CENTER);
        header.add(identity, BorderLayout.CENTER);
        resourceButton.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,12));
        resourceButton.setEnabled(false);
        resourceButton.setVisible(false);
        resourceButton.addActionListener(event -> {
            if(selectedIndex>=0) resourceAction.accept(this.npcs.get(selectedIndex));
        });
        var links = new JPanel(new GridLayout(0,1,0,4));
        links.setOpaque(false);
        links.add(resourceButton);
        links.add(askCommunity);
        links.add(campusTopic);
        links.add(campusNavigate);
        campusTopic.setVisible(false);
        campusNavigate.setVisible(false);
        campusTopic.setName("campus-story-topic");
        header.add(links,BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);

        cards.setBackground(BACKGROUND);
        for (NPC npc : this.npcs) addConversation(npc);
        add(cards, BorderLayout.CENTER);

        CampusTheme.styleScroll(optionsScroll);
        JPanel footer = new JPanel(new BorderLayout(0, 6));
        footer.setBackground(HEADER_BACKGROUND);
        footer.setBorder(new EmptyBorder(8, 8, 8, 8));
        optionHint.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        footer.add(optionHint, BorderLayout.NORTH);
        optionsPanel.setLayout(new BoxLayout(optionsPanel, BoxLayout.Y_AXIS));
        optionsPanel.setBackground(HEADER_BACKGROUND);
        optionsScroll.setBorder(BorderFactory.createEmptyBorder());
        optionsScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        optionsScroll.getVerticalScrollBar().setUnitIncrement(18);
        footer.add(optionsScroll, BorderLayout.CENTER);
        JPanel navigation = new JPanel(new GridLayout(1, 3, 5, 0));
        navigation.setOpaque(false);
        JButton leaveButton = new JButton("Leave");
        navigation.add(backButton);
        navigation.add(restartButton);
        navigation.add(leaveButton);
        footer.add(navigation, BorderLayout.SOUTH);
        add(footer, BorderLayout.SOUTH);
        backButton.setToolTipText("Return to the previous node and keep the chat history");
        restartButton.setToolTipText("Clear this character's history and restart the conversation");
        backButton.addActionListener(e -> goBack());
        restartButton.addActionListener(e -> restart());
        leaveButton.addActionListener(e -> closeAction.run());
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(
            KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close-dialogue");
        getActionMap().put("close-dialogue", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                closeAction.run();
            }
        });
        backButton.setEnabled(false);
        restartButton.setEnabled(false);
    }

    private void addConversation(NPC npc) {
        JPanel messages = new JPanel();
        messages.setLayout(new BoxLayout(messages, BoxLayout.Y_AXIS));
        messages.setBackground(BACKGROUND);
        messages.setBorder(new EmptyBorder(12, 8, 12, 8));
        JPanel holder = new JPanel(new BorderLayout());
        holder.setBackground(BACKGROUND);
        holder.add(messages, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(holder);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        conversations.add(new Conversation(messages, scroll, npc));
        cards.add(scroll, Integer.toString(conversations.size() - 1));
    }

    public void resetConversations() {
        resourceButton.setEnabled(false);
        pauseMessages();
        for (Conversation conversation : conversations) {
            conversation.session.restart();
            conversation.opened = false;
            conversation.pendingMessages = List.of();
            conversation.nextMessage = 0;
            conversation.messages.removeAll();
            conversation.messages.revalidate();
            conversation.messages.repaint();
            conversation.scroll.getVerticalScrollBar().setValue(0);
        }
        selectedIndex = -1;
        characterLabel.setText("");
        characterPortrait.setIcon(null);
        optionsPanel.removeAll();
        optionsPanel.setVisible(true);
        optionHint.setText("Choose an option · Esc: close");
        optionsScroll.setPreferredSize(new Dimension(290, 32));
        backButton.setEnabled(false);
        restartButton.setEnabled(false);
        revalidate();
        repaint();
    }

    @Override public void setVisible(boolean visible) {
        super.setVisible(visible);
        if (conversations == null) return;
        if (visible) resumeMessages();
        else pauseMessages();
    }

    @Override public void addNotify() {
        super.addNotify();
        resumeMessages();
    }

    @Override public void removeNotify() {
        pauseMessages();
        super.removeNotify();
    }

    /** Pause delivery while retaining the unsent messages for each character. */
    public void pauseMessages() {
        messageGeneration++;
        if (messageTimer != null) {
            messageTimer.stop();
            messageTimer = null;
        }
    }

    public void resumeMessages() {
        if (!isVisible() || !hasPendingReply() || messageTimer != null) return;
        int conversationIndex = selectedIndex;
        Conversation conversation = conversations.get(conversationIndex);
        long generation = ++messageGeneration;
        messageTimer = new Timer(NPC_MESSAGE_DELAY_MS, event -> {
            if (generation != messageGeneration) return;
            messageTimer = null;
            if (!isVisible() || selectedIndex != conversationIndex) return;
            appendMessage(conversationIndex, false,
                    conversation.pendingMessages.get(conversation.nextMessage++));
            if (hasPendingReply()) {
                resumeMessages();
            } else {
                conversation.pendingMessages = List.of();
                conversation.nextMessage = 0;
                if (conversation.topicPending) ordinaryTopic.accept(npcs.get(conversationIndex));
                conversation.topicPending = false;
                refreshOptions();
                releaseGameKeys.run();
                focusOptions();
            }
        });
        messageTimer.setRepeats(false);
        messageTimer.start();
    }

    private boolean hasPendingReply() {
        if (selectedIndex < 0) return false;
        Conversation conversation = conversations.get(selectedIndex);
        return conversation.nextMessage < conversation.pendingMessages.size();
    }

    public void openConversation(NPC npc) {
        int index = 0;
        while (index < npcs.size() && !npcs.get(index).id.equals(npc.id)) index++;
        if (index == npcs.size()) {
            npcs.add(npc);
            addConversation(npc);
        }
        selectConversation(index);
        releaseGameKeys.run();
        focusOptions();
    }

    public void focusOptions() {
        SwingUtilities.invokeLater(() -> {
            if (!isShowing()) return;
            if (hasPendingReply()) {
                requestFocusInWindow();
                return;
            }
            if (optionsPanel.getComponentCount() > 0
                    && optionsPanel.getComponent(0) instanceof JButton) {
                optionsPanel.getComponent(0).requestFocusInWindow();
            } else {
                restartButton.requestFocusInWindow();
            }
        });
    }

    void setPlayerName(String name) { playerName = name; }

    void companionActions(java.util.function.Function<NPC,String> prompt, java.util.function.Consumer<NPC> topic,
                          java.util.function.Consumer<NPC> ordinary, java.util.function.Consumer<NPC> navigate,
                          java.util.function.Predicate<NPC> location) {
        companionTopic = prompt;
        ordinaryTopic = ordinary;
        campusLocation = location;
        campusTopic.addActionListener(e -> { if (selectedIndex >= 0) topic.accept(npcs.get(selectedIndex)); });
        campusNavigate.addActionListener(e -> { if (selectedIndex >= 0) navigate.accept(npcs.get(selectedIndex)); });
    }

    private final JButton askCommunity = new JButton("问这里的人");

    void setAskAction(java.util.function.Consumer<NPC> action) {
        askCommunity.addActionListener(e -> { if (selectedIndex >= 0) action.accept(npcs.get(selectedIndex)); });
    }

    public void setResourceAction(java.util.function.Consumer<NPC> action) {
        resourceAction = java.util.Objects.requireNonNull(action);
        resourceButton.setVisible(true);
    }

    private static String escapeHtml(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void selectConversation(int index) {
        if (index < 0 || index >= npcs.size()) return;
        pauseMessages();
        selectedIndex = index;
        NPC npc = npcs.get(index);
        resourceButton.setEnabled(SchoolResources.hasNPC(npc.id));
        String story = companionTopic.apply(npc);
        campusTopic.setText(story);
        campusTopic.setVisible(!story.isEmpty());
        campusNavigate.setVisible(campusLocation.test(npc));
        characterPortrait.setIcon(new ImageIcon(CharacterArt.portrait(npc.design, 64)));
        characterPortrait.getAccessibleContext().setAccessibleName(npc.name + " portrait");
        characterLabel.setText("<html><div style='width:190px'><b>" + escapeHtml(npc.name)
                + "</b><br><span style='color:#50616c;font-size:10px'>" + npc.role
                + "</span><br><span style='color:#757c7b;font-size:9px'>" + npc.design.details()
                + "</span></div></html>");
        characterLabel.setToolTipText(npc.design.details());
        cardLayout.show(cards, Integer.toString(index));
        Conversation conversation = conversations.get(index);
        if (!conversation.opened) {
            conversation.opened = true;
            appendNPCMessages(index);
        }
        refreshOptions();
        resumeMessages();
        scrollToBottom(index);
    }

    private void chooseOption(int optionIndex) {
        if (selectedIndex < 0 || hasPendingReply()) return;
        Conversation conversation = conversations.get(selectedIndex);
        DialogueOption option = conversation.session.current().options.get(optionIndex);
        conversation.session.choose(optionIndex);
        if (!option.navigationOnly) {
            conversation.topicPending = true;
            appendMessage(selectedIndex, true, option.text);
            appendNPCMessages(selectedIndex);
        }
        refreshOptions();
        releaseGameKeys.run();
        focusOptions();
    }

    private void goBack() {
        if (selectedIndex < 0 || hasPendingReply()) return;
        Conversation conversation = conversations.get(selectedIndex);
        if (!conversation.session.canGoBack()) return;
        conversation.session.back();
        appendMessage(selectedIndex, true, "Back to the previous topic");
        appendNPCMessages(selectedIndex);
        refreshOptions();
        releaseGameKeys.run();
        focusOptions();
    }

    private void restart() {
        if (selectedIndex < 0) return;
        Conversation conversation = conversations.get(selectedIndex);
        conversation.session.restart();
        conversation.messages.removeAll();
        appendNPCMessages(selectedIndex);
        refreshOptions();
        releaseGameKeys.run();
        focusOptions();
    }

    private void refreshOptions() {
        optionsPanel.removeAll();
        Conversation conversation = conversations.get(selectedIndex);
        List<DialogueOption> options = conversation.session.current().options;
        int optionsHeight = 0;
        for (int i = 0; i < options.size(); i++) {
            final int optionIndex = i;
            String optionText = options.get(i).text;
            String escapedText = optionText.replace("&", "&amp;")
                    .replace("<", "&lt;").replace(">", "&gt;");
            JButton button = new JButton("<html><body style='width: 190px'>"
                    + escapedText + "</body></html>");
            button.setToolTipText(optionText);
            button.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
            button.setHorizontalAlignment(SwingConstants.LEFT);
            button.setAlignmentX(Component.LEFT_ALIGNMENT);
            int buttonHeight = Math.max(34, button.getPreferredSize().height);
            button.setMaximumSize(new Dimension(Integer.MAX_VALUE, buttonHeight));
            button.setPreferredSize(new Dimension(290, buttonHeight));
            button.addActionListener(e -> chooseOption(optionIndex));
            optionsPanel.add(button);
            optionsPanel.add(Box.createVerticalStrut(4));
            optionsHeight += buttonHeight + 4;
        }
        boolean ended = options.isEmpty();
        if (ended) {
            optionsPanel.add(new JLabel("Chat ended. Go back or restart."));
        }
        optionsScroll.setPreferredSize(new Dimension(290,
            Math.min(176, Math.max(32, optionsHeight + 4))));
        optionsPanel.setVisible(!hasPendingReply());
        optionHint.setText(hasPendingReply() ? "Esc: close" : "Choose an option · Esc: close");
        backButton.setEnabled(!hasPendingReply() && conversation.session.canGoBack());
        restartButton.setEnabled(true);
        optionsPanel.revalidate();
        optionsPanel.repaint();
        revalidate();
    }

    /** Send the first paragraph immediately, then deliver the remaining paragraphs in order. */
    private void appendNPCMessages(int conversationIndex) {
        pauseMessages();
        Conversation conversation = conversations.get(conversationIndex);
        String text = conversation.session.current().text;
        List<String> messages = new ArrayList<>();
        for (String message : text.split("\\n\\s*\\n")) {
            if (!message.isBlank()) messages.add(message.strip());
        }
        conversation.pendingMessages = List.copyOf(messages);
        conversation.nextMessage = 0;
        if (!messages.isEmpty()) {
            appendMessage(conversationIndex, false, messages.get(conversation.nextMessage++));
        }
        resumeMessages();
    }

    private void appendMessage(
            int conversationIndex,
            boolean self,
            String text
    ) {
        Conversation conversation =
                conversations.get(conversationIndex);

        NPC npc = npcs.get(conversationIndex);

        JPanel row = new JPanel();

        row.setLayout(
                new BoxLayout(row, BoxLayout.X_AXIS)
        );

        row.setBackground(BACKGROUND);

        row.setBorder(new EmptyBorder(
                0, 0, 12, 0
        ));

        row.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel avatar = createAvatar(self ? playerDesign : npc.design,
                self ? playerName : npc.name);

        JPanel content = new JPanel();

        content.setLayout(
                new BoxLayout(content, BoxLayout.Y_AXIS)
        );

        content.setOpaque(false);

        JLabel sender = new JLabel();
        sender.putClientProperty("html.disable", true);
        sender.setText(self ? playerName : npc.name);

        sender.setFont(new Font(
                Font.SANS_SERIF,
                Font.PLAIN,
                11
        ));

        sender.setForeground(
                new Color(115, 115, 115)
        );

        sender.setAlignmentX(
                self
                        ? Component.RIGHT_ALIGNMENT
                        : Component.LEFT_ALIGNMENT
        );

        BubbleText bubble = new BubbleText(
                text,
                self ? SELF_BUBBLE : OTHER_BUBBLE
        );

        bubble.setFont(new Font(
                Font.SANS_SERIF,
                Font.PLAIN,
                15
        ));

        bubble.setEditable(false);
        bubble.setFocusable(false);

        bubble.setLineWrap(true);
        bubble.setWrapStyleWord(true);

        bubble.setForeground(
                new Color(30, 30, 30)
        );

        bubble.setBorder(new EmptyBorder(
                8, 10, 8, 10
        ));

        /*
         * Size bubbles to fit their contents.
         * Short messages should not stretch into wide green rectangles.
         */
        int contentWidth = 0;

        for (String line : text.split("\n", -1)) {
            contentWidth = Math.max(
                    contentWidth,
                    bubble.getFontMetrics(
                            bubble.getFont()
                    ).stringWidth(line)
            );
        }

        int bubbleWidth = Math.max(
                58,
                Math.min(
                        BUBBLE_WIDTH,
                        contentWidth + 24
                )
        );

        /*
         * Set the width before calculating the height of wrapped text.
         */
        bubble.setSize(
                new Dimension(
                        bubbleWidth,
                        Short.MAX_VALUE
                )
        );

        int bubbleHeight = Math.max(
                39,
                bubble.getPreferredSize().height
        );

        Dimension bubbleSize = new Dimension(
                bubbleWidth,
                bubbleHeight
        );

        bubble.setPreferredSize(bubbleSize);
        bubble.setMinimumSize(bubbleSize);
        bubble.setMaximumSize(bubbleSize);

        bubble.setAlignmentX(
                self
                        ? Component.RIGHT_ALIGNMENT
                        : Component.LEFT_ALIGNMENT
        );

        content.add(sender);
        content.add(Box.createVerticalStrut(4));
        content.add(bubble);

        int contentHeight =
                bubbleHeight
                        + sender.getPreferredSize().height
                        + 4;

        Dimension contentSize = new Dimension(
                bubbleWidth,
                contentHeight
        );

        content.setPreferredSize(contentSize);
        content.setMinimumSize(contentSize);
        content.setMaximumSize(contentSize);

        avatar.setAlignmentY(Component.TOP_ALIGNMENT);
        content.setAlignmentY(Component.TOP_ALIGNMENT);

        if (self) {
            row.add(Box.createHorizontalGlue());
            row.add(content);
            row.add(Box.createHorizontalStrut(7));
            row.add(avatar);
        } else {
            row.add(avatar);
            row.add(Box.createHorizontalStrut(7));
            row.add(content);
            row.add(Box.createHorizontalGlue());
        }

        int rowHeight = Math.max(
                34,
                contentHeight
        ) + 12;

        row.setPreferredSize(new Dimension(
                295,
                rowHeight
        ));

        row.setMaximumSize(new Dimension(
                Integer.MAX_VALUE,
                rowHeight
        ));

        conversation.messages.add(row);
        conversation.messages.revalidate();
        conversation.messages.repaint();

        scrollToBottom(conversationIndex);
    }

    private JLabel createAvatar(CharacterDesign design, String name) {
        JLabel avatar = new JLabel(new ImageIcon(CharacterArt.portrait(design, 34)));
        avatar.setToolTipText(name);
        avatar.getAccessibleContext().setAccessibleName(name + " portrait");
        Dimension size = new Dimension(34, 34);
        avatar.setPreferredSize(size);
        avatar.setMinimumSize(size);
        avatar.setMaximumSize(size);
        return avatar;
    }

    private void scrollToBottom(int index) {
        SwingUtilities.invokeLater(() -> {
            if (index < 0 || index >= conversations.size()) {
                return;
            }

            Conversation conversation =
                    conversations.get(index);

            conversation.scroll.validate();

            JScrollBar bar =
                    conversation.scroll.getVerticalScrollBar();

            bar.setValue(bar.getMaximum());
        });
    }

    // =========================================================
    // Rounded message bubbles
    // =====================================================

    private static class BubbleText extends JTextArea {

        private final Color bubbleColor;

        BubbleText(String text, Color bubbleColor) {
            super(text);

            this.bubbleColor = bubbleColor;

            setOpaque(false);
            setBackground(bubbleColor);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g =
                    (Graphics2D) graphics.create();

            g.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            g.setColor(bubbleColor);

            g.fillRoundRect(
                    0,
                    0,
                    getWidth(),
                    getHeight(),
                    12,
                    12
            );

            g.dispose();

            super.paintComponent(graphics);
        }
    }
}

