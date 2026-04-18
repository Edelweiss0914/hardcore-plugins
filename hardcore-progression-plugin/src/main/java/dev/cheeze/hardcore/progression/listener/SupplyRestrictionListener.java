package dev.cheeze.hardcore.progression.listener;

import dev.cheeze.hardcore.progression.config.PluginConfig;
import org.bukkit.Material;
import org.bukkit.entity.Piglin;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PiglinBarterEvent;
import org.bukkit.event.entity.VillagerAcquireTradeEvent;

import java.util.concurrent.ThreadLocalRandom;

public final class SupplyRestrictionListener implements Listener
{
    private final PluginConfig pluginConfig;

    public SupplyRestrictionListener(PluginConfig pluginConfig)
    {
        this.pluginConfig = pluginConfig;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEndermanDeath(EntityDeathEvent event)
    {
        if (event.getEntityType() != org.bukkit.entity.EntityType.ENDERMAN)
        {
            return;
        }

        event.getDrops().removeIf(itemStack -> itemStack.getType() == Material.ENDER_PEARL);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPiglinBarter(PiglinBarterEvent event)
    {
        if (!(event.getEntity() instanceof Piglin))
        {
            return;
        }

        event.getOutcome().removeIf(itemStack -> itemStack.getType() == Material.ENDER_PEARL);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onClericAcquireTrade(VillagerAcquireTradeEvent event)
    {
        if (!(event.getEntity() instanceof Villager villager))
        {
            return;
        }
        if (villager.getProfession() != Villager.Profession.CLERIC)
        {
            return;
        }
        if (event.getRecipe().getResult().getType() == Material.ENDER_PEARL)
        {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlazeSpawn(CreatureSpawnEvent event)
    {
        if (event.getEntityType() != org.bukkit.entity.EntityType.BLAZE)
        {
            return;
        }
        if (event.getLocation().getWorld().getEnvironment() != org.bukkit.World.Environment.NETHER)
        {
            return;
        }

        if (ThreadLocalRandom.current().nextDouble() > this.pluginConfig.blazeSpawnChance())
        {
            event.setCancelled(true);
        }
    }
}
