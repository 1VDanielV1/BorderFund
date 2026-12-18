# BorderFund

A Paper plugin for community-funded, temporary World Border expansion events.

## Target platform

- Minecraft: Paper 26.3
- Java: 25
- Build system: Gradle (Kotlin DSL)

## Commands

| Command | Description |
| --- | --- |
| `/borderfund deposit [amount]` | Deposit the held accepted item stack, or a chosen amount |
| `/borderfund balance` | Show the global fund, personal contribution, and exact currently available border increase in blocks |
| `/borderfund top` | Show the top ten contributors |
| `/borderfund values` | Open the read-only material value GUI |
| `/borderfund menu` | Alias for `values` |
| `/borderfund admin start` | Start an event using the current fund |
| `/borderfund admin status` | Show the active event phase and remaining phase time |
| `/borderfund admin cancel` | Cancel an event, reset the fund, and smoothly return the border |

Tab completion is enabled for player and admin subcommands. The admin subcommands are suggested only to senders with `borderfund.admin`.

Permission: `borderfund.admin` (operators by default).

## GUI and border calculation

The `/borderfund values` GUI lists every configured accepted material. Each item shows its value in fund points and the equivalent World Border diameter increase per item and per 64-item stack. Values are read from `contributions.item-values`, so the menu updates automatically when the config changes and the server reloads the plugin.

`/borderfund balance` reports the increase that the current community fund could actually apply to the currently loaded configured world's border. It applies `border.blocks-per-point` and the remaining capacity before `border.maximum-size`; therefore the displayed increase accounts for the hard cap. World Border size is its diameter, and the number shown is the diameter increase in blocks.

## Economy and event configuration

Edit `plugins/BorderFund/config.yml`:

- `contributions.item-values`: fund points per item.
- `border.blocks-per-point`: how many diameter blocks each fund point adds.
- `border.maximum-size`: hard maximum border diameter.
- `border.expansion-seconds`, `border.hold-seconds`, `border.contraction-seconds`: event timings.
- `border.world`: world whose border is controlled.

Emeralds have a deliberately low starting value because they can be farmed through villager trading. These are initial balancing values and should be tested on the actual server before being treated as final.

## Event behavior

- The border expands smoothly, remains at the target size, then contracts smoothly to its original diameter.
- Active event phase, world, sizes and phase deadline are persisted in `event.yml` for restart recovery.
- Cancelling an event clears the contribution fund before the smooth return begins.

## Build

Requires JDK 25.

```bash
gradle clean build
```

The plugin JAR is generated in `build/libs/`. GitHub Actions also builds the project on pushes and pull requests and uploads the JAR as an artifact.

## Development notes

This is an early development build. The contribution ledger is persisted synchronously using an atomic file replacement where supported. This protects against ordinary save failures, but it is not a transactional database spanning both Minecraft player-data files and the plugin ledger; do not treat it as a hardened economy system until crash-recovery testing is complete.
