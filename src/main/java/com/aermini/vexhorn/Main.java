package com.aermini.vexhorn;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import lk.vexview.api.VexViewAPI;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.Messenger;
import org.bukkit.plugin.messaging.PluginMessageListener;

public class Main extends JavaPlugin implements PluginMessageListener {
    private static final String CHANNEL = "servershout:cast";
    private static final int BROADCAST_TYPE = 1;
    private Set<String> channels = Collections.emptySet();
    private FlowLayout flow;
    private ShoutForm form;

    @Override
    public void onEnable() {
        this.saveDefaultConfig();
        this.channels = new HashSet<>(this.getConfig().getStringList("servershout.channels"));
        this.flow = new FlowLayout(this.getConfig());
        Bukkit.getMessenger().registerIncomingPluginChannel(this, CHANNEL, this);
        if (Bukkit.getPluginManager().isPluginEnabled("fakeGerm")) {
            form = new ShoutForm(this);
            Bukkit.getPluginManager().registerEvents(form, this);
            Bukkit.getMessenger().registerIncomingPluginChannel(this, ShoutForm.CHANNEL, form);
            Bukkit.getMessenger().registerOutgoingPluginChannel(this, ShoutForm.CHANNEL);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("aervexhorn.open")) {
            sender.sendMessage("§c你没有使用此命令的权限");
            return true;
        }
        if (args.length < 1 || args.length > 2 || !"open".equalsIgnoreCase(args[0])) return false;
        if (args.length == 1 && !(sender instanceof Player)) {
            sender.sendMessage("§c控制台用法: /aervexhorn open <玩家>");
            return true;
        }
        Player target = args.length == 2 ? Bukkit.getPlayerExact(args[1]) : (Player) sender;
        if (target == null || !target.isOnline()) sender.sendMessage("§c玩家不在线");
        else if (form == null || !Bukkit.getPluginManager().isPluginEnabled("fakeGerm"))
            sender.sendMessage("§c请在此子服安装并启用支持表单的 fakeGerm");
        else form.open(target);
        return true;
    }

    @Override
    public void onDisable() {
        Bukkit.getMessenger().unregisterIncomingPluginChannel(this, CHANNEL, this);
        if (form != null) {
            Bukkit.getMessenger().unregisterIncomingPluginChannel(this, ShoutForm.CHANNEL, form);
            Bukkit.getMessenger().unregisterOutgoingPluginChannel(this, ShoutForm.CHANNEL);
            form = null;
        }
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] data) {
        if (!this.isEnabled() || !CHANNEL.equals(channel) || data.length > Messenger.MAX_MESSAGE_SIZE) {
            return;
        }
        try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(data))) {
            int version = input.readUnsignedByte();
            String playerId = null;
            if (version == 2) {
                playerId = input.readUTF();
            } else if (version == 3 && input.readUnsignedByte() != BROADCAST_TYPE) {
                return;
            } else if (version != 3) {
                return;
            }
            String channelName = input.readUTF();
            String text = input.readUTF();
            UUID uuid = playerId == null ? null : UUID.fromString(playerId);
            if ((playerId != null && !uuid.toString().equals(playerId)) || channelName.isEmpty()
                    || !this.channels.contains(channelName)
                    || input.available() != 0) {
                return;
            }
            String safeText = this.flow.format(text);
            Runnable task = uuid == null ? () -> this.broadcast(safeText) : () -> this.send(uuid, safeText);
            if (Bukkit.isPrimaryThread()) {
                task.run();
            } else {
                Bukkit.getScheduler().runTask(this, task);
            }
        } catch (IOException | IllegalArgumentException ignored) {
        }
    }

    private void send(UUID uuid, String text) {
        if (!this.isEnabled()) {
            return;
        }
        Player player = Bukkit.getPlayer(uuid);
        if (player != null && player.isOnline()) {
            this.addFlow(player, text);
        }
    }

    private void broadcast(String text) {
        if (!this.isEnabled()) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.isOnline()) {
                this.addFlow(player, text);
            }
        }
    }

    private void addFlow(Player player, String text) {
        VexViewAPI.sendFlowView(player, text, this.flow.height, this.flow.background);
    }
}
