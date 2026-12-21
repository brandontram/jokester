# Jokester: Joke Ratings (Design)

## Intent
Let the user say whether they liked a joke, so the overall like rate is visible.

## Goals / non-goals
- Goal: one-click feedback under each joke, counted by the backend.
- Non-goals: ratings per joke, joke history, using ratings to improve later jokes.

## Decided
- **Thumbs up / thumbs down.** Rejected: 5 stars. The middle scores are ambiguous for a joke, and the control needs more UI work.
- **Telemetry metric, totals only.** The counter `jokester.joke.ratings` is tagged `rating=up` or `rating=down` and exported over OTLP. Rejected: a database, which adds a dependency and would store joke text that can reveal a private topic.
- **Final after one click.** Rejected: changeable ratings, because a counter cannot take back an earlier rating.

## Behavior
- API: `POST /api/joke/rating` with `{"rating": "up"}` or `{"rating": "down"}` returns `204`. A missing or unknown rating returns `400 {"error": "..."}`. Neither the joke nor the topic is sent.
- UI: the buttons lock while the rating is sent and after it succeeds. If it fails, the joke stays, a message appears and the user can try again. Each new joke starts unrated.

## Known limits
- Ratings are lost when no collector is running, and up to about a minute of them if the backend is killed.
- The backend does not check that a rating belongs to a real joke or arrives only once. This is acceptable while the API accepts local connections only.
