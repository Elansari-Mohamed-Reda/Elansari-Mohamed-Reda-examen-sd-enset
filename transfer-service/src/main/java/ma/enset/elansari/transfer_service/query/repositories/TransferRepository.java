package ma.enset.elansari.transfer_service.query.repositories;

import java.util.List;
import ma.enset.elansari.common_api.enums.TransferStatus;
import ma.enset.elansari.transfer_service.query.entities.Transfer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransferRepository extends JpaRepository<Transfer, String> {

    List<Transfer> findAllByOrderByDateDesc();

    List<Transfer> findByOwnerUsernameOrderByDateDesc(String ownerUsername);

    List<Transfer> findByOwnerUsernameAndEtatOrderByDateDesc(String ownerUsername, TransferStatus etat);

    List<Transfer> findByEtatOrderByDateDesc(TransferStatus etat);

    List<Transfer> findByOwnerUsernameAndBeneficiaryIdOrderByDateDesc(String ownerUsername, String beneficiaryId);

    List<Transfer> findByBeneficiaryIdOrderByDateDesc(String beneficiaryId);
}
