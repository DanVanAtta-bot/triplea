package games.strategy.engine.framework.ui;

import static javax.swing.JOptionPane.CLOSED_OPTION;

import com.formdev.flatlaf.FlatClientProperties;
import com.google.common.html.HtmlEscapers;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.ScrollPaneConstants;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicHTML;
import org.triplea.swing.JEditorPaneWithClickableLinks;

/**
 * The messages and questions of the main window, below each other at the top of the current screen.
 * They take the place of dialogs, see {@link Messages}.
 */
public class MessageArea extends JPanel {
  private static final long serialVersionUID = 5170394826150394827L;

  /** Many or long messages scroll, so that the screen below stays usable. */
  private static final double MAX_SHARE_OF_WINDOW = 0.6;

  /** A long message scrolls above its buttons, so that these are always in view. */
  private static final double MAX_SHARE_OF_MESSAGE = 0.4;

  private final MessageList list = new MessageList();

  /** The answers that are still to come, by what was said. */
  private final transient Map<String, CompletableFuture<Integer>> open = new ConcurrentHashMap<>();

  /** The answers of what the player asked to see. */
  private final transient Set<CompletableFuture<Integer>> texts = ConcurrentHashMap.newKeySet();

  /** Where the player was before the first question. */
  @Nullable private transient Component focusBefore;

  public MessageArea() {
    super(new BorderLayout());
    final JScrollPane scroll =
        new JScrollPane(
            list,
            ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
    scroll.setBorder(BorderFactory.createEmptyBorder());
    scroll.getVerticalScrollBar().setUnitIncrement(16);
    add(scroll, BorderLayout.CENTER);
    setVisible(false);
  }

  @Override
  public Dimension getPreferredSize() {
    final Dimension size = super.getPreferredSize();
    final int limit = getParent() == null ? 0 : getParent().getHeight();
    return limit == 0
        ? size
        : new Dimension(size.width, Math.min(size.height, (int) (limit * MAX_SHARE_OF_WINDOW)));
  }

  /**
   * Shows a message until it is answered. It replaces the same message, which then counts as
   * closed.
   *
   * @param title Null if the message says it all.
   * @param message A text, plain or HTML, or a component.
   * @param options The buttons. The last one closes the message without doing anything.
   * @param answer Completed with the index of the chosen button, or {@link
   *     JOptionPane#CLOSED_OPTION}. Completing it from outside removes the message.
   */
  void show(
      final int messageType,
      @Nullable final String title,
      final Object message,
      final List<String> options,
      final CompletableFuture<Integer> answer) {
    if (answer.isDone()) {
      return;
    }
    final String key = message instanceof String text ? title + "\n" + text : title;
    final CompletableFuture<Integer> replaced = open.put(key, answer);
    if (replaced != null) {
      replaced.complete(CLOSED_OPTION);
    }
    if (messageType == JOptionPane.PLAIN_MESSAGE) {
      texts.add(answer);
    }
    final Component focusOwner = getFocusOwner();
    if (focusOwner != null && !SwingUtilities.isDescendingFrom(focusOwner, this)) {
      focusBefore = focusOwner;
    }
    final JComponent panel = newMessagePanel(messageType, title, message, options, answer);
    list.add(panel, 0);
    refresh();
    answer.whenComplete(
        (option, e) -> {
          open.remove(key, answer);
          texts.remove(answer);
          SwingUtilities.invokeLater(
              () -> {
                final Component focused = getFocusOwner();
                if (focused != null
                    && focusBefore != null
                    && SwingUtilities.isDescendingFrom(focused, panel)) {
                  // else Swing picks a button, and the next key could press it
                  focusBefore.requestFocusInWindow();
                }
                list.remove(panel);
                refresh();
              });
        });
  }

  private static Component getFocusOwner() {
    return KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
  }

  /** Closes what the player asked to see, eg a help text, as they go to another screen. */
  public void closeTexts() {
    List.copyOf(texts).forEach(answer -> answer.complete(CLOSED_OPTION));
  }

  private void refresh() {
    setVisible(list.getComponentCount() > 0);
    revalidate();
    repaint();
  }

  private JComponent newMessagePanel(
      final int messageType,
      @Nullable final String title,
      final Object message,
      final List<String> options,
      final CompletableFuture<Integer> answer) {
    final JLabel titleLabel = new JLabel(title);
    titleLabel.setVisible(title != null);
    titleLabel.putClientProperty(FlatClientProperties.STYLE_CLASS, "h4");
    final JPanel content = new JPanel(new BorderLayout());
    if (message instanceof JComponent component) {
      // no wider than it needs to be
      content.add(newContentScroll(component), BorderLayout.LINE_START);
    } else {
      content.add(newContentScroll(newText((String) message)), BorderLayout.CENTER);
    }

    final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
    for (int i = 0; i < options.size(); i++) {
      final int option = i;
      final JButton button = new JButton(options.get(i));
      button.addActionListener(e -> answer.complete(option));
      buttons.add(button);
      buttons.add(Box.createHorizontalStrut(8));
    }
    if (options.size() > 1) {
      ((JComponent) buttons.getComponent(0))
          .putClientProperty(FlatClientProperties.STYLE_CLASS, "primary");
    }

    final JPanel body = new JPanel(new BorderLayout(0, 6));
    body.add(titleLabel, BorderLayout.NORTH);
    body.add(content, BorderLayout.CENTER);
    body.add(buttons, BorderLayout.SOUTH);

    final JPanel panel = new JPanel(new BorderLayout(12, 0));
    final JLabel icon = new JLabel(iconFor(messageType));
    icon.setVerticalAlignment(SwingConstants.TOP);
    panel.add(icon, BorderLayout.WEST);
    panel.add(body, BorderLayout.CENTER);
    panel.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, UIManager.getColor("Separator.foreground")),
            BorderFactory.createEmptyBorder(12, 16, 12, 16)));
    panel.getAccessibleContext().setAccessibleName(title == null ? (String) message : title);

    onKey(panel, KeyEvent.VK_ESCAPE, () -> answer.complete(CLOSED_OPTION));
    if (options.size() > 1) {
      // not on the buttons: there, it presses the one with the focus
      onKey(content, KeyEvent.VK_ENTER, () -> answer.complete(0));
      // An input is there to be typed into. Else the button that does nothing, as the player may
      // be typing something else right now.
      SwingUtilities.invokeLater(
          message instanceof JComponent
              ? titleLabel::transferFocus
              : buttons.getComponent(2 * options.size() - 2)::requestFocusInWindow);
    }
    return panel;
  }

  private JScrollPane newContentScroll(final JComponent content) {
    final JScrollPane scroll =
        new JScrollPane(content) {
          private static final long serialVersionUID = 3307149268510437265L;

          @Override
          public Dimension getPreferredSize() {
            final Dimension size = super.getPreferredSize();
            final Container screen = MessageArea.this.getParent();
            final int limit =
                screen == null ? 0 : (int) (screen.getHeight() * MAX_SHARE_OF_MESSAGE);
            return limit == 0 || size.height <= limit
                ? size
                : new Dimension(
                    size.width + getVerticalScrollBar().getPreferredSize().width, limit);
          }
        };
    scroll.setBorder(null);
    scroll.getVerticalScrollBar().setUnitIncrement(16);
    return scroll;
  }

  private static void onKey(final JPanel panel, final int key, final Runnable action) {
    panel.registerKeyboardAction(
        e -> action.run(),
        KeyStroke.getKeyStroke(key, 0),
        JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
  }

  private JComponent newText(final String text) {
    final JEditorPaneWithClickableLinks pane = new JEditorPaneWithClickableLinks(toHtml(text));
    pane.setBorder(null);
    pane.setFont(UIManager.getFont("Label.font"));
    // else the size of that font counts as points, and the text is larger than in a label
    pane.putClientProperty(JEditorPane.W3C_LENGTH_UNITS, Boolean.FALSE);
    pane.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
    // its height is only known once it has a width
    pane.addComponentListener(
        new ComponentAdapter() {
          private int width;

          @Override
          public void componentResized(final ComponentEvent e) {
            if (width != pane.getWidth()) {
              width = pane.getWidth();
              pane.invalidate();
              refresh();
            }
          }
        });
    return pane;
  }

  /** Plain texts keep their line breaks, and their links become clickable. */
  static String toHtml(final String text) {
    return BasicHTML.isHTMLString(text)
        ? text
        : "<html>"
            + HtmlEscapers.htmlEscaper()
                .escape(text)
                .replaceAll("https?://\\S+", "<a href=\"$0\">$0</a>")
                .replace("\n", "<br>")
            + "</html>";
  }

  private static Icon iconFor(final int messageType) {
    return UIManager.getIcon(
        switch (messageType) {
          case JOptionPane.ERROR_MESSAGE -> "OptionPane.errorIcon";
          case JOptionPane.WARNING_MESSAGE -> "OptionPane.warningIcon";
          case JOptionPane.QUESTION_MESSAGE -> "OptionPane.questionIcon";
          default -> "OptionPane.informationIcon";
        });
  }

  /** As wide as the area, so that texts wrap. */
  private static final class MessageList extends Box implements Scrollable {
    private static final long serialVersionUID = 2850917364520198374L;

    MessageList() {
      super(BoxLayout.Y_AXIS);
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
      return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(
        final Rectangle visible, final int orientation, final int direction) {
      return 16;
    }

    @Override
    public int getScrollableBlockIncrement(
        final Rectangle visible, final int orientation, final int direction) {
      return visible.height;
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
      return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
      return false;
    }
  }
}
