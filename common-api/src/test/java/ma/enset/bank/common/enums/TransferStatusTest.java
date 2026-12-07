package ma.enset.bank.common.enums;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Table des transitions d'etat d'un virement. */
class TransferStatusTest {

  @Test
  void pendingCanOnlyMoveToFinalStates() {
    assertThat(TransferStatus.PENDING.allowedNext())
        .containsExactlyInAnyOrder(
            TransferStatus.EXECUTED, TransferStatus.REJECTED, TransferStatus.CANCELED);
    assertThat(TransferStatus.PENDING.canMoveTo(TransferStatus.PENDING)).isFalse();
    assertThat(TransferStatus.PENDING.canMoveTo(null)).isFalse();
  }

  @ParameterizedTest
  @EnumSource(value = TransferStatus.class, names = {"EXECUTED", "REJECTED", "CANCELED"})
  void finalStatesAreTerminal(TransferStatus status) {
    assertThat(status.allowedNext()).isEmpty();
    for (TransferStatus target : TransferStatus.values()) assertThat(status.canMoveTo(target)).isFalse();
  }
}
