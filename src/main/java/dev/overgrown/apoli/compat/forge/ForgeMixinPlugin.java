package dev.overgrown.apoli.compat.forge;

import dev.overgrown.apoli.compat.TargetPresentMixinPlugin;

public final class ForgeMixinPlugin extends TargetPresentMixinPlugin {
    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return ForgeRuntime.PRESENT && super.shouldApplyMixin(targetClassName, mixinClassName);
    }
}
