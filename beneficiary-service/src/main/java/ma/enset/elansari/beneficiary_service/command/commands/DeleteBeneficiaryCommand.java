package ma.enset.elansari.beneficiary_service.command.commands;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record DeleteBeneficiaryCommand(
        @TargetAggregateIdentifier String id,
        String requesterUsername,
        boolean isAdmin
) {
}
