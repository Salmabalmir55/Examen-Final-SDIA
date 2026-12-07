package ma.enset.bank.beneficiary.query.controllers;

import java.util.List;
import ma.enset.bank.common.dtos.BeneficiaryDTO;
import ma.enset.bank.common.dtos.BeneficiaryList;
import ma.enset.bank.common.queries.GetAllBeneficiariesQuery;
import ma.enset.bank.common.queries.GetBeneficiaryByIdQuery;
import ma.enset.bank.common.queries.SearchBeneficiariesQuery;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Partie Query : interroge le bus de requetes Axon, sans jamais modifier l'etat. */
@RestController
@RequestMapping("/api/beneficiaries")
public class BeneficiaryQueryController {
  private final QueryGateway queryGateway;

  public BeneficiaryQueryController(QueryGateway queryGateway) {
    this.queryGateway = queryGateway;
  }

  @GetMapping
  public List<BeneficiaryDTO> all(@RequestParam(required = false) String keyword) {
    Object query =
        keyword == null || keyword.isBlank()
            ? new GetAllBeneficiariesQuery()
            : new SearchBeneficiariesQuery(keyword);
    return queryGateway.query(query, ResponseTypes.instanceOf(BeneficiaryList.class)).join().items();
  }

  @GetMapping("/{id}")
  public ResponseEntity<BeneficiaryDTO> byId(@PathVariable String id) {
    BeneficiaryDTO dto =
        queryGateway
            .query(new GetBeneficiaryByIdQuery(id), ResponseTypes.instanceOf(BeneficiaryDTO.class))
            .join();
    return dto == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(dto);
  }
}
