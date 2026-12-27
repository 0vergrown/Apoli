package dev.overgrown.apoli.compat.appleskin;

import squeek.appleskin.api.AppleSkinApi;
import squeek.appleskin.api.event.FoodValuesEvent;

public final class AppleSkinCompat implements AppleSkinApi {

    @Override
    public void registerEvents() {
        FoodValuesEvent.EVENT.register(event ->
            event.modifiedFoodValues = AppleSkinFood.modify(event.player, event.itemStack, event.modifiedFoodValues));
    }
}
