package ma.enset.bank.common.events;

import java.time.Instant;
import ma.enset.bank.common.enums.TransferStatus;

public record TransferStatusChangedEvent(
    String id, TransferStatus previousStatus, TransferStatus status, String reason, Instant date) {}
