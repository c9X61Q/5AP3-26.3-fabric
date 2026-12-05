package gg.vape.wrapper.impl;

/** Marker-based replacement for tool classes removed in Minecraft 26.3. */
public final class ModernItemType {
    public static final class Axe { private Axe() {} }
    public static final class Hoe { private Hoe() {} }
    public static final class Shovel { private Shovel() {} }

    private ModernItemType() {
    }

    public static boolean matches(Class<?> marker, Object handle) {
        if (!(handle instanceof net.minecraft.world.item.Item item)) {
            return false;
        }
        String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath();
        if (marker == Axe.class) {
            return path.endsWith("_axe");
        }
        if (marker == Hoe.class) {
            return path.endsWith("_hoe");
        }
        if (marker == Shovel.class) {
            return path.endsWith("_shovel");
        }
        return false;
    }
}
