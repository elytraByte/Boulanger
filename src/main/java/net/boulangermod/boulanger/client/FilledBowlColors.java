package net.boulangermod.boulanger.client;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import net.boulangermod.boulanger.Boulanger;
import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.boulangermod.boulanger.content.ingredient.BowlFill;
import net.boulangermod.boulanger.content.ingredient.profile.IngredientProfiles;
import net.boulangermod.boulanger.item.ModItems;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

@EventBusSubscriber(modid = Boulanger.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class FilledBowlColors extends SimpleJsonResourceReloadListener {
    private record Style(BowlFill fill, int color) {}
    private static final Style POWDER = new Style(BowlFill.POWDER, -1);
    private static final Style FAT = new Style(BowlFill.FAT, -1);
    private static final Style WATER = new Style(BowlFill.WATER, -1);
    private static final Style MILK = new Style(BowlFill.MILK, -1);
    private static volatile Map<ResourceLocation, Style> styles = Map.of();

    private FilledBowlColors() {
        super(new Gson(), "bowl_styles");
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(ModItems.FILLED_BOWL.get(),
                ResourceLocation.fromNamespaceAndPath(Boulanger.MOD_ID, "fill"),
                (stack, level, entity, seed) -> {
                    var weight = stack.get(ModDataComponentTypes.INGREDIENT_MILLIGRAMS.get());
                    return weight == null ? 0.0F : style(stack).fill().predicate(weight.milligrams());
                }));
    }

    @SubscribeEvent
    public static void register(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> layer == 1 ? style(stack).color() : -1, ModItems.FILLED_BOWL.get());
    }

    @SubscribeEvent
    public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new FilledBowlColors());
    }

    private static Style style(ItemStack stack) {
        // Respect flour/additive variants before consulting the original item and broad category.
        var palette = styles;
        var id = IngredientProfiles.ingredientIdOf(stack);
        var variant = palette.get(id);
        if (variant != null) return variant;
        var source = palette.get(BuiltInRegistries.ITEM.getKey(IngredientProfiles.sourceItemOf(stack)));
        if (source != null) return source;
        if (stack.has(ModDataComponentTypes.FLOUR_TYPE.get())) return POWDER;
        var category = stack.get(ModDataComponentTypes.INGREDIENT_CATEGORY.get());
        if (category == null) return POWDER;
        return switch (category) {
            case FAT -> FAT;
            case WATER -> WATER;
            case DAIRY -> MILK;
            default -> POWDER;
        };
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        var next = new HashMap<ResourceLocation, Style>();
        files.forEach((id, element) -> {
            try {
                var json = element.getAsJsonObject();
                var fill = BowlFill.valueOf(json.get("fill").getAsString().toUpperCase(Locale.ROOT));
                int color = -1;
                if (json.has("color")) {
                    String hex = json.get("color").getAsString();
                    if (!fill.tintable() || !hex.matches("#[0-9a-fA-F]{6}")) {
                        throw new IllegalArgumentException("Expected a #RRGGBB tint on a powder or milk layer");
                    }
                    color = 0xFF000000 | Integer.parseInt(hex.substring(1), 16);
                }
                next.put(id, new Style(fill, color));
            } catch (RuntimeException ex) {
                LogUtils.getLogger().warn("Invalid bowl style {}", id, ex);
            }
        });
        styles = Map.copyOf(next);
    }
}
