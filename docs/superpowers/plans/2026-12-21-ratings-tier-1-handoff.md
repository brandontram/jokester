# Ratings Tier 1: Hand-off

**Goal:** learn what makes a joke good, using metrics only. No database, and no joke or topic text in telemetry.

**Status:** nothing in this document is built. The scope below was brainstormed, and the design is a proposal to confirm.

## Starting point

- The ratings feature is on branch `joke-ratings`. When this was written (2026-12-21) it was finished and tested, but its pull request was not merged. Merge it before starting this work.
- How ratings work today: `docs/superpowers/specs/2026-12-21-joke-ratings-design.md` and the Architecture section of `CLAUDE.md`.
- A "Joke Ratings" pie chart exists only in the local Grafana instance, not in the repo.

Metric names, confirmed in the local Prometheus:

| Metric | Labels to use |
|---|---|
| `jokester_joke_ratings_total` | `rating`: `up`, `down` |
| `jokester_joke_generate_milliseconds_count` | `joke_outcome`: `success`, `model_error`, others |

## Work items, in suggested order

### 1. Rating participation (Grafana only)

Share of successful jokes that were rated. Both metrics exist already, so this needs no code. Untested query:

```promql
sum(increase(jokester_joke_ratings_total[$__range]))
/
sum(increase(jokester_joke_generate_milliseconds_count{joke_outcome="success"}[$__range]))
```

Done when a panel shows a believable percentage. Jokes told before the ratings feature existed count as unrated.

### 2. Joke style test

The backend picks a style at random for each joke (for example pun, one-liner, dialogue), asks for it in the prompt, and tags the metrics with it.

Proposed design:
- A fixed `JokeStyle` enum in the backend. `JokeService` picks one and adds it to the user prompt.
- `GET /api/joke` also returns `style`. The frontend sends it back with the rating.
- The backend accepts only known styles and returns 400 for others. **Never use raw input as a tag value.**
- Tag both the `jokester.joke.generate` observation and the ratings counter with `style`. That gives like rate and participation per style.

Done when Grafana shows like rate per style, and tests cover style selection, the prompt and an unknown style.

### 3. Prompt and model comparison

Tag ratings with `model` and a hand-maintained `prompt_version`.
- The backend can supply both itself: the model from `spring.ai.anthropic.chat.model`, the version from a constant beside `SYSTEM_PROMPT`.
- This compares before and after a change. A side-by-side test would need a random choice per joke and a round trip, as in item 2.

Done when like rate can be split by both tags.

### 4. Quality alert

Grafana alert when the like rate drops. Require a minimum number of ratings in the window, or one thumbs down will trigger it. Do this last, once there is enough data to choose a threshold.

## Decisions needed from Brandon

1. Which styles to test? Suggestion: pun, one-liner, dialogue.
2. Should the UI show the style? Suggestion: no, because it could influence the rating.
3. Which models or prompts are worth comparing in item 3? A larger model costs more per joke.
4. Should dashboards and alerts be stored in the repo, or stay in local Grafana?

## Traps

- **First export:** `increase()` misses ratings given before a series is first exported. This already caused an all-zero panel. After a backend start, wait about a minute before rating. Every new tag combination starts a new series, so register all combinations at startup, as `JokeRatingService` does now.
- **Changing tags:** adding a tag starts new series. Old ratings remain without the tag.
- **Tag count:** each tag multiplies the number of series. Keep every tag to a short fixed list.
- **Small samples:** this is a local app with few users. Expect to need roughly hundreds of ratings per variant; treat small differences as noise.
- **Test cost:** real jokes cost money. Automated tests mock the model. For browser checks, stub `/api/joke`.
- **Test data:** use a separate Grafana container and ports for test ratings, so they do not mix with the real totals.

## Out of scope

Storing jokes, linking a rating to a specific joke, and feeding ratings back into prompts. These need a database and a decision about privacy, because joke text can reveal the topic.

## First steps next session

1. Confirm the ratings feature is merged, then branch from `main`.
2. Build the participation panel (item 1).
3. Get answers to decisions 1 and 2, then plan item 2.
