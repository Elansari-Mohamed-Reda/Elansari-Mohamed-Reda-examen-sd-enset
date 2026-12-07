package ma.enset.elansari.beneficiary_service.query.queries;

public record GetAllBeneficiariesQuery(String requesterUsername, boolean isAdmin) {
}
