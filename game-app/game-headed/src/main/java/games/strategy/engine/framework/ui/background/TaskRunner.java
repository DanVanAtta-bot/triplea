package games.strategy.engine.framework.ui.background;

import com.google.common.base.Preconditions;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.swing.SwingWorker;
import lombok.Builder;
import org.triplea.java.function.ThrowingRunnable;

/**
 * Runs a background task with a wait screen in the foreground. Similar to {@see
 * BackgroundTaskRunner} except:
 *
 * <ul>
 *   <li>A cancelled task returns normally.
 *   <li>Does not throw exceptions, instead invokes an exception handler
 * </ul>
 *
 * @param <E> Exception type that can be thrown by the background task.
 */
@Builder
public class TaskRunner<E extends Exception> {
  /**
   * Error callback handler. The background task encounters an exception, the background task is
   * cancelled and this is invoked with the exception that occurred.
   */
  @Nonnull private final Consumer<E> exceptionHandler;

  /** Text that is displayed to user while a background action is being executed. */
  @Nonnull private final String waitDialogTitle;

  /**
   * Runs a task with a wait screen in the foreground, which the user can cancel. The screen closes
   * when the task completes. If there are any exceptions encountered, the {@see exceptionHandler}
   * {@code Consumer} property is called.
   *
   * @param backgroundAction The action to be executed.
   */
  public void run(final ThrowingRunnable<E> backgroundAction) {
    Preconditions.checkNotNull(backgroundAction);
    final AtomicReference<Exception> exceptionRef = new AtomicReference<>();
    final AtomicReference<SwingWorker<Void, Void>> workerRef = new AtomicReference<>();
    final WaitScreen waitScreen =
        new WaitScreen(
            BackgroundTaskRunner.getMainFrame(),
            waitDialogTitle,
            () -> workerRef.get().cancel(true));
    workerRef.set(buildBackgroundJobRunner(backgroundAction, exceptionRef, waitScreen));
    workerRef.get().execute();
    waitScreen.showAndWait();

    try {
      @SuppressWarnings("unchecked")
      final @Nullable E exception = (E) exceptionRef.get();
      if (exception != null) {
        exceptionHandler.accept(exception);
      }
    } catch (final ClassCastException e) {
      throw new IllegalStateException("Unexpected exception thrown", e);
    }
  }

  private SwingWorker<Void, Void> buildBackgroundJobRunner(
      final ThrowingRunnable<E> backgroundAction,
      final AtomicReference<Exception> exceptionRef,
      final WaitScreen waitScreen) {
    return new SwingWorker<>() {
      @Override
      protected Void doInBackground() {
        try {
          backgroundAction.run();
        } catch (final Exception e) {
          exceptionRef.set(e);
        }
        return null;
      }

      @Override
      protected void done() {
        waitScreen.close();
      }
    };
  }
}
