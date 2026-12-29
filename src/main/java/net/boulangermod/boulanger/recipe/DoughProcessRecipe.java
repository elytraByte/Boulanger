package net.boulangermod.boulanger.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.boulangermod.boulanger.component.value.PanTypeComponent;
import net.boulangermod.boulanger.component.value.ProofingStateComponent;
import net.boulangermod.boulanger.content.pan.PanType;
import net.boulangermod.boulanger.item.ModItems;
import net.boulangermod.boulanger.item.PortionKind;
import net.boulangermod.boulanger.util.StreamCodecsCompat;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;

public final class DoughProcessRecipe implements Recipe<DoughProcessInput> {

    private final List<ProcessingStep> steps;
    private final Map<PortionKind, PanServing> serving;

    public DoughProcessRecipe(List<ProcessingStep> steps, Map<PortionKind, PanServing> serving) {
        this.steps = steps != null ? List.copyOf(steps) : List.of();
        this.serving = serving != null ? Map.copyOf(serving) : Map.of();
    }

    public List<ProcessingStep> steps() { return steps; }
    public Map<PortionKind, PanServing> serving() { return serving; }

    // ---------------------------------------------------------------------
    // ID lookup — use the current level's recipe manager, never a static cache.
    // ---------------------------------------------------------------------
    /** Legacy lifecycle hook; no index is maintained anymore. */
    @Deprecated
    public static void rebuildIndex(RecipeManager manager) {}

    /** Legacy lifecycle hook; no index is maintained anymore. */
    @Deprecated
    public static void clearIndex() {}

    /** Resolve a process recipe by the registered datapack recipe ID. */
    public static @Nullable DoughProcessRecipe resolve(Level level, @Nullable ResourceLocation processId) {
        if (level == null || processId == null) return null;

        return level.getRecipeManager().byKey(processId)
                .map(RecipeHolder::value)
                .filter(DoughProcessRecipe.class::isInstance)
                .map(DoughProcessRecipe.class::cast)
                .orElse(null);
    }

    /** Resolve from an input that stores DOUGH_PROCESS_TYPE on the dough stack. */
    public static @Nullable DoughProcessRecipe resolve(Level level, DoughProcessInput input) {
        return resolve(level, input != null ? input.getDoughType() : null);
    }

    // ---------------------------------------------------------------------
    // Stream / JSON Codecs (no "id" field)
    // ---------------------------------------------------------------------
    private static final StreamCodec<RegistryFriendlyByteBuf, List<ProcessingStep>> STEP_LIST_STREAM_CODEC =
            StreamCodecsCompat.list(ProcessingStep.STREAM_CODEC);

    private static final StreamCodec<RegistryFriendlyByteBuf, Map<PortionKind, PanServing>> SERVING_MAP_STREAM_CODEC =
            StreamCodecsCompat.map(PortionKind.STREAM_CODEC_RF, PanServing.STREAM_CODEC_RF);

    public static final StreamCodec<RegistryFriendlyByteBuf, DoughProcessRecipe> STREAM_CODEC =
            StreamCodec.of(
                    (buf, v) -> {
                        STEP_LIST_STREAM_CODEC.encode(buf, v.steps());
                        SERVING_MAP_STREAM_CODEC.encode(buf, v.serving());
                    },
                    buf -> new DoughProcessRecipe(
                            STEP_LIST_STREAM_CODEC.decode(buf),
                            SERVING_MAP_STREAM_CODEC.decode(buf)
                    )
            );

    /**
     * NOTE: No "id" field. The recipe id is the datapack path and is available via RecipeHolder.id().
     */
    private static final MapCodec<DoughProcessRecipe> FIELDS = RecordCodecBuilder.mapCodec(
            i -> i.group(
                    ProcessingStep.CODEC.listOf().fieldOf("steps").forGetter(DoughProcessRecipe::steps),
                    Codec.unboundedMap(PortionKind.CODEC, PanServing.CODEC)
                            .optionalFieldOf("serving", Map.of())
                            .forGetter(DoughProcessRecipe::serving)
            ).apply(i, DoughProcessRecipe::new)
    );

    public static final MapCodec<DoughProcessRecipe> MAP_CODEC = FIELDS.validate(recipe -> {
        // Leave older, non-panned process definitions readable.
        if (recipe.steps.stream().anyMatch(step -> step.type() == StepType.PAN)
                && !recipe.isLoafProcess()) {
            return DataResult.error(() -> "Expected optional proof, pan, final_proof, bake and one loaf pan");
        }
        return DataResult.success(recipe);
    });

    public static final Codec<DoughProcessRecipe> CODEC = MAP_CODEC.codec();

    // ---------------------------------------------------------------------
    // Recipe implementation
    // ---------------------------------------------------------------------

    /** A straight dough may omit bulk fermentation. Shaping is part of panning for now. */
    private boolean isLoafProcess() {
        PanServing loaf = serving.get(PortionKind.LOAF);
        if (loaf == null || loaf.panType() != PanType.LOAF || loaf.perPanCapacity() != 1) return false;
        int pan = steps.size() - 3;
        if (pan != 0 && pan != 1) return false;
        if (pan == 1 && (steps.getFirst().type() != StepType.PROOF || steps.getFirst().minutes() == 0)) {
            return false;
        }
        ProcessingStep bake = steps.getLast();
        return steps.get(pan).type() == StepType.PAN && steps.get(pan).minutes() == 0
                && steps.get(pan).temperatureC() == 0
                && steps.get(pan + 1).type() == StepType.FINAL_PROOF && steps.get(pan + 1).minutes() > 0
                && bake.type() == StepType.BAKE && bake.minutes() > 0 && bake.temperatureC() > 0;
    }

    /** Use resolve(level, input) first. Invalid or stale progress never restarts silently. */
    public Optional<ProcessingStep> currentStep(DoughProcessInput input) {
        ItemStack dough = input.dough();
        var state = dough.get(ModDataComponentTypes.PROOFING_STATE.get());
        var batch = dough.get(ModDataComponentTypes.DOUGH_RECIPE.get());
        if (!isLoafProcess() || input.getDoughType() == null || !dough.is(ModItems.DOUGH.get())
                || dough.getCount() != 1 || batch == null || batch.totalMilligrams() <= 0
                || !dough.has(ModDataComponentTypes.BREAD_TYPE.get())
                || state == null || state.stepIndex() >= steps.size()) return Optional.empty();

        ProcessingStep step = steps.get(state.stepIndex());
        boolean panned = step.type() == StepType.FINAL_PROOF || step.type() == StepType.BAKE;
        var pan = dough.get(ModDataComponentTypes.PAN_TYPE.get());
        if (state.shaped() != panned || panned != (pan != null)) return Optional.empty();
        if (pan != null && pan.type() != getPanTypeFor(PortionKind.LOAF)) return Optional.empty();
        if (state.ticksInStep() >= Math.max(1, step.durationTicks())) return Optional.empty();
        return Optional.of(step);
    }

    /** A complete transaction. Replace both machine slots together only after success. */
    public record Result(ItemStack product, ItemStack panAfter) {}

    public static Optional<Result> plan(Level level, DoughProcessInput input) {
        DoughProcessRecipe recipe = resolve(level, input);
        return recipe == null ? Optional.empty() : recipe.transition(input);
    }

    private Optional<Result> transition(DoughProcessInput input) {
        ProcessingStep step = currentStep(input).orElse(null);
        if (step == null || input.action() != step.type() || input.elapsedTicks() < 0) return Optional.empty();
        ItemStack dough = input.dough();
        ProofingStateComponent state = dough.get(ModDataComponentTypes.PROOFING_STATE.get());
        if (step.type() == StepType.PAN) {
            var pan = input.pan().get(ModDataComponentTypes.PAN_TYPE.get());
            // The pan is represented by its type while occupied. Never discard custom pan data.
            if (input.elapsedTicks() != 0 || input.pan().getCount() != 1 || pan == null
                    || pan.type() != getPanTypeFor(PortionKind.LOAF)
                    || !ItemStack.isSameItemSameComponents(input.pan(), new ItemStack(ModItems.LOAF_PAN.get()))) {
                return Optional.empty();
            }
            ItemStack shaped = dough.copy();
            shaped.set(ModDataComponentTypes.PAN_TYPE.get(), PanTypeComponent.of(pan.type()));
            shaped.set(ModDataComponentTypes.PROOFING_STATE.get(),
                    new ProofingStateComponent(state.stepIndex() + 1, 0, true));
            return Optional.of(new Result(shaped, ItemStack.EMPTY));
        }

        // Time belongs to exactly one machine operation. Never carry surplus ticks into the next.
        if (input.elapsedTicks() == 0 || !input.pan().isEmpty()) return Optional.empty();
        int remaining = step.durationTicks() - state.ticksInStep();
        if (input.elapsedTicks() >= remaining && step.type() == StepType.BAKE) {
            var loaf = new ItemStack(ModItems.LOAF.get());
            loaf.set(ModDataComponentTypes.DOUGH_RECIPE.get(), dough.get(ModDataComponentTypes.DOUGH_RECIPE.get()));
            loaf.set(ModDataComponentTypes.BREAD_TYPE.get(), dough.get(ModDataComponentTypes.BREAD_TYPE.get()));
            return Optional.of(new Result(loaf, new ItemStack(ModItems.LOAF_PAN.get())));
        }

        var next = input.elapsedTicks() >= remaining
                ? new ProofingStateComponent(state.stepIndex() + 1, 0, state.shaped())
                : state.withTicksInStep(state.ticksInStep() + input.elapsedTicks());
        ItemStack output = dough.copy();
        output.set(ModDataComponentTypes.PROOFING_STATE.get(), next);
        return Optional.of(new Result(output, ItemStack.EMPTY));
    }

    @Override
    public boolean matches(DoughProcessInput input, Level level) {
        return input != null && resolve(level, input) == this
                && (input.action() == null ? currentStep(input).isPresent() : transition(input).isPresent());
    }

    @Override
    public ItemStack assemble(DoughProcessInput input, HolderLookup.Provider lookup) {
        return transition(input).map(Result::product).orElse(ItemStack.EMPTY);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(DoughProcessInput input) {
        var slots = NonNullList.withSize(2, ItemStack.EMPTY);
        transition(input).ifPresent(result -> slots.set(1, result.panAfter()));
        return slots;
    }

    @Override
    public boolean isSpecial() { return true; }

    @Override
    public boolean canCraftInDimensions(int w, int h) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider lookup) {
        return isLoafProcess() ? new ItemStack(ModItems.LOAF.get()) : ItemStack.EMPTY;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.DOUGH_PROCESS.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.DOUGH_PROCESS.get();
    }

    // ---------------------------------------------------------------------
    // Serving helpers
    // ---------------------------------------------------------------------

    public @Nullable PanType getPanTypeFor(PortionKind kind) {
        PanServing ps = serving.get(kind);
        return ps != null ? ps.panType() : null;
    }

    public @Nullable Integer getPerPanCapacityFor(PortionKind kind) {
        PanServing ps = serving.get(kind);
        return ps != null ? ps.perPanCapacity() : null;
    }

    public @Nullable Integer getServingWeightGFor(PortionKind kind) {
        PanServing ps = serving.get(kind);
        return ps != null ? ps.servingWeightG() : null;
    }

    public @Nullable PanType getAnyPanType() {
        // Stable enum order, rather than the unspecified iteration order of Map.copyOf.
        for (PortionKind kind : PortionKind.values()) {
            PanServing entry = serving.get(kind);
            if (entry != null) return entry.panType();
        }
        return null;
    }
}
