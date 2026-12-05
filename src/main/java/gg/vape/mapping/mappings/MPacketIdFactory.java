package gg.vape.mapping.mappings;

import gg.vape.mapping.MappedClasses;
import gg.vape.mapping.Mapping;
import gg.vape.mapping.MappingMethod;
import gg.vape.ui.click.component.GuiComponent;
import gg.vape.wrapper.impl.ForgeVersion;

public class MPacketIdFactory
extends Mapping {
    private final MappingMethod confirmTeleportPacketConstructor;
    private static GuiComponent[] packetMappingControlFlowState;

    public static GuiComponent[] getPacketMappingControlFlowState() {
        return packetMappingControlFlowState;
    }

    public static void setPacketMappingControlFlowState(GuiComponent[] state) {
        packetMappingControlFlowState = state;
    }

    static {
        if (MPacketIdFactory.getPacketMappingControlFlowState() == null) {
            MPacketIdFactory.setPacketMappingControlFlowState(new GuiComponent[2]);
        }
    }

    public Object createConfirmTeleportPacket(int teleportId) {
        if (ForgeVersion.MC_26_3.d()) {
            net.minecraft.client.player.LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
            if (player == null) {
                throw new IllegalStateException("Cannot confirm teleport without a local player");
            }
            return new net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket(
                    teleportId, player.getX(), player.getY(), player.getZ(),
                    player.getYRot(), player.getXRot());
        }
        return this.confirmTeleportPacketConstructor.newInstance(teleportId);
    }

    public MPacketIdFactory() {
        super(MappedClasses.Yq);
        if (ForgeVersion.MC_26_3.d()) {
            this.confirmTeleportPacketConstructor = null;
            return;
        }
        this.confirmTeleportPacketConstructor = this.registerConstructor(new Class[]{Integer.TYPE});
    }
}

