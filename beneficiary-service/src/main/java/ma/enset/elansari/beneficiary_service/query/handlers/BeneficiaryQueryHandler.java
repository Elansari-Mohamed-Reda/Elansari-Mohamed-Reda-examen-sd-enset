package ma.enset.elansari.beneficiary_service.query.handlers;

import java.util.List;
import ma.enset.elansari.beneficiary_service.query.entities.Beneficiary;
import ma.enset.elansari.beneficiary_service.query.queries.GetAllBeneficiariesQuery;
import ma.enset.elansari.beneficiary_service.query.queries.SearchBeneficiariesQuery;
import ma.enset.elansari.beneficiary_service.query.repositories.BeneficiaryRepository;
import ma.enset.elansari.common_api.dtos.BeneficiaryDTO;
import ma.enset.elansari.common_api.queries.GetBeneficiaryByIdQuery;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

@Component
public class BeneficiaryQueryHandler {

    private final BeneficiaryRepository beneficiaryRepository;

    public BeneficiaryQueryHandler(BeneficiaryRepository beneficiaryRepository) {
        this.beneficiaryRepository = beneficiaryRepository;
    }

    @QueryHandler
    public BeneficiaryDTO[] on(GetAllBeneficiariesQuery query) {
        List<Beneficiary> results = query.isAdmin()
                ? beneficiaryRepository.findAll()
                : beneficiaryRepository.findByOwnerUsernameOrderByNomAsc(query.requesterUsername());
        return results.stream().map(this::toDto).toArray(BeneficiaryDTO[]::new);
    }

    @QueryHandler
    public BeneficiaryDTO[] on(SearchBeneficiariesQuery query) {
        String term = query.term() == null ? "" : query.term().trim();
        List<Beneficiary> results = query.isAdmin()
                ? beneficiaryRepository.searchAll(term)
                : beneficiaryRepository.searchByOwner(query.requesterUsername(), term);
        return results.stream().map(this::toDto).toArray(BeneficiaryDTO[]::new);
    }

    @QueryHandler
    public BeneficiaryDTO on(GetBeneficiaryByIdQuery query) {
        Beneficiary beneficiary = beneficiaryRepository.findById(query.beneficiaryId())
                .orElseThrow(() -> new IllegalArgumentException("Bénéficiaire introuvable : " + query.beneficiaryId()));
        return toDto(beneficiary);
    }

    private BeneficiaryDTO toDto(Beneficiary b) {
        return new BeneficiaryDTO(b.getId(), b.getNom(), b.getPrenom(), b.getRib(), b.getTypePersonne(), b.getOwnerUsername());
    }
}
