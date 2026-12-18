# BorderFund

A Paper plugin for community-funded, temporary World Border expansion events.

## Target platform

- Minecraft: Paper 26.3
- Java: 25
- Build system: Gradle (Kotlin DSL)

## Planned gameplay

1. Players contribute configured items to a shared weekly fund.
2. Each accepted item adds a configurable number of fund points. Farmable items (for example, emeralds) will have deliberately conservative values.
3. An administrator starts an event when ready.
4. The plugin calculates a target border size from the fund, subject to a hard maximum.
5. The border expands smoothly over a configurable duration, remains expanded for a configured period, then shrinks smoothly to its original size.

## Reliability and safeguards

- Persist contributions and event state across restarts.
- Resume an in-progress border transition after a restart.
- Validate deposits and prevent item-loss or duplication exploits.
- Restrict administrative actions with permissions and keep an audit log.
- Make item values, event durations and border limits configurable.

## Development status

**Milestone 0 — project foundation:** Gradle project, Paper API dependency, plugin descriptor and plugin entry point.

Next milestones:

- [ ] Define the contribution economy and weekly fund lifecycle.
- [ ] Implement safe item deposits and persistent storage.
- [ ] Implement smooth expand → hold → smooth return event flow.
- [ ] Add restart recovery, admin commands and audit logging.
- [ ] Add tests and a build workflow.

No gameplay or economy values are final yet; they will be balanced iteratively.

## Build

Requires JDK 25 and Gradle.

```bash
gradle build
```

The plugin JAR is generated in `build/libs/`.
