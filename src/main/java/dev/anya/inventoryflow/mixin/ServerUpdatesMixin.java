package dev.anya.inventoryflow.mixin;

import dev.anya.inventoryflow.client.FlowRuntime;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observe completed vanilla updates; never modify a received stack or packet. */
@Mixin(ClientPacketListener.class)
public abstract class ServerUpdatesMixin {
    @Inject(method = "handleContainerSetSlot", at = @At("TAIL"))
    private void flow$slot(ClientboundContainerSetSlotPacket packet, CallbackInfo ci) {
        FlowRuntime.get().executor().serverUpdate(packet.getContainerId(), packet.getStateId(), false);
    }
    @Inject(method = "handleContainerContent", at = @At("TAIL"))
    private void flow$content(ClientboundContainerSetContentPacket packet, CallbackInfo ci) {
        FlowRuntime.get().executor().serverUpdate(packet.getContainerId(), packet.getStateId(), true);
    }
}
