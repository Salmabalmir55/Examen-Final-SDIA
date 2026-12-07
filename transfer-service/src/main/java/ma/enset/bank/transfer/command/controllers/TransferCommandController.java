package ma.enset.bank.transfer.command.controllers;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import ma.enset.bank.common.commands.ChangeTransferStatusCommand;
import ma.enset.bank.common.commands.CreateTransferCommand;
import ma.enset.bank.common.dtos.BeneficiaryDTO;
import ma.enset.bank.common.enums.TransferStatus;
import ma.enset.bank.common.enums.TransferType;
import ma.enset.bank.common.exceptions.BusinessRuleException;
import ma.enset.bank.common.queries.GetBeneficiaryByIdQuery;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Partie Command des virements. */
@RestController
@RequestMapping("/api/transfers")
public class TransferCommandController {
  private final CommandGateway commandGateway;
  private final QueryGateway queryGateway;
  private final EventStore eventStore;

  public TransferCommandController(
      CommandGateway commandGateway, QueryGateway queryGateway, EventStore eventStore) {
    this.commandGateway = commandGateway;
    this.queryGateway = queryGateway;
    this.eventStore = eventStore;
  }

  public record TransferRequest(
      @NotBlank String beneficiaryId,
      @NotBlank String sourceRib,
      @NotNull BigDecimal amount,
      String description,
      @NotNull TransferType type) {}

  public record StatusRequest(@NotNull TransferStatus status, String reason) {}

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, String> create(@Valid @RequestBody TransferRequest r) throws Exception {
    // Le beneficiaire est verifie aupres de beneficiary-service via le bus de requetes d'Axon Server.
    BeneficiaryDTO beneficiary =
        queryGateway
            .query(
                new GetBeneficiaryByIdQuery(r.beneficiaryId()),
                ResponseTypes.instanceOf(BeneficiaryDTO.class))
            .get(5, TimeUnit.SECONDS);
    if (beneficiary == null) throw new BusinessRuleException("Bénéficiaire introuvable");
    String id = UUID.randomUUID().toString();
    commandGateway.sendAndWait(
        new CreateTransferCommand(
            id,
            r.beneficiaryId(),
            r.sourceRib(),
            r.amount(),
            r.description(),
            Instant.now(),
            r.type()));
    return Map.of("id", id);
  }

  @PatchMapping("/{id}/status")
  public Map<String, String> changeStatus(
      @PathVariable String id, @Valid @RequestBody StatusRequest r) {
    commandGateway.sendAndWait(new ChangeTransferStatusCommand(id, r.status(), r.reason()));
    return Map.of("id", id, "status", r.status().name());
  }

  /** Historique des evenements du virement (Event Store d'Axon Server). */
  @GetMapping("/{id}/events")
  public List<Map<String, Object>> events(@PathVariable String id) {
    return eventStore
        .readEvents(id)
        .asStream()
        .map(
            e ->
                Map.<String, Object>of(
                    "sequence", e.getSequenceNumber(),
                    "type", e.getPayloadType().getSimpleName(),
                    "timestamp", e.getTimestamp().toString(),
                    "payload", e.getPayload()))
        .toList();
  }
}
