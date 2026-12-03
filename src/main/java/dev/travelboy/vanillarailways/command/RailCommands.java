package dev.travelboy.vanillarailways.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.travelboy.vanillarailways.curve.CurveGeometry;
import dev.travelboy.vanillarailways.curve.Curves;
import dev.travelboy.vanillarailways.curve.EndDir;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.Arrays;
import java.util.Locale;

/**
 * {@code /vanillarailways curve <from> <dir> <to> <dir> [powered]} builds a curve piece without the placement tool
 * (for operators, scripts and testing). Directions: n, ne, e, se, s, sw, w, nw; the second one is the way the piece
 * leaves the second block (pointing back towards the first).
 */
public final class RailCommands {
    private RailCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var dirs = Arrays.stream(EndDir.values()).map(d -> d.name().toLowerCase(Locale.ROOT)).toList();
        dispatcher.register(Commands.literal("vanillarailways").requires(s -> s.hasPermission(2))
            .then(Commands.literal("curve")
                .then(Commands.argument("from", BlockPosArgument.blockPos())
                    .then(Commands.argument("fromDir", StringArgumentType.word())
                        .suggests((c, b) -> { dirs.forEach(b::suggest); return b.buildFuture(); })
                        .then(Commands.argument("to", BlockPosArgument.blockPos())
                            .then(Commands.argument("toDir", StringArgumentType.word())
                                .suggests((c, b) -> { dirs.forEach(b::suggest); return b.buildFuture(); })
                                .executes(c -> curve(c, false))
                                .then(Commands.argument("powered", BoolArgumentType.bool())
                                    .executes(c -> curve(c, BoolArgumentType.getBool(c, "powered"))))))))));
    }

    private static int curve(CommandContext<CommandSourceStack> c, boolean powered) throws CommandSyntaxException {
        BlockPos a = BlockPosArgument.getLoadedBlockPos(c, "from");
        BlockPos b = BlockPosArgument.getLoadedBlockPos(c, "to");
        EndDir da = EndDir.byName(StringArgumentType.getString(c, "fromDir"));
        EndDir db = EndDir.byName(StringArgumentType.getString(c, "toDir"));
        if (da == null || db == null) {
            c.getSource().sendFailure(Component.translatable("vanillarailways.curve.bad_dir"));
            return 0;
        }
        var level = c.getSource().getLevel();
        Component why = Curves.check(level, a, da, b, db);
        if (why != null) {
            c.getSource().sendFailure(why);
            return 0;
        }
        CurveGeometry g = Curves.create(level, a, da, b, db, powered);
        if (g == null) {
            c.getSource().sendFailure(Component.translatable("vanillarailways.curve.failed"));
            return 0;
        }
        c.getSource().sendSuccess(() -> Component.translatable("vanillarailways.curve.built",
            String.format(Locale.ROOT, "%.1f", g.length), Curves.cost(g)), true);
        return 1;
    }
}
