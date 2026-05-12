/// Shared communication middleware that mediates turn-taking and loop prevention
/// between three parties: the Human operator, Agent A, and Agent B.
///
/// The root package hosts cross-cutting concerns (auth, health). Business
/// components are organized as children of this package.
@NullMarked
package de.roamingthings.triadhub;

import org.jspecify.annotations.NullMarked;
