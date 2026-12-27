package games.strategy.engine.framework.startup.ui.panels.main;

import static games.strategy.engine.framework.CliProperties.SERVER_PASSWORD;

import com.google.common.base.Preconditions;
import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.startup.login.ClientLoginValidator;
import games.strategy.engine.framework.startup.mc.ClientModel;
import games.strategy.engine.framework.startup.mc.HeadedClientModelUi;
import games.strategy.engine.framework.startup.mc.HeadedLaunchAction;
import games.strategy.engine.framework.startup.mc.HeadedPlayerTypes;
import games.strategy.engine.framework.startup.mc.ServerModel;
import games.strategy.engine.framework.startup.ui.ClientSetupPanel;
import games.strategy.engine.framework.startup.ui.LocalSetupPanel;
import games.strategy.engine.framework.startup.ui.MetaSetupPanel;
import games.strategy.engine.framework.startup.ui.RecentSaves.RecentSave;
import games.strategy.engine.framework.startup.ui.ServerSetupPanel;
import games.strategy.engine.framework.startup.ui.SetupPanel;
import games.strategy.engine.framework.startup.ui.ToolPanel;
import games.strategy.engine.framework.startup.ui.ToolPanel.Tool;
import games.strategy.engine.framework.startup.ui.panels.main.game.selector.GameSelectorModel;
import games.strategy.engine.framework.startup.ui.posted.game.pbem.PbemSetupPanel;
import games.strategy.engine.framework.startup.ui.posted.game.pbf.PbfSetupPanel;
import games.strategy.engine.framework.ui.MainFrame;
import games.strategy.engine.lobby.client.login.LobbyLogin;
import games.strategy.engine.lobby.client.login.LoginResult;
import games.strategy.engine.lobby.client.ui.LobbyModel;
import games.strategy.engine.lobby.client.ui.LobbyPanel;
import java.util.Optional;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.triplea.game.client.HeadedGameRunner;
import org.triplea.java.concurrency.AsyncRunner;
import org.triplea.swing.SwingComponents;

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

  @Setter private Consumer<SetupPanel> panelChangeListener;
  @Getter @Setter private JFrame ui;

  public void showSelectType() {
    setGameTypePanel(new MetaSetupPanel(this::continueGame), null);
  }

  private void continueGame(final RecentSave save) {
    if (MainFrame.openSaveFile(save.file().path())) {
      switch (save.content().wayToPlay()) {
        case FORUM -> showPbf();
        case EMAIL -> showPbem();
        case LOCAL -> showLocal();
      }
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

  /** Whether a tool can take the place of the current screen without ending a network game. */
  public boolean canShowTools() {
    return ui != null && ui.isVisible() && (panel == null || panel.getChatModel() == null);
  }

  public void showTool(final Tool tool, final JComponent content, final Runnable onLeave) {
    setGameTypePanel(new ToolPanel(tool, content, onLeave), null);
  }

  public Optional<Runnable> getBackAction() {
    return Optional.ofNullable(backAction);
  }

  /**
   * Starts the game server and then displays the game start screen, awaiting remote game clients.
   */
  public ServerModel showServer() {
    final ServerModel serverModel = new ServerModel(gameSelectorModel, new HeadedLaunchAction(ui));
    if (serverModel.initialize()) {
      onServerMessengerCreated(serverModel);
    }
    return serverModel;
  }

  private void onServerMessengerCreated(final ServerModel serverModel) {

    serverModel
        .getMessenger()
        .setLoginValidator(
            ClientLoginValidator.builder()
                .password(System.getProperty(SERVER_PASSWORD))
                .serverMessenger(serverModel.getMessenger())
                .build());

    SwingUtilities.invokeLater(
        () ->
            setGameTypePanel(
                new ServerSetupPanel(serverModel, gameSelectorModel), this::showSelectType));
  }

  /**
   * A method that establishes a connection to a remote game and displays the game start screen
   * after the connection was successfully established.
   */
  public void showClient() {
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
    final boolean isConnected = model.createClientMessenger();
    if (!isConnected && !modelUi.hasPlayerLeft()) {
      model.cancel();
    }
    SwingUtilities.invokeLater(
        () -> {
          if (!isConnected) {
            modelUi.closeForm();
          } else if (modelUi.hasPlayerLeft()) {
            AsyncRunner.runAsync(model::cancel)
                .exceptionally(e -> log.warn("Could not leave the game", e));
          } else {
            modelUi.endForm();
            setGameTypePanel(new ClientSetupPanel(model), this::showSelectType);
          }
        });
  }

  private void setGameTypePanel(final SetupPanel panel, @Nullable final Runnable backAction) {
    final boolean isAside = panel instanceof ToolPanel || panel instanceof LobbyPanel;
    if (isAside && this.panel instanceof LocalSetupPanel localPanel) {
      localPanelAside = localPanel;
    }
    if (this.panel != null && this.panel != localPanelAside) {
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

    Optional.ofNullable(panelChangeListener).ifPresent(listener -> listener.accept(panel));
  }

  /** Shows the lobby, or first the login if the player isn't in it. */
  public void login() {
    if (lobby != null) {
      setGameTypePanel(lobby, null);
      return;
    }
    new LobbyLogin(
            ui,
            (form, onLeave) -> showTool(Tool.LOGIN, form, onLeave),
            loginResult -> {
              lobby = newLobby(loginResult);
              setGameTypePanel(lobby, null);
            },
            this::showSelectType)
        .start();
  }

  private LobbyPanel newLobby(final LoginResult loginResult) {
    return new LobbyPanel(
        ui,
        new LobbyModel(
            loginResult,
            error ->
                SwingComponents.showError(
                    null, I18n.text("setup.HeadedServerSetupModel.lobbyError"), error)),
        this::onLobbyLeft);
  }

  private void onLobbyLeft() {
    final boolean lobbyIsShown = panel == lobby;
    lobby = null;
    if (lobbyIsShown) {
      showSelectType();
    } else {
      // the main menu no longer leads to the lobby
      Optional.ofNullable(panelChangeListener).ifPresent(listener -> listener.accept(panel));
    }
  }

  public boolean isInLobby() {
    return lobby != null;
  }
}
