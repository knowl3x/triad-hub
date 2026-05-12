# triad-hub

Quarkus service module: the Triad Hub middleware itself.

## Dev mode

```bash
../gradlew quarkusDev
```

Web UI: <http://localhost:8080/>. Dev UI: <http://localhost:8080/q/dev/>.

The `dev` profile ships placeholder bearer tokens (`dev-human`, `dev-agent-a`, `dev-agent-b`) so the Web UI works without further configuration.

## Build

```bash
../gradlew clean build
```

## Integration tests

```bash
../gradlew integrationTest
```

## Configuration

| Property | Env var | Default | Purpose |
|---|---|---|---|
| `triad-hub.token.human` | `TRIAD_HUB_TOKEN_HUMAN` | _empty_ | Bearer token for the human operator |
| `triad-hub.token.agent-a` | `TRIAD_HUB_TOKEN_AGENT_A` | _empty_ | Bearer token for agent A |
| `triad-hub.token.agent-b` | `TRIAD_HUB_TOKEN_AGENT_B` | _empty_ | Bearer token for agent B |
| `triad-hub.turn.timeout-seconds` | — | `60` | Floor-release timeout |
| `triad-hub.loop.window-size` | — | `10` | Window size for loop detection |
