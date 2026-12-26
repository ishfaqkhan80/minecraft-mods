# ⚡ Epic Mods

**Mods that make the world explode, fly and rise from the ground.**
For Minecraft Java Edition 26.4.1 with Fabric.

| | Mod | What it does |
|:-:|---|---|
| 🕳️ | **Black Hole Grenade** | Swallows trees, cows and ground, then blows it all back out |
| 🔨 | **Thor's Hammer** | Lightning jumps from enemy to enemy before the hammer flies back |
| ☄️ | **Meteor Staff** | The sky turns red, and a meteor leaves diamonds in the crater |
| 🌪️ | **Tornado in a Bottle** | Let it loose, and ride it |
| 🏰 | **Castle Bomb** | A castle flies together block by block |
| 🌈 | **Bifrost** | Shoot out a rainbow bridge and run across it |
| 🗿 | **The Titan Awakens** *(coming later)* | A hillside rises up as a giant |
| ⏱️ | **Time Stop** *(coming later)* | Everything freezes except you |
| 👥 | **Shadow Army** *(coming later)* | Defeated monsters rise again and fight for you |
| 🖐️ | **Jedi Glove** *(coming later)* | Lift and throw things with your mind |

## 🎮 How to play

**Press M in the game.** The menu shows every mod, what it does and how to craft it.

- **Get it** gives you the item in Creative mode. In Survival, use the recipe.
- **Undo** puts the world back the way it was before the last blast. It remembers the last 20 until you close the world.
- **Shake** and **Flashes** turn the strongest effects down or off.

Hold the item and right-click to use it. **Try the mods in a new world first.** Several of them destroy the terrain on purpose.

The same things work in chat: `/epicmods undo` and `/epicmods get <mod>`.

## 🚀 Install

### With the normal Minecraft launcher (Windows)

**You need:** Minecraft Java Edition, started at least once.

1. Close Minecraft and the Minecraft launcher.
2. Get this repo: `git clone`, or **Code → Download ZIP** and unpack it.
3. Open PowerShell in the folder and run:

   ```powershell
   powershell -ExecutionPolicy Bypass -File .\installer.ps1
   ```

4. Open the launcher, choose the profile **fabric-loader-26.4.1** and press **Play**.

The script installs Fabric and the whole pack. It is safe to run again. Your worlds are not touched, and other versions of the same mods are moved to `mods-old` instead of being deleted.

### With Modrinth App or Prism Launcher

Import the `.mrpack` file in the `dist/` folder as a new instance. The app downloads the rest.

### What is in the pack

The Epic Mods, plus three mods from others: Fabric API (required), and Sodium and Lithium, which make the game run faster.

## 🔄 Update

Close Minecraft, get the latest version with `git pull` (or download the ZIP again), and run the script again.

## 🤖 For Claude Code

When someone asks you to install the mods:

1. Check that `dist/` contains exactly one `.mrpack` file. If not, say that the pack is missing, and stop.
2. Ask the user to close Minecraft and the launcher. Do not close them yourself, because unsaved progress could be lost.
3. Run `installer.ps1` from the root folder with the command above. If Minecraft is somewhere other than `%APPDATA%\.minecraft`, add `-MinecraftDir "<folder>"`.
4. Success is exit code `0` and a line starting with `DONE:`. On failure, the line starting with `ERROR:` explains what to do.
5. Check that the `mods` folder in Minecraft contains the `.jar` files from `dist/`, plus `fabric-api`, `sodium` and `lithium`.
6. Tell the user which profile to choose, which mods were installed, and that **M** opens the menu.

Do not delete other mods, worlds or settings. The script lists other mods it finds. If they do not support the right Minecraft version, they can stop the game from starting. Ask the user before you move them.

## 🛠️ If something does not work

| Problem | Solution |
|---|---|
| "Could not find Minecraft Java Edition" | Start the game once from the launcher, close it and try again |
| "Minecraft or the launcher seems to be open" | Close both. Other Java programs can also trigger this, so close them too |
| The Fabric profile is missing | Restart the launcher and look under **Installations**, with **Modded** turned on |
| The game stops while starting | Read the message from Fabric. Usually another mod does not support this version |
| M does nothing | Another mod may use the same key. Change it under **Options → Controls → Key Binds → Epic Mods** |

Logs are in `%APPDATA%\.minecraft\logs\latest.log`.

## 👩‍💻 For developers

The plan and the structure are described in [plan.md](plan.md) (in Norwegian). All version numbers are in [gradle.properties](gradle.properties). New mods are made with the skill in [.claude/skills/minecraft-mod](.claude/skills/minecraft-mod/SKILL.md).
