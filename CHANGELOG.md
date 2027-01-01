# Changelog

## 1.6.0 for Minecraft 26.2

- Redesigned the grave browser.
- Added in-game settings, including server settings for operators, and an appearance picker.
- Holding the Spirit Compass shows the distance and direction to your grave.
- Most Graveless chat messages are now notices. Your death coordinates still appear in chat.
- Escape closes the open panel before the grave browser.
- Messages about another player's grave now use that player's name.
- Fixed far blocks covering near ones, and grave stones not showing, in the grave browser scene.
- Added Armor Cosmetic support. Cosmetic armor goes into the grave and returns to its cosmetic slots.
- Fixed a grave's items and xp being lost when it was claimed just as the player died.
- Admin restores and `/graveless restore` now refuse while the target player is dead.
- Fixed soulbound items going into the grave instead of staying with the player on NeoForge.
- Fixed items being duplicated when a player was killed with a magnetic weapon.
- Deaths whose drops never arrive are now saved to a grave at the end of the same tick instead of on respawn.

## 1.4.0 for Minecraft 26.2

- Choose a standing spirit, carved headstone, quill ledger tomb, or limestone cross with `/gravelessappearance <spirit|headstone|ledger|cross>`. Your choice applies immediately to existing graves in the world and in the grave browser.
- The default spirit now stands with its arms at its sides.
- Your first death handled by Graveless shows a one-time chat hint for the appearance command. Modpacks can disable it by setting `show_grave_appearance_hint = false` under `[general]` in `config/graveless-client.toml`.

## 1.3.3

- The browser and the backups command now show whether a grave is live, claimed, deleted, or removed at the grave limit.
- Long translated button labels now fit their controls. Added Brazilian Portuguese translations.
- Trinkets Updated equipment now returns to its original slots on Fabric and NeoForge. Curios items kept on death have their temporary slot markers removed.
- Fixed a death losing every item when the drop event never arrived, such as a disconnect or crash between dying and the grave being written. The pending items are now saved on respawn or logout instead of discarded.
- Fixed graves storing negative xp and returning nothing for players above about 21,800 levels. (breakinblocks/Graveless#3)

## 1.3.2

- Fixed the Spirit Compass blocking full inventory recovery and displacing restored items from their original slots.
- Fixed restore failures discarding items still waiting in a grave.
- Fixed trusted players being unable to view and extract grave contents in the browser.
- Fixed ghosts persisting across dimension changes and respawns on Fabric.
- Fixed through-wall claiming when the line of sight requirement is disabled.
- Fixed Spirit Ward ending before its configured linger expires and removing existing potion effects.
- Fixed sneaking and clicking above the item grid extracting an item.

## 1.3.1

- Fixed clicking a ghost doing nothing. A bad cooldown check blocked every claim, sneak-to-open and extraction.

## 1.3.0

- Sneak and click a ghost to open that grave in the browser instead of claiming it.
- Sneak + left click a slot in the browser to take back a single stack. Owners and granted players need to be
  in claim range, operators do not.
- Added a button to reclaim a grave's stored xp without the items.

## 1.2.1

- Fixed grave claiming often taking several clicks. Clicks register with a block behind the ghost, and
  right-click claiming works while holding an item.
- Added a `show_beam` client setting to turn off the light beam above graves.

## 1.2.0

- Added `max_backups_per_player` to cap the per-death backup files under `world/graveless/<uuid>/`. Defaults to
  `-1`, which keeps every file as before.
- Added `/graveless prune player <player> [keep]` and `/graveless prune all [keep]` to trim an existing archive.
  Falls back to the configured limit and refuses to run while retention is unlimited.
- Added a game test suite: `./gradlew :neoforge:runGameTestServer`.

## 1.1.0

- Added Fabric support. Graveless now ships `graveless-neoforge-*` and `graveless-fabric-*`.
- Fabric needs Fabric API and Forge Config API Port. Configs use the same format and file names on both loaders,
  so an existing `graveless-server.toml` carries over. Curios is NeoForge only; Accessories is waiting on an
  Accessories build for 26.1.
- Spirit Ward is now off by default. Existing configs are untouched; set `protection_enabled = true` to
  turn it back on.

## 1.0.0

Initial release.
