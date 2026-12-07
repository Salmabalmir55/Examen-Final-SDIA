package ma.enset.bank.beneficiary.command.aggregates;

import static org.axonframework.modelling.command.AggregateLifecycle.apply;

import java.math.BigInteger;
import ma.enset.bank.common.commands.CreateBeneficiaryCommand;
import ma.enset.bank.common.commands.DeleteBeneficiaryCommand;
import ma.enset.bank.common.commands.UpdateBeneficiaryCommand;
import ma.enset.bank.common.enums.PersonType;
import ma.enset.bank.common.events.BeneficiaryCreatedEvent;
import ma.enset.bank.common.events.BeneficiaryDeletedEvent;
import ma.enset.bank.common.events.BeneficiaryUpdatedEvent;
import ma.enset.bank.common.exceptions.BusinessRuleException;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.spring.stereotype.Aggregate;

/**
 * Agregat beneficiaire : decide (command handlers) puis evolue uniquement a partir des evenements
 * (event sourcing handlers). Son etat est reconstruit depuis l'Event Store d'Axon Server.
 */
@Aggregate
public class BeneficiaryAggregate {
  @AggregateIdentifier private String id;
  private String firstName;
  private String lastName;
  private String rib;
  private PersonType type;
  private boolean deleted;

  protected BeneficiaryAggregate() {}

  @CommandHandler
  public BeneficiaryAggregate(CreateBeneficiaryCommand command) {
    validate(command.firstName(), command.lastName(), command.rib(), command.type());
    apply(
        new BeneficiaryCreatedEvent(
            command.id(),
            command.firstName().trim(),
            command.lastName().trim(),
            command.rib(),
            command.type()));
  }

  @CommandHandler
  public void handle(UpdateBeneficiaryCommand command) {
    if (deleted) throw new BusinessRuleException("Bénéficiaire supprimé : modification impossible");
    validate(command.firstName(), command.lastName(), command.rib(), command.type());
    apply(
        new BeneficiaryUpdatedEvent(
            id, command.firstName().trim(), command.lastName().trim(), command.rib(), command.type()));
  }

  @CommandHandler
  public void handle(DeleteBeneficiaryCommand command) {
    if (deleted) throw new BusinessRuleException("Bénéficiaire déjà supprimé");
    apply(new BeneficiaryDeletedEvent(id));
  }

  @EventSourcingHandler
  public void on(BeneficiaryCreatedEvent event) {
    this.id = event.id();
    this.firstName = event.firstName();
    this.lastName = event.lastName();
    this.rib = event.rib();
    this.type = event.type();
    this.deleted = false;
  }

  @EventSourcingHandler
  public void on(BeneficiaryUpdatedEvent event) {
    this.firstName = event.firstName();
    this.lastName = event.lastName();
    this.rib = event.rib();
    this.type = event.type();
  }

  @EventSourcingHandler
  public void on(BeneficiaryDeletedEvent event) {
    this.deleted = true;
  }

  private void validate(String first, String last, String rib, PersonType type) {
    if (first == null || first.isBlank()) throw new BusinessRuleException("Le prénom est obligatoire");
    if (last == null || last.isBlank()) throw new BusinessRuleException("Le nom est obligatoire");
    if (type == null) throw new BusinessRuleException("Le type de personne est obligatoire");
    if (!checkRibWithValidationService(rib))
      throw new BusinessRuleException("RIB invalide : 24 chiffres attendus avec une clé valide");
  }

  /**
   * Simule la reponse du service REST externe charge de valider un RIB marocain : 24 chiffres
   * (banque 3, ville 3, compte 16, cle 2) et cle de controle = 97 - ((22 premiers chiffres x 100)
   * mod 97).
   */
  private boolean checkRibWithValidationService(String rib) {
    if (rib == null || !rib.matches("\\d{24}")) return false;
    BigInteger body = new BigInteger(rib.substring(0, 22)).multiply(BigInteger.valueOf(100));
    int expectedKey = 97 - body.mod(BigInteger.valueOf(97)).intValue();
    return expectedKey == Integer.parseInt(rib.substring(22));
  }
}
