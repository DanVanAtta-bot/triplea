package games.strategy.engine.framework.startup.ui.posted.game.pbf;

import com.google.common.base.Preconditions;
import games.strategy.engine.data.GameState;
import games.strategy.engine.data.properties.GameProperties;
import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.message.PlayerListing;
import games.strategy.engine.framework.startup.launcher.ILauncher;
import games.strategy.engine.framework.startup.launcher.LocalLauncher;
import games.strategy.engine.framework.startup.mc.HeadedLaunchAction;
import games.strategy.engine.framework.startup.mc.HeadedPlayerTypes;
import games.strategy.engine.framework.startup.ui.PlayerSelectorRow;
import games.strategy.engine.framework.startup.ui.PlayerTypes;
import games.strategy.engine.framework.startup.ui.SetupPanel;
import games.strategy.engine.framework.startup.ui.panels.main.game.selector.GameSelectorModel;
import games.strategy.engine.framework.startup.ui.posted.game.DiceServerEditor;
import games.strategy.engine.posted.game.pbf.IForumPoster;
import games.strategy.engine.random.PbemDiceRoller;
import java.awt.GridBagLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Observable;
import java.util.Observer;
import java.util.Optional;
import javax.swing.Action;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import org.triplea.swing.SwingAction;
import org.triplea.swing.jpanel.GridBagConstraintsAnchor;
import org.triplea.swing.jpanel.GridBagConstraintsBuilder;
import org.triplea.swing.jpanel.GridBagConstraintsFill;
import org.triplea.util.ExitStatus;

/**
 * A panel for setting up Play by Email/Forum. This panel listens to the GameSelectionModel so it
 * can refresh when a new game is selected or save game loaded The MainPanel also listens to this
 * panel, and we notify it through the notifyObservers()
 */
public class PbfSetupPanel extends SetupPanel implements Observer {
  private static final long serialVersionUID = 9006941131918034674L;
  private final GameSelectorModel gameSelectorModel;
  private final DiceServerEditor diceServerEditor;
  private final ForumPosterEditor forumPosterEditor;
  private final ForumPosterEditorViewModel forumPosterEditorViewModel;
  private final List<PlayerSelectorRow> playerTypes = new ArrayList<>();
  private final JPanel localPlayerPanel = new JPanel();

  /**
   * Creates a new instance.
   *
   * @param model the GameSelectionModel, through which changes are obtained when new games are
   *     chosen, or save games loaded
   */
  public PbfSetupPanel(final GameSelectorModel model) {
    gameSelectorModel = model;
    diceServerEditor = new DiceServerEditor(this::fireListener);

    // create a view model with game properties if they are defined, otherwise create
    // one without game properties.
    forumPosterEditorViewModel =
        Optional.ofNullable(model.getGameData())
            .map(GameState::getProperties)
            .map(
                gameProperties ->
                    new ForumPosterEditorViewModel(this::fireListener, gameProperties))
            .orElseGet(() -> new ForumPosterEditorViewModel(this::fireListener));

    forumPosterEditor = new ForumPosterEditor(forumPosterEditorViewModel);

    layoutComponents();
    setupListeners();
    loadAll();
  }

  private void layoutComponents() {
    removeAll();
    setLayout(new GridBagLayout());
    int row = 0;
    layoutPlayerComponents(localPlayerPanel, playerTypes, gameSelectorModel.getGameData());
    add(
        localPlayerPanel,
        new GridBagConstraintsBuilder(0, row++)
            .weightX(1.0)
            .anchor(GridBagConstraintsAnchor.NORTHWEST)
            .fill(GridBagConstraintsFill.HORIZONTAL)
            .insets(0, 0, 16, 0)
            .build());
    add(
        diceServerEditor,
        new GridBagConstraintsBuilder(0, row++)
            .gridWidth(1)
            .gridHeight(1)
            .weightX(1.0)
            .weightY(0.0)
            .anchor(GridBagConstraintsAnchor.NORTHWEST)
            .fill(GridBagConstraintsFill.HORIZONTAL)
            .insets(0, 0, 16, 0)
            .build());

    final JTabbedPane tabbedPane = new JTabbedPane();
    add(
        tabbedPane,
        new GridBagConstraintsBuilder(0, row++)
            .gridWidth(1)
            .gridHeight(1)
            .weightX(1.0)
            .weightY(0.0)
            .anchor(GridBagConstraintsAnchor.NORTHWEST)
            .fill(GridBagConstraintsFill.HORIZONTAL)
            .insets(0, 0, 16, 0)
            .build());
    tabbedPane.addTab(
        I18n.text("startup.PbfSetupPanel.tab.ForumPosterEditor.Lbl"), forumPosterEditor);

    // pushes the sections to the top
    add(
        new JPanel(),
        new GridBagConstraintsBuilder(0, row)
            .weightY(1.0)
            .fill(GridBagConstraintsFill.BOTH)
            .build());
  }

  @Override
  public List<Action> getUserActions() {
    return List.of();
  }

  private void setupListeners() {
    // register, so we get notified when the game model (GameData) changes
    // (e.g if the user load a save game or selects another game)
    gameSelectorModel.addObserver(this);
  }

  private void loadAll() {
    Optional.ofNullable(gameSelectorModel.getGameData())
        .map(GameState::getProperties)
        .ifPresent(
            properties -> {
              diceServerEditor.populateFromGameProperties(properties);
              forumPosterEditorViewModel.populateFromGameProperties(properties);
            });
  }

  /** Called when the current game changes. */
  @Override
  public void cancel() {
    gameSelectorModel.deleteObserver(this);
  }

  @Override
  public Optional<String> getStartBlockedReason() {
    if (gameSelectorModel.getGameData() == null) {
      return Optional.of(I18n.text("startup.SetupPanel.startBlocked.noGame"));
    }
    if (!diceServerEditor.areFieldsValid()) {
      return Optional.of(I18n.text("startup.SetupPanel.startBlocked.diceServer"));
    }
    if (!forumPosterEditorViewModel.areFieldsValid()) {
      return Optional.of(I18n.text("startup.PbfSetupPanel.startBlocked.forum"));
    }
    if (playerTypes.stream().noneMatch(PlayerSelectorRow::isPlayerEnabled)) {
      return Optional.of(I18n.text("startup.SetupPanel.startBlocked.noPlayer"));
    }
    return Optional.empty();
  }

  @Override
  public void postStartGame() {
    final GameState data = gameSelectorModel.getGameData();

    Preconditions.checkNotNull(
        data,
        "Game Data must not be null when starting a game, "
            + "this error indicates a programming bug that allowed for the start game button to be "
            + "enabled without first valid game data being loaded. ");
    if (diceServerEditor.areFieldsValid()) {
      diceServerEditor.applyToGameProperties(data.getProperties());
    }
    if (forumPosterEditorViewModel.areFieldsValid()) {
      final GameProperties properties = data.getProperties();
      properties.set(
          IForumPoster.NAME, //
          forumPosterEditorViewModel.getForumSelection());
      properties.set(
          IForumPoster.TOPIC_ID, //
          Integer.parseInt(forumPosterEditorViewModel.getTopicId()));
      properties.set(
          IForumPoster.POST_AFTER_COMBAT, forumPosterEditorViewModel.isAlsoPostAfterCombatMove());
      properties.set(
          IForumPoster.INCLUDE_SAVEGAME, forumPosterEditorViewModel.isAttachSaveGameToSummary());
    }
  }

  /**
   * Is called in response to the GameSelectionModel being updated. It means the we have to reload
   * the form
   *
   * @param o always null
   * @param arg always null
   */
  @Override
  public void update(final Observable o, final Object arg) {
    SwingAction.invokeNowOrLater(
        () -> {
          loadAll();
          layoutComponents();
        });
  }

  /** Called when the user hits play. */
  @Override
  public Optional<ILauncher> getLauncher() {
    Preconditions.checkNotNull(
        gameSelectorModel.getGameData(),
        "Game Data must not be null when launching a game, "
            + "this error indicates a programming bug that allowed for the start game button to be "
            + "enabled without first valid game data being loaded. ");

    if (!forumPosterEditor.requestToken()) {
      return Optional.empty();
    }
    if (forumPosterEditor.shouldRevokeTokenOnShutdown()) {
      ExitStatus.addExitAction(forumPosterEditor::revokeToken);
    }

    final PbemDiceRoller randomSource = new PbemDiceRoller(diceServerEditor.newDiceServer());
    final Map<String, PlayerTypes.Type> playerTypes = new HashMap<>();
    final Map<String, Boolean> playersEnabled = new HashMap<>();
    for (final PlayerSelectorRow player : this.playerTypes) {
      playerTypes.put(player.getPlayerName(), player.getPlayerType());
      playersEnabled.put(player.getPlayerName(), player.isPlayerEnabled());
    }
    // we don't need the playerToNode list, the
    // disable-able players, or the alliances
    // list, for a local game
    final PlayerListing pl =
        new PlayerListing(
            null,
            playersEnabled,
            playerTypes,
            gameSelectorModel.getGameName(),
            gameSelectorModel.getGameRound(),
            null,
            null);
    return Optional.of(
        new LocalLauncher(
            gameSelectorModel,
            randomSource,
            pl,
            this,
            new HeadedLaunchAction(this),
            new PlayerTypes(HeadedPlayerTypes.getPlayerTypes())));
  }
}
