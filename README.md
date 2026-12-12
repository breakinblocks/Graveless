# Graveless

Dying in Minecraft often means watching your items burn in the lava that killed you, or turning on keepInventory and losing the tension that makes the game more challenging. Graveless is meant to be a middle road. When you die, your belongings are kept safe wherever you died inside a ghost of your character. It stays there until you to come reclaim them by simply right clicking towards it even from some distance.

Unlike traditional gravestone mods, there is no in-world grave block to break and therefore nothing that can be destroyed or spawned beneath the void and it can't be lost in a rollback from a server crash as it saves at the exact moment your character inventory updates on your death separately from the world chunks. Your items are held by the world itself until you come back for them.

![A ghost standing at its death site with a pillar of light rising into the night sky](metadata/images/hero-ghost.png)

## Your ghost will be waiting for you

Graves appear as spirits by default. Pack makers and players can customize this in the client config or use `/gravelessappearance headstone`, `/gravelessappearance ledger`, or `/gravelessappearance cross` to choose a different look for their grave. Click the marker to reclaim your items, or sneak and click to browse them.

When you die, a spectral copy of you wearing your player's skin will appear at that spot and will be visible only to you and those you give permission to. A beacon of light will rise above it so you can spot it from hundreds of blocks away (configurable), and a glowing outline shows through terrain as you get closer.

When you are close enough a chat message will tell you that your spirit is within reach, at which point you can just look at it and right click to reclaim your belongings.

- Items return to the exact slots they were in when you died. This includes curios, trinkets and even cosmetic armors.
- Your experience comes back too.
- When reclaiming a whole grave, the spirit will keep any overflow that you don't have inventory space for until you're ready to grab it.
- You can Sneak and rich click instead of right clicking and the grave will open an in-game grave browser with that death selected so you can pick through it stack by stack rather than taking everything at once.

![The silver astral thread reaching from the ghost toward the player](metadata/images/astral-thread.png)

## Don't fear the reaper

Corpse runs can be a real pain when the thing that killed you is still waiting there camping your body. As you get back to your Spirit a Ward effect is placed on you. It makes you invisible, monsters ignore you completely and you gain night vision. The ward lasts for up to two minutes. Once you claim your grave it falls off within seconds though, so you'll need to get out quick. The ward is shipped off by default as it's an optional difficulty modifier that's left up to the pack or player to decide if they'd like it on or not. Toggle it on in the config and you can also tune its duration and range.

![Spirit Ward active: the player invisible while nearby monsters stand passive](metadata/images/spirit-ward.png)

## The Spirit Compass

Dying will give you a Spirit Compass when you respawn. The needle will point across toward your grave. The compass will disappear on its own once you have nothing left to recover from your grave. It never takes up space in your grave and it can never be lost with your other belongings as anytime you die the mod checks if you already have one and gives you one only if you don't.

You can right click the compass to see all of your graves select the one you want to track. It also lets you live preview its location and contents so you can see the terrain and coordinates to help make sure you're looking for the right death marker.

![The Spirit Compass pointing toward a distant grave beam](metadata/images/spirit-compass.png)

## Browse your deaths

The compass (or the `/graveless` command) opens a view of every grave you haven't yet claimed. Each one shows:

- When and where you died as well and what killed
- Every item in the grave and how many
- A miniature 3D diorama of the terrain around your spirit
- How far away it is, and how much experience is stored

When you're standing at the spirit the browser also lets you remove items one by one. Sneak and left click any slot to pull that stack into your inventory, reclaim the stored experience and optionally delete the item stack if it's something you would rather not carry. Taking single stacks needs you to be within claim range of the spirit.

![The grave browser: death list, inventory preview, and the 3D terrain diorama](metadata/images/browser.png)

## Bring friends, or don't

Your graves are visible and interactable only by you by default. Other players can't see your ghost or loot your items. If you want help recovering something dangerous, you can grant a friend access right from the grave browser which will then allow them to claim your grave for you. Only you and server staff can delete a grave outright. Revoke access the same way.

If you prefer playing without graves, with keep inventory or just oldschool drop-everything-on-the-ground style you can turn Graveless off for yourself entirely and your items will drop on death like vanilla. Each player on a server can decide
if they want this feature enabled or not.

## Nothing is ever lost

Graveless was built around the idea that your items always survive. A few of the ways the mod tries to keeps that promise are:

- Graves never expire. Log in a month later and your ghost will still be there waiting.
- Items from other mods are captured. This includes equipped Curios and accessories, which return to the exact slots they came from.
- Strange modded items with oversized stacks or broken data cannot corrupt your graves. They are corrected on capture, and even an completely unreadable item will only be logged and skipped, never impacting the rest of the grave.
- Deaths in the void leave the ghost floating at a reachable height instead of at the bottom of the world.
- Every death is also written to a permanent backup on the server, and staff can revive any backup as a fresh grave in a couple of clicks, even for graves that were already claimed or deleted.
- Server operators get the full toolkit in the same browser so they can view any player's graves, preview the exact contents, restore everything remotely, pull out a single item, teleport to the site, or bring back a backup.

![Admin view of the grave browser with the backups overlay open](metadata/images/browser-admin.png)

## Commands

| Command | What it does |
|---|---|
| `/graveless` | Open the grave browser |
| `/graveless allow <player>` | Let a friend see and claim your graves |
| `/graveless deny <player>` | Take that permission back |
| `/graveless clear` | Remove everyone from your access list |
| `/graveless disable` / `enable` | Opt out of graves (vanilla drops) or back in |
| `/graveless list` | List your graves in chat |
| `/graveless restore <player>` | Operators: restore a grave to a player from anywhere |
| `/graveless backups <player>` | Operators: list a player's death backups |
| `/graveless restorebackup <player> <#>` | Operators: revive a backup as a live grave |
| `/graveless prune player <player> [keep]` | Operators: delete a player's oldest backup files |
| `/graveless prune all [keep]` | Operators: do the same for everyone on the server |

## For server owners

Everything meaningful is configurable. The defaults:

| Setting | Default |
|---|---|
| Graves kept per player | 30, oldest dropped first |
| Archived backups kept per player | Unlimited (`-1`). Set a number to cap the folder on disk |
| Ghost visibility range | 256 blocks |
| Claim range | 16 blocks, working through walls unless you enable the line of sight requirement |
| Spirit Ward | Off. Turn it on to be granted the ward within 256 blocks of your own grave |
| Spirit Ward duration | 2 minutes, fading 1 second after you claim |

Every death also writes a backup file under `world/graveless/<uuid>/`. Those files are never removed by claiming or deleting a grave, so on a long-running server the folder only grows. Set `max_backups_per_player` to cap it at whatever you feel is right for your server. The oldest files are deleted as soon as a new death pushes a player over the limit. `/graveless prune` applies the same limit on demand, or a one-off limit if you pass a keep count.

## Requirements

Minecraft 26.1 on either NeoForge or Fabric. Works in singleplayer and on servers.

| Loader | Jar | Also needs |
|---|---|---|
| NeoForge | `graveless-neoforge-<mc>-<version>.jar` | nothing |
| Fabric | `graveless-fabric-<mc>-<version>.jar` | Fabric API, Forge Config API Port |

Curios is supported on NeoForge when present. Trinkets Updated is supported on both loaders when present. Accessories support on Fabric is waiting on an Accessories build for 26.1.

## License

PolyForm Shield License 1.0.0 AND PolyForm Perimeter License 1.0.0. Use must comply with both. See [LICENSE.md](LICENSE.md).
