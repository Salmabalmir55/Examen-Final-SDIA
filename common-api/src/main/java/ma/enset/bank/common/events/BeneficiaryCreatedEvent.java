package ma.enset.bank.common.events;

import ma.enset.bank.common.enums.PersonType;

public record BeneficiaryCreatedEvent(
    String id, String firstName, String lastName, String rib, PersonType type) {}
