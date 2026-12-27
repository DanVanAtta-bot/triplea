package games.strategy.engine.framework.startup.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import games.strategy.engine.framework.startup.mc.ServerModel;
import games.strategy.engine.framework.startup.ui.panels.main.game.selector.GameSelectorModel;
import games.strategy.net.IServerMessenger;
import games.strategy.net.Node;
import games.strategy.triplea.settings.ClientSetting;
import java.awt.Container;
import java.net.InetAddress;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import javax.swing.JButton;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sonatype.goodies.prefs.memory.MemoryPreferences;
import org.triplea.swing.SwingAction;

class ServerSetupPanelTest {
  private final ServerModel model = mock(ServerModel.class);

  @BeforeEach
  void setUp() {
    ClientSetting.setPreferences(new MemoryPreferences());
  }

  @AfterEach
  void tearDown() {
    ClientSetting.resetPreferences();
  }

  @Test
  void hostCanTakeUnassignedNationWhenNamedLikeThePlaceholder() throws Exception {
    final Map<String, String> playersToNodes = new HashMap<>();
    playersToNodes.put("Germans", null);

    clickOnlyPlayButton("Play", "-", playersToNodes);

    verify(model).takePlayer("Germans");
  }

  @Test
  void hostCanReleaseOwnNation() throws Exception {
    clickOnlyPlayButton("Don't Play", "host", Map.of("Germans", "host"));

    verify(model).releasePlayer("Germans");
  }

  @Test
  void hostCanTakeNationFromSomeoneElse() throws Exception {
    clickOnlyPlayButton("Play", "host", Map.of("Germans", "guest"));

    verify(model).takePlayer("Germans");
  }

  private void clickOnlyPlayButton(
      final String text, final String hostName, final Map<String, String> playersToNodes)
      throws Exception {
    final IServerMessenger messenger = mock(IServerMessenger.class);
    when(messenger.getLocalNode())
        .thenReturn(new Node(hostName, InetAddress.getLoopbackAddress(), 3300));
    when(messenger.getHostingAddress()).thenCallRealMethod();
    when(model.getMessenger()).thenReturn(messenger);
    when(model.getPlayerNamesAndAlliancesInTurnOrder())
        .thenReturn(Map.of("Germans", List.of("Axis")));
    when(model.getPlayersToNodeListing()).thenReturn(playersToNodes);
    when(model.getPlayersEnabledListing()).thenReturn(Map.of("Germans", true));
    SwingAction.invokeAndWait(
        () ->
            buttons(new ServerSetupPanel(model, new GameSelectorModel()))
                .filter(button -> List.of("Play", "Don't Play").contains(button.getText()))
                .peek(button -> assertThat(button.getText()).isEqualTo(text))
                .forEach(JButton::doClick));
  }

  private static Stream<JButton> buttons(final Container container) {
    return Stream.of(container.getComponents())
        .flatMap(
            component ->
                component instanceof JButton button
                    ? Stream.of(button)
                    : component instanceof Container child ? buttons(child) : Stream.empty());
  }
}
