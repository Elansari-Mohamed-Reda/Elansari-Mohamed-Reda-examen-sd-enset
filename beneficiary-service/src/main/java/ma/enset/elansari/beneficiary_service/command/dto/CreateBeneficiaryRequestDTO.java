package ma.enset.elansari.beneficiary_service.command.dto;

import ma.enset.elansari.common_api.enums.TypePersonne;

public record CreateBeneficiaryRequestDTO(
        String nom,
        String prenom,
        String rib,
        TypePersonne typePersonne
) {
}
