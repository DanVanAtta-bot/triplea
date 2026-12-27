package games.strategy.engine.auto.update;

import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.map.download.DownloadMapsWindow;
import games.strategy.engine.framework.map.download.MapDownloadController;
import games.strategy.engine.framework.ui.Messages;

final class TutorialMapCheck {
  private TutorialMapCheck() {}

  static void checkForTutorialMap() {
    final boolean promptToDownloadTutorialMap =
        MapDownloadController.shouldPromptToDownloadTutorialMap();
    MapDownloadController.preventPromptToDownloadTutorialMap();
    if (!promptToDownloadTutorialMap) {
      return;
    }

    Messages.confirm(
        null,
        I18n.text("setup.TutorialMapCheck.title"),
        I18n.text("setup.TutorialMapCheck.message"),
        I18n.text("setup.DownloadMapsWindow.install"),
        () -> DownloadMapsWindow.showDownloadMapsWindowAndDownload("Tutorial"));
  }
}
