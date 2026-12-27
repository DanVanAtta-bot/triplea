package games.strategy.engine.framework.startup.ui;

import java.util.List;

/** The welcome screen: empty beside the {@link MainMenu}, until a way to play is chosen. */
public class MetaSetupPanel extends MenuPanel {
  private static final long serialVersionUID = 3926503672972937677L;

  public MetaSetupPanel() {
    super(List.of(), List.of());
  }
}
