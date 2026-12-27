package games.strategy.engine.lobby.client.ui.action;

import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.ui.Messages;
import java.util.Collection;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import javax.annotation.Nonnull;
import javax.swing.Action;
import javax.swing.JFrame;
import lombok.Builder;
import lombok.extern.slf4j.Slf4j;
import org.triplea.http.client.lobby.game.lobby.watcher.LobbyGameListing;
import org.triplea.http.client.web.socket.client.connections.PlayerToLobbyConnection;
import org.triplea.java.concurrency.AsyncRunner;
import org.triplea.swing.SwingAction;

/** Lists the players that are present in a game (both playing and observing). */
@Builder
@Slf4j
public class ShowPlayersAction {
  @Nonnull private final Supplier<LobbyGameListing> gameIdSelection;
  @Nonnull private final PlayerToLobbyConnection playerToLobbyConnection;
  @Nonnull private final JFrame parentWindow;

  public Action buildSwingAction() {
    return SwingAction.of(
        I18n.text("lobby.ShowPlayersAction.name"),
        () ->
            AsyncRunner.runAsync(() -> showPlayersInGame(gameIdSelection.get()))
                .exceptionally(e -> log.info("Failed to fetch players in game", e)));
  }

  private void showPlayersInGame(final LobbyGameListing lobbyGameListing) {
    final Collection<String> playersInGame =
        playerToLobbyConnection.fetchPlayersInGame(lobbyGameListing.getGameId());

    Messages.showText(
        parentWindow,
        I18n.text("lobby.ShowPlayersAction.title", lobbyGameListing.getLobbyGame().getHostName()),
        playersInGame.stream().sorted().collect(Collectors.joining("\n")));
  }
}
