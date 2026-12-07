package dev.travelboy.travelersrailways.book;

import dev.travelboy.travelersrailways.api.RailType;
import dev.travelboy.travelersrailways.rail.RailTypeInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import vazkii.patchouli.api.IComponentProcessor;
import vazkii.patchouli.api.IVariable;
import vazkii.patchouli.api.IVariableProvider;

import java.util.List;

/**
 * Fills the handbook's rail list from the rail types in this game, so rails added by a modpack show up with their own
 * curve radius, climb and speed. Each page shows three types, starting at its "from" index.
 */
public class RailTypesProcessor implements IComponentProcessor {
    static final int PER_PAGE = 3;
    private int from;

    @Override
    public void setup(Level level, IVariableProvider variables) {
        from = variables.has("from") ? variables.get("from", level.registryAccess()).asNumber().intValue() : 0;
    }

    @Override
    public IVariable process(Level level, String key) {
        if (!key.equals("text")) return null;
        List<RailType> types = RailTypeInfo.known();
        if (from >= types.size()) {
            return IVariable.wrap(Component.translatable(from - PER_PAGE < types.size()
                ? "travelersrailways.railinfo.book_end" : "travelersrailways.railinfo.book_more").getString());
        }
        StringBuilder sb = new StringBuilder();
        for (int i = from; i < Math.min(types.size(), from + PER_PAGE); i++) {
            if (i > from) sb.append("$(br2)");
            sb.append(RailTypeInfo.bookText(types.get(i)));
        }
        return IVariable.wrap(sb.toString());
    }
}
