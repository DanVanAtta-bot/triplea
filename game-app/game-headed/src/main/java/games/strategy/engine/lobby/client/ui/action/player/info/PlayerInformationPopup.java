package games.strategy.engine.lobby.client.ui.action.player.info;

import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.ui.Messages;
import java.awt.Dimension;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import lombok.experimental.UtilityClass;
import org.triplea.domain.data.UserName;
import org.triplea.http.client.lobby.moderator.PlayerSummary;
import org.triplea.swing.JTabbedPaneBuilder;
import org.triplea.swing.jpanel.JPanelBuilder;

@UtilityClass
class PlayerInformationPopup {

  void showPopup(
      final JFrame parent, final UserName playerName, final PlayerSummary playerSummary) {
    SwingUtilities.invokeLater(
        () ->
            Messages.showText(
                parent,
                I18n.text("lobby.PlayerInformationPopup.title", playerName.getValue()),
                buildContentPanel(playerSummary)));
  }

  private JPanel buildContentPanel(final PlayerSummary playerSummary) {
    final JTabbedPaneBuilder tabbedPaneBuilder = new JTabbedPaneBuilder();

    final var playerGamesTab = new PlayerGamesTab(playerSummary);
    tabbedPaneBuilder.addTab(playerGamesTab.getTabTitle(), playerGamesTab.getTabContents());

    // Only moderators receive aliases and ban information back from the server.
    // If we get that information, build the tabs for it, otherwise skip.
    if (playerSummary.getAliases() != null && playerSummary.getBans() != null) {
      final var playerAliasesTab = new PlayerAliasesTab(playerSummary);
      final var playerBansTab = new PlayerBansTab(playerSummary);

      tabbedPaneBuilder
          .addTab(playerAliasesTab.getTabTitle(), playerAliasesTab.getTabContents())
          .addTab(playerBansTab.getTabTitle(), playerBansTab.getTabContents());
    }

    final JTabbedPane tabs = tabbedPaneBuilder.build();
    // the tables ask for much more
    tabs.setPreferredSize(new Dimension(600, 160));
    return new JPanelBuilder()
        .borderLayout()
        .addNorth(PlayerInfoSummaryTextArea.buildPlayerInfoSummary(playerSummary))
        .addCenter(tabs)
        .build();
  }
}
