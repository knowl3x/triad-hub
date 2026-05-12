/// The single shared conversation between Human, Agent A, and Agent B.
///
/// Owns the in-memory message log, single-session lifecycle, turn-taking
/// discipline, and loop detection. Only the boundary classes are reachable
/// from the outside via REST and SSE.
@NullMarked
package de.roamingthings.triadhub.conversation;

import org.jspecify.annotations.NullMarked;
