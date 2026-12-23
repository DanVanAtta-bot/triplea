package games.strategy.engine.framework;

import static games.strategy.triplea.delegate.GameDataTestUtil.germans;
import static games.strategy.triplea.delegate.GameDataTestUtil.russians;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import games.strategy.engine.data.GameData;
import games.strategy.engine.data.ProductionRule;
import games.strategy.net.INode;
import games.strategy.net.Messengers;
import games.strategy.triplea.delegate.PurchaseDelegate;
import games.strategy.triplea.xml.TestMapGameData;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.triplea.io.IoUtils;
import org.triplea.java.collections.IntegerMap;

final class ClientGameTest {
  private static PurchaseDelegate purchaseDelegate(final GameData data) {
    return (PurchaseDelegate) data.getDelegate("purchase");
  }

  @Test
  void shouldDropPurchaseRestoredFromSaveGameWhenItsStepEnds() throws Exception {
    final GameData hostData = TestMapGameData.WW2V3_1941.getGameData();
    hostData.getSequence().setRoundAndStep(1, "Purchase Units", germans(hostData));
    final ProductionRule buyInfantry =
        hostData.getProductionRuleList().getProductionRule("buyInfantry");
    final IntegerMap<ProductionRule> germanPurchase = IntegerMap.of(Map.of(buyInfantry, 10));
    purchaseDelegate(hostData).setPendingProductionRules(germanPurchase);
    final GameData clientData =
        IoUtils.readFromMemory(hostData.toBytes(), GameDataManager::loadGame).orElseThrow();
    final Messengers messengers = mock(Messengers.class);
    when(messengers.getLocalNode()).thenReturn(mock(INode.class));
    final ClientGame clientGame = new ClientGame(clientData, Set.of(), Map.of(), messengers);

    clientGame.gameModifiedChannel.stepChanged(
        "germanPurchase", "purchase", germans(clientData), 1, "Purchase Units", true);
    assertThat(purchaseDelegate(clientData).getPendingProductionRules())
        .as("the Germans can still resume their purchase")
        .isEqualTo(germanPurchase);

    clientGame.gameModifiedChannel.stepChanged(
        "russianPurchase", "purchase", russians(clientData), 1, "Purchase Units", false);
    assertThat(purchaseDelegate(clientData).getPendingProductionRules())
        .as("the Russians must not be offered the purchase of the Germans")
        .isNull();
  }
}
