package games.strategy.engine.framework.network.ui;

import com.google.common.base.Preconditions;
import games.strategy.engine.data.properties.GameProperties;
import games.strategy.engine.data.properties.IEditableProperty;
import games.strategy.engine.data.properties.PropertiesUi;
import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.startup.mc.IServerStartupRemote;
import games.strategy.engine.framework.ui.Messages;
import java.awt.Component;
import java.io.IOException;
import java.util.List;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import org.triplea.java.ThreadRunner;

/** A class for changing game options across all network nodes from a client node. */
@Slf4j
public class ChangeGameOptionsClientAction {

  public static void run(
      final Component parent, final byte[] oldBytes, final IServerStartupRemote serverRemote) {
    Preconditions.checkState(SwingUtilities.isEventDispatchThread(), "Should be run on EDT!");
    if (oldBytes.length == 0) {
      return;
    }
    try {
      final List<IEditableProperty<?>> properties = GameProperties.readEditableProperties(oldBytes);
      final PropertiesUi pui = new PropertiesUi(properties, true);
      // changing them in the ui changes the underlying properties,
      // but it doesn't change the hosts, so we need to send it back to the host.
      Messages.confirm(
          parent,
          I18n.text("setup.GameSelectorPanel.gameOptions"),
          pui,
          () ->
              ThreadRunner.runInNewThread(
                  () -> {
                    try {
                      serverRemote.changeToGameOptions(
                          GameProperties.writeEditableProperties(properties));
                    } catch (final IOException ex) {
                      log.error("Failed to write game properties", ex);
                    }
                  }));
    } catch (final IOException | ClassCastException ex) {
      log.error("Failed to read game properties", ex);
    }
  }
}
