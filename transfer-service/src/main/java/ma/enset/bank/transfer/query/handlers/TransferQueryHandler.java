package ma.enset.bank.transfer.query.handlers;

import java.util.List;
import ma.enset.bank.common.dtos.TransferDTO;
import ma.enset.bank.common.dtos.TransferList;
import ma.enset.bank.common.queries.GetAllTransfersQuery;
import ma.enset.bank.common.queries.GetTransferByIdQuery;
import ma.enset.bank.common.queries.GetTransfersByBeneficiaryQuery;
import ma.enset.bank.common.queries.GetTransfersByStatusQuery;
import ma.enset.bank.transfer.query.entities.Transfer;
import ma.enset.bank.transfer.query.repositories.TransferRepository;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

@Component
public class TransferQueryHandler {
  private final TransferRepository repository;

  public TransferQueryHandler(TransferRepository repository) {
    this.repository = repository;
  }

  @QueryHandler
  public TransferList handle(GetAllTransfersQuery q) {
    return wrap(repository.findAllByOrderByDateDesc());
  }

  @QueryHandler
  public TransferDTO handle(GetTransferByIdQuery q) {
    return repository.findById(q.id()).map(Transfer::toDto).orElse(null);
  }

  @QueryHandler
  public TransferList handle(GetTransfersByBeneficiaryQuery q) {
    return wrap(repository.findByBeneficiaryIdOrderByDateDesc(q.beneficiaryId()));
  }

  @QueryHandler
  public TransferList handle(GetTransfersByStatusQuery q) {
    return wrap(repository.findByStatusOrderByDateDesc(q.status()));
  }

  private TransferList wrap(List<Transfer> transfers) {
    return new TransferList(transfers.stream().map(Transfer::toDto).toList());
  }
}
