package ma.enset.elansari.common_api.events;

import ma.enset.elansari.common_api.enums.TypePersonne;

public record BeneficiaryCreatedEvent(
        String beneficiaryId,
        String nom,
        String prenom,
        String rib,
        TypePersonne typePersonne,
        String ownerUsername
) {
}
