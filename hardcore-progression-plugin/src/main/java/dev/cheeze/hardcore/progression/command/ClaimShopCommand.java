package dev.cheeze.hardcore.progression.command;

import dev.cheeze.hardcore.progression.config.PluginConfig;
import dev.cheeze.hardcore.progression.integration.ClaimBlocksService;
import dev.cheeze.hardcore.progression.integration.VaultEconomyService;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ClaimShopCommand implements CommandExecutor, TabCompleter
{
    private final PluginConfig pluginConfig;
    private final VaultEconomyService economyService;
    private final ClaimBlocksService claimBlocksService;

    public ClaimShopCommand(PluginConfig pluginConfig, VaultEconomyService economyService, ClaimBlocksService claimBlocksService)
    {
        this.pluginConfig = pluginConfig;
        this.economyService = economyService;
        this.claimBlocksService = claimBlocksService;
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

        return switch (args[0].toLowerCase(Locale.ROOT))
        {
            case "prices" -> handlePrices(player);
            case "buy" -> handleBuy(player, args);
            case "sell" -> handleSell(player, args);
            default ->
            {
                sendHelp(player);
                yield true;
            }
        };
    }

    private boolean handlePrices(Player player)
    {
        player.sendMessage(Component.text("Claim block price: " + this.economyService.format(this.pluginConfig.claimBlockPrice()) + " per block."));
        for (Map.Entry<Material, Double> entry : this.pluginConfig.buybackPrices().entrySet())
        {
            player.sendMessage(Component.text("- " + entry.getKey().name() + ": " + this.economyService.format(entry.getValue())));
        }
        return true;
    }

    private boolean handleBuy(Player player, String[] args)
    {
        if (args.length < 2)
        {
            player.sendMessage(Component.text("/claimshop buy <blocks>"));
            return true;
        }

        int blocks;
        try
        {
            blocks = Integer.parseInt(args[1]);
        }
        catch (NumberFormatException exception)
        {
            player.sendMessage(Component.text("Block amount must be numeric."));
            return true;
        }

        if (blocks <= 0)
        {
            player.sendMessage(Component.text("Block amount must be at least 1."));
            return true;
        }

        double cost = blocks * this.pluginConfig.claimBlockPrice();
        if (!this.economyService.isAvailable())
        {
            player.sendMessage(Component.text("Vault economy integration is not available."));
            return true;
        }
        if (!this.claimBlocksService.isAvailable())
        {
            player.sendMessage(Component.text("GriefPrevention integration is not available."));
            return true;
        }
        if (!this.economyService.has(player, cost))
        {
            player.sendMessage(Component.text("Insufficient balance. Required: " + this.economyService.format(cost)));
            return true;
        }
        if (!this.economyService.withdraw(player, cost))
        {
            player.sendMessage(Component.text("Payment failed."));
            return true;
        }
        if (!this.claimBlocksService.addClaimBlocks(player, blocks))
        {
            this.economyService.deposit(player, cost);
            player.sendMessage(Component.text("Claim block grant failed, and the payment was refunded."));
            return true;
        }

        Integer remaining = this.claimBlocksService.getRemainingClaimBlocks(player);
        player.sendMessage(Component.text("Purchased " + blocks + " claim blocks. Remaining available blocks: " + (remaining == null ? "?" : remaining)));
        return true;
    }

    private boolean handleSell(Player player, String[] args)
    {
        if (args.length < 3)
        {
            player.sendMessage(Component.text("/claimshop sell <material> <amount>"));
            return true;
        }

        Material material = Material.matchMaterial(args[1].toUpperCase(Locale.ROOT));
        if (material == null || !this.pluginConfig.buybackPrices().containsKey(material))
        {
            player.sendMessage(Component.text("This item is not accepted by the server buyback."));
            return true;
        }

        int amount;
        try
        {
            amount = Integer.parseInt(args[2]);
        }
        catch (NumberFormatException exception)
        {
            player.sendMessage(Component.text("Sell amount must be numeric."));
            return true;
        }

        if (amount <= 0)
        {
            player.sendMessage(Component.text("Sell amount must be at least 1."));
            return true;
        }

        if (!removeItems(player, material, amount))
        {
            player.sendMessage(Component.text("You do not have enough of that item."));
            return true;
        }

        double payout = this.pluginConfig.buybackPrices().get(material) * amount;
        if (!this.economyService.deposit(player, payout))
        {
            player.getInventory().addItem(new ItemStack(material, amount));
            player.sendMessage(Component.text("Buyback payout failed."));
            return true;
        }

        player.sendMessage(Component.text("Sold " + material.name() + " x" + amount + ". Payout: " + this.economyService.format(payout)));
        return true;
    }

    private boolean removeItems(Player player, Material material, int amount)
    {
        int remaining = amount;
        for (ItemStack itemStack : player.getInventory().getContents())
        {
            if (itemStack == null || itemStack.getType() != material)
            {
                continue;
            }
            remaining -= itemStack.getAmount();
        }
        if (remaining > 0)
        {
            return false;
        }

        remaining = amount;
        for (int slot = 0; slot < player.getInventory().getSize(); slot++)
        {
            ItemStack itemStack = player.getInventory().getItem(slot);
            if (itemStack == null || itemStack.getType() != material)
            {
                continue;
            }

            int remove = Math.min(remaining, itemStack.getAmount());
            itemStack.setAmount(itemStack.getAmount() - remove);
            if (itemStack.getAmount() <= 0)
            {
                player.getInventory().setItem(slot, null);
            }
            remaining -= remove;
            if (remaining <= 0)
            {
                return true;
            }
        }
        return true;
    }

    private void sendHelp(Player player)
    {
        player.sendMessage(Component.text("/claimshop prices"));
        player.sendMessage(Component.text("/claimshop sell <material> <amount>"));
        player.sendMessage(Component.text("/claimshop buy <blocks>"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args)
    {
        if (args.length == 1)
        {
            return List.of("prices", "sell", "buy");
        }
        if (args.length == 2 && "sell".equalsIgnoreCase(args[0]))
        {
            return this.pluginConfig.buybackPrices().keySet().stream()
                    .map(material -> material.name().toLowerCase(Locale.ROOT))
                    .sorted()
                    .toList();
        }
        return new ArrayList<>();
    }
}
