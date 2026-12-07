package ma.enset.bank.common.queries;

/** Recherche par nom, prenom ou RIB (contient, sans casse). */
public record SearchBeneficiariesQuery(String keyword) {}
