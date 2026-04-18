package dev.cheeze.hardcore.progression.market;

import dev.cheeze.hardcore.progression.config.PluginConfig;
import dev.cheeze.hardcore.progression.progression.SeasonClock;
import dev.cheeze.hardcore.progression.revival.RevivalTokenService;
import dev.cheeze.hardcore.progression.state.PluginStateStore;
import dev.cheeze.hardcore.progression.integration.VaultEconomyService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.entity.WanderingTrader;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantInventory;
import org.bukkit.inventory.meta.CompassMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.Collections;

public final class BlackMarketService implements Listener
{
    private static final String ROOT = "black-market";
    private static final String REWARDS_ROOT = "pending-rewards";

    private final JavaPlugin plugin;
    private final PluginConfig pluginConfig;
    private final PluginStateStore stateStore;
    private final SeasonClock seasonClock;
    private final VaultEconomyService economyService;
    private final RevivalTokenService revivalTokenService;
    private final LegacyComponentSerializer serializer = LegacyComponentSerializer.legacyAmpersand();
    private final NamespacedKey traderKey;

    private BukkitTask schedulerTask;
    private UUID activeTraderId;

    public BlackMarketService(
            JavaPlugin plugin,
            PluginConfig pluginConfig,
            PluginStateStore stateStore,
            SeasonClock seasonClock,
            VaultEconomyService economyService,
            RevivalTokenService revivalTokenService
    )
    {
        this.plugin = plugin;
        this.pluginConfig = pluginConfig;
        this.stateStore = stateStore;
        this.seasonClock = seasonClock;
        this.economyService = economyService;
        this.revivalTokenService = revivalTokenService;
        this.traderKey = new NamespacedKey(plugin, "black_market_trader");
    }

    public void start()
    {
        ensureTodayState();
        syncState();
        this.schedulerTask = Bukkit.getScheduler().runTaskTimer(this.plugin, this::syncState, 20L, 20L * 10L);
    }

    public void shutdown()
    {
        if (this.schedulerTask != null)
        {
            this.schedulerTask.cancel();
        }
        despawnTrader();
        this.stateStore.save();
    }

    public boolean isOpen()
    {
        return this.stateStore.config().getBoolean(ROOT + ".open");
    }

    public boolean placeBid(Player player, MarketItemType itemType, double amount)
    {
        ensureTodayState();
        if (!isOpen())
        {
            player.sendMessage(Component.text("You can only bid while the black market is open."));
            return false;
        }

        if (amount <= 0)
        {
            player.sendMessage(Component.text("Bid amount must be greater than 0."));
            return false;
        }

        if (!this.economyService.isAvailable())
        {
            player.sendMessage(Component.text("Vault economy integration is not available."));
            return false;
        }

        if (!this.economyService.has(player, amount))
        {
            player.sendMessage(Component.text("Insufficient balance."));
            return false;
        }

        Map<UUID, MarketBid> bids = loadBidMap(itemType);
        MarketBid current = bids.get(player.getUniqueId());
        if (current != null && amount <= current.amount())
        {
            player.sendMessage(Component.text("The new bid must be higher than your current bid."));
            return false;
        }

        bids.put(player.getUniqueId(), new MarketBid(player.getUniqueId(), amount, System.currentTimeMillis()));
        saveBidMap(itemType, bids);
        player.sendMessage(Component.text("Registered a bid of " + this.economyService.format(amount) + " for " + itemLabel(itemType) + "."));
        return true;
    }

    public boolean giveCompass(Player player)
    {
        if (!isOpen())
        {
            player.sendMessage(Component.text("The black market is closed."));
            return false;
        }

        Location location = getCurrentLocation();
        if (location == null)
        {
            player.sendMessage(Component.text("Black market location is unavailable."));
            return false;
        }

        ItemStack compass = new ItemStack(Material.COMPASS);
        CompassMeta meta = (CompassMeta) compass.getItemMeta();
        meta.displayName(this.serializer.deserialize(this.pluginConfig.blackMarketCompassName()));
        meta.setLodestone(location);
        meta.setLodestoneTracked(false);
        compass.setItemMeta(meta);
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(compass);
        if (!leftover.isEmpty())
        {
            player.getWorld().dropItemNaturally(player.getLocation(), compass);
        }
        player.sendMessage(Component.text("Granted a compass pointing to the black market."));
        return true;
    }

    public void forceOpen()
    {
        ensureTodayState();
        openMarket();
    }

    public void forceClose()
    {
        ensureTodayState();
        closeMarket(true);
    }

    public void rerollToday()
    {
        if (isOpen())
        {
            closeMarket(false);
        }

        YamlConfiguration config = this.stateStore.config();
        config.set(ROOT + ".date", null);
        config.set(ROOT + ".start", null);
        config.set(ROOT + ".end", null);
        config.set(ROOT + ".location-index", null);
        clearBids();
        ensureTodayState();
        this.stateStore.save();
    }

    public List<String> getStatusLines()
    {
        ensureTodayState();
        LocalDateTime start = LocalDateTime.parse(this.stateStore.config().getString(ROOT + ".start"));
        LocalDateTime end = LocalDateTime.parse(this.stateStore.config().getString(ROOT + ".end"));
        List<String> lines = new ArrayList<>();
        lines.add("Season day: " + this.seasonClock.getSeasonDay());
        lines.add("Market open: " + isOpen());
        lines.add("Market window: " + start + " -> " + end);
        lines.add("Location: " + getCurrentLocation());
        lines.add("Pearl bids: " + loadBidMap(MarketItemType.PEARL).size());
        lines.add("Token bids: " + loadBidMap(MarketItemType.TOKEN).size());
        return lines;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event)
    {
        deliverPendingRewards(event.getPlayer());
    }

    @EventHandler
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event)
    {
        if (!(event.getRightClicked() instanceof WanderingTrader trader))
        {
            return;
        }
        if (!isActiveTrader(trader))
        {
            return;
        }

        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!isOpen())
        {
            player.sendMessage(Component.text("The black market trader is not open right now."));
            return;
        }

        player.sendMessage(Component.text("Black Market"));
        player.sendMessage(Component.text("- Ender Pearl slots today: " + this.pluginConfig.pearlStock()));
        player.sendMessage(Component.text("- Revival Token slots today: " + this.pluginConfig.tokenStock()));
        if (this.economyService.isAvailable())
        {
            player.sendMessage(Component.text("- Your balance: " + this.economyService.format(this.economyService.getBalance(player))));
        }
        player.sendMessage(Component.text("Use /blackmarket bid pearl <amount> or /blackmarket bid token <amount>."));
        player.sendMessage(Component.text("Use /blackmarket compass to get a tracker compass."));
    }

    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent event)
    {
        if (!(event.getInventory() instanceof MerchantInventory merchantInventory))
        {
            return;
        }
        if (!(merchantInventory.getMerchant() instanceof WanderingTrader trader))
        {
            return;
        }
        if (!isActiveTrader(trader))
        {
            return;
        }

        event.setCancelled(true);
        if (event.getPlayer() instanceof Player player)
        {
            player.sendMessage(Component.text("Use /blackmarket bid pearl <amount> or /blackmarket bid token <amount>."));
        }
    }

    private void syncState()
    {
        ensureTodayState();
        LocalDateTime now = this.seasonClock.getNow().toLocalDateTime();
        LocalDateTime start = LocalDateTime.parse(this.stateStore.config().getString(ROOT + ".start"));
        LocalDateTime end = LocalDateTime.parse(this.stateStore.config().getString(ROOT + ".end"));

        if (isOpen())
        {
            if (!now.isBefore(end))
            {
                closeMarket(true);
            }
            else
            {
                emitSignal();
            }
            return;
        }

        if (!now.isBefore(start) && now.isBefore(end))
        {
            openMarket();
        }
    }

    private void ensureTodayState()
    {
        YamlConfiguration config = this.stateStore.config();
        LocalDate today = this.seasonClock.getToday();
        String storedDate = config.getString(ROOT + ".date");
        if (today.toString().equals(storedDate))
        {
            return;
        }

        clearMarketState();
        SeasonClock.OperationWindow operationWindow = this.seasonClock.getOperationWindow(today);
        LocalDateTime start = chooseMarketStart(today, operationWindow);
        LocalDateTime end = start.plusMinutes(this.pluginConfig.blackMarketDurationMinutes());
        int locationIndex = chooseLocationIndex(today);

        config.set(ROOT + ".date", today.toString());
        config.set(ROOT + ".start", start.toString());
        config.set(ROOT + ".end", end.toString());
        config.set(ROOT + ".location-index", locationIndex);
        config.set(ROOT + ".open", false);
        this.stateStore.save();
    }

    private void clearMarketState()
    {
        YamlConfiguration config = this.stateStore.config();
        config.set(ROOT, null);
        config.set(ROOT + ".bids", null);
        despawnTrader();
        clearBids();
        this.stateStore.save();
    }

    private LocalDateTime chooseMarketStart(LocalDate today, SeasonClock.OperationWindow window)
    {
        long availableMinutes = Math.max(0, window.duration().toMinutes() - this.pluginConfig.blackMarketDurationMinutes());
        if (availableMinutes == 0)
        {
            return window.start();
        }

        Random random = new Random(today.toEpochDay() ^ (this.seasonClock.getSeasonStartDate().toEpochDay() << 1));
        long offset = random.nextLong(availableMinutes + 1);
        return window.start().plusMinutes(offset);
    }

    private int chooseLocationIndex(LocalDate today)
    {
        int candidateSize = Math.max(this.pluginConfig.blackMarketLocations().size(), 1);
        Random random = new Random(~today.toEpochDay());
        return random.nextInt(candidateSize);
    }

    private void openMarket()
    {
        if (isOpen())
        {
            return;
        }

        this.stateStore.config().set(ROOT + ".open", true);
        this.stateStore.save();
        spawnTrader();
        Bukkit.broadcast(Component.text("The black market is now open. Use a compass to track it."));
    }

    private void closeMarket(boolean resolveAuctions)
    {
        if (!isOpen())
        {
            return;
        }

        if (resolveAuctions)
        {
            resolveAuction(MarketItemType.PEARL, this.pluginConfig.pearlStock());
            resolveAuction(MarketItemType.TOKEN, this.pluginConfig.tokenStock());
        }

        clearBids();
        despawnTrader();
        this.stateStore.config().set(ROOT + ".open", false);
        this.stateStore.save();
        Bukkit.broadcast(Component.text("The black market has closed."));
    }

    private void resolveAuction(MarketItemType itemType, int stock)
    {
        List<MarketBid> ranked = new ArrayList<>(loadBidMap(itemType).values());
        ranked.sort(Comparator.comparingDouble(MarketBid::amount).reversed().thenComparingLong(MarketBid::timestamp));

        int awarded = 0;
        for (MarketBid bid : ranked)
        {
            if (awarded >= stock)
            {
                break;
            }

            OfflinePlayer player = Bukkit.getOfflinePlayer(bid.playerId());
            if (!this.economyService.has(player, bid.amount()))
            {
                continue;
            }
            if (!this.economyService.withdraw(player, bid.amount()))
            {
                continue;
            }

            queueReward(bid.playerId(), itemType);
            awarded++;
            Bukkit.broadcast(Component.text(player.getName() + " won the auction for " + itemLabel(itemType) + "."));
            if (player.isOnline())
            {
                Player online = player.getPlayer();
                if (online != null)
                {
                    deliverPendingRewards(online);
                }
            }
        }
    }

    private void queueReward(UUID playerId, MarketItemType itemType)
    {
        String path = REWARDS_ROOT + "." + playerId;
        int pearls = this.stateStore.config().getInt(path + ".pearls");
        int tokens = this.stateStore.config().getInt(path + ".tokens");
        if (itemType == MarketItemType.PEARL)
        {
            this.stateStore.config().set(path + ".pearls", pearls + 1);
        }
        else
        {
            this.stateStore.config().set(path + ".tokens", tokens + 1);
        }
        this.stateStore.save();
    }

    private void deliverPendingRewards(Player player)
    {
        String path = REWARDS_ROOT + "." + player.getUniqueId();
        int pearls = this.stateStore.config().getInt(path + ".pearls");
        int tokens = this.stateStore.config().getInt(path + ".tokens");

        if (pearls <= 0 && tokens <= 0)
        {
            return;
        }

        for (int index = 0; index < pearls; index++)
        {
            giveItem(player, new ItemStack(Material.ENDER_PEARL));
        }
        for (int index = 0; index < tokens; index++)
        {
            giveItem(player, this.revivalTokenService.createTokenItem());
        }

        this.stateStore.config().set(path, null);
        this.stateStore.save();
        player.sendMessage(Component.text("Delivered your black market rewards."));
    }

    private void giveItem(Player player, ItemStack itemStack)
    {
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(itemStack);
        if (!leftover.isEmpty())
        {
            player.getWorld().dropItemNaturally(player.getLocation(), itemStack);
        }
    }

    private Map<UUID, MarketBid> loadBidMap(MarketItemType itemType)
    {
        String path = bidRoot(itemType);
        ConfigurationSection section = this.stateStore.config().getConfigurationSection(path);
        Map<UUID, MarketBid> bids = new HashMap<>();
        if (section == null)
        {
            return bids;
        }

        for (String key : section.getKeys(false))
        {
            try
            {
                UUID playerId = UUID.fromString(key);
                double amount = section.getDouble(key + ".amount");
                long timestamp = section.getLong(key + ".timestamp");
                bids.put(playerId, new MarketBid(playerId, amount, timestamp));
            }
            catch (IllegalArgumentException ignored)
            {
            }
        }
        return bids;
    }

    private void saveBidMap(MarketItemType itemType, Map<UUID, MarketBid> bids)
    {
        String path = bidRoot(itemType);
        this.stateStore.config().set(path, null);
        for (MarketBid bid : bids.values())
        {
            String base = path + "." + bid.playerId();
            this.stateStore.config().set(base + ".amount", bid.amount());
            this.stateStore.config().set(base + ".timestamp", bid.timestamp());
        }
        this.stateStore.save();
    }

    private void clearBids()
    {
        this.stateStore.config().set(ROOT + ".bids", null);
        this.stateStore.save();
    }

    private String bidRoot(MarketItemType itemType)
    {
        return ROOT + ".bids." + itemType.name().toLowerCase();
    }

    private String itemLabel(MarketItemType itemType)
    {
        return itemType == MarketItemType.PEARL ? "Ender Pearl" : "Revival Token";
    }

    private Location getCurrentLocation()
    {
        int locationIndex = this.stateStore.config().getInt(ROOT + ".location-index", 0);
        List<PluginConfig.MarketLocation> configuredLocations = this.pluginConfig.blackMarketLocations();
        if (!configuredLocations.isEmpty() && locationIndex >= 0 && locationIndex < configuredLocations.size())
        {
            PluginConfig.MarketLocation configured = configuredLocations.get(locationIndex);
            World world = Bukkit.getWorld(configured.worldName());
            if (world != null)
            {
                return configured.toBukkitLocation(world);
            }
        }

        for (World world : Bukkit.getWorlds())
        {
            if (world.getEnvironment() == World.Environment.NORMAL)
            {
                return world.getSpawnLocation();
            }
        }
        return Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0).getSpawnLocation();
    }

    private void spawnTrader()
    {
        Location location = getCurrentLocation();
        if (location == null)
        {
            return;
        }

        despawnTrader();
        WanderingTrader trader = location.getWorld().spawn(location, WanderingTrader.class, entity ->
        {
            entity.setAI(false);
            entity.setInvulnerable(true);
            entity.setSilent(true);
            entity.setRemoveWhenFarAway(false);
            entity.setRecipes(Collections.emptyList());
            entity.customName(this.serializer.deserialize(this.pluginConfig.blackMarketNpcName()));
            entity.setCustomNameVisible(true);
            entity.getPersistentDataContainer().set(this.traderKey, PersistentDataType.BYTE, (byte) 1);
        });

        this.activeTraderId = trader.getUniqueId();
        this.stateStore.config().set(ROOT + ".trader-uuid", this.activeTraderId.toString());
        this.stateStore.save();
    }

    private void despawnTrader()
    {
        if (this.activeTraderId == null)
        {
            String stored = this.stateStore.config().getString(ROOT + ".trader-uuid");
            if (stored != null)
            {
                try
                {
                    this.activeTraderId = UUID.fromString(stored);
                }
                catch (IllegalArgumentException ignored)
                {
                    this.activeTraderId = null;
                }
            }
        }

        if (this.activeTraderId != null)
        {
            Bukkit.getWorlds().stream()
                    .map(world -> world.getEntity(this.activeTraderId))
                    .filter(entity -> entity instanceof WanderingTrader)
                    .findFirst()
                    .ifPresent(entity -> entity.remove());
        }

        this.activeTraderId = null;
        this.stateStore.config().set(ROOT + ".trader-uuid", null);
    }

    private boolean isActiveTrader(WanderingTrader trader)
    {
        Byte tagged = trader.getPersistentDataContainer().get(this.traderKey, PersistentDataType.BYTE);
        if (tagged != null && tagged == (byte) 1)
        {
            return true;
        }

        return this.activeTraderId != null && this.activeTraderId.equals(trader.getUniqueId());
    }

    private void emitSignal()
    {
        Location location = getCurrentLocation();
        if (location == null)
        {
            return;
        }

        for (double y = 0; y <= 24; y += 1.5)
        {
            location.getWorld().spawnParticle(Particle.END_ROD, location.clone().add(0, y, 0), 4, 0.15, 0.2, 0.15, 0.01);
            location.getWorld().spawnParticle(Particle.GLOW, location.clone().add(0, y, 0), 3, 0.1, 0.2, 0.1, 0.01);
        }
    }
}
