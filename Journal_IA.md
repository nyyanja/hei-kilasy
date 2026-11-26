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

---

## C3 — Exercices minutés

**Modèle IA utilisé :** DeepSeek V4.1 Flash Free

**Demande reçue le :** 26/11/2026 à 23:01

**Temps passé :** environ 10 minutes

### La demande

Certains exercices doivent devenir minutés. L'enseignant fixe une durée en minutes, le décompte démarre quand l'étudiant ouvre l'exercice, et la soumission doit arriver avant la fin. Un exercice peut avoir une durée, une échéance, ou les deux. S'il a les deux, la pénalité de retard de C1 continue de s'appliquer par rapport à l'échéance. Une soumission hors temps doit être refusée en HTTP 422 avec un message compréhensible. Le relevé doit montrer le temps utilisé, et les exercices sans durée doivent continuer à fonctionner comme avant.

### Ce que j'ai regardé en premier

J'ai commencé par chercher partout où l'échéance apparaît. Elle est dans le schéma SQL, dans les données de démo, dans `Exercise` et `ExerciseController` (création, liste, détail), dans `SubmissionController` (soumission, détail, correction), dans `GradeCalculator`, dans `GradeReport` et dans `CsvExport`. C'est beaucoup d'endroits, mais c'est logique : l'échéance est lue à chaque fois qu'on affiche une soumission ou qu'on recalcule une note. Pour rendre la durée possible, il fallait accepter une échéance absente partout, sinon les exercices uniquement minutés plantaient.

### Ce que j'ai demandé à l'IA

Je voulais une solution minimale, sans réécrire l'application. L'IA a proposé :

- une colonne `duration_minutes` nullable sur `exercise`, et une échéance devenue nullable ;
- une table `exercise_start` avec une ligne par couple (exercice, étudiant), pour ne pas mélanger le démarrage avec la soumission ;
- un point d'entrée `POST /exercises/{id}/start`, idempotent : rouvrir l'exercice ne relance pas le décompte ;
- le contrôle du temps dans la soumission, avant l'insertion, avec un 422 explicite ;
- le calcul du temps utilisé à la lecture, à partir de `started_at` et `submitted_at`.

J'ai gardé cette approche. Elle ajoute une petite table, mais elle évite de stocker un temps utilisé qui deviendrait faux si la durée changeait, et elle garde le calcul à un seul endroit.

### Ce que j'ai écarté

- **Stocker le temps utilisé dans `submission`** : non. C'est une conséquence de `started_at` et `submitted_at` ; le dupliquer créerait deux vérités.
- **Ajouter une colonne au CSV** : non. Le critère parle du relevé, et je ne voulais pas changer le format attendu par le secrétariat.
- **Mettre la durée dans `GradeCalculator`** : non. La durée et la pénalité de retard sont deux règles différentes. Le calculateur continue de ne connaître que l'échéance ; il accepte simplement `null` pour dire « pas d'échéance ».
- **Un vrai chronomètre côté serveur avec une tâche planifiée** : non. Le contrôle au moment de la soumission suffit, et ça évite un état intermédiaire à maintenir.

### Les fichiers touchés

| Fichier | Pourquoi |
|---|---|
| `src/main/resources/schema.sql` | `deadline` devient nullable, ajout de `duration_minutes`, création de `exercise_start`, et `ALTER TABLE` idempotents pour les bases déjà existantes. |
| `src/main/resources/data.sql` | Deux exercices de démo : un minuté sans échéance (30 min) et un avec durée + échéance (45 min). |
| `src/main/java/hei/school/Exercise.java` | Champ `durationMinutes`. |
| `src/main/java/hei/school/ExerciseController.java` | Création avec durée, lecture tolérante à l'échéance absente, et `POST /exercises/{id}/start`. |
| `src/main/java/hei/school/SubmissionController.java` | Vérifie le démarrage et la fin du temps avant d'insérer, renvoie 422, expose le temps utilisé. |
| `src/main/java/hei/school/GradeCalculator.java` | Une échéance `null` ne produit aucune pénalité. |
| `src/main/java/hei/school/GradeReport.java` | Relevé tolérant à l'échéance absente, avec durée et temps utilisé pour les exercices minutés. |
| `src/main/java/hei/school/CsvExport.java` | Export tolérant à l'échéance absente. |
| `README.md` | Documentation de l'API et des règles. |
| `Journal_IA.md` | Cette partie. |

### Les vérifications

J'ai reparti d'une base propre (`docker compose down -v` puis `up -d`) pour être sûr que le schéma neuf était bien appliqué, puis j'ai lancé l'application sur le port 8083.

| Scénario | Résultat |
|---|---|
| `POST /exercises/6/start` (30 min, sans échéance) | 201, `startedAt` et `endsAt` renvoyés. |
| Deuxième `start` | 200, `alreadyStarted=true`, même `startedAt`. |
| Soumission dans les temps | 201, `timeUsedSeconds=2`, `timeUsedMinutes=0,0`. |
| Correction | 16,0/20, `smsSent=true`. |
| Relevé | Durée 30, temps utilisé, note 16,0. |
| CSV | Échéance vide, note 16,0. |
| `start` après soumission | 409. |
| `start` sur un exercice sans durée | 400 « Cet exercice n'est pas minuté ». |
| Soumission d'un exercice sans durée, sans `start` | 201, comme avant. |
| Décompte écoulé (départ vieilli de 2 h) | 422 « Le temps imparti est écoulé : la soumission est refusée. », aucune soumission créée. |
| Exercice minuté + échéance dépassée (60 min, échéance 20/11, 6 jours de retard) | 8,0/20 : 16 brut, pénalité 50 %. |
| Régression C1 | Bob 14,4 ; Clara 11,2 ; David 8,0 ; Felix 16,0. |

La dernière ligne est importante : la durée n'a pas cassé la pénalité de retard. Le calcul de C1 est toujours le même, et les exercices sans durée donnent exactement les mêmes notes qu'avant.

### Les arbitrages

| Proposition / piste | Décision | Raison |
|---|---|---|
| `duration_minutes` nullable + échéance nullable | **Gardé** | C'est la seule façon de représenter « durée, échéance, ou les deux ». |
| Table `exercise_start` séparée | **Gardé** | Une ligne par étudiant et par exercice, sans toucher à `submission`. |
| `start` idempotent | **Gardé** | Rouvrir l'exercice ne doit pas offrir un nouveau temps. |
| Contrôle avant l'insertion de la soumission | **Gardé** | Aucune soumission hors temps n'est créée, même partiellement. |
| 422 avec message explicite | **Gardé** | C'est le critère du client. |
| `GradeCalculator` tolérant à `deadline == null` | **Gardé** | Sinon les exercices uniquement minutés plantent au calcul. |
| Temps utilisé calculé à la lecture | **Gardé** | Pas de donnée dupliquée, pas de temps faux si la durée change. |
| Temps utilisé dans le CSV | **Refusé** | Le critère ne le demande pas ; le format du secrétariat reste stable. |
| Stocker le temps utilisé dans `submission` | **Refusé** | Deux sources de vérité pour la même information. |
| Mettre la durée dans `GradeCalculator` | **Refusé** | La durée et la pénalité sont deux règles distinctes. |
| Tâche planifiée pour fermer l'exercice | **Refusé** | Le contrôle à la soumission suffit et reste simple. |

### Le commit

`C3` — commit et push sur `main`.