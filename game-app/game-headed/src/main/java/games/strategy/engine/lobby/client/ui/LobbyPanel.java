package games.strategy.engine.lobby.client.ui;

import games.strategy.engine.chat.ChatMessagePanel;
import games.strategy.engine.chat.ChatMessagePanel.ChatSoundProfile;
import games.strategy.engine.chat.ChatPlayerPanel;
import games.strategy.engine.framework.GameRunner;
import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.startup.mc.ClientModel.ClientProps;
import games.strategy.engine.framework.startup.mc.ServerConnectionProps;
import games.strategy.engine.framework.startup.ui.FormPanel;
import games.strategy.engine.framework.startup.ui.MenuPanel;
import games.strategy.engine.framework.startup.ui.ServerOptions;
import games.strategy.engine.framework.ui.Messages;
import games.strategy.engine.lobby.client.login.AccountForms;
import games.strategy.triplea.settings.ClientSetting;
import games.strategy.triplea.ui.menubar.LobbyMenu;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.Optional;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JSplitPane;
import javax.swing.SwingUtilities;
import org.triplea.http.client.web.socket.WebSocket;
import org.triplea.sound.ClipPlayer;

/**
 * The lobby, beside the main menu. The player stays in the lobby while other screens are shown,
 * until they leave it or the connection ends.
 */
public class LobbyPanel extends MenuPanel {
  private static final long serialVersionUID = -388371674076362572L;

  private final transient LobbyModel lobbyModel;
  private final transient ReconnectOverlay reconnectOverlay;
  private final transient Consumer<ServerConnectionProps> hostGame;
  private final transient Runnable onLeft;
  private final LobbyGamePanel gamePanel;
  private final ChatMessagePanel chatMessagePanel;
  private final JSplitPane mainSplit;
  private boolean left;

  /**
   * @param hostGame Hosts a game that this lobby lists.
   * @param joinGame Joins the game of a host.
   * @param onLeft Runs once the player is no longer in the lobby.
   */
  public LobbyPanel(
      final JFrame parent,
      final LobbyModel lobbyModel,
      final Consumer<ServerConnectionProps> hostGame,
      final Consumer<ClientProps> joinGame,
      final Runnable onLeft) {
    this.hostGame = hostGame;
    this.lobbyModel = lobbyModel;
    this.onLeft = onLeft;
    setBorder(BorderFactory.createEmptyBorder());

    final var loginResult = lobbyModel.getLoginResult();
    final var connection = lobbyModel.getConnection();

    add(
        new LobbyMenu(
            parent,
            loginResult,
            connection,
            new AccountForms(connection, this::showForm, this::closeForm),
            this::leave),
        BorderLayout.NORTH);
    connection.addConnectionClosedListener(() -> SwingUtilities.invokeLater(this::leave));
    final var gameListingModel = lobbyModel.getGameListingModel();
    reconnectOverlay = new ReconnectOverlay(parent, this::leave);
    connection.addReconnectionListener(
        new WebSocket.ReconnectionHandler() {
          @Override
          public void onReconnecting(final int attempt) {
            reconnectOverlay.show(attempt);
          }

          @Override
          public void onReconnected() {
            gameListingModel.refresh();
            reconnectOverlay.dismiss();
          }
        });
    connection.addConnectionTerminatedListener(
        reason ->
            SwingUtilities.invokeLater(
                () -> {
                  reconnectOverlay.dismiss();
                  leave();
                  Messages.showError(
                      null,
                      I18n.text("lobby.LobbyPanel.connectionClosed.title"),
                      I18n.text("lobby.LobbyPanel.connectionClosed", reason));
                }));

    chatMessagePanel =
        new ChatMessagePanel(lobbyModel.getChat(), ChatSoundProfile.LOBBY, new ClipPlayer());
    Optional.ofNullable(loginResult.getLoginMessage())
        // the server sends its line breaks escaped
        .map(message -> message.replace("\\n", "\n"))
        .ifPresent(chatMessagePanel::addServerMessage);

    final ChatPlayerPanel chatPlayers = new ChatPlayerPanel(lobbyModel.getChat());
    chatPlayers.setPreferredSize(new Dimension(200, 300));
    chatPlayers.addActionFactory(
        clickedChatter ->
            LobbyPlayerActions.buildFor(parent, loginResult, clickedChatter, connection));

    final var tableModel = new LobbyGameTableModel(loginResult.isModerator(), gameListingModel);
    gamePanel =
        new LobbyGamePanel(
            parent, loginResult, tableModel, gameListingModel, this::showHostOptions, joinGame);

    // small enough for the smallest main window; the split panes hand out the rest
    gamePanel.setPreferredSize(new Dimension(300, 100));
    chatMessagePanel.setPreferredSize(new Dimension(300, 200));
    final JSplitPane leftSplit =
        new JSplitPane(JSplitPane.VERTICAL_SPLIT, gamePanel, chatMessagePanel);
    leftSplit.setResizeWeight(0.5);
    mainSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftSplit, chatPlayers);
    mainSplit.setResizeWeight(1);
    add(mainSplit, BorderLayout.CENTER);
  }

  @Override
  public void addNotify() {
    super.addNotify();
    SwingUtilities.invokeLater(chatMessagePanel::requestFocusInWindow);
  }

  /** A player is in one game at a time, so a game must be left before the next one. */
  public void setGameState(final boolean isConnecting, final boolean isInGame) {
    gamePanel.setGameState(isConnecting, isInGame);
  }

  private void showHostOptions() {
    final ServerOptions form =
        new ServerOptions(
            lobbyModel.getLoginResult().getUsername(),
            GameRunner.PORT,
            true,
            options -> {
              closeForm();
              hostGame.accept(
                  ServerConnectionProps.builder()
                      .name(options.getPlayerName())
                      .port(options.getPort())
                      .password(options.getPassword())
                      .lobbyUri(ClientSetting.lobbyUri.getValueOrThrow())
                      .comments(options.getComments())
                      .build());
            },
            this::closeForm);
    showForm(form);
  }

  private void showForm(final FormPanel form) {
    form.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));
    showContent(form);
  }

  private void closeForm() {
    showContent(mainSplit);
  }

  private void showContent(final JComponent content) {
    remove(((BorderLayout) getLayout()).getLayoutComponent(BorderLayout.CENTER));
    add(content, BorderLayout.CENTER);
    revalidate();
    repaint();
  }

  private void leave() {
    // closing the connection leads here again
    if (left) {
      return;
    }
    left = true;
    reconnectOverlay.dismiss();
    lobbyModel.shutdown();
    onLeft.run();
  }
}
