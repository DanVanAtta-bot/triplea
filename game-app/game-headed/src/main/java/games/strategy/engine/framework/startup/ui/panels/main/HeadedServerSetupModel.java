package games.strategy.engine.framework.startup.ui.panels.main;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Preconditions;
import games.strategy.engine.data.properties.GameProperties;
import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.startup.login.ClientLoginValidator;
import games.strategy.engine.framework.startup.mc.ClientModel;
import games.strategy.engine.framework.startup.mc.ClientModel.ClientProps;
import games.strategy.engine.framework.startup.mc.HeadedClientModelUi;
import games.strategy.engine.framework.startup.mc.HeadedLaunchAction;
import games.strategy.engine.framework.startup.mc.HeadedPlayerTypes;
import games.strategy.engine.framework.startup.mc.ServerConnectionProps;
import games.strategy.engine.framework.startup.mc.ServerModel;
import games.strategy.engine.framework.startup.ui.ClientSetupPanel;
import games.strategy.engine.framework.startup.ui.LocalSetupPanel;
import games.strategy.engine.framework.startup.ui.MetaSetupPanel;
import games.strategy.engine.framework.startup.ui.ServerSetupPanel;
import games.strategy.engine.framework.startup.ui.SetupPanel;
import games.strategy.engine.framework.startup.ui.ToolPanel;
import games.strategy.engine.framework.startup.ui.ToolPanel.Tool;
import games.strategy.engine.framework.startup.ui.panels.main.game.selector.GameSelectorModel;
import games.strategy.engine.framework.startup.ui.posted.game.pbem.PbemSetupPanel;
import games.strategy.engine.framework.startup.ui.posted.game.pbf.PbfSetupPanel;
import games.strategy.engine.framework.ui.MainFrame;
import games.strategy.engine.framework.ui.Messages;
import games.strategy.engine.lobby.client.login.LobbyLogin;
import games.strategy.engine.lobby.client.login.LoginResult;
import games.strategy.engine.lobby.client.ui.LobbyModel;
import games.strategy.engine.lobby.client.ui.LobbyPanel;
import games.strategy.engine.posted.game.pbem.IEmailSender;
import games.strategy.engine.posted.game.pbf.IForumPoster;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.triplea.game.client.HeadedGameRunner;
import org.triplea.java.ThreadRunner;
import org.triplea.java.concurrency.AsyncRunner;

/** This class provides a way to switch between different ISetupPanel displays. */
@RequiredArgsConstructor
@Slf4j
public class HeadedServerSetupModel {
  @Getter protected final GameSelectorModel gameSelectorModel;
  @Getter protected SetupPanel panel = null;

  /** Shows the screen the current one was reached from; absent on the welcome screen. */
  @Nullable private Runnable backAction;

  /** Kept behind a tool or the lobby, so that the players chosen in it survive a look at those. */
  @Nullable private LocalSetupPanel localPanelAside;

  /** Present from the login on until the player leaves the lobby, also behind other screens. */
  @Nullable private LobbyPanel lobby;

  /** Present while the player hosts or has joined a game, also behind other screens. */
  @Nullable private SetupPanel networkGame;

  /** Whether a game from the lobby is being hosted or joined, which takes a moment. */
  private boolean isConnecting;

  @Setter private Consumer<SetupPanel> panelChangeListener;
  @Getter @Setter private JFrame ui;

  /**
   * Leaves the network game, if the player is in one. Then shows the lobby if they are still in it
   * after such a game, else the welcome screen.
   */
  public void showSelectType() {
    final SetupPanel leftGame = networkGame;
    networkGame = null;
    if (leftGame != null && leftGame != panel) {
      leftGame.cancel();
    }
    setGameTypePanel(
        leftGame != null && lobby != null ? lobby : new MetaSetupPanel(this::continueGame), null);
  }

  private void continueGame(final Path save) {
    if (!MainFrame.openSaveFile(save)) {
      return;
    }
    final GameProperties properties = gameSelectorModel.getGameData().getProperties();
    if (!properties.get(IForumPoster.NAME, "").isEmpty()) {
      showPbf();
    } else if (!properties.get(IEmailSender.SUBJECT, "").isEmpty()) {
      showPbem();
    } else {
      showLocal();
    }
  }

  public void showLocal() {
    setGameTypePanel(
        localPanelAside == null ? new LocalSetupPanel(gameSelectorModel) : localPanelAside,
        this::showSelectType);
  }

  public void showPbf() {
    setGameTypePanel(new PbfSetupPanel(gameSelectorModel), this::showSelectType);
  }

  public void showPbem() {
    setGameTypePanel(new PbemSetupPanel(gameSelectorModel), this::showSelectType);
  }

  /** False while the main window is hidden, eg during a game. */
  public boolean canShowTools() {
    return ui != null && ui.isVisible();
  }

  public void showTool(final Tool tool, final JComponent content, final Runnable onLeave) {
    setGameTypePanel(new ToolPanel(tool, content, onLeave), null);
  }

  public Optional<Runnable> getBackAction() {
    return Optional.ofNullable(backAction);
  }

  /** Asks how to host, starts hosting, and shows the screen that waits for the other players. */
  public ServerModel showServer() {
    return host(ServerModel::initialize);
  }

  private void hostLobbyGame(final ServerConnectionProps props) {
    setConnecting(true);
    ThreadRunner.runInNewThread(() -> host(serverModel -> serverModel.initialize(props)));
  }

  private ServerModel host(final Predicate<ServerModel> startHosting) {
    final ServerModel serverModel = new ServerModel(gameSelectorModel, new HeadedLaunchAction(ui));
    boolean isHosting = false;
    try {
      isHosting = startHosting.test(serverModel);
    } catch (final RuntimeException e) {
      serverModel.cancel();
      throw e;
    } finally {
      if (!isHosting) {
        SwingUtilities.invokeLater(() -> setConnecting(false));
      }
    }
    if (isHosting) {
      onServerMessengerCreated(serverModel);
    }
    return serverModel;
  }

  private void onServerMessengerCreated(final ServerModel serverModel) {
    final char[] password = serverModel.getConnectionProps().getPassword();
    serverModel
        .getMessenger()
        .setLoginValidator(
            ClientLoginValidator.builder()
                .password(password == null ? null : String.valueOf(password))
                .serverMessenger(serverModel.getMessenger())
                .build());

    SwingUtilities.invokeLater(
        () -> showNetworkGame(new ServerSetupPanel(serverModel, gameSelectorModel)));
  }

  /** Asks for the address of a host, connects to it, and shows the screen to pick sides on. */
  public void showClient() {
    join(ClientModel::createClientMessenger);
  }

  private void joinLobbyGame(final ClientProps props) {
    setConnecting(true);
    ThreadRunner.runInNewThread(
        () -> join(clientModel -> clientModel.createClientMessenger(props)));
  }

  private void join(final Predicate<ClientModel> connect) {
    Preconditions.checkState(!SwingUtilities.isEventDispatchThread());
    final HeadedClientModelUi modelUi = new HeadedClientModelUi(ui, this::showSelectType);
    final ClientModel model =
        new ClientModel(
            gameSelectorModel,
            modelUi,
            new HeadedLaunchAction(ui),
            HeadedGameRunner::showMainFrame,
            HeadedGameRunner::clientLeftGame,
            HeadedPlayerTypes.CLIENT_PLAYER);
    modelUi.setOnPlayerLeft(model::cancel);
    boolean isConnected = false;
    try {
      isConnected = connect.test(model);
    } finally {
      if (!isConnected) {
        if (!modelUi.hasPlayerLeft()) {
          model.cancel();
        }
        SwingUtilities.invokeLater(
            () -> {
              setConnecting(false);
              modelUi.closeForm();
            });
      }
    }
    if (isConnected) {
      SwingUtilities.invokeLater(
          () -> {
            if (modelUi.hasPlayerLeft()) {
              AsyncRunner.runAsync(model::cancel)
                  .exceptionally(e -> log.warn("Could not leave the game", e));
            } else {
              modelUi.endForm();
              showNetworkGame(new ClientSetupPanel(model));
            }
          });
    }
  }

  @VisibleForTesting
  void showNetworkGame(final SetupPanel panel) {
    isConnecting = false;
    networkGame = panel;
    returnToNetworkGame();
  }

  /** Shows the network game that the player is in, eg after a look at the lobby. */
  public void returnToNetworkGame() {
    setGameTypePanel(networkGame, this::showSelectType);
  }

  /** Whether the player hosts or has joined a game. */
  public boolean hasNetworkGame() {
    return networkGame != null;
  }

  /** As {@link #hasNetworkGame}, or is about to. */
  public boolean isInNetworkGame() {
    return networkGame != null || isConnecting;
  }

  private void setConnecting(final boolean isConnecting) {
    if (this.isConnecting != isConnecting) {
      this.isConnecting = isConnecting;
      refresh();
    }
  }

  /** Brings the main menu and the lobby up to date with what the player can do now. */
  private void refresh() {
    if (lobby != null) {
      lobby.setGameState(isConnecting, networkGame != null);
    }
    Optional.ofNullable(panelChangeListener).ifPresent(listener -> listener.accept(panel));
  }

  private void setGameTypePanel(final SetupPanel panel, @Nullable final Runnable backAction) {
    final boolean isAside = panel instanceof ToolPanel || panel instanceof LobbyPanel;
    if (isAside && this.panel instanceof LocalSetupPanel localPanel) {
      localPanelAside = localPanel;
    }
    if (this.panel != null && this.panel != localPanelAside && this.panel != networkGame) {
      this.panel.cancel();
    }
    if (localPanelAside != null && !isAside) {
      if (panel != localPanelAside) {
        localPanelAside.cancel();
      }
      localPanelAside = null;
    }
    this.panel = panel;
    this.backAction = backAction;
    refresh();
  }

  /** Shows the lobby, or first the login if the player isn't in it. */
  public void login() {
    if (lobby != null) {
      setGameTypePanel(lobby, null);
      return;
    }
    new LobbyLogin(
            (form, onLeave) -> showTool(Tool.LOGIN, form, onLeave),
            loginResult -> {
              lobby = newLobby(loginResult);
              setGameTypePanel(lobby, null);
            },
            this::closeLobbyScreen)
        .start();
  }

  private LobbyPanel newLobby(final LoginResult loginResult) {
    return new LobbyPanel(
        ui,
        new LobbyModel(
            loginResult,
            error ->
                Messages.showError(
                    null, I18n.text("setup.HeadedServerSetupModel.lobbyError"), error)),
        this::hostLobbyGame,
        this::joinLobbyGame,
        this::onLobbyLeft);
  }

  private void onLobbyLeft() {
    final boolean lobbyIsShown = panel == lobby;
    lobby = null;
    if (!lobbyIsShown) {
      // the main menu no longer leads to the lobby
      refresh();
    } else {
      closeLobbyScreen();
    }
  }

  private void closeLobbyScreen() {
    if (networkGame != null) {
      returnToNetworkGame();
    } else {
      showSelectType();
    }
  }

  public boolean isInLobby() {
    return lobby != null;
  }
}
