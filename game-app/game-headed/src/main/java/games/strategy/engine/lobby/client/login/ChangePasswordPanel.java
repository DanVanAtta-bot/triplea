package games.strategy.engine.lobby.client.login;

import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.startup.ui.FormPanel;
import games.strategy.triplea.settings.BooleanClientSettingPersistence;
import games.strategy.triplea.settings.ClientSetting;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import org.triplea.java.Sha512Hasher;
import org.triplea.swing.JButtonBuilder;
import org.triplea.swing.JCheckBoxBuilder;

/** The form to change the password, also after a login with a temporary one. */
final class ChangePasswordPanel extends FormPanel {
  private static final long serialVersionUID = 1L;

  private final JPasswordField passwordField = new JPasswordField(20);
  private final JPasswordField passwordConfirmField = new JPasswordField(20);
  private final JCheckBox rememberPassword =
      new JCheckBoxBuilder(I18n.text("common.rememberPassword"))
          .bind(new BooleanClientSettingPersistence(ClientSetting.rememberLoginPassword))
          .build();

  ChangePasswordPanel(final Consumer<ChangePasswordPanel> onChange, final Runnable onCancel) {
    final JPanel fields = newFieldsPanel();
    addField(fields, I18n.text("common.password.Lbl"), passwordField);
    addField(fields, I18n.text("lobby.ChangePasswordPanel.confirmPassword"), passwordConfirmField);
    addField(fields, "", rememberPassword);
    layoutForm(
        I18n.text("lobby.ChangePasswordPanel.banner"),
        fields,
        passwordField,
        List.of(
            new JButtonBuilder(I18n.text("common.ok"))
                .actionListener(
                    () ->
                        findMistake().ifPresentOrElse(this::showError, () -> onChange.accept(this)))
                .build(),
            new JButtonBuilder(I18n.text("common.cancel")).actionListener(onCancel).build()));
  }

  private Optional<String> findMistake() {
    if (!Arrays.equals(passwordField.getPassword(), passwordConfirmField.getPassword())) {
      return Optional.of(I18n.text("lobby.ChangePasswordPanel.passwordsMustMatch"));
    }
    return passwordField.getPassword().length < CreateAccountPanel.ACCOUNT_PASSWORD_MIN_LENGTH
        ? Optional.of(I18n.text("lobby.ChangePasswordPanel.passwordTooShort"))
        : Optional.empty();
  }

  String getPassword() {
    return Sha512Hasher.hashPasswordWithSalt(String.valueOf(passwordField.getPassword()));
  }

  /** Once the lobby has accepted the password. */
  void rememberPassword() {
    if (rememberPassword.isSelected()) {
      ClientSetting.lobbySavedPassword.setValueAndFlush(passwordField.getPassword());
    } else {
      ClientSetting.lobbySavedPassword.resetValue();
    }
  }
}
