/** A player option and the dialogue node to enter when it is selected. */
public class DialogueOption {
    public final String text;
    public final String nextNodeId;
    public final boolean navigationOnly;

    public DialogueOption(String text, String nextNodeId) {
        this(text, nextNodeId, false);
    }

    /** Navigation-only options change the menu without adding chat messages. */
    public DialogueOption(String text, String nextNodeId, boolean navigationOnly) {
        this.text = java.util.Objects.requireNonNull(text);
        this.nextNodeId = java.util.Objects.requireNonNull(nextNodeId);
        this.navigationOnly = navigationOnly;
    }
}

