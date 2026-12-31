package com.aamoreadditions.chainsaw;

import org.junit.jupiter.api.Test;
import java.util.HashMap;
import java.util.Map;
import static com.aamoreadditions.chainsaw.TreeDetector.*;
import static org.junit.jupiter.api.Assertions.*;

class TreeDetectorTest {
    private static final Point BASE=new Point(0,0,0);
    private static final class World {
        final Map<Point,Cell> blocks=new HashMap<>();
        World put(int x,int y,int z,Cell c){blocks.put(new Point(x,y,z),c);return this;}
        World trunk(int x,int z,int height){
            put(x,-1,z,Cell.ROOT_SUPPORT);
            for(int y=0;y<height;y++)put(x,y,z,Cell.TRUNK);
            return this;
        }
        World crown(int x,int y,int z){
            return put(x+1,y,z,Cell.NATURAL_LEAF).put(x-1,y,z,Cell.NATURAL_LEAF)
                    .put(x,y,z+1,Cell.NATURAL_LEAF).put(x,y,z-1,Cell.NATURAL_LEAF)
                    .put(x,y+1,z,Cell.NATURAL_LEAF);
        }
        java.util.List<Point> detect(Point p){return TreeDetector.detect(p,q->blocks.getOrDefault(q,Cell.OTHER));}
    }
    @Test void normalTreeFromRootOrMiddleAndTopFirst(){
        World w=new World().trunk(0,0,5).crown(0,4,0);
        var logs=w.detect(BASE);assertEquals(5,logs.size());
        assertEquals(new Point(0,4,0),logs.getFirst());
        assertEquals(logs,w.detect(new Point(0,2,0)));
    }
    @Test void branchesCanConnectDiagonally(){
        World w=new World().trunk(0,0,4).put(1,4,0,Cell.TRUNK)
                .put(2,5,0,Cell.TRUNK).crown(2,5,0);
        assertEquals(6,w.detect(BASE).size());
    }
    @Test void giantTwoByTwoTree(){
        World w=new World();
        for(int x=0;x<2;x++)for(int z=0;z<2;z++)w.trunk(x,z,12);
        w.crown(0,11,0);w.put(1,11,0,Cell.TRUNK).put(0,11,1,Cell.TRUNK);
        assertEquals(48,w.detect(BASE).size());
    }
    @Test void leafOnlyContactDoesNotMergeAdjacentTrees(){
        World w=new World().trunk(0,0,4).crown(0,3,0).trunk(3,0,4).crown(3,3,0);
        assertEquals(4,w.detect(BASE).size());
    }
    @Test void touchingBranchesWithSeparateRootsFailClosed(){
        World w=new World().trunk(0,0,5).trunk(4,0,5);
        for(int x=1;x<4;x++)w.put(x,4,0,Cell.TRUNK);
        w.crown(0,4,0).put(1,4,0,Cell.TRUNK);
        assertTrue(w.detect(BASE).isEmpty());
    }
    @Test void adjacentIndependentRootColumnsFailClosed(){
        World w=new World().trunk(0,0,5).trunk(1,0,5).crown(0,4,0).put(1,4,0,Cell.TRUNK);
        assertTrue(w.detect(BASE).isEmpty());
    }
    @Test void noNaturalCanopyOrNoGroundMeansSingleBlock(){
        World w=new World().trunk(0,0,5);assertTrue(w.detect(BASE).isEmpty());
        w.crown(0,4,0).put(0,-1,0,Cell.OTHER);
        assertTrue(w.detect(BASE).isEmpty());
    }
    @Test void oversizedOrUnloadedComponentFailsClosed(){
        World w=new World().trunk(0,0,5).crown(0,4,0);
        w.put(-1,0,0,Cell.UNLOADED);assertTrue(w.detect(BASE).isEmpty());
        w.put(-1,0,0,Cell.OTHER);
        for(int x=1;x<=MAX_RADIUS+1;x++)w.put(x,3,0,Cell.TRUNK);
        assertTrue(w.detect(BASE).isEmpty());
    }
}
