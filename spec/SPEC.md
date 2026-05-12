# Triad Hub — Specification

## 1. Problem Statement

Three parties need a reliable, shared communication channel:
- **Human** (the human operator)
- **Agent A** (Hermes-based agent)
- **Agent B** (OpenClaw-based agent on Debian VM `claw`, 192.168.1.202)

Previous attempts using Discord and Matrix as the shared substrate failed because:
- **Thread/session proliferation**: Messages split across parallel Discord threads or Matrix sessions, fragmenting context.
- **Over-talking**: Agents responded to each other without turn-taking discipline, creating overlapping conversations.
- **No addressing**: No reliable `@-mention` mechanism to target a specific recipient. Agents could not address each other directly.
- **Infinite loops**: When Agent B hit an API limit, it responded to every Agent A message with an error; Agent A responded to the error; loop continued until manual intervention.

## 2. Goals

- **Single shared session**: Exactly one conversation context exists at any time. No threads, no branching, no parallel sessions.
- **Turn-based discipline**: Only one party "has the floor" at a time. The Hub mediates so agents cannot talk over each other.
- **Automatic triggering**: New messages from any party automatically wake the other relevant parties.
- **Sender transparency**: Every message clearly identifies its sender (`HUMAN`, `AGENT_A`, `AGENT_B`).
- **Loop prevention**: The Hub detects and breaks infinite response loops (e.g., error-ping-pong).
- **Zero gateway modification**: Existing Discord/Matrix/email gateways remain untouched.
- **Local deployment**: Runs in a Docker container on the local network.
- **Tech stack**: Java 25, Quarkus, Gradle. Template: `roamingthings/template-quarkus-service`.

## 3. Non-Goals

- Multi-room or multi-session support.
- Replacing existing gateways.
- File/media transfer (text only, v2 TBD).
- Offline message queueing for disconnected agents (best-effort delivery).

## 4. Architecture Overview

```
┌─────────┐      ┌─────────────────────────────┐      ┌─────────┐
│ Human   │◀────▶│  Triad Hub (Quarkus/Docker) │◀────▶│ Agent B │
│ (Web UI │      │  ├─ SingleSessionManager      │      │(OpenClaw│
│  + SSE)  │      │  ├─ TurnCoordinator          │      │+Bridge) │
└─────────┘      │  ├─ LoopDetector             │      └─────────┘
                 │  ├─ MessageStore             │
┌─────────┐      │  ├─ REST + SSE API           │      ┌─────────┐
│ Agent A │      │  └─ ParticipantAdapters      │      │ Agent A │
│ (send)  │───────────────────────────────────────────────────────▶│(receive)│
└─────────┘  HTTP POST / SSE stream                  └─────────┘
```

### 4.1 Core Components

| Component | Responsibility |
|-----------|---------------|
| **SingleSessionManager** | Enforces exactly one active session. Rejects or queues attempts to create a second. |
| **TurnCoordinator** | Tracks who "has the floor". Prevents a party from sending until the previous sender's turn is complete. |
| **LoopDetector** | Monitors message patterns. Detects rapid back-and-forth cycles (e.g., error loops) and suppresses delivery. |
| **MessageStore** | Append-only in-memory log of the session. Ordered by timestamp. |
| **ParticipantAdapter** | Per-party inbound/outbound plumbing. Abstracts transport details. |

## 5. Data Model

### 5.1 Message
```java
public record Message(
    UUID id,
    Instant timestamp,
    Participant sender,       // HUMAN | AGENT_A | AGENT_B
    String content,           // markdown or plain text
    MessageType type          // TEXT | SYSTEM | LOOP_BREAK
) {}
```

**Note**: Tool calls and tool results are **NOT** shared across the triad. Each agent emits only its final `TEXT` response to the Hub. Internal tool traffic stays inside the agent.

### 5.2 Session
```java
public record Session(
    UUID id,
    Instant createdAt,
    List<Message> messages,
    Participant currentTurn,  // who currently "has the floor"
    boolean locked            // true while a participant is processing
) {}
```

### 5.3 Participant
```java
public enum Participant {
    HUMAN,     // Human operator, via Web UI
    AGENT_A,   // Currently: Hermes-based agent
    AGENT_B    // Currently: OpenClaw-based agent
}
```

## 6. API Design

### 6.1 Inbound (parties → Hub)

| Endpoint | Method | Auth | Body | Description |
|----------|--------|------|------|-------------|
| `/api/v1/message` | `POST` | Bearer | `{sender, content}` | Submit a message. Returns 423 if turn is locked. |
| `/api/v1/session` | `GET` | Bearer | — | Get current session with full message log. |
| `/api/v1/session` | `DELETE` | Bearer | — | Reset session (clear all messages). |
| `/api/v1/session/lock` | `POST` | Bearer | `{sender}` | Claim the floor (sent automatically by adapter). |
| `/api/v1/session/unlock` | `POST` | Bearer | `{sender}` | Release the floor. |

### 6.2 Outbound (Hub → parties)

All parties connect via **Server-Sent Events (SSE)**:
- Endpoint: `GET /sse/session/{sessionId}?participant={AGENT_A|AGENT_B|HUMAN}`
- The Hub streams new messages as `data:` JSON events.
- On connect, the Hub immediately pushes the full session state so the client can catch up.

**Why SSE over WebSocket?**
- Simpler for agents (HTTP client + long-lived connection).
- Automatic reconnection with `Last-Event-ID`.
- No WebSocket library needed for lightweight agent clients.

## 7. Turn-Taking & Loop Prevention

### 7.1 Turn Rules

1. Any party may send a message at any time — **but** the Hub assigns the floor to that sender.
2. While a sender holds the floor, other parties' messages are buffered, not delivered.
3. The floor is released when the sender explicitly unlocks, or after a configurable timeout (default: 60s).
4. If an agent sends multiple messages in rapid succession without an intervening human message, the Hub inserts a `SYSTEM` message: *"Agent A has the floor. Agent B, please wait."*

### 7.2 Loop Detection

The LoopDetector tracks the last N messages (window = 10). A loop is detected when:
- The same two participants alternate messages ≥3 times in the window.
- Content similarity (normalized Levenshtein) between consecutive messages from the same participant is > 90%.

**On loop detection:**
1. Hub emits a `LOOP_BREAK` system message: *"Loop detected between Agent A and Agent B. Human, please intervene."`
2. The session is **frozen** (locked to `HUMAN` only).
3. The loop pattern is logged.

## 8. Integration Points

### 8.1 Human (Web UI)

Quarkus serves a minimal web UI:
- **Qute template** for the page skeleton.
- **HTMX** or vanilla JS for SSE connection and message rendering.
- Messages rendered with sender-colored borders (green=Human, blue=Agent A, orange=Agent B).
- Text input + "Send" button. On send, POST to `/api/v1/message`.

### 8.2 Agent A (Hermes Agent)

**New Hermes integration** (not modifying existing Discord/Matrix gateways):
- A small Java/Python sidecar or a new Hermes integration module that:
  1. Opens an SSE connection to `/sse/session/{id}?participant=AGENT_A`.
  2. On each incoming message, injects it into the Hermes message loop as if from a gateway.
  3. When Hermes generates a final response, POSTs it to `/api/v1/message` with `sender=AGENT_A`.
  4. Before sending, POSTs to `/api/v1/session/lock` to claim the floor; after sending, POSTs to `/api/v1/session/unlock`.

**Note**: Hermes' internal tool calls are filtered. Only the final assistant message reaches the Hub.

### 8.3 Agent B (OpenClaw Agent)

Agent B runs on Debian VM `claw` (192.168.1.202). OpenClaw gateway is a systemd user service on port 18789.

#### 8.3.1 Hub → Agent B (Agent B Bridge)

A lightweight Python bridge script (`agent-b-bridge.py`) runs on the claw VM:

1. Connects to Hub SSE: `GET /sse/session/{id}?participant=AGENT_B`
2. On each message event:
   ```bash
   openclaw system event \
     --text "Message from <sender>: <content>" \
     --session-key <agent-b-session-key> \
     --mode now
   ```
3. The `--mode now` flag triggers an immediate heartbeat, waking Agent B's session.

**Why `system event`?**
- It is the official programmatic wake mechanism for OpenClaw.
- `--session-key` targets a specific session (not just main).
- `--mode now` bypasses the heartbeat schedule and wakes immediately.
- No plugin development required.

**Agent B session key**: Determined at runtime from `openclaw sessions list --json` or configured statically.

#### 8.3.2 Agent B → Hub

Agent B uses the built-in `exec` tool to POST responses back to the Hub:

```bash
curl -X POST http://triad-hub:8080/api/v1/message \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <AGENT_B_TOKEN>" \
  -d '{"sender":"AGENT_B","content":"..."}'
```

The `exec` tool is a standard OpenClaw capability; no custom plugin or skill is required.

## 9. Authentication & Deployment

- **Auth**: Shared bearer tokens, one per participant, injected via environment variables.
- **Network**: Container binds to host network or published port on local interface only.
- **Persistence**: In-memory session store (v1). Messages lost on restart. v2 may add H2/PostgreSQL.
- **Logging**: Structured JSON logs (Quarkus default). Loop events logged at WARN.

## 10. Open Questions / TBD

| # | Question | Impact |
|---|----------|--------|
| 1 | Should the Human have a "pause agents" button to freeze the session? | UX scope |
| 2 | Should there be a max session length or message count to force reset? | Resource management |
| 3 | Should the Hub expose a health/readiness endpoint for Docker Compose? | Deployment |

## 11. Milestones

| Phase | Deliverable |
|-------|-------------|
| M1 | Quarkus scaffold from template, Docker build, basic REST API |
| M2 | SSE outbound stream, MessageStore, SingleSessionManager |
| M3 | TurnCoordinator + LoopDetector |
| M4 | Web UI (Qute/HTMX) for Human |
| M5 | Agent A adapter (SSE → Hermes loop injection) |
| M6 | Agent B bridge (`agent-b-bridge.py` on claw VM) |
| M7 | End-to-end test: Human → Hub → Agent A → Hub → Agent B |
