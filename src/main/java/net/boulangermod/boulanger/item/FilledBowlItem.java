package net.boulangermod.boulanger.item;

import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.boulangermod.boulanger.component.value.BakeryAdditiveComponent;
import net.boulangermod.boulanger.component.value.FoodAdditiveComponent;
import net.boulangermod.boulanger.component.value.IngredientItemComponent;
import net.boulangermod.boulanger.component.value.WeightComponent;
import net.boulangermod.boulanger.content.flour.FlourType;
import net.boulangermod.boulanger.content.ingredient.IngredientCategory;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Locale;

public final class FilledBowlItem extends Item {
    public FilledBowlItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        Component ingredient = resolveIngredientName(stack);
        return ingredient == null ? super.getName(stack)
                : Component.translatable("item.boulanger.filled_bowl.of", ingredient);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            List<Component> tooltip,
            TooltipFlag tooltipFlag
    ) {
        super.appendHoverText(
                stack,
                context,
                tooltip,
                tooltipFlag
        );

        WeightComponent weight =
                stack.get(
                        ModDataComponentTypes
                                .INGREDIENT_MILLIGRAMS
                                .get()
                );

        if (weight != null) {
            tooltip.add(
                    Component.literal(
                                    formatWeight(
                                            weight.milligrams()
                                    )
                            )
                            .withStyle(ChatFormatting.GREEN)
            );
        }
    }

    private static Component resolveIngredientName(ItemStack stack) {
        IngredientItemComponent source = stack.get(ModDataComponentTypes.INGREDIENT_TYPE.get());
        Item item = source == null ? Items.AIR : source.item();
        if (item == Items.WATER_BUCKET) return Component.translatable("block.minecraft.water");
        if (item == Items.MILK_BUCKET) return Component.translatable("item.boulanger.filled_bowl.milk");
        if (item == Items.HONEY_BOTTLE) return Component.translatable("item.boulanger.filled_bowl.honey");

        // A single source item can represent several different ingredients.
        FlourType flour = stack.get(ModDataComponentTypes.FLOUR_TYPE.get());
        if (flour != null) return variantName("flour", flour.id());

        FoodAdditiveComponent food = stack.get(ModDataComponentTypes.FOOD_ADDITIVE.get());
        if (food != null) return variantName("food_additive", food.id());

        BakeryAdditiveComponent bakery = stack.get(ModDataComponentTypes.BAKERY_ADDITIVE.get());
        if (bakery != null) return variantName("bakery_additive", bakery.id());

        if (item != null && item != Items.AIR && item != stack.getItem()) {
            return new ItemStack(item).getHoverName();
        }

        IngredientCategory category =
                stack.get(
                        ModDataComponentTypes
                                .INGREDIENT_CATEGORY
                                .get()
                );

        if (category != null) {
            return Component.literal(
                    toTitleCase(
                            category.name()
                                    .replace('_', ' ')
                                    .toLowerCase(Locale.ROOT)
                    )
            );
        }

        return null;
    }

    /**
     * Formats milligrams without floating-point arithmetic.
     */
    private static String formatWeight(
            long milligrams
    ) {
        milligrams = Math.max(0L, milligrams);

        if (milligrams < 1_000L) {
            return "Weight: " + milligrams + " mg";
        }

        long wholeGrams = milligrams / 1_000L;
        long remainingMilligrams = milligrams % 1_000L;

        if (remainingMilligrams == 0L) {
            return "Weight: " + wholeGrams + " g";
        }

        String fraction = String.format(
                Locale.ROOT,
                "%03d",
                remainingMilligrams
        );

        int end = fraction.length();
        while (end > 0
                && fraction.charAt(end - 1) == '0') {
            end--;
        }

        return "Weight: "
                + wholeGrams
                + "."
                + fraction.substring(0, end)
                + " g";
    }

    private static Component variantName(String group, String id) {
        if (id == null || id.isBlank()) return null;

        String path = id;
        int namespaceSeparator = id.indexOf(':');

        if (namespaceSeparator >= 0
                && namespaceSeparator + 1 < id.length()) {
            path = id.substring(namespaceSeparator + 1);
        }

        path = path.toLowerCase(Locale.ROOT);
        return Component.translatableWithFallback("item.boulanger." + group + "." + path,
                toTitleCase(path.replace('_', ' ')));
    }

    private static String toTitleCase(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }

        String[] words = value.split("\\s+");
        StringBuilder result = new StringBuilder();

        for (String word : words) {
            if (word.isEmpty()) {
                continue;
            }

            if (!result.isEmpty()) {
                result.append(' ');
            }

            result.append(
                    Character.toUpperCase(word.charAt(0))
            );

            if (word.length() > 1) {
                result.append(word.substring(1));
            }
        }

        return result.toString();
    }
}