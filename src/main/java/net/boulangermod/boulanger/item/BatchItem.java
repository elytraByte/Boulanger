package net.boulangermod.boulanger.item;

import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.boulangermod.boulanger.content.ingredient.IngredientTooltipHelper;
import net.boulangermod.boulanger.recipe.DoughProcessInput;
import net.boulangermod.boulanger.recipe.DoughProcessRecipe;
import net.boulangermod.boulanger.recipe.StepType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public final class BatchItem extends Item {
    public BatchItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public Component getName(ItemStack stack) {
        var type = stack.get(ModDataComponentTypes.BREAD_TYPE.get());
        return type == null ? super.getName(stack)
                : Component.translatable(getDescriptionId() + "." + type.id());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        var batch = stack.get(ModDataComponentTypes.DOUGH_RECIPE.get());
        if (batch == null) return;

        IngredientTooltipHelper.appendTotalWeightTooltip(lines, batch.totalMilligrams());
        if (stack.is(ModItems.DOUGH.get())) appendProcess(stack, context, lines);
        if (flag.isAdvanced()) {
            lines.add(Component.literal(batch.recipeId().toString()).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static void appendProcess(ItemStack stack, TooltipContext context, List<Component> lines) {
        var state = stack.get(ModDataComponentTypes.PROOFING_STATE.get());
        if (state == null) return;

        var input = DoughProcessInput.of(stack, ItemStack.EMPTY);
        var process = DoughProcessRecipe.resolve(context.level(), input);
        var step = process == null ? null : process.currentStep(input).orElse(null);
        if (step == null) {
            // Search-tree tooltips can be built before the client has a level or synced recipes.
            lines.add(Component.translatable("tooltip.boulanger.saved_step",
                    state.stepIndex() + 1, state.ticksInStep()).withStyle(ChatFormatting.YELLOW));
            return;
        }

        var name = Component.translatable("tooltip.boulanger.step." + step.type().id());
        lines.add(Component.translatable("tooltip.boulanger.step", state.stepIndex() + 1,
                process.steps().size(), name).withStyle(ChatFormatting.YELLOW));
        if (step.durationTicks() > 0) {
            String key = step.type() == StepType.BAKE
                    ? "tooltip.boulanger.baking_ticks" : "tooltip.boulanger.proofing_ticks";
            lines.add(Component.translatable(key, state.ticksInStep(), step.durationTicks())
                    .withStyle(ChatFormatting.GREEN));
        }
    }
}
