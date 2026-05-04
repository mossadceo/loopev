package me.mossadceo.worldlooper.service;

import me.mossadceo.worldlooper.util.TeleportUtil;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class BorderService {

    private static final double DEFAULT_INWARD_OFFSET = 0.5D;
    private static final long DEFAULT_COOLDOWN_MILLIS = 500L;

    private final JavaPlugin plugin;
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    public BorderService(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public LoopBorder setBorder(World world, double x1, double z1, double x2, double z2) {
        LoopBorder border = new LoopBorder(
                Math.min(x1, x2),
                Math.min(z1, z2),
                Math.max(x1, x2),
                Math.max(z1, z2)
        );

        String path = "worlds." + world.getName();
        plugin.getConfig().set(path + ".min-x", border.minX());
        plugin.getConfig().set(path + ".min-z", border.minZ());
        plugin.getConfig().set(path + ".max-x", border.maxX());
        plugin.getConfig().set(path + ".max-z", border.maxZ());
        plugin.saveConfig();

        return border;
    }

    public boolean removeBorder(World world) {
        String path = "worlds." + world.getName();
        if (!plugin.getConfig().isConfigurationSection(path)) {
            return false;
        }

        plugin.getConfig().set(path, null);
        plugin.saveConfig();
        return true;
    }

    public void tryLoop(Player player, Location to) {
        World world = player.getWorld();
        LoopBorder border = getBorder(world);
        if (border == null) {
            return;
        }

        double inwardOffset = getInwardOffset();
        double targetX = to.getX();
        double targetZ = to.getZ();
        boolean crossed = false;

        if (targetX <= border.minX()) {
            targetX = border.maxX() - inwardOffset;
            crossed = true;
        } else if (targetX >= border.maxX()) {
            targetX = border.minX() + inwardOffset;
            crossed = true;
        }

        if (targetZ <= border.minZ()) {
            targetZ = border.maxZ() - inwardOffset;
            crossed = true;
        } else if (targetZ >= border.maxZ()) {
            targetZ = border.minZ() + inwardOffset;
            crossed = true;
        }

        if (!crossed || isOnCooldown(player)) {
            return;
        }

        cooldowns.put(player.getUniqueId(), System.currentTimeMillis());

        Vector velocity = player.getVelocity();
        double finalTargetX = targetX;
        double finalTargetZ = targetZ;
        int targetBlockX = Location.locToBlock(finalTargetX);
        int targetBlockZ = Location.locToBlock(finalTargetZ);

        TeleportUtil.runAtLocation(plugin, world, targetBlockX, targetBlockZ, () -> {
            Location safeLocation = findSafeLocation(world, finalTargetX, finalTargetZ, to.getYaw(), to.getPitch());
            if (safeLocation == null) {
                sendUnsafeDestination(player);
                return;
            }

            TeleportUtil.teleportPlayer(plugin, player, safeLocation, velocity, () -> sendUnsafeDestination(player));
        });
    }

    public LoopBorder getBorder(World world) {
        String path = "worlds." + world.getName();
        if (!plugin.getConfig().isConfigurationSection(path)) {
            return null;
        }

        return new LoopBorder(
                plugin.getConfig().getDouble(path + ".min-x"),
                plugin.getConfig().getDouble(path + ".min-z"),
                plugin.getConfig().getDouble(path + ".max-x"),
                plugin.getConfig().getDouble(path + ".max-z")
        );
    }

    private boolean isOnCooldown(Player player) {
        Long lastTeleport = cooldowns.get(player.getUniqueId());
        return lastTeleport != null && System.currentTimeMillis() - lastTeleport < getTeleportCooldownMillis();
    }

    private Location findSafeLocation(World world, double x, double z, float yaw, float pitch) {
        int blockX = Location.locToBlock(x);
        int blockZ = Location.locToBlock(z);
        int highestY = Math.min(world.getHighestBlockYAt(blockX, blockZ), world.getMaxHeight() - 3);

        for (int groundY = highestY; groundY >= world.getMinHeight(); groundY--) {
            Block ground = world.getBlockAt(blockX, groundY, blockZ);
            Block feet = world.getBlockAt(blockX, groundY + 1, blockZ);
            Block head = world.getBlockAt(blockX, groundY + 2, blockZ);

            if (isSafeGround(ground) && isSafeSpace(feet) && isSafeSpace(head)) {
                return new Location(world, x, groundY + 1.0D, z, yaw, pitch);
            }
        }

        return null;
    }

    private boolean isSafeGround(Block block) {
        Material type = block.getType();
        return type.isSolid() && !block.isLiquid() && !isUnsafe(type);
    }

    private boolean isSafeSpace(Block block) {
        Material type = block.getType();
        return block.isPassable() && !block.isLiquid() && !isUnsafe(type);
    }

    private boolean isUnsafe(Material type) {
        return switch (type) {
            case CACTUS,
                 CAMPFIRE,
                 FIRE,
                 LAVA,
                 MAGMA_BLOCK,
                 POWDER_SNOW,
                 SOUL_CAMPFIRE,
                 SOUL_FIRE,
                 SWEET_BERRY_BUSH,
                 WATER,
                 WITHER_ROSE -> true;
            default -> false;
        };
    }

    private double getInwardOffset() {
        return Math.max(0.0D, plugin.getConfig().getDouble("inward-offset", DEFAULT_INWARD_OFFSET));
    }

    private long getTeleportCooldownMillis() {
        return Math.max(0L, plugin.getConfig().getLong("teleport-cooldown-ms", DEFAULT_COOLDOWN_MILLIS));
    }

    private void sendUnsafeDestination(Player player) {
        TeleportUtil.runForPlayer(plugin, player, () -> {
            if (player.isOnline()) {
                player.sendMessage(message("unsafe-destination", "no-safe-location"));
            }
        });
    }

    private net.kyori.adventure.text.Component message(String key, String fallbackKey) {
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        String text = plugin.getConfig().getString("messages." + key);
        if (text == null) {
            text = plugin.getConfig().getString("messages." + fallbackKey, "");
        }
        return miniMessage.deserialize(prefix + text);
    }

    public record LoopBorder(double minX, double minZ, double maxX, double maxZ) {
    }
}
