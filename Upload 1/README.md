# TieredSMP

A Paper 1.21.11 plugin that turns survival into a fight for 1000 ranks. Ranks 1 to 40 are special and give bonuses, everyone else plays vanilla. Kill a ranked player and their rank is yours.

`/tieredsmp start` deals the ranks with a casino slot machine. Every player pulls their own lever and watches their own reels.

![The slot machine rolling rank 1](docs/slot-machine.gif)

*Drawn from the plugin's real animation frames in a simplified style. In Minecraft the lights are glass panes and the digits are banners. No resource pack is needed.*

## Contents

- [Compile it on GitHub](#compile-it-on-github)
- [Install it](#install-it)
- [How ranks work](#how-ranks-work)
- [The slot machine](#the-slot-machine)
- [Commands](#commands)
- [Permissions](#permissions)
- [Configuration](#configuration)
- [Placeholders and LuckPerms](#placeholders-and-luckperms)
- [Storage](#storage)
- [For developers](#for-developers)
- [Questions](#questions)

## Compile it on GitHub

You don't need to install anything. GitHub compiles the plugin after every change.

**1. Put the project on GitHub.** The easiest way is [GitHub Desktop](https://desktop.github.com/):

1. Choose *File > Add local repository* and select the `TieredSMP` folder.
2. Click *create a repository* and confirm.
3. Click *Publish repository*.

Or with the command line, after creating an empty repository on GitHub:

```bash
cd TieredSMP
git init -b main
git add .
git commit -m "TieredSMP"
git remote add origin https://github.com/YOUR-NAME/TieredSMP.git
git push -u origin main
```

**2. Download the jar.** Open the *Actions* tab of your repository, click the newest *Build* run and wait for the green check mark. Download **TieredSMP** at the bottom under *Artifacts*. The zip contains `TieredSMP-1.0.0.jar`.

> [!IMPORTANT]
> Uploading through the GitHub website can leave out folders that start with a dot. If there is no `.github` folder in your repository, nothing is compiled. Click *Add file > Create new file*, type `.github/workflows/build.yml` as the name and paste the content of that file.

**Publish a release (optional).** Push a tag that starts with `v`. GitHub compiles the plugin with this version number and creates a release with the jar:

```bash
git tag v1.0.1
git push origin v1.0.1
```

Servers that run a jar compiled on GitHub check your repository for newer releases and tell admins about them. This works for public repositories.

### Compile it on your computer

You need a Java 21 JDK, for example [Temurin](https://adoptium.net/).

```bash
./gradlew build        # Windows: gradlew.bat build
```

The jar is in `build/libs/`.

## Install it

1. You need a **Paper 1.21.11** server (or a fork of it such as Purpur) with **Java 21**. Spigot and Folia are not supported.
2. Put the jar into the `plugins` folder and restart the server.
3. Type `/tieredsmp debug slots` to try the slot machine without changing any rank.
4. When everyone is online, type `/tieredsmp start`.

PlaceholderAPI, LuckPerms and Vault are optional. The plugin finds them by itself.

## How ranks work

| Rank | Hearts | Potion time | Extra XP | `/einv` slots |
|-----:|-------:|------------:|---------:|--------------:|
| 1 | 20 | 200% | +100% | 54 |
| 5 | 19.02 | 180% | +75% | 42 |
| 10 | 17.81 | 160% | +40% | 30 |
| 20 | 15.38 | 130% | +20% | 8 |
| 30 | 12.94 | 115% | +10% | - |
| 40 | 10.5 | 105% | +5% | - |
| 41 to 1000 | 10 | 100% | - | - |

Ranks in between are filled in smoothly. You can change every value in `config.yml` or in the game: `/tieredsmp` > *Config*.

**Start.** Everyone online gets one random rank. The 40 special ranks go first. With fewer than 40 players, the special ranks nobody drew stay unused. With more, everyone else gets a random rank from 41 to 1000. Players who join later get a rank without bonuses.

**Stealing.** When a player kills another and at least one of them has a special rank, they swap ranks. Rank 352 kills rank 12 and becomes rank 12, the victim becomes rank 352.

> [!NOTE]
> This also works the other way around: when rank 5 kills rank 18, the killer drops to rank 18. If you only want swaps that improve the killer's rank, set `rank-swap.mode: UPGRADE_ONLY`.

**Extra inventory.** Ranks 20 and better can store items with `/einv`. When a rank gets worse, items in locked slots stay stored and come back as soon as the slots are unlocked again. Nothing is ever deleted.

## The slot machine

Each digit of the rank has its own reel. The reels stop from left to right, and with every stop fewer ranks are possible. Lights, sounds, boss bar and speed follow the tension:

| Moment | What players see |
|---|---|
| Intro | Titles, countdown, a growing ring of light |
| Lever | Click the lever or the green button. It pulls itself after 6 seconds. |
| Spinning | Reels with real braking, running lights, possible ranks in the action bar |
| A special rank is still possible | Orange lights, a heartbeat, longer spin |
| Special rank guaranteed | Flashing red and yellow lights, bells |
| Win | Winning screen of the tier: Mythic, Legendary, Epic, Rare, Uncommon or Vanilla |

Players who close the machine see the rest of the show as a title. While a machine is running, its player can neither take damage nor hurt others. Bonuses, name tags and placeholders keep the rank secret until the last reel stops.

Useful options in the `animation` section: `speed`, `lever.enabled`, `screen: HUD` (no menu, reels in the title) and `enabled: false` (ranks at once).

## Commands

`/tieredsmp` opens the menu. Aliases: `/tsmp` and `/tiered`.

| Command | What it does |
|---|---|
| `/tieredsmp start` | Deals new ranks to everyone online with the slot machine. Asks before it wipes a running season. |
| `/tieredsmp reroll [player]` | Rolls again for everyone online or for one player |
| `/tieredsmp randomize` | New random ranks for everyone online, without animation |
| `/tieredsmp setrank <player> <rank>` | Gives a player a rank. A previous owner gets the player's old rank. |
| `/tieredsmp removerank <player>` | Takes a rank away |
| `/tieredsmp swap <player1> <player2>` | Swaps two ranks |
| `/tieredsmp givebonus <player> [rank\|clear]` | Applies the bonuses again, or lends the bonuses of another rank until the player leaves |
| `/tieredsmp reset` | Removes all ranks and ends the season (asks first) |
| `/tieredsmp reload` | Loads `config.yml` again |
| `/tieredsmp debug [toggle\|slots [rank]]` | Shows the status, switches debug logging or previews the slot machine |
| `/tieredsmp info [player]` | Rank, bonuses and statistics |
| `/tieredsmp list [page]` | Everyone with a rank |
| `/tieredsmp help` | All commands you can use |
| `/einv` | Opens your extra inventory. Admins can add a player name. |
| `/playtime [player]` | Total playtime |

Admin commands also work for players who are offline.

## Permissions

| Permission | Default | Allows |
|---|---|---|
| `tieredsmp.admin` | Operators | All admin commands and menus |
| `tieredsmp.use` | Everyone | Player menu, rankings, info, playtime |
| `tieredsmp.einv` | Everyone | `/einv`, if the rank has slots |
| `tieredsmp.bypass` | Nobody | Kills by or of this player never swap ranks |

## Configuration

Everything is in `plugins/TieredSMP/config.yml`, with a comment for every option: values, messages, sounds, particles, colours, animation, menus, item names and permissions. Texts use [MiniMessage](https://docs.advntr.dev/minimessage/format.html).

- `/tieredsmp reload` activates your changes. Only the `storage` and `integrations` sections need a restart.
- If a value makes no sense, the console names it and the default value is used.
- If the file has a YAML error, a reload keeps the old settings. At a server start the plugin stays off until you fix it, so it can never open the wrong database.
- Changes made in the game keep your comments and formatting.
- After an update, new options are added to your file and the old file is kept as a backup.

## Placeholders and LuckPerms

With PlaceholderAPI:

| Placeholder | Example |
|---|---|
| `%tieredsmp_rank%`, `%tieredsmp_rank_colored%`, `%tieredsmp_rank_minimessage%` | `12` |
| `%tieredsmp_tier%`, `%tieredsmp_tier_colored%`, `%tieredsmp_tier_minimessage%` | `rare` |
| `%tieredsmp_special%` | `yes` |
| `%tieredsmp_hearts%`, `%tieredsmp_potion%`, `%tieredsmp_xp%`, `%tieredsmp_slots%` | `17.32`, `154%`, `+36%`, `26` |
| `%tieredsmp_kills%`, `%tieredsmp_deaths%`, `%tieredsmp_swaps%`, `%tieredsmp_stolen%`, `%tieredsmp_lost%` | `7` |
| `%tieredsmp_best_rank%` | `3` |
| `%tieredsmp_playtime%`, `%tieredsmp_playtime_hours%` | `2d 4h 10m`, `52` |
| `%tieredsmp_season%`, `%tieredsmp_season_running%`, `%tieredsmp_ranked_players%` | `1`, `yes`, `40` |
| `%tieredsmp_top_1%` to `%tieredsmp_top_1000%` | Name of the player with this rank |
| `%tieredsmp_top_1_playtime%`, `%tieredsmp_top_1_kills%`, `%tieredsmp_top_1_tier%` | For leaderboards |

With LuckPerms, permissions can depend on the rank through the contexts `tieredsmp:rank`, `tieredsmp:tier` and `tieredsmp:special`:

```
/lp group default permission set essentials.hat true tieredsmp:tier=mythic
```

With Vault and an economy plugin, `roll-reward` and `steal-reward` pay money.

## Storage

SQLite works without any setup. For MySQL or MariaDB set `storage.type: MYSQL`. Use a separate `table-prefix` for every server, because ranks are not shared between servers that run at the same time.

The database runs on its own thread. Rank changes are saved at once, everything else every 60 seconds and when the server stops. Extra inventories are saved two seconds after a change, together with the player's normal inventory. That protects against lost or duplicated items after a crash.

The tables are in [`sqlite.sql`](src/main/resources/schema/sqlite.sql) and [`mysql.sql`](src/main/resources/schema/mysql.sql).

## For developers

```
src/main/java/dev/tieredsmp
├── TieredSMPPlugin   creates all parts and connects them
├── animation         AnimationManager and the slot machine
├── api               events for other plugins
├── bonus             hearts, potion time, XP
├── command           commands and tab completion
├── config            loading, checking, editing and upgrading config.yml
├── display           tab list, name tags, chat
├── gui               GuiManager and all menus
├── integration       PlaceholderAPI, LuckPerms, Vault, bStats, update check
├── inventory         extra inventories
├── player            player data
├── rank              RankManager, rolling, stealing
├── season            start, reroll, reset
└── storage           DatabaseManager, SQLite and MySQL
```

Other plugins can listen to these events:

| Event | When |
|---|---|
| `RankSwapEvent` | Before a kill swaps two ranks. Can be cancelled. |
| `PlayerRankChangeEvent` | After any rank change, also for offline players |
| `PlayerRankRevealEvent` | When the slot machine shows a player their rank |

`./gradlew test` starts the whole plugin on a simulated server and checks ranks, kills, bonuses, menus, commands, storage and the slot machine.

**Usage statistics.** They are off until you register the plugin at [bStats](https://bstats.org/) and write your plugin id into `integrations.metrics.bstats-plugin-id`.

## Questions

**Can I change the name tags or the tab list?** Yes, in the `display` section. Plugins that manage scoreboards themselves, such as TAB, hide the name tags of TieredSMP. Use the placeholders in those plugins instead.

**A plugin gives effects that get longer and longer.** Add its cause to `bonuses.potion-duration.ignored-causes`, usually `PLUGIN`.

**How do I remove the plugin?** Run `/tieredsmp reset confirm` first, so everyone online loses their bonus hearts. A player who was offline keeps them until you run `/attribute <player> minecraft:max_health modifier remove tieredsmp:rank_health`.

**Which licence?** MIT, see [LICENSE](LICENSE). The slot machine is only an animation. There is no betting and no real money involved.
