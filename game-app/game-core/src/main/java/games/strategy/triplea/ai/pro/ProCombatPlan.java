package games.strategy.triplea.ai.pro;

import games.strategy.engine.data.Territory;
import games.strategy.engine.data.Unit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.Nullable;

/** The land attacks of one combat move, changed as a whole by {@link ProPlanSearch}. */
record ProCombatPlan(Map<Territory, Attack> attacks) {
  /** The attackers of one territory. They retreat after {@code strafeRounds}; 0 fights it out. */
  record Attack(List<Unit> units, int strafeRounds) {
    Attack {
      units = List.copyOf(units);
    }

    boolean isStrafe() {
      return strafeRounds > 0;
    }
  }

  /**
   * What the search may change.
   *
   * @param reach the units it may move, each with the territories it can attack
   * @param targets the territories it may attack or stop attacking
   * @param strafeTargets the targets whose attackers may retreat
   */
  record Options(
      Map<Unit, Set<Territory>> reach, Set<Territory> targets, Set<Territory> strafeTargets) {}

  /** Picks the units that open an attack out of those that can reach it. */
  interface AttackerChoice {
    List<Unit> choose(Territory target, List<Unit> candidates);
  }

  /** Units that are the same for every attack they could join. */
  private record Kind(Object type, Object from, Object movementLeft, int hits) {}

  private record Place(Kind kind, @Nullable Territory attack) {}

  ProCombatPlan {
    // Keeps the order, so that equal positions are searched in the same order
    attacks = new LinkedHashMap<>(attacks);
  }

  Set<Unit> findAttackers() {
    return attacks.values().stream()
        .flatMap(attack -> attack.units().stream())
        .collect(Collectors.toSet());
  }

  /** Every plan that is one change away, from changes of whole attacks to those of one unit. */
  List<ProCombatPlan> findChanges(
      final Options options,
      final Map<Unit, Territory> unitTerritories,
      final AttackerChoice attackerChoice) {
    final List<ProCombatPlan> changes = new ArrayList<>();
    changes.addAll(changeRetreats(options));
    changes.addAll(changeTargets(options, attackerChoice));
    changes.addAll(changeUnits(options, unitTerritories));
    return changes;
  }

  private List<ProCombatPlan> changeRetreats(final Options options) {
    final List<ProCombatPlan> changes = new ArrayList<>();
    attacks.forEach(
        (target, attack) -> {
          for (int rounds = 0; rounds <= ProCombatMoveAi.STRAFE_MAX_ROUNDS; rounds++) {
            if (options.strafeTargets().contains(target) && rounds != attack.strafeRounds()) {
              changes.add(with(target, new Attack(attack.units(), rounds)));
            }
          }
        });
    return changes;
  }

  /** Drops an attack, opens one, or does both with the units that this frees. */
  private List<ProCombatPlan> changeTargets(
      final Options options, final AttackerChoice attackerChoice) {
    final List<ProCombatPlan> starts = new ArrayList<>(List.of(this));
    for (final Map.Entry<Territory, Attack> entry : attacks.entrySet()) {
      if (options.targets().contains(entry.getKey())
          && options.reach().keySet().containsAll(entry.getValue().units())) {
        starts.add(with(entry.getKey(), new Attack(List.of(), 0)));
      }
    }
    final List<ProCombatPlan> changes = new ArrayList<>(starts.subList(1, starts.size()));
    for (final ProCombatPlan start : starts) {
      final Set<Unit> used = start.findAttackers();
      for (final Territory target : options.targets()) {
        if (attacks.containsKey(target)) {
          continue;
        }
        final List<Unit> idle =
            options.reach().entrySet().stream()
                .filter(e -> e.getValue().contains(target) && !used.contains(e.getKey()))
                .map(Map.Entry::getKey)
                .toList();
        final List<Unit> attackers = attackerChoice.choose(target, idle);
        if (!attackers.isEmpty()) {
          changes.add(start.with(target, new Attack(attackers, 0)));
        }
      }
    }
    return changes;
  }

  /** Sends one unit elsewhere, or lets two units trade places; idle is a place too. */
  private List<ProCombatPlan> changeUnits(
      final Options options, final Map<Unit, Territory> unitTerritories) {
    final Map<Unit, Territory> attackOf = new HashMap<>();
    attacks.forEach((target, attack) -> attack.units().forEach(u -> attackOf.put(u, target)));
    final Map<Place, Unit> oneOfEach = new LinkedHashMap<>();
    for (final Unit unit : options.reach().keySet()) {
      final Kind kind =
          new Kind(
              unit.getType(), unitTerritories.get(unit), unit.getMovementLeft(), unit.getHits());
      oneOfEach.putIfAbsent(new Place(kind, attackOf.get(unit)), unit);
    }

    final List<ProCombatPlan> changes = new ArrayList<>();
    final List<Map.Entry<Place, Unit>> units = new ArrayList<>(oneOfEach.entrySet());
    for (int i = 0; i < units.size(); i++) {
      final Unit unit = units.get(i).getValue();
      final Territory from = units.get(i).getKey().attack();
      if (from != null) {
        changes.add(move(unit, from, null));
      }
      for (final Territory to : options.reach().get(unit)) {
        if (attacks.containsKey(to) && !to.equals(from)) {
          changes.add(move(unit, from, to));
        }
      }
      for (final Map.Entry<Place, Unit> other : units.subList(i + 1, units.size())) {
        final Territory otherFrom = other.getKey().attack();
        if (!other.getKey().kind().equals(units.get(i).getKey().kind())
            && canTradePlaces(options, unit, from, other.getValue(), otherFrom)) {
          changes.add(move(unit, from, otherFrom).move(other.getValue(), otherFrom, from));
        }
      }
    }
    return changes;
  }

  private static boolean canTradePlaces(
      final Options options,
      final Unit first,
      final @Nullable Territory firstPlace,
      final Unit second,
      final @Nullable Territory secondPlace) {
    final boolean isSamePlace =
        firstPlace == null ? secondPlace == null : firstPlace.equals(secondPlace);
    return !isSamePlace
        && (secondPlace == null || options.reach().get(first).contains(secondPlace))
        && (firstPlace == null || options.reach().get(second).contains(firstPlace));
  }

  private ProCombatPlan move(
      final Unit unit, final @Nullable Territory from, final @Nullable Territory to) {
    ProCombatPlan plan = this;
    if (from != null) {
      final List<Unit> units = new ArrayList<>(attacks.get(from).units());
      units.remove(unit);
      plan = plan.with(from, new Attack(units, attacks.get(from).strafeRounds()));
    }
    if (to != null) {
      final Attack attack = plan.attacks.getOrDefault(to, new Attack(List.of(), 0));
      final List<Unit> units = new ArrayList<>(attack.units());
      units.add(unit);
      plan = plan.with(to, new Attack(units, attack.strafeRounds()));
    }
    return plan;
  }

  private ProCombatPlan with(final Territory target, final Attack attack) {
    final Map<Territory, Attack> changed = new LinkedHashMap<>(attacks);
    if (attack.units().isEmpty()) {
      changed.remove(target);
    } else {
      changed.put(target, attack);
    }
    return new ProCombatPlan(changed);
  }
}
