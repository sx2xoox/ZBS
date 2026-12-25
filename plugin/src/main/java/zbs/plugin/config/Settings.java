package zbs.plugin.config;

import zbs.core.zombie.SpawnBudget;

/** config.yml 전체. */
public record Settings(boolean protectBlocks, boolean blockNaturalSpawns, Zombies zombies, int noiseHoldTicks,
                       double noiseWarnRadius, int corpseMinutes, Pack pack) {

    public record Zombies(SpawnBudget limits, double despawnDistance, double sleepDistance, int thinkInterval,
                          int pathsPerTick, double sneakSightFactor, int ambientInterval, double ambientMin,
                          double ambientMax) {
    }

    public record Pack(boolean enabled, int port, String publicHost, boolean required) {
    }
}
