package ma.enset.elansari.beneficiary_service.query.controllers;

import java.util.concurrent.CompletableFuture;
import ma.enset.elansari.beneficiary_service.query.queries.GetAllBeneficiariesQuery;
import ma.enset.elansari.beneficiary_service.query.queries.SearchBeneficiariesQuery;
import ma.enset.elansari.common_api.dtos.BeneficiaryDTO;
import ma.enset.elansari.common_api.queries.GetBeneficiaryByIdQuery;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/query/beneficiaries")
@PreAuthorize("hasAnyAuthority('CLIENT','ADMIN')")
public class BeneficiaryQueryController {

    private final QueryGateway queryGateway;

    public BeneficiaryQueryController(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @GetMapping("/all")
    public CompletableFuture<BeneficiaryDTO[]> allBeneficiaries(Authentication authentication) {
        return queryGateway.query(
                new GetAllBeneficiariesQuery(authentication.getName(), isAdmin(authentication)),
                ResponseTypes.instanceOf(BeneficiaryDTO[].class));
    }

    @GetMapping("/search")
    public CompletableFuture<BeneficiaryDTO[]> searchBeneficiaries(
            @RequestParam(name = "q", defaultValue = "") String q,
            Authentication authentication) {
        return queryGateway.query(
                new SearchBeneficiariesQuery(authentication.getName(), isAdmin(authentication), q),
                ResponseTypes.instanceOf(BeneficiaryDTO[].class));
    }

    @GetMapping("/{beneficiaryId}")
    public CompletableFuture<BeneficiaryDTO> beneficiaryById(
            @PathVariable String beneficiaryId,
            Authentication authentication) {
        return queryGateway.query(new GetBeneficiaryByIdQuery(beneficiaryId), ResponseTypes.instanceOf(BeneficiaryDTO.class))
                .thenApply(dto -> {
                    if (!isAdmin(authentication) && !authentication.getName().equals(dto.ownerUsername())) {
                        throw new SecurityException("Accès refusé : ce bénéficiaire appartient à un autre client");
                    }
                    return dto;
                });
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ADMIN".equals(a.getAuthority()));
    }

    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<String> handleSecurity(SecurityException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<String> handleException(Exception e) {
        Throwable cause = e.getCause() != null ? e.getCause() : e;
        if (cause instanceof SecurityException) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(cause.getMessage());
        }
        if (cause instanceof IllegalArgumentException) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(cause.getMessage());
        }
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(cause.getMessage());
    }
}
