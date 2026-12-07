package ma.enset.bank.transfer.query.controllers;

import java.util.List;
import ma.enset.bank.common.dtos.TransferDTO;
import ma.enset.bank.common.dtos.TransferList;
import ma.enset.bank.common.enums.TransferStatus;
import ma.enset.bank.common.queries.GetAllTransfersQuery;
import ma.enset.bank.common.queries.GetTransferByIdQuery;
import ma.enset.bank.common.queries.GetTransfersByBeneficiaryQuery;
import ma.enset.bank.common.queries.GetTransfersByStatusQuery;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Partie Query des virements. */
@RestController
@RequestMapping("/api/transfers")
public class TransferQueryController {
  private final QueryGateway queryGateway;

  public TransferQueryController(QueryGateway queryGateway) {
    this.queryGateway = queryGateway;
  }

  @GetMapping
  public List<TransferDTO> all(
      @RequestParam(required = false) String beneficiaryId,
      @RequestParam(required = false) TransferStatus status) {
    Object query;
    if (beneficiaryId != null && !beneficiaryId.isBlank())
      query = new GetTransfersByBeneficiaryQuery(beneficiaryId);
    else if (status != null) query = new GetTransfersByStatusQuery(status);
    else query = new GetAllTransfersQuery();
    return queryGateway.query(query, ResponseTypes.instanceOf(TransferList.class)).join().items();
  }

  @GetMapping("/{id}")
  public ResponseEntity<TransferDTO> byId(@PathVariable String id) {
    TransferDTO dto =
        queryGateway
            .query(new GetTransferByIdQuery(id), ResponseTypes.instanceOf(TransferDTO.class))
            .join();
    return dto == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(dto);
  }
}
