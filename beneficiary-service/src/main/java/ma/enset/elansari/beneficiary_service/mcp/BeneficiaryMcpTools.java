package ma.enset.elansari.beneficiary_service.mcp;

import java.util.Arrays;
import java.util.List;
import ma.enset.elansari.beneficiary_service.query.queries.GetAllBeneficiariesQuery;
import ma.enset.elansari.beneficiary_service.query.queries.SearchBeneficiariesQuery;
import ma.enset.elansari.common_api.dtos.BeneficiaryDTO;
import ma.enset.elansari.common_api.queries.GetBeneficiaryByIdQuery;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class BeneficiaryMcpTools {

    private final QueryGateway queryGateway;

    public BeneficiaryMcpTools(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Tool(name = "listBeneficiaries", description = "Liste tous les bénéficiaires bancaires accessibles au client authentifié (lecture seule).")
    public List<BeneficiaryDTO> listBeneficiaries() {
        Authentication auth = requireClientOrAdminAuthentication();
        BeneficiaryDTO[] result = queryGateway.query(
                new GetAllBeneficiariesQuery(auth.getName(), isAdmin(auth)),
                ResponseTypes.instanceOf(BeneficiaryDTO[].class)).join();
        return result == null ? List.of() : Arrays.asList(result);
    }

    @Tool(name = "searchBeneficiaries", description = "Recherche des bénéficiaires par nom, prénom ou RIB pour le client authentifié (lecture seule).")
    public List<BeneficiaryDTO> searchBeneficiaries(
            @ToolParam(description = "Terme de recherche (nom, prénom ou extrait de RIB)") String query) {
        Authentication auth = requireClientOrAdminAuthentication();
        BeneficiaryDTO[] result = queryGateway.query(
                new SearchBeneficiariesQuery(auth.getName(), isAdmin(auth), query == null ? "" : query),
                ResponseTypes.instanceOf(BeneficiaryDTO[].class)).join();
        return result == null ? List.of() : Arrays.asList(result);
    }

    @Tool(name = "getBeneficiaryDetails", description = "Consulte les détails d'un bénéficiaire bancaire par son identifiant (lecture seule).")
    public BeneficiaryDTO getBeneficiaryDetails(
            @ToolParam(description = "Identifiant unique du bénéficiaire") String beneficiaryId) {
        Authentication auth = requireClientOrAdminAuthentication();
        BeneficiaryDTO dto = queryGateway.query(
                new GetBeneficiaryByIdQuery(beneficiaryId),
                ResponseTypes.instanceOf(BeneficiaryDTO.class)).join();
        if (!isAdmin(auth) && !auth.getName().equals(dto.ownerUsername())) {
            throw new SecurityException("Accès refusé : ce bénéficiaire appartient à un autre client");
        }
        return dto;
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
