package ma.enset.bank.common.dtos;

import ma.enset.bank.common.enums.PersonType;

public record BeneficiaryDTO(
    String id, String firstName, String lastName, String rib, PersonType type) {}
