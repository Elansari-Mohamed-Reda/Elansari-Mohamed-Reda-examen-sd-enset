package ma.enset.elansari.transfer_service.command.commands;

import ma.enset.elansari.common_api.enums.TransferStatus;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record ChangeTransferStatusCommand(
        @TargetAggregateIdentifier String id,
        TransferStatus newStatus,
        String reason,
        String requesterUsername,
        boolean isAdmin
) {
}
