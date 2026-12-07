package ma.enset.bank.beneficiary.query.repositories;

import java.util.List;
import ma.enset.bank.beneficiary.query.entities.Beneficiary;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BeneficiaryRepository extends JpaRepository<Beneficiary, String> {
  List<Beneficiary>
      findByFirstNameContainingIgnoreCaseOrLastNameContainingIgnoreCaseOrRibContaining(
          String firstName, String lastName, String rib);
}
