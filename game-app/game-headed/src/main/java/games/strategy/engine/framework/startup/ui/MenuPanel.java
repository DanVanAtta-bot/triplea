package games.strategy.engine.framework.startup.ui;

import games.strategy.engine.framework.startup.launcher.ILauncher;
import java.awt.BorderLayout;
import java.util.List;
import java.util.Optional;
import javax.swing.Action;
import javax.swing.BorderFactory;

/**
 * A screen that never starts a game, so the main panel shows neither the game selector nor the Play
 * button alongside it.
 */
public abstract class MenuPanel extends SetupPanel {
  private static final long serialVersionUID = -2349834562085738722L;

  protected MenuPanel() {
    setLayout(new BorderLayout());
    setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));
  }

  @Override
  public boolean canGameStart() {
    return false;
  }

  @Override
  public List<Action> getUserActions() {
    return List.of();
  }

  @Override
  public void cancel() {
    // nothing to do
  }

  @Override
  public Optional<ILauncher> getLauncher() {
    throw new UnsupportedOperationException();
  }

  @Override
  public void postStartGame() {
    // nothing to do
  }
}
