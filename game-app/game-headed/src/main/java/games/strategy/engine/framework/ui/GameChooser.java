package games.strategy.engine.framework.ui;

import com.formdev.flatlaf.FlatClientProperties;
import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.map.file.system.loader.InstalledMapsListing;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.KeyStroke;
import lombok.experimental.UtilityClass;
import org.triplea.swing.JButtonBuilder;
import org.triplea.swing.JLabelBuilder;
import org.triplea.swing.SwingComponents;

/** Lets the player select a game (map) from the installed ones, in place of the current screen. */
@UtilityClass
public class GameChooser {

  /**
   * Shows the games, until the player selects or cancels.
   *
   * @param gameChosenCallback The callback invoked when a game is chosen.
   */
  public static void chooseGame(
      final InstalledMapsListing installedMapsListing,
      final String gameName,
      final Consumer<Path> gameChosenCallback) {

    final JPanel chooser = new JPanel(new BorderLayout());

    final DefaultListModel<DefaultGameChooserEntry> gameChooserModel = new DefaultListModel<>();
    installedMapsListing //
        .createGameChooserEntries()
        .forEach(gameChooserModel::addElement);

    final JList<DefaultGameChooserEntry> gameList = new JList<>(gameChooserModel);
    if (gameName == null || gameName.equals("-")) {
      gameList.setSelectedIndex(0);
    } else {
      IntStream.range(0, gameChooserModel.size())
          .mapToObj(gameChooserModel::get)
          .filter(entry -> entry.getGameName().equals(gameName))
          .findAny()
          .ifPresent(entry -> gameList.setSelectedValue(entry, true));
    }

    final JLabel titleLabel = new JLabel(I18n.text("setup.GameChooser.title"));
    titleLabel.putClientProperty(FlatClientProperties.STYLE_CLASS, "h1");
    titleLabel.setBorder(BorderFactory.createEmptyBorder(12, 10, 0, 10));

    final JSplitPane mainSplit = new JSplitPane();
    mainSplit.setDividerLocation(250);
    mainSplit.setResizeWeight(0.0);
    chooser.add(mainSplit, BorderLayout.CENTER);
    final JPanel leftPanel = new JPanel();
    leftPanel.setLayout(new GridBagLayout());
    leftPanel.add(
        new JLabelBuilder(I18n.text("setup.GameChooser.games")).adjustFontSize(2).bold().build(),
        new GridBagConstraints(
            0,
            0,
            1,
            1,
            0,
            0,
            GridBagConstraints.WEST,
            GridBagConstraints.NONE,
            new Insets(10, 10, 10, 10),
            0,
            0));

    final JScrollPane listScroll = SwingComponents.newJScrollPane(gameList);
    listScroll.setMinimumSize(new Dimension(200, 0));
    leftPanel.add(
        listScroll,
        new GridBagConstraints(
            0,
            1,
            1,
            1,
            1.0,
            1.0,
            GridBagConstraints.EAST,
            GridBagConstraints.BOTH,
            new Insets(0, 10, 0, 0),
            0,
            0));
    mainSplit.setLeftComponent(leftPanel);

    final GameNotesView notesPanel = new GameNotesView();
    Optional.ofNullable(gameList.getSelectedValue())
        .map(DefaultGameChooserEntry::readGameNotes)
        .ifPresent(notesPanel::setText);

    final JPanel infoPanel = new JPanel();
    infoPanel.setLayout(new BorderLayout());
    infoPanel.add(Box.createVerticalStrut(10), BorderLayout.NORTH);
    infoPanel.add(Box.createHorizontalStrut(10), BorderLayout.WEST);
    infoPanel.add(SwingComponents.newJScrollPane(notesPanel), BorderLayout.CENTER);

    mainSplit.setRightComponent(infoPanel);
    mainSplit.setBorder(null);

    final Runnable selectAndReturn =
        () -> {
          MainFrame.closeCover();
          Optional.ofNullable(gameList.getSelectedValue())
              .flatMap(DefaultGameChooserEntry::getGameXmlFilePath)
              .ifPresent(gameChosenCallback);
        };

    final JButton cancelButton =
        new JButtonBuilder(I18n.text("common.cancel"))
            .actionListener(MainFrame::closeCover)
            .build();
    chooser.registerKeyboardAction(
        e -> MainFrame.closeCover(),
        KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
        JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
    // not on the buttons: there, it presses the one with the focus
    mainSplit.registerKeyboardAction(
        e -> selectAndReturn.run(),
        KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0),
        JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);

    final JButton okButton =
        new JButtonBuilder(I18n.text("common.ok")).actionListener(selectAndReturn).build();
    okButton.putClientProperty(FlatClientProperties.STYLE_CLASS, "primary");
    final JPanel buttonsPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 5, 8));
    buttonsPanel.add(okButton);
    buttonsPanel.add(cancelButton);
    chooser.add(buttonsPanel, BorderLayout.SOUTH);

    gameList.addListSelectionListener(
        e -> {
          if (!e.getValueIsAdjusting()) {
            Optional.ofNullable(gameList.getSelectedValue())
                .map(DefaultGameChooserEntry::readGameNotes)
                .ifPresent(notesPanel::setText);
          }
        });
    gameList.addMouseListener(
        new MouseAdapter() {
          @Override
          public void mouseClicked(final MouseEvent event) {
            if (event.getClickCount() == 2) {
              selectAndReturn.run();
            }
          }
        });

    chooser.add(titleLabel, BorderLayout.NORTH);
    MainFrame.showCover(chooser);
    gameList.requestFocusInWindow();
    gameList.ensureIndexIsVisible(gameList.getSelectedIndex());
  }
}
