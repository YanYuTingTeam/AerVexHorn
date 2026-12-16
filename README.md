# AerVexHorn

A Bukkit/Spigot 1.8.8 plugin that displays ServerShout messages with VexView 2.7.3.

## Build

Use JDK 8 (or a newer JDK able to compile Java 8), Maven, and a trusted **server plugin** JAR for VexView 2.7.3. The VexView dependency is not published by this repository. Install your own copy in the local Maven repository before building:

```sh
mvn install:install-file -Dfile=/path/to/VexView-2.7.3.jar -DgroupId=local.vexview -DartifactId=vexview -Dversion=2.7.3 -Dpackaging=jar -DgeneratePom=true
mvn clean package
```

The output is `target/AerVexHorn-1.0.jar`. The VexView server plugin is a provided dependency and must also be installed on the server. A VexView client mod is not a substitute for the server plugin JAR.

## Configuration and display

Set `servershout.channels` to the ServerShout channel names to display. The forwarding protocol requires a compatible ServerShout build; not all ServerShout versions provide it.

The existing `servershout:cast` v2 directed and v3 broadcast protocols remain supported. A v3 broadcast displays once for every online player on the receiving backend. This update works with the existing v2/v3 sender and does not require ServerShout PR #2.

Each recipient gets one native `sendFlowView` call per shout. Use the updated VexViewMod (Forge 1.8.9 or 1.12.2) to keep multiple shouts moving on the same line with one fading background. Stock 2.7.3 clients still show the text and the background switch, but replace the previous shout at the same height and ignore custom styling. The VexView Spigot plugin stays unchanged.

```yaml
flowview:
  height: 15
  background-transparency: 0.525
  background-height: 14
```

- `height` sets the top of the strip as a percentage of the scaled window height (0–100). The client keeps the strip inside the screen.
- `background-transparency` ranges from 0 (opaque) to 1 (hidden). The default matches the original peak alpha of 121/255. Existing `0.35` values stay darker. Set `0.525` to match the original.
- `background-height` is measured in scaled GUI pixels, with a minimum of 10. The strip expands to fit multiple lines and is capped at the screen height. Older configs can omit this key.

The plugin escapes VexView delimiters (`<S>`, `<#>`, `<##>`, `<#&>`, `<&>`) in the message before adding the optional style fields. Restart the backend after editing `plugins/AerVexHorn/config.yml`.

Run `mvn clean verify` for the display regression checks. Full proxy/backend/client rendering still needs an in-game check. Use the existing proxy interception of client `servershout:cast` messages and restrict direct access to the backend to trusted proxies.
