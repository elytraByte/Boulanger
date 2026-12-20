package net.boulangermod.boulanger.content.ingredient;

import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.boulangermod.boulanger.component.value.WeightComponent;
import net.boulangermod.boulanger.content.ingredient.mass.IngredientMassResolver;
import net.boulangermod.boulanger.content.flour.FlourType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

/**
 * Shared display logic for ingredient tooltips.
 * IngredientMassResolver remains the authoritative source of actual mass.
 */
public final class IngredientTooltipHelper {
    private IngredientTooltipHelper() {}

    public static void appendAdditiveTooltip(
            List<Component> tooltip,
            Component name
    ) {
        tooltip.add(Component.literal("Additive: ")
                .append(name)
                .withStyle(ChatFormatting.GRAY));
    }

    /**
     * The standard unit mass is used as the original capacity for partial
     * ingredients, since the resolver's unit mass then represents divisibility.
     */
    public static void appendWeightTooltip(
            ItemStack stack,
            List<Component> tooltip,
            long standardUnitMilligrams
    ) {
        WeightComponent explicitWeight =
                stack.get(ModDataComponentTypes.INGREDIENT_MILLIGRAMS.get());
        if (explicitWeight != null && explicitWeight.milligrams() == 0L && !stack.isEmpty()) {
            // Empty packages still have a meaningful displayable capacity.
            appendCapacityTooltip(tooltip, 0L, standardCapacity(stack, standardUnitMilligrams));
            return;
        }

        IngredientMassResolver.resolve(stack).ifPresent(mass -> {
            if (explicitWeight != null) {
                appendCapacityTooltip(tooltip, mass.totalMilligrams(),
                        standardCapacity(stack, standardUnitMilligrams));
                return;
            }

            if (stack.getMaxStackSize() == 1) {
                appendCapacityTooltip(tooltip, mass.totalMilligrams(), mass.unitMilligrams());
                return;
            }

            int count = stack.getCount();
            addWeightLine(tooltip, "Unit Weight: "
                    + formatMilligrams(mass.unitMilligrams()));
            addWeightLine(tooltip, "Stack Weight: "
                    + formatMilligrams(mass.totalMilligrams())
                    + " (" + count + (count == 1 ? " unit)" : " units)"));
        });
    }

    private static long standardCapacity(ItemStack stack, long fallback) {
        WeightComponent unitWeight =
                stack.get(ModDataComponentTypes.INGREDIENT_UNIT_MILLIGRAMS.get());
        return unitWeight != null ? unitWeight.milligrams() : fallback;
    }

    public static void appendCapacityTooltip(
            List<Component> tooltip, long currentMilligrams, long capacityMilligrams
    ) {
        addWeightLine(tooltip, "Weight: " + formatMilligrams(currentMilligrams)
                + " / " + formatMilligrams(capacityMilligrams));
    }

    public static void appendTotalWeightTooltip(List<Component> tooltip, long milligrams) {
        addWeightLine(tooltip, "Weight: " + formatMilligrams(milligrams));
    }

    public static void appendFlourProperties(List<Component> tooltip, FlourType flour) {
        tooltip.add(Component.literal(String.format(Locale.ROOT, "Ash: %.2f%%", flour.ash()))
                .withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.literal(String.format(Locale.ROOT, "Protein: %.1f%%", flour.protein()))
                .withStyle(ChatFormatting.BLUE));
    }

    // Preserve the existing compact item-name format, distinct from exact tooltip masses.
    public static String formatCompactMilligrams(long milligrams) {
        milligrams = Math.max(0L, milligrams);
        if (milligrams < 1_000L) return milligrams + "mg";
        if (milligrams % 1_000L == 0L) return (milligrams / 1_000L) + "g";
        return String.format(Locale.ROOT, "%.1fg", milligrams / 1000.0);
    }

    private static void addWeightLine(List<Component> tooltip, String text) {
        tooltip.add(Component.literal(text).withStyle(ChatFormatting.GREEN));
    }

    public static String formatMilligrams(long milligrams) {
        milligrams = Math.max(0L, milligrams);
        if (milligrams < 1_000L) {
            return milligrams + " mg";
        }
        return BigDecimal.valueOf(milligrams, 3)
                .stripTrailingZeros()
                .toPlainString() + " g";
    }

    public static String prettyId(String id) {
        if (id == null || id.isEmpty()) {
            return "";
        }

        int separator = id.indexOf(':');
        String path = separator >= 0 ? id.substring(separator + 1) : id;
        StringBuilder result = new StringBuilder();

        for (String word : path.toLowerCase(Locale.ROOT).split("_")) {
            if (word.isEmpty()) {
                continue;
            }
            if (result.length() > 0) {
                result.append(' ');
            }
            result.append(Character.toUpperCase(word.charAt(0)));
            result.append(word.substring(1));
        }

        return result.toString();
    }
}
