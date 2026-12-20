package net.boulangermod.boulanger.item;

import net.boulangermod.boulanger.component.DoughRecipeComponent;
import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.boulangermod.boulanger.component.value.ProofingStateComponent;
import net.boulangermod.boulanger.content.ingredient.IngredientTooltipHelper;
import net.boulangermod.boulanger.content.ingredient.RecipeTooltipHelper;
import net.boulangermod.boulanger.recipe.DoughProcessRecipe;
import net.boulangermod.boulanger.recipe.ModRecipeTypes;
import net.boulangermod.boulanger.recipe.ProcessingStep;
import net.boulangermod.boulanger.recipe.StepType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;

public class DoughItem extends Item {
    public DoughItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        String base = "Dough";
        DoughRecipeComponent recipe = stack.get(ModDataComponentTypes.DOUGH_RECIPE.get());

        if (recipe != null && recipe.recipeId() != null) {
            base = IngredientTooltipHelper.prettyId(recipe.recipeId().getPath()) + " Dough";
        } else {
            ResourceLocation processId = stack.get(ModDataComponentTypes.DOUGH_PROCESS_TYPE.get());
            if (processId != null) {
                base = IngredientTooltipHelper.prettyId(processId.getPath()) + " Dough";
            }
        }

        OptionalLong weight = RecipeTooltipHelper.getWeightMilligrams(stack, true);
        if (weight.isPresent() && weight.getAsLong() > 0L) {
            return Component.literal(base + " ("
                    + IngredientTooltipHelper.formatCompactMilligrams(weight.getAsLong()) + ")");
        }
        return Component.literal(base);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);

        if (stack.get(ModDataComponentTypes.DOUGH_RECIPE.get()) == null) {
            tooltip.add(Component.literal("Unmixed dough").withStyle(ChatFormatting.RED));
            return;
        }

        appendProofingTooltip(stack, tooltip);

        if (!Screen.hasShiftDown()) {
            RecipeTooltipHelper.appendShiftHint(tooltip);
            return;
        }

        RecipeTooltipHelper.appendRecipeDetails(stack, tooltip, true);
    }

    private void appendProofingTooltip(ItemStack stack, List<Component> tooltip) {
        ProofingStateComponent state = stack.get(ModDataComponentTypes.PROOFING_STATE.get());
        if (state == null) return;

        int index = Math.max(0, state.stepIndex());
        int number = index + 1;
        String line = "Proofing: Step " + number;

        Optional<ResolvedProcess> resolved = resolveProcess(stack, Minecraft.getInstance().level);
        if (resolved.isPresent()) {
            List<ProcessingStep> steps = resolved.get().recipe().steps();

            if (index >= steps.size()) {
                line = "Proofing: Finished";
            } else {
                StepType type = steps.get(index).type();
                int occurrence = 0;
                for (int i = 0; i <= index; i++) {
                    if (steps.get(i).type() == type) occurrence++;
                }

                String friendly = ordinal(occurrence) + " "
                        + IngredientTooltipHelper.prettyId(type.id());
                line = String.format(Locale.ROOT, "Proofing: Step %d/%d — %s",
                        number, steps.size(), friendly);
            }
        }

        tooltip.add(Component.literal(line).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown()) return InteractionResult.PASS;

        ItemStack stack = context.getItemInHand();
        Optional<ResolvedProcess> resolved = resolveProcess(stack, context.getLevel());
        if (resolved.isEmpty()) return InteractionResult.PASS;

        ResolvedProcess process = resolved.get();
        if (process.currentStep().map(ProcessingStep::type).orElse(null) != StepType.PUNCHDOWN) {
            return InteractionResult.PASS;
        }

        ProofingStateComponent state = process.state();
        stack.set(ModDataComponentTypes.PROOFING_STATE.get(),
                new ProofingStateComponent(state.stepIndex() + 1, 0, state.shaped()));
        player.displayClientMessage(Component.literal("Punched down dough!"), true);
        return InteractionResult.SUCCESS;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return getBarWidth(stack, Minecraft.getInstance().level);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return resolveProcess(stack, Minecraft.getInstance().level)
                .map(ResolvedProcess::isProofStep)
                .orElse(false);
    }

    public int getBarWidth(ItemStack stack, @Nullable Level level) {
        Optional<ResolvedProcess> resolved = resolveProcess(stack, level);
        if (resolved.isEmpty()) return 0;

        ResolvedProcess process = resolved.get();
        if (process.state().stepIndex() >= process.recipe().steps().size()) return 13;
        return (int) (13f * process.progress());
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return resolveProcess(stack, Minecraft.getInstance().level)
                .filter(ResolvedProcess::isProofStep)
                .map(process -> Mth.hsvToRgb(process.progress() / 3.0f, 1.0f, 1.0f))
                .orElse(0);
    }

    private static Optional<ResolvedProcess> resolveProcess(ItemStack stack, @Nullable Level level) {
        if (level == null) return Optional.empty();

        ProofingStateComponent state = stack.get(ModDataComponentTypes.PROOFING_STATE.get());
        ResourceLocation processId = stack.get(ModDataComponentTypes.DOUGH_PROCESS_TYPE.get());
        if (state == null || processId == null) return Optional.empty();

        return findProcessRecipe(level, processId).map(recipe -> new ResolvedProcess(state, recipe));
    }

    private static Optional<DoughProcessRecipe> findProcessRecipe(Level level, ResourceLocation id) {
        // Preserve the process-type lookup used by the existing punchdown and bar logic.
        Optional<DoughProcessRecipe> byProcessType = level.getRecipeManager()
                .getAllRecipesFor(ModRecipeTypes.DOUGH_PROCESS.get()).stream()
                .map(RecipeHolder::value)
                .filter(recipe -> recipe.getType().equals(id))
                .findFirst();

        if (byProcessType.isPresent()) return byProcessType;

        // Also support stacks whose stored identifier is the registered recipe key.
        return level.getRecipeManager().byKey(id)
                .map(RecipeHolder::value)
                .filter(DoughProcessRecipe.class::isInstance)
                .map(DoughProcessRecipe.class::cast);
    }

    private record ResolvedProcess(ProofingStateComponent state, DoughProcessRecipe recipe) {
        private Optional<ProcessingStep> currentStep() {
            int index = state.stepIndex();
            List<ProcessingStep> steps = recipe.steps();
            if (index < 0 || index >= steps.size()) return Optional.empty();
            return Optional.of(steps.get(index));
        }

        private boolean isProofStep() {
            return currentStep().map(ProcessingStep::type).orElse(null) == StepType.PROOF;
        }

        private float progress() {
            return currentStep().map(step -> {
                float duration = Math.max(1, step.durationTicks());
                return Math.min(1f, Math.max(0f, (float) state.ticksInStep() / duration));
            }).orElse(0f);
        }
    }

    private static String ordinal(int number) {
        int mod100 = number % 100;
        if (mod100 >= 11 && mod100 <= 13) return number + "th";
        return switch (number % 10) {
            case 1 -> number + "st";
            case 2 -> number + "nd";
            case 3 -> number + "rd";
            default -> number + "th";
        };
    }
}
