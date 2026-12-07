package ma.enset.elansari.transfer_service.query.controllers;

import java.util.concurrent.CompletableFuture;
import ma.enset.elansari.common_api.dtos.TransferDTO;
import ma.enset.elansari.common_api.enums.TransferStatus;
import ma.enset.elansari.transfer_service.query.queries.GetAllTransfersQuery;
import ma.enset.elansari.transfer_service.query.queries.GetTransferByIdQuery;
import ma.enset.elansari.transfer_service.query.queries.GetTransfersByStatusQuery;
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
@RequestMapping("/query/transfers")
@PreAuthorize("hasAnyAuthority('CLIENT','ADMIN')")
public class TransferQueryController {

    private final QueryGateway queryGateway;

    public TransferQueryController(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @GetMapping("/all")
    public CompletableFuture<TransferDTO[]> allTransfers(
            @RequestParam(name = "status", required = false) TransferStatus status,
            Authentication authentication) {
        boolean admin = isAdmin(authentication);
        if (status != null) {
            return queryGateway.query(
                    new GetTransfersByStatusQuery(authentication.getName(), admin, status),
                    ResponseTypes.instanceOf(TransferDTO[].class));
        }
        return queryGateway.query(
                new GetAllTransfersQuery(authentication.getName(), admin),
                ResponseTypes.instanceOf(TransferDTO[].class));
    }

    @GetMapping("/{transferId}")
    public CompletableFuture<TransferDTO> transferById(
            @PathVariable String transferId,
            Authentication authentication) {
        return queryGateway.query(new GetTransferByIdQuery(transferId), ResponseTypes.instanceOf(TransferDTO.class))
                .thenApply(dto -> {
                    if (!isAdmin(authentication) && !authentication.getName().equals(dto.ownerUsername())) {
                        throw new SecurityException("Accès refusé : ce virement appartient à un autre client");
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
