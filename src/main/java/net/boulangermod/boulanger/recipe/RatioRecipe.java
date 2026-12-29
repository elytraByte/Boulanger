package net.boulangermod.boulanger.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.boulangermod.boulanger.component.DoughRecipeComponent;
import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.boulangermod.boulanger.component.value.IngredientInfo;
import net.boulangermod.boulanger.component.value.ProofingStateComponent;
import net.boulangermod.boulanger.content.ingredient.IngredientCategory;
import net.boulangermod.boulanger.content.ingredient.IngredientIdentity;
import net.boulangermod.boulanger.content.ingredient.profile.IngredientProfiles;
import net.boulangermod.boulanger.item.ModItems;
import net.boulangermod.boulanger.util.StreamCodecsCompat;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class RatioRecipe implements Recipe<MixingContainer> {
    private final List<IngredientComponent> components;
    private final double tolerance;
    private final ItemStack result;

    private final @Nullable ResourceLocation processId;

    private final @Nullable Integer rollSizeG;
    private final @Nullable Integer loafSizeG;

    public RatioRecipe(
            List<IngredientComponent> components,
            double tolerance,
            ItemStack result,
            @Nullable Integer rollSizeG,
            @Nullable Integer loafSizeG,
            @Nullable ResourceLocation processId
    ) {
        this.components = List.copyOf(Objects.requireNonNull(components));
        this.tolerance = tolerance;
        this.result = Objects.requireNonNull(result);
        this.rollSizeG = rollSizeG;
        this.loafSizeG = loafSizeG;
        this.processId = processId;
    }

    private record Batch(Map<IngredientCategory, Double> targets, List<IngredientInfo> ingredients,
                         long totalMg) {}

    // One target per category. Split bowls contribute to the same target.
    private Optional<Batch> evaluate(MixingContainer input) {
        var rules = new EnumMap<IngredientCategory, IngredientComponent>(IngredientCategory.class);
        var targets = new EnumMap<IngredientCategory, Double>(IngredientCategory.class);
        for (var rule : components) {
            if (rules.put(rule.category(), rule) != null) return Optional.empty();
            targets.put(rule.category(), rule.targetPercent());
        }

        var amounts = new EnumMap<IngredientCategory, Long>(IngredientCategory.class);
        var ingredients = new ArrayList<IngredientInfo>();
        long total = 0;
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack bowl = input.getItem(slot);
            if (bowl.isEmpty()) continue;
            var weight = bowl.get(ModDataComponentTypes.INGREDIENT_MILLIGRAMS.get());
            if (!bowl.is(ModItems.FILLED_BOWL.get()) || bowl.getCount() != 1
                    || !bowl.has(ModDataComponentTypes.INGREDIENT_TYPE.get())
                    || weight == null || weight.milligrams() <= 0
                    || weight.milligrams() > Long.MAX_VALUE - total) return Optional.empty();

            var identity = IngredientIdentity.from(bowl);
            var source = identity.sourceItem();
            var rule = rules.get(identity.category());
            if (rule == null) return Optional.empty();
            if (!rule.allowedVariants().isEmpty()
                    && !rule.allowedVariants().contains(IngredientProfiles.ingredientIdOf(bowl))) {
                return Optional.empty();
            }
            if ((!rule.allowedItems().isEmpty() || !rule.allowedTags().isEmpty())
                    && rule.allowedItems().stream().noneMatch(item -> item.item() == source)
                    && rule.allowedTags().stream().noneMatch(tag ->
                        source.builtInRegistryHolder().is(TagKey.create(Registries.ITEM, tag)))) {
                return Optional.empty();
            }
            total += weight.milligrams();
            amounts.merge(identity.category(), weight.milligrams(), Long::sum);
            ingredients.add(new IngredientInfo(BuiltInRegistries.ITEM.getKey(source).toString(),
                    identity.category(), weight.milligrams(), identity.flourType()));
        }
        return BakerRatios.matches(amounts, targets, IngredientCategory.FLOUR, tolerance)
                ? Optional.of(new Batch(targets, ingredients, total)) : Optional.empty();
    }

    @Override
    public boolean matches(MixingContainer inv, Level level) {
        return evaluate(inv).isPresent();
    }

    // The recipe holder owns the ID in 1.21. Supply it when producing a playable batch.
    public ItemStack mix(ResourceLocation recipeId, MixingContainer input) {
        return evaluate(input).map(batch -> {
            ItemStack dough = result.copy();
            dough.set(ModDataComponentTypes.DOUGH_RECIPE.get(), DoughRecipeComponent.of(
                    recipeId, processId, batch.ingredients(), batch.totalMg(), batch.targets()));
            if (processId != null) {
                dough.set(ModDataComponentTypes.DOUGH_PROCESS_TYPE.get(), processId);
                dough.set(ModDataComponentTypes.PROOFING_STATE.get(), ProofingStateComponent.start());
            }
            return dough;
        }).orElse(ItemStack.EMPTY);
    }

    @Override
    public ItemStack assemble(MixingContainer inv, HolderLookup.Provider ctx) {
        return evaluate(inv).isPresent() ? result.copy() : ItemStack.EMPTY;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    public @Nullable ResourceLocation getProcessId() { return processId; }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider ctx) {
        return result.copy();
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.RATIO_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.RATIO.get();
    }

    public List<IngredientComponent> getComponents() { return components; }
    public double getTolerance() { return tolerance; }
    public @Nullable Integer getRollSizeG() { return rollSizeG; }
    public @Nullable Integer getLoafSizeG() { return loafSizeG; }

    @Override
    public NonNullList<ItemStack> getRemainingItems(MixingContainer inv) {
        var remaining = NonNullList.withSize(inv.size(), ItemStack.EMPTY);
        for (int slot = 0; slot < inv.size(); slot++) {
            if (inv.getItem(slot).is(ModItems.FILLED_BOWL.get())) {
                remaining.set(slot, new ItemStack(net.minecraft.world.item.Items.BOWL));
            }
        }
        return remaining;
    }

    public boolean hasOnlyOneFlour() {
        return components.stream().filter(c -> c.category() == IngredientCategory.FLOUR).count() == 1;
    }

    // -------------------------------------------------------------
    // SERIALIZER
    // -------------------------------------------------------------
    public static final class Serializer implements RecipeSerializer<RatioRecipe> {

        /**
         * NOTE: No "id" field here anymore. The recipe ID is the datapack path.
         */
        public static final MapCodec<RatioRecipe> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
                IngredientComponent.CODEC.listOf().fieldOf("components").forGetter(RatioRecipe::getComponents),
                Codec.DOUBLE.fieldOf("tolerance").forGetter(RatioRecipe::getTolerance),
                ItemStack.CODEC.fieldOf("result").forGetter(r -> r.result),

                ResourceLocation.CODEC.optionalFieldOf("process")
                        .forGetter(r -> Optional.ofNullable(r.getProcessId())),

                Codec.INT.optionalFieldOf("roll_size_g")
                        .forGetter(r -> Optional.ofNullable(r.getRollSizeG())),
                Codec.INT.optionalFieldOf("loaf_size_g")
                        .forGetter(r -> Optional.ofNullable(r.getLoafSizeG())),

                // legacy read-only (ignored; kept so old JSON fields don't crash loading)
                Codec.DOUBLE.optionalFieldOf("serving_weight").forGetter(r -> Optional.empty()),
                Codec.INT.optionalFieldOf("serving_weight_g").forGetter(r -> Optional.empty())

        ).apply(inst, (components, tolerance, result,
                       processOpt, rollOpt, loafOpt,
                       legacyServingOpt, legacyServingGOpt) -> {

            Integer loaf = loafOpt.orElseGet(() ->
                    legacyServingGOpt.orElseGet(() ->
                            legacyServingOpt.map(d -> (int) Math.round(d)).orElse(null)
                    )
            );

            return new RatioRecipe(
                    components,
                    tolerance,
                    result,
                    rollOpt.orElse(null),
                    loaf,
                    processOpt.orElse(null)
            );
        }));

        @Override
        public MapCodec<RatioRecipe> codec() {
            return CODEC;
        }

        /**
         * NOTE: Stream codec encodes recipe DATA ONLY; the recipe ID is handled externally.
         */
        public static final StreamCodec<RegistryFriendlyByteBuf, RatioRecipe> STREAM_CODEC =
                StreamCodec.of(
                        (buf, r) -> {
                            StreamCodecsCompat.list(IngredientComponent.STREAM_CODEC).encode(buf, r.getComponents());
                            StreamCodecsCompat.DOUBLE.encode(buf, r.getTolerance());
                            ItemStack.STREAM_CODEC.encode(buf, r.result);

                            buf.writeBoolean(r.getProcessId() != null);
                            if (r.getProcessId() != null) {
                                ResourceLocation.STREAM_CODEC.encode(buf, r.getProcessId());
                            }

                            buf.writeBoolean(r.getRollSizeG() != null);
                            if (r.getRollSizeG() != null) buf.writeVarInt(r.getRollSizeG());

                            buf.writeBoolean(r.getLoafSizeG() != null);
                            if (r.getLoafSizeG() != null) buf.writeVarInt(r.getLoafSizeG());
                        },
                        buf -> {
                            List<IngredientComponent> comps =
                                    StreamCodecsCompat.list(IngredientComponent.STREAM_CODEC).decode(buf);
                            double tol = StreamCodecsCompat.DOUBLE.decode(buf);
                            ItemStack result = ItemStack.STREAM_CODEC.decode(buf);

                            ResourceLocation proc = buf.readBoolean() ? ResourceLocation.STREAM_CODEC.decode(buf) : null;

                            Integer roll = buf.readBoolean() ? buf.readVarInt() : null;
                            Integer loaf = buf.readBoolean() ? buf.readVarInt() : null;

                            return new RatioRecipe(comps, tol, result, roll, loaf, proc);
                        }
                );

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, RatioRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
