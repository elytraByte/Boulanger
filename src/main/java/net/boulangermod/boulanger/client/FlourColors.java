package net.boulangermod.boulanger.client;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import net.boulangermod.boulanger.Boulanger;
import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.boulangermod.boulanger.content.ingredient.IngredientCategory;
import net.boulangermod.boulanger.item.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

import java.util.HashMap;
import java.util.Map;

@EventBusSubscriber(modid = Boulanger.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class FlourColors extends SimpleJsonResourceReloadListener {
    private record Palette(int dough, int crust, int detail) {}
    private static final Palette DEFAULT = new Palette(0xffedc4, 0xffb457, 0xffdfa0);
    private static volatile Map<ResourceLocation, Palette> colors = Map.of();

    private FlourColors() {
        super(new Gson(), "flour_colors");
    }

    @SubscribeEvent
    public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new FlourColors());
    }

    @SubscribeEvent
    public static void register(RegisterColorHandlersEvent.Item event) {
        event.register(FlourColors::tint, ModItems.DOUGH.get(), ModItems.LOAF.get());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resources, ProfilerFiller profiler) {
        var next = new HashMap<ResourceLocation, Palette>();
        files.forEach((id, element) -> {
            try {
                var json = element.getAsJsonObject();
                next.put(id, new Palette(rgb(json.get("dough")), rgb(json.get("crust")), rgb(json.get("detail"))));
            } catch (RuntimeException ex) {
                LogUtils.getLogger().warn("Invalid flour palette {}", id, ex);
            }
        });
        colors = Map.copyOf(next);
    }

    private static int rgb(JsonElement value) {
        String hex = value.getAsString();
        if (!hex.matches("#[0-9a-fA-F]{6}")) throw new IllegalArgumentException(hex);
        return Integer.parseInt(hex.substring(1), 16);
    }

    private static int layer(Palette palette, boolean baked, int index) {
        if (index == 1) return palette.detail();
        return baked ? palette.crust() : palette.dough();
    }

    // Use the actual flour mass in the batch. Salt and water do not dilute the color.
    private static int tint(ItemStack stack, int index) {
        if (index != 0 && index != 1) return -1;
        boolean baked = stack.is(ModItems.LOAF.get());
        var batch = stack.get(ModDataComponentTypes.DOUGH_RECIPE.get());
        double red = 0, green = 0, blue = 0, total = 0;
        if (batch != null) {
            for (var ingredient : batch.ingredients()) {
                if (ingredient.category() != IngredientCategory.FLOUR || ingredient.flourType() == null) continue;
                String id = ingredient.flourType().id();
                var key = ResourceLocation.tryParse(id.contains(":") ? id : Boulanger.MOD_ID + ":" + id);
                int rgb = layer(key == null ? DEFAULT : colors.getOrDefault(key, DEFAULT), baked, index);
                double mass = ingredient.milligrams();
                red += (rgb >> 16 & 255) * mass;
                green += (rgb >> 8 & 255) * mass;
                blue += (rgb & 255) * mass;
                total += mass;
            }
        }
        if (total == 0) return 0xff000000 | layer(DEFAULT, baked, index);
        return 0xff000000 | (int) Math.round(red / total) << 16
                | (int) Math.round(green / total) << 8 | (int) Math.round(blue / total);
    }
}
