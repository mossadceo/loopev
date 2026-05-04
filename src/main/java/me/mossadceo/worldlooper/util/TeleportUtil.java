package me.mossadceo.worldlooper.util;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

public final class TeleportUtil {

    private TeleportUtil() {
    }

    public static void runAtLocation(JavaPlugin plugin, World world, int blockX, int blockZ, Runnable task) {
        try {
            Object scheduler = plugin.getServer().getClass().getMethod("getRegionScheduler").invoke(plugin.getServer());
            Method execute = scheduler.getClass().getMethod(
                    "execute",
                    Plugin.class,
                    World.class,
                    int.class,
                    int.class,
                    Runnable.class
            );
            execute.invoke(scheduler, plugin, world, blockX >> 4, blockZ >> 4, task);
        } catch (InvocationTargetException exception) {
            throwRuntimeCause(exception);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            task.run();
        }
    }

    public static void teleportPlayer(JavaPlugin plugin, Player player, Location destination, Vector velocity, Runnable onFailure) {
        runForPlayer(plugin, player, () -> {
            if (!player.isOnline()) {
                return;
            }

            player.teleportAsync(destination).thenAccept(teleported -> runForPlayer(plugin, player, () -> {
                if (!player.isOnline()) {
                    return;
                }

                if (!teleported) {
                    onFailure.run();
                    return;
                }

                player.setVelocity(velocity);
            }));
        });
    }

    public static void runForPlayer(JavaPlugin plugin, Player player, Runnable task) {
        try {
            Object scheduler = player.getClass().getMethod("getScheduler").invoke(player);
            Method execute = scheduler.getClass().getMethod(
                    "execute",
                    Plugin.class,
                    Runnable.class,
                    Runnable.class,
                    long.class
            );
            execute.invoke(scheduler, plugin, task, null, 1L);
        } catch (InvocationTargetException exception) {
            throwRuntimeCause(exception);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            task.run();
        }
    }

    private static void throwRuntimeCause(InvocationTargetException exception) {
        Throwable cause = exception.getCause();
        if (cause instanceof RuntimeException runtimeException) {
            throw runtimeException;
        }
        if (cause instanceof Error error) {
            throw error;
        }
        throw new IllegalStateException(cause);
    }
}
