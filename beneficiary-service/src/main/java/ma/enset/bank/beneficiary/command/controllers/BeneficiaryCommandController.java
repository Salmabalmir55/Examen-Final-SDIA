package ma.enset.bank.beneficiary.command.controllers;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import ma.enset.bank.common.commands.CreateBeneficiaryCommand;
import ma.enset.bank.common.commands.DeleteBeneficiaryCommand;
import ma.enset.bank.common.commands.UpdateBeneficiaryCommand;
import ma.enset.bank.common.enums.PersonType;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Partie Command : envoie des commandes sur le bus Axon, ne lit jamais la base de lecture. */
@RestController
@RequestMapping("/api/beneficiaries")
public class BeneficiaryCommandController {
  private final CommandGateway commandGateway;
  private final EventStore eventStore;

  public BeneficiaryCommandController(CommandGateway commandGateway, EventStore eventStore) {
    this.commandGateway = commandGateway;
    this.eventStore = eventStore;
  }

  public record BeneficiaryRequest(
      @NotBlank String firstName,
      @NotBlank String lastName,
      @NotBlank String rib,
      @NotNull PersonType type) {}

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, String> create(@Valid @RequestBody BeneficiaryRequest request) {
    String id = UUID.randomUUID().toString();
    commandGateway.sendAndWait(
        new CreateBeneficiaryCommand(
            id, request.firstName(), request.lastName(), request.rib(), request.type()));
    return Map.of("id", id);
  }

  @PutMapping("/{id}")
  public Map<String, String> update(
      @PathVariable String id, @Valid @RequestBody BeneficiaryRequest request) {
    commandGateway.sendAndWait(
        new UpdateBeneficiaryCommand(
            id, request.firstName(), request.lastName(), request.rib(), request.type()));
    return Map.of("id", id);
  }

  @DeleteMapping("/{id}")
  public Map<String, String> delete(@PathVariable String id) {
    commandGateway.sendAndWait(new DeleteBeneficiaryCommand(id));
    return Map.of("id", id);
  }

  /** Historique des evenements de l'agregat, lu dans l'Event Store (Event Sourcing). */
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
