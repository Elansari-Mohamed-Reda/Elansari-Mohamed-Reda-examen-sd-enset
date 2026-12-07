package ma.enset.elansari.common_api.events;

import java.time.LocalDateTime;
import ma.enset.elansari.common_api.enums.TransferStatus;

public record TransferStatusChangedEvent(
        String transferId,
        TransferStatus status,
        String reason,
        LocalDateTime updatedAt
) {
}
