# Journal IA — C1 : pénalité de retard

**Projet** : Kilasy 1.3.0 (Spring Boot 4, Java 21, PostgreSQL)  
**Évolution** : C1 — pénalité de retard sur les soumissions  
**Date** : 25/11/2026  
**Commit** : `91dbb44` — message `C1`  
**Branche** : `main`, poussée sur `origin/main` (fork `nyyanja/hei-kilasy`)

---

## 1. Demande du client

Les soumissions rendues après l'échéance sont pénalisées :

- **−10 % de la note par jour de retard entamé** ;
- **plafond de −50 %** ;
- une soumission rendue à l'heure n'est **pas** pénalisée ;
- une note n'est **jamais négative** ;
- la note pénalisée doit être **la même** dans la correction, le relevé de notes et l'export CSV.

Contrainte : faire évoluer l'application existante, sans réécriture.

Exemples donnés pour une note brute de 16/20 :

| Retard | Note attendue |
|---|---:|
| à l'heure | 16,0 |
| 2 heures après l'échéance (1 jour entamé) | 14,4 |
| 3 jours | 11,2 |
| 8 jours | 8,0 (plafond −50 %) |

---

## 2. Démarche et demandes adressées à l'IA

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

---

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

---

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

---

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

---

### Étape 5 — Commit et push

**Ma demande** : « Fais le commit C1 et pousse sur mon fork. »

**Ce qui a été fait** :

```bash
git commit -m "C1"        # → 91dbb44
git push origin main      # → 0d10872..91dbb44
```

Le commit `C1` contient les cinq fichiers ci-dessus. Le dépôt local principal a été mis à jour en fast-forward, sans écraser de travail existant.

---

## 3. Arbitrages : ce que j'ai gardé, corrigé ou refusé

| Proposition / piste | Décision | Raison |
|---|---|---|
| Centraliser la règle dans `GradeCalculator` | **Gardé** | Évite quatre implémentations différentes et garantit l'égalité des notes. |
| Calculer le retard avec les dates, jour d'échéance non pénalisé | **Gardé** | Correspond aux exemples du client et au comportement existant (une soumission à 23 h 30 le jour de l'échéance n'est pas en retard). |
| Plafonner la pénalité à 50 % | **Gardé** | Demande explicite du client. |
| Arrondir à une décimale avec `HALF_UP` | **Gardé** | C'était déjà le format de la correction et du relevé. |
| Remplacer le `Math.floor` du CSV par le même arrondi | **Corrigé** | Sinon, une note comme 13,75 aurait donné 13,7 dans le CSV et 13,8 dans la correction et le relevé. |
| Ajouter `lateDays` aux réponses API | **Gardé** | Rend la pénalité explicite et facilite la vérification. |
| Mentionner la pénalité dans l'email | **Gardé** | L'étudiant comprend pourquoi sa note est inférieure à ses points bruts. |
| Stocker la pénalité dans une nouvelle colonne en base | **Refusé** | Donnée dérivable de `deadline` et `submitted_at` ; une migration serait inutile et risquée. |
| Recalculer la note directement en SQL dans l'export CSV | **Refusé** | Cela aurait créé une deuxième implémentation de la règle, avec un risque de divergence. |
| Ajouter une dépendance et des tests unitaires | **Non retenu pour ce rendu** | Le projet n'a pas d'infrastructure de test ; la vérification de bout en bout via l'API couvre les critères d'acceptation. À ajouter si le projet introduit JUnit plus tard. |
| Vérifier sur le port 8080 | **Corrigé** | Le port 8080 faisait tourner l'ancienne version ; les tests ont été refaits sur le port 8081 avec la nouvelle version. |

---

## 4. Ce que j'ai appris / ce que je ferais ensuite

- Le point le plus important n'était pas la formule, mais **l'unicité de la formule**. Une règle métier répétée dans plusieurs endpoints finit toujours par diverger.
- Le calcul du retard doit être basé sur des **dates**, pas sur une durée en heures, pour respecter la notion de « jour entamé » et le fait que le jour de l'échéance est entier.
- Il faut **redémarrer l'application** après un changement de code : une première vérification sur l'ancienne instance peut donner de faux résultats.
- Pour la suite (C2), je pourrais ajouter des tests unitaires sur `GradeCalculator` (cas à l'heure, 1 jour, 3 jours, 8 jours, note nulle) et exposer le taux de pénalité dans le relevé pour plus de transparence.
