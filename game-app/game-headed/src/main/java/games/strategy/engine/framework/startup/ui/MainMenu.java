package games.strategy.engine.framework.startup.ui;

import games.strategy.engine.auto.update.UpdatePanel;
import games.strategy.engine.framework.HtmlUtils;
import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.map.download.DownloadMapsWindow;
import games.strategy.engine.framework.startup.ui.ToolPanel.Tool;
import games.strategy.engine.framework.startup.ui.panels.main.HeadedServerSetupModel;
import games.strategy.engine.framework.startup.ui.posted.game.pbem.PbemSetupPanel;
import games.strategy.engine.framework.startup.ui.posted.game.pbf.PbfSetupPanel;
import games.strategy.engine.framework.ui.UserGuidePanel;
import games.strategy.engine.lobby.client.ui.LobbyPanel;
import games.strategy.triplea.EngineImageLoader;
import games.strategy.triplea.settings.SettingsWindow;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Frame;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.UIManager;
import org.triplea.swing.JButtonBuilder;
import org.triplea.swing.jpanel.GridBagConstraintsAnchor;
import org.triplea.swing.jpanel.GridBagConstraintsBuilder;
import org.triplea.swing.jpanel.GridBagConstraintsFill;
import tools.map.making.ui.MapCreator;

/**
 * The main menu: every way to play, then the tools. It stays at the left of the window on every
 * launch screen, with the entry of the screen shown lit.
 */
public class MainMenu extends JPanel {
  private static final long serialVersionUID = 5276031984417720356L;

  private static final int PRIMARY_FONT_INCREASE = 10;
  private static final int SECONDARY_FONT_INCREASE = 4;

  private final HeadedServerSetupModel model;
  private final JButton logo;
  private final JButton currentGame;
  private final JButton online;
  private final JButton local;
  private final JButton forum;
  private final JButton email;
  private final JButton host;
  private final JButton connect;
  private final Map<Tool, JButton> tools = new EnumMap<>(Tool.class);

  public MainMenu(final HeadedServerSetupModel model, final Runnable quitAction) {
    super(new BorderLayout());
    this.model = model;
    currentGame =
        newWayToPlay(
            "startup.SetupPanelModel.btn.CurrentGame.Lbl",
            "startup.SetupPanelModel.btn.CurrentGame.Tltp",
            model::returnToNetworkGame);
    online =
        newWayToPlay(
            "startup.SetupPanelModel.btn.PlayOnline.Lbl",
            "startup.SetupPanelModel.btn.PlayOnline.Tltp",
            model::login);
    local =
        newWayToPlay(
            "startup.SetupPanelModel.btn.StartLocalGame.Lbl",
            "startup.SetupPanelModel.btn.StartLocalGame.Tltp",
            model::showLocal);
    forum =
        newWayToPlay(
            "startup.SetupPanelModel.btn.PlayByForum.Lbl",
            "startup.SetupPanelModel.btn.PlayByForum.Tltp",
            model::showPbf);
    email =
        newWayToPlay(
            "startup.SetupPanelModel.btn.PlayByEmail.Lbl",
            "startup.SetupPanelModel.btn.PlayByEmail.Tltp",
            model::showPbem);
    host =
        newWayToPlay(
            "startup.SetupPanelModel.btn.HostNetworkGame.Lbl",
            "startup.SetupPanelModel.btn.PlayOnline.HostNetworkGame.Tltp",
            () -> new Thread(model::showServer).start());
    connect =
        newWayToPlay(
            "startup.SetupPanelModel.btn.ConnectToNetworkedGame.Lbl",
            "startup.SetupPanelModel.btn.PlayOnline.ConnectToNetworkedGame.Tltp",
            () -> new Thread(model::showClient).start());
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
            BorderFactory.createEmptyBorder(12, 12, 12, 12)));
    logo = newLogo();
    add(logo, BorderLayout.NORTH);
    // low windows can't hold all entries
    final JScrollPane entries =
        new JScrollPane(
            newEntryColumn(
                List.of(currentGame, online, local),
                List.of(forum, email, host, connect),
                newToolButtons(quitAction)),
            ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
    entries.setBorder(BorderFactory.createEmptyBorder());
    entries.getVerticalScrollBar().setUnitIncrement(16);
    add(entries, BorderLayout.CENTER);
  }

  /** Leads to the welcome screen. */
  private JButton newLogo() {
    final ImageIcon image =
        new ImageIcon(EngineImageLoader.loadImage("launch_screens", "triplea-logo.png"));
    final JButton button = new JButton(image);
    // not greyed out like the ways to play
    button.setDisabledIcon(image);
    LaunchScreenStyle.styleAsMenuItem(button, 0);
    final String name = I18n.text("startup.SetupPanelModel.btn.Welcome.Tltp");
    button.setToolTipText(name);
    button.getAccessibleContext().setAccessibleName(name);
    button.addActionListener(
        e -> {
          if (!(model.getPanel() instanceof MetaSetupPanel)) {
            model.showSelectType();
          }
        });
    return button;
  }

  private static JButton newWayToPlay(
      final String label, final String toolTip, final Runnable action) {
    final JButton button =
        new JButtonBuilder(I18n.text(label))
            .toolTipText(HtmlUtils.getHtml(I18n.text(toolTip)))
            .build();
    button.addActionListener(
        e -> {
          // showing the screen again would discard what was entered so far
          if (!button.isSelected()) {
            action.run();
          }
        });
    return button;
  }

  /** Lays out the entries of {@code primary} as large text, then the smaller other groups. */
  private static JPanel newEntryColumn(
      final List<JButton> primary, final List<JButton> secondary, final List<JButton> tools) {
    final JPanel entries = new JPanel(new GridBagLayout());
    addEntries(entries, primary, PRIMARY_FONT_INCREASE, 0);
    addEntries(entries, secondary, SECONDARY_FONT_INCREASE, 0);
    addEntries(entries, tools, SECONDARY_FONT_INCREASE, 24);
    final JPanel column = new JPanel(new BorderLayout());
    column.add(entries, BorderLayout.NORTH);
    return column;
  }

  private static void addEntries(
      final JPanel entries,
      final List<JButton> buttons,
      final int fontIncrease,
      final int spaceAbove) {
    for (final JButton button : buttons) {
      LaunchScreenStyle.styleAsMenuItem(button, fontIncrease);
      entries.add(
          button,
          new GridBagConstraintsBuilder(0, entries.getComponentCount())
              .anchor(GridBagConstraintsAnchor.WEST)
              .weightX(1)
              .fill(GridBagConstraintsFill.HORIZONTAL)
              .insets(new Insets(button == buttons.getFirst() ? spaceAbove : 0, 0, 0, 0))
              .build());
    }
  }

  /** Lights the entry that leads to the screen, none on the welcome screen. */
  public void showCurrent(final SetupPanel screen) {
    currentGame.setSelected(screen.getChatModel() != null);
    currentGame.setVisible(model.hasNetworkGame());
    // another game would end the one that others may have joined; the logo leads to saved games
    List.of(logo, local, forum, email, host, connect)
        .forEach(button -> button.setEnabled(!model.isInNetworkGame()));
    online.setSelected(screen instanceof LobbyPanel || isShowing(screen, Tool.LOGIN));
    local.setSelected(screen instanceof LocalSetupPanel);
    forum.setSelected(screen instanceof PbfSetupPanel);
    email.setSelected(screen instanceof PbemSetupPanel);
    host.setSelected(isShowing(screen, Tool.HOST));
    connect.setSelected(isShowing(screen, Tool.CONNECT));
    tools.forEach((tool, button) -> button.setSelected(isShowing(screen, tool)));
  }

  private static boolean isShowing(final SetupPanel screen, final Tool tool) {
    return screen instanceof ToolPanel toolPanel && toolPanel.getTool() == tool;
  }

  private List<JButton> newToolButtons(final Runnable quitAction) {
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
