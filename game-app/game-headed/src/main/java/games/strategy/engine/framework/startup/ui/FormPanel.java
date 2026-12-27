package games.strategy.engine.framework.startup.ui;

import com.formdev.flatlaf.FlatClientProperties;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.util.List;
import javax.annotation.Nullable;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import org.triplea.java.ColorUtils;
import org.triplea.swing.jpanel.GridBagConstraintsAnchor;
import org.triplea.swing.jpanel.GridBagConstraintsBuilder;

/**
 * A form that is shown beside the main menu instead of in a dialog. It has a title, input fields,
 * buttons, and a text below them for what went wrong.
 */
public abstract class FormPanel extends JPanel {
  private static final long serialVersionUID = 4471920385610293746L;

  private final JTextArea message = new JTextArea(0, 40);
  private transient List<JButton> buttons = List.of();
  @Nullable private JComponent firstField;

  /**
   * @param buttons The first one submits the form, the last one cancels it.
   */
  protected void layoutForm(
      final String title,
      final JComponent fields,
      final JComponent firstField,
      final List<JButton> buttons) {
    this.buttons = buttons;
    this.firstField = firstField;
    final JLabel titleLabel = new JLabel(title);
    titleLabel.putClientProperty(FlatClientProperties.STYLE_CLASS, "h1");
    buttons.getFirst().putClientProperty(FlatClientProperties.STYLE_CLASS, "primary");
    final JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.LEADING, 5, 0));
    buttons.forEach(buttonRow::add);
    message.setEditable(false);
    message.setFocusable(false);
    message.setOpaque(false);
    message.setLineWrap(true);
    message.setWrapStyleWord(true);
    // below the buttons, so that they stay in place when it changes
    final JPanel footer = new JPanel(new BorderLayout(0, 12));
    footer.add(buttonRow, BorderLayout.NORTH);
    footer.add(message, BorderLayout.CENTER);

    final JPanel form = new JPanel(new BorderLayout(0, 12));
    form.add(titleLabel, BorderLayout.NORTH);
    form.add(fields, BorderLayout.CENTER);
    form.add(footer, BorderLayout.SOUTH);
    setLayout(new FlowLayout(FlowLayout.LEADING, 0, 0));
    add(form);

    clickOnKey(buttons.getFirst(), KeyEvent.VK_ENTER);
    clickOnKey(buttons.getLast(), KeyEvent.VK_ESCAPE);
  }

  protected static JPanel newFieldsPanel() {
    return new JPanel(new GridBagLayout());
  }

  /** Adds a row to a panel of {@link #newFieldsPanel()}. */
  protected static void addField(final JPanel fields, final String label, final JComponent field) {
    addField(fields, new JLabel(label), field);
  }

  protected static void addField(final JPanel fields, final JLabel label, final JComponent field) {
    final int row = fields.getComponentCount() / 2;
    fields.add(
        label,
        new GridBagConstraintsBuilder(0, row)
            .anchor(GridBagConstraintsAnchor.WEST)
            .insets(new Insets(5, 0, 0, 0))
            .build());
    fields.add(
        field,
        new GridBagConstraintsBuilder(1, row)
            .anchor(GridBagConstraintsAnchor.WEST)
            .weightX(1)
            .insets(new Insets(5, 10, 0, 0))
            .build());
  }

  protected static boolean isValidPort(final int port) {
    return port > 0 && port < 65_536;
  }

  /** Longer names crash the game. */
  protected static String toPlayerName(final String input) {
    final String name = input.trim();
    return name.substring(0, Math.min(name.length(), 20));
  }

  private void clickOnKey(final JButton button, final int key) {
    registerKeyboardAction(
        e -> button.doClick(), KeyStroke.getKeyStroke(key, 0), WHEN_IN_FOCUSED_WINDOW);
  }

  @Override
  public void addNotify() {
    super.addNotify();
    if (firstField != null) {
      SwingUtilities.invokeLater(firstField::requestFocusInWindow);
    }
  }

  /** Shows what is wrong, and lets the player try again. */
  public void showError(final String text) {
    showText(text, ColorUtils.getReadableTextColor(Color.RED, getBackground()), true);
  }

  public void showInfo(final String text) {
    showText(text, null, true);
  }

  /** Shows what is being done with the input. Until that is over, only cancelling is possible. */
  public void showProgress(final String text) {
    showText(text, null, false);
  }

  private void showText(final String text, @Nullable final Color color, final boolean canSubmit) {
    message.setForeground(color);
    message.setText(text);
    buttons.subList(0, buttons.size() - 1).forEach(button -> button.setEnabled(canSubmit));
    revalidate();
  }

  public String getMessage() {
    return message.getText();
  }
}
