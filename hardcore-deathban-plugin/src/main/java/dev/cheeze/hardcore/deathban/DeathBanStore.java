package dev.cheeze.hardcore.deathban;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

final class DeathBanStore
{
    private static final String BANS_PATH = "bans";

    private final File storageFile;
    private final Map<UUID, Long> bans = new ConcurrentHashMap<>();

    DeathBanStore(File storageFile)
    {
        this.storageFile = storageFile;
    }

    void load()
    {
        this.bans.clear();
        if (!this.storageFile.exists())
        {
            return;
        }

        YamlConfiguration configuration = YamlConfiguration.loadConfiguration(this.storageFile);
        ConfigurationSection section = configuration.getConfigurationSection(BANS_PATH);
        if (section == null)
        {
            return;
        }

        Set<String> keys = section.getKeys(false);
        for (String key : keys)
        {
            try
            {
                UUID playerId = UUID.fromString(key);
                long expiry = section.getLong(key);
                this.bans.put(playerId, expiry);
            }
            catch (IllegalArgumentException ignored)
            {
            }
        }
    }

    void save() throws IOException
    {
        if (!this.storageFile.getParentFile().exists())
        {
            this.storageFile.getParentFile().mkdirs();
        }

        YamlConfiguration configuration = new YamlConfiguration();
        for (Map.Entry<UUID, Long> entry : this.bans.entrySet())
        {
            configuration.set(BANS_PATH + "." + entry.getKey(), entry.getValue());
        }
        configuration.save(this.storageFile);
    }

    void recordDeathBan(UUID playerId, long expiry)
    {
        this.bans.put(playerId, expiry);
    }

    void clearDeathBan(UUID playerId)
    {
        this.bans.remove(playerId);
    }

    long getDeathBanExpiry(UUID playerId)
    {
        return this.bans.getOrDefault(playerId, 0L);
    }
}

