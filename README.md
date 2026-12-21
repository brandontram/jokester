# Jokester

A web page that tells jokes on demand: enter a topic, click **Tell me a joke**, and Claude writes a fresh joke about it. Rate each joke with a thumbs up or thumbs down.

- `backend/`: Spring Boot 4.2 + Spring AI 2.1. Exposes `GET /api/joke?topic=...` and `POST /api/joke/rating`.
- `frontend/`: React + TypeScript (Vite). Proxies `/api` to the backend in development.

## Prerequisites

- JDK 25 or newer
- Node.js 22 or newer
- An Anthropic API key

## Run it

In one terminal, start the backend on port 8080:

```bash
export ANTHROPIC_API_KEY=your-key-here
cd backend
./mvnw spring-boot:run
```

In a second terminal, start the frontend:

```bash
cd frontend
npm install
npm run dev
```

Then open http://localhost:5173.

If `ANTHROPIC_API_KEY` is missing or wrong, the backend still starts, but every click shows the friendly error message. The backend log shows the real cause (a `JokeGenerationException` with the Anthropic auth error underneath).

## API

| Request | Response |
|---|---|
| `GET /api/joke?topic=cats` | `200 {"joke": "..."}` |
| topic missing, blank, or over 100 characters | `400 {"error": "Please provide a topic of 1 to 100 characters."}` |
| model failure or empty reply | `502 {"error": "Couldn't come up with a joke right now. Please try again."}` |
| `POST /api/joke/rating` with `{"rating": "up"}` or `{"rating": "down"}` | `204`, no body |
| rating missing or any other value | `400 {"error": "Please provide a rating of up or down."}` |

Model settings (model, max tokens) live in `backend/src/main/resources/application.properties`.

## Observability (optional)

The backend exports traces and metrics over OTLP. To view them locally, start Grafana's all-in-one container in OrbStack or any other Docker engine:

```bash
docker run --rm --name jokester-lgtm \
  -p 127.0.0.1:3000:3000 -p 127.0.0.1:4318:4318 \
  -v jokester-lgtm-data:/data \
  grafana/otel-lgtm:0.44.0
```

Then request a joke and open **Explore** in Grafana at http://localhost:3000. Traces are in Tempo under the service `jokester`; metrics are in Prometheus and arrive about once a minute. Dashboards and telemetry are kept in the `jokester-lgtm-data` volume, so they survive container restarts. To delete them, stop the container and run `docker volume rm jokester-lgtm-data`.

Each joke gets a `generate joke` span with its outcome (`joke.outcome`) and topic length. The topic text is never recorded.

Ratings are counted in the Prometheus metric `jokester_joke_ratings_total`, with the label `rating` set to `up` or `down`. They are totals only: they are not linked to a joke, the app does not use them to change later jokes, and they are lost if no collector is running.

To send telemetry elsewhere, set `OTEL_EXPORTER_OTLP_ENDPOINT` (default `http://localhost:4318`). Jokes still work when no collector is running, but the backend logs export errors.

## Tests

None of the tests call the real Anthropic API.

```bash
cd backend && ./mvnw test     # service + controller tests, model mocked
cd frontend && npm test       # UI tests, fetch mocked
```
