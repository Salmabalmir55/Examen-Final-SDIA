package ma.enset.bank.beneficiary.query.handlers;

import ma.enset.bank.beneficiary.query.entities.Beneficiary;
import ma.enset.bank.beneficiary.query.repositories.BeneficiaryRepository;
import ma.enset.bank.common.dtos.BeneficiaryDTO;
import ma.enset.bank.common.dtos.BeneficiaryList;
import ma.enset.bank.common.queries.GetAllBeneficiariesQuery;
import ma.enset.bank.common.queries.GetBeneficiaryByIdQuery;
import ma.enset.bank.common.queries.SearchBeneficiariesQuery;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

/** Repond aux requetes du bus Axon (y compris celles emises par d'autres micro-services). */
@Component
public class BeneficiaryQueryHandler {
  private final BeneficiaryRepository repository;

  public BeneficiaryQueryHandler(BeneficiaryRepository repository) {
    this.repository = repository;
  }

  @QueryHandler
  public BeneficiaryList handle(GetAllBeneficiariesQuery query) {
    return new BeneficiaryList(repository.findAll().stream().map(Beneficiary::toDto).toList());
  }

  @QueryHandler
  public BeneficiaryDTO handle(GetBeneficiaryByIdQuery query) {
    return repository.findById(query.id()).map(Beneficiary::toDto).orElse(null);
  }

  @QueryHandler
  public BeneficiaryList handle(SearchBeneficiariesQuery query) {
    String k = query.keyword() == null ? "" : query.keyword().trim();
    return new BeneficiaryList(
        repository
            .findByFirstNameContainingIgnoreCaseOrLastNameContainingIgnoreCaseOrRibContaining(k, k, k)
            .stream()
            .map(Beneficiary::toDto)
            .toList());
  }
}
