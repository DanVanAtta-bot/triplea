package games.strategy.engine.framework.startup.ui.posted.game.pbf.test.post;

import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.ui.Messages;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import javax.swing.JOptionPane;

public class SwingTestPostProgressDisplayFactory implements Supplier<TestPostProgressDisplay> {

  @Override
  public TestPostProgressDisplay get() {
    final CompletableFuture<Integer> progress =
        Messages.show(
            null,
            JOptionPane.PLAIN_MESSAGE,
            I18n.text("setup.SwingTestPostProgressDisplayFactory.title"),
            I18n.text("setup.SwingTestPostProgressDisplayFactory.testing"));

    return new TestPostProgressDisplay() {
      @Override
      public void showSuccess(final String message) {
        Messages.showInfo(
            null,
            I18n.text("setup.SwingTestPostProgressDisplayFactory.title"),
            I18n.text("setup.SwingTestPostProgressDisplayFactory.success"));
      }

      @Override
      public void showFailure(final Throwable throwable) {
        Messages.showWarning(
            null,
            I18n.text("setup.SwingTestPostProgressDisplayFactory.title"),
            throwable.getMessage());
      }

      @Override
      public void close() {
        progress.complete(JOptionPane.CLOSED_OPTION);
      }
    };
  }
}
