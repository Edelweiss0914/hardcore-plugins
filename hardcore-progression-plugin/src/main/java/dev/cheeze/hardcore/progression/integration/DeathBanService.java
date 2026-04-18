package dev.cheeze.hardcore.progression.integration;

import dev.cheeze.hardcore.progression.config.PluginConfig;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.lang.reflect.Method;
import java.util.UUID;

public final class DeathBanService
{
    private final JavaPlugin plugin;
    private final PluginConfig pluginConfig;

    public DeathBanService(JavaPlugin plugin, PluginConfig pluginConfig)
    {
        this.plugin = plugin;
        this.pluginConfig = pluginConfig;
    }

    public boolean isAvailable()
    {
        return this.plugin.getServer().getPluginManager().getPlugin(this.pluginConfig.deathBanPluginName()) != null;
    }

    public boolean clearDeathBan(UUID playerId)
    {
        return clearDeathBanViaReflection(playerId) || clearDeathBanViaYaml(playerId);
    }

    private boolean clearDeathBanViaReflection(UUID playerId)
    {
        Plugin deathBanPlugin = this.plugin.getServer().getPluginManager().getPlugin(this.pluginConfig.deathBanPluginName());
        if (deathBanPlugin == null)
        {
            return false;
        }

        try
        {
            Method clearMethod = findMethod(deathBanPlugin.getClass(), "clearDeathBan", UUID.class);
            clearMethod.invoke(deathBanPlugin, playerId);
            Method saveMethod = findMethod(deathBanPlugin.getClass(), "saveDeathBanStore");
            saveMethod.invoke(deathBanPlugin);
            return true;
        }
        catch (ReflectiveOperationException exception)
        {
            this.plugin.getLogger().warning("Reflection clearDeathBan failed: " + exception.getMessage());
            return false;
        }
    }

    private boolean clearDeathBanViaYaml(UUID playerId)
    {
        Plugin deathBanPlugin = this.plugin.getServer().getPluginManager().getPlugin(this.pluginConfig.deathBanPluginName());
        if (deathBanPlugin == null)
        {
            return false;
        }

        File dataFile = new File(deathBanPlugin.getDataFolder(), "death-bans.yml");
        if (!dataFile.exists())
        {
            return false;
        }

        try
        {
            YamlConfiguration configuration = YamlConfiguration.loadConfiguration(dataFile);
            configuration.set("bans." + playerId, null);
            configuration.save(dataFile);
            return true;
        }
        catch (Exception exception)
        {
            this.plugin.getLogger().warning("YAML clearDeathBan failed: " + exception.getMessage());
            return false;
        }
    }

    private Method findMethod(Class<?> type, String name, Class<?>... parameterTypes) throws NoSuchMethodException
    {
        Class<?> current = type;
        while (current != null)
        {
            try
            {
                Method method = current.getDeclaredMethod(name, parameterTypes);
                method.setAccessible(true);
                return method;
            }
            catch (NoSuchMethodException ignored)
            {
                current = current.getSuperclass();
            }
        }

        throw new NoSuchMethodException(name);
    }
}
