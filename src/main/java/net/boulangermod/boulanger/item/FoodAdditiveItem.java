package net.boulangermod.boulanger.item;

import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.boulangermod.boulanger.component.value.FoodAdditiveComponent;
import net.boulangermod.boulanger.content.additive.FoodAdditiveType;
import net.boulangermod.boulanger.content.ingredient.IngredientTooltipHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class FoodAdditiveItem extends Item {
    private final FoodAdditiveType additiveType;

    public FoodAdditiveItem(
            Properties properties,
            FoodAdditiveType type
    ) {
        super(
                properties
                        .component(
                                ModDataComponentTypes
                                        .FOOD_ADDITIVE
                                        .get(),
                                type.toComponent()
                        )
                        .component(
                                ModDataComponentTypes
                                        .INGREDIENT_CATEGORY
                                        .get(),
                                type.category()
                        )
        );

        this.additiveType = type;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            List<Component> tooltip,
            TooltipFlag flag
    ) {
        super.appendHoverText(
                stack,
                context,
                tooltip,
                flag
        );

        String id = getAdditiveId(stack);
        IngredientTooltipHelper.appendAdditiveTooltip(
                tooltip, Component.literal(IngredientTooltipHelper.prettyId(id))
        );

        long standardUnitMilligrams = FoodAdditiveType.byId(id)
                .orElse(additiveType)
                .unitMg();

        IngredientTooltipHelper.appendWeightTooltip(
                stack, tooltip, standardUnitMilligrams
        );
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(
                "item.boulanger.food_additive." + getAdditiveId(stack)
        );
    }

    public FoodAdditiveType getType() {
        return additiveType;
    }

    private String getAdditiveId(ItemStack stack) {
        FoodAdditiveComponent component =
                stack.get(ModDataComponentTypes.FOOD_ADDITIVE.get());
        return component != null ? component.id() : additiveType.id();
    }
}
