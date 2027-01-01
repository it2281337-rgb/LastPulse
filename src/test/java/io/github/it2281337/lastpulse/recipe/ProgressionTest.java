package io.github.it2281337.lastpulse.recipe;

import com.google.gson.*;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProgressionTest {
    private static final String DATA="/data/lastpulse/",ART="/assets/lastpulse/";
    private static final List<String> STATIONS=List.of("medical_bench","cot","cabinet","laboratory","sterilizer","scanner","monitor");
    private static JsonObject read(String path) throws IOException {
        try(var in=ProgressionTest.class.getResourceAsStream(path+".json")) {
            assertNotNull(in,path);
            return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test void progressionHasDistinctRecipesAndDrops() throws IOException {
        var ids=new ArrayList<>(STATIONS);
        ids.addAll(List.of("field_guide","first_aid_kit","medical_bag","extract"));
        var seen=new HashSet<String>();
        for(String id:ids) {
            var recipe=read(DATA+"recipe/"+id);
            assertEquals("lastpulse:"+id,recipe.getAsJsonObject("result").get("id").getAsString());
            var inputs=new ArrayList<String>();
            for(var ingredient:recipe.getAsJsonArray("ingredients"))
                inputs.add(ingredient.getAsJsonObject().get("item").getAsString());
            Collections.sort(inputs);
            assertTrue(seen.add(inputs.toString()));
            assertFalse(inputs.contains("lastpulse:medical_bag") || inputs.contains("lastpulse:first_aid_kit"));
            assertTrue(read(DATA+"advancement/recipes/misc/"+id).has("rewards"));
            if(STATIONS.contains(id)) {
                assertTrue(read(DATA+"loot_table/blocks/"+id).toString().contains("lastpulse:"+id));
                assertTrue(read(ART+"blockstates/"+id).getAsJsonObject("variants").has("facing=north"));
            }
        }
        for(var id:List.of("advanced_prosthesis","defibrillator","circulation_support"))
            assertTrue(read(DATA+"recipe/"+id).toString().contains("lastpulse:circuit"));
    }

    @Test void settlementsHaveMatchingTemplatesAndLoot() throws IOException {
        for(var key:List.of("aid_post","herbal_shelter")) {
            var site=read(DATA+"worldgen/structure/"+key);
            assertTrue(site.get("size").getAsInt()>0);
            assertEquals("lastpulse:"+key,site.get("start_pool").getAsString());
            assertTrue(read(DATA+"worldgen/template_pool/"+key).toString().contains("lastpulse:"+key));
            assertTrue(read(DATA+"worldgen/structure_set/"+key).toString().contains("lastpulse:"+key));
            try(var in=new GZIPInputStream(getClass().getResourceAsStream(DATA+"structure/"+key+".nbt"))) {
                assertTrue(new String(in.readAllBytes(),StandardCharsets.ISO_8859_1).contains("lastpulse:chests/"+key));
            }
            assertTrue(read(DATA+"loot_table/chests/"+key).toString().contains("lastpulse:field_guide"));
        }
    }

    @Test void guideAndAdvancementsAreTranslated() throws IOException {
        var ru=read(ART+"lang/ru_ru");
        var en=read(ART+"lang/en_us");
        assertEquals(ru.keySet(),en.keySet());
        for(var lang:List.of(ru,en)) {
            for(int i=1;i<=7;i++)assertFalse(lang.get("lastpulse.guide."+i).getAsString().isBlank());
            for(var id:List.of("cloth","field_guide","medical_bench","first_aid_kit","laboratory","circuit","advanced_prosthesis")){
                var display=read(DATA+"advancement/care/"+id).getAsJsonObject("display");
                for(String part:List.of("title","description"))assertTrue(lang.has(display.getAsJsonObject(part).get("translate").getAsString()));
            }
        }
    }
}
