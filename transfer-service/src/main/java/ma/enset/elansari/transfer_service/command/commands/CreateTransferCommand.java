package ma.enset.elansari.transfer_service.command.commands;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import ma.enset.elansari.common_api.enums.TransferType;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record CreateTransferCommand(
        @TargetAggregateIdentifier String id,
        String beneficiaryId,
        boolean beneficiaryVerified,
        String ribCompteDebite,
        BigDecimal montant,
        String description,
        LocalDateTime date,
        TransferType type,
        String ownerUsername
) {
}
