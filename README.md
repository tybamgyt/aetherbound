# Aetherbound (Fabric, Minecraft 1.21.11)
NOT YET COMPILED OR PLAY-TESTED. If the build fails, send the error text back to Claude.

## Build
Online: create a GitHub repository, upload everything in this folder (keep the hidden .github folder),
open the Actions tab, then download "aetherbound-jar".
On a PC with JDK 25: run `gradlew build` (Windows) or `./gradlew build`; the jar is in build/libs.

## Install
Install Fabric Loader for 1.21.11, then put the jar and Fabric API in your mods folder.

## Play
- Right-click a sword: elemental skill. Sneak + right-click with full energy: burst.
- Hit one enemy with two different elements for a reaction (extra damage).
- Mine Aether Crystal Ore (iron pickaxe or better). Sword recipe (vertical): crystal, element block, stick.
  Emberfang: coal block. Frostpetal: snow block. Stormcaller: copper block.
- Find shrines: /locate structure aether:shrine  (use a new world or unexplored chunks)
- Lyra gives quests, Sister Mira heals.
- Use a crystal on the Warden Altar: Storm Warden. Sneak while using it: Ember Tyrant.
- Effects quality: /aether quality low|medium|high
