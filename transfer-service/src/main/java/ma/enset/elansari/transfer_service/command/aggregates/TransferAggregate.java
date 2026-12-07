package ma.enset.elansari.transfer_service.command.aggregates;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import ma.enset.elansari.common_api.enums.TransferStatus;
import ma.enset.elansari.common_api.enums.TransferType;
import ma.enset.elansari.common_api.events.TransferCreatedEvent;
import ma.enset.elansari.common_api.events.TransferStatusChangedEvent;
import ma.enset.elansari.transfer_service.command.commands.ChangeTransferStatusCommand;
import ma.enset.elansari.transfer_service.command.commands.CreateTransferCommand;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

@Aggregate
@Slf4j
public class TransferAggregate {

    public static final BigDecimal MINIMUM_AMOUNT_EXCLUSIVE = new BigDecimal("100");
    private static final Pattern RIB_PATTERN = Pattern.compile("^\\d{24}$");

    private static final Map<TransferStatus, Set<TransferStatus>> ALLOWED_TRANSITIONS = Map.of(
            TransferStatus.PENDING, Set.of(TransferStatus.EXECUTED, TransferStatus.REJECTED, TransferStatus.CANCELED),
            TransferStatus.EXECUTED, Set.of(),
            TransferStatus.REJECTED, Set.of(),
            TransferStatus.CANCELED, Set.of());

    @AggregateIdentifier
    private String transferId;
    private String beneficiaryId;
    private String ribCompteDebite;
    private BigDecimal montant;
    private TransferType type;
    private TransferStatus etat;
    private String ownerUsername;

    protected TransferAggregate() {
    }

    @CommandHandler
    public TransferAggregate(CreateTransferCommand command) {
        log.info("CreateTransferCommand received for id={}", command.id());
        if (!command.beneficiaryVerified() || command.beneficiaryId() == null || command.beneficiaryId().isBlank()) {
            throw new IllegalArgumentException("Le bénéficiaire spécifié est inexistant ou non vérifié");
        }
        if (command.ownerUsername() == null || command.ownerUsername().isBlank()) {
            throw new IllegalArgumentException("Le propriétaire du virement est obligatoire");
        }
        if (command.type() == null) {
            throw new IllegalArgumentException("Le type de virement (NORMAL ou INSTANTANE) est obligatoire");
        }
        if (command.description() == null || command.description().isBlank()) {
            throw new IllegalArgumentException("La description du virement est obligatoire");
        }
        if (command.ribCompteDebite() == null || command.ribCompteDebite().isBlank()) {
            throw new IllegalArgumentException("Le RIB du compte débité est obligatoire");
        }
        String normalizedSourceRib = command.ribCompteDebite().replaceAll("[\\s-]+", "");
        if (!RIB_PATTERN.matcher(normalizedSourceRib).matches()) {
            throw new IllegalArgumentException("Le RIB du compte débité doit contenir exactement 24 chiffres");
        }
        if (command.montant() == null || command.montant().compareTo(MINIMUM_AMOUNT_EXCLUSIVE) <= 0) {
            throw new IllegalArgumentException("Le montant du virement doit être strictement supérieur à 100 DH");
        }
        if (!simulateSourceBalanceCheck(normalizedSourceRib, command.montant())) {
            throw new IllegalStateException(
                    "Solde insuffisant sur le compte débité " + normalizedSourceRib + " (simulation POC)");
        }

        LocalDateTime date = command.date() != null ? command.date() : LocalDateTime.now();
        AggregateLifecycle.apply(new TransferCreatedEvent(
                command.id(),
                command.beneficiaryId(),
                normalizedSourceRib,
                command.montant(),
                command.description().trim(),
                date,
                command.type(),
                TransferStatus.PENDING,
                command.ownerUsername().trim()));
    }

    @EventSourcingHandler
    public void on(TransferCreatedEvent event) {
        this.transferId = event.transferId();
        this.beneficiaryId = event.beneficiaryId();
        this.ribCompteDebite = event.ribCompteDebite();
        this.montant = event.montant();
        this.type = event.type();
        this.etat = event.etat();
        this.ownerUsername = event.ownerUsername();
    }

    @CommandHandler
    public void handle(ChangeTransferStatusCommand command) {
        log.info("ChangeTransferStatusCommand received for id={} -> {}", command.id(), command.newStatus());
        if (command.newStatus() == null) {
            throw new IllegalArgumentException("Le nouveau statut est obligatoire");
        }
        if (!command.isAdmin()) {
            if (command.requesterUsername() == null || !command.requesterUsername().equals(this.ownerUsername)) {
                throw new SecurityException("Accès refusé : ce virement appartient à un autre client");
            }
            if (command.newStatus() != TransferStatus.CANCELED) {
                throw new SecurityException("Seul un administrateur peut exécuter ou rejeter un virement");
            }
        }
        Set<TransferStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(this.etat, Set.of());
        if (!allowed.contains(command.newStatus())) {
            throw new IllegalStateException(
                    "Transition de statut interdite de " + this.etat + " vers " + command.newStatus());
        }
        String reason = (command.reason() == null || command.reason().isBlank())
                ? defaultReason(command.newStatus())
                : command.reason().trim();

        AggregateLifecycle.apply(new TransferStatusChangedEvent(
                command.id(), command.newStatus(), reason, LocalDateTime.now()));
    }

    @EventSourcingHandler
    public void on(TransferStatusChangedEvent event) {
        this.etat = event.status();
    }

    /**
     * SIMULATION POC uniquement : simule la vérification du solde d'un compte bancaire source.
     * Aucun débit bancaire réel n'est effectué.
     * Convention POC pour les tests :
     * - RIB se terminant par "0000" -> solde simulé = 500.00 DH
     * - RIB se terminant par "0001" -> solde simulé = 10000.00 DH
     * - Autre RIB valide (24 chiffres) -> solde simulé = 50000.00 DH
     */
    private boolean simulateSourceBalanceCheck(String normalizedSourceRib, BigDecimal montant) {
        BigDecimal simulatedBalance;
        if (normalizedSourceRib.endsWith("0000")) {
            simulatedBalance = new BigDecimal("500.00");
        } else if (normalizedSourceRib.endsWith("0001")) {
            simulatedBalance = new BigDecimal("10000.00");
        } else {
            simulatedBalance = new BigDecimal("50000.00");
        }
        return simulatedBalance.compareTo(montant) >= 0;
    }

    private String defaultReason(TransferStatus status) {
        return switch (status) {
            case EXECUTED -> "Virement exécuté";
            case REJECTED -> "Virement rejeté";
            case CANCELED -> "Virement annulé par le client";
            case PENDING -> "En attente de traitement";
        };
    }
}
