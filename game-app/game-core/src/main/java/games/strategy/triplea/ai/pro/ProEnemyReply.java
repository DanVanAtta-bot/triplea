package games.strategy.triplea.ai.pro;

import games.strategy.engine.data.Territory;
import games.strategy.engine.data.Unit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.experimental.UtilityClass;

/** What the enemies gain on their next turns when each of their units attacks only once. */
@UtilityClass
class ProEnemyReply {
  /**
   * One enemy attack.
   *
   * @param gain what it is worth to the enemy, in TUV
   * @param attackers the units it takes
   * @param defendersLeft who is left to face the next enemy
   */
  record Attack(double gain, boolean captures, List<Unit> attackers, List<Unit> defendersLeft) {}

  /** Estimates an attack with as many of {@code available} as it needs. */
  interface AttackEstimate {
    Attack estimate(Territory target, List<Unit> available, List<Unit> defenders);
  }

  /** An attack and the territory it hits. */
  record Hit(Territory target, Attack attack) {}

  /** The total gain of the attacks that {@link #findHits} finds. */
  static double findGain(
      final List<Map<Territory, List<Unit>>> reachInTurnOrder,
      final Map<Territory, List<Unit>> defendersByTerritory,
      final AttackEstimate attackEstimate) {
    double total = 0;
    for (final Hit hit : findHits(reachInTurnOrder, defendersByTerritory, attackEstimate)) {
      total += hit.attack().gain();
    }
    return total;
  }

  /**
   * The attacks of the enemies, who move in the order of {@code reachInTurnOrder}. Each makes its
   * best attack first, then the best one with the units it has left.
   */
  static List<Hit> findHits(
      final List<Map<Territory, List<Unit>>> reachInTurnOrder,
      final Map<Territory, List<Unit>> defendersByTerritory,
      final AttackEstimate attackEstimate) {
    final Map<Territory, List<Unit>> defenders = new HashMap<>(defendersByTerritory);
    final List<Hit> hits = new ArrayList<>();
    for (final Map<Territory, List<Unit>> reach : reachInTurnOrder) {
      final Set<Unit> used = new HashSet<>();
      final Set<Territory> targets = new HashSet<>(reach.keySet());
      targets.retainAll(defenders.keySet());
      final Map<Territory, Attack> attacks = new HashMap<>();
      while (true) {
        for (final Territory target : targets) {
          if (!attacks.containsKey(target)) {
            final List<Unit> available =
                reach.get(target).stream().filter(unit -> !used.contains(unit)).toList();
            attacks.put(target, attackEstimate.estimate(target, available, defenders.get(target)));
          }
        }
        final Territory best = findBestTarget(attacks);
        if (best == null) {
          break;
        }
        final Attack attack = attacks.remove(best);
        hits.add(new Hit(best, attack));
        targets.remove(best);
        used.addAll(attack.attackers());
        if (attack.captures()) {
          defenders.remove(best);
        } else {
          defenders.put(best, attack.defendersLeft());
        }
        attacks
            .keySet()
            .removeIf(t -> reach.get(t).stream().anyMatch(attack.attackers()::contains));
      }
    }
    return hits;
  }

  private static Territory findBestTarget(final Map<Territory, Attack> attacks) {
    return attacks.entrySet().stream()
        .filter(entry -> entry.getValue().gain() > 0)
        // By name on a tie, so that equal positions get equal replies
        .max(
            Comparator.comparingDouble(
                    (Map.Entry<Territory, Attack> entry) -> entry.getValue().gain())
                .thenComparing(entry -> entry.getKey().getName()))
        .map(Map.Entry::getKey)
        .orElse(null);
  }
}
