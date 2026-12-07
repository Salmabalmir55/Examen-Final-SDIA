package ma.enset.bank.common.dtos;

import java.util.List;

/** Enveloppe typee : preserve le type des elements lors du transport JSON via Axon Server. */
public record BeneficiaryList(List<BeneficiaryDTO> items) {}
