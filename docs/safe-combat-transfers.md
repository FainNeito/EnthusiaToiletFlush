# Safe combat transfers during a backend restart

A client that resets during a HUB connection can fail its transfer after leaving SMP. The old recovery then tried to enable the same CombatLogX instance, which reused its scheduled timer. A restart must leave combat enforcement running even on an abort.

## Implementation and review

* Keep the source-empty and authenticated boot checks. A failed request counts as a departure only with independent proof of absence from both the proxy and the backend. Pending transfers still block shutdown.
* Keep CombatLogX running. Use the existing authenticated channel and a scoped readiness reply. Wait for a separate grant acknowledgement for each session before starting its HUB move. Only the matching QUIT punishment is cancelled once. Kicks and other players retain normal enforcement.
* Revoke pending grants on abort and failures. A successful transfer can complete on Velocity before Paper observes quit, so its grant survives until consumption or the 10-second limit. A voluntary quit within the brief grant window cannot be distinguished from a transfer by Paper.
* Install both artifacts. Existing companions retain their old behavior until boot. An old proxy cannot interpret scoped readiness and will stop a populated drain safely after a combat backend upgrades. Upgrade the proxy before the next populated drain. Backends without CombatLogX use the ordinary response.

## Evidence

Base 48a611a. Before implementation the disconnect case failed in RestartDrainSettlementTest and a simulated Already scheduled recovery failed in ProxyDrainPreparationTest.
Java 21 clean check shadowJar with releaseVersion=9.8.11 and combatLogApi pointing to the local CombatLogX fork API passed 304 tests plus architecture and metadata checks. The optional integration test exercises the actual punishment event with a mocked server. No live transfer or restart is part of this check.
