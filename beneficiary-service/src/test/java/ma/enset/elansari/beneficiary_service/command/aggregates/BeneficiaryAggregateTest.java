package ma.enset.elansari.beneficiary_service.command.aggregates;

import static org.hamcrest.Matchers.containsString;

import ma.enset.elansari.beneficiary_service.command.commands.CreateBeneficiaryCommand;
import ma.enset.elansari.beneficiary_service.command.commands.DeleteBeneficiaryCommand;
import ma.enset.elansari.beneficiary_service.command.commands.UpdateBeneficiaryCommand;
import ma.enset.elansari.common_api.enums.TypePersonne;
import ma.enset.elansari.common_api.events.BeneficiaryCreatedEvent;
import ma.enset.elansari.common_api.events.BeneficiaryDeletedEvent;
import ma.enset.elansari.common_api.events.BeneficiaryUpdatedEvent;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.axonframework.test.aggregate.FixtureConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BeneficiaryAggregateTest {

    private static final String VALID_RIB = "011780000012345678901234";
    private static final String VALID_RIB_2 = "007780000098765432109876";

    private FixtureConfiguration<BeneficiaryAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(BeneficiaryAggregate.class);
    }

    @Test
    void shouldCreateValidBeneficiaryPhysique() {
        fixture.givenNoPriorActivity()
                .when(new CreateBeneficiaryCommand(
                        "ben-1", "Alami", "Youssef", "0117 8000 0012 3456 7890 1234",
                        TypePersonne.PHYSIQUE, "client1"))
                .expectSuccessfulHandlerExecution()
                .expectEvents(new BeneficiaryCreatedEvent(
                        "ben-1", "Alami", "Youssef", VALID_RIB, TypePersonne.PHYSIQUE, "client1"));
    }

    @Test
    void shouldCreateValidBeneficiaryMorale() {
        fixture.givenNoPriorActivity()
                .when(new CreateBeneficiaryCommand(
                        "ben-2", "Atlas Tech SARL", "Direction Financière", VALID_RIB,
                        TypePersonne.MORALE, "client1"))
                .expectSuccessfulHandlerExecution()
                .expectEvents(new BeneficiaryCreatedEvent(
                        "ben-2", "Atlas Tech SARL", "Direction Financière", VALID_RIB, TypePersonne.MORALE, "client1"));
    }

    @Test
    void shouldRejectInvalidRibFormat() {
        fixture.givenNoPriorActivity()
                .when(new CreateBeneficiaryCommand(
                        "ben-3", "Alami", "Youssef", "12345", TypePersonne.PHYSIQUE, "client1"))
                .expectException(IllegalArgumentException.class)
                .expectExceptionMessage(containsString("24 chiffres"));
    }

    @Test
    void shouldRejectRibRejectedByExternalPocSimulation() {
        fixture.givenNoPriorActivity()
                .when(new CreateBeneficiaryCommand(
                        "ben-4", "Alami", "Youssef", "000000123456789012345678",
                        TypePersonne.PHYSIQUE, "client1"))
                .expectException(IllegalArgumentException.class)
                .expectExceptionMessage(containsString("simulation POC"));
    }

    @Test
    void shouldRejectMissingNom() {
        fixture.givenNoPriorActivity()
                .when(new CreateBeneficiaryCommand(
                        "ben-5", " ", "Youssef", VALID_RIB, TypePersonne.PHYSIQUE, "client1"))
                .expectException(IllegalArgumentException.class)
                .expectExceptionMessage(containsString("nom"));
    }

    @Test
    void shouldRejectMissingPrenom() {
        fixture.givenNoPriorActivity()
                .when(new CreateBeneficiaryCommand(
                        "ben-6", "Alami", "", VALID_RIB, TypePersonne.PHYSIQUE, "client1"))
                .expectException(IllegalArgumentException.class)
                .expectExceptionMessage(containsString("prénom"));
    }

    @Test
    void shouldRejectMissingTypePersonne() {
        fixture.givenNoPriorActivity()
                .when(new CreateBeneficiaryCommand(
                        "ben-7", "Alami", "Youssef", VALID_RIB, null, "client1"))
                .expectException(IllegalArgumentException.class)
                .expectExceptionMessage(containsString("type de personne"));
    }

    @Test
    void shouldRejectIncoherentTypePersonneForCompanyName() {
        fixture.givenNoPriorActivity()
                .when(new CreateBeneficiaryCommand(
                        "ben-8", "Maghreb Logistics SARL", "Karim", VALID_RIB,
                        TypePersonne.PHYSIQUE, "client1"))
                .expectException(IllegalArgumentException.class)
                .expectExceptionMessage(containsString("MORALE"));
    }

    @Test
    void shouldUpdateBeneficiaryWhenOwnerMatches() {
        fixture.given(new BeneficiaryCreatedEvent(
                        "ben-9", "Alami", "Youssef", VALID_RIB, TypePersonne.PHYSIQUE, "client1"))
                .when(new UpdateBeneficiaryCommand(
                        "ben-9", "Alami", "Youssef", VALID_RIB_2, TypePersonne.PHYSIQUE, "client1", false))
                .expectSuccessfulHandlerExecution()
                .expectEvents(new BeneficiaryUpdatedEvent(
                        "ben-9", "Alami", "Youssef", VALID_RIB_2, TypePersonne.PHYSIQUE, "client1"));
    }

    @Test
    void shouldRejectUpdateByAnotherClient() {
        fixture.given(new BeneficiaryCreatedEvent(
                        "ben-10", "Alami", "Youssef", VALID_RIB, TypePersonne.PHYSIQUE, "client1"))
                .when(new UpdateBeneficiaryCommand(
                        "ben-10", "Bennani", "Sara", VALID_RIB_2, TypePersonne.PHYSIQUE, "client2", false))
                .expectException(SecurityException.class);
    }

    @Test
    void shouldDeleteBeneficiary() {
        fixture.given(new BeneficiaryCreatedEvent(
                        "ben-11", "Alami", "Youssef", VALID_RIB, TypePersonne.PHYSIQUE, "client1"))
                .when(new DeleteBeneficiaryCommand("ben-11", "client1", false))
                .expectSuccessfulHandlerExecution()
                .expectEvents(new BeneficiaryDeletedEvent("ben-11", "client1"));
    }

    @Test
    void shouldRejectUpdateAfterDelete() {
        fixture.given(
                        new BeneficiaryCreatedEvent(
                                "ben-12", "Alami", "Youssef", VALID_RIB, TypePersonne.PHYSIQUE, "client1"),
                        new BeneficiaryDeletedEvent("ben-12", "client1"))
                .when(new UpdateBeneficiaryCommand(
                        "ben-12", "Alami", "Youssef", VALID_RIB_2, TypePersonne.PHYSIQUE, "client1", false))
                .expectException(IllegalStateException.class);
    }
}
