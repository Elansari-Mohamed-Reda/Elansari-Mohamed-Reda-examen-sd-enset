package ma.enset.elansari.beneficiary_service.query.repositories;

import java.util.List;
import ma.enset.elansari.beneficiary_service.query.entities.Beneficiary;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BeneficiaryRepository extends JpaRepository<Beneficiary, String> {

    List<Beneficiary> findByOwnerUsernameOrderByNomAsc(String ownerUsername);

    @Query("""
            SELECT b FROM Beneficiary b
            WHERE b.ownerUsername = :ownerUsername
              AND (LOWER(b.nom) LIKE LOWER(CONCAT('%', :term, '%'))
                OR LOWER(b.prenom) LIKE LOWER(CONCAT('%', :term, '%'))
                OR b.rib LIKE CONCAT('%', :term, '%'))
            ORDER BY b.nom ASC
            """)
    List<Beneficiary> searchByOwner(@Param("ownerUsername") String ownerUsername, @Param("term") String term);

    @Query("""
            SELECT b FROM Beneficiary b
            WHERE LOWER(b.nom) LIKE LOWER(CONCAT('%', :term, '%'))
               OR LOWER(b.prenom) LIKE LOWER(CONCAT('%', :term, '%'))
               OR b.rib LIKE CONCAT('%', :term, '%')
            ORDER BY b.nom ASC
            """)
    List<Beneficiary> searchAll(@Param("term") String term);
}
