package ma.enset.bank.transfer.query.repositories;

import java.util.List;
import ma.enset.bank.common.enums.TransferStatus;
import ma.enset.bank.transfer.query.entities.Transfer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransferRepository extends JpaRepository<Transfer, String> {
  List<Transfer> findByBeneficiaryIdOrderByDateDesc(String beneficiaryId);

  List<Transfer> findByStatusOrderByDateDesc(TransferStatus status);

  List<Transfer> findAllByOrderByDateDesc();
}
