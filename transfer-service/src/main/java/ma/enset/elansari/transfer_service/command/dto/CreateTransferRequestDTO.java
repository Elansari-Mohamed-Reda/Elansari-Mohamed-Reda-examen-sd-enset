package ma.enset.elansari.transfer_service.command.dto;

import java.math.BigDecimal;
import ma.enset.elansari.common_api.enums.TransferType;

public record CreateTransferRequestDTO(
        String beneficiaryId,
        String ribCompteDebite,
        BigDecimal montant,
        String description,
        TransferType type
) {
}
