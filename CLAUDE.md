# pixora-post-service

Owns photo posts (1–10 photos, caption, hashtags): their upload URLs, photo checks, metadata removal and resizing, in its own `pixora_post` database.

The rules for all Pixora repositories live in the hub (https://github.com/JaouadiOussama/pixora), checked out next to this repository. This file holds what is specific to this one.

## Before you code

- Read, in the hub: `docs/architecture.md` (what this service owns and the cross-cutting rules), `docs/media.md`, `docs/events.md` and `docs/authentication.md` (how the JWT reaches this service).
- Code follows `docs/conventions.md` and `docs/engineering-guidelines.md`; the spring-backend and postgres-flyway skills are the working checklist.
- The API and the events are defined first in the hub's `contracts/` (`openapi/post-service.yaml` and the AsyncAPI file for events; neither exists yet). Implement only what is merged there.

## Commands

| What                      | Command                                                                  |
| ------------------------- | ------------------------------------------------------------------------ |
| Format                    | `./mvnw spotless:apply`                                                  |
| Fast tests (unit, slices) | `./mvnw test`                                                            |
| Everything CI runs        | `./mvnw verify` (needs Docker: Testcontainers starts the infrastructure) |
| Build the image           | `docker build -t pixora-post-service:local .`                            |
| Run locally               | `./mvnw spring-boot:run` with PostgreSQL (see below)                     |

Running locally needs a PostgreSQL with a `pixora_post` database owned by a `pixora_post` role (the hub's Compose stack doesn't create it yet), and `SPRING_DATASOURCE_PASSWORD`. The other defaults are `localhost:5432`; `SPRING_DATASOURCE_URL` and `SPRING_DATASOURCE_USERNAME` override them. The service listens on `8080`.

## This repository

- Root package `io.github.jaouadioussama.pixora.post`. Features: one package per feature; plus `outbox/` and `config/`. None exists yet.
- Database `pixora_post`: Flyway migrations in `src/main/resources/db/migration` (`V<NNN>__<what>.sql`, the next free number).
- Public API: `/api/v1/posts/...` at the gateway, served here as `/v1/posts/...`.
- Produces: `PostCreated`, `PostDeleted`. Consumes: nothing.
- The image is built by the `Dockerfile` (non-root, no configuration baked in); CI scans it with Trivy.

## Rules

1. **Test first.** Every change comes with a test that fails without it; a bug fix starts with a test that reproduces the bug.
2. **Events go through the outbox**, written in the same transaction as the change. Nothing in a feature calls `KafkaTemplate`.
3. **A migration on `main` is never edited.** Fix forward with a new one.
4. **The service checks access itself:** the user is the JWT's subject, and every endpoint checks the caller may act on this resource.
5. **No secrets** in code, config files, tests or logs. Configuration comes from environment variables.

## Lessons

<!-- finalize-task adds one line per mistake made twice in this repo: the rule, then the two PRs. -->

- Before handing over, remove each rule of your change once and check that its own test fails: build the input so that no other check can refuse it first. (pixora-user-service #30, #33)
- A test of an output image checks its colours, not only its size: an all-black output must fail it. (pixora-user-service #33, #37)
