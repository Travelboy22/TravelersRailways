package dev.travelboy.travelersrailways.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.travelboy.travelersrailways.curve.CurveGeometry;
import dev.travelboy.travelersrailways.curve.Curves;
import dev.travelboy.travelersrailways.curve.EndDir;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.Arrays;
import java.util.Locale;

/**
 * {@code /travelersrailways curve <from> <dir> <to> <dir> [rail type]} builds a curve piece without the placement tool
 * (for operators, scripts and testing). Directions: n, ne, e, se, s, sw, w, nw; the second one is the way the piece
 * leaves the second block (pointing back towards the first).
 */
public final class RailCommands {
    private RailCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var dirs = Arrays.stream(EndDir.values()).map(d -> d.name().toLowerCase(Locale.ROOT)).toList();
        dispatcher.register(Commands.literal("travelersrailways").requires(s -> s.hasPermission(2))
            .then(Commands.literal("curve")
                .then(Commands.argument("from", BlockPosArgument.blockPos())
                    .then(Commands.argument("fromDir", StringArgumentType.word())
                        .suggests((c, b) -> { dirs.forEach(b::suggest); return b.buildFuture(); })
                        .then(Commands.argument("to", BlockPosArgument.blockPos())
                            .then(Commands.argument("toDir", StringArgumentType.word())
                                .suggests((c, b) -> { dirs.forEach(b::suggest); return b.buildFuture(); })
                                .executes(c -> curve(c, dev.travelboy.travelersrailways.api.RailTypes.RAIL))
                                .then(Commands.argument("type", net.minecraft.commands.arguments.ResourceLocationArgument.id())
                                    .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggestResource(
                                        dev.travelboy.travelersrailways.api.RailTypes.all().stream().filter(t -> t.curves).map(t -> t.id), b))
                                    .executes(c -> {
                                        var id = net.minecraft.commands.arguments.ResourceLocationArgument.getId(c, "type");
                                        var type = dev.travelboy.travelersrailways.api.RailTypes.get(id);
                                        if (type == null) {
                                            c.getSource().sendFailure(Component.translatable("travelersrailways.curve.unknown_type", id.toString()));
                                            return 0;
                                        }
                                        return curve(c, type);
                                    }))))))));
    }

    private static int curve(CommandContext<CommandSourceStack> c, dev.travelboy.travelersrailways.api.RailType type) throws CommandSyntaxException {
        BlockPos a = BlockPosArgument.getLoadedBlockPos(c, "from");
        BlockPos b = BlockPosArgument.getLoadedBlockPos(c, "to");
        EndDir da = EndDir.byName(StringArgumentType.getString(c, "fromDir"));
        EndDir db = EndDir.byName(StringArgumentType.getString(c, "toDir"));
        if (da == null || db == null) {
            c.getSource().sendFailure(Component.translatable("travelersrailways.curve.bad_dir"));
            return 0;
        }
        var level = c.getSource().getLevel();
        Component why = Curves.check(level, a, da, b, db, type);
        if (why != null) {
            c.getSource().sendFailure(why);
            return 0;
        }
        CurveGeometry g = Curves.create(level, a, da, b, db, type);
        if (g == null) {
            c.getSource().sendFailure(Component.translatable("travelersrailways.curve.failed"));
            return 0;
        }
        c.getSource().sendSuccess(() -> Component.translatable("travelersrailways.curve.built",
            String.format(Locale.ROOT, "%.1f", g.length), Curves.cost(g, type)), true);
        return 1;
    }
}
