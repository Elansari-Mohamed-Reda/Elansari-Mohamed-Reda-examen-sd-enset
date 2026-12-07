package ma.enset.elansari.beneficiary_service.command.controllers;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ma.enset.elansari.beneficiary_service.command.commands.CreateBeneficiaryCommand;
import ma.enset.elansari.beneficiary_service.command.commands.DeleteBeneficiaryCommand;
import ma.enset.elansari.beneficiary_service.command.commands.UpdateBeneficiaryCommand;
import ma.enset.elansari.beneficiary_service.command.dto.CreateBeneficiaryRequestDTO;
import ma.enset.elansari.beneficiary_service.command.dto.UpdateBeneficiaryRequestDTO;

@RestController
@RequestMapping("/commands/beneficiaries")
@PreAuthorize("hasAnyAuthority('CLIENT','ADMIN')")
public class BeneficiaryCommandController {

    private final CommandGateway commandGateway;
    private final EventStore eventStore;

    public BeneficiaryCommandController(CommandGateway commandGateway, EventStore eventStore) {
        this.commandGateway = commandGateway;
        this.eventStore = eventStore;
    }

    @PostMapping("/create")
    public CompletableFuture<String> createBeneficiary(
            @RequestBody CreateBeneficiaryRequestDTO request,
            Authentication authentication) {
        return commandGateway.send(new CreateBeneficiaryCommand(
                UUID.randomUUID().toString(),
                request.nom(),
                request.prenom(),
                request.rib(),
                request.typePersonne(),
                authentication.getName()));
    }

    @PutMapping("/update")
    public CompletableFuture<String> updateBeneficiary(
            @RequestBody UpdateBeneficiaryRequestDTO request,
            Authentication authentication) {
        return commandGateway.send(new UpdateBeneficiaryCommand(
                request.beneficiaryId(),
                request.nom(),
                request.prenom(),
                request.rib(),
                request.typePersonne(),
                authentication.getName(),
                isAdmin(authentication)));
    }

    @DeleteMapping("/{beneficiaryId}")
    public CompletableFuture<String> deleteBeneficiary(
            @PathVariable String beneficiaryId,
            Authentication authentication) {
        return commandGateway.send(new DeleteBeneficiaryCommand(
                beneficiaryId,
                authentication.getName(),
                isAdmin(authentication)));
    }

    @GetMapping("/events/{beneficiaryId}")
    public List<?> eventsByBeneficiary(@PathVariable String beneficiaryId, Authentication authentication) {
        var events = eventStore.readEvents(beneficiaryId).asStream().toList();
        if (!isAdmin(authentication) && !events.isEmpty()) {
            Object firstPayload = events.get(0).getPayload();
            if (firstPayload instanceof ma.enset.elansari.common_api.events.BeneficiaryCreatedEvent created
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
