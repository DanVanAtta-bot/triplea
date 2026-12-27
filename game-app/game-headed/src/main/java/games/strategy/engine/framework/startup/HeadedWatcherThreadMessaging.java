package games.strategy.engine.framework.startup;

import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.ui.MainFrame;
import games.strategy.engine.framework.ui.Messages;
import games.strategy.triplea.UrlConstants;
import java.awt.Component;
import javax.swing.SwingUtilities;
import lombok.AllArgsConstructor;
import org.triplea.awt.OpenFileUtility;

/** Shows UI notifications to the user. */
@AllArgsConstructor
public class HeadedWatcherThreadMessaging implements WatcherThreadMessaging {
  private final Component parent;

  @Override
  public void handleCurrentGameHostNotReachable() {
    SwingUtilities.invokeLater(
        () -> {
          // first, as the host could leave the message open
          MainFrame.leaveNetworkGame();
          Messages.confirm(
              parent,
              I18n.text("setup.WatcherThreadMessaging.viewUserGuide.title"),
              I18n.text("setup.WatcherThreadMessaging.notReachable")
                  + "\n"
                  + I18n.text("setup.WatcherThreadMessaging.viewUserGuide"),
              () -> OpenFileUtility.openUrl(parent, UrlConstants.USER_GUIDE));
        });
  }
}
