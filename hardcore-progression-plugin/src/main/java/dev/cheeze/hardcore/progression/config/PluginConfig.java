package dev.cheeze.hardcore.progression.config;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class PluginConfig
{
    private final ZoneId zoneId;
    private final int operationStartMinutes;
    private final int operationEndMinutes;
    private final double claimBlockPrice;
    private final Map<Material, Double> buybackPrices;
    private final int blackMarketDurationMinutes;
    private final int pearlStock;
    private final int tokenStock;
    private final String blackMarketNpcName;
    private final String blackMarketCompassName;
    private final List<MarketLocation> blackMarketLocations;
    private final double blazeSpawnChance;
    private final String griefPreventionPluginName;
    private final String deathBanPluginName;
    private final Material revivalTokenMaterial;
    private final String revivalTokenName;
    private final List<String> revivalTokenLore;

    private PluginConfig(
            ZoneId zoneId,
            int operationStartMinutes,
            int operationEndMinutes,
            double claimBlockPrice,
            Map<Material, Double> buybackPrices,
            int blackMarketDurationMinutes,
            int pearlStock,
            int tokenStock,
            String blackMarketNpcName,
            String blackMarketCompassName,
            List<MarketLocation> blackMarketLocations,
            double blazeSpawnChance,
            String griefPreventionPluginName,
            String deathBanPluginName,
            Material revivalTokenMaterial,
            String revivalTokenName,
            List<String> revivalTokenLore
    )
    {
        this.zoneId = zoneId;
        this.operationStartMinutes = operationStartMinutes;
        this.operationEndMinutes = operationEndMinutes;
        this.claimBlockPrice = claimBlockPrice;
        this.buybackPrices = buybackPrices;
        this.blackMarketDurationMinutes = blackMarketDurationMinutes;
        this.pearlStock = pearlStock;
        this.tokenStock = tokenStock;
        this.blackMarketNpcName = blackMarketNpcName;
        this.blackMarketCompassName = blackMarketCompassName;
        this.blackMarketLocations = blackMarketLocations;
        this.blazeSpawnChance = blazeSpawnChance;
        this.griefPreventionPluginName = griefPreventionPluginName;
        this.deathBanPluginName = deathBanPluginName;
        this.revivalTokenMaterial = revivalTokenMaterial;
        this.revivalTokenName = revivalTokenName;
        this.revivalTokenLore = revivalTokenLore;
    }

    public static PluginConfig load(FileConfiguration config)
    {
        String zoneId = config.getString("season.timezone", "Asia/Seoul");
        int startMinutes = parseClockToMinutes(config.getString("season.operation-window.start", "20:00"));
        int endMinutes = parseClockToMinutes(config.getString("season.operation-window.end", "24:00"));

        ConfigurationSection buyback = config.getConfigurationSection("economy.buyback");
        Map<Material, Double> buybackPrices = new EnumMap<>(Material.class);
        if (buyback != null)
        {
            for (String key : buyback.getKeys(false))
            {
                Material material = Material.matchMaterial(key);
                if (material != null)
                {
                    buybackPrices.put(material, buyback.getDouble(key));
                }
            }
        }

        List<MarketLocation> marketLocations = new ArrayList<>();
        for (String rawLocation : config.getStringList("black-market.locations"))
        {
            MarketLocation location = MarketLocation.parse(rawLocation);
            if (location != null)
            {
                marketLocations.add(location);
            }
        }

        Material tokenMaterial = Material.matchMaterial(config.getString("items.revival-token.material", "HEART_OF_THE_SEA"));
        if (tokenMaterial == null)
        {
            tokenMaterial = Material.HEART_OF_THE_SEA;
        }

        return new PluginConfig(
                ZoneId.of(zoneId),
                startMinutes,
                endMinutes,
                config.getDouble("economy.claim-block-price", 10.0D),
                Collections.unmodifiableMap(buybackPrices),
                config.getInt("black-market.duration-minutes", 30),
                config.getInt("black-market.pearl-stock", 4),
                config.getInt("black-market.token-stock", 1),
                config.getString("black-market.npc-name", "&6Black Market Trader"),
                config.getString("black-market.compass-name", "&dBlack Market Compass"),
                List.copyOf(marketLocations),
                config.getDouble("restrictions.blaze-spawn-chance", 0.35D),
                config.getString("integration.grief-prevention-plugin", "GriefPrevention"),
                config.getString("integration.deathban-plugin", "HardcoreDeathban"),
                tokenMaterial,
                config.getString("items.revival-token.name", "&cRevival Token"),
                List.copyOf(config.getStringList("items.revival-token.lore"))
        );
    }

    private static int parseClockToMinutes(String raw)
    {
        String value = raw == null ? "00:00" : raw.trim();
        if ("24:00".equals(value))
        {
            return 24 * 60;
        }

        String[] parts = value.split(":");
        if (parts.length != 2)
        {
            throw new IllegalArgumentException("Invalid time format: " + raw);
        }

        int hour = Integer.parseInt(parts[0]);
        int minute = Integer.parseInt(parts[1]);
        return (hour * 60) + minute;
    }

    public ZoneId zoneId()
    {
        return zoneId;
    }

    public int operationStartMinutes()
    {
        return operationStartMinutes;
    }

    public int operationEndMinutes()
    {
        return operationEndMinutes;
    }

    public double claimBlockPrice()
    {
        return claimBlockPrice;
    }

    public Map<Material, Double> buybackPrices()
    {
        return buybackPrices;
    }

    public int blackMarketDurationMinutes()
    {
        return blackMarketDurationMinutes;
    }

    public int pearlStock()
    {
        return pearlStock;
    }

    public int tokenStock()
    {
        return tokenStock;
    }

    public String blackMarketNpcName()
    {
        return blackMarketNpcName;
    }

    public String blackMarketCompassName()
    {
        return blackMarketCompassName;
    }

    public List<MarketLocation> blackMarketLocations()
    {
        return blackMarketLocations;
    }

    public double blazeSpawnChance()
    {
        return blazeSpawnChance;
    }

    public String griefPreventionPluginName()
    {
        return griefPreventionPluginName;
    }

    public String deathBanPluginName()
    {
        return deathBanPluginName;
    }

    public Material revivalTokenMaterial()
    {
        return revivalTokenMaterial;
    }

    public String revivalTokenName()
    {
        return revivalTokenName;
    }

    public List<String> revivalTokenLore()
    {
        return revivalTokenLore;
    }

    public String describeMaterial(Material material)
    {
        return material.name().toLowerCase(Locale.ROOT);
    }

    public record MarketLocation(String worldName, double x, double y, double z, float yaw, float pitch)
    {
        static MarketLocation parse(String raw)
        {
            if (raw == null || raw.isBlank())
            {
                return null;
            }

            String[] parts = raw.split(",");
            if (parts.length != 4 && parts.length != 6)
            {
                return null;
            }

            try
            {
                float yaw = parts.length == 6 ? Float.parseFloat(parts[4].trim()) : 0.0F;
                float pitch = parts.length == 6 ? Float.parseFloat(parts[5].trim()) : 0.0F;
                return new MarketLocation(
                        parts[0].trim(),
                        Double.parseDouble(parts[1].trim()),
                        Double.parseDouble(parts[2].trim()),
                        Double.parseDouble(parts[3].trim()),
                        yaw,
                        pitch
                );
            }
            catch (NumberFormatException ignored)
            {
                return null;
            }
        }

        public Location toBukkitLocation(World world)
        {
            return new Location(world, x, y, z, yaw, pitch);
        }
    }
}
