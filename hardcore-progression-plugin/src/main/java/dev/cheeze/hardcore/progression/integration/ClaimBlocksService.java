package dev.cheeze.hardcore.progression.integration;

import dev.cheeze.hardcore.progression.config.PluginConfig;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;

public final class ClaimBlocksService
{
    private final JavaPlugin plugin;
    private final PluginConfig pluginConfig;

    public ClaimBlocksService(JavaPlugin plugin, PluginConfig pluginConfig)
    {
        this.plugin = plugin;
        this.pluginConfig = pluginConfig;
    }

    public boolean isAvailable()
    {
        return this.plugin.getServer().getPluginManager().getPlugin(this.pluginConfig.griefPreventionPluginName()) != null;
    }

    public boolean addClaimBlocks(Player player, int amount)
    {
        try
        {
            Object dataStore = resolveDataStore();
            Object playerData = dataStore.getClass().getMethod("getPlayerData", UUID.class).invoke(dataStore, player.getUniqueId());
            Method getBonus = playerData.getClass().getMethod("getBonusClaimBlocks");
            Method setBonus = playerData.getClass().getMethod("setBonusClaimBlocks", Integer.class);
            int currentBonus = (int) getBonus.invoke(playerData);
            setBonus.invoke(playerData, currentBonus + amount);
            findMethod(dataStore.getClass(), "savePlayerDataSync", 2).invoke(dataStore, player.getUniqueId(), playerData);
            return true;
        }
        catch (ReflectiveOperationException exception)
        {
            this.plugin.getLogger().warning("Failed to add claim blocks: " + exception.getMessage());
            return false;
        }
    }

    public Integer getRemainingClaimBlocks(OfflinePlayer player)
    {
        try
        {
            Object dataStore = resolveDataStore();
            Object playerData = dataStore.getClass().getMethod("getPlayerData", UUID.class).invoke(dataStore, player.getUniqueId());
            Object remaining = playerData.getClass().getMethod("getRemainingClaimBlocks").invoke(playerData);
            return remaining instanceof Number number ? number.intValue() : null;
        }
        catch (ReflectiveOperationException exception)
        {
            this.plugin.getLogger().warning("Failed to query remaining claim blocks: " + exception.getMessage());
            return null;
        }
    }

    private Object resolveDataStore() throws ReflectiveOperationException
    {
        Plugin griefPrevention = this.plugin.getServer().getPluginManager().getPlugin(this.pluginConfig.griefPreventionPluginName());
        if (griefPrevention == null)
        {
            throw new IllegalStateException("GriefPrevention plugin is not loaded");
        }

        Field instanceField = findField(griefPrevention.getClass(), "instance");
        Object instance = instanceField.get(null);
        Field dataStoreField = findField(instance.getClass(), "dataStore");
        return dataStoreField.get(instance);
    }

    private Field findField(Class<?> type, String name) throws NoSuchFieldException
    {
        Class<?> current = type;
        while (current != null)
        {
            try
            {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            }
            catch (NoSuchFieldException ignored)
            {
                current = current.getSuperclass();
            }
        }

        throw new NoSuchFieldException(name);
    }

    private Method findMethod(Class<?> type, String name, int parameterCount) throws NoSuchMethodException
    {
        Class<?> current = type;
        while (current != null)
        {
            for (Method method : current.getDeclaredMethods())
            {
                if (method.getName().equals(name) && method.getParameterCount() == parameterCount)
                {
                    method.setAccessible(true);
                    return method;
                }
            }
            current = current.getSuperclass();
        }

        throw new NoSuchMethodException(name);
    }
}
