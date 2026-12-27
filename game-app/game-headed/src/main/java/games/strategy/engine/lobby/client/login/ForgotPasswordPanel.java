package games.strategy.engine.lobby.client.login;

import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.startup.ui.FormPanel;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import javax.swing.JPanel;
import javax.swing.JTextField;
import org.triplea.domain.data.PlayerEmailValidation;
import org.triplea.domain.data.UserName;
import org.triplea.http.client.lobby.LobbyConstants;
import org.triplea.swing.JButtonBuilder;
import org.triplea.swing.JTextFieldBuilder;

/** The form to request a temporary password. */
final class ForgotPasswordPanel extends FormPanel {
  private static final long serialVersionUID = 1L;

  private final JTextField userNameField = new JTextField(20);
  private final JTextField emailField =
      JTextFieldBuilder.builder().columns(20).maxLength(LobbyConstants.EMAIL_MAX_LENGTH).build();

  ForgotPasswordPanel(final Consumer<ForgotPasswordPanel> onRequest, final Runnable onCancel) {
    final JPanel fields = newFieldsPanel();
    addField(fields, I18n.text("common.username.Lbl"), userNameField);
    addField(fields, I18n.text("lobby.ForgotPasswordPanel.email"), emailField);
    layoutForm(
        I18n.text("lobby.ForgotPasswordPanel.title"),
        fields,
        userNameField,
        List.of(
            new JButtonBuilder(I18n.text("common.ok"))
                .actionListener(
                    () ->
                        findMistake()
                            .ifPresentOrElse(this::showError, () -> onRequest.accept(this)))
                .build(),
            new JButtonBuilder(I18n.text("common.cancel")).actionListener(onCancel).build()));
  }

  private Optional<String> findMistake() {
    return UserName.validate(userNameField.getText())
        .or(
            () ->
                PlayerEmailValidation.isValid(emailField.getText())
                    ? Optional.empty()
                    : Optional.of(I18n.text("lobby.CreateAccountPanel.emailInvalid")));
  }

  String getUserName() {
    return userNameField.getText();
  }

  String getEmail() {
    return emailField.getText();
  }
}
