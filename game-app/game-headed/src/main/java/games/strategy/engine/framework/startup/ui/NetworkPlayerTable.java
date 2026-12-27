package games.strategy.engine.framework.startup.ui;

import games.strategy.engine.framework.I18n;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Collection;
import java.util.List;
import javax.annotation.Nullable;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import lombok.Getter;
import org.triplea.swing.SectionHeader;
import org.triplea.swing.SwingComponents;

/**
 * The player table of a network game, the same for the host and for those who join. It has the
 * columns of a local game's table, then who plays each nation, with a button to play it oneself.
 */
final class NetworkPlayerTable extends JPanel {
  private static final long serialVersionUID = 2747120186331945208L;
  private static final int FILLER_COLUMN = 20;

  /** What a player can do about a nation; the host and the others do it by different means. */
  interface Actions {
    void take(String nation);

    void release(String nation);

    void setEnabled(String nation, boolean enabled);
  }

  NetworkPlayerTable() {
    super(new GridBagLayout());
  }

  /**
   * Shows other rows.
   *
   * @param setAllTypes Sets the type of all nations at once; null if this player can't.
   */
  void setRows(final List<Row> rows, @Nullable final JComponent setAllTypes) {
    removeAll();
    final GridBagConstraints heading = at(0, 0, new Insets(0, 0, 4, 0));
    heading.gridwidth = GridBagConstraints.REMAINDER;
    heading.fill = GridBagConstraints.HORIZONTAL;
    add(SectionHeader.create(I18n.text("startup.SetupPanel.players.Lbl")), heading);
    // an empty last column takes the spare width, keeping the rows at the left edge
    final GridBagConstraints filler = at(FILLER_COLUMN, 1, new Insets(0, 0, 0, 0));
    filler.weightx = 1;
    add(new JPanel(), filler);

    if (rows.isEmpty()) {
      add(
          new JLabel(I18n.text("startup.SetupPanel.noPlayers.Lbl")),
          at(0, 1, new Insets(5, 5, 5, 0)));
      SwingComponents.redraw(this);
      return;
    }
    final boolean canDisable =
        rows.stream().anyMatch(row -> row.canBeDisabled || !row.enabled.isSelected());
    final int first = canDisable ? 1 : 0;
    if (setAllTypes != null) {
      final GridBagConstraints label = at(first, 1, new Insets(5, 5, 15, 0));
      label.anchor = GridBagConstraints.EAST;
      add(new JLabel(I18n.text("startup.SetupPanel.setAllTo.Lbl")), label);
      add(setAllTypes, at(first + 1, 1, new Insets(5, 5, 15, 0)));
    }
    if (canDisable) {
      addHeading("startup.SetupPanel.enable.Lbl", 0, 5);
    }
    addHeading("common.name", first, 5);
    addHeading("startup.SetupPanel.type.Lbl", first + 1, 5);
    addHeading("startup.SetupPanel.alliance.Lbl", first + 2, 7);
    addHeading("startup.SetupPanel.player.Lbl", first + 3, 20);

    int y = 3;
    for (final Row row : rows) {
      if (canDisable) {
        add(row.enabled, at(0, y, new Insets(0, 5, 5, 0)));
      }
      add(row.name, at(first, y, new Insets(0, 5, 5, 0)));
      add(row.type, at(first + 1, y, new Insets(0, 5, 5, 0)));
      if (row.alliance != null) {
        add(row.alliance, at(first + 2, y, new Insets(0, 7, 5, 5)));
      }
      add(row.player, at(first + 3, y, new Insets(0, 20, 5, 0)));
      add(row.play, at(first + 4, y, new Insets(0, 8, 5, 0)));
      row.onAllianceClicked = () -> playAlliance(rows, row);
      y++;
    }
    SwingComponents.redraw(this);
  }

  private void addHeading(final String textKey, final int x, final int spaceLeft) {
    add(SetupPanel.columnHeading(I18n.text(textKey)), at(x, 2, new Insets(0, spaceLeft, 5, 0)));
  }

  private static GridBagConstraints at(final int x, final int y, final Insets insets) {
    final GridBagConstraints constraints = new GridBagConstraints();
    constraints.gridx = x;
    constraints.gridy = y;
    constraints.anchor = GridBagConstraints.WEST;
    constraints.insets = insets;
    return constraints;
  }

  /** Takes the free nations of the alliance, or if the player has the clicked one, lets go. */
  private static void playAlliance(final List<Row> rows, final Row clicked) {
    final boolean release = clicked.isMine;
    rows.stream()
        .filter(row -> row.alliance != null && row.enabled.isSelected())
        .filter(row -> row.alliance.getText().equals(clicked.alliance.getText()))
        .filter(row -> release ? row.isMine : row.canTake)
        .forEach(Row::clickPlay);
  }

  /** One nation. */
  static final class Row {
    @Getter private final String nation;
    private final Actions actions;
    private final boolean canBeDisabled;
    private final JCheckBox enabled = new JCheckBox();
    private final JLabel name;
    private final JComponent type;
    @Nullable private final JButton alliance;
    private final JLabel player = new JLabel();
    private final JButton play = new JButton();
    @Getter private boolean isMine;
    private boolean canTake;
    private Runnable onAllianceClicked = () -> {};

    /**
     * @param type Says or sets what plays the nation, eg a human or an AI.
     */
    Row(
        final String nation,
        final Collection<String> alliances,
        final JComponent type,
        final boolean canBeDisabled,
        final Actions actions) {
      this.nation = nation;
      this.type = type;
      this.canBeDisabled = canBeDisabled;
      this.actions = actions;
      name = new JLabel(nation + ":");
      enabled.setEnabled(canBeDisabled);
      enabled.addActionListener(e -> actions.setEnabled(nation, enabled.isSelected()));
      play.addActionListener(e -> clickPlay());
      if (alliances.contains(nation)) {
        alliance = null;
      } else {
        alliance = new JButton(alliances.toString());
        alliance.addActionListener(e -> onAllianceClicked.run());
      }
    }

    /**
     * Shows who plays the nation now.
     *
     * @param playedBy Null if the nation is free.
     * @param isMine Whether that is the player at this computer.
     * @param canTake Whether that player may take the nation over.
     */
    void update(
        final boolean isEnabled,
        @Nullable final String playedBy,
        final boolean isMine,
        final boolean canTake) {
      this.isMine = isMine;
      this.canTake = canTake;
      enabled.setSelected(isEnabled);
      player.setText(playedBy == null ? "-" : playedBy);
      play.setText(
          isMine
              ? I18n.text("startup.SetupPanel.PlayerRow.TakeNoAction.Lbl")
              : I18n.text("startup.SetupPanel.PlayerRow.Play"));
      play.setVisible(isMine || canTake);
      name.setEnabled(isEnabled);
      player.setEnabled(isEnabled);
      play.setEnabled(isEnabled);
      if (alliance != null) {
        alliance.setEnabled(isEnabled);
        alliance.setToolTipText(
            isMine
                ? I18n.text(
                    "startup.SetupPanel.PlayerRow.alliance.Release.Tltp", alliance.getText())
                : I18n.text("startup.SetupPanel.PlayerRow.alliance.Play.Tltp", alliance.getText()));
      }
    }

    private void clickPlay() {
      if (isMine) {
        actions.release(nation);
      } else {
        actions.take(nation);
      }
    }
  }
}
