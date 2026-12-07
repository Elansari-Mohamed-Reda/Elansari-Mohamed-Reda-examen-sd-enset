package ma.enset.elansari.transfer_service.query.queries;

import ma.enset.elansari.common_api.enums.TransferStatus;

public record GetTransfersByStatusQuery(String requesterUsername, boolean isAdmin, TransferStatus status) {
}
