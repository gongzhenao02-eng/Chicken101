import java.util.List;
import java.util.Objects;

/** Immutable dialogue content. A node without options ends the conversation. */
public class DialogueNode {
    public final String id;
    public final String text;
    public final List<DialogueOption> options;

    public DialogueNode(String id, String text, DialogueOption... options) {
        this.id = Objects.requireNonNull(id);
        this.text = Objects.requireNonNull(text);
        this.options = List.of(options);
    }
}

