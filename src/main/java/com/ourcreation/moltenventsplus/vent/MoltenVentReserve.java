package com.ourcreation.moltenventsplus.vent;

/** Implemented on the original molten block entity; negative remaining uses mean unlimited. */
public interface MoltenVentReserve {
    int moltenVentsPlus$remainingUses();
    boolean moltenVentsPlus$consumeUse();
}
