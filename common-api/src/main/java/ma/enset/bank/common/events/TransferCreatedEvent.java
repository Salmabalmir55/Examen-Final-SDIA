package ma.enset.bank.common.events;

import java.math.BigDecimal;
import java.time.Instant;
import ma.enset.bank.common.enums.TransferStatus;
import ma.enset.bank.common.enums.TransferType;

public record TransferCreatedEvent(
    String id,
    String beneficiaryId,
    String sourceRib,
    BigDecimal amount,
    String description,
    Instant date,
    TransferType type,
    TransferStatus status) {}
