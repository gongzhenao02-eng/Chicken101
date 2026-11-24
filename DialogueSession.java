import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Dialogue state independent of Swing. Each NPC conversation owns an instance. */
public class DialogueSession {
    private final Map<String, DialogueNode> nodes = new LinkedHashMap<>();
    private final Deque<String> history = new ArrayDeque<>();
    private final String startNodeId;
    private String currentNodeId;

    public DialogueSession(String startNodeId, List<DialogueNode> dialogue) {
        for (DialogueNode node : dialogue) {
            if (nodes.putIfAbsent(node.id, node) != null) {
                throw new IllegalArgumentException("Duplicate dialogue node: " + node.id);
            }
        }
        if (!nodes.containsKey(startNodeId)) {
            throw new IllegalArgumentException("Start node not found: " + startNodeId);
        }
        for (DialogueNode node : nodes.values()) {
            for (DialogueOption option : node.options) {
                if (!nodes.containsKey(option.nextNodeId)) {
                    throw new IllegalArgumentException("Target node not found: " + option.nextNodeId);
                }
            }
        }
        this.startNodeId = startNodeId;
        currentNodeId = startNodeId;
    }

    public DialogueNode current() {
        return nodes.get(currentNodeId);
    }

    public void choose(int optionIndex) {
        // Read and validate the option first; invalid indices must not change the history.
        DialogueOption option = current().options.get(optionIndex);
        history.push(currentNodeId);
        currentNodeId = option.nextNodeId;
    }

    public boolean canGoBack() {
        return !history.isEmpty();
    }

    public void back() {
        if (canGoBack()) {
            currentNodeId = history.pop();
        }
    }

    public void restart() {
        history.clear();
        currentNodeId = startNodeId;
    }
}

