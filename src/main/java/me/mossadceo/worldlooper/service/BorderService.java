package me.mossadceo.worldlooper.service;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class BorderService {

    private static final double INWARD_OFFSET = 0.5D;
    private static final long COOLDOWN_MILLIS = 500L;

    private final JavaPlugin plugin;
    private final Map<UUID, Long> cooldowns = new HashMap<>();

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

    public LoopResult tryLoop(Player player, Location to) {
        LoopBorder border = getBorder(player.getWorld());
        if (border == null) {
            return LoopResult.NONE;
        }

        double targetX = to.getX();
        double targetZ = to.getZ();
        boolean crossed = false;

        if (targetX <= border.minX()) {
            targetX = border.maxX() - INWARD_OFFSET;
            crossed = true;
        } else if (targetX >= border.maxX()) {
            targetX = border.minX() + INWARD_OFFSET;
            crossed = true;
        }

        if (targetZ <= border.minZ()) {
            targetZ = border.maxZ() - INWARD_OFFSET;
            crossed = true;
        } else if (targetZ >= border.maxZ()) {
            targetZ = border.minZ() + INWARD_OFFSET;
            crossed = true;
        }

        if (!crossed || isOnCooldown(player)) {
            return LoopResult.NONE;
        }

        cooldowns.put(player.getUniqueId(), System.currentTimeMillis());

        Location safeLocation = findSafeLocation(player.getWorld(), targetX, targetZ, to.getYaw(), to.getPitch());
        if (safeLocation == null) {
            return LoopResult.NO_SAFE_LOCATION;
        }

        Vector velocity = player.getVelocity();
        GameMode gameMode = player.getGameMode();

        boolean teleported = player.teleport(safeLocation, PlayerTeleportEvent.TeleportCause.PLUGIN);
        if (!teleported) {
            return LoopResult.NO_SAFE_LOCATION;
        }

        player.setVelocity(velocity);
        player.setGameMode(gameMode);
        return LoopResult.TELEPORTED;
    }

    private LoopBorder getBorder(World world) {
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
        return lastTeleport != null && System.currentTimeMillis() - lastTeleport < COOLDOWN_MILLIS;
    }

    private Location findSafeLocation(World world, double x, double z, float yaw, float pitch) {
        int blockX = Location.locToBlock(x);
        int blockZ = Location.locToBlock(z);

        for (int groundY = world.getMaxHeight() - 3; groundY >= world.getMinHeight(); groundY--) {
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
                 WATER -> true;
            default -> false;
        };
    }

    public record LoopBorder(double minX, double minZ, double maxX, double maxZ) {
    }

    public enum LoopResult {
        NONE,
        TELEPORTED,
        NO_SAFE_LOCATION
    }
}
