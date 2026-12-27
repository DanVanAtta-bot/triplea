package games.strategy.engine.framework.startup;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Optional;
import lombok.experimental.UtilityClass;

/** Provides convenience methods to read system properties. */
@UtilityClass
public final class SystemPropertyReader {

  public static Optional<InetAddress> customHost() {
    return Optional.ofNullable(System.getProperty("customHost"))
        .map(
            customHost -> {
              try {
                return InetAddress.getByName(customHost);
              } catch (final UnknownHostException e) {
                throw new IllegalArgumentException("Invalid host address: " + customHost);
              }
            });
  }

  public static Optional<Integer> customPort() {
    return Optional.ofNullable(Integer.getInteger("customPort"));
  }
}
