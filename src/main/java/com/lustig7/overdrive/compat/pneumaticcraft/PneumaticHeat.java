package com.lustig7.overdrive.compat.pneumaticcraft;

import com.lustig7.overdrive.Config;
import com.lustig7.overdrive.block.OverdriveBlock;
import com.lustig7.overdrive.compat.HeatBridge;
import com.lustig7.overdrive.registry.ModRegistry;
import me.desht.pneumaticcraft.api.PNCCapabilities;
import me.desht.pneumaticcraft.api.PneumaticRegistry;
import me.desht.pneumaticcraft.api.heat.IHeatExchangerLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/**
 * PneumaticCraft: Repressurized. The Overdrive owns a heat exchanger and exposes it as
 * {@link PNCCapabilities#HEAT_EXCHANGER_BLOCK}, so Heat Sinks (facing the Overdrive), Heat Pipes and
 * everything else in PneumaticCraft's heat network connect to it on their own.
 * <p>
 * Overdrive heat (0–100 %) maps linearly to a temperature, ambient … ambient + range. Between two
 * server ticks the neighbours change the exchanger's temperature; that change is converted back into
 * heat %, so a connected Heat Sink really removes heat (and a hot neighbour really adds some).
 * Only block entities with a heat exchanger connect: empty air, lava or ice around the Overdrive do
 * not, so Overdrives without PneumaticCraft machines next to them behave exactly as before.
 */
public final class PneumaticHeat implements HeatBridge {
    public static final String MODID = "pneumaticcraft";
    private static final int REFRESH_TICKS = 20;
    private static final Direction[][] SIDES = new Direction[6][];

    static {
        for (Direction back : Direction.values()) {
            SIDES[back.ordinal()] = Arrays.stream(Direction.values()).filter(d -> d != back).toArray(Direction[]::new);
        }
    }

    private final IHeatExchangerLogic logic = PneumaticRegistry.getInstance().getHeatRegistry().makeHeatExchangerLogic();
    /** Temperature we last wrote; the difference to the current one is what the neighbours did. */
    private double lastSet = Double.NaN;
    private int refreshTimer;
    @Nullable private Direction hullBack;

    private PneumaticHeat() {}

    public static HeatBridge create() {
        return new PneumaticHeat();
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(PNCCapabilities.HEAT_EXCHANGER_BLOCK, ModRegistry.OVERDRIVE_BE.get(), (be, side) -> {
            if (!(be.getHeatBridge() instanceof PneumaticHeat h) || !Config.get(Config.PNC_ENABLED)) return null;
            return side == be.getBlockState().getValue(OverdriveBlock.FACING) ? null : h.logic;
        });
    }

    @Override
    public double exchange(ServerLevel level, BlockPos pos, Direction back, double heat) {
        if (!Config.get(Config.PNC_ENABLED)) return heat;

        logic.setThermalCapacity(Config.get(Config.PNC_THERMAL_CAPACITY));
        logic.setThermalResistance(Config.get(Config.PNC_THERMAL_RESISTANCE));
        if (--refreshTimer <= 0 || back != hullBack) {
            refreshTimer = REFRESH_TICKS;
            hullBack = back;
            logic.initializeAsHull(level, pos, (l, p) -> false, SIDES[back.ordinal()]);
        }
        logic.tick();

        double range = Config.get(Config.PNC_TEMPERATURE_RANGE);
        if (!Double.isNaN(lastSet)) {
            heat = Mth.clamp(heat + (logic.getTemperature() - lastSet) / range * 100.0, 0.0, 100.0);
        }
        lastSet = logic.getAmbientTemperature() + heat / 100.0 * range;
        logic.setTemperature(lastSet);
        return heat;
    }

    @Override
    public void dispose(ServerLevel level, BlockPos pos) {
        // No sides: removes this exchanger from every neighbour it was connected to.
        logic.initializeAsHull(level, pos, (l, p) -> false);
        hullBack = null;
        lastSet = Double.NaN;
    }
}
