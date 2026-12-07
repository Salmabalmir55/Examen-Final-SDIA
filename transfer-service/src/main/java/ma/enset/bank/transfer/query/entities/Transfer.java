package ma.enset.bank.transfer.query.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import java.math.BigDecimal;
import java.time.Instant;
import ma.enset.bank.common.dtos.TransferDTO;
import ma.enset.bank.common.enums.TransferStatus;
import ma.enset.bank.common.enums.TransferType;

/** Modele de lecture des virements (projection H2). */
@Entity
public class Transfer {
  @Id private String id;
  private String beneficiaryId;
  private String sourceRib;

  @Column(precision = 15, scale = 2)
  private BigDecimal amount;

  private String description;
  private Instant date;

  @Enumerated(EnumType.STRING)
  private TransferType type;

  @Enumerated(EnumType.STRING)
  private TransferStatus status;

  protected Transfer() {}

  public Transfer(
      String id,
      String beneficiaryId,
      String sourceRib,
      BigDecimal amount,
      String description,
      Instant date,
      TransferType type,
      TransferStatus status) {
    this.id = id;
    this.beneficiaryId = beneficiaryId;
    this.sourceRib = sourceRib;
    this.amount = amount;
    this.description = description;
    this.date = date;
    this.type = type;
    this.status = status;
  }

  public void setStatus(TransferStatus status) {
    this.status = status;
  }

  public TransferDTO toDto() {
    return new TransferDTO(id, beneficiaryId, sourceRib, amount, description, date, type, status);
  }
}
