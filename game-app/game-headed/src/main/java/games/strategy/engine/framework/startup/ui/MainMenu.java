package games.strategy.engine.framework.startup.ui;

import games.strategy.engine.auto.update.UpdatePanel;
import games.strategy.engine.framework.HtmlUtils;
import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.map.download.DownloadMapsWindow;
import games.strategy.engine.framework.startup.ui.ToolPanel.Tool;
import games.strategy.engine.framework.startup.ui.panels.main.HeadedServerSetupModel;
import games.strategy.engine.framework.ui.UserGuidePanel;
import games.strategy.engine.lobby.client.ui.LobbyPanel;
import games.strategy.triplea.EngineImageLoader;
import games.strategy.triplea.settings.SettingsWindow;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Frame;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import org.triplea.swing.JButtonBuilder;
import tools.map.making.ui.MapCreator;

/**
 * The main menu: choose local or multiplayer play, or open a tool. It stays at the left of the
 * window on every launch screen, with the entry of the screen shown lit.
 */
public class MainMenu extends JPanel {
  private static final long serialVersionUID = 5276031984417720356L;

  private final transient HeadedServerSetupModel model;
  private final JButton singleplayer;
  private final JButton multiplayer;
  private final JButton lobby;
  private final Map<Tool, JButton> tools = new EnumMap<>(Tool.class);

  public MainMenu(final HeadedServerSetupModel model, final Runnable quitAction) {
    super(new BorderLayout());
    this.model = model;
    singleplayer =
        new JButtonBuilder(I18n.text("startup.SetupPanelModel.btn.StartLocalGame.Lbl"))
            .toolTipText(
                HtmlUtils.getHtml(I18n.text("startup.SetupPanelModel.btn.StartLocalGame.Tltp")))
            .actionListener(
                () -> {
                  // showing it again would discard the players chosen so far
                  if (!(model.getPanel() instanceof LocalSetupPanel)) {
                    model.showLocal();
                  }
                })
            .build();
    multiplayer =
        new JButtonBuilder(I18n.text("startup.SetupPanelModel.btn.Multiplayer.Lbl"))
            .toolTipText(
                HtmlUtils.getHtml(I18n.text("startup.SetupPanelModel.btn.Multiplayer.Tltp")))
            .actionListener(model::showMultiplayer)
            .build();
    lobby =
        new JButtonBuilder(I18n.text("startup.MainMenu.btn.Lobby.Lbl"))
            .actionListener(model::login)
            .build();
    tools.put(
        Tool.MAPS,
        new JButtonBuilder(I18n.text("startup.SetupPanelModel.btn.DownloadMaps.Lbl"))
            .actionListener(DownloadMapsWindow::showDownloadMapsWindow)
            .build());
    tools.put(
        Tool.PREFERENCES,
        new JButtonBuilder(I18n.text("startup.SetupPanelModel.btn.EnginePreferences.Lbl"))
            .toolTipText(I18n.text("startup.SetupPanelModel.btn.EnginePreferences.Tltp"))
            .actionListener(c -> SettingsWindow.INSTANCE.open(frameOf(c)))
            .build());
    tools.put(
        Tool.MAP_CREATOR,
        new JButtonBuilder(I18n.text("startup.SetupPanelModel.btn.MapCreatorTools.Lbl"))
            .actionListener(
                () -> {
                  // opening it again would discard what was entered so far
                  if (!isShowing(model.getPanel(), Tool.MAP_CREATOR)) {
                    model.showTool(Tool.MAP_CREATOR, MapCreator.newPanel(), () -> {});
                  }
                })
            .build());
    tools.put(
        Tool.UPDATES,
        new JButtonBuilder(I18n.text("startup.SetupPanelModel.btn.CheckForUpdates.Lbl"))
            .actionListener(() -> model.showTool(Tool.UPDATES, new UpdatePanel(), () -> {}))
            .build());
    tools.put(
        Tool.USER_GUIDE,
        new JButtonBuilder(I18n.text("startup.SetupPanelModel.btn.UserGuideHelp.Lbl"))
            .actionListener(() -> model.showTool(Tool.USER_GUIDE, new UserGuidePanel(), () -> {}))
            .build());
    setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 0, 1, UIManager.getColor("Separator.foreground")),
            BorderFactory.createEmptyBorder(24, 12, 24, 12)));
    final JLabel logo =
        new JLabel(
            new ImageIcon(EngineImageLoader.loadImage("launch_screens", "triplea-logo.png")));
    logo.setBorder(BorderFactory.createEmptyBorder(0, LaunchScreenStyle.INDENT, 24, 0));
    logo.setHorizontalAlignment(SwingConstants.LEADING);
    add(logo, BorderLayout.NORTH);
    add(
        MenuPanel.newEntryColumn(
            List.of(singleplayer, multiplayer, lobby), buildSecondaryButtons(quitAction)),
        BorderLayout.CENTER);
  }

  /** Lights the entry that leads to the screen, none on the welcome screen. */
  public void showCurrent(final SetupPanel screen) {
    final boolean local = screen instanceof LocalSetupPanel;
    singleplayer.setSelected(local);
    lobby.setVisible(model.isInLobby());
    lobby.setSelected(screen instanceof LobbyPanel);
    multiplayer.setSelected(
        !local
            && !(screen instanceof LobbyPanel)
            && (!(screen instanceof ToolPanel) || isShowing(screen, Tool.MULTIPLAYER))
            && !(screen instanceof MetaSetupPanel));
    tools.forEach((tool, button) -> button.setSelected(isShowing(screen, tool)));
  }

  private static boolean isShowing(final SetupPanel screen, final Tool tool) {
    return screen instanceof ToolPanel toolPanel && toolPanel.getTool() == tool;
  }

  private List<JButton> buildSecondaryButtons(final Runnable quitAction) {
    return List.of(
        tools.get(Tool.MAPS),
        tools.get(Tool.PREFERENCES),
        tools.get(Tool.MAP_CREATOR),
        tools.get(Tool.UPDATES),
        tools.get(Tool.USER_GUIDE),
        new JButtonBuilder(I18n.text("startup.MainPanel.btn.Quit.Lbl"))
            .toolTipText(I18n.text("startup.MainPanel.btn.Quit.Tltp"))
            .actionListener(quitAction)
            .build());
  }

  private static Frame frameOf(final Component component) {
    return JOptionPane.getFrameForComponent(component);
  }
}
