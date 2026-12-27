package games.strategy.triplea.ui.menubar;

import games.strategy.engine.framework.I18n;
import games.strategy.engine.lobby.client.login.AccountForms;
import games.strategy.engine.lobby.client.login.LoginResult;
import games.strategy.engine.lobby.moderator.toolbox.ToolBoxWindow;
import games.strategy.triplea.UrlConstants;
import games.strategy.triplea.settings.BooleanClientSettingPersistence;
import games.strategy.triplea.settings.ClientSetting;
import javax.swing.Box;
import javax.swing.JFrame;
import javax.swing.JMenuBar;
import org.triplea.awt.OpenFileUtility;
import org.triplea.domain.data.SystemIdLoader;
import org.triplea.http.client.ClientIdentifiers;
import org.triplea.http.client.maps.admin.MapTagAdminClient;
import org.triplea.http.client.maps.listing.MapsClient;
import org.triplea.http.client.web.socket.client.connections.PlayerToLobbyConnection;
import org.triplea.sound.SoundOptions;
import org.triplea.swing.JButtonBuilder;
import org.triplea.swing.JMenuBuilder;
import org.triplea.swing.JMenuItemCheckBoxBuilder;
import org.triplea.swing.key.binding.KeyCode;

/** The lobby client menu bar. */
public final class LobbyMenu extends JMenuBar {
  private static final long serialVersionUID = 4980621864542042057L;

  public LobbyMenu(
      final JFrame frame,
      final LoginResult loginResult,
      final PlayerToLobbyConnection playerToLobbyConnection,
      final AccountForms accountForms,
      final Runnable leaveLobby) {
    if (!loginResult.isAnonymousLogin()) {
      add(
          new JMenuBuilder(I18n.text("game.LobbyMenu.account"), KeyCode.A)
              .addMenuItem(
                  I18n.text("game.LobbyMenu.updateEmail"), KeyCode.E, accountForms::changeEmail)
              .addMenuItem(
                  I18n.text("game.LobbyMenu.updatePassword"),
                  KeyCode.P,
                  accountForms::changePassword)
              .build());
    }

    if (loginResult.isModerator()) {
      ClientIdentifiers clientIdentifiers =
          ClientIdentifiers.builder()
              .systemId(SystemIdLoader.load().getValue())
              .apiKey(loginResult.getApiKey().getValue())
              .build();
      add(
          new JMenuBuilder(I18n.text("game.LobbyMenu.admin"), KeyCode.M)
              .addMenuItem(
                  I18n.text("game.LobbyMenu.openToolbox"),
                  KeyCode.T,
                  () ->
                      ToolBoxWindow.showWindow(
                          frame,
                          playerToLobbyConnection.getHttpModeratorToolboxClient(),
                          MapsClient.newClient(
                              ClientSetting.lobbyUri.getValueOrThrow(), clientIdentifiers),
                          MapTagAdminClient.newClient(
                              ClientSetting.lobbyUri.getValueOrThrow(), clientIdentifiers)))
              .build());
    }

    add(
        new JMenuBuilder(I18n.text("game.LobbyMenu.settings"), KeyCode.S)
            .addMenuItem(SoundOptions.buildGlobalSoundSwitchMenuItem())
            .addMenuItem(SoundOptions.buildSoundOptionsMenuItem())
            .addMenuItem(
                new JMenuItemCheckBoxBuilder(I18n.text("game.LobbyMenu.showChatTimes"), KeyCode.C)
                    .bindSetting(
                        new BooleanClientSettingPersistence(ClientSetting.showChatTimeSettings))
                    .build())
            .build());

    add(
        new JMenuBuilder(I18n.text("common.help"), KeyCode.H)
            .addMenuItem(
                I18n.text("game.LobbyMenu.userGuide"),
                KeyCode.U,
                () -> OpenFileUtility.openUrl(frame, UrlConstants.USER_GUIDE))
            .addMenuItem(
                I18n.text("game.LobbyMenu.viewForums"),
                KeyCode.F,
                () -> OpenFileUtility.openUrl(frame, UrlConstants.TRIPLEA_FORUM))
            .addMenuItem(
                I18n.text("game.LobbyMenu.sendBugReport"),
                KeyCode.B,
                () -> OpenFileUtility.openUrl(frame, UrlConstants.GITHUB_ISSUES))
            .build());

    add(Box.createHorizontalGlue());
    add(new JButtonBuilder(I18n.text("lobby.LobbyPanel.leave")).actionListener(leaveLobby).build());
  }
}
