package games.strategy.engine.lobby.client.login;

import com.google.common.annotations.VisibleForTesting;
import feign.FeignException;
import feign.RetryableException;
import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.startup.ui.FormPanel;
import games.strategy.triplea.settings.ClientSetting;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import javax.swing.JFrame;
import javax.swing.SwingWorker;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.triplea.domain.data.ApiKey;
import org.triplea.domain.data.UserName;
import org.triplea.http.client.forgot.password.ForgotPasswordClient;
import org.triplea.http.client.forgot.password.ForgotPasswordRequest;
import org.triplea.http.client.lobby.login.CreateAccountResponse;
import org.triplea.http.client.lobby.login.LobbyLoginClient;
import org.triplea.http.client.lobby.login.LobbyLoginResponse;
import org.triplea.swing.DialogBuilder;

/** Leads the player through the forms to log in to the lobby, or to create an account. */
@Slf4j
@AllArgsConstructor(access = lombok.AccessLevel.PACKAGE, onConstructor_ = @VisibleForTesting)
public class LobbyLogin {
  private final JFrame parentWindow;

  /** Shows a form; the action is to be run once another screen takes its place. */
  private final BiConsumer<FormPanel, Runnable> screen;

  private final Consumer<LoginResult> onLogin;
  private final Runnable onCancel;
  private final LobbyLoginClient lobbyLoginClient;

  /** Null if the player has gone elsewhere. */
  @Nullable private FormPanel currentForm;

  public LobbyLogin(
      final JFrame parentWindow,
      final BiConsumer<FormPanel, Runnable> screen,
      final Consumer<LoginResult> onLogin,
      final Runnable onCancel) {
    this(
        parentWindow,
        screen,
        onLogin,
        onCancel,
        LobbyLoginClient.newClient(ClientSetting.lobbyUri.getValueOrThrow()),
        null);
  }

  /** Shows the login form. The player logs in, cancels, or just goes to another screen. */
  public void start() {
    showLogin();
  }

  private FormPanel showLogin() {
    return show(
        new LoginPanel(
            this::login,
            () -> show(new CreateAccountPanel(this::createAccount, this::showLogin)),
            () -> show(new ForgotPasswordPanel(this::requestPassword, this::showLogin)),
            onCancel));
  }

  private FormPanel show(final FormPanel form) {
    currentForm = form;
    screen.accept(
        form,
        () -> {
          if (currentForm == form) {
            currentForm = null;
          }
        });
    return form;
  }

  private void login(final LoginPanel form) {
    final String name = form.getUserName();
    final String password = form.getPassword();
    final boolean anonymous = form.isAnonymous();
    request(
        form,
        I18n.text("lobby.LobbyLogin.connectingToLobby"),
        () -> lobbyLoginClient.login(name, password),
        response -> enterLobby(form, name, anonymous, response));
  }

  private void createAccount(final CreateAccountPanel form) {
    final String name = form.getUsername();
    final String email = form.getEmail();
    final String password = form.getPassword();
    request(
        form,
        I18n.text("lobby.LobbyLogin.creatingAccount"),
        () -> {
          final CreateAccountResponse response =
              lobbyLoginClient.createAccount(name, email, password);
          return response.isSuccess()
              ? lobbyLoginClient.login(name, password)
              : LobbyLoginResponse.builder().failReason(response.getErrorMessage()).build();
        },
        response -> enterLobby(form, name, false, response));
  }

  private void requestPassword(final ForgotPasswordPanel form) {
    final ForgotPasswordRequest request =
        ForgotPasswordRequest.builder().username(form.getUserName()).email(form.getEmail()).build();
    request(
        form,
        I18n.text("lobby.LobbyLogin.sendingForgotPassword"),
        () ->
            ForgotPasswordClient.newClient(ClientSetting.lobbyUri.getValueOrThrow())
                .sendForgotPasswordRequest(request)
                .getResponseMessage(),
        answer -> showLogin().showInfo(answer));
  }

  /** Sends a request in the background. The answer is dropped if the player left the form. */
  private <T> void request(
      final FormPanel form,
      final String progress,
      final Callable<T> request,
      final Consumer<T> onAnswer) {
    form.showProgress(progress);
    new SwingWorker<T, Void>() {
      @Override
      protected T doInBackground() throws Exception {
        return request.call();
      }

      @Override
      protected void done() {
        if (currentForm != form) {
          return;
        }
        final T answer;
        try {
          answer = get();
        } catch (final InterruptedException e) {
          Thread.currentThread().interrupt();
          return;
        } catch (final ExecutionException e) {
          form.showError(describe(e.getCause()));
          return;
        }
        onAnswer.accept(answer);
      }
    }.execute();
  }

  private static String describe(final Throwable problem) {
    // The lobby answers a banned user this way; a wrong password arrives as a fail reason.
    if (problem instanceof FeignException.Unauthorized) {
      log.info("Lobby refused the login", problem);
      return I18n.text("lobby.LobbyLogin.loginRefused");
    }
    if (problem instanceof RetryableException) {
      log.info("Could not reach the lobby", problem);
    } else {
      log.error("Could Not Connect To Lobby", problem);
    }
    return I18n.text("lobby.LobbyLogin.cannotConnect");
  }

  private void enterLobby(
      final FormPanel form,
      final String name,
      final boolean anonymous,
      final LobbyLoginResponse response) {
    if (response.getFailReason() != null) {
      form.showError(response.getFailReason());
      return;
    }
    final LoginResult loginResult =
        LoginResult.builder()
            .anonymousLogin(anonymous)
            .username(UserName.of(name))
            .apiKey(ApiKey.of(response.getApiKey()))
            .moderator(response.isModerator())
            .passwordChangeRequired(response.isPasswordChangeRequired())
            .loginMessage(response.getLobbyMessage())
            .build();
    if (loginResult.isPasswordChangeRequired()) {
      changePassword(loginResult);
    }
    onLogin.accept(loginResult);
  }

  private void changePassword(final LoginResult loginResult) {
    try {
      final boolean passwordChanged =
          ChangePasswordPanel.doPasswordChange(
              parentWindow,
              loginResult.getApiKey(),
              ChangePasswordPanel.AllowCancelMode.DO_NOT_SHOW_CANCEL_BUTTON);
      if (passwordChanged) {
        DialogBuilder.builder()
            .parent(parentWindow)
            .title(I18n.text("common.success"))
            .infoMessage(I18n.text("lobby.LobbyLogin.passwordUpdated"))
            .showDialog();
      } else {
        notifyTempPasswordInvalid(null);
      }
    } catch (final FeignException e) {
      notifyTempPasswordInvalid(e);
    }
  }

  private void notifyTempPasswordInvalid(@Nullable final Exception exception) {
    DialogBuilder.builder()
        .parent(parentWindow)
        .title(I18n.text("lobby.LobbyLogin.passwordNotUpdated"))
        .errorMessage(
            I18n.text("lobby.LobbyLogin.temporaryPasswordExpired")
                + (exception == null
                    ? ""
                    : "\n" + I18n.text("lobby.LobbyLogin.errorDetail", exception.getMessage())))
        .showDialog();
  }
}
