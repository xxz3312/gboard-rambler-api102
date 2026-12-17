package dev.kaede.pixelboard;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35)
public class LongTranslationTest {
    @Test public void preservesTextAcrossChunks() {
        for (String sample : new String[]{"中文测试。🙂\nNext paragraph! ", "x", "😄🚀", "ä おはよう "}) {
            String original = sample.repeat(9000);
            StringBuilder out = new StringBuilder();
            for (var piece : GboardTranslateRuntime.splitIntoChunks(original,1400)) {
                assertTrue(GboardTranslateRuntime.estimateEncodedBytes(piece.text)<=1400);
                if (!piece.text.isEmpty()) assertFalse(Character.isLowSurrogate(piece.text.charAt(0)));
                out.append(piece.text).append(piece.trailingSeparator);
            }
            assertEquals(original,out.toString());
        }
    }
    @Test public void smallQueryRemainsNative() {
        assertFalse(GboardTranslateRuntime.needsChunking("短句"));
        assertTrue(GboardTranslateRuntime.needsChunking("翻译".repeat(1000)));
    }
}
