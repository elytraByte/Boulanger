package net.boulangermod.boulanger.item;

import net.boulangermod.boulanger.Boulanger;
import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.boulangermod.boulanger.component.value.WeightComponent;
import net.boulangermod.boulanger.content.flour.FiftyPoundBagType;
import net.boulangermod.boulanger.content.flour.FlourType;
import net.boulangermod.boulanger.content.ingredient.IngredientTooltipHelper;
import net.boulangermod.boulanger.content.ingredient.WeightBarHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class FiftyPoundBagItem extends Item {
    public static final long MAX_MILLIGRAMS = FiftyPoundBagType.MAX_MILLIGRAMS;

    public FiftyPoundBagItem(Properties properties) {
        super(properties);
    }

    @Override
    public String getDescriptionId(ItemStack stack) {
        FlourType flour = stack.get(ModDataComponentTypes.FLOUR_TYPE.get());
        if (flour == null) return super.getDescriptionId(stack);

        return "item." + Boulanger.MOD_ID + ".fifty_pound_bag." + flourPath(flour);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return stack.has(ModDataComponentTypes.INGREDIENT_MILLIGRAMS.get());
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return WeightBarHelper.getBarWidth(currentMilligrams(stack), MAX_MILLIGRAMS);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return WeightBarHelper.getBarColor(currentMilligrams(stack), MAX_MILLIGRAMS);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);

        FlourType flour = stack.get(ModDataComponentTypes.FLOUR_TYPE.get());
        if (flour != null) {
            String flourKey = "item." + Boulanger.MOD_ID + ".flour." + flourPath(flour);
            tooltip.add(Component.literal("Contains: ")
                    .append(Component.translatable(flourKey))
                    .withStyle(ChatFormatting.GRAY));
            IngredientTooltipHelper.appendFlourProperties(tooltip, flour);
        }

        IngredientTooltipHelper.appendCapacityTooltip(tooltip, currentMilligrams(stack), MAX_MILLIGRAMS);
    }

    private long currentMilligrams(ItemStack stack) {
        WeightComponent weight = stack.get(ModDataComponentTypes.INGREDIENT_MILLIGRAMS.get());
        // A regular flour unit is not a valid fallback for a bulk bag.
        return weight != null ? weight.milligrams() : 0L;
    }

    private static String flourPath(FlourType flour) {
        ResourceLocation rl = ResourceLocation.tryParse(flour.id());
        return rl != null ? rl.getPath() : flour.id();
    }
}
