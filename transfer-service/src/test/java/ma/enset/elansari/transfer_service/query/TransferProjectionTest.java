package ma.enset.elansari.transfer_service.query;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import ma.enset.elansari.common_api.dtos.TransferDTO;
import ma.enset.elansari.common_api.enums.TransferStatus;
import ma.enset.elansari.common_api.enums.TransferType;
import ma.enset.elansari.common_api.events.TransferCreatedEvent;
import ma.enset.elansari.common_api.events.TransferStatusChangedEvent;
import ma.enset.elansari.transfer_service.query.handlers.TransferEventHandler;
import ma.enset.elansari.transfer_service.query.handlers.TransferQueryHandler;
import ma.enset.elansari.transfer_service.query.queries.GetAllTransfersQuery;
import ma.enset.elansari.transfer_service.query.queries.GetTransfersByStatusQuery;
import ma.enset.elansari.transfer_service.query.repositories.TransferRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class TransferProjectionTest {

    @Autowired
    private TransferRepository repository;

    private TransferEventHandler eventHandler;
    private TransferQueryHandler queryHandler;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        eventHandler = new TransferEventHandler(repository);
        queryHandler = new TransferQueryHandler(repository);
    }

    @Test
    void shouldUpdateProjectionOnEventsAndIsolateClients() {
        LocalDateTime now = LocalDateTime.now();
        eventHandler.on(new TransferCreatedEvent(
                "t1", "b1", "011780000012345678901234", new BigDecimal("1200.00"),
                "Loyer", now, TransferType.NORMAL, TransferStatus.PENDING, "client1"));
        eventHandler.on(new TransferCreatedEvent(
                "t2", "b2", "007780000098765432109876", new BigDecimal("850.00"),
                "Facture", now.plusMinutes(1), TransferType.INSTANTANE, TransferStatus.PENDING, "client2"));

        assertThat(queryHandler.on(new GetAllTransfersQuery("client1", false))).hasSize(1);
        assertThat(queryHandler.on(new GetAllTransfersQuery("admin1", true))).hasSize(2);

        eventHandler.on(new TransferStatusChangedEvent(
                "t1", TransferStatus.EXECUTED, "Compensation validée", now.plusMinutes(2)));

        TransferDTO[] executedForClient1 = queryHandler.on(
                new GetTransfersByStatusQuery("client1", false, TransferStatus.EXECUTED));
        assertThat(executedForClient1).hasSize(1);
        assertThat(executedForClient1[0].etat()).isEqualTo(TransferStatus.EXECUTED);
        assertThat(executedForClient1[0].statusReason()).isEqualTo("Compensation validée");
    }
}
