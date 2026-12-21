# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Jokester is a web page that tells jokes on demand: the user enters a topic and Claude writes a joke about it. `backend/` (Spring Boot, Spring AI, Java 25, Maven) and `frontend/` (React, TypeScript, Vite) are separate apps with no shared root build.

## Commands

Backend, from `backend/`:

```bash
./mvnw spring-boot:run                              # port 8080; needs ANTHROPIC_API_KEY for jokes to work
./mvnw test
./mvnw test -Dtest=JokeServiceTest                  # one class
./mvnw test -Dtest=JokeServiceTest#trimsWhitespace  # one test
```

Frontend, from `frontend/`:

```bash
npm install
npm run dev                             # port 5173
npm run build                           # type-checks, then bundles; npm test does not type-check
npm run lint                            # oxlint
npm test
npm test -- -t "shows a joke after clicking"   # one test, by name
```

Tests never call the real Anthropic API: the backend mocks `ChatClient`, the frontend mocks `fetch`. A real joke request costs money.

## Architecture

There are two endpoints: `GET /api/joke?topic=...` and `POST /api/joke/rating`. The Vite dev server proxies `/api` to port 8080, so there is no CORS config.

`App.tsx` → `api.ts` → `JokeController` (validates the topic, maps exceptions to HTTP statuses) → `JokeService` (calls the model, cleans and checks the reply, records telemetry).

Ratings: `JokeRating.tsx` → `api.ts` → `JokeController` (parses the rating into the `Rating` enum) → `JokeRatingService` (increments a counter). `App.tsx` unmounts `JokeRating` while a new joke loads, which is what resets it.

Points that span files:

- **Errors:** `InvalidTopicException` and `InvalidRatingException` become 400 and `JokeGenerationException` becomes 502, all with an `{"error": ...}` body. The frontend decides by status only and shows its own text, so changing a backend message does not change the UI.
- **Topic limit:** `MAX_TOPIC_LENGTH` is defined in both `JokeController.java` and `App.tsx`. Keep them in step.
- **Unusable replies:** `JokeService` treats truncated and empty model replies as failures, not as jokes. Each failure path sets its own `joke.outcome` value on the observation; a new path needs one too.
- **Topic privacy:** topics may be personal, so telemetry records only their length, never the text.
- **Ratings are totals only:** they exist only as the `jokester.joke.ratings` metric, tagged `rating=up` or `rating=down`. Nothing stores them per joke or reads them back. Never use raw input as the tag value.
- **Local only:** the API has no login and each joke costs money, so the backend binds to `127.0.0.1`.
- **Missing API key:** the backend still starts without a valid `ANTHROPIC_API_KEY`, and every request returns 502. The cause is in the backend log.

Model settings and the OTLP endpoint are in `backend/src/main/resources/application.properties`. Without a local collector, the backend logs export errors but jokes still work. The README explains how to run Grafana to view telemetry.

Design decisions and rejected approaches are in `docs/superpowers/specs/`.

## Java conventions

### String building

Do not join strings with `+`. This applies to all new or edited Java code, including exception messages and constants.

- Use `String.format` when the code is not in a loop or hot path.
- Use `StringBuilder` in loops and hot paths.
- Pass values as format arguments, never inside the format string, so a `%` in user input is safe.
