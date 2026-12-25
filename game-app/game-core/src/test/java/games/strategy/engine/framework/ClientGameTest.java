package games.strategy.engine.framework;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import games.strategy.engine.data.GameData;
import games.strategy.net.INode;
import games.strategy.net.Messengers;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClientGameTest {
  @Test
  void saveFailsAndKeepsTheExistingFileWhenTheHostSendsNothing(@TempDir final Path folder)
      throws Exception {
    final Path existingSave = Files.writeString(folder.resolve("existing.tsvg"), "earlier save");
    final Messengers messengers = mock(Messengers.class);
    when(messengers.getLocalNode()).thenReturn(mock(INode.class));
    when(messengers.getRemote(ServerGame.SERVER_REMOTE))
        .thenReturn((IServerRemote) () -> new byte[0]);
    final ClientGame game = new ClientGame(new GameData(), Set.of(), Map.of(), messengers);

    assertThatThrownBy(() -> game.saveGame(existingSave)).isInstanceOf(IOException.class);

    assertThat(existingSave).hasContent("earlier save");
  }
}
