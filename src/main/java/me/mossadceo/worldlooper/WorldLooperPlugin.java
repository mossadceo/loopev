package me.mossadceo.worldlooper;

import me.mossadceo.worldlooper.command.LoopCommand;
import me.mossadceo.worldlooper.listener.PlayerMoveListener;
import me.mossadceo.worldlooper.service.BorderService;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class WorldLooperPlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        saveDefaultConfig();

        BorderService borderService = new BorderService(this);

        PluginCommand loopCommand = getCommand("loop");
        if (loopCommand != null) {
            loopCommand.setExecutor(new LoopCommand(this, borderService));
        }

        getServer().getPluginManager().registerEvents(new PlayerMoveListener(this, borderService), this);
        getLogger().info("WorldLooper has been enabled.");
    }

    @Override
    public void onDisable() {
        getLogger().info("WorldLooper has been disabled.");
    }
}
