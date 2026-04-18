package dev.cheeze.hardcore.deathban;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public final class HardcoreDeathbanPlugin extends JavaPlugin
{
    private static final String STORAGE_FILE = "death-bans.yml";

    private long cooldownMillis;
    private String deathKickTemplate;
    private String loginDeniedTemplate;
    private DeathBanStore deathBanStore;

    @Override
    public void onEnable()
    {
        saveDefaultConfig();
        reloadPluginSettings();

        this.deathBanStore = new DeathBanStore(new File(getDataFolder(), STORAGE_FILE));
        this.deathBanStore.load();

        getServer().getPluginManager().registerEvents(new HardcoreDeathbanListener(this), this);
        getLogger().info("Hardcore death cooldown enabled for " + formatDuration(this.cooldownMillis) + ".");
    }

    @Override
    public void onDisable()
    {
        saveDeathBanStore();
    }

    void reloadPluginSettings()
    {
        reloadConfig();
        long cooldownMinutes = getConfig().getLong("cooldown-minutes", 120L);
        this.cooldownMillis = TimeUnit.MINUTES.toMillis(cooldownMinutes);
        this.deathKickTemplate = getConfig().getString("messages.death-kick", "You died. Reconnect blocked for {remaining}.");
        this.loginDeniedTemplate = getConfig().getString("messages.login-denied", "You are still death-banned. Remaining time: {remaining}.");
    }

    long getCooldownMillis()
    {
        return this.cooldownMillis;
    }

    void recordDeathBan(UUID playerId)
    {
        this.deathBanStore.recordDeathBan(playerId, System.currentTimeMillis() + this.cooldownMillis);
        saveDeathBanStore();
    }

    public void clearDeathBan(UUID playerId)
    {
        this.deathBanStore.clearDeathBan(playerId);
        saveDeathBanStore();
    }

    long getDeathBanExpiry(UUID playerId)
    {
        return this.deathBanStore.getDeathBanExpiry(playerId);
    }

    String renderDeathKickMessage(long remainingMillis)
    {
        return this.deathKickTemplate.replace("{remaining}", formatDuration(remainingMillis));
    }

    String renderLoginDeniedMessage(long remainingMillis)
    {
        return this.loginDeniedTemplate.replace("{remaining}", formatDuration(remainingMillis));
    }

    void saveDeathBanStore()
    {
        try
        {
            this.deathBanStore.save();
        }
        catch (IOException exception)
        {
            getLogger().severe("Failed to save death ban store: " + exception.getMessage());
        }
    }

    private String formatDuration(long millis)
    {
        long totalMinutes = TimeUnit.MILLISECONDS.toMinutes(Math.max(millis, 0L));
        long hours = totalMinutes / 60;
        long minutes = totalMinutes % 60;
        if (hours <= 0)
        {
            return minutes + "m";
        }
        if (minutes == 0)
        {
            return hours + "h";
        }
        return hours + "h " + minutes + "m";
    }
}

