package dev.cheeze.hardcore.deathban;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;

public final class HardcoreDeathbanListener implements Listener
{
    private final HardcoreDeathbanPlugin plugin;

    HardcoreDeathbanListener(HardcoreDeathbanPlugin plugin)
    {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDeath(PlayerDeathEvent event)
    {
        Player player = event.getEntity();
        this.plugin.recordDeathBan(player.getUniqueId());

        this.plugin.getServer().getScheduler().runTask(this.plugin, () ->
        {
            if (!player.isOnline())
            {
                return;
            }

            long remaining = Math.max(0L, this.plugin.getDeathBanExpiry(player.getUniqueId()) - System.currentTimeMillis());
            player.kick(Component.text(this.plugin.renderDeathKickMessage(remaining)));
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAsyncPlayerPreLogin(AsyncPlayerPreLoginEvent event)
    {
        long expiry = this.plugin.getDeathBanExpiry(event.getUniqueId());
        if (expiry <= 0L)
        {
            return;
        }

        long remaining = expiry - System.currentTimeMillis();
        if (remaining <= 0L)
        {
            this.plugin.clearDeathBan(event.getUniqueId());
            return;
        }

        event.disallow(
                AsyncPlayerPreLoginEvent.Result.KICK_BANNED,
                Component.text(this.plugin.renderLoginDeniedMessage(remaining))
        );
    }
}

