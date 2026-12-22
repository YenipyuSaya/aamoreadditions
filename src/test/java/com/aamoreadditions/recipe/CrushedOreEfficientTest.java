package com.aamoreadditions.recipe;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

class CrushedOreEfficientTest {

    @Test
    void efficientKindTreatsCrushedRawMaterialsAsRawOre() {
        assertEquals(EfficientKind.RAW_ORE, EfficientKind.ofTags(List.of("create:crushed_raw_materials")));
        assertEquals(1, EfficientKind.ofTags(List.of("create:crushed_raw_materials")).timeFactor);
        // Higher-priority tags still win if ever combined
        assertEquals(EfficientKind.DUST, EfficientKind.ofTags(List.of("create:crushed_raw_materials", "c:dusts/iron")));
    }

    @Test
    void extractMetalFromCrushedRawPath() {
        assertEquals("iron", CrushedOreEfficientRecipes.extractMetal("crushed_raw_iron"));
        assertEquals("zinc", CrushedOreEfficientRecipes.extractMetal("crushed_raw_zinc"));
        assertEquals("quicksilver", CrushedOreEfficientRecipes.extractMetal("crushed_raw_quicksilver"));
        assertNull(CrushedOreEfficientRecipes.extractMetal("crushed_raw_"));
        assertNull(CrushedOreEfficientRecipes.extractMetal("iron_ingot"));
        assertNull(CrushedOreEfficientRecipes.extractMetal(null));
    }

    @Test
    void efficientMatcherPicks3SlotOver2SlotForCrushedOre() {
        Predicate<String> isCrushedIron = "create:crushed_raw_iron"::equals;
        List<String> threeSlots = List.of("create:crushed_raw_iron", "create:crushed_raw_iron", "create:crushed_raw_iron");
        boolean[] occ3 = {true, true, true};

        int[] a2 = EfficientMatcher.assign(List.of(isCrushedIron, isCrushedIron), threeSlots, occ3);
        int[] a3 = EfficientMatcher.assign(List.of(isCrushedIron, isCrushedIron, isCrushedIron), threeSlots, occ3);
        assertNotNull(a2);
        assertNotNull(a3);

        var picked = EfficientMatcher.pick(List.of(
                new EfficientMatcher.Candidate<>("x2", "aama:crushed_iron_x2", EfficientKind.RAW_ORE.priority, a2),
                new EfficientMatcher.Candidate<>("x3", "aama:crushed_iron_x3", EfficientKind.RAW_ORE.priority, a3)
        ));
        assertNotNull(picked);
        assertEquals("x3", picked.recipe());
    }
}
