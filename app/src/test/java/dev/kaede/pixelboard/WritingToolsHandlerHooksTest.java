package dev.kaede.pixelboard;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class WritingToolsHandlerHooksTest {
    @Test public void onlyUnsetHandlerFallsBackWhenServerPolicyIsEnabled() {
        assertEquals(2, WritingToolsHandlerHooks.effectiveHandler(1, true));
        assertEquals(1, WritingToolsHandlerHooks.effectiveHandler(1, false));
        assertEquals(3, WritingToolsHandlerHooks.effectiveHandler(3, true));
        assertEquals(4, WritingToolsHandlerHooks.effectiveHandler(4, true));
    }
}
