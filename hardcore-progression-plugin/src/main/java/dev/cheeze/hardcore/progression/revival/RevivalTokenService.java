package dev.cheeze.hardcore.progression.revival;

import dev.cheeze.hardcore.progression.config.PluginConfig;
import dev.cheeze.hardcore.progression.integration.DeathBanService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public final class RevivalTokenService implements Listener
{
    private static final String TOKEN_FLAG = "revival_token";

    private final JavaPlugin plugin;
    private final PluginConfig pluginConfig;
    private final DeathBanService deathBanService;
    private final NamespacedKey tokenKey;
    private final LegacyComponentSerializer serializer = LegacyComponentSerializer.legacyAmpersand();
    private final Map<UUID, Long> pendingRevival = new HashMap<>();

    public RevivalTokenService(JavaPlugin plugin, PluginConfig pluginConfig, DeathBanService deathBanService)
    {
        this.plugin = plugin;
        this.pluginConfig = pluginConfig;
        this.deathBanService = deathBanService;
        this.tokenKey = new NamespacedKey(plugin, TOKEN_FLAG);
    }

    public ItemStack createTokenItem()
    {
        ItemStack itemStack = new ItemStack(this.pluginConfig.revivalTokenMaterial());
        ItemMeta itemMeta = itemStack.getItemMeta();
        itemMeta.displayName(this.serializer.deserialize(this.pluginConfig.revivalTokenName()));
        itemMeta.lore(this.pluginConfig.revivalTokenLore().stream().map(this.serializer::deserialize).toList());
        itemMeta.getPersistentDataContainer().set(this.tokenKey, PersistentDataType.BYTE, (byte) 1);
        itemStack.setItemMeta(itemMeta);
        return itemStack;
    }

    public boolean isRevivalToken(ItemStack itemStack)
    {
        if (itemStack == null || itemStack.getType().isAir() || !itemStack.hasItemMeta())
        {
            return false;
        }

        ItemMeta meta = itemStack.getItemMeta();
        Byte flag = meta.getPersistentDataContainer().get(this.tokenKey, PersistentDataType.BYTE);
        return flag != null && flag == (byte) 1;
    }

    public boolean giveToken(Player player, int amount)
    {
        boolean success = true;
        for (int index = 0; index < amount; index++)
        {
            Map<Integer, ItemStack> leftovers = player.getInventory().addItem(createTokenItem());
            if (!leftovers.isEmpty())
            {
                player.getWorld().dropItemNaturally(player.getLocation(), createTokenItem());
                success = false;
            }
        }
        return success;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerDeath(PlayerDeathEvent event)
    {
        Player player = event.getEntity();
        if (!consumeOneToken(player, event))
        {
            return;
        }

        this.pendingRevival.put(player.getUniqueId(), System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(10));
        Bukkit.getScheduler().runTask(this.plugin, () -> this.deathBanService.clearDeathBan(player.getUniqueId()));
        player.sendMessage(Component.text("A revival token was consumed. Deathban will be waived."));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerKick(PlayerKickEvent event)
    {
        Player player = event.getPlayer();
        if (!isPending(player.getUniqueId()))
        {
            return;
        }

        event.setCancelled(true);
        Bukkit.getScheduler().runTask(this.plugin, () ->
        {
            this.deathBanService.clearDeathBan(player.getUniqueId());
            if (player.isDead())
            {
                player.spigot().respawn();
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerRespawn(PlayerRespawnEvent event)
    {
        UUID playerId = event.getPlayer().getUniqueId();
        if (!isPending(playerId))
        {
            return;
        }

        this.pendingRevival.remove(playerId);
        Bukkit.getScheduler().runTask(this.plugin, () ->
        {
            this.deathBanService.clearDeathBan(playerId);
            event.getPlayer().sendMessage(Component.text("Revival token applied. Deathban waived."));
        });
    }

    private boolean consumeOneToken(Player player, PlayerDeathEvent event)
    {
        for (int slot = 0; slot < player.getInventory().getSize(); slot++)
        {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!isRevivalToken(stack))
            {
                continue;
            }

            decrementStack(stack);
            if (stack.getAmount() <= 0)
            {
                player.getInventory().setItem(slot, null);
            }

            removeOneTokenFromDrops(event);
            return true;
        }

        return false;
    }

    private void removeOneTokenFromDrops(PlayerDeathEvent event)
    {
        Iterator<ItemStack> iterator = event.getDrops().iterator();
        while (iterator.hasNext())
        {
            ItemStack itemStack = iterator.next();
            if (!isRevivalToken(itemStack))
            {
                continue;
            }

            if (itemStack.getAmount() > 1)
            {
                itemStack.setAmount(itemStack.getAmount() - 1);
            }
            else
            {
                iterator.remove();
            }
            return;
        }
    }

    private void decrementStack(ItemStack itemStack)
    {
        itemStack.setAmount(itemStack.getAmount() - 1);
    }

    private boolean isPending(UUID playerId)
    {
        Long expiry = this.pendingRevival.get(playerId);
        if (expiry == null)
        {
            return false;
        }

        if (System.currentTimeMillis() > expiry)
        {
            this.pendingRevival.remove(playerId);
            return false;
        }

        return true;
    }
}
