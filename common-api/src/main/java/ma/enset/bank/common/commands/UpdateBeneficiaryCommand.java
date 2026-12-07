package ma.enset.bank.common.commands;

import ma.enset.bank.common.enums.PersonType;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record UpdateBeneficiaryCommand(
    @TargetAggregateIdentifier String id,
    String firstName,
    String lastName,
    String rib,
    PersonType type) {}
