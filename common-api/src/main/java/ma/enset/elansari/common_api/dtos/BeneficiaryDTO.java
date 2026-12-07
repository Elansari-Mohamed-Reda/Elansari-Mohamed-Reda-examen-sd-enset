package ma.enset.elansari.common_api.dtos;

import ma.enset.elansari.common_api.enums.TypePersonne;

public record BeneficiaryDTO(
        String id,
        String nom,
        String prenom,
        String rib,
        TypePersonne typePersonne,
        String ownerUsername
) {
}
