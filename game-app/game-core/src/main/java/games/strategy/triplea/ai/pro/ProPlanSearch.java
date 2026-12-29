package games.strategy.triplea.ai.pro;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import lombok.experimental.UtilityClass;

/** Improves a plan one change at a time, for as long as its score grows. */
@UtilityClass
class ProPlanSearch {
  /**
   * Takes the first change that gains more than {@code minGain} and starts over from there, until
   * no change does or {@code hasBudget} says to stop. Each pass goes on where the last change was
   * found, so that a small budget isn't spent on retrying the first changes.
   */
  static <P> P improve(
      final P start,
      final double minGain,
      final Function<P, List<P>> findChanges,
      final ToDoubleFunction<P> score,
      final BooleanSupplier hasBudget) {
    P best = start;
    double bestScore = score.applyAsDouble(start);
    int next = 0;
    boolean improved = true;
    while (improved) {
      improved = false;
      final List<P> changes = findChanges.apply(best);
      for (int i = 0; i < changes.size() && hasBudget.getAsBoolean(); i++) {
        final int index = (next + i) % changes.size();
        final double changedScore = score.applyAsDouble(changes.get(index));
        if (changedScore > bestScore + minGain) {
          best = changes.get(index);
          bestScore = changedScore;
          next = index;
          improved = true;
          break;
        }
      }
    }
    return best;
  }
}
