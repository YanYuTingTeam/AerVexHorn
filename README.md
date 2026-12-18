# AerVexHorn

A Bukkit/Spigot 1.8.8 plugin that displays ServerShout messages with VexView 2.7.3.

## Build

Use JDK 8 (or a newer JDK able to compile Java 8), Maven, and a trusted **server plugin** JAR for VexView 2.7.3. The VexView dependency is not published by this repository. Install your own copy in the local Maven repository before building. Also run `mvn install` in the RainX project to provide `cn.yanyuting:RainX:1.0.0` for compilation. Neither dependency is bundled in AerVexHorn:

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

## Shout form (RainX)

The form is optional. Display-only servers need VexView, but neither a local ServerShout installation nor RainX. The submission path requires the BungeeCord build of ServerShout, not just a standalone RainX server.

When RainX is enabled on the backend, players can open the shout form instead of typing the `!` chat prefix. The command requires `aervexhorn.open` (default: op):

```
/aervexhorn open [player]
```

Players may omit the player to open the form for themselves. The console must name an online player, which is the usual way to bind the form to an NPC from the sub-server console. The form needs a RainX build with `-input-error` and a RainX Client or yytMod build that understands message 83.

1. Install ServerShout, AerRegexFilter and RainX on BungeeCord. Merge this repository's [RainX](RainX/) directory into the **proxy's** `plugins/RainX/` directory. It contains [ui/shout.yml](RainX/ui/shout.yml) and all three [textures](RainX/textures/shout/). Preserve the current configuration and player files.
2. Install AerVexHorn, VexView and the same RainX JAR on each submitting Bukkit backend. Set `spigotMode: proxy` on the backend, configure its RainX bridge with the proxy's `console.key` and include that backend in `allowedBackends` if restricted. Never ship this key to clients.
3. For `%servershout_balance_SHOUT%`, install PlaceholderAPI and ServerShout (Java 17) on that backend with the same database and `SHOUT` token as the proxy. AerVexHorn preloads the balance before opening the window.
4. Restart after updating JARs. Test with `aervexhorn open Steve` from the backend console. For later UI-only edits run `/prainx reload` on the proxy.

Clicking submit sends `servershout:horn` version 1 (request UUID and at most 50 characters) to the ServerShout proxy. The text is never parsed as a command, and the form does not require `servershout.cmdshout`; direct chat starting with the `!` prefix still does. The proxy applies the same `SHOUT_CHANNEL` checks as a direct shout, with the sensitive-word check first: a match never charges or broadcasts. The result comes back on the same channel as version 2 (request UUID and one of `SENT`, `SENSITIVE`, `EMPTY`, `BUSY`, `COOLDOWN`, `INSUFFICIENT`, `UNAVAILABLE`) and is delivered to the original window through the callbacks in `shout.yml`: `sent` closes the window, the other results show their `-input-error` text above the input box (for example `存在敏感词`) and keep the typed text. A request without an answer within 15 seconds shows `timeout` and is not sent again automatically.

If the proxy does not run AerRegexFilter, or the filter is not ready, the shout fails with `UNAVAILABLE` and nothing is charged. The proxy/backend pair has to be updated together; the version 1 form channel is rejected from clients and only accepted from the backend server where the player is connected.
