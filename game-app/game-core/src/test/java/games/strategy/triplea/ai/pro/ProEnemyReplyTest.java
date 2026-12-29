package games.strategy.triplea.ai.pro;

import static games.strategy.triplea.delegate.GameDataTestUtil.germans;
import static games.strategy.triplea.delegate.GameDataTestUtil.infantry;
import static games.strategy.triplea.delegate.GameDataTestUtil.territory;
import static org.assertj.core.api.Assertions.assertThat;

import games.strategy.engine.data.GameData;
import games.strategy.engine.data.Territory;
import games.strategy.engine.data.Unit;
import games.strategy.triplea.xml.TestMapGameData;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ProEnemyReplyTest {
  private final GameData gameData = TestMapGameData.LHTR.getGameData();
  private final Territory karelia = territory("Karelia S.S.R.", gameData);
  private final Territory caucasus = territory("Caucasus", gameData);
  private final List<Unit> army = infantry(gameData).create(3, germans(gameData));
  private final List<Unit> otherArmy = infantry(gameData).create(3, germans(gameData));
  private final Map<Territory, Double> gains = Map.of(karelia, 5.0, caucasus, 8.0);

  /** Any unit captures an undefended territory, and all that can come do. */
  private ProEnemyReply.Attack captureWithAll(
      final Territory target, final List<Unit> available, final List<Unit> defenders) {
    return available.isEmpty()
        ? new ProEnemyReply.Attack(0, false, List.of(), defenders)
        : new ProEnemyReply.Attack(gains.get(target), true, available, List.of());
  }

  @Test
  void oneArmyTakesOnlyTheBetterOfTwoTargets() {
    final double gain =
        ProEnemyReply.findGain(
            List.of(Map.of(karelia, army, caucasus, army)),
            Map.of(karelia, List.of(), caucasus, List.of()),
            this::captureWithAll);

    assertThat(gain).isEqualTo(8);
  }

  @Test
  void twoArmiesTakeBothTargets() {
    final double gain =
        ProEnemyReply.findGain(
            List.of(Map.of(karelia, otherArmy, caucasus, army)),
            Map.of(karelia, List.of(), caucasus, List.of()),
            this::captureWithAll);

    assertThat(gain).isEqualTo(13);
  }

  @Test
  void theNextEnemyDoesNotTakeWhatIsAlreadyTaken() {
    final double gain =
        ProEnemyReply.findGain(
            List.of(Map.of(caucasus, army), Map.of(caucasus, otherArmy)),
            Map.of(caucasus, List.of()),
            this::captureWithAll);

    assertThat(gain).isEqualTo(8);
  }

  @Test
  void theNextEnemyFacesOnlyTheDefendersLeft() {
    final List<Unit> defenders = infantry(gameData).create(2, germans(gameData));
    final double gain =
        ProEnemyReply.findGain(
            List.of(Map.of(caucasus, army), Map.of(caucasus, otherArmy)),
            Map.of(caucasus, defenders),
            (target, available, there) ->
                new ProEnemyReply.Attack(
                    there.size(), false, available, there.subList(1, there.size())));

    assertThat(gain).isEqualTo(3);
  }
}
