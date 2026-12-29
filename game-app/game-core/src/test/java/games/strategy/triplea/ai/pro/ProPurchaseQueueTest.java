package games.strategy.triplea.ai.pro;

import static games.strategy.triplea.delegate.GameDataTestUtil.addTo;
import static games.strategy.triplea.delegate.GameDataTestUtil.armour;
import static games.strategy.triplea.delegate.GameDataTestUtil.artillery;
import static games.strategy.triplea.delegate.GameDataTestUtil.british;
import static games.strategy.triplea.delegate.GameDataTestUtil.germans;
import static games.strategy.triplea.delegate.GameDataTestUtil.infantry;
import static games.strategy.triplea.delegate.GameDataTestUtil.removeFrom;
import static games.strategy.triplea.delegate.GameDataTestUtil.territory;
import static org.assertj.core.api.Assertions.assertThat;

import games.strategy.engine.data.GameData;
import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.Territory;
import games.strategy.engine.data.Unit;
import games.strategy.engine.data.UnitType;
import games.strategy.triplea.ai.pro.data.ProPurchaseOption;
import games.strategy.triplea.ai.pro.data.ProPurchaseOptionMap;
import games.strategy.triplea.xml.TestMapGameData;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/// Germany is next to Poland, and Poland next to the Russian East Poland and Baltic States.
class ProPurchaseQueueTest {
  private final GameData ww2v3 = TestMapGameData.WW2V3_1941.getGameData();
  private final GamePlayer germans = germans(ww2v3);

  @BeforeEach
  void clearTheBoard() {
    for (final Territory t : ww2v3.getMap().getTerritories()) {
      removeFrom(t, t.getUnits());
    }
  }

  /// Armour bought in Germany stands in Poland, next to the enemy, a turn later. So do the units
  /// in Germany and the infantry bought with it; the infantry in France is a turn late.
  @Test
  void aWaveIsWhatStandsNextToTheEnemyTogetherWithFastUnitsBoughtNow() {
    addTo(territory("Poland", ww2v3), infantry(ww2v3).create(3, germans));
    addTo(territory("Poland", ww2v3), artillery(ww2v3).create(1, germans));
    addTo(territory("Germany", ww2v3), infantry(ww2v3).create(2, germans));
    addTo(territory("Germany", ww2v3), armour(ww2v3).create(2, germans));
    addTo(territory("France", ww2v3), infantry(ww2v3).create(5, germans));

    final ProPurchaseQueue queue = queue(germans, "Germany").orElseThrow();

    assertThat(queue.distance()).isEqualTo(2);
    assertThat(queue.fastTurns()).isEqualTo(1);
    assertThat(queue.slow()).hasSize(6);
    assertThat(queue.fast()).hasSize(2);
    assertThat(queue.fastRoom(List.of())).isEqualTo(4);
    assertThat(queue.fastRoom(infantry(ww2v3).create(3, germans))).isEqualTo(7);
    assertThat(queue.fastRoom(armour(ww2v3).create(2, germans))).isEqualTo(2);
  }

  /// The infantry in Poland covers one of the two armour in Germany, and two of the infantry
  /// bought the other and one armour more. After that only bought armour leaves room behind.
  @Test
  void anUpgradeToAFastLandUnitNeedsASlowUnitOfTheWaveToCoverIt() {
    addTo(territory("Poland", ww2v3), infantry(ww2v3).create(1, germans));
    addTo(territory("Germany", ww2v3), armour(ww2v3).create(2, germans));
    final ProPurchaseQueue queue = queue(germans, "Germany").orElseThrow();
    final List<Unit> bought = new ArrayList<>(infantry(ww2v3).create(3, germans));

    assertThat(queue.coversFastUnitInsteadOf(bought, option("infantry"))).isTrue();
    bought.removeFirst();
    bought.addAll(armour(ww2v3).create(1, germans));
    assertThat(queue.coversFastUnitInsteadOf(bought, option("infantry"))).isFalse();
    assertThat(queue.coversFastUnitInsteadOf(bought, option("armour"))).isTrue();
  }

  /// Of 8 slow units, 6 infantry and 2 artillery are the most artillery that keeps one per three
  /// infantry.
  @Test
  void aShutCapTakesOneOtherSlowUnitPerThreeInfantry() {
    final ProPurchaseQueue queue = queue(germans, "Germany").orElseThrow();
    final UnitType infantry = infantry(ww2v3);
    final List<Unit> bought = new ArrayList<>(infantry.create(7, germans));
    bought.addAll(artillery(ww2v3).create(1, germans));

    assertThat(queue.supportRoom(bought, infantry)).isEqualTo(1);
    assertThat(queue.fitsShutCap(bought, option("infantry"), option("artillery"), infantry))
        .isTrue();
    assertThat(queue.fitsShutCap(bought, option("infantry"), option("armour"), infantry)).isFalse();
    bought.removeFirst();
    bought.addAll(artillery(ww2v3).create(1, germans));
    assertThat(queue.supportRoom(bought, infantry)).isZero();
    assertThat(queue.fitsShutCap(bought, option("infantry"), option("artillery"), infantry))
        .isFalse();
  }

  /// The 2 infantry bought cover the 2 armour bought with them, so neither may become a fighter; a
  /// third one may.
  @Test
  void aPlaneAtAShutCapTakesNoCoverFromTheArmourBoughtWithIt() {
    final ProPurchaseQueue queue = queue(germans, "Germany").orElseThrow();
    final UnitType infantry = infantry(ww2v3);
    final List<Unit> bought = new ArrayList<>(armour(ww2v3).create(2, germans));
    bought.addAll(infantry.create(2, germans));

    assertThat(queue.fitsShutCap(bought, option("infantry"), option("fighter"), infantry))
        .isFalse();
    bought.addAll(infantry.create(1, germans));
    assertThat(queue.fitsShutCap(bought, option("infantry"), option("fighter"), infantry)).isTrue();
  }

  /// From Poland the enemy is one step away, so infantry bought there arrives with the armour.
  @Test
  void slowUnitsBoughtNextToTheEnemyCoverTheFastOnesBoughtWithThem() {
    final ProPurchaseQueue queue = queue(germans, "Poland").orElseThrow();

    assertThat(queue.distance()).isEqualTo(1);
    assertThat(queue.fastRoom(infantry(ww2v3).create(3, germans))).isEqualTo(3);
  }

  /// No enemy land can be walked to from the United Kingdom.
  @Test
  void aFactoryWithoutALandFrontHasNoQueue() {
    assertThat(queue(british(ww2v3), "United Kingdom")).isEmpty();
  }

  private Optional<ProPurchaseQueue> queue(final GamePlayer player, final String factory) {
    return ProPurchaseQueue.find(
        ww2v3,
        player,
        territory(factory, ww2v3),
        new ProPurchaseOptionMap(player, ww2v3).getLandOptions());
  }

  private ProPurchaseOption option(final String unitType) {
    final ProPurchaseOptionMap options = new ProPurchaseOptionMap(germans, ww2v3);
    final List<ProPurchaseOption> landAndAir = new ArrayList<>(options.getLandOptions());
    landAndAir.addAll(options.getAirOptions());
    return landAndAir.stream()
        .filter(o -> o.getUnitType().getName().equals(unitType))
        .findFirst()
        .orElseThrow();
  }
}
