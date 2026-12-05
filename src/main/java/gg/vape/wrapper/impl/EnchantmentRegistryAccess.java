package gg.vape.wrapper.impl;

public class EnchantmentRegistryAccess
extends RegistryLookup {
    public EnchantmentRegistryAccess(Object wrappedObject) {
        super(wrappedObject);
    }

    public EnchantmentRegistry lookupOrThrow(ResourceKey resourceKey) {
        if (ForgeVersion.MC_26_3.d()) {
            return new EnchantmentRegistry(super.lookupOrThrow(resourceKey));
        }
        return new EnchantmentRegistry(EnchantmentRegistryAccess.vapeInstance.getMappings().CT.lookupOrThrow(this.getObject(), resourceKey.getObject()));
    }
}
