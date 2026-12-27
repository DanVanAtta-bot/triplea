package games.strategy.engine.framework.startup.ui;

import games.strategy.engine.framework.I18n;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTextField;
import org.triplea.swing.IntTextField;
import org.triplea.swing.JButtonBuilder;

/** The form for joining a game by its address. */
public class ClientOptions extends FormPanel {
  private static final long serialVersionUID = 8036055679545539809L;
  private final JTextField nameField = new JTextField(20);
  private final JTextField addressField = new JTextField(20);
  private final IntTextField portField = new IntTextField(0, Integer.MAX_VALUE);

  public ClientOptions(
      final String defaultName,
      final int defaultPort,
      final String defaultAddress,
      final Consumer<ClientOptions> onConnect,
      final Runnable onCancel) {
    nameField.setText(defaultName);
    portField.setColumns(7);
    portField.setValue(defaultPort);
    addressField.setText(defaultAddress);

    final JPanel fields = newFieldsPanel();
    addField(fields, I18n.text("startup.ServerSetupPanel.infoPanel.Name.Lbl"), nameField);
    addField(fields, I18n.text("setup.ClientOptions.serverPort"), portField);
    addField(fields, I18n.text("setup.ClientOptions.serverAddress"), addressField);

    final JButton connectButton =
        new JButtonBuilder(I18n.text("setup.ClientOptions.connect"))
            .actionListener(
                () -> {
                  if (isValidPort(getPort())) {
                    showProgress(I18n.text("setup.ClientOptions.connecting"));
                    onConnect.accept(this);
                  } else {
                    showError(I18n.text("setup.Common.invalidPort", getPort()));
                  }
                })
            .build();
    final JButton cancelButton =
        new JButtonBuilder(I18n.text("common.cancel")).actionListener(onCancel).build();
    layoutForm(
        I18n.text("startup.SetupPanelModel.btn.ConnectToNetworkedGame.Lbl"),
        fields,
        addressField,
        List.of(connectButton, cancelButton));
  }

  public String getPlayerName() {
    return toPlayerName(nameField.getText());
  }

  public String getAddress() {
    return addressField.getText().trim();
  }

  public int getPort() {
    return portField.getValue();
  }
}
