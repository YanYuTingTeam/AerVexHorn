package com.aermini.vexhorn;

import cn.yanyuting.rainx.RainXPlugin;
import cn.yanyuting.rainx.api.RainXEvent;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.messaging.PluginMessageListener;

final class ShoutForm implements Listener, PluginMessageListener {
    static final String CHANNEL = "servershout:horn";
    private final Main plugin;
    private final RainXPlugin rainX;
    private final Map<UUID, Pending> pending = new HashMap<>();
    private final Map<UUID, Long> sent = new HashMap<>();

    private static final class Pending {
        final UUID id = UUID.randomUUID();
        final RainXEvent event;

        Pending(RainXEvent event) {
            this.event = event;
        }
    }

    static ShoutForm connect(Main plugin) {
        Plugin provider = Bukkit.getPluginManager().getPlugin("RainX");
        if (!(provider instanceof RainXPlugin)) {
            plugin.getLogger().warning("RainX 接口不匹配，已停用大喇叭表单，悬浮广播仍可用。");
            return null;
        }
        return new ShoutForm(plugin, (RainXPlugin) provider);
    }

    private ShoutForm(Main plugin, RainXPlugin rainX) {
        this.plugin = plugin;
        this.rainX = rainX;
    }

    boolean ready() {
        return plugin.isEnabled() && rainX.isEnabled() && Bukkit.getPluginManager().getPlugin("RainX") == rainX;
    }

    void open(Player player) {
        Runnable show = () -> {
            if (!ready() || !player.isOnline()
                    || Bukkit.getPlayer(player.getUniqueId()) != player) return;
            try {
                rainX.openGui(player, "shout");
            } catch (IllegalArgumentException ex) {
                player.sendMessage("§c大喇叭界面未就绪, 请联系管理员");
            }
        };
        Plugin shout = Bukkit.getPluginManager().getPlugin("ServerShout");
        if (shout != null && shout.isEnabled()) {
            try {
                // 余额占位符首次未命中时会先返回 0, 等子服异步加载完再打开.
                shout.getClass().getMethod("prepareShoutBalance", UUID.class, Runnable.class)
                        .invoke(shout, player.getUniqueId(), show);
                return;
            } catch (ReflectiveOperationException ex) {
                plugin.getLogger().warning("无法预载大喇叭余额, 请检查子服 ServerShout 版本");
            }
        }
        show.run();
    }

    @EventHandler
    public void submit(RainXEvent event) {
        if (!ready() || !"shout".equals(event.getUiId()) || !"default.submit".equals(event.getComponentId())
                || !"onClick".equals(event.getTrigger()) || !"aervexhorn.submit".equals(event.getAction())) return;
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        if (!player.isOnline() || Bukkit.getPlayer(uuid) != player || pending.containsKey(uuid)
                || Long.valueOf(event.getWindowId()).equals(sent.get(uuid))) return;
        String text = event.getInput("default.input");
        if (text == null || text.length() > 50 || text.trim().isEmpty()) {
            rainX.callGuiEvent(event, "empty");
            return;
        }
        Pending request = new Pending(event);
        pending.put(uuid, request);
        try {
            player.sendPluginMessage(plugin, CHANNEL, encode(request.id, text));
        } catch (IOException | RuntimeException ex) {
            pending.remove(uuid, request);
            rainX.callGuiEvent(event, "unavailable");
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (pending.remove(uuid, request) && ready()) rainX.callGuiEvent(event, "timeout");
        }, 300L);
    }

    static byte[] encode(UUID id, String text) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeByte(1);
            out.writeLong(id.getMostSignificantBits());
            out.writeLong(id.getLeastSignificantBits());
            out.writeUTF(text);
        }
        return bytes.toByteArray();
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] data) {
        if (!CHANNEL.equals(channel) || data.length < 20 || data.length > 40 || !ready()) return;
        UUID uuid = player.getUniqueId();
        Pending request = pending.get(uuid);
        if (request == null || request.event.getPlayer() != player) return;
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            if (in.readUnsignedByte() != 2 || !request.id.equals(new UUID(in.readLong(), in.readLong()))) return;
            String result = in.readUTF();
            if (in.available() != 0) return;
            switch (result) {
                case "SENT": sent.put(uuid, request.event.getWindowId()); break;
                case "SENSITIVE": case "EMPTY": case "BUSY": case "INSUFFICIENT":
                case "COOLDOWN": case "UNAVAILABLE": break;
                default: return;
            }
            pending.remove(uuid);
            rainX.callGuiEvent(request.event, result.toLowerCase(java.util.Locale.ROOT));
        } catch (IOException ignored) {
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        pending.remove(uuid);
        sent.remove(uuid);
    }
}
