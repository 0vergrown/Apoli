package dev.overgrown.apoli.compat.backpack;

import dev.overgrown.apoli.compat.TargetPresentMixinPlugin;
import dev.overgrown.apoli.compat.forge.ForgeRuntime;

public final class BackpackMixinPlugin extends TargetPresentMixinPlugin {
    private static final boolean PRESENT = !ForgeRuntime.PRESENT && BackpackMixinPlugin.class.getClassLoader()
        .getResource("net/p3pp3rf1y/sophisticatedbackpacks/backpack/BackpackItem.class") != null;

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return PRESENT && super.shouldApplyMixin(targetClassName, mixinClassName);
    }
}
