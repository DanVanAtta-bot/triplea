package games.strategy.engine.lobby.client.login;

import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.startup.ui.FormPanel;
import games.strategy.triplea.settings.BooleanClientSettingPersistence;
import games.strategy.triplea.settings.ClientSetting;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import org.triplea.domain.data.UserName;
import org.triplea.http.client.lobby.LobbyConstants;
import org.triplea.java.Sha512Hasher;
import org.triplea.swing.JButtonBuilder;
import org.triplea.swing.JCheckBoxBuilder;

final class LoginPanel extends FormPanel {
  private static final long serialVersionUID = -1115199161238394717L;

  private final JPasswordField password = new JPasswordField(20);
  private final JTextField username = new JTextField(20);
  private final JCheckBox rememberPassword =
      new JCheckBoxBuilder(I18n.text("common.rememberPassword"))
          .bind(new BooleanClientSettingPersistence(ClientSetting.rememberLoginPassword))
          .build();
  private final JCheckBox anonymousLogin =
      new JCheckBoxBuilder(I18n.text("lobby.LoginPanel.anonymousLogin"))
          .bind(new BooleanClientSettingPersistence(ClientSetting.loginAnonymously))
          .actionListener(selected -> updateComponents())
          .build();
  private final JLabel passwordLabel = new JLabel(I18n.text("common.password.Lbl"));

  LoginPanel(
      final Consumer<LoginPanel> onLogin,
      final Runnable onCreateAccount,
      final Runnable onForgotPassword,
      final Runnable onCancel) {
    username.setText(String.valueOf(ClientSetting.lobbyLoginName.getValue().orElse(new char[0])));
    password.setText(
        String.valueOf(ClientSetting.lobbySavedPassword.getValue().orElse(new char[0])));

    final JPanel fields = newFieldsPanel();
    addField(fields, I18n.text("common.username.Lbl"), username);
    addField(fields, passwordLabel, password);
    addField(fields, "", rememberPassword);
    addField(fields, "", anonymousLogin);

    layoutForm(
        I18n.text("lobby.LoginPanel.banner"),
        fields,
        username,
        List.of(
            new JButtonBuilder(I18n.text("lobby.LoginPanel.login"))
                .actionListener(
                    () ->
                        findMistake()
                            .ifPresentOrElse(
                                this::showError,
                                () -> {
                                  saveLogin();
                                  onLogin.accept(this);
                                }))
                .build(),
            new JButtonBuilder(I18n.text("lobby.LoginPanel.createAccount"))
                .actionListener(onCreateAccount)
                .build(),
            new JButtonBuilder(I18n.text("lobby.LoginPanel.forgotPassword"))
                .actionListener(onForgotPassword)
                .build(),
            new JButtonBuilder(I18n.text("common.cancel")).actionListener(onCancel).build()));
    updateComponents();
  }

  private Optional<String> findMistake() {
    final Optional<String> nameMistake = UserName.validate(username.getText());
    if (nameMistake.isPresent() || anonymousLogin.isSelected()) {
      return nameMistake;
    }
    final int passwordLength = password.getPassword().length;
    if (passwordLength == 0) {
      return Optional.of(I18n.text("lobby.LoginPanel.enterPassword"));
    }
    return passwordLength < LobbyConstants.PASSWORD_MIN_LENGTH
        ? Optional.of(
            I18n.text("lobby.LoginPanel.passwordTooShort", LobbyConstants.PASSWORD_MIN_LENGTH))
        : Optional.empty();
  }

  private void saveLogin() {
    ClientSetting.lobbyLoginName.setValue(username.getText().toCharArray());
    if (rememberPassword.isSelected()) {
      ClientSetting.lobbySavedPassword.setValueAndFlush(password.getPassword());
    } else {
      ClientSetting.lobbySavedPassword.resetValue();
    }
  }

  private void updateComponents() {
    List.of(rememberPassword, passwordLabel, password)
        .forEach(component -> component.setEnabled(!anonymousLogin.isSelected()));
    if (anonymousLogin.isSelected()) {
      password.setText("");
    }
  }

  String getUserName() {
    return username.getText();
  }

  String getPassword() {
    return Sha512Hasher.hashPasswordWithSalt(new String(password.getPassword()));
  }

  boolean isAnonymous() {
    return anonymousLogin.isSelected();
  }
}
