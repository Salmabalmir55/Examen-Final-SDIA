package ma.enset.bank.beneficiary.query.handlers;

import ma.enset.bank.beneficiary.query.entities.Beneficiary;
import ma.enset.bank.beneficiary.query.repositories.BeneficiaryRepository;
import ma.enset.bank.common.events.BeneficiaryCreatedEvent;
import ma.enset.bank.common.events.BeneficiaryDeletedEvent;
import ma.enset.bank.common.events.BeneficiaryUpdatedEvent;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Projection : met a jour la base de lecture a partir des evenements recus d'Axon Server. */
@Component
@ProcessingGroup("beneficiary-projection")
@Transactional
public class BeneficiaryEventHandler {
  private final BeneficiaryRepository repository;

  public BeneficiaryEventHandler(BeneficiaryRepository repository) {
    this.repository = repository;
  }

  @EventHandler
  public void on(BeneficiaryCreatedEvent e) {
    repository.save(new Beneficiary(e.id(), e.firstName(), e.lastName(), e.rib(), e.type()));
  }

  @EventHandler
  public void on(BeneficiaryUpdatedEvent e) {
    repository
        .findById(e.id())
        .ifPresent(
            b -> {
              b.update(e.firstName(), e.lastName(), e.rib(), e.type());
              repository.save(b);
            });
  }

  @EventHandler
  public void on(BeneficiaryDeletedEvent e) {
    repository.deleteById(e.id());
  }
}
