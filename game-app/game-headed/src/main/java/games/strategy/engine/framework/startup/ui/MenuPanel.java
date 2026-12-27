package games.strategy.engine.framework.startup.ui;

import games.strategy.engine.framework.startup.launcher.ILauncher;
import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;
import java.util.Optional;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import org.triplea.swing.jpanel.GridBagConstraintsAnchor;
import org.triplea.swing.jpanel.GridBagConstraintsBuilder;
import org.triplea.swing.jpanel.GridBagConstraintsFill;

/**
 * A screen of navigation buttons that leads to other screens. It never starts a game, so the main
 * panel shows neither the game selector nor the Play button alongside it.
 */
public abstract class MenuPanel extends SetupPanel {
  private static final long serialVersionUID = -2349834562085738722L;

  private static final int PRIMARY_FONT_INCREASE = 10;
  private static final int SECONDARY_FONT_INCREASE = 4;

  protected MenuPanel(final List<JButton> primary, final List<JButton> secondary) {
    setLayout(new BorderLayout());
    setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));
    add(newEntryColumn(primary, secondary), BorderLayout.WEST);
  }

  /**
   * Lays out {@code primary} entries as large text, then a gap and the smaller {@code secondary}
   * entries, from the top down.
   */
  static JPanel newEntryColumn(final List<JButton> primary, final List<JButton> secondary) {
    final JPanel entries = new JPanel(new GridBagLayout());
    int row = 0;
    for (final JButton button : primary) {
      LaunchScreenStyle.styleAsMenuItem(button, PRIMARY_FONT_INCREASE);
      entries.add(button, leftAligned(row++, 0));
    }
    for (int i = 0; i < secondary.size(); i++) {
      final JButton button = secondary.get(i);
      LaunchScreenStyle.styleAsMenuItem(button, SECONDARY_FONT_INCREASE);
      entries.add(button, leftAligned(row++, i == 0 ? 24 : 0));
    }
    final JPanel column = new JPanel(new BorderLayout());
    column.add(entries, BorderLayout.NORTH);
    return column;
  }

  private static GridBagConstraints leftAligned(final int row, final int spaceAbove) {
    return new GridBagConstraintsBuilder(0, row)
        .anchor(GridBagConstraintsAnchor.WEST)
        .weightX(1)
        .fill(GridBagConstraintsFill.HORIZONTAL)
        .insets(new Insets(spaceAbove, 0, 0, 0))
        .build();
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
