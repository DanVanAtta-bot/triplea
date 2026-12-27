package games.strategy.engine.framework.startup.ui;

import java.awt.BorderLayout;
import java.util.List;
import javax.swing.JComponent;
import lombok.Getter;

/** Shows a tool, eg the engine preferences, beside the {@link MainMenu}. */
public class ToolPanel extends MenuPanel {
  private static final long serialVersionUID = 8129347756102938475L;

  /** The tools with a screen of their own, each opened by an entry of the main menu. */
  public enum Tool {
    MAPS,
    PREFERENCES,
    MAP_CREATOR,
    UPDATES,
    USER_GUIDE
  }

  @Getter private final Tool tool;
  private final transient Runnable onLeave;

  /**
   * @param onLeave Runs when another screen takes this one's place.
   */
  public ToolPanel(final Tool tool, final JComponent content, final Runnable onLeave) {
    super(List.of(), List.of());
    this.tool = tool;
    this.onLeave = onLeave;
    add(content, BorderLayout.CENTER);
  }

  @Override
  public void cancel() {
    onLeave.run();
  }
}
