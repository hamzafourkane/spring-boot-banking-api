# Services web avec Spring Boot : REST, GraphQL, gRPC et SOAP

Cette application Spring Boot associe un catalogue d’articles à un service de gestion bancaire. Spring Data REST expose les articles et leurs catégories. Les API bancaires REST, GraphQL, gRPC et SOAP partagent les mêmes comptes et appliquent les mêmes règles de gestion.

Un virement effectué via GraphQL apparaît dans l’historique consulté avec gRPC. Le client SOAP peut ensuite lire le solde actualisé du compte.

La [documentation technique](RAPPORT.md) présente les modèles de données, les règles transactionnelles et les scénarios de vérification.

## Architecture

| Interface | Usage | Contrat |
|---|---|---|
| REST | Gérer les clients, comptes et virements ainsi que les articles et catégories | [Swagger UI](http://127.0.0.1:8080/docs-ui) |
| GraphQL | Consulter les clients et leurs comptes, effectuer des virements | [Schéma GraphQL](src/main/resources/graphql/schema.graphqls) |
| gRPC | Consulter un solde, parcourir un historique et traiter des versements en flux | [Définition Protobuf](src/main/proto/bank.proto) |
| SOAP | Créer, consulter, modifier et supprimer des comptes | [Contrat WSDL](src/main/resources/wsdl/bank.wsdl) |

Seuls les dépôts du catalogue sont exposés par Spring Data REST. Les quatre interfaces bancaires délèguent les opérations au [service métier Bank](src/main/java/ma/bank/Bank.java). Spring Data JPA assure la persistance dans H2. Le débit et le crédit d’un virement partagent une transaction. Si le compte destinataire est bloqué, le débit est annulé. Les deux comptes doivent être ouverts et distincts. Le solde de départ doit être strictement supérieur au montant transféré.

Le modèle distingue les clients des agents. L’utilisateur `guichet` peut enregistrer un virement sans détenir de compte. Chaque identité client et chaque nom d’utilisateur sont uniques. La suppression d’un client est refusée tant qu’il possède un compte ou figure dans l’historique.

## Installation

Avec Git et un JDK 17 ou 21, cloner le dépôt puis ouvrir le dossier du projet.

```shell
git clone https://github.com/hamzafourkane/spring-boot-rest-graphql-grpc-soap.git
cd spring-boot-rest-graphql-grpc-soap
```

Le wrapper Maven télécharge les dépendances au premier lancement. Sous Windows, exécuter les commandes suivantes dans PowerShell.

```powershell
.\mvnw.cmd clean package
java -jar target\bank-service-1.0.0.jar
```

Sous Linux ou macOS, utiliser `./mvnw clean package` puis `java -jar target/bank-service-1.0.0.jar`.

Dans IntelliJ IDEA, ouvrir le fichier `pom.xml` comme projet Maven, lancer `generate-sources` puis exécuter `BankApplication`. Choisir une seule méthode de démarrage. Arrêter le serveur avec Ctrl+C.

H2 fonctionne en mémoire. À chaque démarrage, Amina (`C1`, `amina`) possède 1 000 MAD sur `RIB1` et Omar (`C2`, `omar`) possède 500 MAD sur `RIB2`. Les soldes initiaux ne créent aucun mouvement. Toute modification disparaît à l'arrêt.

## REST : services bancaires

Ouvrir [Swagger UI](http://127.0.0.1:8080/docs-ui) ou importer [le contrat OpenAPI](http://127.0.0.1:8080/api-docs) dans Postman. Les [requêtes HTTP](examples/banque.http) illustrent les dix opérations.

| Ressource | Consultation | Écriture |
|---|---|---|
| Clients | `GET /api/rest/customer/all`, `GET /api/rest/customer?identity=C1` | `POST /api/rest/customer/create`, `PUT /api/rest/customer/update/{identityRef}`, `DELETE /api/rest/customer/delete/{identityRef}` |
| Comptes | `GET /api/rest/bank/all`, `GET /api/rest/bank?rib=RIB1` | `POST /api/rest/bank/create` |
| Transactions | `GET /api/rest/transaction?rib=RIB1` | `POST /api/rest/transaction/create` |

Les dates facultatives `dateFrom` et `dateTo` délimitent une période inclusive. Une création réussie renvoie le statut 201. Une demande invalide ou une opération refusée renvoie le statut 400 avec les champs `message` et `details`.

## Vérification avec les quatre interfaces

Ce scénario et les exemples de virement des sections suivantes partent chacun des données initiales. Redémarrer le serveur entre les deux parcours pour réinitialiser H2.

1. Exécuter les [requêtes REST](examples/banque.http). Le compte `RIB10` passe de 100 à 80 MAD.
2. Envoyer [le virement SOAP](examples/transfer.xml) à `http://127.0.0.1:8080/soap/bank`. Le solde passe à 69,50 MAD.
3. Dans Postman, importer [banking.proto](src/main/proto/banking.proto) et appeler `BankService.addWirerTransfer` sur `127.0.0.1:9090` sans TLS avec `{"ribFrom":"RIB10","ribTo":"RIB2","amount":4.50,"username":"guichet"}`.
4. Dans [GraphiQL](http://127.0.0.1:8080/graphiql), exécuter `{ bankAccountByRib(rib:"RIB10") { amount } }`. Le solde attendu est de **65 MAD**.

## Spring Data REST : gestion du catalogue

Après le démarrage, ouvrir [Swagger UI](http://127.0.0.1:8080/docs-ui) ou utiliser les [requêtes HTTP](examples/catalogue.http) dans un client compatible. Le contrat OpenAPI est disponible en [JSON](http://127.0.0.1:8080/api-docs) et en [YAML](http://127.0.0.1:8080/api-docs.yaml).

1. Consulter les [cinq articles](http://127.0.0.1:8080/ecommerce) et les [trois catégories](http://127.0.0.1:8080/categories). Comparer [l'article complet](http://127.0.0.1:8080/ecommerce/1) avec [sa projection](http://127.0.0.1:8080/ecommerce/1?projection=articleDTO).
2. Rechercher les [articles de CATEGORIE_1](http://127.0.0.1:8080/ecommerce/search/byCategorie?categorie=CATEGORIE_1). Les articles 1 et 2 sont attendus.
3. Envoyer un POST sur `/categories` avec `{"categorie":"ACCESSOIRES"}`, puis un POST sur `/ecommerce` avec `{"description":"Clavier","price":150,"quantity":4}`. Relever les deux URL dans les en-têtes `Location`.
4. Envoyer un PUT sur l'URL de l'article suivie de `/categorie`. Choisir le type `text/uri-list` et saisir l'URL de la catégorie dans le corps, sans guillemets. Sur une base neuve, la cible est `/ecommerce/6/categorie` et le corps est `http://127.0.0.1:8080/categories/4`.
5. Vérifier que `GET /ecommerce/6?projection=articleDTO` renvoie `"cat": "ACCESSOIRES"`. Pour nettoyer les données, supprimer l'article avant sa catégorie.

La console H2 est facultative. Pour l'activer localement, ajouter `--spring.profiles.active=console` à la commande de lancement du JAR. Ouvrir [la console](http://127.0.0.1:8080/h2) avec l'URL JDBC `jdbc:h2:mem:bank`, l'utilisateur `sa` et un mot de passe vide.

## GraphQL : gestion des clients et des virements

GraphiQL utilise les fichiers locaux de React 18.3.1, GraphiQL 3.8.3 et du plugin Explorer 3.2.5. Après une mise à jour, redémarrer le serveur puis recharger avec Ctrl+F5. La requête Comptes est proposée à la première ouverture. Utiliser Ctrl+Entrée pour exécuter la requête active.

Ouvrir [GraphiQL](http://127.0.0.1:8080/graphiql) et coller [les opérations](examples/demo.graphql). Sélectionner une opération à la fois avec le bouton de lecture. Le point d'accès HTTP est `POST /graphql`.

1. Exécuter `Clients` pour retrouver les comptes de chaque titulaire.
2. Exécuter `NouveauClient` puis `NouveauCompte` pour créer le compte de Salma.
3. Lancer `Virement` une seule fois. Vérifier les soldes de 974,50 et 525,50 MAD avec `Comptes`.
4. Exécuter `Historique`. Les bornes facultatives au format AAAA-MM-JJ sont incluses.
5. Lancer `SoldeInsuffisant` et vérifier le message dans `errors` puis les soldes inchangés.

La mutation `addWirerTransfer` exécute le débit et le crédit dans une même transaction. Le service utilise le type Java `BigDecimal` pour les calculs monétaires et accepte les montants comportant au maximum deux décimales.

## gRPC : consultation des soldes et traitement des versements en flux

Le service `BankService` défini dans [banking.proto](src/main/proto/banking.proto) expose dix opérations unaires. Il gère les clients, les comptes, les virements et l’historique. Son champ `amount` est exprimé en **MAD**. Pour changer le port des deux services au démarrage, utiliser par exemple `--grpc.server.port=4444`.

Le service `bank.Banking` conserve les quatre modes de communication. Dans Postman, créer une requête gRPC vers `127.0.0.1:9090` sans TLS. Importer [bank.proto](src/main/proto/bank.proto) et sélectionner le service `bank.Banking`. Le champ `cents` est exprimé en **centimes**.

| Méthode | Mode | Messages à envoyer | Résultat après le virement |
|---|---|---|---|
| Balance | Unaire | `{"rib":"RIB1"}` | 97450 |
| History | Flux serveur | `{"rib":"RIB1"}` | Un débit de 2550 |
| DepositBatch | Flux client | `{"rib":"RIB1","cents":100}` puis `{"rib":"RIB1","cents":200}` | 97750 après fermeture du flux |
| LiveDeposits | Bidirectionnel | `{"rib":"RIB1","cents":10}` puis `{"rib":"RIB1","cents":20}` | 97760 puis 97780 |

Un lot accepte de 1 à 1 000 versements sur un même compte. Une erreur annule le lot entier. En mode bidirectionnel, chaque versement est validé indépendamment. Relancer History pour obtenir les cinq mouvements.

## SOAP : gestion des comptes avec JAX-WS

Le [contrat SOAP](http://127.0.0.1:8080/api/soap/BankService?wsdl) expose la gestion des clients et des comptes, les virements et la consultation de l’historique. L’adresse initiale `/soap/bank` reste disponible.

Dans SoapUI, créer un projet SOAP et importer [le WSDL](http://127.0.0.1:8080/soap/bank?wsdl). Tester `listAccounts` puis `getAccount` avec [cet exemple XML](examples/getAccount.xml). Après le parcours précédent, le compte RIB1 affiche 977,80 MAD.

Pour tester les autres opérations, appeler `createAccount` avec RIB4, C1 et 0, puis `updateStatus` avec RIB4 et BLOCKED. Vérifier le changement dans GraphiQL, puis appeler `deleteAccount` pour RIB4. Un compte avec un solde non nul ou un historique ne peut pas être supprimé. Les statuts sont OPENED, BLOCKED et CLOSED. La fermeture est définitive et exige un solde nul.

## Tests d’intégration

[ConnectorTest](src/test/java/ma/bank/ConnectorTest.java) vérifie la cohérence des soldes entre les quatre interfaces, la validation des requêtes et le refus d’un virement égal au solde disponible.

[CatalogTest](src/test/java/ma/bank/CatalogTest.java) couvre les projections, la recherche, les associations, la suppression et la documentation du catalogue.

La commande `.\mvnw.cmd test` exécute les tests sur des ports temporaires. [BankTest](src/test/java/ma/bank/BankTest.java) sert aussi d'exemple de client Java pour les quatre modes gRPC. Le test de virement bloque d'abord le destinataire et vérifie que la tentative refusée ne laisse aucun débit.

[SoapClientTest](src/test/java/ma/bank/SoapClientTest.java) vérifie le cycle de vie d’un compte avec le client JAX-WS généré.

Maven génère le client SOAP avec `jaxws-maven-plugin` à partir du contrat local dans `src/main/resources/wsdl`. Le test du contrat exporte le WSDL courant dans `target/bank.wsdl`. Après modification de l'interface SOAP, comparer les deux contrats avant de remplacer le fichier local et de relancer la compilation.

## Environnement local

L’application fonctionne en local sans authentification ni TLS. Le nom d'utilisateur identifie l'auteur déclaré du virement. Utiliser uniquement des données fictives.
