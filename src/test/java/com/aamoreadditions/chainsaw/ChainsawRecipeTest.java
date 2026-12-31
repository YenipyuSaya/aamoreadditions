package com.aamoreadditions.chainsaw;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ChainsawRecipeTest {
    private static final Path RES=Path.of("src/main/resources");
    private static JsonObject json(String path)throws Exception{
        return JsonParser.parseString(Files.readString(RES.resolve(path))).getAsJsonObject();
    }
    private static List<String> ingredients(JsonObject recipe){
        var out=new ArrayList<String>();
        var key=recipe.getAsJsonObject("key");
        for(var row:recipe.getAsJsonArray("pattern")){
            for(char c:row.getAsString().toCharArray()){
                var entry=key.getAsJsonObject(String.valueOf(c));
                out.add(entry.has("item")?entry.get("item").getAsString():"#"+entry.get("tag").getAsString());
            }
        }
        return out;
    }
    @Test void recipesExactlyMatchApprovedLayouts()throws Exception{
        String a="actuallyadditions:";
        var core=json("data/aamoreadditions/recipe/chainsaw_core.json");
        assertEquals(List.of(a+"empowered_void_crystal",a+"enori_crystal",a+"empowered_void_crystal",
                a+"advanced_coil",a+"restonia_crystal",a+"advanced_coil",a+"enori_crystal",a+"empowered_void_crystal",a+"enori_crystal"),ingredients(core));
        assertEquals("aamoreadditions:chainsaw_core",core.getAsJsonObject("result").get("id").getAsString());
        var saw=json("data/aamoreadditions/recipe/chainsaw_light_blue.json");
        assertEquals(List.of("#c:gems/diamond","#c:gems/diamond","#c:gems/diamond",a+"advanced_coil","aamoreadditions:chainsaw_core",a+"advanced_coil",a+"enori_crystal",a+"enori_crystal",a+"enori_crystal"),ingredients(saw));
        assertEquals("aamoreadditions:chainsaw_light_blue",saw.getAsJsonObject("result").get("id").getAsString());
    }
    @Test void coreTextureIsNative64AndNineNamesAreNeutral()throws Exception{
        var model=json("assets/aamoreadditions/models/item/chainsaw_core.json");
        assertEquals("aamoreadditions:item/chainsaw_core",model.getAsJsonObject("textures").get("layer0").getAsString());
        var sprite=ImageIO.read(RES.resolve("assets/aamoreadditions/textures/item/chainsaw_core.png").toFile());
        assertEquals(64,sprite.getWidth());assertEquals(64,sprite.getHeight());assertTrue(sprite.getColorModel().hasAlpha());
        for(var lang:List.of("en_us","zh_cn")){
            var renames=json("assets/actuallyadditions/lang/"+lang+".json");
            assertEquals(9,renames.size());
            for(var entry:renames.entrySet()){
                assertTrue(entry.getKey().startsWith("item.actuallyadditions.drill_upgrade_"));
                assertFalse(entry.getValue().getAsString().contains("Drill"));
                assertFalse(entry.getValue().getAsString().contains("钻头"));
            }
        }
    }
}
