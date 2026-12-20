# zSkins

zSkins is a Paper plugin for Minecraft that lets players change their skins through commands and an interactive inventory GUI. It includes favorites, random skin selection, a persistent texture cache, session skin restoration, and fully customizable messages.

Author: [t.me/x_zloy](https://t.me/x_zloy)

## Features

- Change your own skin or another online player's skin.
- Reset a player to their default Minecraft skin.
- Open an interactive skin menu with paginated favorites.
- Add and remove favorite skins.
- Choose a random favorite skin.
- Cache Mojang texture responses to reduce API requests.
- Restore the selected skin when a player rejoins.
- Manage the cache from commands or the settings menu.
- Customize every message, menu title, help command, and command description in one `config.yml` file.
- Write messages as quoted strings or multi-line `|-` block scalars.
- Use legacy color codes with either `&` or `§`.
- Use percent-wrapped placeholders such as `%ph1%` and `%ph2%`.

## Compatibility

- Paper server with API version 1.21 or newer.
- The project is built against Paper API `1.21.9-R0.1-SNAPSHOT`.
- Java 21 or newer is required to build the project.
- Java 21 or newer is required on the server.

## Commands

All commands require the `zskins.command.skin` permission.

| Command | Description |
| --- | --- |
| `/skin` | Open the main skin menu. |
| `/skin help` | Show the complete command help without pages. |
| `/skin set <skinName>` | Change your own skin. |
| `/skin set <skinName> <targetName>` | Change another online player's skin. |
| `/skin default` | Reset your own skin. |
| `/skin default <targetName>` | Reset another online player's skin. |
| `/skin random` | Apply a random favorite skin to yourself. |
| `/skin random <targetName>` | Apply a random favorite skin to another player. |
| `/skin favorites add <skinName>` | Add a skin to your favorites. |
| `/skin favorites remove <skinName>` | Remove a skin from your favorites. |
| `/skin settings` | Open the settings menu. |
| `/skin cache clear` | Clear the texture cache. |
| `/skin cache remove <skinName>` | Remove one cached skin. |
| `/skin cache info` | Show cache statistics. |
| `/skin update` | Refresh your current skin from Mojang. |
| `/skin update <targetName>` | Refresh another player's current skin. |

The permission defaults to operators. Server administrators can grant it to other groups with a permissions plugin.

## Installation

1. Build the plugin or download the `zSkins-1.0.2.jar` release artifact.
2. Copy the jar into the `plugins` folder of your Paper server.
3. Restart the server.
4. Edit `plugins/zSkins/config.yml` if you want to change messages, menu titles, colors, or cache settings.

On first start, the plugin creates its configuration and data files in the `plugins/zSkins` directory.

## Configuration

All messages and menu texts are stored in `config.yml`. There is no language folder and no language selector.

### Colors

Both legacy color formats are supported:

```yaml
messages:
  player-not-found: "&cPlayer &e%ph1% &cwas not found."
  cache-cleared: "§aCache cleared."
```

Supported codes include `&0` through `&9`, `&a` through `&f`, `&k` through `&o`, `&r`, and their `§` equivalents.

## Building from source

Requirements:

- JDK 21 or newer
- Maven

Run Maven:

```bash
mvn clean package
```

On Windows, you can also run:

```bat
build.bat
```

The Maven artifact is written to `target/zSkins-1.0.2.jar`. `build.bat` also copies it to the project root as `zSkins-1.0.2.jar`.

## Source layout

```text
src/main/java/ru/zskins/
├── Main.java
├── SkinData.java
├── command/
├── event/
├── item/
├── manager/
├── menu/
├── type/
└── util/
src/main/resources/
├── config.yml
├── favorites.yml
├── plugin.yml
└── skins.yml
```

## Documentation

See [RELEASE.md](RELEASE.md) for the release description, recommended GitHub topics, and a ready-to-use repository description.
