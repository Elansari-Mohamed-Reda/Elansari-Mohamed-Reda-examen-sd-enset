package ma.enset.elansari.beneficiary_service.query;

import static org.assertj.core.api.Assertions.assertThat;

import ma.enset.elansari.beneficiary_service.query.entities.Beneficiary;
import ma.enset.elansari.beneficiary_service.query.handlers.BeneficiaryEventHandler;
import ma.enset.elansari.beneficiary_service.query.handlers.BeneficiaryQueryHandler;
import ma.enset.elansari.beneficiary_service.query.queries.GetAllBeneficiariesQuery;
import ma.enset.elansari.beneficiary_service.query.queries.SearchBeneficiariesQuery;
import ma.enset.elansari.beneficiary_service.query.repositories.BeneficiaryRepository;
import ma.enset.elansari.common_api.dtos.BeneficiaryDTO;
import ma.enset.elansari.common_api.enums.TypePersonne;
import ma.enset.elansari.common_api.events.BeneficiaryCreatedEvent;
import ma.enset.elansari.common_api.events.BeneficiaryDeletedEvent;
import ma.enset.elansari.common_api.events.BeneficiaryUpdatedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class BeneficiaryProjectionTest {

    @Autowired
    private BeneficiaryRepository repository;

    private BeneficiaryEventHandler eventHandler;
    private BeneficiaryQueryHandler queryHandler;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        eventHandler = new BeneficiaryEventHandler(repository);
        queryHandler = new BeneficiaryQueryHandler(repository);
    }

    @Test
    void shouldPersistUpdateDeleteProjectionsAndEnforceIsolation() {
        eventHandler.on(new BeneficiaryCreatedEvent(
                "b1", "Idrissi", "Salma", "011780000012345678901234", TypePersonne.PHYSIQUE, "client1"));
        eventHandler.on(new BeneficiaryCreatedEvent(
                "b2", "Fassi", "Omar", "007780000098765432109876", TypePersonne.PHYSIQUE, "client2"));

        BeneficiaryDTO[] client1List = queryHandler.on(new GetAllBeneficiariesQuery("client1", false));
        assertThat(client1List).hasSize(1);
        assertThat(client1List[0].nom()).isEqualTo("Idrissi");

        BeneficiaryDTO[] adminList = queryHandler.on(new GetAllBeneficiariesQuery("admin1", true));
        assertThat(adminList).hasSize(2);

        eventHandler.on(new BeneficiaryUpdatedEvent(
                "b1", "Idrissi-El", "Salma", "011780000012345678909999", TypePersonne.PHYSIQUE, "client1"));

        Beneficiary updated = repository.findById("b1").orElseThrow();
        assertThat(updated.getNom()).isEqualTo("Idrissi-El");
        assertThat(updated.getRib()).isEqualTo("011780000012345678909999");

        BeneficiaryDTO[] searchResults = queryHandler.on(new SearchBeneficiariesQuery("client1", false, "Salma"));
        assertThat(searchResults).hasSize(1);

        eventHandler.on(new BeneficiaryDeletedEvent("b1", "client1"));
        assertThat(repository.findById("b1")).isEmpty();
        assertThat(repository.findById("b2")).isPresent();
    }
}
