package com.aamoreadditions.chainsaw;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/** A read-only, bounded heuristic. Minecraft does not store tree ownership.
 * Accept one natural-looking rooted component, not an arbitrary log vein. */
public final class TreeDetector {
    public static final int MAX_LOGS=256, MAX_RADIUS=16, MAX_VERTICAL=64;
    public enum Cell { TRUNK, NATURAL_LEAF, ROOT_SUPPORT, OTHER, UNLOADED }
    public record Point(int x,int y,int z) {
        public Point offset(int dx,int dy,int dz){return new Point(x+dx,y+dy,z+dz);}
    }
    private static final int[][] FACES={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
    private TreeDetector(){}

    /** Empty means ambiguous/unsupported, so caller must only break the original log.
     * A nonempty result includes the original block and lists branches top-first. */
    public static List<Point> detect(Point origin,Function<Point,Cell> read){
        if(read.apply(origin)!=Cell.TRUNK)return List.of();
        var logs=new HashSet<Point>();
        var queue=new ArrayDeque<Point>();logs.add(origin);queue.add(origin);
        while(!queue.isEmpty()){
            Point p=queue.removeFirst();
            for(int dx=-1;dx<=1;dx++)for(int dy=-1;dy<=1;dy++)for(int dz=-1;dz<=1;dz++){
                if(dx==0&&dy==0&&dz==0)continue;
                Point q=p.offset(dx,dy,dz);
                if(logs.contains(q))continue;
                Cell c=read.apply(q);
                if(c==Cell.UNLOADED)return List.of(); // never load a neighbouring chunk
                if(c!=Cell.TRUNK)continue;
                if(Math.abs(q.x-origin.x)>MAX_RADIUS||Math.abs(q.z-origin.z)>MAX_RADIUS
                        ||Math.abs(q.y-origin.y)>MAX_VERTICAL||logs.size()>=MAX_LOGS)return List.of();
                logs.add(q);queue.add(q);
            }
        }
        if(logs.size()<3)return List.of();
        int bottom=logs.stream().mapToInt(Point::y).min().orElseThrow();
        int top=logs.stream().mapToInt(Point::y).max().orElseThrow();
        if(top-bottom<2)return List.of();
        var roots=new ArrayList<Point>();
        Set<Point> canopy=new HashSet<>();
        boolean upperCanopy=false;
        for(Point p:logs){
            if(read.apply(p.offset(0,-1,0))==Cell.ROOT_SUPPORT)roots.add(p);
            if(p.y<bottom+2)continue;
            for(int[] face:FACES){
                Point q=p.offset(face[0],face[1],face[2]);
                if(read.apply(q)==Cell.NATURAL_LEAF){
                    canopy.add(q);
                    if(p.y>=top-1)upperCanopy=true;
                }
            }
        }
        // One trunk, or a complete 2x2 trunk as used by dark oak and giant trees.
        // Multiple other soil-rooted trunks are ambiguous (e.g. touching trees).
        if(!singleRoot(roots,bottom)||canopy.size()<3||!upperCanopy)return List.of();
        var result=new ArrayList<>(logs);
        result.sort(Comparator.comparingInt(Point::y).reversed()
                .thenComparingInt(Point::x).thenComparingInt(Point::z));
        return List.copyOf(result);
    }
    private static boolean singleRoot(List<Point> roots,int bottom){
        if(roots.size()==1)return roots.getFirst().y==bottom;
        if(roots.size()!=4)return false;
        int minX=roots.stream().mapToInt(Point::x).min().orElseThrow();
        int minZ=roots.stream().mapToInt(Point::z).min().orElseThrow();
        for(Point p:roots)if(p.y!=bottom||p.x-minX>1||p.z-minZ>1)return false;
        return true;
    }
}
