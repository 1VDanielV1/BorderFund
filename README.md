# BorderFund

A Paper plugin for community-funded, temporary World Border expansion events.

## Target platform

- Minecraft: Paper 26.3
- Java: 25
- Build system: Gradle (Kotlin DSL)

## Current functionality

- Players can deposit configured items from their main hand with `/borderfund deposit [amount]`.
- The fund stores each player's contribution and the global total in `plugins/BorderFund/fund.yml`.
- Players can inspect their own contribution and the total with `/borderfund balance`.
- `/borderfund top` displays the top ten contributors.
- Administrators can start, inspect and cancel events with `/borderfund admin start|status|cancel`.
- The border expands smoothly, remains at the target size, then contracts smoothly to its original diameter.
- Active event phase, world, sizes and phase deadline are persisted in `event.yml` for restart recovery.

## Economy and event configuration

Edit `plugins/BorderFund/config.yml`:

- `contributions.item-values`: fund points per item.
- `border.blocks-per-point`: how many diameter blocks each fund point adds.
- `border.maximum-size`: hard maximum border diameter.
- `border.expansion-seconds`, `border.hold-seconds`, `border.contraction-seconds`: event timings.
- `border.world`: world whose border is controlled.

Emeralds have a deliberately low starting value because they can be farmed through villager trading. These are initial balancing values and should be tested on the actual server before being treated as final.

## Commands

| Command | Description |
| --- | --- |
| `/borderfund deposit [amount]` | Deposit the held accepted item stack, or a chosen amount |
| `/borderfund balance` | Show the global fund and your contribution |
| `/borderfund top` | Show the top ten contributors |
| `/borderfund admin start` | Start an event using the current fund |
| `/borderfund admin status` | Show the active event phase and remaining phase time |
| `/borderfund admin cancel` | Begin the configured smooth return to the original border size |

Permission: `borderfund.admin` (operators by default).

## Build

Requires JDK 25.

```bash
gradle clean build
```

The plugin JAR is generated in `build/libs/`. GitHub Actions also builds the project on pushes and pull requests and uploads the JAR as an artifact.

## Development notes

This is an early development build. The contribution ledger is persisted synchronously using an atomic file replacement where supported. This protects against ordinary save failures, but it is not a transactional database spanning both Minecraft player-data files and the plugin ledger; do not treat it as a hardened economy system until crash-recovery testing is complete.

Next work:
- [ ] Add automated tests for deposit validation, economy calculations and event timing.
- [ ] Add a player-friendly inventory GUI and weekly fund cycle.
- [ ] Improve transaction recovery and audit logging.
- [ ] Test restart recovery against a real Paper 26.3 server.
