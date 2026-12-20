package net.boulangermod.boulanger.content.ingredient;

import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.boulangermod.boulanger.component.value.IngredientInfo;
import net.boulangermod.boulanger.component.value.WeightComponent;
import net.boulangermod.boulanger.content.flour.FlourType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;

/** Shared recipe snapshot and baker's-percentage presentation for bread and dough. */
public final class RecipeTooltipHelper {
    private RecipeTooltipHelper() {}

    public static void appendShiftHint(List<Component> tooltip) {
        tooltip.add(Component.literal("Hold ").withStyle(ChatFormatting.DARK_GRAY)
                .append(Component.literal("Shift").withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(" for ingredients & baker’s %")
                        .withStyle(ChatFormatting.DARK_GRAY)));
    }

    public static void appendIngredientBreakdown(ItemStack stack, List<Component> tooltip) {
        tooltip.add(Component.literal("Ingredients (baker’s %)").withStyle(ChatFormatting.GREEN));

        var recipe = stack.get(ModDataComponentTypes.DOUGH_RECIPE.get());
        if (recipe != null) {
            Map<String, Long> mgByType = new LinkedHashMap<>();
            long totalFlourMg = 0L;
            for (IngredientInfo info : recipe.ingredients()) {
                if (info.category() != IngredientCategory.FLOUR) continue;
                FlourType flour = info.flourType();
                String key = flour != null ? flour.id() : info.itemId();
                long mg = info.milligrams();
                mgByType.merge(key, mg, Long::sum);
                totalFlourMg += mg;
            }
            if (totalFlourMg > 0L) {
                tooltip.add(Component.literal("• Flours").withStyle(ChatFormatting.GREEN));
                for (var entry : mgByType.entrySet()) {
                    long percent = Math.round(100.0 * entry.getValue() / totalFlourMg);
                    appendPercentage(tooltip, percent, IngredientTooltipHelper.prettyId(entry.getKey()));
                }
            }
        }

        var percentages = stack.get(ModDataComponentTypes.BAKER_PERCENTAGES.get());
        if (percentages != null) {
            boolean hasOthers = percentages.percentages().keySet().stream()
                    .anyMatch(category -> category != IngredientCategory.FLOUR);
            if (hasOthers) {
                tooltip.add(Component.literal("• Other").withStyle(ChatFormatting.GREEN));
                for (var entry : percentages.percentages().entrySet()) {
                    if (entry.getKey() == IngredientCategory.FLOUR) continue;
                    appendPercentage(tooltip, Math.round(entry.getValue()),
                            IngredientTooltipHelper.prettyId(entry.getKey().name()));
                }
            }
        }
    }

    private static void appendPercentage(List<Component> tooltip, long percent, String name) {
        tooltip.add(Component.literal(String.format(Locale.ROOT, "   - %d%% %s", percent, name))
                .withStyle(ChatFormatting.GRAY));
    }

    public static void appendHydration(ItemStack stack, List<Component> tooltip) {
        var percentages = stack.get(ModDataComponentTypes.BAKER_PERCENTAGES.get());
        double hydration = percentages != null
                && percentages.percentages().containsKey(IngredientCategory.WATER)
                ? percentages.percentages().get(IngredientCategory.WATER)
                : 0.0;
        tooltip.add(Component.literal("Hydration: " + Math.round(hydration) + "%")
                .withStyle(ChatFormatting.GREEN));
    }

    /**
     * Stored mass wins, including zero. Only dough may fall back to the
     * recipe snapshot; the snapshot need not equal the baked bread's mass.
     */
    public static OptionalLong getWeightMilligrams(ItemStack stack, boolean allowRecipeFallback) {
        WeightComponent weight = stack.get(ModDataComponentTypes.INGREDIENT_MILLIGRAMS.get());
        if (weight != null) return OptionalLong.of(weight.milligrams());
        if (allowRecipeFallback) {
            var recipe = stack.get(ModDataComponentTypes.DOUGH_RECIPE.get());
            if (recipe != null) return OptionalLong.of(recipe.totalMilligrams());
        }
        return OptionalLong.empty();
    }

    public static void appendRecipeDetails(
            ItemStack stack, List<Component> tooltip, boolean allowRecipeFallback
    ) {
        appendIngredientBreakdown(stack, tooltip);
        appendHydration(stack, tooltip);
        OptionalLong weight = getWeightMilligrams(stack, allowRecipeFallback);
        if (weight.isPresent()) {
            IngredientTooltipHelper.appendTotalWeightTooltip(tooltip, weight.getAsLong());
        } else {
            tooltip.add(Component.literal("Weight: Unknown").withStyle(ChatFormatting.GREEN));
        }
    }
}
