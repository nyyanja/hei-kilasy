# Kilasy

Kilasy is a programming exercise platform. Teachers publish exercises with a deadline, a time limit, or both; students submit their code or a link to their GitHub repository, and teachers then grade them. Students receive their grade by email and SMS.

Production version: 1.3.0.

## Stack

- Java 21, Spring Boot 4 (Web MVC, JDBC, Mail)
- PostgreSQL 17
- Maven

## Getting started

Pre-requisites: JDK 21, Maven and Docker (see the installation guide on hei-lms.app).

```bash
docker compose up -d
mvn spring-boot:run
```

The API responds on http://localhost:8080.

`docker compose` starts two services:

- PostgreSQL on port 5432;
- Mailpit, a fake mail server: emails sent by Kilasy are displayed at http://localhost:8025.

**The SQL scripts are idempotent**: at every startup the schema and the demo data are created only if missing, and existing data is kept. To start from scratch, run `docker compose down` (PostgreSQL has no persistent volume, so removing the container wipes the data). The demo data is: 2 teachers, 6 students, 7 exercises and 12 submissions.

## API

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/exercises` | List exercises |
| GET | `/exercises/{id}` | Exercise details |
| POST | `/exercises` | Create an exercise (teacher) |
| POST | `/exercises/{id}/start` | Open a timed exercise and start its countdown (student) |
| POST | `/exercises/{id}/submissions` | Submit an exercise (student) |
| GET | `/submissions/{id}` | Submission details |
| PUT | `/submissions/{id}/grade` | Grade a submission (teacher) |
| GET | `/students` | List students |
| GET | `/students/{id}/transcript` | A student's grade transcript |
| GET | `/exports/grades.csv` | Grades export for the registrar's office |

There is no authentication yet: the student or teacher identifier is passed in the request body.

## Examples

Create an exercise:

```bash
curl -X POST http://localhost:8080/exercises \
  -H "Content-Type: application/json" \
  -d '{"title": "Recherche dichotomique", "maxPoints": 20, "deadline": "2027-03-01", "teacherId": 1}'
```

Create a timed exercise (duration only, no deadline):

```bash
curl -X POST http://localhost:8080/exercises \
  -H "Content-Type: application/json" \
  -d '{"title": "Recherche dichotomique", "maxPoints": 20, "durationMinutes": 30, "teacherId": 1}'
```

Open a timed exercise to start the countdown, then submit before it ends:

```bash
curl -X POST http://localhost:8080/exercises/6/start \
  -H "Content-Type: application/json" \
  -d '{"studentId": 5}'
```

The response contains `startedAt` and `endsAt`. Opening the exercise again does not restart the countdown. A submission sent after `endsAt` is rejected with HTTP 422.

Submit an exercise:

```bash
curl -X POST http://localhost:8080/exercises/4/submissions \
  -H "Content-Type: application/json" \
  -d '{"studentId": 2, "repoUrl": "https://github.com/bob/reservation-api"}'
```

Grade a submission, then check the email at http://localhost:8025 and the simulated SMS in the application logs:

```bash
curl -X PUT http://localhost:8080/submissions/5/grade \
  -H "Content-Type: application/json" \
  -d '{"points": 15, "feedback": "Bien, mais commente ton code."}'
```

The grading response contains `id`, `rawPoints`, `maxPoints`, `grade`, `late`, `lateDays` and `feedback`. Notifications are best effort and their per-channel outcome is logged; the former `smsSent` field is no longer part of the response (API change introduced by the notification refactoring).

View a grade transcript and the export:

```bash
curl http://localhost:8080/students/1/transcript
curl http://localhost:8080/exports/grades.csv
```

## Business rules

- A submission contains code, a link to a GitHub repository, or both.
- A student can only submit once per exercise.
- An exercise can have a deadline, a duration in minutes, or both.
- A timed exercise's countdown starts when the student opens it (`POST /exercises/{id}/start`); opening it again does not restart it.
- A submission sent after the countdown ends is rejected with HTTP 422.
- Exercises without a duration work exactly as before.
- When an exercise has both a duration and a deadline, the late penalty still applies relative to the deadline.
- The transcript shows the time used by the student for each timed exercise.
- A submission sent after the deadline day is marked as late.
- A late submission loses 10% of its grade per started day of lateness, capped at 50% (the whole deadline day counts as on time).
- The penalised grade is the one shown everywhere: correction, transcript and CSV export.
- Points are entered on the exercise's scale (10, 20, 40…) and converted to a grade out of 20.
- Publishing a grade sends an email and an SMS to the student's phone number. An optional WhatsApp channel can be enabled with `kilasy.whatsapp.enabled=true`.
- The SMS provider is simulated by default: the message is written to the logs as `[SMS] ...`.
- Notifications are best effort: if the email or the SMS cannot be sent, the grade is still published and the failure is logged for that channel only.

## SMS notifications

The SMS provider is selected with `kilasy.sms.provider` (default `log`). The `log` provider writes the message to the console:

```text
[SMS] +261 34 00 000 02 : Votre note pour « Tri à bulles » est disponible : 14,4/20.
```

To test the failure path, start the application with `kilasy.sms.simulate-failure=true` (or `KILASY_SMS_SIMULATE_FAILURE=true`). The grade is still saved and returned; only the SMS notification fails.

Email failures are handled the same way: the grade is stored and returned, and the mail error is logged without failing the request.
