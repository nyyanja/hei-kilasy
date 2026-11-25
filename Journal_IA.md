# Journal IA — C1 : pénalité de retard
##  Démarche et demandes adressées à l'IA

### Étape 1 — Comprendre l'existant

**Ma demande** : « Analyse le projet et dis-moi où la note est calculée, et où le retard est déterminé. »

**Ce que l'IA a proposé / relevé** :

- La note sur 20 est calculée à **trois endroits différents** :
  - `SubmissionController.get` (détail d'une soumission) ;
  - `SubmissionController.grade` (correction) ;
  - `GradeReport.build` (relevé de notes).
- L'export CSV (`CsvExport`) recalcule la note une quatrième fois, et calcule le retard directement en SQL.
- Il existait déjà un risque de divergence : le CSV utilisait `Math.floor`, alors que la correction et le relevé utilisaient un arrondi classique (`Math.round` / `HALF_UP`).

**Ce que j'ai gardé** : cette analyse. Elle a confirmé qu'il fallait centraliser la règle plutôt que d'ajouter la pénalité à quatre endroits.

### Étape 2 — Choisir une architecture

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


### Étape 3 — Implémenter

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

### Étape 4 — Vérifier les trois sorties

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
