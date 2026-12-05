package gg.vape.wrapper.impl;

import gg.vape.wrapper.Wrapper;

public class EnchantmentHelperBridge
extends Wrapper {
    public EnchantmentHelperBridge(Object handle) {
        super(handle);
    }

    public static EnchantmentRegistryAccess createLookup() {
        if (ForgeVersion.MC_26_3.d()) {
            return new EnchantmentRegistryAccess(
                    net.minecraft.data.registries.VanillaRegistries.createWorldLookup());
        }
        return new EnchantmentRegistryAccess(EnchantmentHelperBridge.vapeInstance.getMappingsMapperCompat().vanillaRegistries.createLookup());
    }
}
