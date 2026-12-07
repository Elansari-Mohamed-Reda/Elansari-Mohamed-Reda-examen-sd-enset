package ma.enset.elansari.common_api.events;

public record BeneficiaryDeletedEvent(
        String beneficiaryId,
        String ownerUsername
) {
}
