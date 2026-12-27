package games.strategy.engine.lobby.client.ui;

import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.ui.Messages;
import java.util.concurrent.CompletableFuture;
import javax.annotation.Nullable;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import lombok.RequiredArgsConstructor;

/**
 * The message shown while the lobby connection is being re-established. It says which attempt this
 * is, and offers a button to leave the lobby instead.
 */
@RequiredArgsConstructor
class ReconnectOverlay {
  private final JFrame owner;
  private final Runnable onLeave;

  private final JLabel messageLabel = new JLabel();
  @Nullable private CompletableFuture<Integer> message;

  /** Shows (or updates) the message for the given 1-based reconnect attempt number. */
  void show(final int attempt) {
    SwingUtilities.invokeLater(
        () -> {
          // not on top of a game
          if (!owner.isVisible()) {
            return;
          }
          messageLabel.setText(I18n.text("lobby.ReconnectOverlay.message", attempt));
          if (message == null || message.isDone()) {
            message =
                Messages.ask(
                    owner,
                    JOptionPane.WARNING_MESSAGE,
                    I18n.text("lobby.ReconnectOverlay.title"),
                    messageLabel,
                    I18n.text("lobby.LobbyPanel.leave"));
            message.thenAccept(
                option -> {
                  if (option == 0) {
                    SwingUtilities.invokeLater(onLeave);
                  }
                });
          }
        });
  }

  /** Removes the message after a successful reconnect. */
  void dismiss() {
    SwingUtilities.invokeLater(
        () -> {
          if (message != null) {
            message.complete(JOptionPane.CLOSED_OPTION);
          }
        });
  }
}
