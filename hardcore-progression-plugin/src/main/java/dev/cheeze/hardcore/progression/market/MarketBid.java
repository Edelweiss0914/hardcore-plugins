package dev.cheeze.hardcore.progression.market;

import java.util.UUID;

public record MarketBid(UUID playerId, double amount, long timestamp)
{
}
