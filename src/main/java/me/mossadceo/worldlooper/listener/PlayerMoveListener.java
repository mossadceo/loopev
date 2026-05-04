package me.mossadceo.worldlooper.listener;

import me.mossadceo.worldlooper.service.BorderService;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class PlayerMoveListener implements Listener {

    private final JavaPlugin plugin;
    private final BorderService borderService;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    public PlayerMoveListener(JavaPlugin plugin, BorderService borderService) {
        this.plugin = plugin;
        this.borderService = borderService;
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();

        if (from.getWorld() == null || to.getWorld() == null || !from.getWorld().equals(to.getWorld())) {
            return;
        }

        if (from.getX() == to.getX() && from.getZ() == to.getZ()) {
            return;
        }

        BorderService.LoopResult result = borderService.tryLoop(event.getPlayer(), to);
        if (result == BorderService.LoopResult.NO_SAFE_LOCATION) {
            event.getPlayer().sendMessage(message("no-safe-location"));
        }
    }

    private net.kyori.adventure.text.Component message(String key) {
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        String text = plugin.getConfig().getString("messages." + key, "");
        return miniMessage.deserialize(prefix + text);
    }
}
