package ma.enset.bank.transfer.command.aggregates;

import java.math.BigDecimal;
import java.time.Instant;
import ma.enset.bank.common.commands.ChangeTransferStatusCommand;
import ma.enset.bank.common.commands.CreateTransferCommand;
import ma.enset.bank.common.enums.TransferStatus;
import ma.enset.bank.common.enums.TransferType;
import ma.enset.bank.common.events.TransferCreatedEvent;
import ma.enset.bank.common.events.TransferStatusChangedEvent;
import ma.enset.bank.common.exceptions.BusinessRuleException;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.axonframework.test.matchers.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class TransferAggregateTest {
  static final String RIB = "011780009876543210123485";
  static final Instant DATE = Instant.parse("2026-12-07T10:00:00Z");

  AggregateTestFixture<TransferAggregate> fixture;
  TransferCreatedEvent pending =
      new TransferCreatedEvent(
          "t1", "b1", RIB, new BigDecimal("500.00"), "Loyer", DATE, TransferType.NORMAL,
          TransferStatus.PENDING);

  @BeforeEach
  void setUp() {
    fixture = new AggregateTestFixture<>(TransferAggregate.class);
  }

  CreateTransferCommand create(String amount, TransferType type) {
    return new CreateTransferCommand("t1", "b1", RIB, new BigDecimal(amount), "Loyer", DATE, type);
  }

  @Test
  void normalTransferIsCreatedPending() {
    fixture.givenNoPriorActivity().when(create("500.00", TransferType.NORMAL)).expectEvents(pending);
  }

  @Test
  void instantTransferIsExecutedImmediately() {
    fixture
        .givenNoPriorActivity()
        .when(create("500.00", TransferType.INSTANT))
        .expectEvents(
            new TransferCreatedEvent(
                "t1", "b1", RIB, new BigDecimal("500.00"), "Loyer", DATE, TransferType.INSTANT,
                TransferStatus.PENDING),
            new TransferStatusChangedEvent(
                "t1", TransferStatus.PENDING, TransferStatus.EXECUTED,
                "Virement instantané exécuté immédiatement", DATE));
  }

  @Test
  void amountOfExactly100IsRefused() {
    fixture
        .givenNoPriorActivity()
        .when(create("100.00", TransferType.NORMAL))
        .expectException(BusinessRuleException.class)
        .expectExceptionMessage("Le montant doit être strictement supérieur à 100 DH")
        .expectNoEvents();
  }

  @Test
  void amountJustAbove100IsAccepted() {
    fixture
        .givenNoPriorActivity()
        .when(create("100.01", TransferType.NORMAL))
        .expectSuccessfulHandlerExecution();
  }

  @Test
  void insufficientBalanceIsRefused() {
    fixture
        .givenNoPriorActivity()
        .when(create("20000.01", TransferType.NORMAL))
        .expectException(BusinessRuleException.class)
        .expectExceptionMessage("Solde insuffisant sur le compte débité");
  }

  @Test
  void invalidSourceRibIsRefused() {
    fixture
        .givenNoPriorActivity()
        .when(new CreateTransferCommand("t1", "b1", "123", new BigDecimal("500"), "x", DATE, TransferType.NORMAL))
        .expectException(BusinessRuleException.class);
  }

  @ParameterizedTest
  @EnumSource(value = TransferStatus.class, names = {"EXECUTED", "REJECTED", "CANCELED"})
  void pendingCanMoveToFinalStates(TransferStatus target) {
    fixture
        .given(pending)
        .when(new ChangeTransferStatusCommand("t1", target, "motif"))
        .expectSuccessfulHandlerExecution()
        .expectEventsMatching(
            Matchers.payloadsMatching(
                Matchers.exactSequenceOf(
                    Matchers.predicate(
                        e -> e instanceof TransferStatusChangedEvent s
                            && s.previousStatus() == TransferStatus.PENDING
                            && s.status() == target),
                    Matchers.andNoMore())));
  }

  @ParameterizedTest
  @EnumSource(value = TransferStatus.class, names = {"EXECUTED", "REJECTED", "CANCELED"})
  void finalStatesCannotChange(TransferStatus finalState) {
    fixture
        .given(
            pending,
            new TransferStatusChangedEvent("t1", TransferStatus.PENDING, finalState, null, DATE))
        .when(new ChangeTransferStatusCommand("t1", TransferStatus.PENDING, null))
        .expectException(BusinessRuleException.class);
    fixture
        .given(
            pending,
            new TransferStatusChangedEvent("t1", TransferStatus.PENDING, finalState, null, DATE))
        .when(new ChangeTransferStatusCommand("t1", TransferStatus.EXECUTED, null))
        .expectException(BusinessRuleException.class);
  }

  @Test
  void pendingCannotGoBackToPending() {
    fixture
        .given(pending)
        .when(new ChangeTransferStatusCommand("t1", TransferStatus.PENDING, null))
        .expectException(BusinessRuleException.class)
        .expectExceptionMessage("Transition interdite : PENDING -> PENDING");
  }
}
