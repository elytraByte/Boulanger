package net.boulangermod.boulanger.item;

import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.boulangermod.boulanger.component.value.BakeryAdditiveComponent;
import net.boulangermod.boulanger.component.value.WeightComponent;
import net.boulangermod.boulanger.content.additive.BakeryAdditiveType;
import net.boulangermod.boulanger.content.ingredient.IngredientCategory;
import net.boulangermod.boulanger.content.ingredient.IngredientTooltipHelper;
import net.boulangermod.boulanger.content.ingredient.WeightBarHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class BakeryAdditiveItem extends Item {
    private final BakeryAdditiveType type;

    public BakeryAdditiveItem(Properties properties, BakeryAdditiveType type) {
        super(configureProperties(properties, type));
        this.type = type;
    }

    private static Properties configureProperties(Properties properties, BakeryAdditiveType type) {
        properties.component(ModDataComponentTypes.BAKERY_ADDITIVE.get(), type.toComponent())
                .component(ModDataComponentTypes.INGREDIENT_CATEGORY.get(), type.category());

        // Bulk packages are variable-weight ingredients from their first measurement.
        if (isBulkConditioner(type)) {
            properties.component(ModDataComponentTypes.INGREDIENT_MILLIGRAMS.get(),
                    WeightComponent.ofMilligrams(type.unitMg()));
        }
        return properties;
    }

    public BakeryAdditiveType getType() {
        return type;
    }

    private String getAdditiveId(ItemStack stack) {
        BakeryAdditiveComponent additive = stack.get(ModDataComponentTypes.BAKERY_ADDITIVE.get());
        return additive != null ? additive.id() : type.id();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);

        String id = getAdditiveId(stack);
        IngredientTooltipHelper.appendAdditiveTooltip(tooltip,
                Component.literal(IngredientTooltipHelper.prettyId(id)));

        tooltip.add(Component.literal("----------------------------------------------")
                .withStyle(ChatFormatting.GREEN));

        IngredientCategory category = stack.get(ModDataComponentTypes.INGREDIENT_CATEGORY.get());
        if (category == null) category = type.category();

        tooltip.add(Component.literal("Category: " + IngredientTooltipHelper.prettyId(category.name()))
                .withStyle(ChatFormatting.DARK_GRAY));

        if (isBulkConditioner(type)) {
            // Bulk package capacity is independent of stack count, including when empty.
            IngredientTooltipHelper.appendCapacityTooltip(tooltip, currentMilligrams(stack), type.unitMg());
        } else {
            long standardUnitMilligrams = BakeryAdditiveType.byId(id).orElse(type).unitMg();
            IngredientTooltipHelper.appendWeightTooltip(stack, tooltip, standardUnitMilligrams);
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return isBulkConditioner(type);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return WeightBarHelper.getBarWidth(currentMilligrams(stack), type.unitMg());
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return WeightBarHelper.getBarColor(currentMilligrams(stack), type.unitMg());
    }

    private long currentMilligrams(ItemStack stack) {
        WeightComponent weight = stack.get(ModDataComponentTypes.INGREDIENT_MILLIGRAMS.get());
        return weight != null ? weight.milligrams() : type.unitMg();
    }

    private static boolean isBulkConditioner(BakeryAdditiveType type) {
        return switch (type) {
            case S_500_RED, IM_PROVE_200, ADVANTAGE_500_CL -> true;
            default -> false;
        };
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("item.boulanger.bakery_additive." + getAdditiveId(stack));
    }
}
