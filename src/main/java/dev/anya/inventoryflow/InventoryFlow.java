package dev.anya.inventoryflow;

import dev.anya.inventoryflow.client.*;
import dev.anya.inventoryflow.config.FlowConfig;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = InventoryFlow.ID, dist = Dist.CLIENT)
public final class InventoryFlow {
    public static final String ID = "inventoryflow";
    public InventoryFlow(IEventBus modBus, ModContainer container) {
        FlowConfig.load();
        modBus.addListener(FlowKeys::register);
        container.registerExtensionPoint(IConfigScreenFactory.class, (mc, parent) -> new FlowSettingsScreen(parent));
        FlowRuntime runtime = FlowRuntime.get();
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(runtime::tick);
        bus.addListener(MovementController::onClientTick);
        bus.addListener(MovementController::onMovementInput);
        bus.addListener(ContainerOriginGuard::tick);
        bus.addListener(EventPriority.LOWEST, true, ContainerOriginGuard::onRightClickBlock);
        bus.addListener(EventPriority.LOWEST, true, ContainerOriginGuard::onOpening);
        bus.addListener(EventPriority.HIGHEST, runtime::busyMousePressed);
        bus.addListener(EventPriority.LOWEST, runtime::mousePressed);
        bus.addListener(EventPriority.LOWEST, runtime::mouseReleased);
        bus.addListener(EventPriority.LOWEST, runtime::mouseDragged);
        bus.addListener(EventPriority.LOWEST, runtime::mouseScrolled);
        bus.addListener(EventPriority.LOWEST, runtime::keyPressed);
        bus.addListener(runtime::closing);
        bus.addListener(runtime::opening);
        bus.addListener(runtime::init);
        bus.addListener(runtime::render);
    }
}
