package games.strategy.engine.framework.startup.ui;

import games.strategy.engine.framework.I18n;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import lombok.experimental.UtilityClass;
import org.triplea.swing.JButtonBuilder;
import org.triplea.swing.SectionHeader;
import org.triplea.swing.jpanel.GridBagConstraintsAnchor;
import org.triplea.swing.jpanel.GridBagConstraintsBuilder;
import org.triplea.swing.jpanel.GridBagConstraintsFill;

/** The part of a network game's setup screen that says where the game is hosted. */
@UtilityClass
class ConnectionSection {
  /**
   * @param addressLabel Whose address it is.
   */
  static JPanel create(
      final String playerName, final String addressLabel, final String address, final int port) {
    final JPanel section = new JPanel(new GridBagLayout());
    section.add(
        SectionHeader.create(I18n.text("startup.ServerSetupPanel.connection.Lbl")),
        new GridBagConstraintsBuilder(0, 0)
            .gridWidth(3)
            .weightX(1)
            .fill(GridBagConstraintsFill.HORIZONTAL)
            .insets(new Insets(16, 0, 4, 0))
            .build());
    final JButton copyAddress =
        new JButtonBuilder()
            .title(I18n.text("startup.ServerSetupPanel.btn.Copy.Lbl"))
            .toolTip(I18n.text("startup.ServerSetupPanel.btn.Copy.Tltp"))
            .actionListener(
                () ->
                    Toolkit.getDefaultToolkit()
                        .getSystemClipboard()
                        .setContents(new StringSelection(address + ":" + port), null))
            .build();
    addRow(section, 1, I18n.text("startup.ServerSetupPanel.infoPanel.Name.Lbl"), playerName);
    addRow(section, 2, addressLabel, address);
    addRow(section, 3, I18n.text("startup.ServerSetupPanel.infoPanel.Port.Lbl"), "" + port);
    addCell(section, 2, 2, copyAddress);
    return section;
  }

  private static void addRow(
      final JPanel section, final int row, final String label, final String value) {
    addCell(section, 0, row, new JLabel(label));
    // a value the player can select and copy but not edit, so it is drawn as text, not as a field
    final JTextField field = new JTextField(value);
    field.setEditable(false);
    field.setBorder(null);
    field.setOpaque(false);
    addCell(section, 1, row, field);
  }

  private static void addCell(
      final JPanel section, final int column, final int row, final JComponent content) {
    section.add(
        content,
        new GridBagConstraintsBuilder(column, row)
            .weightX(column == 2 ? 1 : 0)
            .anchor(GridBagConstraintsAnchor.WEST)
            .fill(GridBagConstraintsFill.NONE)
            .insets(new Insets(4, column == 0 ? 5 : 0, 0, 12))
            .build());
  }
}
