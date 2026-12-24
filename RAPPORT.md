# Compte rendu • Services web avec Spring Boot (TP 2 à 5)

## Objectif

Le TP2 expose un catalogue avec Spring Data REST. Le scénario des TP3 à 5 suit un même compte à travers trois interfaces. Un virement est saisi avec GraphQL, le client gRPC consulte le débit puis enregistre des versements et le client SOAP contrôle le solde final.

## Architecture

```mermaid
flowchart TD
    R[Swagger UI ou Postman] -->|HTTP HAL| S[Spring Data REST]
    S --> H
    A[GraphiQL] -->|HTTP JSON| B[BankGraphql]
    C[Client gRPC] -->|HTTP/2 Protobuf| D[BankGrpc]
    E[Client JAX-WS ou SoapUI] -->|HTTP XML| F[BankSoap]
    B & D & F --> G[Bank]
    G --> H[Spring Data JPA]
    H --> I[(H2)]
```

Un client peut détenir plusieurs comptes. Chaque mouvement désigne un seul compte et un utilisateur. Dans ce modèle simplifié, les utilisateurs sont des clients. Le service associe chaque versement au titulaire et les deux écritures d'un virement au même auteur déclaré.

## TP2 • Catalogue et relations entre ressources

Spring Data REST publie deux dépôts JPA annotés. Les articles et les catégories utilisent leurs propres tables dans la même base H2 que les comptes. Le client suit les liens HAL de chaque ressource pour retrouver ses associations.

La liste paginée utilise la projection `articleDTO`. Les champs `desc`, `quant` et `cat` correspondent à la description, à la quantité et au nom de la catégorie. Pour un article sans catégorie, `cat` vaut `null`. La consultation individuelle renvoie les propriétés complètes sauf si le client demande explicitement la projection.

Le [scénario HTTP](examples/catalogue.http) crée une catégorie et un article séparément. Un PUT de type `text/uri-list` associe les deux ressources. Une nouvelle lecture de la projection permet de vérifier la relation. Le test automatisé renomme ensuite la catégorie et vérifie que le lien de l'article reflète ce changement.

## TP3 • Débit et crédit atomiques

Le schéma GraphQL expose cinq requêtes et trois mutations. La sélection des champs permet, par exemple, de demander uniquement le RIB et le solde de chaque compte d'un client. La mutation de virement renvoie les deux écritures correspondantes.

Pour vérifier l'atomicité, le test bloque RIB2 via SOAP puis tente de transférer 25,50 MAD depuis RIB1. Le service prépare le débit avant de détecter le blocage au crédit. L'exception annule la transaction JPA. Une fois RIB2 débloqué, le même virement réussit. La lecture gRPC trouve 974,50 MAD et l'historique final ne contient qu'un débit. Un second débit aurait laissé 949 MAD.

## TP4 • Quatre modes de communication

| Mode | Requête | Réponse | Usage |
|---|---|---|---|
| Unaire | Un RIB | Un solde | Consulter un compte |
| Flux serveur | Un RIB | Zéro à plusieurs mouvements | Parcourir un historique |
| Flux client | Plusieurs versements | Un solde final | Valider un lot à sa clôture |
| Bidirectionnel | Plusieurs versements | Un solde par versement | Suivre chaque validation |

Le test envoie aussi un lot de deux versements de 100 et −1 centimes. Le second est invalide. Le premier est annulé avec lui. En mode bidirectionnel, chaque message déclenche sa propre transaction.

## TP5 • Contrat WSDL

Apache CXF publie les opérations JAX-WS sous `/soap/bank`. Le WSDL décrit les opérations, les types XML et l'adresse du service. Une copie locale permet à Maven de générer les classes Java du client avant le démarrage du serveur. Le client utilise le port BankPort pour appeler les opérations sans construire lui-même les enveloppes SOAP.

## Suivi du compte RIB1

| Étape du test d'intégration | Solde en MAD |
|---|---:|
| Ouverture | 1 000,00 |
| Virement refusé | 1 000,00 |
| Virement accepté | 974,50 |
| Lot de 1 et 2 MAD | 977,50 |
| Lot rejeté | 977,50 |
| Premier versement en direct | 977,60 |
| Second versement en direct | 977,80 |

Le test vérifie finalement 977,80 MAD en SOAP et en GraphQL. Les cinq écritures se répartissent entre un débit et quatre crédits. Les trois interfaces s'appuient sur les mêmes règles de validation et la même base.

## Limites

Ce TP adapte les sujets des TP4 et TP5 au domaine bancaire. Il traite la génération du client SOAP avec Maven. La génération par le plugin IntelliJ Ultimate reste une manipulation distincte. H2 réinitialise les données à chaque démarrage et les échanges locaux ne sont pas authentifiés.
