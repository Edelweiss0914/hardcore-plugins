package dev.cheeze.hardcore.progression.integration;

import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicesManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Method;

public final class VaultEconomyService
{
    private final JavaPlugin plugin;
    private Object provider;
    private Class<?> economyClass;

    public VaultEconomyService(JavaPlugin plugin)
    {
        this.plugin = plugin;
        resolveProvider();
    }

    public boolean isAvailable()
    {
        if (this.provider == null)
        {
            resolveProvider();
        }
        if (this.provider == null)
        {
            return false;
        }

        try
        {
            Method enabledMethod = this.economyClass.getMethod("isEnabled");
            Object result = enabledMethod.invoke(this.provider);
            return result instanceof Boolean enabled && enabled;
        }
        catch (ReflectiveOperationException exception)
        {
            this.plugin.getLogger().warning("Vault provider enabled-state check failed: " + exception.getMessage());
            return false;
        }
    }

    public boolean has(OfflinePlayer player, double amount)
    {
        return Boolean.TRUE.equals(invoke("has", new Class[]{OfflinePlayer.class, double.class}, player, amount));
    }

    public double getBalance(OfflinePlayer player)
    {
        Object result = invoke("getBalance", new Class[]{OfflinePlayer.class}, player);
        return result instanceof Number number ? number.doubleValue() : 0.0D;
    }

    public boolean withdraw(OfflinePlayer player, double amount)
    {
        Object response = invoke("withdrawPlayer", new Class[]{OfflinePlayer.class, double.class}, player, amount);
        return isSuccessfulResponse(response);
    }

    public boolean deposit(OfflinePlayer player, double amount)
    {
        Object response = invoke("depositPlayer", new Class[]{OfflinePlayer.class, double.class}, player, amount);
        return isSuccessfulResponse(response);
    }

    public String format(double amount)
    {
        Object result = invoke("format", new Class[]{double.class}, amount);
        return result instanceof String text ? text : String.format("%.2f", amount);
    }

    private void resolveProvider()
    {
        try
        {
            this.economyClass = Class.forName("net.milkbowl.vault.economy.Economy");
            ServicesManager servicesManager = this.plugin.getServer().getServicesManager();
            @SuppressWarnings("unchecked")
            RegisteredServiceProvider<Object> registration = (RegisteredServiceProvider<Object>) servicesManager.getRegistration((Class<Object>) this.economyClass);
            this.provider = registration == null ? null : registration.getProvider();
        }
        catch (ClassNotFoundException ignored)
        {
            this.provider = null;
            this.economyClass = null;
        }
    }

    private Object invoke(String methodName, Class<?>[] parameterTypes, Object... args)
    {
        if (!isAvailable())
        {
            return null;
        }

        try
        {
            Method method = this.economyClass.getMethod(methodName, parameterTypes);
            return method.invoke(this.provider, args);
        }
        catch (ReflectiveOperationException exception)
        {
            this.plugin.getLogger().warning("Vault invocation failed for " + methodName + ": " + exception.getMessage());
            return null;
        }
    }

    private boolean isSuccessfulResponse(Object response)
    {
        if (response == null)
        {
            return false;
        }

        try
        {
            Method successMethod = response.getClass().getMethod("transactionSuccess");
            Object result = successMethod.invoke(response);
            if (result instanceof Boolean success)
            {
                return success;
            }
        }
        catch (NoSuchMethodException ignored)
        {
        }
        catch (ReflectiveOperationException exception)
        {
            this.plugin.getLogger().warning("Vault response transactionSuccess inspection failed: " + exception.getMessage());
        }

        try
        {
            Method typeMethod = response.getClass().getMethod("type");
            Object type = typeMethod.invoke(response);
            return type != null && "SUCCESS".equals(type.toString());
        }
        catch (NoSuchMethodException ignored)
        {
            try
            {
                Object type = response.getClass().getField("type").get(response);
                return type != null && "SUCCESS".equals(type.toString());
            }
            catch (ReflectiveOperationException exception)
            {
                this.plugin.getLogger().warning("Vault response inspection failed: " + exception.getMessage());
                return false;
            }
        }
        catch (ReflectiveOperationException exception)
        {
            this.plugin.getLogger().warning("Vault response inspection failed: " + exception.getMessage());
            return false;
        }
    }
}
