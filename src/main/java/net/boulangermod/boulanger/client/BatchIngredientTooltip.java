package net.boulangermod.boulanger.client;

import com.mojang.datafixers.util.Either;
import net.boulangermod.boulanger.Boulanger;
import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.boulangermod.boulanger.component.value.IngredientInfo;
import net.boulangermod.boulanger.content.ingredient.IngredientCategory;
import net.boulangermod.boulanger.content.ingredient.IngredientTooltipHelper;
import net.boulangermod.boulanger.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

@EventBusSubscriber(modid = Boulanger.MOD_ID, value = Dist.CLIENT)
public final class BatchIngredientTooltip {
    private BatchIngredientTooltip() {}

    @SubscribeEvent
    public static void onTooltip(RenderTooltipEvent.GatherComponents event) {
        var stack = event.getItemStack();
        if (!stack.is(ModItems.DOUGH.get()) && !stack.is(ModItems.LOAF.get())) return;
        var batch = stack.get(ModDataComponentTypes.DOUGH_RECIPE.get());
        if (batch == null || batch.ingredients().isEmpty()) return;

        var lines = event.getTooltipElements();
        if (!Screen.hasShiftDown()) {
            lines.add(Either.left(Component.translatable("tooltip.boulanger.hold_shift",
                            Component.literal("Shift").withStyle(ChatFormatting.YELLOW))
                    .withStyle(ChatFormatting.GRAY)));
            return;
        }

        // Group split bowls by ingredient. A flour's identity is independent of its packaging.
        var amounts = new LinkedHashMap<Key, Long>();
        long flourMg = 0;
        for (var ingredient : batch.ingredients()) {
            long mg = ingredient.milligrams();
            if (mg <= 0) continue;
            amounts.merge(Key.of(ingredient), mg, Long::sum);
            if (ingredient.category() == IngredientCategory.FLOUR) flourMg += mg;
        }
        if (amounts.isEmpty()) return;

        var rows = new ArrayList<Row>(amounts.size());
        for (var entry : amounts.entrySet()) {
            long mg = entry.getValue();
            var weight = Component.literal(IngredientTooltipHelper.formatMilligrams(mg))
                    .withStyle(ChatFormatting.GREEN);
            var percentage = Component.literal(flourMg > 0 ? "(" + percent(mg, flourMg) + ")" : "")
                    .withStyle(ChatFormatting.LIGHT_PURPLE);
            rows.add(new Row(weight, percentage, entry.getKey().name()));
        }
        lines.add(Either.left(Component.translatable("tooltip.boulanger.ingredients")
                .withStyle(ChatFormatting.YELLOW)));
        lines.add(Either.right(new Table(List.copyOf(rows))));
    }

    @EventBusSubscriber(modid = Boulanger.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterClientTooltipComponentFactoriesEvent event) {
            event.register(Table.class, table -> table);
        }
    }

    private record Row(Component weight, Component percentage, Component name) {}

    // Coordinates are relative to the tooltip origin. The renderer supplies the actual font.
    private record Columns(int weightRight, int percentRight, int nameLeft, int width) {}

    private record Table(List<Row> rows) implements TooltipComponent, ClientTooltipComponent {
        private static final int GAP = 10;
        private static final int ROW_HEIGHT = 10;

        private Columns measure(Font font) {
            int weight = 0, percentage = 0, name = 0;
            for (var row : rows) {
                weight = Math.max(weight, font.width(row.weight()));
                percentage = Math.max(percentage, font.width(row.percentage()));
                name = Math.max(name, font.width(row.name()));
            }
            int percentRight = percentage == 0 ? weight : weight + GAP + percentage;
            int nameLeft = percentRight + GAP;
            return new Columns(weight, percentRight, nameLeft, nameLeft + name);
        }

        @Override
        public int getWidth(Font font) {
            return measure(font).width();
        }

        @Override
        public int getHeight() {
            return rows.size() * ROW_HEIGHT;
        }

        @Override
        public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
            var columns = measure(font);
            for (var row : rows) {
                graphics.drawString(font, row.weight(),
                        x + columns.weightRight() - font.width(row.weight()), y, 0xFFFFFFFF, true);
                if (columns.percentRight() != columns.weightRight()) {
                    graphics.drawString(font, row.percentage(),
                            x + columns.percentRight() - font.width(row.percentage()), y, 0xFFFFFFFF, true);
                }
                graphics.drawString(font, row.name(), x + columns.nameLeft(), y, 0xFFFFFFFF, true);
                y += ROW_HEIGHT;
            }
        }
    }

    private static String percent(long mg, long flourMg) {
        var pct = BigDecimal.valueOf(mg).movePointRight(2)
                .divide(BigDecimal.valueOf(flourMg), 3, RoundingMode.HALF_UP);
        return pct.signum() == 0 ? "<0.001%" : pct.stripTrailingZeros().toPlainString() + "%";
    }

    private record Key(IngredientCategory category, String id, boolean flourVariant) {
        static Key of(IngredientInfo info) {
            if (info.category() == IngredientCategory.FLOUR && info.flourType() != null) {
                String raw = info.flourType().id();
                return new Key(info.category(), raw.contains(":") ? raw : Boulanger.MOD_ID + ":" + raw, true);
            }
            return new Key(info.category(), info.itemId(), false);
        }

        Component name() {
            if (id.equals("minecraft:water_bucket")) return Component.translatable("block.minecraft.water");
            var location = ResourceLocation.tryParse(id);
            if (location != null) {
                if (flourVariant) {
                    return Component.translatableWithFallback(
                            "item." + location.getNamespace() + ".flour." + location.getPath(),
                            IngredientTooltipHelper.prettyId(id));
                }
                var item = BuiltInRegistries.ITEM.getOptional(location);
                if (item.isPresent()) return new ItemStack(item.get()).getHoverName();
            }
            return Component.literal(IngredientTooltipHelper.prettyId(id));
        }
    }
}
