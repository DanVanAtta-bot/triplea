package games.strategy.triplea.ai.pro;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProPlanSearchTest {
  private static List<Integer> neighbors(final int plan) {
    return List.of(plan - 1, plan + 1);
  }

  @Test
  void climbsToTheBestPlan() {
    final int best =
        ProPlanSearch.improve(
            0, 0.5, ProPlanSearchTest::neighbors, plan -> -Math.abs(plan - 7), () -> true);

    assertThat(best).isEqualTo(7);
  }

  @Test
  void ignoresGainsThatCouldBeNoise() {
    final int best =
        ProPlanSearch.improve(
            0, 2, ProPlanSearchTest::neighbors, plan -> -Math.abs(plan - 7), () -> true);

    assertThat(best).isZero();
  }

  @Test
  void neverTakesAnUnplayablePlan() {
    final int best =
        ProPlanSearch.improve(
            0,
            0.5,
            ProPlanSearchTest::neighbors,
            plan -> plan == 3 ? ProPlanScorer.UNPLAYABLE : plan,
            () -> true);

    assertThat(best).isEqualTo(2);
  }

  @Test
  void returnsTheBestPlanSoFarWhenTheBudgetRunsOut() {
    final List<Integer> scored = new ArrayList<>();
    final int best =
        ProPlanSearch.improve(
            0,
            0.5,
            plan -> List.of(plan + 1),
            plan -> {
              scored.add(plan);
              return plan;
            },
            () -> scored.size() < 4);

    assertThat(best).isEqualTo(3);
    assertThat(scored).containsExactly(0, 1, 2, 3);
  }
}
