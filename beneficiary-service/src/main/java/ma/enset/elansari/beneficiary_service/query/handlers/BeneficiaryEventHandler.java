package ma.enset.elansari.beneficiary_service.query.handlers;

import lombok.extern.slf4j.Slf4j;
import ma.enset.elansari.beneficiary_service.query.entities.Beneficiary;
import ma.enset.elansari.beneficiary_service.query.repositories.BeneficiaryRepository;
import ma.enset.elansari.common_api.events.BeneficiaryCreatedEvent;
import ma.enset.elansari.common_api.events.BeneficiaryDeletedEvent;
import ma.enset.elansari.common_api.events.BeneficiaryUpdatedEvent;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class BeneficiaryEventHandler {

    private final BeneficiaryRepository beneficiaryRepository;

    public BeneficiaryEventHandler(BeneficiaryRepository beneficiaryRepository) {
        this.beneficiaryRepository = beneficiaryRepository;
    }

    @EventHandler
    public void on(BeneficiaryCreatedEvent event) {
        log.info("QUERY SIDE: BeneficiaryCreatedEvent received for id={}", event.beneficiaryId());
        beneficiaryRepository.save(Beneficiary.builder()
                .id(event.beneficiaryId())
                .nom(event.nom())
                .prenom(event.prenom())
                .rib(event.rib())
                .typePersonne(event.typePersonne())
                .ownerUsername(event.ownerUsername())
                .build());
    }

    @EventHandler
    public void on(BeneficiaryUpdatedEvent event) {
        log.info("QUERY SIDE: BeneficiaryUpdatedEvent received for id={}", event.beneficiaryId());
        Beneficiary beneficiary = beneficiaryRepository.findById(event.beneficiaryId())
                .orElseThrow(() -> new IllegalStateException("Bénéficiaire introuvable en lecture : " + event.beneficiaryId()));
        beneficiary.setNom(event.nom());
        beneficiary.setPrenom(event.prenom());
        beneficiary.setRib(event.rib());
        beneficiary.setTypePersonne(event.typePersonne());
        beneficiaryRepository.save(beneficiary);
    }

    @EventHandler
    public void on(BeneficiaryDeletedEvent event) {
        log.info("QUERY SIDE: BeneficiaryDeletedEvent received for id={}", event.beneficiaryId());
        beneficiaryRepository.deleteById(event.beneficiaryId());
    }
}
