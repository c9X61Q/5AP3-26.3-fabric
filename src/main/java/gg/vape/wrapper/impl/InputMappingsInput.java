package gg.vape.wrapper.impl;

import gg.vape.mapping.mappings.MInputMappingsInput;
import gg.vape.wrapper.Wrapper;

public class InputMappingsInput
extends Wrapper {
    public InputMappingsInput(Object wrappedObject) {
        super(wrappedObject);
    }

    public int getKeyCode() {
        if (ForgeVersion.MC_26_3.d()
                && this.I instanceof com.mojang.blaze3d.platform.InputConstants.Key key) {
            int value = key.getValue();
            return key.getType() == com.mojang.blaze3d.platform.InputConstants.Type.MOUSE
                    ? value - 1 : value;
        }
        return MInputMappingsInput.getKeyCode(InputMappingsInput.vapeInstance.getMappingsMapperCompat().hm, this.I);
    }
}
