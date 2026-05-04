package me.mossadceo.worldlooper.command;

import me.mossadceo.worldlooper.service.BorderService;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

public final class LoopCommand implements CommandExecutor {

    private final JavaPlugin plugin;
    private final BorderService borderService;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    public LoopCommand(JavaPlugin plugin, BorderService borderService) {
        this.plugin = plugin;
        this.borderService = borderService;
    }

    @Override
    public boolean onCommand(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            String @NotNull [] args
    ) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(message("player-only"));
            return true;
        }

        if (!player.hasPermission("worldlooper.admin")) {
            player.sendMessage(message("no-permission"));
            return true;
        }

        if (args.length != 4) {
            player.sendMessage(message("usage"));
            return true;
        }

        double x1;
        double z1;
        double x2;
        double z2;

        try {
            x1 = Double.parseDouble(args[0]);
            z1 = Double.parseDouble(args[1]);
            x2 = Double.parseDouble(args[2]);
            z2 = Double.parseDouble(args[3]);
        } catch (NumberFormatException exception) {
            player.sendMessage(message("invalid-number"));
            return true;
        }

        if (Double.compare(x1, x2) == 0 || Double.compare(z1, z2) == 0) {
            player.sendMessage(message("invalid-border"));
            return true;
        }

        World world = player.getWorld();
        BorderService.LoopBorder border = borderService.setBorder(world, x1, z1, x2, z2);

        player.sendMessage(message("border-set",
                Placeholder.unparsed("world", world.getName()),
                Placeholder.unparsed("min_x", format(border.minX())),
                Placeholder.unparsed("min_z", format(border.minZ())),
                Placeholder.unparsed("max_x", format(border.maxX())),
                Placeholder.unparsed("max_z", format(border.maxZ()))
        ));
        return true;
    }

    private String format(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    private net.kyori.adventure.text.Component message(String key, TagResolver... resolvers) {
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        String text = plugin.getConfig().getString("messages." + key, "");
        return miniMessage.deserialize(prefix + text, resolvers);
    }
}
