package gg.vape.fabric;

import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.clock.ClockNetworkState;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;

public final class FabricTimeChanger {
    private FabricTimeChanger() {
    }

    public static void apply(ClientLevel level, long time) {
        level.clockManager().handleUpdates(level.getGameTime(),
                Map.of(overworldClock(level), new ClockNetworkState(time, 0.0f, 1.0f)));
    }

    public static long getOverworldTime(ClientLevel level) {
        return level.clockManager().getInstance(overworldClock(level)).totalTicks();
    }

    private static Holder<WorldClock> overworldClock(ClientLevel level) {
        return level.registryAccess().lookupOrThrow(Registries.WORLD_CLOCK).getOrThrow(WorldClocks.OVERWORLD);
    }
}
