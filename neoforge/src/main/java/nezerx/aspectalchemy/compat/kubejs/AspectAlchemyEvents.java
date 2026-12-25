package nezerx.aspectalchemy.compat.kubejs;

import dev.latvian.mods.kubejs.event.EventGroup;
import dev.latvian.mods.kubejs.event.EventHandler;

public interface AspectAlchemyEvents {
    EventGroup GROUP = EventGroup.of("AspectAlchemyEvents");
    EventHandler ASPECTS = GROUP.server("aspects", () -> AspectAlchemyAspectsEvent.class);
}
