package games.strategy.engine.framework.startup.ui.panels.main;

import static org.assertj.core.api.Assertions.assertThat;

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
}
