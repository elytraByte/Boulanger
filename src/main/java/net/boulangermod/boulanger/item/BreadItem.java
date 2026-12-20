package net.boulangermod.boulanger.item;

import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.boulangermod.boulanger.content.bread.BreadType;
import net.boulangermod.boulanger.content.ingredient.IngredientTooltipHelper;
import net.boulangermod.boulanger.content.ingredient.RecipeTooltipHelper;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import javax.annotation.Nullable;
import java.util.List;
import java.util.OptionalLong;

public class BreadItem extends Item {
    public BreadItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable TooltipContext context,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);

        if (!Screen.hasShiftDown()) {
            RecipeTooltipHelper.appendShiftHint(tooltip);
            return;
        }

        // The dough snapshot must not be assumed to be the final baked weight.
        RecipeTooltipHelper.appendRecipeDetails(stack, tooltip, false);
    }

    @Override
    public Component getName(ItemStack stack) {
        BreadType bread = resolveBreadType(stack);
        String baseName = bread != null
                ? IngredientTooltipHelper.prettyId(bread.id())
                : super.getName(stack).getString();

        OptionalLong weight = RecipeTooltipHelper.getWeightMilligrams(stack, false);
        if (weight.isPresent() && weight.getAsLong() > 0L) {
            return Component.literal(baseName + " ("
                    + IngredientTooltipHelper.formatCompactMilligrams(weight.getAsLong()) + ")");
        }
        return Component.literal(baseName);
    }

    private BreadType resolveBreadType(ItemStack stack) {
        BreadType bread = stack.get(ModDataComponentTypes.BREAD_TYPE.get());
        if (bread != null) return bread;

        var cmd = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        if (cmd != null) {
            int index = cmd.value();
            for (BreadType type : BreadType.values()) {
                if (type.modelIndex() == index) return type;
            }
        }
        return null;
    }
}
