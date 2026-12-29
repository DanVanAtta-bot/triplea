package games.strategy.triplea.ai.pro;

import static games.strategy.triplea.delegate.GameDataTestUtil.armour;
import static games.strategy.triplea.delegate.GameDataTestUtil.germans;
import static games.strategy.triplea.delegate.GameDataTestUtil.infantry;
import static games.strategy.triplea.delegate.GameDataTestUtil.territory;
import static org.assertj.core.api.Assertions.assertThat;

import games.strategy.engine.data.GameData;
import games.strategy.engine.data.Territory;
import games.strategy.engine.data.Unit;
import games.strategy.triplea.ai.pro.ProCombatPlan.Attack;
import games.strategy.triplea.ai.pro.ProCombatPlan.Options;
import games.strategy.triplea.xml.TestMapGameData;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ProCombatPlanTest {
  private final GameData gameData = TestMapGameData.LHTR.getGameData();
  private final Territory home = territory("Eastern Europe", gameData);
  private final Territory karelia = territory("Karelia S.S.R.", gameData);
  private final Territory ukraine = territory("Ukraine S.S.R.", gameData);
  private final Unit infantry = infantry(gameData).create(1, germans(gameData)).get(0);
  private final Unit tank = armour(gameData).create(1, germans(gameData)).get(0);
  private final Map<Unit, Territory> unitTerritories = Map.of(infantry, home, tank, home);

  private List<ProCombatPlan> findChanges(final ProCombatPlan plan, final Options options) {
    return plan.findChanges(options, unitTerritories, (target, candidates) -> candidates);
  }

  private static ProCombatPlan plan(final Map<Territory, Attack> attacks) {
    return new ProCombatPlan(attacks);
  }

  private static Attack attack(final Unit... units) {
    return new Attack(List.of(units), 0);
  }

  @Test
  void aUnitCanJoinLeaveOrTradePlacesWithAnother() {
    final Options options =
        new Options(Map.of(infantry, Set.of(karelia), tank, Set.of(karelia)), Set.of(), Set.of());

    assertThat(findChanges(plan(Map.of(karelia, attack(infantry))), options))
        .containsExactlyInAnyOrder(
            plan(Map.of()),
            plan(Map.of(karelia, attack(infantry, tank))),
            plan(Map.of(karelia, attack(tank))));
  }

  @Test
  void aUnitGoesOnlyWhereItCanReach() {
    final Options options =
        new Options(Map.of(infantry, Set.of(karelia), tank, Set.of(ukraine)), Set.of(), Set.of());

    assertThat(findChanges(plan(Map.of(karelia, attack(infantry), ukraine, attack(tank))), options))
        .containsExactlyInAnyOrder(
            plan(Map.of(karelia, attack(infantry))), plan(Map.of(ukraine, attack(tank))));
  }

  @Test
  void theUnitsOfADroppedAttackCanOpenAnother() {
    final Options options =
        new Options(Map.of(infantry, Set.of(karelia, ukraine)), Set.of(karelia, ukraine), Set.of());

    assertThat(findChanges(plan(Map.of(karelia, attack(infantry))), options))
        .contains(plan(Map.of()), plan(Map.of(ukraine, attack(infantry))));
  }

  @Test
  void anAttackWithUnitsThatHaveToStayIsNotDropped() {
    final Options options =
        new Options(Map.of(infantry, Set.of(karelia)), Set.of(karelia), Set.of());

    assertThat(findChanges(plan(Map.of(karelia, attack(infantry, tank))), options))
        .containsExactly(plan(Map.of(karelia, attack(tank))));
  }

  @Test
  void anAttackCanBecomeAStrafe() {
    final Options options = new Options(Map.of(), Set.of(), Set.of(karelia));

    assertThat(findChanges(plan(Map.of(karelia, attack(infantry))), options))
        .containsExactly(
            plan(Map.of(karelia, new Attack(List.of(infantry), 1))),
            plan(Map.of(karelia, new Attack(List.of(infantry), 2))));
  }
}
