package games.strategy.engine.framework.startup.ui.panels.main;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import games.strategy.engine.framework.startup.ui.LocalSetupPanel;
import games.strategy.engine.framework.startup.ui.SetupPanel;
import games.strategy.engine.framework.startup.ui.ToolPanel.Tool;
import games.strategy.engine.framework.startup.ui.panels.main.game.selector.GameSelectorModel;
import games.strategy.triplea.settings.AbstractClientSettingTestCase;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JPanel;
import org.junit.jupiter.api.Test;

final class HeadedServerSetupModelTest extends AbstractClientSettingTestCase {
  private final GameSelectorModel gameSelectorModel = new GameSelectorModel();
  private final HeadedServerSetupModel model = new HeadedServerSetupModel(gameSelectorModel);

  @Test
  void singleplayerKeepsItsScreenWhileToolsAreShown() {
    model.showLocal();
    final SetupPanel local = model.getPanel();

    model.showTool(Tool.PREFERENCES, new JPanel(), () -> {});
    model.showTool(Tool.MAPS, new JPanel(), () -> {});
    model.showLocal();

    assertThat(model.getPanel()).isSameAs(local);
    assertThat(gameSelectorModel.countObservers()).as("still follows the chosen game").isEqualTo(1);
  }

  @Test
  void singleplayerStartsAfreshOnceTheWelcomeScreenWasShown() {
    model.showLocal();
    final SetupPanel local = model.getPanel();

    model.showTool(Tool.PREFERENCES, new JPanel(), () -> {});
    model.showSelectType();
    assertThat(gameSelectorModel.countObservers()).as("the old screen is let go").isZero();
    model.showLocal();

    assertThat(model.getPanel()).isInstanceOf(LocalSetupPanel.class).isNotSameAs(local);
  }

  @Test
  void leavingToolRunsItsLeaveActionOnce() {
    final List<Tool> left = new ArrayList<>();

    model.showTool(Tool.MAPS, new JPanel(), () -> left.add(Tool.MAPS));
    assertThat(left).isEmpty();
    model.showLocal();
    model.showSelectType();

    assertThat(left).containsExactly(Tool.MAPS);
  }

  @Test
  void networkGameGoesOnBehindOtherScreensUntilThePlayerLeaves() {
    final SetupPanel game = mock(SetupPanel.class);
    model.showNetworkGame(game);

    model.showTool(Tool.PREFERENCES, new JPanel(), () -> {});
    verify(game, never()).cancel();
    assertThat(model.isInNetworkGame()).isTrue();

    model.returnToNetworkGame();
    assertThat(model.getPanel()).isSameAs(game);

    model.showTool(Tool.MAPS, new JPanel(), () -> {});
    model.showSelectType();
    verify(game).cancel();
    assertThat(model.isInNetworkGame()).isFalse();
  }
}
