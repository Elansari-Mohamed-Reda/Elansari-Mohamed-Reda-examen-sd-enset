# Architecture Technique, Diagrammes UML & Sécurité

Projet d'examen — **Systèmes Distribués Agentiques (GLSID — ENSET Mohammedia)**  
Étudiant : **Mohamed Reda ELANSARI** | Encadrant : **Pr. Mohamed YOUSSFI**

---

## 1. Périmètre et justifications techniques

L'architecture se limite strictement aux composants nécessaires à l'application bancaire distribuée :

- **Services métier** :
  - `beneficiary-service` (`8081`) : gestion CQRS / Event Sourcing des bénéficiaires et exposition d'outils MCP en lecture seule.
  - `transfer-service` (`8082`) : gestion CQRS / Event Sourcing des virements, machine à états et exposition d'outils MCP en lecture seule.
  - `chatbot-service` (`8083`) : assistant conversationnel Spring AI connecté aux serveurs MCP métier via SSE.
- **Services techniques** :
  - `discovery-service` (`8761`) : registre Eureka.
  - `config-service` (`9999`) : serveur de configuration centralisée lisant `config-repo/` (`application.properties`, `application-dev.properties`, `application-prod.properties`, et la configuration par service).
  - `gateway-service` (`8888`) : Spring Cloud Gateway réactif (WebFlux) avec routage `lb://` et CORS.
- **Justification des éléments complémentaires retenus** :
  - `common-api` : module Maven de contrats partagés uniquement (DTOs, enums `TypePersonne`, `TransferType`, `TransferStatus`, événements Axon et requête `GetBeneficiaryByIdQuery`). Aucune entité JPA ni aucun repository n'est partagé entre services.
  - `keycloak` (`8080`) : serveur d'identité OAuth2 / OpenID Connect retenu pour fournir une authentification JWT standardisée (`CLIENT`, `ADMIN`), l'isolation des données par client (`ownerUsername`), le flux PKCE S256 côté Angular et la propagation du JWT vers les serveurs MCP.
- **Infrastructure de données** :
  - `axonserver` (`8024` HTTP / `8124` gRPC) : Event Store, bus de commandes, bus d'événements et bus de requêtes interservices.
  - `postgres` (`5432`) : bases logiques séparées `beneficiary_db` et `transfer_db` (aucun accès croisé entre bases).

---

## 2. Diagrammes UML & Architecture (Mermaid)

### 2.1 Diagramme d'architecture technique

```mermaid
flowchart TB
    User["Client / Admin (Navigateur)"]
    FE["banking-frontend (Angular 21 + Nginx :4200)"]
    KC["Keycloak OIDC (:8080 - banking-realm)"]
    GW["gateway-service (Spring Cloud Gateway WebFlux :8888)"]
    EUREKA["discovery-service (Eureka Server :8761)"]
    CFG["config-service (Spring Cloud Config :9999)"]
    BEN["beneficiary-service (CQRS/ES + MCP Server :8081)"]
    TRF["transfer-service (CQRS/ES + MCP Server :8082)"]
    BOT["chatbot-service (Spring AI + MCP Client :8083)"]
    AXON["Axon Server (:8024 / :8124)"]
    PG_B[("PostgreSQL beneficiary_db")]
    PG_T[("PostgreSQL transfer_db")]
    LLM["OpenAI API (ou mode DEMO_LOCAL)"]

    User -->|"HTTP :4200"| FE
    FE <-->|"OAuth2/OIDC + PKCE S256"| KC
    FE -->|"REST + Bearer JWT (/api/**)"| GW

    GW -->|"lb://beneficiary-service"| BEN
    GW -->|"lb://transfer-service"| TRF
    GW -->|"lb://chatbot-service"| BOT

    BEN <-->|"MCP SSE (/sse, /mcp/message) + JWT"| BOT
    TRF <-->|"MCP SSE (/sse, /mcp/message) + JWT"| BOT
    BOT <-->|"HTTPS (si OPENAI_API_KEY définie)"| LLM

    BEN <-->|"Commands / Events / Queries"| AXON
    TRF <-->|"Commands / Events / Queries"| AXON

    BEN --> PG_B
    TRF --> PG_T

    GW -.->|"Discovery"| EUREKA
    BEN -.->|"Register"| EUREKA
    TRF -.->|"Register"| EUREKA
    BOT -.->|"Register"| EUREKA

    GW -.->|"Config"| CFG
    BEN -.->|"Config"| CFG
    TRF -.->|"Config"| CFG
    BOT -.->|"Config"| CFG
```

### 2.2 Diagramme de classes global

```mermaid
classDiagram
    class TypePersonne {
        <<enumeration>>
        PHYSIQUE
        MORALE
    }

    class TransferType {
        <<enumeration>>
        NORMAL
        INSTANTANE
    }

    class TransferStatus {
        <<enumeration>>
        PENDING
        EXECUTED
        REJECTED
        CANCELED
    }

    class BeneficiaryAggregate {
        -String beneficiaryId
        -String nom
        -String prenom
        -String rib
        -TypePersonne typePersonne
        -String ownerUsername
        -boolean deleted
        +BeneficiaryAggregate(CreateBeneficiaryCommand)
        +handle(UpdateBeneficiaryCommand)
        +handle(DeleteBeneficiaryCommand)
        -validateAndNormalize(...) String
        -simulateExternalRibVerification(String rib) boolean
    }

    class Beneficiary {
        <<Entity>>
        -String id
        -String nom
        -String prenom
        -String rib
        -TypePersonne typePersonne
        -String ownerUsername
    }

    class BeneficiaryMcpTools {
        +listBeneficiaries() List~BeneficiaryDTO~
        +searchBeneficiaries(String query) List~BeneficiaryDTO~
        +getBeneficiaryDetails(String beneficiaryId) BeneficiaryDTO
    }

    class TransferAggregate {
        -String transferId
        -String beneficiaryId
        -String ribCompteDebite
        -BigDecimal montant
        -TransferType type
        -TransferStatus etat
        -String ownerUsername
        +TransferAggregate(CreateTransferCommand)
        +handle(ChangeTransferStatusCommand)
        -simulateSourceBalanceCheck(String rib, BigDecimal montant) boolean
    }

    class Transfer {
        <<Entity>>
        -String id
        -String beneficiaryId
        -String ribCompteDebite
        -BigDecimal montant
        -String description
        -LocalDateTime date
        -TransferType type
        -TransferStatus etat
        -String statusReason
        -String ownerUsername
    }

    class TransferMcpTools {
        +listTransfers() List~TransferDTO~
        +getTransferDetails(String transferId) TransferDTO
        +getTransferStatus(String transferId) Map
        +getTransferHistory(String statusFilter) List~TransferDTO~
    }

    class BankingChatbotService {
        +discoverReadOnlyTools(String userJwt) List~McpToolSummaryDTO~
        +ask(String message, String userJwt, String username) ChatResponseDTO
    }

    class McpClientManager {
        +ALLOWED_READ_ONLY_TOOLS Set~String~
        +getClientsForUserToken(String bearerToken) List~McpSyncClient~
    }

    BeneficiaryAggregate ..> TypePersonne
    Beneficiary ..> TypePersonne
    TransferAggregate ..> TransferType
    TransferAggregate ..> TransferStatus
    Transfer ..> TransferType
    Transfer ..> TransferStatus
    Transfer "0..*" --> "1" Beneficiary : "beneficiaryId (logique)"
    BankingChatbotService --> McpClientManager
    McpClientManager ..> BeneficiaryMcpTools : "MCP SSE"
    McpClientManager ..> TransferMcpTools : "MCP SSE"
```

### 2.3 Diagramme de séquence — Création d'un bénéficiaire

```mermaid
sequenceDiagram
    autonumber
    actor C as Client (Angular)
    participant GW as Gateway (:8888)
    participant BC as BeneficiaryCommandController
    participant AX as Axon Server
    participant BA as BeneficiaryAggregate
    participant BH as BeneficiaryEventHandler
    participant DB as PostgreSQL (beneficiary_db)

    C->>GW: POST /api/commands/beneficiaries/create (JWT)
    GW->>BC: Forward /commands/beneficiaries/create (JWT validé)
    BC->>AX: CommandGateway.send(CreateBeneficiaryCommand)
    AX->>BA: Dispatch vers BeneficiaryAggregate
    BA->>BA: Contrôle champs obligatoires, TypePersonne, RIB 24 chiffres
    BA->>BA: simulateExternalRibVerification(rib) [Simulation POC]
    alt RIB ou champs invalides
        BA-->>BC: IllegalArgumentException
        BC-->>GW: 400 Bad Request
        GW-->>C: Message d'erreur métier
    else Validation réussie
        BA->>AX: AggregateLifecycle.apply(BeneficiaryCreatedEvent)
        AX-->>BC: CompletableFuture<String> beneficiaryId
        AX->>BH: Publication asynchrone BeneficiaryCreatedEvent
        BH->>DB: INSERT INTO beneficiaries (...)
        BC-->>GW: 200 OK (beneficiaryId)
        GW-->>C: Bénéficiaire créé
    end
```

### 2.4 Diagramme de séquence — Création d'un virement

```mermaid
sequenceDiagram
    autonumber
    actor C as Client (Angular)
    participant GW as Gateway (:8888)
    participant TC as TransferCommandController
    participant AX as Axon Server
    participant BQH as BeneficiaryQueryHandler
    participant TA as TransferAggregate
    participant TH as TransferEventHandler
    participant DB as PostgreSQL (transfer_db)

    C->>GW: POST /api/commands/transfers/create (JWT)
    GW->>TC: Forward /commands/transfers/create
    TC->>AX: QueryGateway.query(GetBeneficiaryByIdQuery)
    AX->>BQH: Résolution côté beneficiary-service
    BQH-->>TC: BeneficiaryDTO (et ownerUsername)
    TC->>TC: Vérifie existence & propriété du bénéficiaire
    TC->>AX: CommandGateway.send(CreateTransferCommand)
    AX->>TA: Dispatch vers TransferAggregate
    TA->>TA: Vérifie RIB source (24 chiffres) & montant > 100 DH
    TA->>TA: simulateSourceBalanceCheck(rib, montant) [Simulation POC]
    alt Montant <= 100 DH ou solde insuffisant
        TA-->>TC: IllegalArgumentException / IllegalStateException
        TC-->>C: 400 Bad Request ou 409 Conflict
    else Création valide
        TA->>AX: AggregateLifecycle.apply(TransferCreatedEvent [PENDING])
        AX->>TH: Projection PostgreSQL (status PENDING)
        TH->>DB: INSERT INTO transfers
        opt Type == INSTANTANE
            TC->>AX: ChangeTransferStatusCommand(EXECUTED)
            AX->>TA: Transition PENDING -> EXECUTED
            TA->>AX: TransferStatusChangedEvent(EXECUTED)
            AX->>TH: UPDATE transfers SET etat='EXECUTED'
        end
        TC-->>C: 200 OK (transferId)
    end
```

### 2.5 Diagramme de communication MCP

```mermaid
sequenceDiagram
    autonumber
    actor C as Client (Angular Assistant)
    participant GW as Gateway (:8888)
    participant CS as chatbot-service (:8083)
    participant MCM as McpClientManager
    participant BMCP as beneficiary-service MCP (/sse)
    participant TMCP as transfer-service MCP (/sse)
    participant LLM as OpenAI API (ou DEMO_LOCAL)

    C->>GW: POST /api/chatbot/ask + Bearer JWT
    GW->>CS: Forward /chatbot/ask
    CS->>CS: Policy Guard (bloque toute demande d'écriture)
    CS->>MCM: getClientsForUserToken(userJwt)
    MCM->>BMCP: Init session MCP SSE (Authorization: Bearer JWT)
    MCM->>TMCP: Init session MCP SSE (Authorization: Bearer JWT)
    CS->>MCM: Filtre ALLOWED_READ_ONLY_TOOLS (7 outils lecture)
    alt OPENAI_API_KEY configurée
        CS->>LLM: Prompt système + question + 7 outils MCP
        LLM-->>CS: ToolCall (ex: listTransfers)
        CS->>TMCP: MCP tools/call listTransfers
        TMCP-->>CS: Données JSON filtrées par auth.getName()
        CS->>LLM: Résultat outil MCP
        LLM-->>CS: Réponse finale en français
    else Fallback sans clé API (DEMO_LOCAL)
        CS->>BMCP: MCP tools/call (listBeneficiaries / searchBeneficiaries)
        CS->>TMCP: MCP tools/call (listTransfers / getTransferHistory)
        CS-->>CS: Synthèse déterministe des résultats MCP
    end
    CS-->>GW: ChatResponseDTO (reply, mode, toolsCalled, mcpTrace)
    GW-->>C: Affichage réponse + trace MCP
```

### 2.6 Diagramme de transitions des états d'un virement

```mermaid
stateDiagram-v2
    [*] --> PENDING : CreateTransferCommand / TransferCreatedEvent
    PENDING --> EXECUTED : ChangeTransferStatusCommand(EXECUTED)\n[ADMIN ou exécution automatique INSTANTANE]
    PENDING --> REJECTED : ChangeTransferStatusCommand(REJECTED)\n[ADMIN uniquement]
    PENDING --> CANCELED : ChangeTransferStatusCommand(CANCELED)\n[CLIENT propriétaire ou ADMIN]

    EXECUTED --> [*] : État terminal (aucune transition)
    REJECTED --> [*] : État terminal (aucune transition)
    CANCELED --> [*] : État terminal (aucune transition)
```

---

## 3. Simulations POC vs Fonctionnalités Réelles

| Aspect | Nature | Détail d'implémentation |
|---|---|---|
| Validation du RIB bénéficiaire | **Simulation POC** | `BeneficiaryAggregate.simulateExternalRibVerification` vérifie le format 24 chiffres puis rejette les préfixes `000000`, `999` ou les RIB à chiffre unique répété. Aucun appel interbancaire réel n'est effectué. |
| Vérification du solde source | **Simulation POC** | `TransferAggregate.simulateSourceBalanceCheck` attribue un solde simulé (`500.00 DH` si le RIB finit par `0000`, `10000.00 DH` par `0001`, sinon `50000.00 DH`). Aucun débit bancaire réel n'est effectué. |
| CQRS / Event Sourcing | **Réel** | Commandes, agrégats Axon, Event Store Axon Server, projections PostgreSQL séparées. |
| Protocole MCP | **Réel** | Serveurs Spring AI MCP SSE (`/sse`, `/mcp/message`) sur `beneficiary-service` et `transfer-service`, interrogés par `McpClientManager` via `McpSyncClient`. |
| Sécurité OAuth2 / OIDC | **Réel** | Keycloak 26.4 (`banking-realm`), validation JWT sur la Gateway et sur chaque microservice, isolation `ownerUsername` et contrôle MCP lecture seule. |

---

## 4. Choix métier : virements `NORMAL` vs `INSTANTANE` et transitions

- Lors de `CreateTransferCommand`, tout virement naît à l'état `PENDING` via `TransferCreatedEvent`.
- Si le virement est de type `NORMAL`, il reste à `PENDING` jusqu'à validation (`EXECUTED`) ou refus (`REJECTED`) par un `ADMIN`, ou annulation (`CANCELED`) par le client propriétaire ou un `ADMIN`.
- Si le virement est de type `INSTANTANE`, `TransferCommandController` déclenche immédiatement la commande `ChangeTransferStatusCommand(EXECUTED)` après validation complète du bénéficiaire, du montant (> 100 DH) et du solde simulé.
- Les états `EXECUTED`, `REJECTED` et `CANCELED` sont **terminaux** dans `TransferAggregate.ALLOWED_TRANSITIONS` : toute nouvelle tentative de transition lève `IllegalStateException` (`409 Conflict`).

---

## 5. Sécurité & recommandations pour la production

### Mécanismes en place dans le POC
1. **Authentification OIDC / PKCE (`S256`)** via Keycloak (`banking-realm`).
2. **Défense en profondeur** : la Gateway valide le JWT (`GatewaySecurityConfig`), puis chaque microservice (`beneficiary-service`, `transfer-service`, `chatbot-service`) valide lui-même le JWT et applique `@PreAuthorize("hasAnyAuthority('CLIENT','ADMIN')")` ainsi que le contrôle d'appartenance `ownerUsername`.
3. **Sécurisation MCP** :
   - Les endpoints `/sse` et `/mcp/message` exigent un JWT valide (`CLIENT`, `ADMIN` ou `MCP_SERVICE`).
   - `chatbot-service` transmet le JWT du client authentifié à `McpClientManager` et filtre strictement les outils sur `ALLOWED_READ_ONLY_TOOLS` (7 outils de lecture).
   - Un garde-fou (`isWriteOperationAttempt`) bloque les requêtes d'écriture avant même l'appel au LLM ou aux outils MCP.
4. **Gestion des secrets** : toutes les clés (`OPENAI_API_KEY`, `MCP_CLIENT_SECRET`, identifiants PostgreSQL) sont injectées via variables d'environnement / `.env` (exclu de Git par `.gitignore`).

### Recommandations pour un déploiement en production
- **Terminaison TLS / HTTPS** : placer un reverse proxy (Nginx / Traefik / Ingress) avec certificats TLS 1.3 devant `gateway-service`, `keycloak` et `banking-frontend`, et activer `sslRequired: "all"` dans Keycloak.
- **Chiffrement interservices (mTLS)** : activer TLS entre la Gateway, les microservices, Axon Server (`axon.axonserver.ssl.enabled=true`) et PostgreSQL (`sslmode=require`).
- **Isolation réseau** : n'exposer publiquement que le reverse proxy HTTPS et Keycloak ; conserver PostgreSQL, Axon Server, Eureka, Config Server et les ports directs des microservices sur un réseau privé Docker/VPC non routé depuis l'extérieur.
- **Rotation des secrets** : utiliser un gestionnaire de secrets (HashiCorp Vault ou KMS) pour `OPENAI_API_KEY`, les secrets clients Keycloak et les mots de passe bases de données, et désactiver les mots de passe de démonstration.
