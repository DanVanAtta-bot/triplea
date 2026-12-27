package games.strategy.engine.framework.startup.ui;

import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.network.ui.BanPlayerAction;
import games.strategy.engine.framework.network.ui.BootPlayerAction;
import games.strategy.engine.framework.network.ui.SetPasswordAction;
import games.strategy.engine.framework.startup.LobbyWatcherThread;
import games.strategy.engine.framework.startup.launcher.ILauncher;
import games.strategy.engine.framework.startup.login.ClientLoginValidator;
import games.strategy.engine.framework.startup.mc.HeadedPlayerTypes;
import games.strategy.engine.framework.startup.mc.IRemoteModelListener;
import games.strategy.engine.framework.startup.mc.ServerModel;
import games.strategy.engine.framework.startup.ui.panels.main.game.selector.GameSelectorModel;
import games.strategy.engine.lobby.client.ui.action.EditGameCommentAction;
import games.strategy.engine.lobby.client.ui.action.RemoveGameFromLobbyAction;
import games.strategy.net.IServerMessenger;
import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import javax.swing.Action;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;
import org.triplea.game.chat.ChatModel;
import org.triplea.game.startup.SetupModel;
import org.triplea.java.collections.CollectionUtils;
import org.triplea.swing.SwingComponents;
import org.triplea.thread.EventThreadChecks;

/** The host's setup screen of a network game, also of one that the lobby lists. */
public class ServerSetupPanel extends SetupPanel implements IRemoteModelListener {
  private static final long serialVersionUID = -2849872641665561807L;
  private final ServerModel model;
  private final GameSelectorModel gameSelectorModel;
  private final NetworkPlayerTable table = new NetworkPlayerTable();
  private final Map<NetworkPlayerTable.Row, JComboBox<PlayerTypes.Type>> types =
      new LinkedHashMap<>();

  public ServerSetupPanel(final ServerModel model, final GameSelectorModel gameSelectorModel) {
    this.model = model;
    this.gameSelectorModel = gameSelectorModel;
    this.model.setRemoteModelListener(this);

    final IServerMessenger messenger = model.getMessenger();
    setLayout(new BorderLayout());
    add(table, BorderLayout.NORTH);
    add(
        ConnectionSection.create(
            messenger.getLocalNode().getName(),
            I18n.text("startup.ServerSetupPanel.infoPanel.Address.Lbl"),
            messenger.getHostingAddress().getAddress().getHostAddress(),
            messenger.getHostingAddress().getPort()),
        BorderLayout.CENTER);
    internalPlayerListChanged();
  }

  @Override
  public void cancel() {
    model.setRemoteModelListener(IRemoteModelListener.NULL_LISTENER);
    model.cancel();
  }

  @Override
  public void postStartGame() {
    SetupModel.clearPbfPbemInformation(gameSelectorModel.getGameData().getProperties());
  }

  @Override
  public Optional<String> getStartBlockedReason() {
    if (gameSelectorModel.getGameData() == null) {
      return Optional.of(I18n.text("startup.SetupPanel.startBlocked.noGame"));
    }
    final Map<String, String> playersToNodes = model.getPlayersToNodeListing();
    if (playersToNodes.isEmpty() || playersToNodes.containsValue(null)) {
      return Optional.of(I18n.text("startup.ServerSetupPanel.startBlocked.playerMissing"));
    }
    if (!model.getPlayersEnabledListing().containsValue(Boolean.TRUE)) {
      return Optional.of(I18n.text("startup.SetupPanel.startBlocked.noPlayer"));
    }
    return Optional.empty();
  }

  @Override
  public void playerListChanged() {
    SwingUtilities.invokeLater(this::internalPlayerListChanged);
  }

  @Override
  public void playersTakenChanged() {
    SwingUtilities.invokeLater(this::internalPlayersTakenChanged);
  }

  private void internalPlayersTakenChanged() {
    EventThreadChecks.ensureOnEventDispatchThread();
    final Map<String, String> playersToNode = model.getPlayersToNodeListing();
    final Map<String, Boolean> playersEnabled = model.getPlayersEnabledListing();
    final String host = model.getMessenger().getLocalNode().getName();
    types.forEach(
        (row, type) -> {
          final @Nullable String playedBy = playersToNode.get(row.getNation());
          final boolean isMine = host.equals(playedBy);
          // the host may also take a nation from someone else
          row.update(playersEnabled.get(row.getNation()), playedBy, isMine, !isMine);
          type.setEnabled(isMine);
        });
    super.fireListener();
  }

  private void internalPlayerListChanged() {
    EventThreadChecks.ensureOnEventDispatchThread();
    types.clear();
    final Map<String, String> reloadSelections =
        GamePlayer.currentPlayers(gameSelectorModel.getGameData());
    model
        .getPlayerNamesAndAlliancesInTurnOrder()
        .forEach((nation, alliances) -> addRow(nation, alliances, reloadSelections));
    // the rows first, as the table has a column for disabled nations only if there are any
    internalPlayersTakenChanged();
    table.setRows(
        List.copyOf(types.keySet()),
        newSetAllTypes(
            label -> types.forEach((row, type) -> setType(row, type, label)),
            () -> types.forEach((row, type) -> setType(row, type, defaultType(row).getLabel()))));
  }

  private void addRow(
      final String nation,
      final Collection<String> alliances,
      final Map<String, String> reloadSelections) {
    final List<PlayerTypes.Type> visibleTypes =
        CollectionUtils.getMatches(HeadedPlayerTypes.getPlayerTypes(), PlayerTypes.Type::isVisible);
    final JComboBox<PlayerTypes.Type> type =
        new JComboBox<>(SwingComponents.newComboBoxModel(visibleTypes));
    type.setSelectedItem(
        determinePlayerType(nation, findPlayer(nation), reloadSelections, visibleTypes));
    model.setLocalPlayerType(nation, (PlayerTypes.Type) type.getSelectedItem());
    type.addActionListener(
        e -> model.setLocalPlayerType(nation, (PlayerTypes.Type) type.getSelectedItem()));
    types.put(
        new NetworkPlayerTable.Row(
            nation,
            alliances,
            type,
            model.getPlayersAllowedToBeDisabled().contains(nation),
            new NetworkPlayerTable.Actions() {
              @Override
              public void take(final String nation) {
                model.takePlayer(nation);
              }

              @Override
              public void release(final String nation) {
                model.releasePlayer(nation);
              }

              @Override
              public void setEnabled(final String nation, final boolean enabled) {
                if (enabled) {
                  model.enablePlayer(nation);
                  type.setSelectedItem(HeadedPlayerTypes.HUMAN_PLAYER);
                } else {
                  model.disablePlayer(nation);
                  type.setSelectedItem(PlayerTypes.WEAK_AI);
                }
              }
            }),
        type);
  }

  /** Only of the nations that the host plays, as the others are played by other people. */
  private static void setType(
      final NetworkPlayerTable.Row row,
      final JComboBox<PlayerTypes.Type> type,
      final String label) {
    if (!row.isMine()) {
      return;
    }
    for (int i = 0; i < type.getItemCount(); i++) {
      if (type.getItemAt(i).getLabel().equals(label)) {
        type.setSelectedIndex(i);
      }
    }
  }

  private PlayerTypes.Type defaultType(final NetworkPlayerTable.Row row) {
    return determinePlayerType(row.getNation(), findPlayer(row.getNation()), Map.of(), List.of());
  }

  @Nullable
  private GamePlayer findPlayer(final String nation) {
    return gameSelectorModel.getGameData() == null
        ? null
        : gameSelectorModel.getGameData().getPlayerList().getPlayerId(nation);
  }

  private PlayerTypes.Type determinePlayerType(
      String playerName,
      @Nullable GamePlayer player,
      Map<String, String> reloadSelections,
      List<PlayerTypes.Type> visiblePlayerTypes) {
    final String previousSelection = reloadSelections.get(playerName);
    if (previousSelection != null
        && previousSelection.equalsIgnoreCase(PlayerTypes.PLAYER_TYPE_DEFAULT_LABEL)) {
      return HeadedPlayerTypes.HUMAN_PLAYER;
    } else if (previousSelection != null && !previousSelection.equals("no_one")) {
      // Note: "no_one" comes from `whoAmI` in GamePlayer.java.
      Optional<PlayerTypes.Type> type =
          visiblePlayerTypes.stream().filter(t -> t.getLabel().equals(previousSelection)).findAny();
      if (type.isPresent()) {
        return type.get();
      }
    }

    if (player != null && player.isDefaultTypeAi()) {
      return PlayerTypes.PRO_AI;
    } else if (player != null && player.isDefaultTypeDoesNothing()) {
      return HeadedPlayerTypes.DOES_NOTHING_PLAYER;
    } else if (playerName.startsWith("Neutral") || playerName.startsWith("AI")) {
      return PlayerTypes.PRO_AI;
    } else {
      return HeadedPlayerTypes.HUMAN_PLAYER;
    }
  }

  @Override
  public ChatModel getChatModel() {
    return model.getChatModel();
  }

  @Override
  public synchronized Optional<? extends ILauncher> getLauncher() {
    return model.getLauncher();
  }

  @Override
  public List<Action> getUserActions() {
    final List<Action> actions = new ArrayList<>();
    actions.add(new BootPlayerAction(this, model.getMessenger()));
    actions.add(new BanPlayerAction(this, model.getMessenger()));
    actions.add(
        new SetPasswordAction(
            this,
            Optional.ofNullable(model.getLobbyWatcherThread())
                .map(LobbyWatcherThread::getLobbyWatcher)
                .orElse(null),
            (ClientLoginValidator) model.getMessenger().getLoginValidator()));

    Optional.ofNullable(model.getLobbyWatcherThread())
        .map(LobbyWatcherThread::getLobbyWatcher)
        .filter(InGameLobbyWatcherWrapper::isActive)
        .ifPresent(
            watcher -> {
              actions.add(new EditGameCommentAction(watcher, ServerSetupPanel.this));
              actions.add(new RemoveGameFromLobbyAction(watcher));
            });
    return actions;
  }
}
