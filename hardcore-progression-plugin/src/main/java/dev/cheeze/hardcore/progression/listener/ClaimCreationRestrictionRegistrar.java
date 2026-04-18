package dev.cheeze.hardcore.progression.listener;

import dev.cheeze.hardcore.progression.config.PluginConfig;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class ClaimCreationRestrictionRegistrar
{
    private final JavaPlugin plugin;
    private final PluginConfig pluginConfig;

    public ClaimCreationRestrictionRegistrar(JavaPlugin plugin, PluginConfig pluginConfig)
    {
        this.plugin = plugin;
        this.pluginConfig = pluginConfig;
    }

    @SuppressWarnings("unchecked")
    public void register()
    {
        try
        {
            Class<? extends Event> eventClass = (Class<? extends Event>) Class.forName("me.ryanhamshire.GriefPrevention.events.ClaimCreatedEvent");
            PluginManager pluginManager = this.plugin.getServer().getPluginManager();
            pluginManager.registerEvent(
                    eventClass,
                    new Listener() { },
                    EventPriority.HIGH,
                    new ClaimRestrictionExecutor(),
                    this.plugin,
                    true
            );
        }
        catch (ClassNotFoundException ignored)
        {
            this.plugin.getLogger().warning("ClaimCreatedEvent not found. Nether/End claim restriction will not be enforced by this plugin.");
        }
    }

    private static final class ClaimRestrictionExecutor implements EventExecutor
    {
        @Override
        public void execute(Listener listener, Event event) throws EventException
        {
            if (!(event instanceof Cancellable cancellable))
            {
                return;
            }

            try
            {
                Object claim = event.getClass().getMethod("getClaim").invoke(event);
                Location lesserCorner = (Location) claim.getClass().getMethod("getLesserBoundaryCorner").invoke(claim);
                if (lesserCorner.getWorld() != null && lesserCorner.getWorld().getEnvironment() != World.Environment.NORMAL)
                {
                    cancellable.setCancelled(true);
                }
            }
            catch (ReflectiveOperationException exception)
            {
                throw new EventException(exception);
            }
        }
    }
}
