# Application Bancaire Distribuée — CQRS, Event Sourcing, MCP & Angular

Projet d'examen — **Systèmes Distribués Agentiques (GLSID — ENSET Mohammedia)**  
- **Étudiant** : Mohamed Reda ELANSARI  
- **Encadrant** : Pr. Mohamed YOUSSFI  
- **Dépôt** : `elansari-mohamed-reda-examen-sd-enset`

---

## 1. Contexte et objectifs

Ce projet met en œuvre une preuve de concept (POC) d'application bancaire distribuée permettant aux clients de gérer leurs **bénéficiaires** et leurs **virements** depuis une interface web Angular sécurisée, tout en intégrant un **assistant conversationnel agentique basé sur le protocole MCP (Model Context Protocol)**.

Objectifs techniques couverts :
- Séparation stricte **CQRS** (Command / Query) et **Event Sourcing** avec **Axon Framework 4.13.1** et **Axon Server**.
- Découplage des microservices Spring Boot / Spring Cloud (`beneficiary-service`, `transfer-service`, `chatbot-service`) avec bases PostgreSQL isolées.
- Services techniques Spring Cloud : **Eureka** (`discovery-service`), **Config Server** (`config-service`), **API Gateway réactive** (`gateway-service`).
- Communication **MCP réelle** (SSE `/sse`, `/mcp/message`) entre `chatbot-service` et les outils de lecture des microservices métier.
- Sécurité **OAuth2 / OpenID Connect** via **Keycloak 26.4** (validation JWT à la Gateway et dans chaque microservice + isolation par `ownerUsername`).
- Conteneurisation complète avec **Docker Compose** et pipeline CI **GitHub Actions**.

---

## 2. Stack technologique

| Composant | Technologies & Versions |
|---|---|
| Langage & Build | Java 21, Maven Wrapper (`./mvnw`), Spring Boot `3.5.15` |
| Cloud & Discovery | Spring Cloud `2025.0.3` (Netflix Eureka, Config Server, Gateway WebFlux) |
| CQRS & Event Sourcing | Axon Framework `4.13.1`, Axon Server `2024.2.3` |
| IA & Protocole MCP | Spring AI `1.0.3` (`spring-ai-starter-mcp-server-webmvc`, `spring-ai-starter-mcp-client`, OpenAI) |
| Persistance | PostgreSQL `16-alpine` (bases `beneficiary_db` et `transfer_db`), H2 (tests) |
| Sécurité | Keycloak `26.4`, OAuth2 Resource Server JWT, PKCE `S256` |
| Frontend | Angular `21.2`, Bootstrap `5.3.9`, Chart.js `4.5.0`, `keycloak-angular` `21.0.0` |
| DevOps | Docker, Docker Compose, GitHub Actions |

---

## 3. Architecture globale & diagrammes

L'architecture complète et les **6 diagrammes Mermaid** (architecture technique, diagramme de classes global, séquences création bénéficiaire et virement, communication MCP, transitions d'état d'un virement) sont disponibles dans :
- [docs/architecture/architecture-and-security.md](docs/architecture/architecture-and-security.md)

```mermaid
flowchart LR
    UI["banking-frontend :4200"] -->|"REST + JWT"| GW["gateway-service :8888"]
    UI <-->|"OIDC PKCE"| KC["Keycloak :8080"]
    GW --> BEN["beneficiary-service :8081"]
    GW --> TRF["transfer-service :8082"]
    GW --> BOT["chatbot-service :8083"]
    BOT <-->|"MCP SSE (lecture seule)"| BEN
    BOT <-->|"MCP SSE (lecture seule)"| TRF
    BEN <--> AX["Axon Server :8124"]
    TRF <--> AX
```

---

## 4. Arborescence du projet

```text
elansari-mohamed-reda-examen-sd-enset/
├── pom.xml                        # Parent Maven multi-modules (BOM & versions)
├── mvnw / mvnw.cmd / .mvn/        # Maven Wrapper
├── common-api/                    # Contrats partagés (DTOs, enums, events, queries)
├── discovery-service/             # Eureka Server (:8761)
├── config-service/                # Spring Cloud Config Server (:9999)
├── config-repo/                   # Configurations centralisées (dev/prod/services)
├── gateway-service/               # Spring Cloud Gateway WebFlux (:8888)
├── beneficiary-service/           # Microservice CQRS/ES + MCP Server Bénéficiaires (:8081)
├── transfer-service/              # Microservice CQRS/ES + MCP Server Virements (:8082)
├── chatbot-service/               # Microservice Chatbot + MCP Client + Spring AI (:8083)
├── banking-frontend/              # Application Angular 21 (:4200)
├── keycloak/                      # Realm banking-realm.json
├── postgres/                      # Script init-databases.sql
├── docs/architecture/             # Documentation d'architecture, sécurité et diagrammes UML
├── screenshots/                   # Captures de validation et d'exécution
├── .github/workflows/ci.yml       # Pipeline CI (Maven tests, package, Angular build, Docker)
├── docker-compose.yml             # Orchestration complète de la stack
├── .env.example                   # Modèle de variables d'environnement
└── .gitignore
```

---

## 5. Microservices et ports

| Service | Rôle | Port |
|---|---|---|
| `banking-frontend` | Interface web Angular 21 (Nginx) | `4200` |
| `gateway-service` | Point d'entrée unique API Gateway WebFlux (`lb://`) | `8888` |
| `discovery-service` | Registre de services Netflix Eureka | `8761` |
| `config-service` | Serveur de configuration centralisée (`config-repo`) | `9999` |
| `beneficiary-service` | CRUD CQRS/ES des bénéficiaires + outils MCP lecture | `8081` |
| `transfer-service` | Virements CQRS/ES, validation règles métier, états + MCP lecture | `8082` |
| `chatbot-service` | Assistant conversationnel MCP + OpenAI / fallback `DEMO_LOCAL` | `8083` |
| `keycloak` | Serveur OAuth2 / OpenID Connect (`banking-realm`) | `8080` |
| `axonserver` | Event Store & Message Broker Axon | `8024` (UI), `8124` (gRPC) |
| `postgres` | SGBD PostgreSQL (`beneficiary_db`, `transfer_db`) | `5432` |

---

## 6. Routes API exposées via la Gateway (`http://localhost:8888`)

| Route Gateway | Service cible | Description |
|---|---|---|
| `POST /api/commands/beneficiaries/create` | `beneficiary-service` | Création d'un bénéficiaire (validation RIB 24 chiffres + simulation POC) |
| `PUT /api/commands/beneficiaries/update` | `beneficiary-service` | Modification d'un bénéficiaire |
| `DELETE /api/commands/beneficiaries/{id}` | `beneficiary-service` | Suppression logique d'un bénéficiaire |
| `GET /api/commands/beneficiaries/events/{id}` | `beneficiary-service` | Consultation des événements Axon d'un bénéficiaire |
| `GET /api/query/beneficiaries/all` | `beneficiary-service` | Liste des bénéficiaires du client (ou tous si `ADMIN`) |
| `GET /api/query/beneficiaries/search?q=...` | `beneficiary-service` | Recherche par nom, prénom ou RIB |
| `GET /api/query/beneficiaries/{id}` | `beneficiary-service` | Détails d'un bénéficiaire |
| `POST /api/commands/transfers/create` | `transfer-service` | Création d'un virement (`montant > 100 DH`, vérif. bénéficiaire & solde POC) |
| `PUT /api/commands/transfers/status` | `transfer-service` | Changement d'état (`EXECUTED`, `REJECTED`, `CANCELED`) |
| `GET /api/commands/transfers/events/{id}` | `transfer-service` | Consultation des événements Axon d'un virement |
| `GET /api/query/transfers/all?status=...` | `transfer-service` | Liste / filtre des virements |
| `GET /api/query/transfers/{id}` | `transfer-service` | Détails d'un virement |
| `POST /api/chatbot/ask` | `chatbot-service` | Question en langage naturel via MCP (+ LLM si configuré) |
| `GET /api/chatbot/tools` | `chatbot-service` | Liste des outils MCP en lecture seule découverts |

---

## 7. Commandes de build, tests et déploiement

### Maven (Backend — JDK 21 requis)

```bash
# Exécuter l'ensemble des tests unitaires et d'intégration
./mvnw test

# Générer les JAR exécutables (requis avant docker compose build)
./mvnw package -DskipTests
```

### Angular (Frontend — Node.js 22)

```bash
cd banking-frontend
npm install
npm run build
```

### Docker Compose (Stack complète)

1. Copier `.env.example` vers `.env` et renseigner `OPENAI_API_KEY` si vous souhaitez activer le mode LLM OpenAI (laisser vide pour le mode déterministe `DEMO_LOCAL`).
2. Construire les JAR backend puis lancer l'ensemble des conteneurs :

```bash
./mvnw package -DskipTests
docker compose up -d --build
```

---

## 8. Configuration Keycloak & comptes de démonstration (POC uniquement)

Le realm `banking-realm` est importé automatiquement au démarrage de Keycloak depuis `keycloak/banking-realm.json` :
- **Client public frontend** : `banking-frontend` (Authorization Code + PKCE `S256`, redirection `http://localhost:4200/*`).
- **Rôles** : `CLIENT`, `ADMIN`, `MCP_SERVICE`.
- **Utilisateurs de démonstration POC** (configurés dans `keycloak/banking-realm.json`, à ne jamais réutiliser en production) :

| Utilisateur | Mot de passe | Rôles |
|---|---|---|
| `client1` | `1234` | `CLIENT` |
| `client2` | `1234` | `CLIENT` |
| `admin1` | `1234` | `CLIENT`, `ADMIN` |

---

## 9. Configuration du Chatbot et du protocole MCP

- `beneficiary-service` expose en SSE (`/sse`, `/mcp/message`) les outils MCP : `listBeneficiaries`, `searchBeneficiaries`, `getBeneficiaryDetails`.
- `transfer-service` expose en SSE (`/sse`, `/mcp/message`) les outils MCP : `listTransfers`, `getTransferDetails`, `getTransferStatus`, `getTransferHistory`.
- `chatbot-service` utilise `McpClientManager` avec le JWT du client authentifié pour ouvrir une session MCP sécurisée, filtre strictement les outils sur la liste blanche `ALLOWED_READ_ONLY_TOOLS` et bloque toute tentative d'écriture (`POLICY_GUARD`).
- Si `OPENAI_API_KEY` est définie dans `.env`, le chatbot interroge OpenAI (`OPENAI_MODEL`, par défaut `gpt-4o-mini`) avec les outils MCP ; en l'absence de clé ou en cas d'indisponibilité, il bascule automatiquement vers le mode `DEMO_LOCAL` qui exécute directement les outils MCP réels.

---

## 10. Tests et validation

Tests exécutés localement avec `./mvnw test` (46 tests réussis, 0 échec) :
- `beneficiary-service` : **16 tests** (`BeneficiaryAggregateTest`, `BeneficiaryProjectionTest`, `BeneficiarySecurityAndMcpTest`) couvrant création valide, rejet RIB invalide, incohérence `TypePersonne`, champs obligatoires, mise à jour, suppression, événements Axon et projections.
- `transfer-service` : **27 tests** (`TransferAggregateTest`, `TransferProjectionTest`, `TransferControllerAndMcpTest`) couvrant montant `<= 100 DH`, montant valide, solde suffisant/insuffisant, bénéficiaire inexistant, transitions autorisées et interdites (`PENDING -> EXECUTED | REJECTED | CANCELED`, blocage depuis états terminaux), événements et projections.
- `chatbot-service` : **3 tests** (`ChatbotServiceTest`) couvrant le rejet non authentifié, le blocage des opérations d'écriture sans appel MCP et la découverte/exécution des outils MCP en lecture seule.
- `banking-frontend` : build Angular de production (`npm run build`) vérifié avec succès.

Les captures d'écran de validation sont regroupées dans `screenshots/`.
