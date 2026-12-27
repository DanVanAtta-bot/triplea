package games.strategy.engine.framework.startup.ui;

import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.startup.launcher.ILauncher;
import games.strategy.engine.framework.startup.mc.ClientModel;
import games.strategy.engine.framework.startup.mc.HeadedPlayerTypes;
import games.strategy.engine.framework.startup.mc.IRemoteModelListener;
import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import javax.swing.Action;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import org.triplea.game.chat.ChatModel;

/** The setup screen of a player who joined a host, to pick nations and chat. */
public class ClientSetupPanel extends SetupPanel {
  private static final long serialVersionUID = 6942605803526295372L;

  /** The host doesn't tell when it changes the game options. */
  private static final int OPTIONS_REFRESH_MILLIS = 3000;

  private final ClientModel clientModel;
  private final NetworkPlayerTable table = new NetworkPlayerTable();
  private final Timer optionsRefresher;

  public ClientSetupPanel(final ClientModel model) {
    clientModel = model;
    setLayout(new BorderLayout());
    add(table, BorderLayout.NORTH);
    Optional.ofNullable(clientModel.getConnectionProps())
        .ifPresent(
            host ->
                add(
                    ConnectionSection.create(
                        host.getName(),
                        I18n.text("setup.ClientOptions.serverAddress"),
                        host.getHost(),
                        host.getPort()),
                    BorderLayout.CENTER));
    optionsRefresher =
        new Timer(
            OPTIONS_REFRESH_MILLIS,
            e -> {
              if (isShowing()) {
                clientModel.refreshHostGameOptions();
              }
            });
    optionsRefresher.setInitialDelay(0);
    optionsRefresher.start();
    clientModel.setRemoteModelListener(
        new IRemoteModelListener() {
          @Override
          public void playersTakenChanged() {
            // nothing to do
          }

          @Override
          public void playerListChanged() {
            SwingUtilities.invokeLater(ClientSetupPanel.this::showPlayers);
          }
        });
  }

  private void showPlayers() {
    final Map<String, String> players = clientModel.getPlayerToNodesMapping();
    final Map<String, Boolean> enabledPlayers = clientModel.getPlayersEnabledListing();
    // only a bot lets others disable nations
    final Collection<String> playersAllowedToBeDisabled =
        clientModel.getIsServerHeadlessCached()
            ? clientModel.getPlayersAllowedToBeDisabled()
            : List.of();
    final String me = clientModel.getClientMessenger().getLocalNode().getName();
    final NetworkPlayerTable.Actions actions =
        new NetworkPlayerTable.Actions() {
          @Override
          public void take(final String nation) {
            clientModel.takePlayer(nation);
          }

          @Override
          public void release(final String nation) {
            clientModel.releasePlayer(nation);
          }

          @Override
          public void setEnabled(final String nation, final boolean enabled) {
            if (enabled) {
              clientModel.enablePlayer(nation);
            } else {
              clientModel.disablePlayer(nation);
            }
          }
        };
    final List<NetworkPlayerTable.Row> rows = new ArrayList<>();
    clientModel
        .getPlayerNamesAndAlliancesInTurnOrder()
        .forEach(
            (nation, alliances) -> {
              final @Nullable String playedBy = players.get(nation);
              final NetworkPlayerTable.Row row =
                  new NetworkPlayerTable.Row(
                      nation,
                      alliances,
                      newTypeView(nation, playedBy),
                      playersAllowedToBeDisabled.contains(nation),
                      actions);
              row.update(
                  enabledPlayers.get(nation), playedBy, me.equals(playedBy), playedBy == null);
              rows.add(row);
            });
    table.setRows(rows, null);
  }

  /** Looks as it does for the host, who alone can choose AIs. */
  private JComponent newTypeView(final String nation, final @Nullable String playedBy) {
    final String type =
        playedBy == null
            ? ""
            : clientModel
                .getHostPlayerTypes()
                .getOrDefault(nation, HeadedPlayerTypes.HUMAN_PLAYER.getLabel());
    final JComboBox<String> view = new JComboBox<>(new String[] {type});
    view.setRenderer(new PlayerTypeLabelRenderer());
    view.setPrototypeDisplayValue(HeadedPlayerTypes.HUMAN_PLAYER.getLabel() + "      ");
    view.setEnabled(false);
    return view;
  }

  @Override
  public void cancel() {
    optionsRefresher.stop();
    clientModel.cancel();
  }

  @Override
  public Optional<String> getStartBlockedReason() {
    return Optional.of(I18n.text("startup.ClientSetupPanel.startBlocked"));
  }

  @Override
  public void postStartGame() {
    // nothing to do
  }

  @Override
  public ChatModel getChatModel() {
    return clientModel.getChatModel();
  }

  @Override
  public List<Action> getUserActions() {
    return List.of();
  }

  @Override
  public Optional<ILauncher> getLauncher() {
    throw new UnsupportedOperationException();
  }
}
