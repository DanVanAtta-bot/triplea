package games.strategy.engine.framework.startup.ui;

import games.strategy.engine.data.AllianceTracker;
import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.GameState;
import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.startup.mc.HeadedPlayerTypes;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import javax.swing.Action;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.UIManager;
import org.triplea.game.chat.ChatModel;
import org.triplea.game.startup.SetupModel;
import org.triplea.swing.JButtonBuilder;
import org.triplea.swing.SectionHeader;
import org.triplea.swing.SwingComponents;

/**
 * Headed Implementation of SetupConfiguration. This is the base-class for any panel that configures
 * a game.
 */
public abstract class SetupPanel extends JPanel implements SetupModel {
  private static final long serialVersionUID = 4001323470187210773L;
  private static final int FILLER_COLUMN = 20;

  private static final int MAX_QUICK_SETUP_SIDES = 3;
  private static final String SET_ALL_DEFAULT_LABEL =
      I18n.text("startup.SetupPanel.SET_ALL_DEFAULT_LABEL");

  // read and written on the event dispatch thread only; outlives the panels so that rebuilding a
  // player table, or opening another staging screen, keeps the columns the user opened
  private static boolean incomeAdjustmentsShown;

  @Nullable private transient Consumer<SetupPanel> listener;

  public void setPanelChangedListener(final Consumer<SetupPanel> listener) {
    this.listener = listener;
  }

  public void fireListener() {
    if (listener != null) {
      listener.accept(this);
    }
  }

  @Nullable
  @Override
  public ChatModel getChatModel() {
    return null;
  }

  /** The game can start once nothing blocks it, so a disabled Play button always has a reason. */
  @Override
  public boolean canGameStart() {
    return getStartBlockedReason().isEmpty();
  }

  /**
   * Says why the game can't start yet, for display beside the disabled Play button. Empty while the
   * game can start.
   */
  public Optional<String> getStartBlockedReason() {
    return Optional.empty();
  }

  public abstract List<Action> getUserActions();

  /** Sets a player table's column heading apart from the rows below it. */
  static JLabel columnHeading(final String text) {
    final JLabel label = new JLabel(text);
    label.setFont(label.getFont().deriveFont(Font.BOLD));
    label.setForeground(UIManager.getColor("Label.disabledForeground"));
    return label;
  }

  /** A choice that sets who plays all nations at once, by the label of the type. */
  static JComboBox<String> newSetAllTypes(
      final Consumer<String> setType, final Runnable setDefaults) {
    final JComboBox<String> setAllTypes =
        new JComboBox<>(
            new PlayerTypes(HeadedPlayerTypes.getPlayerTypes()).getAvailablePlayerLabels());
    setAllTypes.setRenderer(new PlayerTypeLabelRenderer());
    setAllTypes.insertItemAt(SET_ALL_DEFAULT_LABEL, 0);
    setAllTypes.setSelectedIndex(-1);
    setAllTypes.addActionListener(
        e -> {
          final String selectedType = (String) setAllTypes.getSelectedItem();
          if (SET_ALL_DEFAULT_LABEL.equals(selectedType)) {
            setDefaults.run();
          } else if (selectedType != null) {
            setType.accept(selectedType);
          }
        });
    return setAllTypes;
  }

  /** As {@link #layoutPlayerComponents}, with buttons that set up all players at once. */
  void layoutPlayerComponentsWithQuickSetup(
      final JPanel panel, final List<PlayerSelectorRow> playerRows, final GameState data) {
    layoutPlayerComponents(panel, playerRows, data);
    if (data == null) {
      return;
    }
    final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
    final AllianceTracker allianceTracker = data.getAllianceTracker();
    final List<String> sides =
        allianceTracker.getAlliances().stream()
            .filter(alliance -> allianceTracker.getPlayersInAlliance(alliance).size() > 1)
            .sorted()
            .toList();
    // with more sides, the row would grow wider than the screen
    if (sides.size() <= MAX_QUICK_SETUP_SIDES) {
      for (final String side : sides) {
        final Set<String> nations =
            allianceTracker.getPlayersInAlliance(side).stream()
                .map(GamePlayer::getName)
                .collect(Collectors.toSet());
        buttons.add(
            new JButtonBuilder(I18n.text("startup.SetupPanel.quickSetup.play", side))
                .actionListener(
                    () ->
                        playerRows.forEach(
                            row -> row.setUpAgainstAi(nations.contains(row.getPlayerName()))))
                .build());
      }
    }
    buttons.add(
        new JButtonBuilder(I18n.text("startup.SetupPanel.quickSetup.everyoneHuman"))
            .actionListener(() -> playerRows.forEach(PlayerSelectorRow::setDefaultPlayerType))
            .build());
    panel.add(
        buttons,
        new GridBagConstraints(
            0,
            1,
            GridBagConstraints.REMAINDER,
            1,
            0,
            0,
            GridBagConstraints.WEST,
            GridBagConstraints.NONE,
            new Insets(5, -3, 8, 0),
            0,
            0));
    SwingComponents.redraw(panel);
  }

  public void layoutPlayerComponents(
      final JPanel panel, final List<PlayerSelectorRow> playerRows, final GameState data) {
    panel.removeAll();
    playerRows.clear();
    panel.setLayout(new GridBagLayout());
    if (data == null) {
      final GridBagConstraints left = new GridBagConstraints();
      left.weightx = 1;
      left.anchor = GridBagConstraints.WEST;
      panel.add(new JLabel(I18n.text("startup.SetupPanel.noGameSelected.Lbl")), left);
      return;
    }

    final Collection<String> playersThatMayBeDisabled =
        data.getPlayerList().getPlayersThatMayBeDisabled();
    final Map<String, Boolean> playersEnablementListing =
        data.getPlayerList().getPlayersEnabledListing();
    final Map<String, String> reloadSelections = GamePlayer.currentPlayers(data);
    final List<GamePlayer> players = data.getPlayerList().getPlayers();

    final JButton incomeAdjustmentsToggle = new JButton();
    panel.add(
        SectionHeader.create(I18n.text("startup.SetupPanel.players.Lbl"), incomeAdjustmentsToggle),
        new GridBagConstraints(
            0,
            0,
            GridBagConstraints.REMAINDER,
            1,
            0,
            0,
            GridBagConstraints.WEST,
            GridBagConstraints.HORIZONTAL,
            new Insets(0, 0, 4, 0),
            0,
            0));
    // an empty last column takes the spare width, keeping the player rows at the left edge
    panel.add(
        new JPanel(),
        new GridBagConstraints(
            FILLER_COLUMN,
            1,
            1,
            1,
            1,
            0,
            GridBagConstraints.WEST,
            GridBagConstraints.NONE,
            new Insets(0, 0, 0, 0),
            0,
            0));

    int gridX = 0;
    // the row below the heading is for the quick setup
    int gridY = 3;
    if (!playersThatMayBeDisabled.isEmpty()
        || playersEnablementListing.containsValue(Boolean.FALSE)) {
      final JLabel enableLabel = columnHeading(I18n.text("startup.SetupPanel.enable.Lbl"));
      panel.add(
          enableLabel,
          new GridBagConstraints(
              gridX++,
              gridY,
              1,
              1,
              0,
              0,
              GridBagConstraints.WEST,
              GridBagConstraints.NONE,
              new Insets(0, 5, 5, 0),
              0,
              0));
    }
    final JLabel setAllTypesLabel = new JLabel(I18n.text("startup.SetupPanel.setAllTo.Lbl"));
    panel.add(
        setAllTypesLabel,
        new GridBagConstraints(
            gridX,
            gridY - 1,
            1,
            1,
            0,
            0,
            GridBagConstraints.EAST,
            GridBagConstraints.NONE,
            new Insets(5, 5, 15, 0),
            0,
            0));
    final JLabel nameLabel = columnHeading(I18n.text("common.name"));
    panel.add(
        nameLabel,
        new GridBagConstraints(
            gridX++,
            gridY,
            1,
            1,
            0,
            0,
            GridBagConstraints.WEST,
            GridBagConstraints.NONE,
            new Insets(0, 5, 5, 0),
            0,
            0));
    final JComboBox<String> setAllTypes =
        newSetAllTypes(
            type -> playerRows.forEach(row -> row.setPlayerType(type)),
            () -> playerRows.forEach(PlayerSelectorRow::setDefaultPlayerType));
    panel.add(
        setAllTypes,
        new GridBagConstraints(
            gridX,
            gridY - 1,
            1,
            1,
            0,
            0,
            GridBagConstraints.WEST,
            GridBagConstraints.NONE,
            new Insets(5, 5, 15, 0),
            0,
            0));
    final JLabel typeLabel = columnHeading(I18n.text("startup.SetupPanel.type.Lbl"));
    panel.add(
        typeLabel,
        new GridBagConstraints(
            gridX++,
            gridY,
            1,
            1,
            0,
            0,
            GridBagConstraints.WEST,
            GridBagConstraints.NONE,
            new Insets(0, 5, 5, 0),
            0,
            0));
    final JLabel allianceLabel = columnHeading(I18n.text("startup.SetupPanel.alliance.Lbl"));
    panel.add(
        allianceLabel,
        new GridBagConstraints(
            gridX++,
            gridY,
            1,
            1,
            0,
            0,
            GridBagConstraints.WEST,
            GridBagConstraints.NONE,
            new Insets(0, 7, 5, 5),
            0,
            0));
    final JLabel incomeLabel = columnHeading(I18n.text("startup.SetupPanel.income.Lbl"));
    panel.add(
        incomeLabel,
        new GridBagConstraints(
            gridX++,
            gridY,
            1,
            1,
            0,
            0,
            GridBagConstraints.WEST,
            GridBagConstraints.NONE,
            new Insets(0, 20, 5, 0),
            0,
            0));
    gridX++;
    final JLabel puIncomeBonusLabel =
        columnHeading(I18n.text("startup.SetupPanel.bonusIncome.Lbl"));
    panel.add(
        puIncomeBonusLabel,
        new GridBagConstraints(
            gridX,
            gridY,
            2,
            1,
            0,
            0,
            GridBagConstraints.WEST,
            GridBagConstraints.NONE,
            new Insets(0, 20, 5, 0),
            0,
            0));

    // Add players in the order they were defined in the XML
    for (final GamePlayer player : players) {
      final PlayerSelectorRow selector =
          new PlayerSelectorRow(
              playerRows,
              player,
              reloadSelections,
              playersThatMayBeDisabled,
              playersEnablementListing,
              data.getAllianceTracker().getAlliancesPlayerIsIn(player),
              this,
              data.getProperties(),
              new PlayerTypes(HeadedPlayerTypes.getPlayerTypes()));
      playerRows.add(selector);
      if (!player.isHidden()) {
        selector.layout(++gridY, panel);
      }
    }

    final List<JLabel> incomeHeadings = List.of(incomeLabel, puIncomeBonusLabel);
    showIncomeAdjustments(incomeAdjustmentsToggle, incomeHeadings, playerRows);
    incomeAdjustmentsToggle.addActionListener(
        e -> {
          incomeAdjustmentsShown = !incomeAdjustmentsShown;
          showIncomeAdjustments(incomeAdjustmentsToggle, incomeHeadings, playerRows);
        });

    SwingComponents.redraw(panel);
  }

  /**
   * Shows or hides the income columns per {@link #incomeAdjustmentsShown}, and makes the toggle say
   * which it is. While hidden, the toggle counts the players whose income differs from the default,
   * so that a handicap is never in effect unseen.
   */
  private static void showIncomeAdjustments(
      final JButton toggle, final List<JLabel> headings, final List<PlayerSelectorRow> playerRows) {
    headings.forEach(heading -> heading.setVisible(incomeAdjustmentsShown));
    playerRows.forEach(row -> row.setResourceModifiersVisible(incomeAdjustmentsShown));

    final long differing =
        playerRows.stream()
            .filter(PlayerSelectorRow::isShown)
            .filter(PlayerSelectorRow::hasIncomeAdjustment)
            .count();
    final String labelWithCount;
    if (incomeAdjustmentsShown || differing == 0) {
      labelWithCount = I18n.text("startup.SetupPanel.resourceModifiers.Lbl");
    } else if (differing == 1) {
      labelWithCount = I18n.text("startup.SetupPanel.resourceModifiers.differ.one");
    } else {
      labelWithCount = I18n.text("startup.SetupPanel.resourceModifiers.differ.many", differing);
    }
    toggle.setText(disclosureMarker(toggle.getFont()) + " " + labelWithCount);

    final String accessibleName =
        I18n.text(
            incomeAdjustmentsShown
                ? "startup.SetupPanel.resourceModifiers.expanded"
                : "startup.SetupPanel.resourceModifiers.collapsed",
            labelWithCount);
    final String description =
        I18n.text(
            incomeAdjustmentsShown
                ? "startup.SetupPanel.resourceModifiers.hide.Tltp"
                : "startup.SetupPanel.resourceModifiers.show.Tltp");
    toggle.setToolTipText(description);
    toggle.getAccessibleContext().setAccessibleName(accessibleName);
    toggle.getAccessibleContext().setAccessibleDescription(description);
  }

  /**
   * A triangle pointing right when collapsed and down when expanded, or +/- if the font lacks them.
   */
  private static String disclosureMarker(final Font font) {
    if (font.canDisplayUpTo("\u25B8\u25BE") == -1) {
      return incomeAdjustmentsShown ? "\u25BE" : "\u25B8";
    }
    return incomeAdjustmentsShown ? "-" : "+";
  }
}
