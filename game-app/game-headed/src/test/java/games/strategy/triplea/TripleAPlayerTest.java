package games.strategy.triplea;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import games.strategy.engine.player.PlayerBridge;
import games.strategy.triplea.delegate.remote.IMoveDelegate;
import games.strategy.triplea.ui.TripleAFrame;
import javax.swing.DefaultButtonModel;
import org.junit.jupiter.api.Test;
import org.mockito.MockMakers;

final class TripleAPlayerTest {

  @Test
  void stepWhoseDelegateHasAnotherTypeIsReportedWithStepAndDelegate() {
    final IMoveDelegate moveDelegate = mock(IMoveDelegate.class);
    final PlayerBridge bridge = mock(PlayerBridge.class);
    when(bridge.getRemoteDelegate()).thenReturn(moveDelegate);
    when(bridge.getStepName()).thenReturn("russianBattle");
    // the default mock maker cannot mock a final class
    final TripleAFrame frame =
        mock(TripleAFrame.class, withSettings().mockMaker(MockMakers.INLINE));
    when(frame.getEditModeButtonModel()).thenReturn(new DefaultButtonModel());
    final TripleAPlayer player = new TripleAPlayer("Russians", "Human", false);
    player.initialize(bridge, null);
    player.setFrame(frame);

    assertThatThrownBy(() -> player.start("russianBattle"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage(
            "PlayerBridge step name: russianBattle, Remote class name: " + moveDelegate.getClass())
        .hasCauseInstanceOf(ClassCastException.class);
  }
}
