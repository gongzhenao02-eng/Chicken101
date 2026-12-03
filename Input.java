import javax.swing.*;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.HashSet;
import java.util.Set;

public class Input {

    private final Set<Integer> held = new HashSet<>();
    private final Set<Integer> pressed = new HashSet<>();

    public Input(JComponent component) {
        int[] keys = {
                KeyEvent.VK_W,
                KeyEvent.VK_A,
                KeyEvent.VK_S,
                KeyEvent.VK_D,
                KeyEvent.VK_UP,
                KeyEvent.VK_DOWN,
                KeyEvent.VK_LEFT,
                KeyEvent.VK_RIGHT,
                KeyEvent.VK_SHIFT,
                KeyEvent.VK_ENTER,
                KeyEvent.VK_TAB,
                KeyEvent.VK_N,
                KeyEvent.VK_B,
                KeyEvent.VK_H,
                KeyEvent.VK_G,
                KeyEvent.VK_Z,
                KeyEvent.VK_X,
                KeyEvent.VK_F2,
                KeyEvent.VK_F3,
                KeyEvent.VK_F4,
                KeyEvent.VK_F7,
                KeyEvent.VK_F8,
                KeyEvent.VK_F11,
                KeyEvent.VK_ESCAPE,
                KeyEvent.VK_Q,
                KeyEvent.VK_R,

        };

        for (int key : keys) {
            bind(component, key, false);
            bind(component, key, true);
        }
    }

    private void bind(JComponent component, int key, boolean release) {
        String name = key + (release ? "_released" : "_pressed");

        // Swing includes Shift in the modifier mask, including on Shift's own press
        // and on direction-key releases while running. Bind both states to the same action.
        InputMap bindings = component.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        for (int modifiers : new int[]{0, InputEvent.SHIFT_DOWN_MASK}) {
            bindings.put(KeyStroke.getKeyStroke(key, modifiers, release), name);
        }

        component.getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (release) {
                    held.remove(key);
                } else if (held.add(key)) {
                    pressed.add(key);
                }
            }
        });
    }

    public boolean down(int key) {
        return held.contains(key);
    }

    public boolean take(int key) {
        return pressed.remove(key);
    }

    public void endFrame() {
        pressed.clear();
    }

    public void clear() {
        held.clear();
        pressed.clear();
    }
}

