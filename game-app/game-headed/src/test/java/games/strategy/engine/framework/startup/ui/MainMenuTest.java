package games.strategy.engine.framework.startup.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import games.strategy.engine.framework.startup.ui.panels.main.HeadedServerSetupModel;
import java.awt.BorderLayout;
import javax.swing.JButton;
import org.junit.jupiter.api.Test;

class MainMenuTest {
  private final HeadedServerSetupModel model = mock(HeadedServerSetupModel.class);
  private final MainMenu menu = new MainMenu(model, () -> {});
  private final JButton logo =
      (JButton) ((BorderLayout) menu.getLayout()).getLayoutComponent(BorderLayout.NORTH);

  @Test
  void logoLeadsToTheWelcomeScreen() {
    showScreen(mock(LocalSetupPanel.class));

    logo.doClick();

    verify(model).showSelectType();
  }

  @Test
  void logoKeepsTheWelcomeScreenThatIsShown() {
    showScreen(mock(MetaSetupPanel.class));

    logo.doClick();

    verify(model, never()).showSelectType();
  }

  @Test
  void logoDoesNotEndNetworkGame() {
    when(model.isInNetworkGame()).thenReturn(true);
    showScreen(mock(SetupPanel.class));

    logo.doClick();

    assertThat(logo.isEnabled()).isFalse();
    verify(model, never()).showSelectType();
  }

  private void showScreen(final SetupPanel screen) {
    when(model.getPanel()).thenReturn(screen);
    menu.showCurrent(screen);
  }
}
