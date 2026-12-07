package ma.enset.bank.beneficiary.command.aggregates;

import ma.enset.bank.common.commands.CreateBeneficiaryCommand;
import ma.enset.bank.common.commands.DeleteBeneficiaryCommand;
import ma.enset.bank.common.commands.UpdateBeneficiaryCommand;
import ma.enset.bank.common.enums.PersonType;
import ma.enset.bank.common.events.BeneficiaryCreatedEvent;
import ma.enset.bank.common.events.BeneficiaryDeletedEvent;
import ma.enset.bank.common.events.BeneficiaryUpdatedEvent;
import ma.enset.bank.common.exceptions.BusinessRuleException;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BeneficiaryAggregateTest {
  static final String VALID_RIB = "007780000123456789012396";
  static final String OTHER_VALID_RIB = "230780001234567890123466";

  AggregateTestFixture<BeneficiaryAggregate> fixture;
  BeneficiaryCreatedEvent created =
      new BeneficiaryCreatedEvent("b1", "Salma", "Balmir", VALID_RIB, PersonType.PHYSICAL);

  @BeforeEach
  void setUp() {
    fixture = new AggregateTestFixture<>(BeneficiaryAggregate.class);
  }

  @Test
  void createsBeneficiaryWithValidRib() {
    fixture
        .givenNoPriorActivity()
        .when(new CreateBeneficiaryCommand("b1", "Salma", "Balmir", VALID_RIB, PersonType.PHYSICAL))
        .expectSuccessfulHandlerExecution()
        .expectEvents(created);
  }

  @Test
  void refusesRibWithWrongLength() {
    fixture
        .givenNoPriorActivity()
        .when(new CreateBeneficiaryCommand("b1", "Salma", "Balmir", "12345", PersonType.PHYSICAL))
        .expectException(BusinessRuleException.class)
        .expectNoEvents();
  }

  @Test
  void refusesRibWithWrongKey() {
    fixture
        .givenNoPriorActivity()
        .when(
            new CreateBeneficiaryCommand(
                "b1", "Salma", "Balmir", "007780000123456789012397", PersonType.PHYSICAL))
        .expectException(BusinessRuleException.class)
        .expectExceptionMessage("RIB invalide : 24 chiffres attendus avec une clé valide");
  }

  @Test
  void refusesRibWithLetters() {
    fixture
        .givenNoPriorActivity()
        .when(
            new CreateBeneficiaryCommand(
                "b1", "ACME", "SARL", "00778000012345678901239A", PersonType.LEGAL))
        .expectException(BusinessRuleException.class);
  }

  @Test
  void refusesMissingNameAndType() {
    fixture
        .givenNoPriorActivity()
        .when(new CreateBeneficiaryCommand("b1", " ", "Balmir", VALID_RIB, PersonType.PHYSICAL))
        .expectException(BusinessRuleException.class);
    fixture
        .givenNoPriorActivity()
        .when(new CreateBeneficiaryCommand("b1", "Salma", "Balmir", VALID_RIB, null))
        .expectException(BusinessRuleException.class);
  }

  @Test
  void updatesBeneficiary() {
    fixture
        .given(created)
        .when(new UpdateBeneficiaryCommand("b1", "Salma", "Balmir", OTHER_VALID_RIB, PersonType.LEGAL))
        .expectEvents(
            new BeneficiaryUpdatedEvent("b1", "Salma", "Balmir", OTHER_VALID_RIB, PersonType.LEGAL));
  }

  @Test
  void deletedBeneficiaryCannotBeUpdated() {
    fixture
        .given(created, new BeneficiaryDeletedEvent("b1"))
        .when(new UpdateBeneficiaryCommand("b1", "Salma", "Balmir", VALID_RIB, PersonType.PHYSICAL))
        .expectException(BusinessRuleException.class);
  }

  @Test
  void deletesBeneficiary() {
    fixture
        .given(created)
        .when(new DeleteBeneficiaryCommand("b1"))
        .expectEvents(new BeneficiaryDeletedEvent("b1"));
  }
}
