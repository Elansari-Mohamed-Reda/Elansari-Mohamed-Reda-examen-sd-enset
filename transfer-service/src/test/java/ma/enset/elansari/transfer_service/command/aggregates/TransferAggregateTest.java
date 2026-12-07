package ma.enset.elansari.transfer_service.command.aggregates;

import static org.hamcrest.Matchers.containsString;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.stream.Stream;
import ma.enset.elansari.common_api.enums.TransferStatus;
import ma.enset.elansari.common_api.enums.TransferType;
import ma.enset.elansari.common_api.events.TransferCreatedEvent;
import ma.enset.elansari.common_api.events.TransferStatusChangedEvent;
import ma.enset.elansari.transfer_service.command.commands.ChangeTransferStatusCommand;
import ma.enset.elansari.transfer_service.command.commands.CreateTransferCommand;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.axonframework.test.aggregate.FixtureConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class TransferAggregateTest {

    private static final String RIB_SUFFICIENT = "011780000012345678901234";
    private static final String RIB_LOW_BALANCE_500 = "011780000012345678900000";
    private static final LocalDateTime FIXED_DATE = LocalDateTime.of(2026, 12, 7, 10, 30);

    private FixtureConfiguration<TransferAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(TransferAggregate.class);
    }

    @Test
    void shouldRejectAmountEqualTo100() {
        fixture.givenNoPriorActivity()
                .when(new CreateTransferCommand(
                        "tr-1", "ben-1", true, RIB_SUFFICIENT,
                        new BigDecimal("100.00"), "Loyer", FIXED_DATE, TransferType.NORMAL, "client1"))
                .expectException(IllegalArgumentException.class)
                .expectExceptionMessage(containsString("strictement supérieur à 100"));
    }

    @Test
    void shouldRejectAmountBelow100() {
        fixture.givenNoPriorActivity()
                .when(new CreateTransferCommand(
                        "tr-2", "ben-1", true, RIB_SUFFICIENT,
                        new BigDecimal("50.00"), "Achat", FIXED_DATE, TransferType.NORMAL, "client1"))
                .expectException(IllegalArgumentException.class)
                .expectExceptionMessage(containsString("100 DH"));
    }

    @Test
    void shouldRejectNonExistentOrUnverifiedBeneficiary() {
        fixture.givenNoPriorActivity()
                .when(new CreateTransferCommand(
                        "tr-3", "ben-unknown", false, RIB_SUFFICIENT,
                        new BigDecimal("250.00"), "Facture", FIXED_DATE, TransferType.NORMAL, "client1"))
                .expectException(IllegalArgumentException.class)
                .expectExceptionMessage(containsString("inexistant"));
    }

    @Test
    void shouldRejectInsufficientBalance() {
        fixture.givenNoPriorActivity()
                .when(new CreateTransferCommand(
                        "tr-4", "ben-1", true, RIB_LOW_BALANCE_500,
                        new BigDecimal("650.00"), "Virement supérieur au solde", FIXED_DATE,
                        TransferType.NORMAL, "client1"))
                .expectException(IllegalStateException.class)
                .expectExceptionMessage(containsString("Solde insuffisant"));
    }

    @Test
    void shouldCreateValidTransferWhenBalanceIsSufficient() {
        BigDecimal amount = new BigDecimal("450.00");
        fixture.givenNoPriorActivity()
                .when(new CreateTransferCommand(
                        "tr-5", "ben-1", true, RIB_LOW_BALANCE_500,
                        amount, "Paiement fournisseur", FIXED_DATE, TransferType.NORMAL, "client1"))
                .expectSuccessfulHandlerExecution()
                .expectEvents(new TransferCreatedEvent(
                        "tr-5", "ben-1", RIB_LOW_BALANCE_500, amount,
                        "Paiement fournisseur", FIXED_DATE, TransferType.NORMAL, TransferStatus.PENDING, "client1"));
    }

    @ParameterizedTest
    @MethodSource("allowedTransitions")
    void shouldAllowValidTransitionsFromPending(TransferStatus targetStatus, String username, boolean isAdmin) {
        TransferCreatedEvent created = new TransferCreatedEvent(
                "tr-6", "ben-1", RIB_SUFFICIENT, new BigDecimal("500.00"),
                "Test", FIXED_DATE, TransferType.NORMAL, TransferStatus.PENDING, "client1");

        fixture.given(created)
                .when(new ChangeTransferStatusCommand("tr-6", targetStatus, "Transition valide", username, isAdmin))
                .expectSuccessfulHandlerExecution();
    }

    static Stream<Arguments> allowedTransitions() {
        return Stream.of(
                Arguments.of(TransferStatus.EXECUTED, "admin1", true),
                Arguments.of(TransferStatus.REJECTED, "admin1", true),
                Arguments.of(TransferStatus.CANCELED, "client1", false)
        );
    }

    @ParameterizedTest
    @MethodSource("forbiddenTransitions")
    void shouldRejectAllForbiddenTransitions(TransferStatus initialStatus, TransferStatus targetStatus) {
        TransferCreatedEvent created = new TransferCreatedEvent(
                "tr-7", "ben-1", RIB_SUFFICIENT, new BigDecimal("500.00"),
                "Test", FIXED_DATE, TransferType.NORMAL, TransferStatus.PENDING, "client1");

        if (initialStatus == TransferStatus.PENDING) {
            fixture.given(created)
                    .when(new ChangeTransferStatusCommand("tr-7", targetStatus, "Test", "admin1", true))
                    .expectException(IllegalStateException.class)
                    .expectExceptionMessage(containsString("Transition de statut interdite"));
        } else {
            fixture.given(created, new TransferStatusChangedEvent("tr-7", initialStatus, "Init", FIXED_DATE))
                    .when(new ChangeTransferStatusCommand("tr-7", targetStatus, "Test", "admin1", true))
                    .expectException(IllegalStateException.class)
                    .expectExceptionMessage(containsString("Transition de statut interdite"));
        }
    }

    static Stream<Arguments> forbiddenTransitions() {
        return Stream.of(
                Arguments.of(TransferStatus.PENDING, TransferStatus.PENDING),
                Arguments.of(TransferStatus.EXECUTED, TransferStatus.PENDING),
                Arguments.of(TransferStatus.EXECUTED, TransferStatus.EXECUTED),
                Arguments.of(TransferStatus.EXECUTED, TransferStatus.REJECTED),
                Arguments.of(TransferStatus.EXECUTED, TransferStatus.CANCELED),
                Arguments.of(TransferStatus.REJECTED, TransferStatus.PENDING),
                Arguments.of(TransferStatus.REJECTED, TransferStatus.EXECUTED),
                Arguments.of(TransferStatus.REJECTED, TransferStatus.REJECTED),
                Arguments.of(TransferStatus.REJECTED, TransferStatus.CANCELED),
                Arguments.of(TransferStatus.CANCELED, TransferStatus.PENDING),
                Arguments.of(TransferStatus.CANCELED, TransferStatus.EXECUTED),
                Arguments.of(TransferStatus.CANCELED, TransferStatus.REJECTED),
                Arguments.of(TransferStatus.CANCELED, TransferStatus.CANCELED)
        );
    }

    @Test
    void shouldForbidClientFromExecutingTransfer() {
        TransferCreatedEvent created = new TransferCreatedEvent(
                "tr-8", "ben-1", RIB_SUFFICIENT, new BigDecimal("500.00"),
                "Test", FIXED_DATE, TransferType.NORMAL, TransferStatus.PENDING, "client1");

        fixture.given(created)
                .when(new ChangeTransferStatusCommand("tr-8", TransferStatus.EXECUTED, "Auto-exec", "client1", false))
                .expectException(SecurityException.class);
    }
}
