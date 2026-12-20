package net.boulangermod.boulanger.client;

import net.boulangermod.boulanger.Boulanger;
import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.boulangermod.boulanger.component.value.WeightComponent;
import net.boulangermod.boulanger.content.ingredient.IngredientTooltipHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(
        modid = Boulanger.MOD_ID,
        bus = EventBusSubscriber.Bus.GAME,
        value = Dist.CLIENT
)
public final class VanillaIngredientTooltips {
    private VanillaIngredientTooltips() {}

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();

        WeightComponent unitWeight = stack.get(
                ModDataComponentTypes.INGREDIENT_UNIT_MILLIGRAMS.get()
        );

        if (unitWeight == null) {
            return;
        }

        IngredientTooltipHelper.appendAdditiveTooltip(
                event.getToolTip(),
                stack.getItem().getName(stack)
        );

        IngredientTooltipHelper.appendWeightTooltip(
                stack,
                event.getToolTip(),
                unitWeight.milligrams()
        );
    }
}