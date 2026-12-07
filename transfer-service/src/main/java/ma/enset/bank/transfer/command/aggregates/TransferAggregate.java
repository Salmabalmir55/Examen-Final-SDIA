package ma.enset.bank.transfer.command.aggregates;

import static org.axonframework.modelling.command.AggregateLifecycle.apply;

import java.math.BigDecimal;
import ma.enset.bank.common.commands.ChangeTransferStatusCommand;
import ma.enset.bank.common.commands.CreateTransferCommand;
import ma.enset.bank.common.enums.TransferStatus;
import ma.enset.bank.common.enums.TransferType;
import ma.enset.bank.common.events.TransferCreatedEvent;
import ma.enset.bank.common.events.TransferStatusChangedEvent;
import ma.enset.bank.common.exceptions.BusinessRuleException;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.spring.stereotype.Aggregate;

/**
 * Agregat virement. Regles : montant strictement superieur a 100 DH, solde du compte source
 * suffisant, transitions d'etat PENDING -> EXECUTED | REJECTED | CANCELED (etats finaux ensuite).
 * Un virement instantane est execute des sa creation.
 */
@Aggregate
public class TransferAggregate {
  static final BigDecimal MIN_AMOUNT = new BigDecimal("100");
  static final BigDecimal SIMULATED_BALANCE = new BigDecimal("20000.00");

  @AggregateIdentifier private String id;
  private TransferStatus status;

  protected TransferAggregate() {}

  @CommandHandler
  public TransferAggregate(CreateTransferCommand c) {
    if (c.beneficiaryId() == null || c.beneficiaryId().isBlank())
      throw new BusinessRuleException("Le bénéficiaire est obligatoire");
    if (c.sourceRib() == null || !c.sourceRib().matches("\\d{24}"))
      throw new BusinessRuleException("RIB du compte débité invalide : 24 chiffres attendus");
    if (c.type() == null) throw new BusinessRuleException("Le type de virement est obligatoire");
    if (c.amount() == null || c.amount().compareTo(MIN_AMOUNT) <= 0)
      throw new BusinessRuleException("Le montant doit être strictement supérieur à 100 DH");
    if (!checkBalanceWithCoreBanking(c.sourceRib(), c.amount()))
      throw new BusinessRuleException("Solde insuffisant sur le compte débité");

    apply(
        new TransferCreatedEvent(
            c.id(),
            c.beneficiaryId(),
            c.sourceRib(),
            c.amount(),
            c.description(),
            c.date(),
            c.type(),
            TransferStatus.PENDING));
    if (c.type() == TransferType.INSTANT)
      apply(
          new TransferStatusChangedEvent(
              c.id(),
              TransferStatus.PENDING,
              TransferStatus.EXECUTED,
              "Virement instantané exécuté immédiatement",
              c.date()));
  }

  @CommandHandler
  public void handle(ChangeTransferStatusCommand c) {
    if (!status.canMoveTo(c.status()))
      throw new BusinessRuleException(
          "Transition interdite : " + status + " -> " + c.status());
    apply(
        new TransferStatusChangedEvent(
            id, status, c.status(), c.reason(), java.time.Instant.now()));
  }

  @EventSourcingHandler
  public void on(TransferCreatedEvent e) {
    this.id = e.id();
    this.status = e.status();
  }

  @EventSourcingHandler
  public void on(TransferStatusChangedEvent e) {
    this.status = e.status();
  }

  /**
   * Simule l'appel au systeme central de la banque qui verifie le solde du compte debite. Pour le
   * POC, chaque compte dispose d'un solde fictif de 20 000 DH.
   */
  private boolean checkBalanceWithCoreBanking(String sourceRib, BigDecimal amount) {
    BigDecimal balance = SIMULATED_BALANCE;
    return balance.compareTo(amount) >= 0;
  }
}
