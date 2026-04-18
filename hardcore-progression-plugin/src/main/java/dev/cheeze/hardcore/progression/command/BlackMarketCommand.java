package dev.cheeze.hardcore.progression.command;

import dev.cheeze.hardcore.progression.market.BlackMarketService;
import dev.cheeze.hardcore.progression.market.MarketItemType;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class BlackMarketCommand implements CommandExecutor, TabCompleter
{
    private final BlackMarketService blackMarketService;

    public BlackMarketCommand(BlackMarketService blackMarketService)
    {
        this.blackMarketService = blackMarketService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args)
    {
        if (!(sender instanceof Player player))
        {
            sender.sendMessage("Player only command.");
            return true;
        }

        if (args.length == 0)
        {
            sendHelp(player);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT))
        {
            case "status" ->
            {
                for (String line : this.blackMarketService.getStatusLines())
                {
                    player.sendMessage(Component.text(line));
                }
                return true;
            }
            case "compass" ->
            {
                this.blackMarketService.giveCompass(player);
                return true;
            }
            case "bid" ->
            {
                return handleBid(player, args);
            }
            default ->
            {
                sendHelp(player);
                return true;
            }
        }
    }

    private boolean handleBid(Player player, String[] args)
    {
        if (args.length < 3)
        {
            player.sendMessage(Component.text("/blackmarket bid <pearl|token> <amount>"));
            return true;
        }

        MarketItemType itemType = switch (args[1].toLowerCase(Locale.ROOT))
        {
            case "pearl" -> MarketItemType.PEARL;
            case "token" -> MarketItemType.TOKEN;
            default -> null;
        };

        if (itemType == null)
        {
            player.sendMessage(Component.text("Bid target must be pearl or token."));
            return true;
        }

        double amount;
        try
        {
            amount = Double.parseDouble(args[2]);
        }
        catch (NumberFormatException exception)
        {
            player.sendMessage(Component.text("Bid amount must be numeric."));
            return true;
        }

        this.blackMarketService.placeBid(player, itemType, amount);
        return true;
    }

    private void sendHelp(Player player)
    {
        player.sendMessage(Component.text("/blackmarket status"));
        player.sendMessage(Component.text("/blackmarket compass"));
        player.sendMessage(Component.text("/blackmarket bid <pearl|token> <amount>"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args)
    {
        if (args.length == 1)
        {
            return List.of("status", "compass", "bid");
        }
        if (args.length == 2 && "bid".equalsIgnoreCase(args[0]))
        {
            return List.of("pearl", "token");
        }
        return new ArrayList<>();
    }
}
