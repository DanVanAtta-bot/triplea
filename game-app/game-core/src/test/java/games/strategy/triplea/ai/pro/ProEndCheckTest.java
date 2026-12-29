package games.strategy.triplea.ai.pro;

import static games.strategy.triplea.delegate.GameDataTestUtil.armour;
import static games.strategy.triplea.delegate.GameDataTestUtil.battleship;
import static games.strategy.triplea.delegate.GameDataTestUtil.bomber;
import static games.strategy.triplea.delegate.GameDataTestUtil.destroyer;
import static games.strategy.triplea.delegate.GameDataTestUtil.fighter;
import static games.strategy.triplea.delegate.GameDataTestUtil.germans;
import static games.strategy.triplea.delegate.GameDataTestUtil.infantry;
import static games.strategy.triplea.delegate.GameDataTestUtil.russians;
import static games.strategy.triplea.delegate.GameDataTestUtil.submarine;
import static games.strategy.triplea.delegate.GameDataTestUtil.territory;
import static org.assertj.core.api.Assertions.assertThat;

import games.strategy.engine.data.GameData;
import games.strategy.engine.data.Territory;
import games.strategy.engine.data.Unit;
import games.strategy.engine.data.UnitType;
import games.strategy.triplea.delegate.Matches;
import games.strategy.triplea.settings.ClientSetting;
import games.strategy.triplea.xml.TestMapGameData;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.ToIntBiFunction;
import org.junit.jupiter.api.Test;
import org.sonatype.goodies.prefs.memory.MemoryPreferences;

/** German units in Eastern Europe, which a Russian army can attack; Germany is out of its reach. */
class ProEndCheckTest {
  private static final int BUDGET = 50;
  private static final Duration TIME = Duration.ofMinutes(1);

  /** The attackers kill all defenders at no loss, and don't take the territory. */
  private static final ProEnemyReply.AttackEstimate KILL_ALL =
      (target, available, defenders) ->
          new ProEnemyReply.Attack(cost(defenders), false, available, List.of());

  private final GameData gameData = TestMapGameData.LHTR.getGameData();
  private final Territory front = territory("Eastern Europe", gameData);
  private final Territory home = territory("Germany", gameData);
  private final Territory baltic = territory("5 Sea Zone", gameData);
  private final List<Unit> russianArmy = infantry(gameData).create(6, russians(gameData));
  private List<Map<Territory, List<Unit>>> reach = List.of(Map.of(front, russianArmy));
  private final Map<Territory, List<Unit>> nobodyFixed = Map.of(front, List.of(), home, List.of());
  private final Territory enemyLand = territory("Karelia S.S.R.", gameData);
  private BiFunction<Unit, Territory, Map<Territory, Double>> threats = (unit, from) -> Map.of();
  private ToIntBiFunction<Territory, Territory> distance = (from, to) -> 1;

  private List<Unit> german(final UnitType type, final int count) {
    return type.create(count, germans(gameData));
  }

  private static int cost(final Unit unit) {
    return Matches.unitIsLand().test(unit)
            && unit.getUnitAttachment().getMovement(unit.getOwner()) < 2
        ? 3
        : 5;
  }

  private static int cost(final List<Unit> units) {
    return units.stream().mapToInt(ProEndCheckTest::cost).sum();
  }

  private static Map<Unit, Set<Territory>> options(
      final List<Unit> units, final Territory... ends) {
    final Map<Unit, Set<Territory>> options = new HashMap<>();
    units.forEach(unit -> options.put(unit, Set.of(ends)));
    return options;
  }

  private static Map<Unit, Territory> planned(final List<Unit> units, final Territory end) {
    final Map<Unit, Territory> planned = new HashMap<>();
    units.forEach(unit -> planned.put(unit, end));
    return planned;
  }

  private ProEndCheck check(
      final Map<Territory, List<Unit>> fixed,
      final Map<Unit, Set<Territory>> options,
      final BiPredicate<Territory, List<Unit>> fitsOnCarriers,
      final ProEnemyReply.AttackEstimate attackEstimate) {
    return new ProEndCheck(
        new ProEndCheck.Board(
            fixed, options, reach, threats, distance, ProEndCheckTest::cost, fitsOnCarriers),
        List.of(attackEstimate));
  }

  private ProEndCheck check(
      final Map<Unit, Set<Territory>> options, final ProEnemyReply.AttackEstimate attackEstimate) {
    return check(nobodyFixed, options, (zone, units) -> true, attackEstimate);
  }

  @Test
  void tanksLeaveWhatTheEnemyCanAttackAndInfantryStays() {
    final List<Unit> tanks = german(armour(gameData), 2);
    final List<Unit> infantry = german(infantry(gameData), 2);
    final Map<Unit, Set<Territory>> options = options(tanks, front, home);
    options.putAll(options(infantry, front));
    final Map<Unit, Territory> planned = planned(tanks, front);
    planned.putAll(planned(infantry, front));

    final Map<Unit, Territory> found = check(options, KILL_ALL).improve(planned, BUDGET, TIME);

    assertThat(tanks).allSatisfy(tank -> assertThat(found.get(tank)).isEqualTo(home));
    assertThat(infantry).allSatisfy(unit -> assertThat(found.get(unit)).isEqualTo(front));
  }

  @Test
  void oneInfantryThatHoldsATerritoryIsLeftToDie() {
    final List<Unit> infantry = german(infantry(gameData), 1);
    final Map<Unit, Territory> planned = planned(infantry, front);

    final Map<Unit, Territory> found =
        check(
                options(infantry, front, home),
                (target, available, defenders) ->
                    new ProEnemyReply.Attack(2 + cost(defenders), true, available, List.of()))
            .improve(planned, BUDGET, TIME);

    assertThat(found).isEqualTo(planned);
  }

  @Test
  void aStackThatLeavesKeepsOneUnitBehindToHoldTheLand() {
    final List<Unit> infantry = german(infantry(gameData), 3);

    final Map<Unit, Territory> found =
        check(options(infantry, front, home), KILL_ALL)
            .improve(planned(infantry, front), BUDGET, TIME);

    assertThat(found.values()).containsExactlyInAnyOrder(front, home, home);
  }

  @Test
  void aMoveThatSavesLessThanTheNoiseIsNotMade() {
    final List<Unit> tanks = german(armour(gameData), 2);
    final Map<Unit, Territory> planned = planned(tanks, front);
    reach =
        List.of(Map.of(front, russianArmy, home, infantry(gameData).create(6, russians(gameData))));

    final Map<Unit, Territory> found =
        check(
                options(tanks, front, home),
                (target, available, defenders) ->
                    new ProEnemyReply.Attack(
                        cost(defenders) - (target.equals(home) ? 1 : 0),
                        false,
                        available,
                        List.of()))
            .improve(planned, BUDGET, TIME);

    assertThat(found).isEqualTo(planned);
  }

  @Test
  void aTankStaysRatherThanGoWhereItThreatensLess() {
    final List<Unit> tanks = german(armour(gameData), 2);
    final Map<Unit, Territory> planned = planned(tanks, front);
    final Territory lesserLand = territory("Archangel", gameData);
    threats =
        (unit, from) ->
            from.equals(front) ? Map.of(enemyLand, 2.0, lesserLand, 1.0) : Map.of(lesserLand, 1.0);

    final Map<Unit, Territory> found =
        check(options(tanks, front, home), KILL_ALL).improve(planned, BUDGET, TIME);

    assertThat(found).isEqualTo(planned);
  }

  @Test
  void aTankLeavesForTheNearestPlaceWhereItKeepsItsThreat() {
    final List<Unit> tanks = german(armour(gameData), 2);
    final Territory near = territory("Western Europe", gameData);
    final Territory far = territory("Balkans", gameData);
    final Territory lesserLand = territory("Archangel", gameData);
    threats =
        (unit, from) ->
            from.equals(home)
                ? Map.of()
                : from.equals(front)
                    ? Map.of(enemyLand, 2.0, lesserLand, 1.0)
                    : Map.of(enemyLand, 2.0);
    distance = (from, to) -> to.equals(near) ? 1 : 2;

    final Map<Unit, Territory> found =
        check(options(tanks, front, home, near, far), KILL_ALL)
            .improve(planned(tanks, front), BUDGET, TIME);

    assertThat(found.values()).containsOnly(near);
  }

  @Test
  void aStackGivesUpItsThreatWhenTheEnemyGainsMuchMoreFromIt() {
    final List<Unit> tanks = german(armour(gameData), 4);
    threats = (unit, from) -> from.equals(front) ? Map.of(enemyLand, 1.0) : Map.of();

    final Map<Unit, Territory> found =
        check(options(tanks, front, home), KILL_ALL).improve(planned(tanks, front), BUDGET, TIME);

    assertThat(found.values()).containsOnly(home);
  }

  @Test
  void aStackStaysWhenItsThreatIsWorthWhatTheEnemyGainsFromIt() {
    final List<Unit> tanks = german(armour(gameData), 4);
    final Map<Unit, Territory> planned = planned(tanks, front);
    threats = (unit, from) -> from.equals(front) ? Map.of(enemyLand, 5.0) : Map.of();

    final Map<Unit, Territory> found =
        check(options(tanks, front, home), KILL_ALL).improve(planned, BUDGET, TIME);

    assertThat(found).isEqualTo(planned);
  }

  @Test
  void coverDoesNotComeFromWhereTheReplyThenHitsHarder() {
    final List<Unit> tanks = german(armour(gameData), 2);
    final List<Unit> infantry = german(infantry(gameData), 3);
    final Map<Unit, Territory> planned = planned(infantry, home);
    reach =
        List.of(Map.of(front, russianArmy, home, infantry(gameData).create(6, russians(gameData))));

    final Map<Unit, Territory> found =
        check(
                Map.of(front, tanks, home, List.of()),
                options(infantry, front, home),
                (zone, units) -> true,
                (target, available, defenders) ->
                    new ProEnemyReply.Attack(
                        target.equals(front)
                            ? (defenders.size() < 4 ? cost(defenders) : 0)
                            : (defenders.size() < 3 ? 1 : 0),
                        false,
                        available,
                        defenders))
            .improve(planned, BUDGET, TIME);

    assertThat(found).isEqualTo(planned);
  }

  @Test
  void aChangeDoesNotPutMoreTuvWhereTheReplyKillsAll() {
    final List<Unit> tanks = german(armour(gameData), 2);
    final Map<Unit, Territory> planned = planned(tanks, front);
    reach =
        List.of(Map.of(front, russianArmy, home, infantry(gameData).create(6, russians(gameData))));

    final Map<Unit, Territory> found =
        check(
                options(tanks, front, home),
                (target, available, defenders) ->
                    target.equals(front)
                        ? new ProEnemyReply.Attack(
                            defenders.isEmpty() ? 0 : 8, false, available, defenders)
                        : new ProEnemyReply.Attack(
                            defenders.isEmpty() ? 0 : 1, false, available, List.of()))
            .improve(planned, BUDGET, TIME);

    assertThat(found).isEqualTo(planned);
  }

  @Test
  void infantryPlannedForElsewhereCoversTanksThatCantMove() {
    final List<Unit> tanks = german(armour(gameData), 2);
    final List<Unit> infantry = german(infantry(gameData), 3);

    final Map<Unit, Territory> found =
        check(
                Map.of(front, tanks, home, List.of()),
                options(infantry, front, home),
                (zone, units) -> true,
                (target, available, defenders) ->
                    new ProEnemyReply.Attack(
                        defenders.size() < 4 ? cost(defenders) : 0, false, available, List.of()))
            .improve(planned(infantry, home), BUDGET, TIME);

    assertThat(found.values()).containsExactlyInAnyOrder(front, front, home);
  }

  @Test
  void planesDontEndInASeaZoneWithoutRoomOnCarriers() {
    final List<Unit> fighters = german(fighter(gameData), 1);
    final Map<Unit, Territory> planned = planned(fighters, front);

    final Map<Unit, Territory> found =
        check(nobodyFixed, options(fighters, front, baltic), (zone, units) -> false, KILL_ALL)
            .improve(planned, BUDGET, TIME);

    assertThat(found).isEqualTo(planned);
  }

  @Test
  void theBudgetEndsTheSearch() {
    final List<Unit> tanks = german(armour(gameData), 2);
    final Map<Unit, Territory> planned = planned(tanks, front);
    final ProEndCheck check = check(options(tanks, front, home), KILL_ALL);

    final Map<Unit, Territory> found = check.improve(planned, 1, TIME);

    assertThat(found).isEqualTo(planned);
    assertThat(check.countScoredPositions()).isEqualTo(1);
  }

  @Test
  void bombersLeaveATerritoryThatTheBattleCalculatorGivesToTheEnemy() {
    ClientSetting.setPreferences(new MemoryPreferences());
    final ProAi ai = new ProAi("Germans", "Hard Beta (AI)", true);
    try {
      ai.prepareData(gameData);
      ai.getProData().initializeSimulation(ai, gameData, germans(gameData));
      final List<Unit> bombers = german(bomber(gameData), 2);

      final Map<Unit, Territory> found =
          new ProEndCheck(
                  new ProEndCheck.Board(
                      nobodyFixed,
                      options(bombers, front, home),
                      reach,
                      threats,
                      distance,
                      ProEndCheckTest::cost,
                      (zone, units) -> true),
                  ProEndCheck.estimateWith(ai.getCalc(), ai.getProData()))
              .improve(planned(bombers, front), BUDGET, TIME);

      assertThat(found.values()).containsOnly(home);
    } finally {
      ai.stopGame();
    }
  }

  @Test
  void theEnemyGainsFromASeaBattleWithoutACapture() {
    ClientSetting.setPreferences(new MemoryPreferences());
    final ProAi ai = new ProAi("Germans", "Hard Beta (AI)", true);
    try {
      ai.prepareData(gameData);
      ai.getProData().initializeSimulation(ai, gameData, germans(gameData));
      final List<Unit> russianFleet = battleship(gameData).create(3, russians(gameData));
      final List<Unit> germanFleet = german(destroyer(gameData), 1);

      final List<ProEnemyReply.Attack> attacks =
          ProEndCheck.estimateWith(ai.getCalc(), ai.getProData()).stream()
              .map(estimate -> estimate.estimate(baltic, russianFleet, germanFleet))
              .toList();

      assertThat(attacks)
          .allSatisfy(
              attack -> {
                assertThat(attack.gain()).isGreaterThan(ProEndCheck.MIN_GAIN);
                assertThat(attack.captures()).isFalse();
              });
      assertThat(attacks.get(0).attackers()).hasSizeLessThan(3);
      assertThat(attacks.get(1).attackers()).hasSize(3);
    } finally {
      ai.stopGame();
    }
  }

  @Test
  void aSubmarineThatNoDestroyerCanReachIsNotLostWithItsFleet() {
    final GameData ww2v3 = TestMapGameData.WW2V3_1941.getGameData();
    ClientSetting.setPreferences(new MemoryPreferences());
    final ProAi ai = new ProAi("Germans", "Hard Beta (AI)", true);
    try {
      ai.prepareData(ww2v3);
      ai.getProData().initializeSimulation(ai, ww2v3, germans(ww2v3));
      final Territory zone = territory("5 Sea Zone", ww2v3);
      final List<Unit> russianFleet = battleship(ww2v3).create(4, russians(ww2v3));
      final List<Unit> destroyers = destroyer(ww2v3).create(1, germans(ww2v3));
      final List<Unit> submarines = submarine(ww2v3).create(1, germans(ww2v3));
      final List<Unit> germanFleet = new ArrayList<>(destroyers);
      germanFleet.addAll(submarines);

      final List<ProEnemyReply.Attack> attacks =
          ProEndCheck.estimateWith(ai.getCalc(), ai.getProData()).stream()
              .map(estimate -> estimate.estimate(zone, russianFleet, germanFleet))
              .toList();

      assertThat(attacks)
          .allSatisfy(attack -> assertThat(attack.defendersLeft()).containsAll(submarines));
    } finally {
      ai.stopGame();
    }
  }

  @Test
  void anEnemyAttacksTheWayThatGainsItMore() {
    final List<Unit> tanks = german(armour(gameData), 2);
    final ProEnemyReply.AttackEstimate weak =
        (target, available, defenders) -> new ProEnemyReply.Attack(1, false, available, defenders);

    final double gain =
        new ProEndCheck(
                new ProEndCheck.Board(
                    nobodyFixed,
                    options(tanks, front, home),
                    reach,
                    threats,
                    distance,
                    ProEndCheckTest::cost,
                    (zone, units) -> true),
                List.of(weak, KILL_ALL))
            .findGain(planned(tanks, front));

    assertThat(gain).isEqualTo(10);
  }
}
