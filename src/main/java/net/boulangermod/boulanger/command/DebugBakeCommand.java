package net.boulangermod.boulanger.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.boulangermod.boulanger.recipe.DoughProcessInput;
import net.boulangermod.boulanger.recipe.DoughProcessRecipe;
import net.boulangermod.boulanger.recipe.StepType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;

public final class DebugBakeCommand {
    private DebugBakeCommand() {}

    public static void register(RegisterCommandsEvent event) {
        var process = Commands.literal("process").requires(source -> source.hasPermission(2))
                .then(Commands.literal("status").executes(ctx -> run(ctx.getSource(), null, 0)));
        for (StepType action : List.of(StepType.PROOF, StepType.PAN, StepType.FINAL_PROOF, StepType.BAKE)) {
            var operation = Commands.literal(action.id()).executes(ctx -> run(ctx.getSource(), action, 0));
            if (action != StepType.PAN) {
                operation.then(Commands.argument("ticks", IntegerArgumentType.integer(1))
                        .executes(ctx -> run(ctx.getSource(), action, IntegerArgumentType.getInteger(ctx, "ticks"))));
            }
            process.then(operation);
        }
        event.getDispatcher().register(Commands.literal("boulanger").then(process)
                .then(Commands.literal("debug_bake").requires(source -> source.hasPermission(2))
                        .executes(ctx -> run(ctx.getSource(), StepType.BAKE, 0))));
    }

    private static int run(CommandSourceStack source, StepType action, int ticks) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var dough = player.getMainHandItem();
        var lookup = DoughProcessInput.of(dough, ItemStack.EMPTY);
        var recipe = DoughProcessRecipe.resolve(source.getLevel(), lookup);
        var step = recipe == null ? null : recipe.currentStep(lookup).orElse(null);
        if (step == null) {
            source.sendFailure(Component.literal("Hold freshly mixed dough with a valid loaf process."));
            return 0;
        }
        var state = dough.get(ModDataComponentTypes.PROOFING_STATE.get());
        int remaining = step.durationTicks() - state.ticksInStep();
        if (action == null || action != step.type()) {
            String detail = step.type() == StepType.PAN ? "Hold an empty loaf pan in your offhand."
                    : remaining + " ticks left" + (step.temperatureC() > 0 ? " at " + step.temperatureC() + " °C" : "");
            var message = Component.literal("Next: /boulanger process " + step.type().id() + " — " + detail);
            if (action != null) {
                source.sendFailure(message);
                return 0;
            }
            source.sendSuccess(() -> message, false);
            return 1;
        }

        var input = new DoughProcessInput(dough, action == StepType.PAN ? player.getOffhandItem() : ItemStack.EMPTY,
                action, ticks == 0 ? remaining : ticks);
        var result = DoughProcessRecipe.plan(source.getLevel(), input).orElse(null);
        if (result == null) {
            source.sendFailure(Component.literal("Use one unmodified Boulanger loaf pan in your offhand."));
            return 0;
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, result.product());
        if (action == StepType.PAN) player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        if (!result.panAfter().isEmpty()) {
            if (player.getOffhandItem().isEmpty()) {
                player.setItemInHand(InteractionHand.OFF_HAND, result.panAfter());
            } else {
                player.getInventory().placeItemBackInInventory(result.panAfter());
            }
            source.sendSuccess(() -> Component.literal("Baked ").append(result.product().getHoverName()), false);
            return 1;
        }
        return run(source, null, 0);
    }
}
