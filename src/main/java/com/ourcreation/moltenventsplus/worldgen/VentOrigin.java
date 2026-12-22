package com.ourcreation.moltenventsplus.worldgen;

import net.minecraft.core.BlockPos;

/** The saved core position, available to the scanner without serializing a structure piece. */
public interface VentOrigin {
    BlockPos ventOrigin();
}
