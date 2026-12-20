package net.boulangermod.boulanger.item;

import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.boulangermod.boulanger.content.flour.FlourType;
import net.boulangermod.boulanger.content.ingredient.IngredientTooltipHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class FlourItem extends Item {
    public FlourItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);

        FlourType type = stack.get(ModDataComponentTypes.FLOUR_TYPE.get());
        if (type == null) {
            tooltip.add(Component.literal("No flour data").withStyle(ChatFormatting.RED));
            return;
        }

        String idPath = pathOnly(type.id());
        String prettyName = IngredientTooltipHelper.prettyId(idPath);
        String label;
        if (prettyName.endsWith(" Flour")) {
            label = "Flour Type: ";
            prettyName = prettyName.substring(0, prettyName.length() - 6);
        } else {
            label = "Type: ";
        }

        tooltip.add(
                Component.literal(label + prettyName)
                        .withStyle(ChatFormatting.GRAY)
        );

        IngredientTooltipHelper.appendFlourProperties(tooltip, type);

        IngredientTooltipHelper.appendWeightTooltip(stack, tooltip, type.unitMg());
    }

    @Override
    public Component getName(ItemStack stack) {
        FlourType type = stack.get(ModDataComponentTypes.FLOUR_TYPE.get());
        if (type == null) return super.getName(stack);

        String idPath = pathOnly(type.id());
        return Component.translatable("item.boulanger.flour." + idPath);
    }

    private static String pathOnly(String maybeNamespaced) {
        ResourceLocation rl = ResourceLocation.tryParse(maybeNamespaced);
        return rl != null ? rl.getPath() : maybeNamespaced;
    }
}
