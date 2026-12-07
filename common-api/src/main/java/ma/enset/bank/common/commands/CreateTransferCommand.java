package ma.enset.bank.common.commands;

import java.math.BigDecimal;
import java.time.Instant;
import ma.enset.bank.common.enums.TransferType;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record CreateTransferCommand(
    @TargetAggregateIdentifier String id,
    String beneficiaryId,
    String sourceRib,
    BigDecimal amount,
    String description,
    Instant date,
    TransferType type) {}
