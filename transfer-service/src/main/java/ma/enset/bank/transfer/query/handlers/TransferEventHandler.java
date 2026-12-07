package ma.enset.bank.transfer.query.handlers;

import ma.enset.bank.common.events.TransferCreatedEvent;
import ma.enset.bank.common.events.TransferStatusChangedEvent;
import ma.enset.bank.transfer.query.entities.Transfer;
import ma.enset.bank.transfer.query.repositories.TransferRepository;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Projection des virements dans la base de lecture. */
@Component
@ProcessingGroup("transfer-projection")
@Transactional
public class TransferEventHandler {
  private final TransferRepository repository;

  public TransferEventHandler(TransferRepository repository) {
    this.repository = repository;
  }

  @EventHandler
  public void on(TransferCreatedEvent e) {
    repository.save(
        new Transfer(
            e.id(),
            e.beneficiaryId(),
            e.sourceRib(),
            e.amount(),
            e.description(),
            e.date(),
            e.type(),
            e.status()));
  }

  @EventHandler
  public void on(TransferStatusChangedEvent e) {
    Transfer t = repository.findById(e.id()).orElseThrow();
    t.setStatus(e.status());
    repository.save(t);
  }
}
