package games.strategy.engine.framework.startup.ui;

import games.strategy.engine.auto.update.EngineVersionCheck;
import games.strategy.engine.framework.HtmlUtils;
import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.map.download.DownloadMapsWindow;
import games.strategy.engine.framework.startup.ui.panels.main.HeadedServerSetupModel;
import games.strategy.triplea.EngineImageLoader;
import games.strategy.triplea.UrlConstants;
import games.strategy.triplea.settings.SettingsWindow;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Frame;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import org.triplea.swing.JButtonBuilder;
import org.triplea.swing.SwingComponents;
import tools.map.making.ui.MapCreator;

/**
 * The main menu: choose local or multiplayer play, or open a tool. It stays at the left of the
 * window on every launch screen, with the entry of the screen shown lit.
 */
public class MainMenu extends JPanel {
  private static final long serialVersionUID = 5276031984417720356L;

  private final JButton singleplayer;
  private final JButton multiplayer;

  public MainMenu(final HeadedServerSetupModel model, final Runnable quitAction) {
    super(new BorderLayout());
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
            List.of(singleplayer, multiplayer), buildSecondaryButtons(quitAction)),
        BorderLayout.CENTER);
  }

  /** Lights the entry that leads to the screen, none on the welcome screen. */
  public void showCurrent(final SetupPanel screen) {
    final boolean local = screen instanceof LocalSetupPanel;
    singleplayer.setSelected(local);
    multiplayer.setSelected(!local && !(screen instanceof MetaSetupPanel));
  }

  private static List<JButton> buildSecondaryButtons(final Runnable quitAction) {
    return List.of(
        new JButtonBuilder(I18n.text("startup.SetupPanelModel.btn.DownloadMaps.Lbl"))
            .actionListener(DownloadMapsWindow::showDownloadMapsWindow)
            .build(),
        new JButtonBuilder(I18n.text("startup.SetupPanelModel.btn.EnginePreferences.Lbl"))
            .toolTipText(I18n.text("startup.SetupPanelModel.btn.EnginePreferences.Tltp"))
            .actionListener(c -> SettingsWindow.INSTANCE.open(frameOf(c)))
            .build(),
        new JButtonBuilder(I18n.text("startup.SetupPanelModel.btn.MapCreatorTools.Lbl"))
            .actionListener(MapCreator::openMapCreatorWindow)
            .build(),
        new JButtonBuilder(I18n.text("startup.SetupPanelModel.btn.CheckForUpdates.Lbl"))
            .actionListener(c -> EngineVersionCheck.checkNow(frameOf(c)))
            .build(),
        new JButtonBuilder(I18n.text("startup.SetupPanelModel.btn.UserGuideHelp.Lbl"))
            .actionListener(
                c ->
                    SwingComponents.newOpenUrlConfirmationDialog(
                        frameOf(c), UrlConstants.USER_GUIDE))
            .build(),
        new JButtonBuilder(I18n.text("startup.MainPanel.btn.Quit.Lbl"))
            .toolTipText(I18n.text("startup.MainPanel.btn.Quit.Tltp"))
            .actionListener(quitAction)
            .build());
  }

  private static Frame frameOf(final Component component) {
    return JOptionPane.getFrameForComponent(component);
  }
}
