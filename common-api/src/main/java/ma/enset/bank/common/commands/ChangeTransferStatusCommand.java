package ma.enset.bank.common.commands;

import ma.enset.bank.common.enums.TransferStatus;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record ChangeTransferStatusCommand(
    @TargetAggregateIdentifier String id, TransferStatus status, String reason) {}
