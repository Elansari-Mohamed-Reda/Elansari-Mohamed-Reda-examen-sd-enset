package ma.enset.elansari.transfer_service.mcp;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import ma.enset.elansari.common_api.dtos.TransferDTO;
import ma.enset.elansari.common_api.enums.TransferStatus;
import ma.enset.elansari.transfer_service.query.queries.GetAllTransfersQuery;
import ma.enset.elansari.transfer_service.query.queries.GetTransferByIdQuery;
import ma.enset.elansari.transfer_service.query.queries.GetTransfersByStatusQuery;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class TransferMcpTools {

    private final QueryGateway queryGateway;

    public TransferMcpTools(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Tool(name = "listTransfers", description = "Liste les virements bancaires du client authentifié (lecture seule).")
    public List<TransferDTO> listTransfers() {
        Authentication auth = requireClientOrAdminAuthentication();
        TransferDTO[] result = queryGateway.query(
                new GetAllTransfersQuery(auth.getName(), isAdmin(auth)),
                ResponseTypes.instanceOf(TransferDTO[].class)).join();
        return result == null ? List.of() : Arrays.asList(result);
    }

    @Tool(name = "getTransferDetails", description = "Consulte les détails complets d'un virement par son identifiant (lecture seule).")
    public TransferDTO getTransferDetails(
            @ToolParam(description = "Identifiant unique du virement") String transferId) {
        Authentication auth = requireClientOrAdminAuthentication();
        TransferDTO dto = queryGateway.query(
                new GetTransferByIdQuery(transferId),
                ResponseTypes.instanceOf(TransferDTO.class)).join();
        if (!isAdmin(auth) && !auth.getName().equals(dto.ownerUsername())) {
            throw new SecurityException("Accès refusé : ce virement appartient à un autre client");
        }
        return dto;
    }

    @Tool(name = "getTransferStatus", description = "Vérifie l'état actuel (PENDING, EXECUTED, REJECTED, CANCELED) d'un virement (lecture seule).")
    public Map<String, Object> getTransferStatus(
            @ToolParam(description = "Identifiant unique du virement") String transferId) {
        TransferDTO dto = getTransferDetails(transferId);
        return Map.of(
                "transferId", dto.id(),
                "etat", dto.etat().name(),
                "type", dto.type().name(),
                "montant", dto.montant(),
                "reason", dto.statusReason() == null ? "" : dto.statusReason(),
                "date", dto.date().toString());
    }

    @Tool(name = "getTransferHistory", description = "Consulte l'historique des virements, avec filtre optionnel par état : PENDING, EXECUTED, REJECTED, CANCELED ou ALL (lecture seule).")
    public List<TransferDTO> getTransferHistory(
            @ToolParam(description = "Filtre d'état (PENDING, EXECUTED, REJECTED, CANCELED ou ALL)") String statusFilter) {
        Authentication auth = requireClientOrAdminAuthentication();
        TransferStatus status = null;
        if (statusFilter != null && !statusFilter.isBlank() && !"ALL".equalsIgnoreCase(statusFilter.trim())) {
            status = TransferStatus.valueOf(statusFilter.trim().toUpperCase());
        }
        TransferDTO[] result = queryGateway.query(
                new GetTransfersByStatusQuery(auth.getName(), isAdmin(auth), status),
                ResponseTypes.instanceOf(TransferDTO[].class)).join();
        return result == null ? List.of() : Arrays.asList(result);
    }

    private Authentication requireClientOrAdminAuthentication() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new SecurityException("Accès MCP refusé : utilisateur non authentifié");
        }
        boolean hasAllowedRole = auth.getAuthorities().stream()
                .anyMatch(a -> "CLIENT".equals(a.getAuthority()) || "ADMIN".equals(a.getAuthority()));
        if (!hasAllowedRole) {
            throw new SecurityException("Accès MCP refusé : rôle CLIENT ou ADMIN requis");
        }
        return auth;
    }

    private boolean isAdmin(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> "ADMIN".equals(a.getAuthority()));
    }
}
