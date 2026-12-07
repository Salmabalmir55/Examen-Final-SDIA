package ma.enset.bank.beneficiary.query.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import ma.enset.bank.common.dtos.BeneficiaryDTO;
import ma.enset.bank.common.enums.PersonType;

/** Modele de lecture (projection) stocke dans H2. */
@Entity
public class Beneficiary {
  @Id private String id;
  private String firstName;
  private String lastName;
  private String rib;

  @Enumerated(EnumType.STRING)
  private PersonType type;

  protected Beneficiary() {}

  public Beneficiary(String id, String firstName, String lastName, String rib, PersonType type) {
    this.id = id;
    update(firstName, lastName, rib, type);
  }

  public void update(String firstName, String lastName, String rib, PersonType type) {
    this.firstName = firstName;
    this.lastName = lastName;
    this.rib = rib;
    this.type = type;
  }

  public BeneficiaryDTO toDto() {
    return new BeneficiaryDTO(id, firstName, lastName, rib, type);
  }

  public String getId() {
    return id;
  }
}
