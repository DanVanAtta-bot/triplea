package games.strategy.engine.lobby.client.login;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import games.strategy.engine.framework.startup.ui.FormPanel;
import games.strategy.triplea.settings.AbstractClientSettingTestCase;
import games.strategy.triplea.settings.ClientSetting;
import java.awt.Component;
import java.awt.Container;
import java.time.Duration;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.triplea.http.client.lobby.login.LobbyLoginClient;
import org.triplea.http.client.lobby.login.LobbyLoginResponse;

final class LobbyLoginTest extends AbstractClientSettingTestCase {
  private static final LobbyLoginResponse WELCOME =
      LobbyLoginResponse.builder().apiKey("key").lobbyMessage("Welcome").build();

  private final LobbyLoginClient lobbyLoginClient = mock(LobbyLoginClient.class);
  private final AtomicReference<FormPanel> shownForm = new AtomicReference<>();
  private final AtomicReference<Runnable> onLeave = new AtomicReference<>();
  private final AtomicReference<LoginResult> loggedIn = new AtomicReference<>();

  @BeforeEach
  void showLoginOfGuest() throws Exception {
    ClientSetting.lobbyLoginName.setValue("Anna".toCharArray());
    ClientSetting.loginAnonymously.setValue(true);
    final LobbyLogin lobbyLogin =
        new LobbyLogin(
            null,
            (form, leave) -> {
              shownForm.set(form);
              onLeave.set(leave);
            },
            loggedIn::set,
            () -> {},
            lobbyLoginClient,
            null);
    SwingUtilities.invokeAndWait(lobbyLogin::start);
  }

  @Test
  void entersTheLobby() throws Exception {
    when(lobbyLoginClient.login(any(), any())).thenReturn(WELCOME);

    click("Login");

    await().until(() -> loggedIn.get() != null);
    assertThat(loggedIn.get().getUsername().getValue()).isEqualTo("Anna");
    assertThat(loggedIn.get().isAnonymousLogin()).isTrue();
  }

  @Test
  void failedLoginSaysWhyAndCanBeRepeated() throws Exception {
    when(lobbyLoginClient.login(any(), any()))
        .thenReturn(LobbyLoginResponse.builder().failReason("Name is taken").build())
        .thenReturn(WELCOME);
    final FormPanel form = shownForm.get();

    click("Login");
    await().until(() -> form.getMessage().equals("Name is taken"));
    assertThat(shownForm.get()).as("what was typed is still there").isSameAs(form);
    click("Login");

    await().until(() -> loggedIn.get() != null);
  }

  @Test
  void doesNotEnterTheLobbyOnceThePlayerWentElsewhere() throws Exception {
    final CountDownLatch playerLeft = new CountDownLatch(1);
    final CountDownLatch answered = new CountDownLatch(1);
    when(lobbyLoginClient.login(any(), any()))
        .thenAnswer(
            invocation -> {
              playerLeft.await();
              answered.countDown();
              return WELCOME;
            });

    click("Login");
    SwingUtilities.invokeAndWait(onLeave.get());
    playerLeft.countDown();
    answered.await();

    await().during(Duration.ofMillis(300)).until(() -> loggedIn.get() == null);
  }

  private void click(final String title) throws Exception {
    SwingUtilities.invokeAndWait(
        () ->
            descendants(shownForm.get())
                .filter(JButton.class::isInstance)
                .map(JButton.class::cast)
                .filter(button -> button.getText().equals(title))
                .findAny()
                .orElseThrow()
                .doClick());
  }

  private static Stream<Component> descendants(final Container parent) {
    return Arrays.stream(parent.getComponents())
        .flatMap(
            child ->
                child instanceof Container container
                    ? Stream.concat(Stream.of(child), descendants(container))
                    : Stream.of(child));
  }
}
