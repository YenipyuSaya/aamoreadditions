package com.aamoreadditions.crusher;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Regression for the 1.4.4 server-start crash: output tag lists contain null for fixed-item outputs. */
class CrusherOutputTagsNullRegressionTest {

    @Test
    void outputTagCopyKeepsNullEntriesForFixedOutputs() {
        List<String> tags = new ArrayList<>(Arrays.asList(null, "c:dusts/iron", null, null));
        List<String> copy = assertDoesNotThrow(() -> CrusherOutputLogic.copyOutputTags(tags));
        assertEquals(4, copy.size());
        assertNull(copy.get(0));
        assertEquals("c:dusts/iron", copy.get(1));
        assertNull(copy.get(2));
        assertNull(copy.get(3));

        // Independent snapshot: later changes to the source list don't leak in.
        tags.set(0, "c:gems/ruby");
        assertNull(copy.get(0));
        assertThrows(UnsupportedOperationException.class, () -> copy.set(1, "x"));

        // All-null list (e.g. Create stone recipes, whose outputs are all fixed items).
        List<String> allFixed = CrusherOutputLogic.copyOutputTags(Arrays.asList(null, null));
        assertEquals(2, allFixed.size());
        assertTrue(allFixed.stream().allMatch(java.util.Objects::isNull));

        assertTrue(CrusherOutputLogic.copyOutputTags(null).isEmpty());
    }

    @Test
    void dynamicRecipeBuilderDoesNotUseNullRejectingCopiesForOutputTags() throws Exception {
        String src = Files.readString(Path.of("src/main/java/com/aamoreadditions/crusher/CrusherDynamicRecipes.java"));
        assertFalse(src.contains("List.copyOf(outputTags)"));
        assertFalse(src.contains("List.of(outputTags"));
        assertTrue(src.contains("CrusherOutputLogic.copyOutputTags(outputTags)"));
    }
}
