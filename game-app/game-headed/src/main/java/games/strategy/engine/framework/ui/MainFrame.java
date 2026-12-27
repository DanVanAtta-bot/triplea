package games.strategy.engine.framework.ui;

import com.google.common.base.Preconditions;
import games.strategy.engine.framework.lookandfeel.LookAndFeelSwingFrameListener;
import games.strategy.engine.framework.startup.ui.FormPanel;
import games.strategy.engine.framework.startup.ui.ToolPanel.Tool;
import games.strategy.engine.framework.startup.ui.panels.main.HeadedServerSetupModel;
import games.strategy.engine.framework.startup.ui.panels.main.MainPanel;
import games.strategy.engine.framework.startup.ui.panels.main.MainPanelBuilder;
import games.strategy.engine.framework.startup.ui.panels.main.game.selector.GameSelectorModel;
import games.strategy.engine.framework.ui.background.BackgroundTaskRunner;
import games.strategy.triplea.EngineImageLoader;
import games.strategy.triplea.settings.ClientSetting;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.annotation.Nullable;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import org.triplea.game.client.HeadedGameRunner;
import org.triplea.java.timer.Timers;
import org.triplea.swing.JFrameBuilder;

/** Represents the outermost JFrame, maintains the reference to it and controls access. */
public class MainFrame {

  private static MainFrame instance;

  private final JFrame mainJFrame;
  private final MainPanel mainPanel;
  private final HeadedServerSetupModel headedServerSetupModel;
  private final List<Runnable> quitActions = new ArrayList<>();

  private MainFrame(
      final HeadedServerSetupModel headedServerSetupModel,
      final GameSelectorModel gameSelectorModel) {
    this.headedServerSetupModel = headedServerSetupModel;
    mainJFrame =
        JFrameBuilder.builder()
            .title("TripleA")
            .iconImage(EngineImageLoader.loadFrameIcon())
            .windowClosedAction(HeadedGameRunner::exitGameIfNoWindowsVisible)
            .build();
    BackgroundTaskRunner.setMainFrame(mainJFrame);

    LookAndFeelSwingFrameListener.register(mainJFrame);

    final Runnable quitAction =
        () -> {
          quitActions.forEach(Runnable::run);
          mainJFrame.dispatchEvent(new WindowEvent(mainJFrame, WindowEvent.WINDOW_CLOSING));
        };

    mainPanel =
        new MainPanelBuilder(quitAction).buildMainPanel(headedServerSetupModel, gameSelectorModel);
    mainJFrame.add(mainPanel);
    mainJFrame.pack();
    final Rectangle screen =
        GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
    final Dimension minimum = mainJFrame.getSize();
    final Dimension defaultSize = LaunchWindowSize.compute(Optional.empty(), screen, minimum);
    mainJFrame.setSize(LaunchWindowSize.compute(savedWindowSize(), screen, minimum));
    mainJFrame.addComponentListener(
        new ComponentAdapter() {
          @Override
          public void componentResized(final ComponentEvent e) {
            if ((mainJFrame.getExtendedState() & Frame.MAXIMIZED_BOTH) != 0) {
              return;
            }
            // Only a size the user picked is remembered, so an untouched window keeps adapting
            // to whatever screen it next opens on.
            final boolean isDefault = mainJFrame.getSize().equals(defaultSize);
            ClientSetting.launchWindowWidth.setValue(isDefault ? null : mainJFrame.getWidth());
            ClientSetting.launchWindowHeight.setValue(isDefault ? null : mainJFrame.getHeight());
          }
        });

    headedServerSetupModel.setUi(mainJFrame);
  }

  private static Optional<Dimension> savedWindowSize() {
    return ClientSetting.launchWindowWidth
        .getValue()
        .flatMap(
            width ->
                ClientSetting.launchWindowHeight
                    .getValue()
                    .map(height -> new Dimension(width, height)));
  }

  public static void buildMainFrame(
      final HeadedServerSetupModel headedServerSetupModel,
      final GameSelectorModel gameSelectorModel) {
    Preconditions.checkState(instance == null);
    instance = new MainFrame(headedServerSetupModel, gameSelectorModel);
  }

  public static void show() {
    SwingUtilities.invokeLater(
        () -> {
          instance.mainJFrame.requestFocus();
          instance.mainJFrame.toFront();
          instance.mainJFrame.setLocationRelativeTo(null); // center on screen
          instance.mainJFrame.setVisible(true);
        });
  }

  public static void startGameDirectly(final HeadedServerSetupModel headedServerSetupModel) {
    Consumer<MainPanel> mainPanelLaunchAction =
        MainPanelBuilder.getMainPanelLaunchAction(headedServerSetupModel);
    SwingUtilities.invokeLater(() -> mainPanelLaunchAction.accept(instance.mainPanel));
  }

  public static void hide() {
    SwingUtilities.invokeLater(() -> instance.mainJFrame.setVisible(false));
  }

  /** False while the main window is hidden, eg during a game. */
  public static boolean canShowTools() {
    return instance != null && instance.headedServerSetupModel.canShowTools();
  }

  /** Empty while the main window is hidden, or if the component is in another window. */
  static Optional<MessageArea> findMessageArea(@Nullable final Component asking) {
    if (instance == null || !instance.mainJFrame.isVisible()) {
      return Optional.empty();
    }
    final Window window =
        asking instanceof Window w
            ? w
            : asking == null ? null : SwingUtilities.getWindowAncestor(asking);
    return window == null || window == instance.mainJFrame
        ? Optional.of(instance.mainPanel.getMessageArea())
        : Optional.empty();
  }

  /** Shows a tool beside the main menu; {@code onLeave} runs once another screen replaces it. */
  public static void showTool(final Tool tool, final JComponent content, final Runnable onLeave) {
    instance.headedServerSetupModel.showTool(tool, content, onLeave);
  }

  /**
   * Shows a form beside the main menu and waits for the answer. Not for the UI thread.
   *
   * @param newForm Creates the form, which passes the answer to the consumer.
   * @param onLeave Runs once another screen takes the place of the form.
   * @return Empty if the player leaves the form without an answer.
   */
  public static <T> Optional<T> ask(
      final Tool tool, final Function<Consumer<T>, FormPanel> newForm, final Runnable onLeave) {
    final CompletableFuture<Optional<T>> answer = new CompletableFuture<>();
    SwingUtilities.invokeLater(
        () ->
            showTool(
                tool,
                newForm.apply(value -> answer.complete(Optional.of(value))),
                () -> {
                  onLeave.run();
                  answer.complete(Optional.empty());
                }));
    return answer.join();
  }

  /**
   * Shows something in place of the current screen, which stays as it is, until {@link #closeCover}
   * or until the player goes to another screen.
   */
  public static void showCover(final JComponent cover) {
    instance.mainPanel.showCover(cover);
  }

  public static void closeCover() {
    instance.mainPanel.closeCover();
  }

  /** Goes back from a form of {@link #ask}. */
  public static void closeForm() {
    instance.headedServerSetupModel.showSelectType();
  }

  /** Stops hosting, or leaves the game that the player joined. */
  public static void leaveNetworkGame() {
    instance.headedServerSetupModel.showSelectType();
  }

  public static void addQuitAction(final Runnable onQuitAction) {
    instance.quitActions.add(onQuitAction);
  }

  /** Loads a saved game, behind a wait dialog. Returns false if it can't be loaded. */
  public static boolean openSaveFile(final Path file) {
    return instance.mainPanel.loadSaveFile(file);
  }

  public static void loadSaveFile(final Path file) {
    loadSaveFileImpl(file, Instant.now());
  }

  private static void loadSaveFileImpl(final Path file, final Instant startTime) {
    // This may be called at any time, including during start up.
    SwingUtilities.invokeLater(
        () -> {
          // If the MainPanel is up already, load the save file.
          if (instance != null) {
            instance.mainPanel.loadSaveFile(file);
            return;
          }

          if (Duration.between(startTime, Instant.now()).toSeconds() >= 60) {
            throw new IllegalStateException("MainFrame instance not created in 60s");
          }

          // Otherwise "recurse" with a 100ms delay to try again later.
          Timers.executeAfterDelay(
              100, TimeUnit.MILLISECONDS, () -> loadSaveFileImpl(file, startTime));
        });
  }
}
