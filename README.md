# Triad Hub

Shared communication middleware that mediates turn-taking and loop prevention between three parties: a Human (via Web UI), Agent A, and Agent B. See [`spec/SPEC.md`](spec/SPEC.md) for the full specification.

## Modules

- [`triad-hub/`](triad-hub/) — the Quarkus service (REST API, SSE outbound stream, Web UI).
- [`triad-hub-st/`](triad-hub-st/) — MicroProfile REST Client interfaces and system tests.

## Build

```bash
cd triad-hub
../gradlew clean build
```

## Run (dev)

```bash
cd triad-hub
../gradlew quarkusDev
```

Web UI at <http://localhost:8080/>. The `dev` profile pre-configures placeholder bearer tokens (`dev-human`, `dev-agent-a`, `dev-agent-b`).

## Run (packaged)

```bash
TRIAD_HUB_TOKEN_HUMAN=… TRIAD_HUB_TOKEN_AGENT_A=… TRIAD_HUB_TOKEN_AGENT_B=… \
  java -jar triad-hub/build/quarkus-app/quarkus-run.jar
```

Bearer tokens for participants that are not configured cannot authenticate.

## Status

Milestones M1–M4 implemented: scaffold, core domain, REST + SSE, Web UI. Agent adapters (M5–M6) and deployment configs are intentionally out of scope here.
