package ma.enset.bank.common.enums;

import java.util.Set;

/**
 * Etats d'un virement et transitions autorisees par les regles metier.
 *
 * <p>PENDING -> EXECUTED | REJECTED | CANCELED. Les trois autres etats sont terminaux.
 */
public enum TransferStatus {
  PENDING,
  EXECUTED,
  REJECTED,
  CANCELED;

  public Set<TransferStatus> allowedNext() {
    return this == PENDING ? Set.of(EXECUTED, REJECTED, CANCELED) : Set.of();
  }

  public boolean canMoveTo(TransferStatus target) {
    return target != null && allowedNext().contains(target);
  }
}
