package com.lustig7.overdrive.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

/**
 * Lets another mod's heat system exchange heat with an Overdrive. The block entity only knows this
 * interface, so the optional mod's classes are never touched unless it is installed.
 */
public interface HeatBridge {
    /**
     * Called once per server tick after the Overdrive's own heat step.
     *
     * @param back the side facing the accelerated machine (not connected)
     * @param heat current heat in %
     * @return the new heat in %, after the other system added or removed heat
     */
    double exchange(ServerLevel level, BlockPos pos, Direction back, double heat);

    /** The Overdrive is going away: drop all connections. */
    void dispose(ServerLevel level, BlockPos pos);

    /** The bridge for the installed heat mod, or null when there is none. */
    @Nullable
    static HeatBridge create() {
        if (ModList.get().isLoaded(com.lustig7.overdrive.compat.pneumaticcraft.PneumaticHeat.MODID)) {
            return com.lustig7.overdrive.compat.pneumaticcraft.PneumaticHeat.create();
        }
        return null;
    }
}
