package games.strategy.engine.framework.ui.background;

import games.strategy.engine.framework.I18n;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.GridBagLayout;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.SecondaryLoop;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import javax.annotation.Nullable;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.UIManager;
import org.triplea.swing.JButtonBuilder;

/**
 * Covers the main window while the player waits for a task. While that window is hidden, eg during
 * a game, a {@link WaitDialog} is shown instead.
 */
final class WaitScreen {
  private final JFrame frame;
  @Nullable private final Runnable cancelAction;
  @Nullable private final WaitDialog dialog;
  private final JPanel cover = new Cover();
  private final SecondaryLoop loop =
      Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();

  /**
   * @param cancelAction Null for a task that can't be cancelled.
   */
  WaitScreen(
      @Nullable final JFrame frame, final String message, @Nullable final Runnable cancelAction) {
    this.frame = frame;
    this.cancelAction = cancelAction;
    if (frame == null || !frame.isVisible()) {
      dialog = new WaitDialog(frame, message, cancelAction);
      return;
    }
    dialog = null;
    final JPanel box = new JPanel(new BorderLayout(0, 12));
    box.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")),
            BorderFactory.createEmptyBorder(12, 12, 12, 12)));
    box.add(new WaitPanel(message), BorderLayout.CENTER);
    if (cancelAction != null) {
      box.add(
          new JButtonBuilder(I18n.text("common.cancel")).actionListener(cancelAction).build(),
          BorderLayout.SOUTH);
    }
    cover.add(box);
  }

  /** Returns once {@link #close} is called. As with a modal dialog, events are still handled. */
  void showAndWait() {
    if (dialog != null) {
      dialog.setVisible(true);
      return;
    }
    final Component previousCover = frame.getGlassPane();
    final KeyboardFocusManager keyboard = KeyboardFocusManager.getCurrentKeyboardFocusManager();
    final KeyEventDispatcher keys = this::handleKey;
    frame.setGlassPane(cover);
    cover.setVisible(true);
    keyboard.addKeyEventDispatcher(keys);
    try {
      loop.enter();
    } finally {
      keyboard.removeKeyEventDispatcher(keys);
      cover.setVisible(false);
      frame.setGlassPane(previousCover);
    }
  }

  void close() {
    if (dialog != null) {
      dialog.dispose();
    } else {
      loop.exit();
    }
  }

  /** The screen below must not get what is typed. */
  private boolean handleKey(final KeyEvent e) {
    if (KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusedWindow() != frame) {
      return false;
    }
    if (cancelAction != null
        && e.getID() == KeyEvent.KEY_PRESSED
        && e.getKeyCode() == KeyEvent.VK_ESCAPE) {
      cancelAction.run();
    }
    return true;
  }

  private static final class Cover extends JPanel {
    private static final long serialVersionUID = 1284650937465028374L;

    Cover() {
      super(new GridBagLayout());
      setOpaque(false);
      // keeps the mouse away from the screen below
      addMouseListener(new MouseAdapter() {});
    }

    @Override
    protected void paintComponent(final Graphics g) {
      g.setColor(new Color(0, 0, 0, 80));
      g.fillRect(0, 0, getWidth(), getHeight());
    }
  }
}
