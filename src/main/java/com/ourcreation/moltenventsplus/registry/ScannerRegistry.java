package com.ourcreation.moltenventsplus.registry;

import com.ourcreation.moltenventsplus.MoltenVentsPlus;
import com.ourcreation.moltenventsplus.scanner.VentSurveyorItem;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import static com.ourcreation.moltenventsplus.MoltenVentsPlus.MODID;

public final class ScannerRegistry {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MoltenVentsPlus.MODID);
    public static final DeferredItem<VentSurveyorItem> VENT_SCANNER =
            ITEMS.registerItem("molten_vent_surveyor", VentSurveyorItem::new);

    public static void register(IEventBus bus) {
        for (var oldId : new String[]{"vent_surveyor", "superheated_vent_surveyor", "oil_surveyor"}) {
            ITEMS.addAlias(ResourceLocation.fromNamespaceAndPath(MODID, oldId), VENT_SCANNER.getId());
        }
        ITEMS.register(bus);
    }

    private ScannerRegistry() {}
}
