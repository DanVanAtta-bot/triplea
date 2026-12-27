package games.strategy.engine.framework.startup.mc;

import games.strategy.engine.chat.Chat;
import games.strategy.engine.chat.ChatMessagePanel;
import games.strategy.engine.chat.ChatPanel;
import games.strategy.engine.framework.AutoSaveFileUtils;
import games.strategy.engine.framework.GameRunner;
import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.IGame;
import games.strategy.engine.framework.LocalPlayers;
import games.strategy.engine.framework.ServerGame;
import games.strategy.engine.framework.startup.HeadedWatcherThreadMessaging;
import games.strategy.engine.framework.startup.WatcherThreadMessaging;
import games.strategy.engine.framework.startup.launcher.LaunchAction;
import games.strategy.engine.framework.startup.ui.PlayerTypes;
import games.strategy.engine.framework.startup.ui.ServerOptions;
import games.strategy.engine.framework.startup.ui.ToolPanel.Tool;
import games.strategy.engine.framework.startup.ui.panels.main.game.selector.GameSelectorModel;
import games.strategy.engine.framework.ui.MainFrame;
import games.strategy.engine.player.Player;
import games.strategy.net.Messengers;
import games.strategy.triplea.TripleAPlayer;
import games.strategy.triplea.settings.ClientSetting;
import games.strategy.triplea.ui.TripleAFrame;
import games.strategy.triplea.ui.display.TripleADisplay;
import java.awt.Component;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import org.triplea.domain.data.UserName;
import org.triplea.game.chat.ChatModel;
import org.triplea.game.client.HeadedGameRunner;
import org.triplea.sound.DefaultSoundChannel;
import org.triplea.sound.SoundPath;
import org.triplea.swing.EventThreadJOptionPane;
import org.triplea.swing.SwingComponents;
import org.triplea.util.LocalizeHtml;

/**
 * Headed and default implementation of {@link LaunchAction}. Ideally replaceable with any other
 * graphics framework.
 */
public class HeadedLaunchAction implements LaunchAction {

  private final Component ui;

  public HeadedLaunchAction(final Component ui) {
    this.ui = ui;
  }

  @Override
  public void handleGameInterruption(
      final GameSelectorModel gameSelectorModel, final ServerModel serverModel) {
    gameSelectorModel.onGameEnded();
  }

  @Override
  public void onGameInterrupt() {
    SwingComponents.setFrameFromComponentVisible(ui);
  }

  @Override
  public void onEnd(final String message) {
    SwingComponents.newMessageDialog(JOptionPane.getFrameForComponent(ui), message);
  }

  @Override
  public Collection<PlayerTypes.Type> getPlayerTypes() {
    return HeadedPlayerTypes.getPlayerTypes();
  }

  @Override
  public void startGame(
      final LocalPlayers localPlayers,
      final IGame game,
      final Set<Player> players,
      final Chat chat) {
    final TripleAFrame frame =
        TripleAFrame.create(game, localPlayers, chat, HeadedGameRunner::clientLeftGame);

    frame.getUiContext().getClipPlayer().play(SoundPath.CLIP_GAME_START);
    for (final Player player : players) {
      if (player instanceof TripleAPlayer tripleAPlayer) {
        tripleAPlayer.setFrame(frame);
      }
    }
    game.setDisplay(new TripleADisplay(frame));
    game.setSoundChannel(
        new DefaultSoundChannel(localPlayers, frame.getUiContext().getClipPlayer()));
  }

  @Override
  public Path getAutoSaveFile() {
    return getAutoSaveFileUtils()
        .getLostConnectionAutoSaveFile(LocalDateTime.now(ZoneId.systemDefault()));
  }

  @Override
  public void onLaunch(final ServerGame serverGame) {}

  @Override
  public AutoSaveFileUtils getAutoSaveFileUtils() {
    return new AutoSaveFileUtils();
  }

  @Override
  public ChatModel createChatModel(String chatName, Messengers messengers) {
    return ChatPanel.newChatPanel(messengers, chatName, ChatMessagePanel.ChatSoundProfile.GAME);
  }

  @Override
  public boolean shouldMinimizeExpensiveAiUse() {
    return false;
  }

  @Override
  public WatcherThreadMessaging createThreadMessaging() {
    return new HeadedWatcherThreadMessaging(ui);
  }

  @Override
  public void onHostingStoppedByLobby() {
    SwingUtilities.invokeLater(
        () -> {
          // first, as the host could leave the message open
          MainFrame.leaveNetworkGame();
          // still hidden if the game was running
          JOptionPane.getFrameForComponent(ui).setVisible(true);
          JOptionPane.showMessageDialog(
              JOptionPane.getFrameForComponent(ui),
              I18n.text("setup.HeadedLaunchAction.hostingStoppedByLobby"));
        });
  }

  @Override
  public Optional<ServerConnectionProps> getFallbackConnection(Runnable cancelAction) {
    final UserName userName = UserName.of(ClientSetting.playerName.getValueOrThrow());
    final Optional<ServerConnectionProps> props =
        MainFrame.ask(
            Tool.HOST,
            answer ->
                new ServerOptions(
                    userName,
                    GameRunner.PORT,
                    false,
                    options -> {
                      answer.accept(
                          ServerConnectionProps.builder()
                              .name(options.getPlayerName())
                              .port(options.getPort())
                              .password(options.getPassword())
                              .build());
                      MainFrame.closeForm();
                    },
                    MainFrame::closeForm),
            () -> {});
    props.ifPresentOrElse(
        options -> ClientSetting.playerName.setValueAndFlush(options.getName()), cancelAction);
    return props;
  }

  @Override
  public void handleError(String error) {
    SwingComponents.showError(null, I18n.text("setup.HeadedLaunchAction.connectionProblem"), error);
  }

  @Override
  public IServerStartupRemote getStartupRemote(
      IServerStartupRemote.ServerModelView serverModelView) {
    return new HeadedServerStartupRemote(serverModelView);
  }

  @Override
  public boolean promptGameStop(String status, String title, @Nullable Path mapLocation) {
    // now tell the HOST, and see if they want to continue the game.
    String displayMessage =
        mapLocation == null ? status : LocalizeHtml.localizeImgLinksInHtml(status, mapLocation);
    final String question =
        "</br><p>" + I18n.text("setup.HeadedLaunchAction.continueGame") + "</p>";
    if (displayMessage.endsWith("</body>")) {
      displayMessage =
          displayMessage.substring(0, displayMessage.length() - "</body>".length())
              + question
              + "</body>";
    } else {
      displayMessage += question;
    }
    return !EventThreadJOptionPane.showConfirmDialog(
        null,
        "<html>" + displayMessage + "</html>",
        I18n.text("setup.HeadedLaunchAction.continueGame.title", title),
        EventThreadJOptionPane.ConfirmDialogType.YES_NO);
  }

  @Override
  public PlayerTypes.Type getDefaultLocalPlayerType() {
    return HeadedPlayerTypes.HUMAN_PLAYER;
  }
}
