package ma.enset.elansari.transfer_service.query.queries;

public record GetAllTransfersQuery(String requesterUsername, boolean isAdmin) {
}
