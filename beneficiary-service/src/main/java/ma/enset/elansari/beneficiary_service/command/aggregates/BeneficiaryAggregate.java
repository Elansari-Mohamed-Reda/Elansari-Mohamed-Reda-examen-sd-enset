package ma.enset.elansari.beneficiary_service.command.aggregates;

import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import ma.enset.elansari.beneficiary_service.command.commands.CreateBeneficiaryCommand;
import ma.enset.elansari.beneficiary_service.command.commands.DeleteBeneficiaryCommand;
import ma.enset.elansari.beneficiary_service.command.commands.UpdateBeneficiaryCommand;
import ma.enset.elansari.common_api.enums.TypePersonne;
import ma.enset.elansari.common_api.events.BeneficiaryCreatedEvent;
import ma.enset.elansari.common_api.events.BeneficiaryDeletedEvent;
import ma.enset.elansari.common_api.events.BeneficiaryUpdatedEvent;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

@Aggregate
@Slf4j
public class BeneficiaryAggregate {

    private static final Pattern RIB_PATTERN = Pattern.compile("^\\d{24}$");
    private static final Pattern ALPHA_PATTERN = Pattern.compile(".*[\\p{L}].*");

    @AggregateIdentifier
    private String beneficiaryId;
    private String nom;
    private String prenom;
    private String rib;
    private TypePersonne typePersonne;
    private String ownerUsername;
    private boolean deleted;

    protected BeneficiaryAggregate() {
    }

    @CommandHandler
    public BeneficiaryAggregate(CreateBeneficiaryCommand command) {
        log.info("CreateBeneficiaryCommand received for id={}", command.id());
        if (command.ownerUsername() == null || command.ownerUsername().isBlank()) {
            throw new IllegalArgumentException("Le propriétaire du bénéficiaire est obligatoire");
        }
        String normalizedRib = validateAndNormalize(
                command.nom(), command.prenom(), command.rib(), command.typePersonne());

        AggregateLifecycle.apply(new BeneficiaryCreatedEvent(
                command.id(),
                command.nom().trim(),
                command.prenom().trim(),
                normalizedRib,
                command.typePersonne(),
                command.ownerUsername().trim()));
    }

    @EventSourcingHandler
    public void on(BeneficiaryCreatedEvent event) {
        this.beneficiaryId = event.beneficiaryId();
        this.nom = event.nom();
        this.prenom = event.prenom();
        this.rib = event.rib();
        this.typePersonne = event.typePersonne();
        this.ownerUsername = event.ownerUsername();
        this.deleted = false;
    }

    @CommandHandler
    public void handle(UpdateBeneficiaryCommand command) {
        log.info("UpdateBeneficiaryCommand received for id={}", command.id());
        ensureActiveAndAuthorized(command.requesterUsername(), command.isAdmin());
        String normalizedRib = validateAndNormalize(
                command.nom(), command.prenom(), command.rib(), command.typePersonne());

        AggregateLifecycle.apply(new BeneficiaryUpdatedEvent(
                command.id(),
                command.nom().trim(),
                command.prenom().trim(),
                normalizedRib,
                command.typePersonne(),
                this.ownerUsername));
    }

    @EventSourcingHandler
    public void on(BeneficiaryUpdatedEvent event) {
        this.nom = event.nom();
        this.prenom = event.prenom();
        this.rib = event.rib();
        this.typePersonne = event.typePersonne();
    }

    @CommandHandler
    public void handle(DeleteBeneficiaryCommand command) {
        log.info("DeleteBeneficiaryCommand received for id={}", command.id());
        ensureActiveAndAuthorized(command.requesterUsername(), command.isAdmin());
        AggregateLifecycle.apply(new BeneficiaryDeletedEvent(command.id(), this.ownerUsername));
    }

    @EventSourcingHandler
    public void on(BeneficiaryDeletedEvent event) {
        this.deleted = true;
    }

    private void ensureActiveAndAuthorized(String requesterUsername, boolean isAdmin) {
        if (this.deleted) {
            throw new IllegalStateException("Ce bénéficiaire a déjà été supprimé");
        }
        if (!isAdmin && (requesterUsername == null || !requesterUsername.equals(this.ownerUsername))) {
            throw new SecurityException("Accès refusé : ce bénéficiaire appartient à un autre client");
        }
    }

    private String validateAndNormalize(String nom, String prenom, String rib, TypePersonne typePersonne) {
        if (nom == null || nom.isBlank()) {
            throw new IllegalArgumentException("Le nom du bénéficiaire est obligatoire");
        }
        if (prenom == null || prenom.isBlank()) {
            throw new IllegalArgumentException("Le prénom (ou représentant légal) du bénéficiaire est obligatoire");
        }
        if (typePersonne == null) {
            throw new IllegalArgumentException("Le type de personne (PHYSIQUE ou MORALE) est obligatoire");
        }
        validateTypePersonneCoherence(nom.trim(), prenom.trim(), typePersonne);

        if (rib == null || rib.isBlank()) {
            throw new IllegalArgumentException("Le RIB est obligatoire");
        }
        String normalizedRib = rib.replaceAll("[\\s-]+", "");
        if (!RIB_PATTERN.matcher(normalizedRib).matches()) {
            throw new IllegalArgumentException("Le RIB doit contenir exactement 24 chiffres");
        }
        if (!simulateExternalRibVerification(normalizedRib)) {
            throw new IllegalArgumentException(
                    "RIB rejeté par le service externe de vérification bancaire (simulation POC)");
        }
        return normalizedRib;
    }

    private void validateTypePersonneCoherence(String nom, String prenom, TypePersonne typePersonne) {
        if (nom.length() < 2 || !ALPHA_PATTERN.matcher(nom).matches()) {
            throw new IllegalArgumentException("Le nom doit contenir au moins 2 caractères alphabétiques");
        }
        if (typePersonne == TypePersonne.PHYSIQUE) {
            if (prenom.length() < 2 || !ALPHA_PATTERN.matcher(prenom).matches()) {
                throw new IllegalArgumentException(
                        "Pour une personne PHYSIQUE, le prénom doit contenir au moins 2 caractères alphabétiques");
            }
            String upperNom = nom.toUpperCase();
            if (upperNom.contains("SARL") || upperNom.contains("SA ") || upperNom.endsWith(" SA")) {
                throw new IllegalArgumentException(
                        "Incohérence : une société (SARL/SA) doit avoir le typePersonne MORALE");
            }
        } else if (typePersonne == TypePersonne.MORALE) {
            if (prenom.length() < 2) {
                throw new IllegalArgumentException(
                        "Pour une personne MORALE, le nom du représentant ou sigle doit contenir au moins 2 caractères");
            }
        }
    }

    /**
     * SIMULATION POC uniquement : simule la réponse d'un service REST bancaire externe
     * chargé de vérifier la validité d'un RIB avant l'enregistrement d'un bénéficiaire.
     * Ne constitue pas une validation interbancaire réelle.
     */
    private boolean simulateExternalRibVerification(String normalizedRib) {
        if (normalizedRib.startsWith("000000")) {
            return false;
        }
        boolean allSameDigit = normalizedRib.chars().distinct().count() == 1;
        if (allSameDigit) {
            return false;
        }
        // Simulation POC : un préfixe bancaire marocain réaliste ne commence pas par 999
        return !normalizedRib.startsWith("999");
    }
}
