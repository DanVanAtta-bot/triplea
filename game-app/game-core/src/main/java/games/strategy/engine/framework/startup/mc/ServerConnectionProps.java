package games.strategy.engine.framework.startup.mc;

import java.net.URI;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/**
 * Simple data class for parameter values to connect to a remote host server (EG: to connect to a
 * hosted game).
 */
@Builder
@AllArgsConstructor(access = AccessLevel.PACKAGE)
@Getter
public class ServerConnectionProps {
  /** Player name, the desired name for the current player connecting to remote host. */
  @Nonnull private final String name;

  /** Remote host address. */
  @Nonnull private final Integer port;

  /**
   * Password to use to connect to the remotely hosted game, this is set by the host of the game.
   */
  @Nullable private final char[] password;

  /** The lobby that lists the game; null if the game is not listed. */
  @Nullable private final URI lobbyUri;

  /** Shown beside the game in the lobby. */
  @Nonnull @Builder.Default private final String comments = "";
}
