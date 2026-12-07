package ma.enset.bank.common.queries;

import ma.enset.bank.common.enums.TransferStatus;

public record GetTransfersByStatusQuery(TransferStatus status) {}
