package ma.enset.bank.common.commands;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record DeleteBeneficiaryCommand(@TargetAggregateIdentifier String id) {}
