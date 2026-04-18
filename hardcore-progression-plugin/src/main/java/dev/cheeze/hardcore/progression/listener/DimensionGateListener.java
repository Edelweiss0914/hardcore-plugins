package dev.cheeze.hardcore.progression.listener;

import dev.cheeze.hardcore.progression.progression.SeasonClock;
import net.kyori.adventure.text.Component;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

public final class DimensionGateListener implements Listener
{
    private final SeasonClock seasonClock;

    public DimensionGateListener(SeasonClock seasonClock)
    {
        this.seasonClock = seasonClock;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerTeleport(PlayerTeleportEvent event)
    {
        Player player = event.getPlayer();
        denyIfLocked(player, event, event.getTo() == null ? null : event.getTo().getWorld());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerPortal(PlayerPortalEvent event)
    {
        Player player = event.getPlayer();
        if (player.hasPermission("hardcoreprogression.dimension.bypass"))
        {
            return;
        }

        if (event.getCause() == PlayerTeleportEvent.TeleportCause.END_PORTAL && !this.seasonClock.isEndUnlocked())
        {
            event.setCancelled(true);
            player.sendMessage(Component.text("The End unlocks on day 6. Current day: " + this.seasonClock.getSeasonDay()));
            return;
        }
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.NETHER_PORTAL && !this.seasonClock.isNetherUnlocked())
        {
            event.setCancelled(true);
            player.sendMessage(Component.text("The Nether unlocks on day 3. Current day: " + this.seasonClock.getSeasonDay()));
            return;
        }

        denyIfLocked(player, event, event.getTo() == null ? null : event.getTo().getWorld());
    }

    private void denyIfLocked(Player player, PlayerTeleportEvent event, World destinationWorld)
    {
        if (player.hasPermission("hardcoreprogression.dimension.bypass"))
        {
            return;
        }
        if (destinationWorld == null)
        {
            return;
        }

        World.Environment environment = destinationWorld.getEnvironment();
        if (environment == World.Environment.NETHER && !this.seasonClock.isNetherUnlocked())
        {
            event.setCancelled(true);
            player.sendMessage(Component.text("The Nether unlocks on day 3. Current day: " + this.seasonClock.getSeasonDay()));
        }
        else if (environment == World.Environment.THE_END && !this.seasonClock.isEndUnlocked())
        {
            event.setCancelled(true);
            player.sendMessage(Component.text("The End unlocks on day 6. Current day: " + this.seasonClock.getSeasonDay()));
        }
    }
}
