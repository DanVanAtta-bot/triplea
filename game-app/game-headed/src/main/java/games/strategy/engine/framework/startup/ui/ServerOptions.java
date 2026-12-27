package games.strategy.engine.framework.startup.ui;

import games.strategy.engine.framework.I18n;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import org.triplea.domain.data.UserName;
import org.triplea.swing.IntTextField;
import org.triplea.swing.JButtonBuilder;

/** The form for hosting a game. */
public class ServerOptions extends FormPanel {
  private static final long serialVersionUID = -9074816386666798281L;
  private final JTextField nameField = new JTextField(20);
  private final IntTextField portField = new IntTextField(0, Integer.MAX_VALUE);
  private final JCheckBox requirePasswordCheckBox = new JCheckBox();
  private final JPasswordField passwordField = new JPasswordField(20);
  private final JTextField comment = new JTextField(20);

  /**
   * @param isForLobby Whether the game is listed in the lobby: under the name of the login, which
   *     can't be changed, and with a comment.
   */
  public ServerOptions(
      final UserName defaultName,
      final int defaultPort,
      final boolean isForLobby,
      final Consumer<ServerOptions> onHost,
      final Runnable onCancel) {
    nameField.setText(defaultName.getValue());
    nameField.setEditable(!isForLobby);
    portField.setColumns(7);
    portField.setValue(defaultPort);
    requirePasswordCheckBox.addActionListener(
        e -> passwordField.setEnabled(requirePasswordCheckBox.isSelected()));
    passwordField.setEnabled(false);

    final JPanel fields = newFieldsPanel();
    addField(fields, I18n.text("startup.ServerSetupPanel.infoPanel.Name.Lbl"), nameField);
    addField(fields, I18n.text("startup.ServerSetupPanel.infoPanel.Port.Lbl"), portField);
    addField(fields, I18n.text("setup.ServerOptions.requirePassword"), requirePasswordCheckBox);
    addField(fields, I18n.text("common.password.Lbl"), passwordField);
    if (isForLobby) {
      addField(fields, I18n.text("setup.ServerOptions.comments"), comment);
    }

    final JButton hostButton =
        new JButtonBuilder(I18n.text("lobby.LobbyGamePanel.hostGame"))
            .actionListener(
                () -> {
                  if (isValidPort(getPort())) {
                    onHost.accept(this);
                  } else {
                    showError(I18n.text("setup.Common.invalidPort", getPort()));
                  }
                })
            .build();
    final JButton cancelButton =
        new JButtonBuilder(I18n.text("common.cancel")).actionListener(onCancel).build();
    layoutForm(
        I18n.text("lobby.LobbyGamePanel.hostGame"),
        fields,
        isForLobby ? comment : nameField,
        List.of(hostButton, cancelButton));
  }

  public String getPlayerName() {
    return toPlayerName(nameField.getText());
  }

  @Nullable
  public char[] getPassword() {
    return !requirePasswordCheckBox.isSelected() || passwordField.getPassword().length == 0
        ? null
        : passwordField.getPassword();
  }

  public int getPort() {
    return portField.getValue();
  }

  public String getComments() {
    return comment.getText();
  }
}
