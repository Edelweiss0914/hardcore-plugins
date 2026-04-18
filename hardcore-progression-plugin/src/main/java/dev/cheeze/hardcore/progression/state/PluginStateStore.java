package dev.cheeze.hardcore.progression.state;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;

public final class PluginStateStore
{
    private final JavaPlugin plugin;
    private final File file;
    private final YamlConfiguration configuration;

    public PluginStateStore(JavaPlugin plugin, String fileName)
    {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), fileName);
        if (!this.file.getParentFile().exists())
        {
            this.file.getParentFile().mkdirs();
        }
        this.configuration = YamlConfiguration.loadConfiguration(this.file);
    }

    public synchronized YamlConfiguration config()
    {
        return this.configuration;
    }

    public synchronized void save()
    {
        try
        {
            this.configuration.save(this.file);
        }
        catch (IOException exception)
        {
            this.plugin.getLogger().severe("Failed to save state file: " + exception.getMessage());
        }
    }
}
