package com.aamoreadditions.client.chainsaw;

import com.aamoreadditions.client.drill.Drill3DGeometry;
import com.aamoreadditions.client.drill.Drill3DGeometry.Cube;
import com.aamoreadditions.client.drill.Drill3DGeometry.Tile;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

/** Minecraft model units. -Z points toward the bar tip, +Y is up. */
public final class ChainsawGeometry {
    public record Part(Cube cube, float rx, float rz, float px, float py, float pz) {
        static Part fixed(Cube c) { return new Part(c,0,0,0,0,0); }
    }
    public record Link(float y,float z,float angle) {}
    public static final float HATCH_Y_SHIFT=.9f;
    public static final float HATCH_PIVOT_Y=Drill3DGeometry.HATCH_PIVOT_Y+HATCH_Y_SHIFT;
    // Centre of the long diagonal rubber grip. The lower part bends vertically to the chassis base.
    public static final float REAR_X=8f, REAR_Y=11.55f, REAR_Z=19.45f;
    public static final float REAR_GRIP_ANGLE=-45f;
    public static final float RING_Z=10.0f;
    public static final float RING_BAND_WIDTH=1.30f;
    // Keep the two perimeter edges of the inner face metallic (1–2 texels).
    public static final float RING_INNER_EDGE=.06f;
    private static final double RING_STEP=.13,RING_U0=.26,RING_V0=4.71;
    private static final int RING_NU=39,RING_NV=55;
    /** A single coloured inner-wall surface, not a second overlapping cube. */
    public record InnerFace(float x0,float y0,float x1,float y1,float z0,float z1,int nx,int ny){}
    public static final List<InnerFace> INNER_RING_FACES;
    public static final float CHAIN_RADIUS=2.45f, CHAIN_FRONT=-6.4f, CHAIN_REAR=6.5f;
    public static final float STRAIGHT=CHAIN_REAR-CHAIN_FRONT;
    public static final float TRACK_LENGTH=(float)(STRAIGHT*2+2*Math.PI*CHAIN_RADIUS);
    public static final int LINK_COUNT=35;
    public static final Cube LINK=Cube.of(6.93,-.42,-.56,9.07,.20,.56,Tile.DARK);
    public static final Cube TOOTH=Cube.of(6.75,.20,-.42,9.25,.78,.30,Tile.DIAMOND);
    public static final List<Part> BODY, TINT, ENERGY, BAR, HATCH, CORE, CORE_BLUE, REAR_HANDLE, SIDE_HANDLE;
    static {
        var b=new ArrayList<Part>();var tint=new ArrayList<Part>();var energy=new ArrayList<Part>();var bar=new ArrayList<Part>();
        // Heavier AA-style rectangular housing, hollow top pocket and chamfered rear corner.
        add(b,4.75,3.9,7.5,11.25,12.15,9,Tile.FRAME);
        add(b,5,4.15,9,11,5.20,14,Tile.STEEL);
        add(b,5,5.2,9,6,11.9,14,Tile.STEEL);
        add(b,10,5.2,9,11,11.9,14,Tile.STEEL);
        add(b,5,5.2,9,11,6.1,14,Tile.STEEL);
        // Longer rear body. Keep the front 4x5 upgrade pocket exactly as on the drill.
        // Chamfer: z=15.0 / y=11.9 to z=19.8 / y=7.1 (45 degrees).
        add(b,4.75,3.9,14,11.25,11.95,15.0,Tile.FRAME);
        add(b,4.75,3.9,15.0,11.25,7.1,19.8,Tile.FRAME);
        // Fill beneath a clean continuous bevel rather than a short stepped corner.
        // 0.20-unit steps remain beneath the bevel surface.
        for(int i=0;i<24;i++){
            double z0=15+.2*i,z1=z0+.2,y1=11.9-.2*(i+1);
            if(y1>7.1001) add(b,4.75,7.1,z0,11.25,y1,z1,Tile.FRAME);
        }
        b.add(new Part(Cube.of(4.75,-.16,-3.3941,11.25,.16,3.3941,Tile.DARK),
                45,0,0,9.5f,17.4f));
        // Rear service panel under the chamfer.
        add(b,4.70,4.7,14.3,4.76,6.75,19.2,Tile.FRAME);
        add(b,11.24,4.7,14.3,11.30,6.75,19.2,Tile.FRAME);
        for(double x:new double[]{4.69,11.3})for(double z:new double[]{14.6,18.7})
            add(b,x,5.0,z,x+.07,5.31,z+.31,Tile.STEEL_L);
        add(b,5.2,4.45,19.8,10.8,6.8,19.9,Tile.DARK);
        for(int i=0;i<3;i++)add(b,5.7+i*1.8,5.1,19.9,6.8+i*1.8,5.55,19.97,Tile.BLACK);
        add(b,5.8,11.9,9,6,12.02,14,Tile.FRAME);
        add(b,10,11.9,9,10.2,12.02,14,Tile.FRAME);
        for(double z:new double[]{9.4,13.5}) {
            add(b,5.25,11.90,z,5.60,12.02,z+.35,Tile.STEEL_L);
            add(b,10.4,11.90,z,10.75,12.02,z+.35,Tile.STEEL_L);
        }
        add(b,6.2,11.9,14,7.1,12.65,14.3,Tile.FRAME);
        add(b,8.9,11.9,14,9.8,12.65,14.3,Tile.FRAME);
        add(b,4.85,4.7,9,5.0,11.2,14,Tile.FRAME);
        add(b,4.80,5.0,9.45,4.87,5.16,13.5,Tile.BLACK);
        add(b,4.80,10.82,9.45,4.87,10.98,13.5,Tile.BLACK);
        for(double y:new double[]{5.35,10.45}) for(double z:new double[]{9.65,13.0}) add(b,4.77,y,z,4.88,y+.32,z+.32,Tile.STEEL_L);
        add(tint,11.0,5.05,9.4,11.16,10.99,13.6,Tile.SHELL);
        add(tint,11.0,10.99,9.4,11.1,11.15,13.6,Tile.SHELL_PANEL);
        add(tint,11.0,4.89,9.4,11.1,5.05,13.6,Tile.SHELL_PANEL);
        for(int i=0;i<3;i++) add(b,11.16,9.4,12.1+i*.5,11.24,10.0,12.39+i*.5,Tile.BLACK);
        add(b,11.16,6.1,9.8,11.2,7.3,11.9,Tile.BLACK);
        add(energy,11.2,6.35,10.0,11.28,7.05,11.7,Tile.ENERGY);
        // Bent D-grip: angled upper grip runs parallel to the long chamfer;
        // its lower leg turns vertical, then returns to the body at its bottom.
        double[][] rear={{15.28,11.62},{17.31,13.65},{17.85,13.15},{21.05,9.95},{21.85,9.15},{21.85,4.45},{19.20,4.45}};
        REAR_HANDLE=steppedHandle(rear, .56, .224,14.72,3.89,35,49,true,2);
        b.addAll(REAR_HANDLE);
        // Inner small gold control on the chamfered grip.
        b.add(new Part(Cube.of(7.25,-.38,-.35,8.75,.38,.35,Tile.LATCH),45,0,0,12.75f,17.70f));
        // Octagonal closed side loop, oriented in the X/Y plane.
        // Offset the band center line toward the hole; the outer silhouette
        // stays at the same size while the opening becomes smaller.
        double[][] ring={{4.64,10.46},{3.67,11.14},{1.66,11.14},{.91,10.39},{.91,6.11},{1.66,5.36},{3.67,5.36},{4.64,6.14},{4.64,10.46}};
        SIDE_HANDLE=steppedHandle(ring,RING_BAND_WIDTH/2,RING_STEP,RING_U0,RING_V0,RING_NU,RING_NV,false,3);
        // Original metal and rubber on the complete grip. Only the surfaces
        // facing the enclosed inner opening get a coloured lining.
        b.addAll(SIDE_HANDLE);
        INNER_RING_FACES=innerRingFaces(SIDE_HANDLE);
        // Blade collar, silver bar with stepped nose; chain rides independently around rim.
        add(b,5.15,4.9,6.0,10.85,11.1,7.5,Tile.STEEL);
        add(b,6.35,5.0,5.4,9.65,11.0,6.1,Tile.DARK);
        add(bar,7.18,5.99,-6.45,8.82,10.01,5.55,Tile.BIT);
        add(bar,7.18,6.18,-7.35,8.82,9.82,-6.45,Tile.BIT);
        add(bar,7.18,6.65,-8.02,8.82,9.35,-7.35,Tile.BIT);
        add(bar,7.18,7.2,-8.42,8.82,8.8,-8.02,Tile.BIT);
        for(double x:new double[]{7.07,8.82}) {
            add(bar,x,7.2,-5.55,x+.11,8.8,4.6,Tile.BIT_D);
            add(bar,x,7.78,-5.0,x+.12,8.22,4.1,Tile.STEEL_L);
        }
        BODY=List.copyOf(b);TINT=List.copyOf(tint);ENERGY=List.copyOf(energy);BAR=List.copyOf(bar);
        HATCH=shift(Drill3DGeometry.UPGRADE_HATCH);
        CORE=shift(Drill3DGeometry.UPGRADE_CORE_BODY);
        CORE_BLUE=shift(Drill3DGeometry.UPGRADE_CORE_GLOW);
    }
    private static List<Part> shift(List<Cube> src) {
        return src.stream().map(c->Part.fixed(Cube.of(c.x0(),c.y0()+HATCH_Y_SHIFT,c.z0(),c.x1(),c.y1()+HATCH_Y_SHIFT,c.z1(),c.tile()))).toList();
    }
    private static void add(List<Part> out,double x0,double y0,double z0,double x1,double y1,double z1,Tile t) {
        out.add(Part.fixed(Cube.of(x0,y0,z0,x1,y1,z1,t)));
    }
    private record Run(int start,int end,Tile material) {}
    /** Rasterize the continuous grip outline into a shared planar grid, then
     * merge rectangles with identical material. All blocks meet face-to-face;
     * no rotated boxes overlap at the corners. Only the grip's plane is stepped. */
    private static List<Part> steppedHandle(double[][] path,double half,double step,
            double u0,double v0,int nu,int nv,boolean rear,int rubberSegment) {
        var out=new ArrayList<Part>();
        Map<Run,Integer> open=new LinkedHashMap<>();
        for(int j=0;j<=nv;j++){
            Map<Run,Integer> next=new LinkedHashMap<>();
            if(j<nv){
                int start=0;Tile previous=null;
                for(int i=0;i<=nu;i++){
                    Tile tile=null;
                    if(i<nu){
                        double u=u0+(i+.5)*step,v=v0+(j+.5)*step;
                        double closest=Double.POSITIVE_INFINITY;int which=-1;
                        for(int k=0;k<path.length-1;k++){
                            double[] a=path[k],b=path[k+1];
                            double du=b[0]-a[0],dv=b[1]-a[1];
                            double t=Math.max(0,Math.min(1,((u-a[0])*du+(v-a[1])*dv)/(du*du+dv*dv)));
                            double d=Math.hypot(u-a[0]-du*t,v-a[1]-dv*t);
                            if(d<closest){closest=d;which=k;}
                        }
                        if(closest<=half+1e-7){
                            tile=which==rubberSegment?Tile.RUBBER:Tile.STEEL;
                            if(tile==Tile.RUBBER){
                                // Integral grip bands, not extra intersecting rotated blocks.
                                if(rear){
                                    for(int k=0;k<5;k++) if(Math.abs((u-v)-(18.10-12.90+1.34*k))<.17)tile=Tile.BLACK;
                                }else{
                                    for(double y:new double[]{6.45,7.3,8.15,9.0,9.85}) if(Math.abs(v-y-.065)<.07)tile=Tile.BLACK;
                                }
                            }
                        }
                    }
                    if(tile!=previous){
                        if(previous!=null){
                            Run run=new Run(start,i,previous);
                            next.put(run,open.getOrDefault(run,j));
                        }
                        previous=tile;start=i;
                    }
                }
            }
            for(var entry:open.entrySet()){
                Run r=entry.getKey();if(next.containsKey(r))continue;
                double a=u0+r.start*step,b=u0+r.end*step,c=v0+entry.getValue()*step,d=v0+j*step;
                if(rear)add(out,6.45,c,a,9.55,d,b,r.material);
                else add(out,a,c,RING_Z-.39,b,d,RING_Z+.39,r.material);
            }
            open=next;
        }
        return List.copyOf(out);
    }
    private record InnerEdge(int nx,int ny,int line){}
    private static List<InnerFace> innerRingFaces(List<Part> parts){
        boolean[][] solid=new boolean[RING_NU][RING_NV],outside=new boolean[RING_NU][RING_NV];
        for(int i=0;i<RING_NU;i++)for(int j=0;j<RING_NV;j++){
            double x=RING_U0+(i+.5)*RING_STEP,y=RING_V0+(j+.5)*RING_STEP;
            for(var part:parts){
                var c=part.cube();
                if(c.x0()<=x&&x<c.x1()&&c.y0()<=y&&y<c.y1()){solid[i][j]=true;break;}
            }
        }
        int[][] dirs={{-1,0},{1,0},{0,-1},{0,1}};
        var queue=new java.util.ArrayDeque<int[]>();
        // Reach any exterior void from the boundary of the raster.
        for(int i=0;i<RING_NU;i++)for(int j=0;j<RING_NV;j++)
            if((i==0||j==0||i==RING_NU-1||j==RING_NV-1)&&!solid[i][j]){
                outside[i][j]=true;queue.add(new int[]{i,j});
            }
        while(!queue.isEmpty()){
            var p=queue.remove();
            for(var d:dirs){
                int x=p[0]+d[0],y=p[1]+d[1];
                if(x>=0&&x<RING_NU&&y>=0&&y<RING_NV&&!solid[x][y]&&!outside[x][y]){
                    outside[x][y]=true;queue.add(new int[]{x,y});
                }
            }
        }
        Map<InnerEdge,java.util.BitSet> runs=new LinkedHashMap<>();
        for(int i=0;i<RING_NU;i++)for(int j=0;j<RING_NV;j++)if(solid[i][j]){
            for(var d:dirs){
                int x=i+d[0],y=j+d[1];
                if(x<0||x>=RING_NU||y<0||y>=RING_NV||solid[x][y]||outside[x][y])continue;
                boolean vertical=d[0]!=0;
                var edge=new InnerEdge(d[0],d[1],vertical?i+(d[0]>0?1:0):j+(d[1]>0?1:0));
                runs.computeIfAbsent(edge,k->new java.util.BitSet()).set(vertical?j:i);
            }
        }
        var faces=new ArrayList<InnerFace>();
        // A very small offset eliminates z-fighting without moving the grip
        // silhouette. Face normals and winding face into the ring opening.
        final double epsilon=.002;
        float z0=RING_Z-.39f+RING_INNER_EDGE,z1=RING_Z+.39f-RING_INNER_EDGE;
        for(var entry:runs.entrySet()){
            var e=entry.getKey();var bits=entry.getValue();
            for(int start=bits.nextSetBit(0);start>=0;){
                int end=bits.nextClearBit(start);
                double x0,y0,x1,y1;
                if(e.nx()!=0){
                    x0=x1=RING_U0+e.line()*RING_STEP+e.nx()*epsilon;
                    y0=RING_V0+(e.nx()>0?start:end)*RING_STEP;
                    y1=RING_V0+(e.nx()>0?end:start)*RING_STEP;
                }else{
                    y0=y1=RING_V0+e.line()*RING_STEP+e.ny()*epsilon;
                    x0=RING_U0+(e.ny()<0?start:end)*RING_STEP;
                    x1=RING_U0+(e.ny()<0?end:start)*RING_STEP;
                }
                faces.add(new InnerFace((float)x0,(float)y0,(float)x1,(float)y1,z0,z1,e.nx(),e.ny()));
                start=bits.nextSetBit(end);
            }
        }
        return List.copyOf(faces);
    }
    /** Arc-length parameterization for visibly moving individual teeth, not a scrolling flat texture. */
    public static Link link(float distance) {
        double r=CHAIN_RADIUS, a=Math.PI*r;
        double d=((distance%TRACK_LENGTH)+TRACK_LENGTH)%TRACK_LENGTH;
        if(d<STRAIGHT)return new Link(8+CHAIN_RADIUS,CHAIN_REAR-(float)d,0);
        d-=STRAIGHT;
        if(d<a){double t=d/r;return new Link((float)(8+r*Math.cos(t)),(float)(CHAIN_FRONT-r*Math.sin(t)),(float)-Math.toDegrees(t));}
        d-=a;
        if(d<STRAIGHT)return new Link(8-CHAIN_RADIUS,CHAIN_FRONT+(float)d,-180);
        d-=STRAIGHT;
        double t=d/r;
        return new Link((float)(8-r*Math.cos(t)),(float)(CHAIN_REAR+r*Math.sin(t)),(float)(-180-Math.toDegrees(t)));
    }
    private ChainsawGeometry(){}
}
