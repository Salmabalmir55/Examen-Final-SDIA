# Banque POC : Bénéficiaires, virements et assistant MCP

Examen « Systèmes distribués agentiques », Master SDIA, ENSET (Pr. M. Youssfi).

Preuve de concept d'une application bancaire en **microservices** :
- gestion des bénéficiaires et des virements en **CQRS / Event Sourcing** avec Axon Framework et Axon Server ;
- un **assistant conversationnel** qui interroge la partie lecture via le protocole **MCP** ;
- un frontend **Angular** qui passe exclusivement par la passerelle ;
- une **sécurité par jetons JWT** avec contrôle d'accès par rôle à la passerelle.

Le rapport complet se trouve dans [`docs/rapport.md`](docs/rapport.md) (version PDF : [`docs/rapport.pdf`](docs/rapport.pdf)).

---

## 1. Objectif

Réaliser un POC respectant l'énoncé de l'examen :
- deux services métier (bénéficiaires, virements) en CQRS/ES ;
- un service chatbot connecté par MCP au côté lecture ;
- les services techniques (Eureka, Config, Gateway réactive) ;
- un frontend, la conteneurisation et un pipeline CI/CD.

## 2. Fonctionnalités réalisées

| Exigence de l'énoncé | État |
|---|---|
| Q1 : Projet Maven multi-modules, commits réguliers, dépôt public | Fait |
| Q2 : Architecture technique et diagramme de classes | Fait (README + rapport) |
| Q3 : Service bénéficiaires CQRS/ES, validation du RIB par méthode privée simulée | Fait |
| Q4 : Service virements CQRS/ES, montant > 100 DH, contrôle de solde simulé, transitions d'état testées | Fait |
| Q5 : `chat-bot-service` interrogeant le côté lecture via MCP | Fait (7 outils MCP) |
| Q6 : Discovery (Eureka), Gateway (Spring Cloud Gateway réactive), Config | Fait |
| Q7 : Frontend Angular via la passerelle | Fait |
| Q8 : Docker, Docker Compose, pipeline CI/CD | Fait (GitHub Actions + GHCR) |
| Q9 : Solution de sécurité | Réalisée : authentification JWT et rôles à la passerelle, connexion Angular ; mTLS et Keycloak proposés pour la production |

## 3. Architecture

```mermaid
flowchart LR
  U[Navigateur<br/>Angular] -->|/api + JWT| N[Nginx :4200]
  N --> G[gateway-service<br/>:8888 réactive<br/>JWT + rôles]
  G -->|lb://| B[beneficiary-service<br/>:8201]
  G -->|lb://| T[transfer-service<br/>:8202]
  G -->|lb://| C[chat-bot-service<br/>:8203]
  C -->|MCP / SSE| B
  C -->|MCP / SSE| T
  C -->|HTTPS| LLM[(OpenAI<br/>gpt-4o-mini)]
  B <-->|commandes, événements, requêtes| AX[(Axon Server<br/>bus + Event Store)]
  T <-->|commandes, événements, requêtes| AX
  B --- HB[(H2 lecture)]
  T --- HT[(H2 lecture)]
  B & T & C & G -.->|enregistrement| D[discovery-service<br/>Eureka :8761]
  B & T & C & G -.->|configuration| CF[config-service<br/>:9999]
```

Chaque service métier contient :
- un **côté écriture** : agrégat Axon dont l'état est reconstruit à partir des événements stockés dans Axon Server ;
- un **côté lecture** : projection JPA dans H2, alimentée par un processeur d'événements et reconstruite par rejeu au démarrage.

## 4. Diagramme de classes (simplifié)

```mermaid
classDiagram
  class BeneficiaryAggregate {
    -String id
    -String rib
    -PersonType type
    -boolean deleted
    +handle(CreateBeneficiaryCommand)
    +handle(UpdateBeneficiaryCommand)
    +handle(DeleteBeneficiaryCommand)
    -checkRibWithValidationService(rib) boolean
  }
  class TransferAggregate {
    -String id
    -BigDecimal amount
    -TransferType type
    -TransferStatus status
    +handle(CreateTransferCommand)
    +handle(ChangeTransferStatusCommand)
    -checkBalanceWithCoreBanking(rib, amount) boolean
  }
  class Beneficiary {
    id, firstName, lastName, rib, type
  }
  class Transfer {
    id, beneficiaryId, sourceRib, amount, description, date, type, status
  }
  class TransferStatus {
    <<enum>>
    PENDING
    EXECUTED
    REJECTED
    CANCELED
    +canMoveTo(target) boolean
  }
  class PersonType {
    <<enum>>
    PHYSICAL
    LEGAL
  }
  class TransferType {
    <<enum>>
    NORMAL
    INSTANT
  }
  BeneficiaryAggregate ..> Beneficiary : événements projetés
  TransferAggregate ..> Transfer : événements projetés
  Transfer --> Beneficiary : beneficiaryId
  TransferAggregate --> TransferStatus
  TransferAggregate --> TransferType
  BeneficiaryAggregate --> PersonType
```

## 5. Technologies et versions

| Composant | Version |
|---|---|
| Java | 21 |
| Spring Boot | 3.5.7 |
| Spring Cloud | 2025.0.1 (Gateway Server WebFlux, Eureka, Config) |
| Axon Framework | 4.11.3 |
| Axon Server | 2024.2.4 (image Docker) |
| Spring AI | 1.1.6 (MCP server WebMVC, MCP client, OpenAI) |
| Angular | 21 (composants autonomes, signaux) |
| Base de lecture | H2 en mémoire |
| Conteneurs | Docker, Docker Compose, Nginx 1.27 |
| CI/CD | GitHub Actions, GitHub Container Registry |

## 6. Structure du dépôt

```
pom.xml                   projet parent Maven multi-modules
common-api/               commandes, événements, requêtes, DTO, énumérations partagés
discovery-service/        Eureka (8761)
config-service/           Spring Cloud Config natif (9999), dépôt dans resources/config-repo
gateway-service/          Spring Cloud Gateway réactive (8888)
beneficiary-service/      CQRS/ES bénéficiaires + outils MCP (8201)
transfer-service/         CQRS/ES virements + outils MCP (8202)
chat-bot-service/         client MCP + ChatClient Spring AI (8203)
frontend/                 application Angular + Dockerfile Nginx
docker-compose.yml        Axon Server + 7 conteneurs applicatifs
.github/workflows/ci.yml  pipeline CI/CD
scripts/                  démarrage/arrêt local, test de bout en bout
docs/                     rapport et captures d'écran
```

## 7. Microservice des bénéficiaires

- Attributs : id, nom, prénom, RIB, type (`PHYSICAL` personne physique, `LEGAL` personne morale).
- Commandes : création, modification, suppression.
- Événements : `BeneficiaryCreatedEvent`, `BeneficiaryUpdatedEvent`, `BeneficiaryDeletedEvent`.
- **Validation du RIB** : l'agrégat appelle la méthode privée `checkRibWithValidationService(rib)`. Elle simule un service REST de validation : 24 chiffres, avec une clé contrôlée par `97 − ((22 premiers chiffres × 100) mod 97)`.
- Une suppression bloque toute modification ou suppression ultérieure.

## 8. Microservice des virements

- Attributs : id, bénéficiaire, RIB source, montant, description, date, type (`NORMAL` / `INSTANT`), état.
- Règles vérifiées dans l'agrégat :
  - montant **strictement supérieur à 100 DH** ;
  - RIB source de 24 chiffres ;
  - **solde suffisant** via la méthode privée simulée `checkBalanceWithCoreBanking(rib, montant)`, avec un solde simulé de 20 000 DH ;
  - bénéficiaire existant, vérifié avant l'envoi de la commande par une **requête Axon inter-services** vers le service des bénéficiaires.
- Un virement **instantané** est exécuté dès sa création (deux événements successifs).

## 9. Transitions d'état d'un virement

```mermaid
stateDiagram-v2
  [*] --> PENDING : création (NORMAL)
  [*] --> EXECUTED : création (INSTANT)
  PENDING --> EXECUTED
  PENDING --> REJECTED
  PENDING --> CANCELED
  EXECUTED --> [*]
  REJECTED --> [*]
  CANCELED --> [*]
```

Toute autre transition est refusée avec le message `Transition interdite : X -> Y`. Les règles sont centralisées dans `TransferStatus.canMoveTo` et testées de manière exhaustive.

## 10. Chatbot MCP

- `beneficiary-service` et `transfer-service` exposent un **serveur MCP** (transport SSE) avec des méthodes `@Tool` **en lecture seule** :
  - bénéficiaires : `listBeneficiaries`, `getBeneficiaryById`, `searchBeneficiaries` ;
  - virements : `listTransfers`, `getTransferById`, `getTransfersByBeneficiary`, `getTransfersByStatus`.
- `chat-bot-service` est un **client MCP**. Il découvre ces 7 outils et les donne à un `ChatClient` Spring AI (modèle `gpt-4o-mini`). Le prompt système interdit d'inventer des données.
- La clé OpenAI est lue depuis la variable `OPENAI_API_KEY` (fichier `.env` local, **jamais versionné**).

## 11. Services techniques

- **discovery-service** : serveur Eureka sur lequel tous les services s'enregistrent.
- **config-service** : Spring Cloud Config en mode natif. Il fournit :
  - la configuration commune : Eureka, Axon Server, sérialiseur Jackson ;
  - la configuration propre à chaque service : routes de la passerelle, H2, MCP.
- **gateway-service** : Spring Cloud Gateway réactive (WebFlux) avec des routes `lb://` résolues par Eureka.

### Sécurité

- **Authentification** : `POST /api/auth/login` vérifie l'identifiant et le mot de passe (BCrypt) et délivre un **jeton JWT signé** (HS256, durée de 8 h) contenant les rôles.
- **Contrôle du jeton** : la passerelle est un *OAuth2 Resource Server* réactif. Elle vérifie la signature, l'émetteur et l'expiration de chaque requête ; sans jeton valide, elle répond `401`.
- **Contrôle d'accès par rôle** :

| Action | `USER` (client) | `ADMIN` |
|---|---|---|
| Consulter bénéficiaires et virements, historique Event Store | oui | oui |
| Créer un virement, utiliser l'assistant | oui | oui |
| Créer, modifier, supprimer un bénéficiaire | non (`403`) | oui |
| Exécuter, rejeter ou annuler un virement | non (`403`) | oui |

- **Isolement** : dans Docker Compose, seuls la passerelle, le frontend et les consoles d'administration sont exposés ; les services métier ne sont joignables que par le réseau interne.
- **Secrets** : la clé de signature (`JWT_SECRET`) et la clé OpenAI sont fournies par l'environnement (`.env`, non versionné).

## 12. Points d'accès de l'API (via la passerelle :8888)

Toutes les routes, sauf la connexion, exigent l'en-tête `Authorization: Bearer <jeton>`.

| Méthode | Chemin | Rôle |
|---|---|---|
| POST | `/api/auth/login` | connexion `{username, password}` → `{token, roles, expiresAt}` |
| POST | `/api/beneficiaries` | créer un bénéficiaire (201 `{id}`) |
| PUT | `/api/beneficiaries/{id}` | modifier |
| DELETE | `/api/beneficiaries/{id}` | supprimer |
| GET | `/api/beneficiaries?keyword=` | lister / rechercher |
| GET | `/api/beneficiaries/{id}` | détail |
| GET | `/api/beneficiaries/{id}/events` | événements de l'agrégat (Event Store) |
| POST | `/api/transfers` | créer un virement (201 `{id}`) |
| PATCH | `/api/transfers/{id}/status` | changer l'état `{status, reason}` |
| GET | `/api/transfers?beneficiaryId=&status=` | lister / filtrer |
| GET | `/api/transfers/{id}` | détail |
| GET | `/api/transfers/{id}/events` | événements de l'agrégat |
| POST | `/api/chat` | question à l'assistant `{message}` → `{answer}` |
| GET | `/api/chat/tools` | outils MCP découverts |

Les erreurs métier sont renvoyées en `400 {"error": "..."}` avec un message en français.

## 13. Frontend Angular

Une page de **connexion**, puis trois pages protégées accessibles depuis la barre de navigation, toutes appelant `/api/**` (proxy vers la passerelle). Un intercepteur HTTP ajoute le jeton à chaque appel ; une garde de routes renvoie vers la connexion si la session est absente ou expirée. Les boutons réservés à l'administrateur sont masqués pour un client.
- **Bénéficiaires** : liste, recherche, création, modification, suppression ;
- **Virements** : création, filtre par état, boutons de transition, historique des événements de l'Event Store ;
- **Assistant** : conversation avec le chatbot et questions suggérées.

## 14. Prérequis

- JDK 21 et Maven 3.9 ;
- Node.js 22 (pour le frontend en local) ;
- Docker Desktop ;
- une clé OpenAI, uniquement pour l'assistant.

## 15. Configuration

```bash
cp .env.example .env    # puis renseigner OPENAI_API_KEY et JWT_SECRET
```

Comptes de démonstration (mots de passe stockés en BCrypt dans `config-repo/gateway-service.properties`) :

| Identifiant | Mot de passe | Rôle |
|---|---|---|
| `client` | `client123` | USER |
| `admin` | `admin123` | ADMIN |

## 16. Lancement avec Docker Compose (recommandé)

```bash
mvn -B -DskipTests package
docker compose up -d --build
```

| URL | Service |
|---|---|
| http://localhost:4200 | Frontend Angular |
| http://localhost:8888 | Passerelle |
| http://localhost:8761 | Tableau de bord Eureka |
| http://localhost:8024 | Tableau de bord Axon Server |

## 17. Lancement local (sans conteneurs applicatifs)

```bash
docker run -d --name bank-axonserver -p 8024:8024 -p 8124:8124 \
  -e AXONIQ_AXONSERVER_DEVMODE_ENABLED=true axoniq/axonserver:2024.2.4
mvn -B -DskipTests package
./scripts/start-local.sh      # démarre les 6 services dans l'ordre
cd frontend && npm ci && npx ng serve   # http://localhost:4200
./scripts/stop-local.sh
```

## 18. Tests

```bash
mvn -B test                       # tests unitaires des agrégats (Axon AggregateTestFixture)
python scripts/smoke-test.py      # 21 vérifications de bout en bout via la passerelle (sécurité + métier)
```

| Suite | Résultat |
|---|---|
| `TransferStatusTest` (common-api) | 4 / 4 |
| `BeneficiaryAggregateTest` | 8 / 8 |
| `TransferAggregateTest` | 13 / 13 |
| Scénario de bout en bout sur Docker Compose (8 contrôles de sécurité + 13 métier) | 21 / 21 |
| Pipeline GitHub Actions | vert |

## 19. CI/CD

Le fichier `.github/workflows/ci.yml` comporte trois jobs :
1. **backend** : `mvn -B verify` (compilation et tests), puis publication des JAR en artefacts ;
2. **frontend** : `npm ci` puis `ng build` ;
3. **docker** : `docker compose config` et `build` ; sur `main`, publication des images dans GitHub Container Registry.

## 20. Captures d'écran

Captures réelles de la plateforme, prises sur la pile en fonctionnement (dossier [`docs/screenshots/`](docs/screenshots)).

### Connexion et rôles

![Connexion refusée](docs/screenshots/12-connexion-refusee.png)
*Page de connexion : mot de passe incorrect refusé.*

![Client en consultation](docs/screenshots/13-client-consultation.png)
*Profil client : bénéficiaires en lecture seule, gestion réservée à l'administrateur.*

![Administrateur](docs/screenshots/14-admin-virements.png)
*Profil administrateur connecté.*

### Bénéficiaires

![Liste des bénéficiaires](docs/screenshots/02-beneficiaires-liste.png)
*Liste des bénéficiaires (personne physique et morale), avec recherche et actions.*

![RIB invalide](docs/screenshots/03-beneficiaire-rib-invalide.png)
*Création refusée : clé de RIB invalide (méthode privée de validation simulée).*

### Virements

![Virement en attente](docs/screenshots/04-virement-cree-en-attente.png)
*Virement normal créé, en attente (PENDING).*

![Historique des virements](docs/screenshots/04-virements-liste.png)
*Historique des virements avec badges d'état et filtre.*

![Virement exécuté et Event Store](docs/screenshots/05-virement-execute-event-store.png)
*Virement exécuté et ses événements lus depuis l'Event Store.*

![Virement rejeté](docs/screenshots/07-virement-rejete.png)
*Virement rejeté : `TransferCreatedEvent` puis `TransferStatusChangedEvent` ; état final, actions masquées.*

### Assistant MCP

![Assistant MCP](docs/screenshots/06-assistant-mcp.png)
*Assistant répondant à partir des outils MCP du côté lecture.*

### Services techniques et mobile

![Eureka](docs/screenshots/08-eureka-services.png)
*Tableau de bord Eureka : tous les services enregistrés.*

<img src="docs/screenshots/10-mobile-virements.png" alt="Vue mobile" width="320">

*Page des virements sur mobile.*

## 21. Limites connues

- Les projections de lecture sont en H2 en mémoire : elles sont reconstruites par rejeu au démarrage, la source de vérité restant Axon Server.
- La validation du RIB et le solde sont **simulés**, comme le demande l'énoncé.
- La sécurité repose sur des comptes en configuration et une clé de signature partagée ; en production, un fournisseur d'identité (Keycloak) et le mTLS entre services sont recommandés (voir le rapport).
- Axon Server `latest` provoquait des blocages de commandes : la version a été fixée à **2024.2.4** et Axon Framework à **4.11.3**.

## 22. Auteure

**Salma Balmir**, Master SDIA, ENSET Mohammedia.
