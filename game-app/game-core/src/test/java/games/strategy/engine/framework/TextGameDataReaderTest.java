package games.strategy.engine.framework;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import games.strategy.engine.data.GameData;
import games.strategy.engine.data.serializer.JavaParts;
import games.strategy.triplea.xml.TestMapGameData;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.junit.jupiter.api.Test;

class TextGameDataReaderTest {

  private final GameData gameData = TestMapGameData.REVISED.getGameData();

  @Test
  void javaEncodedGameDataIsRefusedWhenTheReaderRefusesJavaParts() throws Exception {
    final byte[] save = writeText(gameData);

    assertThatThrownBy(
            () -> TextGameDataReader.load(new ByteArrayInputStream(save), JavaParts.REFUSED))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Save has Java-encoded parts, which are refused here");
  }

  @Test
  void binarySaveIsNotReadAsText() throws Exception {
    final ByteArrayOutputStream save = new ByteArrayOutputStream();
    GameDataManager.saveGameUncompressed(save, gameData, GameDataManager.Options.forSaveGame());

    assertThatThrownBy(
            () ->
                TextGameDataReader.load(
                    new ByteArrayInputStream(save.toByteArray()), JavaParts.REFUSED))
        .isInstanceOf(IOException.class)
        .hasMessageContaining("Not a text-format save");
  }

  private static byte[] writeText(final GameData data) throws IOException {
    final ByteArrayOutputStream out = new ByteArrayOutputStream();
    TextGameDataWriter.save(out, data);
    return out.toByteArray();
  }
}
