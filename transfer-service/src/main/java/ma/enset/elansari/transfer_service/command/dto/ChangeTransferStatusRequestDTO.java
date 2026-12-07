package ma.enset.elansari.transfer_service.command.dto;

import ma.enset.elansari.common_api.enums.TransferStatus;

public record ChangeTransferStatusRequestDTO(
        String transferId,
        TransferStatus newStatus,
        String reason
) {
}
