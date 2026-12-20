package net.boulangermod.boulanger.content.ingredient;

import net.boulangermod.boulanger.Boulanger;
import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.boulangermod.boulanger.component.value.WeightComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;

@EventBusSubscriber(
        modid = Boulanger.MOD_ID,
        bus = EventBusSubscriber.Bus.MOD
)
public final class VanillaIngredientComponents {

    private VanillaIngredientComponents() {}

    @SubscribeEvent
    public static void modifyComponents(
            ModifyDefaultComponentsEvent event
    ) {
        registerIngredient(
                event,
                Items.SUGAR,
                113_000L,
                IngredientCategory.SUGAR
        );

        registerIngredient(
                event,
                Items.HONEY_BOTTLE,
                454_000L,
                IngredientCategory.SUGAR
        );
    }

    private static void registerIngredient(
            ModifyDefaultComponentsEvent event,
            Item item,
            long unitMilligrams,
            IngredientCategory category
    ) {
        event.modify(item, builder -> builder
                .set(
                        ModDataComponentTypes.INGREDIENT_UNIT_MILLIGRAMS.get(),
                        WeightComponent.ofMilligrams(unitMilligrams)
                )
                .set(
                        ModDataComponentTypes.INGREDIENT_CATEGORY.get(),
                        category
                )
        );
    }
}