package ma.enset.bank.common.events;

import ma.enset.bank.common.enums.PersonType;

public record BeneficiaryUpdatedEvent(
    String id, String firstName, String lastName, String rib, PersonType type) {}
