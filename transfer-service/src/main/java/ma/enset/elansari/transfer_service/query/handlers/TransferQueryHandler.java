package ma.enset.elansari.transfer_service.query.handlers;

import java.util.List;
import ma.enset.elansari.common_api.dtos.TransferDTO;
import ma.enset.elansari.transfer_service.query.entities.Transfer;
import ma.enset.elansari.transfer_service.query.queries.GetAllTransfersQuery;
import ma.enset.elansari.transfer_service.query.queries.GetTransferByIdQuery;
import ma.enset.elansari.transfer_service.query.queries.GetTransfersByStatusQuery;
import ma.enset.elansari.transfer_service.query.repositories.TransferRepository;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

@Component
public class TransferQueryHandler {

    private final TransferRepository transferRepository;

    public TransferQueryHandler(TransferRepository transferRepository) {
        this.transferRepository = transferRepository;
    }

    @QueryHandler
    public TransferDTO[] on(GetAllTransfersQuery query) {
        List<Transfer> list = query.isAdmin()
                ? transferRepository.findAllByOrderByDateDesc()
                : transferRepository.findByOwnerUsernameOrderByDateDesc(query.requesterUsername());
        return list.stream().map(this::toDto).toArray(TransferDTO[]::new);
    }

    @QueryHandler
    public TransferDTO[] on(GetTransfersByStatusQuery query) {
        if (query.status() == null) {
            return on(new GetAllTransfersQuery(query.requesterUsername(), query.isAdmin()));
        }
        List<Transfer> list = query.isAdmin()
                ? transferRepository.findByEtatOrderByDateDesc(query.status())
                : transferRepository.findByOwnerUsernameAndEtatOrderByDateDesc(query.requesterUsername(), query.status());
        return list.stream().map(this::toDto).toArray(TransferDTO[]::new);
    }

    @QueryHandler
    public TransferDTO on(GetTransferByIdQuery query) {
        Transfer transfer = transferRepository.findById(query.transferId())
                .orElseThrow(() -> new IllegalArgumentException("Virement introuvable : " + query.transferId()));
        return toDto(transfer);
    }

    private TransferDTO toDto(Transfer t) {
        return new TransferDTO(
                t.getId(),
                t.getBeneficiaryId(),
                t.getRibCompteDebite(),
                t.getMontant(),
                t.getDescription(),
                t.getDate(),
                t.getType(),
                t.getEtat(),
                t.getStatusReason(),
                t.getOwnerUsername());
    }
}
