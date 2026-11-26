# Journal IA — Kilasy

## C1 — Pénalité de retard

### Démarche et demandes adressées à l'IA

#### Étape 1 — Comprendre l'existant

**Ma demande** : « Analyse le projet et dis-moi où la note est calculée, et où le retard est déterminé. »

**Ce que l'IA a proposé / relevé** :

- La note sur 20 est calculée à **trois endroits différents** :
  - `SubmissionController.get` (détail d'une soumission) ;
  - `SubmissionController.grade` (correction) ;
  - `GradeReport.build` (relevé de notes).
- L'export CSV (`CsvExport`) recalcule la note une quatrième fois, et calcule le retard directement en SQL.
- Il existait déjà un risque de divergence : le CSV utilisait `Math.floor`, alors que la correction et le relevé utilisaient un arrondi classique (`Math.round` / `HALF_UP`).

**Ce que j'ai gardé** : cette analyse. Elle a confirmé qu'il fallait centraliser la règle plutôt que d'ajouter la pénalité à quatre endroits.

#### Étape 2 — Choisir une architecture

**Ma demande** : « Propose une implémentation minimale, robuste, et qui garantit que les trois sorties donnent la même note. »

**Proposition de l'IA** :

1. Créer une classe unique `GradeCalculator` avec trois responsabilités :
   - `lateDays(deadline, submittedAt)` : nombre de jours de retard entamés ;
   - `penaltyRate(lateDays)` : taux de pénalité plafonné à 50 % ;
   - `gradeOutOf20(rawPoints, maxPoints, deadline, submittedAt)` : note finale.
2. Calculer le retard à partir des **dates** :
   - `ChronoUnit.DAYS.between(deadline, submittedAt.toLocalDate())` ;
   - le jour de l'échéance entier compte comme à l'heure ;
   - un retard de 2 heures après la fin du jour d'échéance donne donc 1 jour entamé.
3. Appliquer la pénalité à la **note sur 20**, et non aux points bruts, conformément à la formulation « −10 % de la note ».
4. Utiliser `BigDecimal` avec un arrondi `HALF_UP` à **une décimale**, comme le faisaient déjà la correction et le relevé.
5. Faire appeler cette classe par `SubmissionController`, `GradeReport` et `CsvExport`.
6. Ajouter `lateDays` dans les réponses API et mentionner la pénalité dans l'email envoyé à l'étudiant.

**Ce que j'ai gardé** : l'ensemble de la proposition. Une seule source de vérité est le moyen le plus sûr de garantir l'égalité demandée entre les trois sorties.


#### Étape 3 — Implémenter

**Ma demande** : « Implémente cette solution dans le projet existant, sans réécrire l'application. »

**Fichiers créés / modifiés** :

| Fichier | Rôle |
|---|---|
| `src/main/java/hei/school/GradeCalculator.java` **(nouveau)** | Source unique de vérité : retard, taux de pénalité, note finale. |
| `src/main/java/hei/school/SubmissionController.java` | Utilise le calculateur pour la soumission, le détail, la correction et l'email. Ajout de `lateDays`. |
| `src/main/java/hei/school/GradeReport.java` | Le relevé utilise le même calcul et expose `lateDays`. |
| `src/main/java/hei/school/CsvExport.java` | L'export utilise le même calcul et le même arrondi. |
| `README.md` | Documentation de la règle métier. |

**Ce qui n'a pas été modifié** :

- `schema.sql` et `data.sql` : aucune colonne ajoutée, la pénalité est calculée à la volée à partir de `deadline` et `submitted_at`.
- Aucune réécriture des contrôleurs ou des requêtes existantes : seuls les points de calcul ont été remplacés.

#### Étape 4 — Vérifier les trois sorties

**Ma demande** : « Vérifie que la correction, le relevé et l'export CSV affichent la même note pour une même soumission en retard. »

**Ce que l'IA a proposé** :

- Utiliser les données de démo, qui contiennent déjà des retards de 1, 3 et 8 jours.
- Comparer :
  - `GET /submissions/{id}` (correction / détail) ;
  - `GET /students/{id}/transcript` (relevé) ;
  - `GET /exports/grades.csv` (export).
- Tester aussi `PUT /submissions/{id}/grade` pour vérifier le retour de la correction et l'email.
- Lancer la nouvelle version sur un **autre port (8081)** pour ne pas arrêter l'instance déjà en cours sur le port 8080.

**Point de vigilance rencontré** : la première vérification a interrogé le port 8080, qui faisait tourner **l'ancienne version** de l'application. Les notes n'étaient pas pénalisées et le champ `lateDays` était absent. J'ai donc lancé la nouvelle version sur le port 8081 et refait les tests. C'est un point important : après un changement, il faut redémarrer l'application pour charger les nouvelles classes.

**Résultats obtenus** :

| Soumission | Retard | Correction | Relevé | CSV |
|---|---:|---:|---:|---:|
| n°1 — Alice | à l'heure | 16,0 | 16,0 | 16,0 |
| n°2 — Bob | 1 jour | 14,4 | 14,4 | 14,4 |
| n°3 — Clara | 3 jours | 11,2 | 11,2 | 11,2 |
| n°4 — David | 8 jours | 8,0 | 8,0 | 8,0 |
| n°10 — David (30/40) | 2 jours | 12,0 | 12,0 | 12,0 |

Les valeurs sont identiques dans les trois sorties. Les soumissions à l'heure (par exemple Alice, 16,0 ; ou Clara sur « Pile et file », 14,0) ne sont pas pénalisées.

**Vérification de l'email** : après `PUT /submissions/4/grade`, l'email reçu dans Mailpit affiche bien `8.0/20` et mentionne « pénalité de retard de 50 % (8 jour(s) de retard) ».

**Vérification de la borne négative** : les points négatifs sont refusés à la saisie (`points < 0` → 400), la pénalité est plafonnée à 50 % et le calculateur borne le résultat à 0 avec `grade.max(BigDecimal.ZERO)`.

---

## C2 — Notification par SMS

### Demande du client

Lorsqu'un enseignant publie une note, l'étudiant doit recevoir l'email comme avant **et** un SMS au numéro enregistré sur son profil. Le fournisseur SMS n'est pas encore choisi : il est simulé par un message dans les logs. Un échec du SMS ne doit pas empêcher la publication de la note. Changer de fournisseur plus tard ne doit pas obliger à modifier le code de notation.

### Étape 1 — Isoler le fournisseur derrière une interface

**Ma demande** : « Propose une solution pour envoyer un SMS sans coupler le code de notation à un fournisseur précis. »

**Proposition de l'IA** :

- Créer une interface `SmsSender` (le port) avec `send(phoneNumber, message)`.
- Créer une implémentation `LogSmsSender` (l'adaptateur simulé) qui écrit `[SMS] ...` dans les logs.
- Sélectionner l'implémentation par configuration (`kilasy.sms.provider=log`), avec `@ConditionalOnProperty`.
- Injecter `SmsSender` dans `SubmissionController`, jamais l'implémentation concrète.

**Ce que j'ai gardé** : l'interface et l'injection par le port. Le code de notation ne connaît que `SmsSender`.

### Étape 2 — Envoyer le SMS sans bloquer la note

**Ma demande** : « Fais en sorte que l'échec du SMS ne remette pas en cause la note. »

**Proposition de l'IA** :

- Enregistrer la note en base avant toute notification.
- Envoyer l'email d'abord, comme avant.
- Envoyer le SMS dans un `try/catch` : en cas d'échec, logger l'erreur et continuer.
- Ajouter `smsSent` dans la réponse pour savoir si le SMS est parti.

**Ce que j'ai gardé** : cet ordre et le `try/catch`. La note est déjà publiée quand le SMS est tenté ; une panne du fournisseur ne peut donc pas l'effacer.

### Étape 3 — Simuler la panne

**Ma demande** : « Comment tester le critère “si le SMS échoue, la note reste publiée” ? »

**Proposition de l'IA** :

- Ajouter une propriété `kilasy.sms.simulate-failure` (fausse par défaut) qui fait lever une exception dans `LogSmsSender`.
- Lancer l'application avec cette propriété à `true`, publier une note et vérifier que la réponse reste un succès, que la note est bien dans le relevé et le CSV, et que l'email est parti.

**Ce que j'ai gardé** : la propriété de simulation, plutôt que de modifier le code temporairement ou de mocker un fournisseur.

### Fichiers créés / modifiés

| Fichier | Rôle |
|---|---|
| `src/main/java/hei/school/SmsSender.java` **(nouveau)** | Port d'envoi de SMS ; le code de notation dépend de cette interface. |
| `src/main/java/hei/school/LogSmsSender.java` **(nouveau)** | Adaptateur simulé : écrit `[SMS] ...` dans les logs ; peut lever une exception pour tester la panne. |
| `src/main/java/hei/school/SubmissionController.java` | Injecte `SmsSender`, envoie le SMS après l'email, capture les erreurs et expose `smsSent`. |
| `src/main/resources/application.properties` | Sélection du fournisseur (`kilasy.sms.provider=log`) et simulation de panne. |
| `README.md` | Documentation du fonctionnement et du test de panne. |
| `Journal_IA.md` | Ce journal. |

**Ce qui n'a pas été modifié** : `GradeCalculator`, `GradeReport`, `CsvExport`, `schema.sql`, `data.sql`. La note et sa publication restent inchangées.

### Vérifications

- **Envoi normal** : `PUT /submissions/2/grade` avec 16 points → note 14,4 ; `smsSent=true` ; log `[SMS] +261 34 00 000 02 : Votre note pour « Tri à bulles » est disponible : 14,4/20.` ; email reçu dans Mailpit.
- **Panne simulée** : application lancée avec `kilasy.sms.simulate-failure=true`, `PUT /submissions/3/grade` avec 16 points → note 11,2 ; `smsSent=false` ; erreur `[SMS] Échec de l'envoi...` dans les logs ; `GET /submissions/3`, le relevé et le CSV affichent toujours 11,2 ; l'email est bien reçu.
- **Conclusion** : l'échec du SMS est isolé ; la note reste publiée.

### Arbitrages

| Proposition / piste | Décision | Raison |
|---|---|---|
| Interface `SmsSender` + implémentation `LogSmsSender` | **Gardé** | Isole le fournisseur et permet d'en changer sans toucher à la notation. |
| Sélection du fournisseur par `kilasy.sms.provider` | **Gardé** | Un futur fournisseur s'ajoute par configuration. |
| Envoyer l'email avant le SMS | **Gardé** | L'email part même si le SMS échoue. |
| `try/catch` autour du SMS | **Gardé** | La note est déjà en base ; l'échec ne doit pas produire une erreur 500. |
| Ajouter `smsSent` à la réponse | **Gardé** | Rend l'échec observable sans bloquer la note. |
| Propriété `simulate-failure` | **Gardé** | Permet de tester la panne sans modifier le code. |
| Stocker le statut SMS en base | **Refusé** | Donnée d'exploitation, non nécessaire à la note ; les logs suffisent. |
| Refactoriser aussi l'email dans un service de notification | **Refusé pour C2** | Trop de changement pour la demande ; l'email fonctionne déjà. |
| Utiliser un vrai SDK SMS | **Refusé** | Le fournisseur n'est pas choisi ; le client demande une simulation. |

### Commit

`C2` — commit et push sur `main`.
