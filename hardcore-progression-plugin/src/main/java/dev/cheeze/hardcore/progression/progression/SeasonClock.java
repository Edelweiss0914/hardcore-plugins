package dev.cheeze.hardcore.progression.progression;

import dev.cheeze.hardcore.progression.config.PluginConfig;
import dev.cheeze.hardcore.progression.state.PluginStateStore;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;

public final class SeasonClock
{
    private static final String SEASON_START_KEY = "season.start-date";
    private static final String DAY_OVERRIDE_KEY = "season.day-override";

    private final JavaPlugin plugin;
    private final PluginStateStore stateStore;
    private final PluginConfig pluginConfig;

    public SeasonClock(JavaPlugin plugin, PluginStateStore stateStore, PluginConfig pluginConfig)
    {
        this.plugin = plugin;
        this.stateStore = stateStore;
        this.pluginConfig = pluginConfig;
        initializeSeasonStart();
    }

    private void initializeSeasonStart()
    {
        YamlConfiguration config = this.stateStore.config();
        if (!config.isString(SEASON_START_KEY))
        {
            config.set(SEASON_START_KEY, getToday().toString());
            this.stateStore.save();
            this.plugin.getLogger().info("Season start date initialized to " + getToday());
        }
    }

    public ZoneId zoneId()
    {
        return this.pluginConfig.zoneId();
    }

    public ZonedDateTime getNow()
    {
        return ZonedDateTime.now(zoneId());
    }

    public LocalDate getToday()
    {
        return getNow().toLocalDate();
    }

    public LocalDate getSeasonStartDate()
    {
        String value = this.stateStore.config().getString(SEASON_START_KEY, getToday().toString());
        return LocalDate.parse(value);
    }

    public int getSeasonDay()
    {
        Integer override = getDayOverride();
        if (override != null && override > 0)
        {
            return override;
        }

        long between = ChronoUnit.DAYS.between(getSeasonStartDate(), getToday());
        return (int) between + 1;
    }

    public Integer getDayOverride()
    {
        if (!this.stateStore.config().contains(DAY_OVERRIDE_KEY))
        {
            return null;
        }

        int value = this.stateStore.config().getInt(DAY_OVERRIDE_KEY);
        return value > 0 ? value : null;
    }

    public void setDayOverride(Integer value)
    {
        this.stateStore.config().set(DAY_OVERRIDE_KEY, value);
        this.stateStore.save();
    }

    public boolean isNetherUnlocked()
    {
        return getSeasonDay() >= 3;
    }

    public boolean isEndUnlocked()
    {
        return getSeasonDay() >= 6;
    }

    public OperationWindow getOperationWindow(LocalDate date)
    {
        int startMinutes = this.pluginConfig.operationStartMinutes();
        int endMinutes = this.pluginConfig.operationEndMinutes();

        LocalDateTime start = date.atStartOfDay().plusMinutes(startMinutes);
        LocalDateTime end = date.atStartOfDay().plusMinutes(Math.min(endMinutes, 24 * 60));
        if (endMinutes <= startMinutes)
        {
            end = end.plusDays(1);
        }

        return new OperationWindow(start, end);
    }

    public boolean isWithinOperationWindow()
    {
        OperationWindow window = getOperationWindow(getToday());
        LocalDateTime now = getNow().toLocalDateTime();
        return !now.isBefore(window.start()) && now.isBefore(window.end());
    }

    public record OperationWindow(LocalDateTime start, LocalDateTime end)
    {
        public Duration duration()
        {
            return Duration.between(this.start, this.end);
        }
    }
}
