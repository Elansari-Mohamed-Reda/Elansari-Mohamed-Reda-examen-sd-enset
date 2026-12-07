package ma.enset.elansari.common_api.dtos;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import ma.enset.elansari.common_api.enums.TransferStatus;
import ma.enset.elansari.common_api.enums.TransferType;

public record TransferDTO(
        String id,
        String beneficiaryId,
        String ribCompteDebite,
        BigDecimal montant,
        String description,
        LocalDateTime date,
        TransferType type,
        TransferStatus etat,
        String statusReason,
        String ownerUsername
) {
}
