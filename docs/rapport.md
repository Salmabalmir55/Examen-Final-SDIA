# Rapport technique : Banque POC en microservices CQRS/ES avec assistant MCP

**Examen :** Systèmes distribués agentiques, Master SDIA, ENSET Mohammedia  
**Enseignant :** Pr. Mohamed Youssfi  
**Étudiante :** Salma Balmir  
**Date :** 7 décembre 2026  
**Dépôt :** https://github.com/Salmabalmir55/Examen-Final-SDIA  

---

## 1. Introduction

### 1.1 Contexte

Une banque souhaite une preuve de concept (POC) pour gérer les **bénéficiaires** et les **virements** de ses clients, avec un **assistant conversationnel** capable de répondre aux questions sur ces données. L'énoncé impose :
- une architecture **microservices** ;
- le pattern **CQRS** associé à l'**Event Sourcing** (Axon Framework, Axon Server comme bus de messages et Event Store) ;
- le protocole **MCP** (Model Context Protocol) entre le chatbot et la partie lecture des services.

### 1.2 Objectifs

1. Concevoir l'architecture technique et le modèle de classes (Q2).
2. Développer les services métier en CQRS/ES avec leurs règles (Q3, Q4).
3. Connecter un chatbot au côté lecture par MCP (Q5).
4. Mettre en place les services techniques : découverte, passerelle, configuration (Q6).
5. Fournir un frontend Angular passant par la passerelle (Q7).
6. Conteneuriser et automatiser la livraison (Q8).
7. Proposer et mettre en œuvre une solution de sécurité (Q9).

### 1.3 Démarche

- La méthodologie (découpage en modules, séparation commandes/requêtes) s'inspire d'un dépôt de référence CQRS étudié en amont, sans copie de code.
- Le travail a été mené de façon incrémentale, avec des commits Git réguliers et poussés au fil de l'eau.
- Chaque étape a été validée par des tests réels avant de passer à la suivante.

---

## 2. Analyse des besoins

### 2.1 Besoins fonctionnels

| Réf. | Besoin |
|---|---|
| BF1 | Créer, modifier, supprimer, consulter et rechercher un bénéficiaire (id, nom, prénom, RIB, type physique/morale). |
| BF2 | Refuser un bénéficiaire dont le RIB est invalide. La validation passe par une méthode privée qui simule un service REST de validation. |
| BF3 | Créer un virement (bénéficiaire, RIB source, montant, description, date, type normal/instantané). |
| BF4 | Refuser un virement de 100 DH ou moins, ou dont le solde est insuffisant (méthode privée simulée). |
| BF5 | Gérer le cycle de vie d'un virement : PENDING, EXECUTED, REJECTED, CANCELED. |
| BF6 | Consulter l'historique des événements d'un agrégat (Event Store). |
| BF7 | Interroger un assistant en langage naturel sur les bénéficiaires et les virements. |
| BF8 | S'authentifier ; seul un administrateur gère les bénéficiaires et change l'état des virements. |

### 2.2 Besoins non fonctionnels

- **Découplage** : services indépendants, découverts dynamiquement (Eureka) et configurés de façon centralisée.
- **Traçabilité** : chaque changement d'état est un événement immuable et rejouable.
- **Point d'entrée unique et sécurisé** : le frontend ne connaît que la passerelle, qui authentifie chaque requête.
- **Portabilité** : lancement complet par `docker compose up`.
- **Qualité** : tests automatisés et pipeline CI.
- **Sûreté de l'assistant** : outils MCP en lecture seule ; l'assistant n'invente aucune donnée.

### 2.3 Règles de gestion retenues

- **RIB** : 24 chiffres. La clé (2 derniers chiffres) doit valoir `97 − ((22 premiers chiffres × 100) mod 97)`.
- **Solde simulé** : 20 000 DH pour tout compte débité.
- **Virement instantané** : exécuté immédiatement à la création, avec deux événements (création puis passage à EXECUTED).
- **États finaux** : EXECUTED, REJECTED et CANCELED. Aucune transition n'en sort.

---

## 3. Conception et architecture

### 3.1 Architecture technique (Q2)

```mermaid
flowchart LR
  U[Navigateur Angular] -->|/api + JWT| N[Nginx :4200]
  N --> G[gateway-service :8888 JWT + rôles]
  G -->|lb://| B[beneficiary-service :8201]
  G -->|lb://| T[transfer-service :8202]
  G -->|lb://| C[chat-bot-service :8203]
  C -->|MCP SSE| B
  C -->|MCP SSE| T
  C -->|HTTPS| LLM[(OpenAI gpt-4o-mini)]
  B <--> AX[(Axon Server)]
  T <--> AX
  B --- HB[(H2 lecture)]
  T --- HT[(H2 lecture)]
  B & T & C & G -.-> D[Eureka :8761]
  B & T & C & G -.-> CF[Config :9999]
```

*Figure 1. Architecture technique de la solution.*

**Rôle de chaque composant :**
- **Axon Server** joue deux rôles :
  - bus de commandes, d'événements et de requêtes entre les services ;
  - **Event Store**, source de vérité.
- **Côté écriture** de chaque service : un agrégat Axon dont l'état est reconstruit à partir de ses événements.
- **Côté lecture** : une projection JPA dans H2, alimentée par un processeur d'événements (*tracking*). Elle est reconstruite par rejeu des événements au démarrage.
- **Vérification de l'existence d'un bénéficiaire** au moment d'un virement : le service des virements interroge celui des bénéficiaires par le **bus de requêtes Axon**, sans appel HTTP direct entre services.
- **chat-bot-service** n'accède jamais aux bases. Il passe uniquement par les outils MCP exposés par le côté lecture.

### 3.2 Modules Maven (Q1)

| Module | Rôle |
|---|---|
| `common-api` | API partagée : commandes, événements, requêtes, DTO, énumérations, exception métier |
| `discovery-service` | Serveur Eureka |
| `config-service` | Spring Cloud Config (mode natif) |
| `gateway-service` | Spring Cloud Gateway réactive |
| `beneficiary-service` | CQRS/ES bénéficiaires + serveur MCP |
| `transfer-service` | CQRS/ES virements + serveur MCP |
| `chat-bot-service` | Client MCP + ChatClient Spring AI |

### 3.3 Diagramme de classes global (Q2)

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
    String id
    String firstName
    String lastName
    String rib
    PersonType type
  }
  class Transfer {
    String id
    String beneficiaryId
    String sourceRib
    BigDecimal amount
    String description
    Instant date
    TransferType type
    TransferStatus status
  }
  class TransferStatus {
    <<enum>>
    PENDING
    EXECUTED
    REJECTED
    CANCELED
    +allowedNext() Set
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
  class BeneficiaryMcpTools {
    +listBeneficiaries()
    +getBeneficiaryById(id)
    +searchBeneficiaries(keyword)
  }
  class TransferMcpTools {
    +listTransfers()
    +getTransferById(id)
    +getTransfersByBeneficiary(id)
    +getTransfersByStatus(status)
  }
  class ChatController {
    +chat(message) answer
    +tools() list
  }
  BeneficiaryAggregate ..> Beneficiary : événements projetés
  TransferAggregate ..> Transfer : événements projetés
  Transfer --> Beneficiary : beneficiaryId
  TransferAggregate --> TransferStatus
  TransferAggregate --> TransferType
  BeneficiaryAggregate --> PersonType
  BeneficiaryMcpTools ..> Beneficiary : lecture
  TransferMcpTools ..> Transfer : lecture
  ChatController ..> BeneficiaryMcpTools : MCP
  ChatController ..> TransferMcpTools : MCP
```

*Figure 2. Diagramme de classes global.*

### 3.4 Flux CQRS d'une création de virement

```mermaid
sequenceDiagram
  participant F as Frontend
  participant G as Gateway
  participant TC as TransferCommandController
  participant AX as Axon Server
  participant BQ as Beneficiary QueryHandler
  participant TA as TransferAggregate
  participant P as Projection Transfer (H2)
  F->>G: POST /api/transfers
  G->>TC: lb://transfer-service
  TC->>AX: GetBeneficiaryByIdQuery
  AX->>BQ: requête
  BQ-->>TC: BeneficiaryDTO
  TC->>AX: CreateTransferCommand
  AX->>TA: commande
  TA->>TA: montant > 100, solde simulé
  TA-->>AX: TransferCreatedEvent (+ StatusChanged si INSTANT)
  AX-->>P: événements (tracking processor)
  TC-->>F: 201 {id}
```

*Figure 3. Séquence de création d'un virement.*

### 3.5 Machine à états d'un virement (Q4)

```mermaid
stateDiagram-v2
  [*] --> PENDING : création NORMAL
  [*] --> EXECUTED : création INSTANT
  PENDING --> EXECUTED
  PENDING --> REJECTED
  PENDING --> CANCELED
  EXECUTED --> [*]
  REJECTED --> [*]
  CANCELED --> [*]
```

*Figure 4. Transitions d'état autorisées.*

---

## 4. Réalisation technique

### 4.1 Choix technologiques et versions

| Composant | Version | Remarque |
|---|---|---|
| Java | 21 | |
| Spring Boot | 3.5.7 | |
| Spring Cloud | 2025.0.1 | Gateway Server WebFlux, Eureka, Config |
| Axon Framework | 4.11.3 | |
| Axon Server | 2024.2.4 | Image Docker. La version `latest` bloquait les commandes 60 s. |
| Spring AI | 1.1.6 | MCP server WebMVC (SSE), MCP client, OpenAI |
| Angular | 21 | Composants autonomes, signaux, sans zone.js |
| H2 | en mémoire | Base de lecture |

Ce sont les versions installées sur le poste, comme le demande la consigne.

### 4.2 Service des bénéficiaires (Q3)

- **Côté écriture** :
  - `BeneficiaryAggregate` traite les commandes de création, de modification et de suppression.
  - Avant d'émettre un événement, l'agrégat valide les champs, puis appelle la méthode **privée** `checkRibWithValidationService(rib)`. Celle-ci simule l'appel au service REST de validation : 24 chiffres et clé conforme.
  - Un bénéficiaire supprimé ne peut plus être modifié ni supprimé une seconde fois.
- **Côté lecture** :
  - `BeneficiaryEventHandler` (groupe `beneficiary-projection`) projette les événements dans la table `Beneficiary` ;
  - `BeneficiaryQueryHandler` répond aux requêtes `GetAll`, `GetById` et `Search` (nom, prénom ou RIB).
- **Historique** : `GET /{id}/events` lit l'Event Store (`EventStore.readEvents`) et renvoie, pour chaque événement, sa séquence, son type, sa date et son contenu.
- **Erreurs** : un `GlobalExceptionHandler` traduit les erreurs métier en `400 {"error": ...}` et les ressources absentes en 404.

### 4.3 Service des virements (Q4)

- `TransferAggregate` contrôle :
  - le bénéficiaire, le RIB source et le type ;
  - un montant **strictement supérieur à 100 DH** ;
  - le solde, via la méthode **privée** `checkBalanceWithCoreBanking(rib, montant)` (solde simulé de 20 000 DH).
- **Création** : un virement `NORMAL` naît en `PENDING`. Un virement `INSTANT` reçoit immédiatement un second événement `TransferStatusChangedEvent` vers `EXECUTED`.
- **Changement d'état** : `ChangeTransferStatusCommand` est validée par `TransferStatus.canMoveTo`. Une transition interdite lève « Transition interdite : X -> Y ».
- **Existence du bénéficiaire** : le contrôleur de commandes la vérifie par une requête Axon `GetBeneficiaryByIdQuery`, envoyée par la `QueryGateway` et traitée par le service des bénéficiaires.
- **Côté lecture** : filtres par bénéficiaire et par état, tri par date décroissante.

### 4.4 Chatbot et MCP (Q5)

- **Serveurs MCP** : les deux services métier embarquent `spring-ai-starter-mcp-server-webmvc`.
  - Leurs classes `BeneficiaryMcpTools` et `TransferMcpTools` exposent des méthodes `@Tool`, enregistrées via `MethodToolCallbackProvider`.
  - Ces méthodes passent par la `QueryGateway` : l'assistant ne lit donc **que le modèle de lecture**.
- **Client MCP** : `chat-bot-service` ouvre une connexion SSE vers chaque serveur (URL fournies par config-service) et découvre les **7 outils**.
  - Ces outils sont donnés à un `ChatClient` Spring AI (`gpt-4o-mini`, température 0,2).
  - Le prompt système est en français. Il impose de répondre uniquement à partir des outils, de ne rien inventer, de désigner les bénéficiaires par leur nom et de rester en lecture seule.
- **Indisponibilité du modèle** : en cas d'erreur, l'API répond 503 avec un message neutre.
- **Secret** : la clé OpenAI provient de la variable `OPENAI_API_KEY`, renseignée dans un `.env` local exclu de Git.

### 4.5 Services techniques (Q6)

- **discovery-service** : Eureka. L'auto-préservation est désactivée pour l'environnement de développement.
- **config-service** : mode `native`, dépôt `classpath:/config-repo`.
  - `application.properties` est commun à tous les services : Eureka, Axon Server, sérialiseur **Jackson** pour les messages, les événements et le sérialiseur général.
  - Un fichier par service porte le reste : routes de la passerelle, H2, MCP, modèle OpenAI.
  - Chaque service conserve en local les paramètres Axon indispensables, en repli si le serveur de configuration est indisponible (voir §5.5).
- **gateway-service** : Spring Cloud Gateway **réactive** (`spring-cloud-starter-gateway-server-webflux`).
  - Routes `/api/beneficiaries/**`, `/api/transfers/**` et `/api/chat/**` vers des URI `lb://` résolues par Eureka.

### 4.6 Frontend Angular (Q7)

- Angular 21 : composants autonomes, signaux, `HttpClient` avec `fetch`, locale `fr-FR`.
- Un service `BankApiService` centralise les appels `/api/**`. En développement, `proxy.conf.json` les envoie vers la passerelle (:8888) ; en Docker, c'est Nginx qui les relaie vers `gateway-service`.
- **Cohérence à terme** : comme les projections sont asynchrones, l'interface rafraîchit les listes deux fois après chaque commande (0,8 s puis 3 s).
- Pages :
  - Bénéficiaires : CRUD et recherche ;
  - Virements : création, filtre par état, boutons de transition limités aux transitions autorisées, historique de l'Event Store ;
  - Assistant.
- L'interface est adaptée au mobile.

### 4.7 Docker, Compose et CI/CD (Q8)

- **Images** :
  - un `Dockerfile` par service Java (`eclipse-temurin:21-jre-alpine`, utilisateur non root) ;
  - un `Dockerfile` multi-étapes pour le frontend (build Node 22, puis Nginx 1.27).
- **`docker-compose.yml`** :
  - Axon Server 2024.2.4 et les 7 conteneurs applicatifs ;
  - des *healthchecks* sur `/actuator/health` et un ordre de démarrage fondé sur `depends_on: condition: service_healthy` ;
  - le frontend est exposé sur le port **4200**.
- **GitHub Actions** (`.github/workflows/ci.yml`) :
  - job `backend` : `mvn -B verify` et artefacts JAR ;
  - job `frontend` : `npm ci` puis `ng build` ;
  - job `docker` : `docker compose build` et, sur `main`, publication des images dans GHCR.

### 4.8 Sécurité (Q9)

La sécurité est **implémentée à la passerelle**, point d'entrée unique de l'application.

- **Authentification** :
  - `POST /api/auth/login` vérifie l'identifiant et le mot de passe avec un `UserDetailsRepositoryReactiveAuthenticationManager` ; les mots de passe sont stockés en **BCrypt** dans la configuration centralisée.
  - En cas de succès, la passerelle délivre un **jeton JWT signé** (HS256) contenant l'émetteur, l'utilisateur, la date d'expiration (8 h) et la revendication `roles`.
- **Validation des jetons** :
  - `gateway-service` est un *OAuth2 Resource Server* réactif (`spring-boot-starter-oauth2-resource-server`) ;
  - chaque requête est contrôlée : signature, émetteur `bank-gateway`, expiration ; la session est sans état (aucun cookie, pas de CSRF à gérer).
- **Contrôle d'accès par rôle** (`SecurityWebFilterChain`) :

| Action | USER | ADMIN |
|---|---|---|
| Consultation (bénéficiaires, virements, Event Store) | oui | oui |
| Créer un virement, utiliser l'assistant | oui | oui |
| Créer, modifier, supprimer un bénéficiaire | non (403) | oui |
| Changer l'état d'un virement | non (403) | oui |
| Endpoints d'administration `actuator` (hors `health`) | non | oui |

- **Frontend** :
  - page de connexion ;
  - `AuthService` (session en `sessionStorage`, contrôle de l'expiration) ;
  - intercepteur HTTP qui ajoute `Authorization: Bearer` et renvoie vers la connexion sur `401` ;
  - garde de routes ;
  - boutons d'administration masqués pour un client (le serveur reste seul juge).
- **Protection des communications internes** :
  - dans Docker Compose, les services métier n'exposent aucun port sur l'hôte : ils ne sont joignables que par le réseau interne, via la passerelle ;
  - le chatbot n'accède aux données que par des outils MCP en lecture seule.
- **Secrets** : `JWT_SECRET` et `OPENAI_API_KEY` proviennent de l'environnement (`.env` non versionné) ; la clé de signature doit faire au moins 32 octets, sinon la passerelle refuse de démarrer.

---

## 5. Tests et validation

### 5.1 Tests unitaires des agrégats

Les tests utilisent `AggregateTestFixture` d'Axon, plus des tests JUnit paramétrés pour la table des transitions. Sortie réelle de `mvn -B test` :

```
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0 -- in ma.enset.bank.common.enums.TransferStatusTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0 -- in ma.enset.bank.beneficiary.command.aggregates.BeneficiaryAggregateTest
[INFO] Tests run: 13, Failures: 0, Errors: 0, Skipped: 0 -- in ma.enset.bank.transfer.command.aggregates.TransferAggregateTest
[INFO] BUILD SUCCESS
```

Cas couverts :
- **Bénéficiaires** :
  - création valide ;
  - RIB de mauvaise longueur, non numérique ou avec une clé fausse ;
  - champs obligatoires ;
  - modification ;
  - suppression, puis refus d'une modification sur un bénéficiaire supprimé.
- **Virements** :
  - virement normal créé en PENDING ;
  - montant d'exactement 100 DH refusé, montant juste au-dessus accepté ;
  - solde insuffisant ;
  - RIB source invalide ;
  - virement instantané exécuté immédiatement ;
  - chaque transition autorisée depuis PENDING ;
  - refus de toute transition depuis un état final et du retour à PENDING (tests paramétrés).

### 5.2 Test de bout en bout via la passerelle

Le script `scripts/smoke-test.py` enchaîne 21 vérifications HTTP réelles sur la passerelle : 8 contrôles de sécurité puis 13 contrôles métier. Sortie sur la pile Docker Compose :

```
[OK] Acces sans jeton refuse -> 401
[OK] Mauvais mot de passe refuse -> 401 {'error': 'Identifiant ou mot de passe incorrect'}
[OK] Connexion du client -> 200
[OK] Client : consultation autorisee -> 200
[OK] Client : creation de beneficiaire interdite -> 403
[OK] Jeton falsifie refuse -> 401
[OK] Connexion de l'administrateur -> 200
[OK] Creation d'un beneficiaire valide -> 201
[OK] Projection du beneficiaire
[OK] RIB avec cle invalide refuse -> 400 {'error': 'RIB invalide : 24 chiffres attendus avec une clé valide'}
[OK] Montant de 100 DH refuse -> 400 {'error': 'Le montant doit être strictement supérieur à 100 DH'}
[OK] Solde insuffisant refuse -> 400 {'error': 'Solde insuffisant sur le compte débité'}
[OK] Beneficiaire inconnu refuse (requete Axon inter-services) -> 400 {'error': 'Bénéficiaire introuvable'}
[OK] Virement normal cree -> 201
[OK] Virement normal en attente
[OK] Virement instantane execute immediatement
[OK] Client : changement d'etat interdit -> 403
[OK] Transition PENDING -> EXECUTED -> 200
[OK] Transition EXECUTED -> CANCELED refusee -> 400 {'error': 'Transition interdite : EXECUTED -> CANCELED'}
[OK] Event Store : creation puis changement d'etat
[OK] Suppression du beneficiaire de test -> 200

21/21 verifications reussies
```

### 5.3 Déploiement Docker Compose

Sortie de `docker compose ps` pendant les tests :

```
SERVICE               STATUS
axonserver            Up 8 minutes
beneficiary-service   Up 7 minutes (healthy)
chat-bot-service      Up 6 minutes (healthy)
config-service        Up 7 minutes (healthy)
discovery-service     Up 8 minutes (healthy)
frontend              Up 5 minutes          0.0.0.0:4200->80/tcp
gateway-service       Up 7 minutes (healthy)  0.0.0.0:8888->8888/tcp
transfer-service      Up 7 minutes (healthy)
```

**Test de l'assistant dans Docker** : un appel authentifié à `POST localhost:4200/api/chat` (frontend Nginx → passerelle → chatbot → MCP) a répondu HTTP 200 en 12,7 s. La réponse donnait le nombre et le montant total des virements exécutés, conformes aux données présentes. `GET /api/chat/tools` liste bien 7 outils.

### 5.4 Captures d'écran

![Figure 5](screenshots/12-connexion-refusee.png)
*Figure 5. Page de connexion : mot de passe incorrect refusé par la passerelle.*

![Figure 6](screenshots/13-client-consultation.png)
*Figure 6. Profil client : bénéficiaires en lecture seule, gestion réservée à l'administrateur.*

![Figure 7](screenshots/02-beneficiaires-liste.png)
*Figure 7. Profil administrateur : liste des bénéficiaires (personne physique et morale), avec recherche et actions.*

![Figure 8](screenshots/03-beneficiaire-rib-invalide.png)
*Figure 8. Création refusée : le RIB saisi a une clé invalide (validation par la méthode privée simulée).*

![Figure 9](screenshots/04-virement-cree-en-attente.png)
*Figure 9. Virement normal créé, en attente (PENDING).*

![Figure 10](screenshots/04-virements-liste.png)
*Figure 10. Historique des virements avec badges d'état et filtre.*

![Figure 11](screenshots/05-virement-execute-event-store.png)
*Figure 11. Virement exécuté et ses événements lus depuis l'Event Store (création puis changement d'état).*

![Figure 12](screenshots/07-virement-rejete.png)
*Figure 12. Virement de 2 500 DH rejeté : `TransferCreatedEvent` (En attente) puis `TransferStatusChangedEvent` (Rejeté). Les actions disparaissent car l'état est final.*

![Figure 13](screenshots/06-assistant-mcp.png)
*Figure 13. Assistant conversationnel répondant à partir des outils MCP du côté lecture.*

![Figure 14](screenshots/08-eureka-services.png)
*Figure 14. Tableau de bord Eureka : passerelle, configuration, services métier et chatbot enregistrés.*

![Figure 15](screenshots/10-mobile-virements.png)
*Figure 15. Page des virements en affichage mobile.*

### 5.5 Problèmes rencontrés et solutions

| Problème | Cause | Solution |
|---|---|---|
| Commandes bloquées 60 s puis annulées | Axon Server `latest` incompatible avec le client | Version fixée à 2024.2.4, Axon Framework 4.11.3 |
| Les commandes réussies ne renvoyaient jamais de réponse | Sans config-service, Axon utilisait XStream, qui refusait les records (`ForbiddenClassException`) | Sérialiseur Jackson déclaré aussi localement dans chaque service (repli) |
| Message d'erreur préfixé par Axon | `CommandExecutionException` distante | Préfixe retiré dans `GlobalExceptionHandler` |
| Liste vide juste après une création | Projections asynchrones (cohérence à terme) | Double rafraîchissement côté frontend |
| Ports 8081 à 8083 et 8080 déjà occupés sur le poste | Autres conteneurs | Services sur 8201 à 8203, frontend sur 4200 |
| Commande expirée (`TimeoutException`) sous forte charge mémoire | Poste limité en RAM avec 8 conteneurs | Test rejoué avec succès ; en production, dimensionner la mémoire des conteneurs |

---

## 6. Bilan

### 6.1 Réponses aux questions de l'examen

| Question | Réponse apportée |
|---|---|
| Q1 | Projet Maven multi-modules, commits réguliers poussés, dépôt public, rapport avec captures. |
| Q2 | Architecture (Figure 1) et diagramme de classes global (Figure 2). |
| Q3 | `beneficiary-service` en CQRS/ES, RIB validé par `checkRibWithValidationService` (privée, simulée). |
| Q4 | `transfer-service` en CQRS/ES, montant > 100 DH, solde par `checkBalanceWithCoreBanking` (privée, simulée), transitions définies (Figure 4) et testées (§5.1, §5.2). |
| Q5 | `chat-bot-service` client MCP de 7 outils en lecture seule, exposés par les deux services. |
| Q6 | Eureka, Config natif, Gateway réactive avec routes `lb://`. |
| Q7 | Frontend Angular passant uniquement par la passerelle. |
| Q8 | Dockerfiles, `docker-compose.yml` avec *healthchecks*, pipeline GitHub Actions (tests, build, images GHCR). |
| Q9 | Sécurité réalisée : JWT et rôles à la passerelle, connexion Angular (§4.8) ; renforcement proposé pour la production (§6.2). |

### 6.2 Sécurité : réalisé et renforcement pour la production (Q9)

Le POC implémente déjà l'authentification JWT, le contrôle d'accès par rôle à la passerelle et l'isolement réseau des services (§4.8). Pour une mise en production, l'architecture cible est la suivante.

**1. Authentification : OAuth2 / OpenID Connect avec Keycloak**
- Un realm `bank` avec deux clients :
  - `bank-frontend` (public, *Authorization Code + PKCE*) ;
  - `chat-bot-service` (confidentiel, *Client Credentials*).
- Le frontend Angular authentifie l'utilisateur, conserve l'*access token* (JWT) en mémoire et l'ajoute via un intercepteur HTTP.

**2. Contrôle des jetons à la passerelle et dans chaque service**
- `gateway-service` devient un *OAuth2 Resource Server* réactif : il valide la signature JWT (JWKS de Keycloak), l'émetteur, l'audience et l'expiration, et rejette les requêtes anonymes.
- Le jeton est relayé (*token relay*).
- Chaque microservice reste lui-même *Resource Server* (défense en profondeur) : un appel qui contourne la passerelle est aussi refusé.

**3. Contrôle d'accès (RBAC et règles métier)**
- Rôles :
  - `USER` (déjà en place) : consulter, créer un virement ;
  - `AGENT` : exécuter, rejeter ou annuler un virement ;
  - `ADMIN` (déjà en place) : gestion complète.
- Mise en œuvre : `@PreAuthorize` sur les contrôleurs de commandes, et filtrage du modèle de lecture par identifiant client (claim `sub`).
- Les métadonnées des commandes Axon portent l'identité de l'utilisateur : l'agrégat peut vérifier l'appartenance, et l'Event Store devient un journal d'audit.

**4. Communications inter-services**
- TLS partout, et **mTLS** entre services : certificats émis par une PKI interne, ou maillage de services (Istio/Linkerd) en Kubernetes.
- **Axon Server** : TLS activé, contrôle d'accès avec jetons d'application par service et contexte dédié.
- **MCP** : le chatbot obtient un jeton *client credentials* avec un scope `mcp:read`. Les serveurs MCP n'acceptent que ce scope et n'exposent **aucun outil d'écriture**.
- Pour que l'assistant ne voie que les données de l'utilisateur, un *token exchange* peut propager son identité.
- Eureka et config-service ne sont pas exposés publiquement, et sont protégés par authentification.

**5. Secrets et durcissement**
- Les secrets (clé OpenAI, secrets clients Keycloak, mots de passe de base) sont stockés dans un coffre (Vault, ou secrets Kubernetes / GitHub Actions) et jamais dans Git. Dans ce POC, ils sont déjà isolés dans un `.env` ignoré.
- Valeurs chiffrées `{cipher}` côté config-service.
- Limitation de débit à la passerelle (`RequestRateLimiter`), en-têtes de sécurité, CORS restreint.
- Conteneurs non root (déjà en place), analyse des dépendances et des images dans la CI.
- Pour l'assistant :
  - garde-fous contre l'injection de prompt : outils en lecture seule, prompt système strict, validation des paramètres d'outils ;
  - journalisation des appels d'outils.

```mermaid
flowchart LR
  U[Utilisateur] -->|OIDC PKCE| KC[Keycloak]
  U -->|JWT| G[Gateway<br/>Resource Server]
  G -->|JWT relayé + mTLS| S[Services métier<br/>Resource Servers]
  C[Chatbot] -->|client credentials<br/>scope mcp:read| KC
  C -->|JWT + mTLS| S
  S -->|TLS + jeton| AX[(Axon Server)]
```

*Figure 16. Architecture de sécurité proposée.*

### 6.3 Limites

- Les projections de lecture sont en mémoire. En production, PostgreSQL et des *snapshots* d'agrégats seraient préférables.
- La validation du RIB et le solde sont simulés, conformément à l'énoncé. Le solde n'est pas débité réellement.
- Les tests d'intégration automatisés en CI se limitent aux tests unitaires. Le scénario de bout en bout est exécuté manuellement par script.
- Les comptes sont définis en configuration et la clé de signature est partagée (HS256) : un fournisseur d'identité (Keycloak, signature RS256) et le mTLS restent à mettre en place.

### 6.4 Perspectives

- Remplacer les comptes en configuration par Keycloak et ajouter le mTLS décrits en §6.2.
- Ajouter une saga pour orchestrer l'exécution réelle d'un virement (débit/crédit) avec compensation.
- Ajouter des tests d'intégration avec Testcontainers (Axon Server) dans la CI.
- Proposer le déploiement Kubernetes et l'observabilité (traces distribuées, métriques Prometheus).

### 6.5 Conclusion

Le POC répond aux questions Q1 à Q9 avec une solution fonctionnelle, testée et conteneurisée :
- **CQRS/ES** : il sépare clairement écriture et lecture et garde un historique complet et rejouable de chaque bénéficiaire et virement.
- **MCP** : il donne à un assistant conversationnel un accès contrôlé et en lecture seule à ces données, sans couplage direct aux bases.
- **Q9** : la sécurité est opérationnelle (JWT, rôles, isolement des services) et son renforcement pour la production est décrit (OAuth2/OIDC avec Keycloak, mTLS).
