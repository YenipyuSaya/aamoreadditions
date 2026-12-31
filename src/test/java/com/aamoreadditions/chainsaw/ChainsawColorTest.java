package com.aamoreadditions.chainsaw;

import com.aamoreadditions.drill.DrillColorPalette;
import com.google.gson.JsonParser;
import com.google.gson.JsonObject;
import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChainsawColorTest {
    static final Path RES=Path.of("src/main/resources");
    static JsonObject json(String path)throws Exception{
        return JsonParser.parseString(Files.readString(RES.resolve(path))).getAsJsonObject();
    }
    @Test void allColorsMatchTheDrillExactly(){
        var colors=ChainsawColors.allColors();
        assertEquals(16,colors.size());
        assertEquals(16,new HashSet<>(colors.values()).size());
        DrillColorPalette.allColors().forEach((drill,rgb)->
                assertEquals(rgb,colors.get(drill.replace("drill_","chainsaw_")),drill));
        assertEquals(DrillColorPalette.DEFAULT_LIGHT_BLUE,ChainsawColors.colorForPath("chainsaw_light_blue"));
        assertEquals(DrillColorPalette.DEFAULT_LIGHT_BLUE,ChainsawColors.colorForPath(null));
    }
    @Test void all16HaveNamesModelsTexturesAndDataPreservingRecipes()throws Exception{
        var tags=json("data/aamoreadditions/tags/item/chainsaws.json").getAsJsonArray("values");
        var ids=new HashSet<String>();
        tags.forEach(e->ids.add(e.getAsString()));
        assertEquals(16,tags.size());assertEquals(16,ids.size());
        var en=json("assets/aamoreadditions/lang/en_us.json");
        var zh=json("assets/aamoreadditions/lang/zh_cn.json");
        for(var path:ChainsawColors.allColors().keySet()){
            var dye=path.substring("chainsaw_".length());
            assertTrue(ids.contains("aamoreadditions:"+path));
            assertTrue(en.get("item.aamoreadditions."+path).getAsString().endsWith("Chainsaw"));
            assertTrue(zh.get("item.aamoreadditions."+path).getAsString().endsWith("链锯"));
            var model=json("assets/aamoreadditions/models/item/"+path+".json");
            assertEquals("aamoreadditions:item/"+path,model.getAsJsonObject("textures").get("layer0").getAsString());
            var sprite=ImageIO.read(RES.resolve("assets/aamoreadditions/textures/item/"+path+".png").toFile());
            assertEquals(64,sprite.getWidth());assertEquals(64,sprite.getHeight());assertTrue(sprite.getColorModel().hasAlpha());
            var recipe=json("data/aamoreadditions/recipe/chainsaw_coloring/dye_"+path+".json");
            assertEquals("actuallyadditions:copy_nbt_shapeless",recipe.get("type").getAsString());
            var ingredients=recipe.getAsJsonArray("ingredients");
            assertEquals(2,ingredients.size());
            var target=ingredients.get(0).getAsJsonObject();
            assertEquals("actuallyadditions:target_nbt",target.get("type").getAsString());
            assertEquals("aamoreadditions:chainsaws",target.getAsJsonObject("base").get("tag").getAsString());
            assertEquals("c:dyes/"+dye,ingredients.get(1).getAsJsonObject().get("tag").getAsString());
            assertEquals("aamoreadditions:"+path,recipe.getAsJsonObject("result").get("id").getAsString());
        }
        assertEquals("aamoreadditions:chainsaw_light_blue",json("data/aamoreadditions/recipe/chainsaw_light_blue.json").getAsJsonObject("result").get("id").getAsString());
        assertFalse(Files.exists(RES.resolve("data/aamoreadditions/recipe/chainsaw.json")));
    }
    @Test void sideGripKeepsOriginalSolidMaterial(){
        var side=com.aamoreadditions.client.chainsaw.ChainsawGeometry.SIDE_HANDLE;
        var tint=com.aamoreadditions.client.chainsaw.ChainsawGeometry.TINT;
        var body=com.aamoreadditions.client.chainsaw.ChainsawGeometry.BODY;
        for(var p:side){
            assertTrue(body.contains(p));assertFalse(tint.contains(p));
            var tile=p.cube().tile();
            assertTrue(tile==com.aamoreadditions.client.drill.Drill3DGeometry.Tile.STEEL
                    ||tile==com.aamoreadditions.client.drill.Drill3DGeometry.Tile.RUBBER
                    ||tile==com.aamoreadditions.client.drill.Drill3DGeometry.Tile.BLACK);
        }
        assertTrue(side.stream().anyMatch(p->p.cube().tile()==com.aamoreadditions.client.drill.Drill3DGeometry.Tile.RUBBER));
    }
    @Test void dyedFacesCoverExactlyTheEnclosedVoidNotOuterContour(){
        var parts=com.aamoreadditions.client.chainsaw.ChainsawGeometry.SIDE_HANDLE;
        var cells=new boolean[39][55];int area=0;
        for(int i=0;i<39;i++)for(int j=0;j<55;j++){
            double x=.26+(i+.5)*.13,y=4.71+(j+.5)*.13;
            for(var part:parts){
                var c=part.cube();
                if(c.x0()<=x&&x<c.x1()&&c.y0()<=y&&y<c.y1()){
                    assertFalse(cells[i][j]);cells[i][j]=true;area++;
                }
            }
        }
        assertEquals(1313,area);
        int[][] adjacent={{-1,0},{1,0},{0,-1},{0,1}};
        // Independent flood-fill from central cavity rather than exterior.
        var hole=new boolean[39][55];var queue=new java.util.ArrayDeque<int[]>();
        assertFalse(cells[19][27]);hole[19][27]=true;queue.add(new int[]{19,27});
        var expected=new HashSet<String>();
        while(!queue.isEmpty()){
            var q=queue.remove();
            for(var delta:adjacent){
                int x=q[0]+delta[0],y=q[1]+delta[1];
                assertTrue(x>=0&&x<39&&y>=0&&y<55,"ring must enclose the hole");
                if(cells[x][y])expected.add(x+":"+y+":"+(-delta[0])+":"+(-delta[1]));
                else if(!hole[x][y]){hole[x][y]=true;queue.add(new int[]{x,y});}
            }
        }
        var faces=com.aamoreadditions.client.chainsaw.ChainsawGeometry.INNER_RING_FACES;
        assertFalse(faces.isEmpty());
        for(var f:faces){
            assertTrue(f.z0()>9.61f&&f.z1()<10.39f,"original metallic depth edges remain");
            double dx=f.x1()-f.x0(),dy=f.y1()-f.y0();
            int n=(int)Math.round(Math.hypot(dx,dy)/.13);
            assertTrue(n>0);assertEquals((double)f.nx(),dy/Math.hypot(dx,dy),1e-5);
            assertEquals((double)f.ny(),-dx/Math.hypot(dx,dy),1e-5);
            for(int k=0;k<n;k++){
                double t=(k+.5)/n;
                int i=(int)Math.floor((f.x0()+dx*t-f.nx()*.04-.26)/.13);
                int j=(int)Math.floor((f.y0()+dy*t-f.ny()*.04-4.71)/.13);
                assertTrue(expected.remove(i+":"+j+":"+f.nx()+":"+f.ny()),"outer or duplicated dyed face");
            }
        }
        assertTrue(expected.isEmpty(),"missing inner surface");
    }
    @Test void everyVariantSharesTheToolCapabilityAndRenderPaths()throws Exception{
        var base=Path.of("src/main/java/com/aamoreadditions");
        var registration=Files.readString(base.resolve("chainsaw/ChainsawRegistration.java"));
        assertTrue(registration.contains("for(var id:colorIds())e.register(Registries.ITEM,id,ChainsawItem::new)"));
        assertTrue(registration.contains("colorIds().stream().map(BuiltInRegistries.ITEM::get).toArray(Item[]::new)"));
        assertTrue(registration.contains("for(var id:colorIds())e.accept(new ItemStack(BuiltInRegistries.ITEM.get(id)))"));
        assertTrue(registration.contains("charged.set(ActuallyComponents.ENERGY_STORAGE.get(),ChainsawStats.CAPACITY)"));
        assertTrue(registration.contains("e.accept(charged)"));
        var renderer=Files.readString(base.resolve("client/chainsaw/ChainsawRenderer.java"));
        assertTrue(renderer.contains("parts(p,b,TINT,((tintRgb>>16)&255)/255f"));
        assertTrue(renderer.contains("render(p,b,light,overlay,colorFor(stack)"));
        assertTrue(renderer.contains("innerRing(p,b,tintRgb,light,overlay)"));
        assertTrue(Files.readString(base.resolve("client/chainsaw/ChainsawFirstPerson.java")).contains("ChainsawRenderer.colorFor(p.getItemInHand(e.getHand()))"));
        assertTrue(Files.readString(base.resolve("mixin/ItemRendererMixin.java")).contains("ChainsawRenderer.item(itemStack,"));
    }
}
