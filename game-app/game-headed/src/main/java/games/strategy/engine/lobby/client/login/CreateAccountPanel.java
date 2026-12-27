package games.strategy.engine.lobby.client.login;

import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.startup.ui.FormPanel;
import games.strategy.triplea.settings.BooleanClientSettingPersistence;
import games.strategy.triplea.settings.ClientSetting;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import org.triplea.domain.data.PlayerEmailValidation;
import org.triplea.domain.data.UserName;
import org.triplea.http.client.lobby.LobbyConstants;
import org.triplea.java.Sha512Hasher;
import org.triplea.swing.JButtonBuilder;
import org.triplea.swing.JCheckBoxBuilder;
import org.triplea.swing.JTextFieldBuilder;
import org.triplea.swing.KeyTypeValidator;

/** The panel used to create a new lobby account or update an existing lobby account. */
public final class CreateAccountPanel extends FormPanel {
  private static final long serialVersionUID = 2285956517232671122L;
  public static final int ACCOUNT_PASSWORD_MIN_LENGTH = 5;

  private final JTextField usernameField =
      JTextFieldBuilder.builder().columns(20).maxLength(LobbyConstants.USERNAME_MAX_LENGTH).build();
  private final JTextField emailField =
      JTextFieldBuilder.builder().columns(20).maxLength(LobbyConstants.EMAIL_MAX_LENGTH).build();
  private final JPasswordField passwordField = new JPasswordField(20);
  private final JPasswordField passwordConfirmField = new JPasswordField(20);
  private final JButton okButton;

  CreateAccountPanel(final Consumer<CreateAccountPanel> onCreate, final Runnable onCancel) {
    final JPanel fields = newFieldsPanel();
    addField(fields, I18n.text("common.username.Lbl"), usernameField);
    addField(fields, I18n.text("common.password.Lbl"), passwordField);
    addField(fields, I18n.text("lobby.CreateAccountPanel.confirmPassword"), passwordConfirmField);
    addField(fields, I18n.text("lobby.CreateAccountPanel.email"), emailField);
    addField(
        fields,
        "",
        new JCheckBoxBuilder(I18n.text("common.rememberPassword"))
            .bind(new BooleanClientSettingPersistence(ClientSetting.rememberLoginPassword))
            .build());

    okButton =
        new JButtonBuilder(I18n.text("lobby.LoginPanel.createAccount"))
            .actionListener(() -> onCreate.accept(this))
            .build();
    layoutForm(
        I18n.text("lobby.CreateAccountPanel.banner"),
        fields,
        usernameField,
        List.of(
            okButton,
            new JButtonBuilder(I18n.text("common.cancel")).actionListener(onCancel).build()));
    okButton.setEnabled(false);

    List.of(passwordField, passwordConfirmField, emailField)
        .forEach(
            inputField ->
                new KeyTypeValidator()
                    .attachKeyTypeValidator(
                        inputField,
                        textInput -> validationMessage().isEmpty(),
                        valid -> showValidity()));
  }

  private void showValidity() {
    final Optional<String> mistake = validationMessage();
    showError(mistake.orElse(""));
    okButton.setEnabled(mistake.isEmpty());
    okButton.setToolTipText(
        mistake.orElseGet(() -> I18n.text("lobby.CreateAccountPanel.okTooltip")));
  }

  private Optional<String> validationMessage() {
    if (!Arrays.equals(passwordField.getPassword(), passwordConfirmField.getPassword())) {
      return Optional.of(I18n.text("lobby.CreateAccountPanel.passwordsMustMatch"));
    } else if (!PlayerEmailValidation.isValid(emailField.getText())) {
      return Optional.of(I18n.text("lobby.CreateAccountPanel.emailInvalid"));
    } else if (!UserName.isValid(usernameField.getText())) {
      return UserName.validate(usernameField.getText());
    } else if (emailField.getText().isEmpty()) {
      return Optional.of(I18n.text("lobby.CreateAccountPanel.enterEmail"));
    } else if (passwordField.getPassword().length == 0) {
      return Optional.of(I18n.text("lobby.CreateAccountPanel.enterPassword"));
    } else if (passwordField.getPassword().length < ACCOUNT_PASSWORD_MIN_LENGTH) {
      return Optional.of(
          I18n.text(
              "lobby.CreateAccountPanel.passwordTooShort", LobbyConstants.PASSWORD_MIN_LENGTH));
    }
    return Optional.empty();
  }

  public String getPassword() {
    return Sha512Hasher.hashPasswordWithSalt(new String(passwordField.getPassword()));
  }

  String getEmail() {
    return emailField.getText();
  }

  String getUsername() {
    return usernameField.getText();
  }
}
