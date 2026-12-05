package gg.vape.mapping.mappings;

import gg.vape.mapping.MappedClasses;
import gg.vape.mapping.Mapping;
import gg.vape.mapping.MappingMethod;
import gg.vape.mapping.mappings.MPacketIdFactory;
import gg.vape.ui.click.component.GuiComponent;
import gg.vape.wrapper.impl.ForgeVersion;

public class MCPacketAnimation
extends Mapping {
    private MappingMethod noArgConstructor;
    private MappingMethod handConstructor;

    public Object createAnimationPacket() {
        if (ForgeVersion.MC_26_3.d()) {
            return net.minecraft.network.protocol.game.ServerboundPunchPacket.INSTANCE;
        }
        return this.noArgConstructor.newInstance(new Object[0]);
    }

    public MCPacketAnimation() {
        this(MPacketIdFactory.getPacketMappingControlFlowState());
    }

    private MCPacketAnimation(GuiComponent[] controlFlowState) {
        super(MappedClasses.VF);
        if (ForgeVersion.MC_26_3.d()) {
            return;
        }
        if (controlFlowState != null) {
            if (ForgeVersion.MC_1_12_2.d()) {
                this.handConstructor = this.Y("<init>", false, Void.TYPE, new Class[]{MappedClasses.Yf});
            } else {
                this.noArgConstructor = this.Y("<init>", false, Void.TYPE, new Class[]{});
            }
            return;
        }
        this.noArgConstructor = this.Y("<init>", false, Void.TYPE, new Class[]{});
    }

    public Object createAnimationPacket(Object hand) {
        if (ForgeVersion.MC_26_3.d()) {
            return net.minecraft.network.protocol.game.ServerboundPunchPacket.INSTANCE;
        }
        return this.handConstructor.newInstance(hand);
    }

}
