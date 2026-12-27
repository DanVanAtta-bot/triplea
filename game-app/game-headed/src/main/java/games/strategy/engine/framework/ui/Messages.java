package games.strategy.engine.framework.ui;

import games.strategy.engine.framework.I18n;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.event.HierarchyEvent;
import java.awt.event.HierarchyListener;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicHTML;
import lombok.experimental.UtilityClass;
import org.triplea.swing.JEditorPaneWithClickableLinks;
import org.triplea.swing.SwingAction;

/**
 * Tells or asks the player something at the top of the main window. While that is hidden, eg during
 * a game, or if another window asks, a dialog is shown instead.
 */
@UtilityClass
public class Messages {
  private static final int SECONDS_TO_READ_INFO = 10;

  /** Shows the result of what the player did. It goes away by itself. */
  public static void showInfo(final Component parent, final String title, final String message) {
    show(parent, JOptionPane.INFORMATION_MESSAGE, title, message)
        .completeOnTimeout(JOptionPane.CLOSED_OPTION, SECONDS_TO_READ_INFO, TimeUnit.SECONDS);
  }

  /** Shows something that the player asked for, eg a help text, until they go elsewhere. */
  public static void showText(final Component parent, final String title, final Object message) {
    show(parent, JOptionPane.PLAIN_MESSAGE, title, message);
  }

  public static void showWarning(final Component parent, final String title, final String message) {
    show(parent, JOptionPane.WARNING_MESSAGE, title, message);
  }

  public static void showError(final Component parent, final String title, final String message) {
    show(parent, JOptionPane.ERROR_MESSAGE, title, message);
  }

  /** Completing the result removes the message. */
  public static CompletableFuture<Integer> show(
      final Component parent, final int messageType, final String title, final Object message) {
    return ask(parent, messageType, title, message, I18n.text("common.close"));
  }

  /**
   * Asks for an OK, or for an input.
   *
   * @param message A text, or a component with input fields.
   * @param onOk Runs on the UI thread.
   */
  public static void confirm(
      final Component parent, final String title, final Object message, final Runnable onOk) {
    confirm(parent, title, message, I18n.text("common.ok"), onOk);
  }

  /** As {@link #confirm(Component, String, Object, Runnable)}, with a name for the OK button. */
  public static void confirm(
      final Component parent,
      final String title,
      final Object message,
      final String okText,
      final Runnable onOk) {
    ask(parent, JOptionPane.QUESTION_MESSAGE, title, message, okText, I18n.text("common.cancel"))
        .thenAccept(
            option -> {
              if (option == 0) {
                // not right here, as the future would swallow an exception
                SwingUtilities.invokeLater(onOk);
              }
            });
  }

  /**
   * Shows a message with buttons. It goes away unanswered if {@code parent}, unless that is a
   * window, leaves the screen. Only a result stays, as the form that led to it may close.
   *
   * @param message A text, plain or HTML, or a component.
   * @param options The buttons. The last one does nothing.
   * @return The index of the chosen button, or {@link JOptionPane#CLOSED_OPTION}. Only wait for it
   *     outside of the UI thread. Completing it removes the message.
   */
  public static CompletableFuture<Integer> ask(
      final Component parent,
      final int messageType,
      final String title,
      final Object message,
      final String... options) {
    final CompletableFuture<Integer> answer = new CompletableFuture<>();
    SwingAction.invokeNowOrLater(
        () ->
            MainFrame.findMessageArea(parent)
                .ifPresentOrElse(
                    area -> {
                      area.show(messageType, title, message, List.of(options), answer);
                      if (messageType != JOptionPane.INFORMATION_MESSAGE
                          && parent instanceof JComponent
                          && parent.isShowing()) {
                        closeWithParent(parent, answer);
                      }
                    },
                    () -> showDialog(parent, messageType, title, message, answer, options)));
    return answer;
  }

  private static void closeWithParent(
      final Component parent, final CompletableFuture<Integer> answer) {
    final HierarchyListener listener =
        e -> {
          if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && !parent.isShowing()) {
            answer.complete(JOptionPane.CLOSED_OPTION);
          }
        };
    parent.addHierarchyListener(listener);
    answer.whenComplete((option, e) -> parent.removeHierarchyListener(listener));
  }

  private static void showDialog(
      final Component parent,
      final int messageType,
      final String title,
      final Object message,
      final CompletableFuture<Integer> answer,
      final String... options) {
    final JPanel content = new JPanel(new BorderLayout());
    if (message instanceof JComponent component) {
      content.add(component);
    } else if (BasicHTML.isHTMLString((String) message)) {
      content.add(new JEditorPaneWithClickableLinks((String) message));
    }
    final JOptionPane pane =
        new JOptionPane(
            content.getComponentCount() > 0 ? content : message,
            messageType,
            JOptionPane.DEFAULT_OPTION,
            null,
            options,
            options[0]) {
          private static final long serialVersionUID = 6638405172930458172L;

          @Override
          public void selectInitialValue() {
            super.selectInitialValue();
            if (options.length > 1 && message instanceof JComponent) {
              // to the input, from the button
              content.transferFocus();
            }
          }
        };
    final JDialog dialog = pane.createDialog(parent, title);
    answer.whenComplete((option, e) -> SwingUtilities.invokeLater(dialog::dispose));
    if (!answer.isDone()) {
      dialog.setVisible(true);
      answer.complete(Arrays.asList(options).indexOf(pane.getValue()));
    }
  }
}
