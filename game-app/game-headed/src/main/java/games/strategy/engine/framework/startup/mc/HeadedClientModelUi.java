package games.strategy.engine.framework.startup.mc;

import games.strategy.engine.chat.ChatPanel;
import games.strategy.engine.framework.GameRunner;
import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.IGame;
import games.strategy.engine.framework.startup.ui.ClientOptions;
import games.strategy.engine.framework.startup.ui.ToolPanel;
import games.strategy.engine.framework.startup.ui.panels.main.game.selector.GameFileSelector;
import games.strategy.engine.framework.ui.MainFrame;
import games.strategy.engine.framework.ui.Messages;
import games.strategy.engine.framework.ui.background.WaitWindow;
import games.strategy.triplea.UrlConstants;
import java.awt.Component;
import java.awt.Frame;
import java.io.IOException;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import javax.annotation.Nullable;
import javax.swing.JOptionPane;
import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.triplea.game.chat.ChatModel;
import org.triplea.java.Interruptibles;
import org.triplea.swing.EventThreadJOptionPane;
import org.triplea.swing.EventThreadJOptionPane.ConfirmDialogType;
import org.triplea.swing.SwingAction;

/** Swing implementation of {@link ClientModelUi}. */
@Slf4j
public class HeadedClientModelUi implements ClientModelUi {
  private final Component parent;
  private final Frame ui;
  private final Runnable showSelectType;
  private final WaitWindow gameLoadingWindow;

  /** The form stays up with a progress text until the connection is made or has failed. */
  private volatile boolean isFormShown;

  private volatile boolean hasPlayerLeft;

  @Nullable private volatile CompletableFuture<Integer> passwordQuestion;

  /** Runs if the player leaves the form, also while the connection is being made. */
  @Setter private Runnable onPlayerLeft = () -> {};

  public HeadedClientModelUi(final Component parent, final Runnable showSelectType) {
    this.parent = parent;
    this.ui = JOptionPane.getFrameForComponent(parent);
    this.showSelectType = showSelectType;
    final Interruptibles.Result<WaitWindow> window =
        Interruptibles.awaitResult(() -> SwingAction.invokeAndWaitResult(WaitWindow::new));
    if (!window.completed) {
      throw new IllegalStateException("Error while creating WaitWindow");
    }
    gameLoadingWindow =
        window.result.orElseThrow(
            () -> new IllegalStateException("Constructor did not return instance"));
  }

  @Override
  public Optional<ClientModel.ClientProps> promptForClientProps(final String defaultPlayerName) {
    isFormShown = true;
    return MainFrame.ask(
        ToolPanel.Tool.CONNECT,
        answer ->
            new ClientOptions(
                defaultPlayerName,
                GameRunner.PORT,
                "127.0.0.1",
                options ->
                    answer.accept(
                        ClientModel.ClientProps.builder()
                            .host(options.getAddress())
                            .name(options.getPlayerName())
                            .port(options.getPort())
                            .build()),
                MainFrame::closeForm),
        () -> {
          if (isFormShown) {
            isFormShown = false;
            hasPlayerLeft = true;
            Optional.ofNullable(passwordQuestion)
                .ifPresent(question -> question.complete(JOptionPane.CLOSED_OPTION));
            onPlayerLeft.run();
          }
        });
  }

  /** Whether the player left the form before there was a connection. */
  public boolean hasPlayerLeft() {
    return hasPlayerLeft;
  }

  /** Goes back from the form after a failed connection. */
  public void closeForm() {
    if (isFormShown) {
      endForm();
      MainFrame.closeForm();
    }
  }

  /** From here on, another screen in place of the form no longer means that the player left. */
  public void endForm() {
    isFormShown = false;
  }

  @Override
  public String promptForPassword() {
    final JPasswordField passwordField = new JPasswordField(15);
    passwordQuestion =
        Messages.ask(
            ui,
            JOptionPane.QUESTION_MESSAGE,
            I18n.text("setup.ClientLogin.enterPassword"),
            passwordField,
            I18n.text("common.ok"),
            I18n.text("common.cancel"));
    if (hasPlayerLeft) {
      passwordQuestion.complete(JOptionPane.CLOSED_OPTION);
    }
    return passwordQuestion.join() == 0 ? new String(passwordField.getPassword()) : "";
  }

  @Override
  public void showAlreadyLoggedIn(final String assignedName) {
    Messages.showWarning(
        null,
        I18n.text("setup.ClientQuarantineConversation.alreadyLoggedIn.title"),
        I18n.text("setup.ClientQuarantineConversation.alreadyLoggedIn", assignedName));
  }

  @Override
  public void showInvalidPort(final int port) {
    Messages.showError(
        ui,
        I18n.text("setup.ClientModel.cannotConnect.title"),
        I18n.text("setup.Common.invalidPort", port));
  }

  @Override
  public void showLoginFailed(final String message) {
    if (hasPlayerLeft) {
      return;
    }
    Messages.showError(ui, I18n.text("setup.ClientModel.cannotConnect.title"), message);
  }

  @Override
  public void showConnectionError(final String errorMessage) {
    if (hasPlayerLeft) {
      return;
    }
    Messages.showError(
        parent,
        I18n.text("setup.ClientModel.cannotConnect.title"),
        I18n.text("setup.ClientModel.cannotConnect", errorMessage, UrlConstants.USER_GUIDE));
  }

  @Override
  public void showCannotJoinGame(final String reason) {
    SwingUtilities.invokeLater(
        () -> {
          showSelectType.run();
          Messages.showError(
              ui,
              I18n.text("setup.ClientModel.cannotConnect.title"),
              I18n.text("setup.ClientModel.cannotJoin", reason));
        });
  }

  @Override
  public void showConnectionLost(final String reason) {
    Messages.showError(
        ui,
        I18n.text("setup.ClientModel.connectionLost.title"),
        (reason.isEmpty()
                ? I18n.text("setup.ClientModel.connectionLost")
                : I18n.text("setup.ClientModel.connectionLost.reason", reason))
            + "\n\n"
            + I18n.text(
                "setup.ClientModel.connectionLost.saveCopy",
                I18n.text("setup.ClientModel.playOnFromCopy")));
  }

  @Override
  public void offerToSave(final IGame endedGame) {
    SwingUtilities.invokeLater(
        () -> {
          final boolean isSaveWanted =
              EventThreadJOptionPane.showConfirmDialog(
                  // Not 'ui': the start of the next game hides that, and its dialogs with it
                  null,
                  I18n.text(
                      "setup.ClientModel.hostEndedGame",
                      I18n.text("setup.ClientModel.playOnFromCopy")),
                  I18n.text("setup.ClientModel.hostEndedGame.title"),
                  ConfirmDialogType.YES_NO);
          if (isSaveWanted && !trySave(endedGame)) {
            offerToSave(endedGame);
          }
        });
  }

  private static boolean trySave(final IGame game) {
    try {
      return GameFileSelector.saveGame(null, game);
    } catch (final IOException | RuntimeException e) {
      log.info("Could not save the game", e);
      EventThreadJOptionPane.showMessageDialog(
          null,
          I18n.text("setup.ClientModel.cannotSave", e.getMessage()),
          I18n.text("common.error"),
          JOptionPane.ERROR_MESSAGE);
      return false;
    }
  }

  @Override
  public void showHostBotWelcome(final ChatModel chat) {
    if (chat instanceof ChatPanel chatPanel) {
      chatPanel.getChatMessagePanel().addServerMessage(I18n.text("setup.ClientModel.botWelcome"));
    }
  }

  @Override
  public void showGameLoading() {
    SwingUtilities.invokeLater(
        () -> {
          gameLoadingWindow.setVisible(true);
          gameLoadingWindow.setLocationRelativeTo(ui);
        });
  }

  @Override
  public void hideGameLoading() {
    gameLoadingWindow.doneWait();
  }

  @Override
  public void hideMainFrame() {
    SwingUtilities.invokeLater(() -> ui.setVisible(false));
  }
}
