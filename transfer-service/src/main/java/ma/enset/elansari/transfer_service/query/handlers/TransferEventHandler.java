package ma.enset.elansari.transfer_service.query.handlers;

import lombok.extern.slf4j.Slf4j;
import ma.enset.elansari.common_api.events.TransferCreatedEvent;
import ma.enset.elansari.common_api.events.TransferStatusChangedEvent;
import ma.enset.elansari.transfer_service.query.entities.Transfer;
import ma.enset.elansari.transfer_service.query.repositories.TransferRepository;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class TransferEventHandler {

    private final TransferRepository transferRepository;

    public TransferEventHandler(TransferRepository transferRepository) {
        this.transferRepository = transferRepository;
    }

    @EventHandler
    public void on(TransferCreatedEvent event) {
        log.info("QUERY SIDE: TransferCreatedEvent received for id={}", event.transferId());
        transferRepository.save(Transfer.builder()
                .id(event.transferId())
                .beneficiaryId(event.beneficiaryId())
                .ribCompteDebite(event.ribCompteDebite())
                .montant(event.montant())
                .description(event.description())
                .date(event.date())
                .type(event.type())
                .etat(event.etat())
                .statusReason("Virement enregistré en attente de traitement")
                .ownerUsername(event.ownerUsername())
                .build());
    }

    @EventHandler
    public void on(TransferStatusChangedEvent event) {
        log.info("QUERY SIDE: TransferStatusChangedEvent received for id={} -> {}", event.transferId(), event.status());
        Transfer transfer = transferRepository.findById(event.transferId())
                .orElseThrow(() -> new IllegalStateException("Virement introuvable en lecture : " + event.transferId()));
        transfer.setEtat(event.status());
        transfer.setStatusReason(event.reason());
        transferRepository.save(transfer);
    }
}
