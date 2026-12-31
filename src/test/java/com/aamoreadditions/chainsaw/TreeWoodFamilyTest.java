package com.aamoreadditions.chainsaw;

import org.junit.jupiter.api.Test;
import java.util.Set;
import static com.aamoreadditions.chainsaw.TreeDetector.*;
import static com.aamoreadditions.chainsaw.TreeWoodFamily.*;
import static org.junit.jupiter.api.Assertions.*;

class TreeWoodFamilyTest {
    static Wood wood(String id,String... tags){return new Wood(id,Set.of(tags));}
    @Test void vanillaMixedLogAndWood(){
        var log=wood("minecraft:oak_log","minecraft:oak_logs","minecraft:logs");
        var bark=wood("minecraft:oak_wood","minecraft:oak_logs","minecraft:logs");
        var birch=wood("minecraft:birch_log","minecraft:birch_logs","minecraft:logs");
        assertTrue(matches(log,bark));assertTrue(matches(bark,log));assertFalse(matches(log,birch));
        var root=new Point(0,0,0);
        var result=TreeDetector.detect(root,p->{
            if(p.equals(new Point(0,-1,0)))return Cell.ROOT_SUPPORT;
            if(p.x()==0&&p.z()==0&&p.y()>=0&&p.y()<5)
                return matches(bark,p.y()%2==0?bark:log)?Cell.TRUNK:Cell.OTHER;
            if(p.x()==1&&p.z()==0&&p.y()==3)
                return matches(bark,birch)?Cell.TRUNK:Cell.OTHER;
            if((Math.abs(p.x())+Math.abs(p.z())==1&&p.y()==4)||p.equals(new Point(0,5,0)))return Cell.NATURAL_LEAF;
            return Cell.OTHER;
        });
        assertEquals(5,result.size());assertFalse(result.contains(new Point(1,3,0)));
    }
    @Test void moddedVariantsCanBeMatchedByNamesOrSpecificTags(){
        var log=wood("example:maple_log","minecraft:logs","example:maple_logs");
        assertTrue(matches(log,wood("example:maple_wood","minecraft:logs")));
        assertTrue(matches(log,wood("example:bark_block","minecraft:logs","example:maple_logs")));
        assertFalse(matches(log,wood("example:willow_wood","minecraft:logs","example:willow_logs")));
        assertFalse(matches(log,wood("another:maple_wood","minecraft:logs")));
    }
    @Test void genericTagsDoNotMergeDifferentSpecies(){
        var a=wood("example:maple_log","minecraft:logs","minecraft:logs_that_burn","example:overworld_logs");
        var b=wood("example:willow_log","minecraft:logs","minecraft:logs_that_burn","example:overworld_logs");
        assertFalse(matches(a,b));assertTrue(matches(a,a));
    }
}
