package ma.enset.elansari.beneficiary_service.command.commands;

import ma.enset.elansari.common_api.enums.TypePersonne;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record CreateBeneficiaryCommand(
        @TargetAggregateIdentifier String id,
        String nom,
        String prenom,
        String rib,
        TypePersonne typePersonne,
        String ownerUsername
) {
}
