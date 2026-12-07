package ma.enset.elansari.beneficiary_service.query.queries;

public record SearchBeneficiariesQuery(String requesterUsername, boolean isAdmin, String term) {
}
