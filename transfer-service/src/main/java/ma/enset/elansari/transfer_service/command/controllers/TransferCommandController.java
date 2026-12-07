package ma.enset.elansari.transfer_service.command.controllers;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import ma.enset.elansari.common_api.dtos.BeneficiaryDTO;
import ma.enset.elansari.common_api.enums.TransferStatus;
import ma.enset.elansari.common_api.enums.TransferType;
import ma.enset.elansari.common_api.events.TransferCreatedEvent;
import ma.enset.elansari.common_api.queries.GetBeneficiaryByIdQuery;
import ma.enset.elansari.transfer_service.command.commands.ChangeTransferStatusCommand;
import ma.enset.elansari.transfer_service.command.commands.CreateTransferCommand;
import ma.enset.elansari.transfer_service.command.dto.ChangeTransferStatusRequestDTO;
import ma.enset.elansari.transfer_service.command.dto.CreateTransferRequestDTO;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/commands/transfers")
@PreAuthorize("hasAnyAuthority('CLIENT','ADMIN')")
public class TransferCommandController {

    private final CommandGateway commandGateway;
    private final QueryGateway queryGateway;
    private final EventStore eventStore;

    public TransferCommandController(
            CommandGateway commandGateway,
            QueryGateway queryGateway,
            EventStore eventStore) {
        this.commandGateway = commandGateway;
        this.queryGateway = queryGateway;
        this.eventStore = eventStore;
    }

    @PostMapping("/create")
    public CompletableFuture<String> createTransfer(
            @RequestBody CreateTransferRequestDTO request,
            Authentication authentication) {
        if (request.beneficiaryId() == null || request.beneficiaryId().isBlank()) {
            throw new IllegalArgumentException("L'identifiant du bénéficiaire est obligatoire");
        }
        BeneficiaryDTO beneficiary = queryGateway.query(
                new GetBeneficiaryByIdQuery(request.beneficiaryId()),
                ResponseTypes.instanceOf(BeneficiaryDTO.class)).join();

        boolean admin = isAdmin(authentication);
        if (beneficiary == null) {
            throw new IllegalArgumentException("Bénéficiaire introuvable : " + request.beneficiaryId());
        }
        if (!admin && !authentication.getName().equals(beneficiary.ownerUsername())) {
            throw new SecurityException("Accès refusé : ce bénéficiaire appartient à un autre client");
        }

        String transferId = UUID.randomUUID().toString();
        String username = authentication.getName();

        return commandGateway.<String>send(new CreateTransferCommand(
                        transferId,
                        request.beneficiaryId(),
                        true,
                        request.ribCompteDebite(),
                        request.montant(),
                        request.description(),
                        LocalDateTime.now(),
                        request.type(),
                        username))
                .thenCompose(id -> {
                    if (request.type() == TransferType.INSTANTANE) {
                        return commandGateway.send(new ChangeTransferStatusCommand(
                                        transferId,
                                        TransferStatus.EXECUTED,
                                        "Exécution instantanée automatique",
                                        username,
                                        true))
                                .thenApply(ignored -> transferId);
                    }
                    return CompletableFuture.completedFuture(transferId);
                });
    }

    @PutMapping("/status")
    public CompletableFuture<String> changeStatus(
            @RequestBody ChangeTransferStatusRequestDTO request,
            Authentication authentication) {
        return commandGateway.send(new ChangeTransferStatusCommand(
                request.transferId(),
                request.newStatus(),
                request.reason(),
                authentication.getName(),
                isAdmin(authentication)));
    }

    @GetMapping("/events/{transferId}")
    public List<?> eventsByTransfer(@PathVariable String transferId, Authentication authentication) {
        var events = eventStore.readEvents(transferId).asStream().toList();
        if (!isAdmin(authentication) && !events.isEmpty()) {
            Object firstPayload = events.get(0).getPayload();
            if (firstPayload instanceof TransferCreatedEvent created
                    && !authentication.getName().equals(created.ownerUsername())) {
                throw new SecurityException("Accès refusé aux événements d'un autre client");
            }
        }
        return events;
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ADMIN".equals(a.getAuthority()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleValidation(IllegalArgumentException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
    }

    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<String> handleSecurity(SecurityException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<String> handleState(IllegalStateException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<String> handleOther(Exception e) {
        Throwable cause = e.getCause() != null ? e.getCause() : e;
        if (cause instanceof IllegalArgumentException) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(cause.getMessage());
        }
        if (cause instanceof SecurityException) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(cause.getMessage());
        }
        if (cause instanceof IllegalStateException) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(cause.getMessage());
        }
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(cause.getMessage());
    }
}
