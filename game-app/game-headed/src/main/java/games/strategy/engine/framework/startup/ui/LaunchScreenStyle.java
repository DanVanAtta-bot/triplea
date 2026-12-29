package games.strategy.engine.framework.startup.ui;

import java.awt.AWTEvent;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.Toolkit;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import javax.annotation.Nullable;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.border.AbstractBorder;
import javax.swing.plaf.FontUIResource;
import lombok.experimental.UtilityClass;

/**
 * Draws menu entries as clickable text without a box, the way a game's main menu does. An entry
 * lights up with a bar on its left while it is hovered, focused or selected.
 */
@UtilityClass
public class LaunchScreenStyle {
  /** Room left of an entry's text, for the bar. */
  static final int INDENT = 20;

  private static final String KEYBOARD_FOCUS = "LaunchScreenStyle.keyboardFocus";
  // read and written on the event dispatch thread only
  private static boolean keyboardNavigationTracked;
  private static boolean keyboardNavigation;

  /** Styles a menu entry: enlarged bold text, with a bar on its left while highlighted. */
  public static void styleAsMenuItem(final JButton button, final float fontIncrease) {
    trackKeyboardNavigation();
    styleAsText(button);
    enlargeFont(button, fontIncrease);
    button.addPropertyChangeListener(
        "UI",
        e -> {
          enlargeFont(button, fontIncrease);
          updateHighlight(button);
        });
    button.setBorder(new HighlightBarBorder());
    button.setHorizontalAlignment(SwingConstants.LEADING);
  }

  private static void enlargeFont(final JButton button, final float fontIncrease) {
    final Font font = button.getFont();
    // a look and feel only replaces the fonts that are marked as its own
    button.setFont(new FontUIResource(font.deriveFont(Font.BOLD, font.getSize2D() + fontIncrease)));
  }

  private static void styleAsText(final JButton button) {
    button.setContentAreaFilled(false);
    button.setOpaque(false);
    button.setFocusPainted(false);
    button.setRolloverEnabled(true);
    button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    button.addChangeListener(e -> updateHighlight(button));
    button.addFocusListener(
        new FocusAdapter() {
          @Override
          public void focusGained(final FocusEvent e) {
            button.putClientProperty(KEYBOARD_FOCUS, keyboardNavigation);
            updateHighlight(button);
          }

          @Override
          public void focusLost(final FocusEvent e) {
            button.putClientProperty(KEYBOARD_FOCUS, false);
            updateHighlight(button);
          }
        });
  }

  /**
   * Tracks whether the user is navigating with Tab. Focus then gets the hover look so they can see
   * the selected entry. Focus Swing moves on its own, eg to the first button of a new screen after
   * a click, does not, or a button would light up for no visible reason.
   */
  private static void trackKeyboardNavigation() {
    if (keyboardNavigationTracked) {
      return;
    }
    keyboardNavigationTracked = true;
    Toolkit.getDefaultToolkit()
        .addAWTEventListener(
            event -> {
              if (event instanceof KeyEvent key
                  && key.getID() == KeyEvent.KEY_PRESSED
                  && key.getKeyCode() == KeyEvent.VK_TAB) {
                keyboardNavigation = true;
              } else if (event.getID() == MouseEvent.MOUSE_PRESSED) {
                keyboardNavigation = false;
                // a click that leaves focus where it is must still drop the focus highlight
                if (KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner()
                        instanceof AbstractButton focused
                    && Boolean.TRUE.equals(focused.getClientProperty(KEYBOARD_FOCUS))) {
                  focused.putClientProperty(KEYBOARD_FOCUS, false);
                  updateHighlight(focused);
                }
              }
            },
            AWTEvent.KEY_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK);
  }

  private static void updateHighlight(final AbstractButton button) {
    // null falls back to the look and feel's text color
    button.setForeground(isHighlighted(button) ? highlightColor() : null);
  }

  /** Null on look-and-feels other than FlatLaf, which don't define it. */
  @Nullable
  private static Color highlightColor() {
    return UIManager.getColor("TripleA.highlight");
  }

  private static boolean isHighlighted(final AbstractButton button) {
    return button.isEnabled()
        && (button.isSelected()
            || button.getModel().isRollover()
            || Boolean.TRUE.equals(button.getClientProperty(KEYBOARD_FOCUS)));
  }

  /** Leaves room around the text; draws a bar and a faint wash, fading right, while highlighted. */
  private static final class HighlightBarBorder extends AbstractBorder {
    private static final long serialVersionUID = 4321098765432109876L;
    private static final int BAR_WIDTH = 4;
    private static final int WASH_ALPHA = 34;

    @Override
    public Insets getBorderInsets(final Component c, final Insets insets) {
      insets.set(8, INDENT, 8, INDENT);
      return insets;
    }

    @Override
    public void paintBorder(
        final Component c,
        final Graphics g,
        final int x,
        final int y,
        final int width,
        final int height) {
      if (!isHighlighted((AbstractButton) c)) {
        return;
      }
      final Color color = c.getForeground();
      final Graphics2D g2 = (Graphics2D) g.create();
      g2.setPaint(
          new GradientPaint(x, 0, withAlpha(color, WASH_ALPHA), x + width, 0, withAlpha(color, 0)));
      g2.fillRect(x, y, width, height);
      g2.setColor(color);
      g2.fillRect(x, y, BAR_WIDTH, height);
      g2.dispose();
    }

    private static Color withAlpha(final Color color, final int alpha) {
      return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
    }
  }
}
