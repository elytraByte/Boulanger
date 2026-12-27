package net.boulangermod.boulanger.content.ingredient.profile;

import net.boulangermod.boulanger.Boulanger;
import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.boulangermod.boulanger.content.additive.BakeryAdditiveType;
import net.boulangermod.boulanger.content.additive.FoodAdditiveType;
import net.boulangermod.boulanger.content.ingredient.IngredientCategory;
import net.boulangermod.boulanger.content.ingredient.IngredientClassifier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

public final class IngredientProfiles {
    private static final Logger LOG = LogManager.getLogger();
    private IngredientProfiles() {}

    private static volatile Map<ResourceLocation, IngredientProfile> BY_ID = Map.of();
    private static final List<IngredientIdResolver> ID_RESOLVERS = new CopyOnWriteArrayList<>();

    public static void registerIdResolver(IngredientIdResolver resolver) {
        ID_RESOLVERS.add(Objects.requireNonNull(resolver));
    }

    public static void replaceAll(Map<ResourceLocation, IngredientProfile> newMap) {
        BY_ID = Map.copyOf(newMap);
        LOG.info("Loaded {} IngredientProfiles", BY_ID.size());
    }

    /** A weighed bowl retains the source ingredient's item, not the bowl's item. */
    public static Item sourceItemOf(ItemStack stack) {
        var source = stack.get(ModDataComponentTypes.INGREDIENT_TYPE.get());
        return source != null ? source.item() : stack.getItem();
    }

    public static ResourceLocation ingredientIdOf(ItemStack stack) {
        for (IngredientIdResolver resolver : ID_RESOLVERS) {
            ResourceLocation id = resolver.resolve(stack);
            if (id != null) return id;
        }

        var flour = stack.get(ModDataComponentTypes.FLOUR_TYPE.get());
        if (flour != null) {
            ResourceLocation id = variantId(flour.id());
            if (id != null) return id;
        }

        var food = stack.get(ModDataComponentTypes.FOOD_ADDITIVE.get());
        if (food != null) {
            ResourceLocation id = variantId(food.id());
            if (id != null) return id;
        }

        var bakery = stack.get(ModDataComponentTypes.BAKERY_ADDITIVE.get());
        if (bakery != null) {
            ResourceLocation id = variantId(bakery.id());
            if (id != null) return id;
        }

        return BuiltInRegistries.ITEM.getKey(sourceItemOf(stack));
    }

    private static @Nullable ResourceLocation variantId(String id) {
        if (id == null || id.isBlank()) return null;
        return ResourceLocation.tryParse(id.contains(":") ? id : Boulanger.MOD_ID + ":" + id);
    }

    /** Metadata takes precedence for classification, then a loaded profile or item tags. */
    public static IngredientCategory categoryOf(ItemStack stack) {
        IngredientCategory metadata = metadataCategory(stack);
        if (metadata != null) return metadata;
        return profileOf(stack).category();
    }

    private static @Nullable IngredientCategory metadataCategory(ItemStack stack) {
        IngredientCategory category = stack.get(ModDataComponentTypes.INGREDIENT_CATEGORY.get());
        if (category != null) return category;

        if (stack.has(ModDataComponentTypes.FLOUR_TYPE.get())) return IngredientCategory.FLOUR;

        var food = stack.get(ModDataComponentTypes.FOOD_ADDITIVE.get());
        if (food != null) {
            category = FoodAdditiveType.byId(food.id()).map(FoodAdditiveType::category).orElse(null);
            if (category != null) return category;
        }

        var bakery = stack.get(ModDataComponentTypes.BAKERY_ADDITIVE.get());
        if (bakery != null) {
            category = BakeryAdditiveType.byId(bakery.id()).map(BakeryAdditiveType::category).orElse(null);
            if (category != null) return category;
        }

        return null;
    }

    public static IngredientProfile profileOf(ItemStack stack) {
        ResourceLocation id = ingredientIdOf(stack);
        Item sourceItem = sourceItemOf(stack);
        Map<ResourceLocation, IngredientProfile> profiles = BY_ID;

        IngredientProfile profile = profiles.get(id);
        if (profile != null) return profile;

        // Some additive profile IDs use the registered item name rather than the variant ID.
        ResourceLocation sourceId = BuiltInRegistries.ITEM.getKey(sourceItem);
        profile = profiles.get(sourceId);
        if (profile != null && !stack.has(ModDataComponentTypes.FLOUR_TYPE.get())) return profile;

        // For an unknown flour variant, its actual component is a better default
        // than an unrelated generic flour profile.
        IngredientCategory category = metadataCategory(stack);
        if (category == null) category = IngredientClassifier.fromItem(sourceItem);

        var flour = stack.get(ModDataComponentTypes.FLOUR_TYPE.get());
        IngredientProfile.FlourSpec flourSpec = flour != null
                ? new IngredientProfile.FlourSpec(flour.protein(), flour.ash(), 1.0, 1.0)
                : null;

        return defaultProfile(id, category, flourSpec);
    }

    private static IngredientProfile defaultProfile(
            ResourceLocation id, IngredientCategory category, @Nullable IngredientProfile.FlourSpec flour
    ) {
        double water = 0.0, fat = 0.0, sugar = 0.0, salt = 0.0;

        // Preserve the existing category-based fallback policy. Detailed chemistry
        // for mixed ingredients requires an explicit datapack profile.
        switch (category) {
            case WATER -> water = 1.0;
            case FAT -> fat = 1.0;
            case SUGAR -> sugar = 1.0;
            case SALT -> salt = 1.0;
            default -> {}
        }

        return new IngredientProfile(id, category, water, fat, sugar, salt, flour, null, List.of());
    }
}
