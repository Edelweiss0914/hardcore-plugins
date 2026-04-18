package dev.cheeze.hardcore.progression;

import dev.cheeze.hardcore.progression.command.BlackMarketCommand;
import dev.cheeze.hardcore.progression.command.ClaimShopCommand;
import dev.cheeze.hardcore.progression.command.HardcoreAdminCommand;
import dev.cheeze.hardcore.progression.config.PluginConfig;
import dev.cheeze.hardcore.progression.integration.ClaimBlocksService;
import dev.cheeze.hardcore.progression.integration.DeathBanService;
import dev.cheeze.hardcore.progression.integration.VaultEconomyService;
import dev.cheeze.hardcore.progression.listener.ClaimCreationRestrictionRegistrar;
import dev.cheeze.hardcore.progression.listener.DimensionGateListener;
import dev.cheeze.hardcore.progression.listener.SupplyRestrictionListener;
import dev.cheeze.hardcore.progression.market.BlackMarketService;
import dev.cheeze.hardcore.progression.progression.SeasonClock;
import dev.cheeze.hardcore.progression.revival.RevivalTokenService;
import dev.cheeze.hardcore.progression.state.PluginStateStore;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

public final class HardcoreProgressionPlugin extends JavaPlugin
{
    private PluginConfig pluginConfig;
    private PluginStateStore stateStore;
    private SeasonClock seasonClock;
    private VaultEconomyService economyService;
    private ClaimBlocksService claimBlocksService;
    private DeathBanService deathBanService;
    private RevivalTokenService revivalTokenService;
    private BlackMarketService blackMarketService;

    @Override
    public void onEnable()
    {
        saveDefaultConfig();
        this.pluginConfig = PluginConfig.load(getConfig());
        this.stateStore = new PluginStateStore(this, "state.yml");
        this.seasonClock = new SeasonClock(this, this.stateStore, this.pluginConfig);
        this.economyService = new VaultEconomyService(this);
        this.claimBlocksService = new ClaimBlocksService(this, this.pluginConfig);
        this.deathBanService = new DeathBanService(this, this.pluginConfig);
        this.revivalTokenService = new RevivalTokenService(this, this.pluginConfig, this.deathBanService);
        this.blackMarketService = new BlackMarketService(
                this,
                this.pluginConfig,
                this.stateStore,
                this.seasonClock,
                this.economyService,
                this.revivalTokenService
        );

        registerCommand("claimshop", new ClaimShopCommand(this.pluginConfig, this.economyService, this.claimBlocksService));
        registerCommand("blackmarket", new BlackMarketCommand(this.blackMarketService));
        registerCommand(
                "hcadmin",
                new HardcoreAdminCommand(
                        this.pluginConfig,
                        this.seasonClock,
                        this.blackMarketService,
                        this.revivalTokenService,
                        this.economyService,
                        this.claimBlocksService,
                        this.deathBanService
                )
        );

        registerListener(this.revivalTokenService);
        registerListener(this.blackMarketService);
        registerListener(new SupplyRestrictionListener(this.pluginConfig));
        registerListener(new DimensionGateListener(this.seasonClock));
        new ClaimCreationRestrictionRegistrar(this, this.pluginConfig).register();

        this.blackMarketService.start();
        logDependencyState();
    }

    @Override
    public void onDisable()
    {
        if (this.blackMarketService != null)
        {
            this.blackMarketService.shutdown();
        }
    }

    private void registerCommand(String name, Object handler)
    {
        PluginCommand command = getCommand(name);
        if (command == null)
        {
            throw new IllegalStateException("Missing command registration for " + name);
        }

        command.setExecutor((org.bukkit.command.CommandExecutor) handler);
        if (handler instanceof org.bukkit.command.TabCompleter completer)
        {
            command.setTabCompleter(completer);
        }
    }

    private void registerListener(Listener listener)
    {
        Bukkit.getPluginManager().registerEvents(listener, this);
    }

    private void logDependencyState()
    {
        getLogger().info("Season day: " + this.seasonClock.getSeasonDay() + " (" + this.seasonClock.getToday() + ")");
        getLogger().info("Vault economy available: " + this.economyService.isAvailable());
        getLogger().info("GriefPrevention available: " + this.claimBlocksService.isAvailable());
        getLogger().info("HardcoreDeathban available: " + this.deathBanService.isAvailable());
    }
}
