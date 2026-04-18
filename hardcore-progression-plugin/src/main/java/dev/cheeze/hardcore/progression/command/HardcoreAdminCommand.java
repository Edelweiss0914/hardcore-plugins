package dev.cheeze.hardcore.progression.command;

import dev.cheeze.hardcore.progression.config.PluginConfig;
import dev.cheeze.hardcore.progression.integration.ClaimBlocksService;
import dev.cheeze.hardcore.progression.integration.DeathBanService;
import dev.cheeze.hardcore.progression.integration.VaultEconomyService;
import dev.cheeze.hardcore.progression.market.BlackMarketService;
import dev.cheeze.hardcore.progression.progression.SeasonClock;
import dev.cheeze.hardcore.progression.revival.RevivalTokenService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class HardcoreAdminCommand implements CommandExecutor, TabCompleter
{
    private final PluginConfig pluginConfig;
    private final SeasonClock seasonClock;
    private final BlackMarketService blackMarketService;
    private final RevivalTokenService revivalTokenService;
    private final VaultEconomyService economyService;
    private final ClaimBlocksService claimBlocksService;
    private final DeathBanService deathBanService;

    public HardcoreAdminCommand(
            PluginConfig pluginConfig,
            SeasonClock seasonClock,
            BlackMarketService blackMarketService,
            RevivalTokenService revivalTokenService,
            VaultEconomyService economyService,
            ClaimBlocksService claimBlocksService,
            DeathBanService deathBanService
    )
    {
        this.pluginConfig = pluginConfig;
        this.seasonClock = seasonClock;
        this.blackMarketService = blackMarketService;
        this.revivalTokenService = revivalTokenService;
        this.economyService = economyService;
        this.claimBlocksService = claimBlocksService;
        this.deathBanService = deathBanService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args)
    {
        if (!sender.hasPermission("hardcoreprogression.admin"))
        {
            sender.sendMessage("No permission.");
            return true;
        }

        if (args.length == 0)
        {
            sendHelp(sender);
            return true;
        }

        return switch (args[0].toLowerCase(Locale.ROOT))
        {
            case "status" -> handleStatus(sender);
            case "day" -> handleDay(sender, args);
            case "market" -> handleMarket(sender, args);
            case "token" -> handleToken(sender, args);
            case "money" -> handleMoney(sender, args);
            default ->
            {
                sendHelp(sender);
                yield true;
            }
        };
    }

    private boolean handleStatus(CommandSender sender)
    {
        sender.sendMessage(Component.text("Season start: " + this.seasonClock.getSeasonStartDate()));
        sender.sendMessage(Component.text("Season day: " + this.seasonClock.getSeasonDay()));
        sender.sendMessage(Component.text("Day override: " + this.seasonClock.getDayOverride()));
        sender.sendMessage(Component.text("Timezone: " + this.pluginConfig.zoneId()));
        sender.sendMessage(Component.text("Vault: " + this.economyService.isAvailable()));
        sender.sendMessage(Component.text("GriefPrevention: " + this.claimBlocksService.isAvailable()));
        sender.sendMessage(Component.text("HardcoreDeathban: " + this.deathBanService.isAvailable()));
        for (String line : this.blackMarketService.getStatusLines())
        {
            sender.sendMessage(Component.text(line));
        }
        return true;
    }

    private boolean handleMoney(CommandSender sender, String[] args)
    {
        if (args.length < 4 || !"give".equalsIgnoreCase(args[1]))
        {
            sender.sendMessage(Component.text("/hcadmin money give <player> <amount>"));
            return true;
        }
        if (!this.economyService.isAvailable())
        {
            sender.sendMessage(Component.text("Vault economy integration is not available."));
            return true;
        }

        Player player = Bukkit.getPlayerExact(args[2]);
        if (player == null)
        {
            sender.sendMessage(Component.text("Target player is not online."));
            return true;
        }

        double amount;
        try
        {
            amount = Double.parseDouble(args[3]);
        }
        catch (NumberFormatException exception)
        {
            sender.sendMessage(Component.text("Amount must be numeric."));
            return true;
        }

        if (amount <= 0)
        {
            sender.sendMessage(Component.text("Amount must be greater than 0."));
            return true;
        }

        if (!this.economyService.deposit(player, amount))
        {
            sender.sendMessage(Component.text("Failed to deposit money."));
            return true;
        }

        sender.sendMessage(Component.text("Granted " + this.economyService.format(amount) + " to " + player.getName() + "."));
        return true;
    }

    private boolean handleDay(CommandSender sender, String[] args)
    {
        if (args.length < 2)
        {
            sender.sendMessage(Component.text("/hcadmin day <set|clear>"));
            return true;
        }

        if ("clear".equalsIgnoreCase(args[1]))
        {
            this.seasonClock.setDayOverride(null);
            sender.sendMessage(Component.text("Cleared the season day override."));
            return true;
        }

        if (args.length < 3 || !"set".equalsIgnoreCase(args[1]))
        {
            sender.sendMessage(Component.text("/hcadmin day set <number>"));
            return true;
        }

        try
        {
            int day = Integer.parseInt(args[2]);
            this.seasonClock.setDayOverride(day);
            sender.sendMessage(Component.text("Season day override set to day " + day + "."));
        }
        catch (NumberFormatException exception)
        {
            sender.sendMessage(Component.text("Day must be numeric."));
        }
        return true;
    }

    private boolean handleMarket(CommandSender sender, String[] args)
    {
        if (args.length < 2)
        {
            sender.sendMessage(Component.text("/hcadmin market <open|close|reroll>"));
            return true;
        }

        switch (args[1].toLowerCase(Locale.ROOT))
        {
            case "open" ->
            {
                this.blackMarketService.forceOpen();
                sender.sendMessage(Component.text("Forced the black market to open."));
            }
            case "close" ->
            {
                this.blackMarketService.forceClose();
                sender.sendMessage(Component.text("Forced the black market to close."));
            }
            case "reroll" ->
            {
                this.blackMarketService.rerollToday();
                sender.sendMessage(Component.text("Rerolled today's black market schedule."));
            }
            default -> sender.sendMessage(Component.text("/hcadmin market <open|close|reroll>"));
        }
        return true;
    }

    private boolean handleToken(CommandSender sender, String[] args)
    {
        if (args.length < 3 || !"give".equalsIgnoreCase(args[1]))
        {
            sender.sendMessage(Component.text("/hcadmin token give <player> [amount]"));
            return true;
        }

        Player player = Bukkit.getPlayerExact(args[2]);
        if (player == null)
        {
            sender.sendMessage(Component.text("Target player is not online."));
            return true;
        }

        int amount = 1;
        if (args.length >= 4)
        {
            try
            {
                amount = Integer.parseInt(args[3]);
            }
            catch (NumberFormatException exception)
            {
                sender.sendMessage(Component.text("Amount must be numeric."));
                return true;
            }
        }

        this.revivalTokenService.giveToken(player, amount);
        sender.sendMessage(Component.text("Granted " + amount + " revival token(s) to " + player.getName() + "."));
        return true;
    }

    private void sendHelp(CommandSender sender)
    {
        sender.sendMessage("/hcadmin status");
        sender.sendMessage("/hcadmin day set <n>");
        sender.sendMessage("/hcadmin day clear");
        sender.sendMessage("/hcadmin market <open|close|reroll>");
        sender.sendMessage("/hcadmin money give <player> <amount>");
        sender.sendMessage("/hcadmin token give <player> [amount]");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args)
    {
        if (args.length == 1)
        {
            return List.of("status", "day", "market", "money", "token");
        }
        if (args.length == 2 && "day".equalsIgnoreCase(args[0]))
        {
            return List.of("set", "clear");
        }
        if (args.length == 2 && "market".equalsIgnoreCase(args[0]))
        {
            return List.of("open", "close", "reroll");
        }
        if (args.length == 2 && "token".equalsIgnoreCase(args[0]))
        {
            return List.of("give");
        }
        if (args.length == 2 && "money".equalsIgnoreCase(args[0]))
        {
            return List.of("give");
        }
        if (args.length == 3 && "token".equalsIgnoreCase(args[0]) && "give".equalsIgnoreCase(args[1]))
        {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).sorted().toList();
        }
        if (args.length == 3 && "money".equalsIgnoreCase(args[0]) && "give".equalsIgnoreCase(args[1]))
        {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).sorted().toList();
        }
        return new ArrayList<>();
    }
}
