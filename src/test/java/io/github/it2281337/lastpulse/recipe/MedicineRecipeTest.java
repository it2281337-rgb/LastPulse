package io.github.it2281337.lastpulse.recipe;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.it2281337.lastpulse.medicine.Remedy;
import io.github.it2281337.lastpulse.medicine.Product;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MedicineRecipeTest {
    private static JsonObject read(String directory, String id) throws IOException {
        String path = "/data/lastpulse/" + directory + "/" + id + ".json";
        try (var stream = MedicineRecipeTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, path);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static List<String> ingredients(JsonObject recipe) {
        var inputs = new ArrayList<String>();
        for (var entry : recipe.getAsJsonArray("ingredients")) {
            var input = entry.getAsJsonObject();
            assertEquals(1, input.size());
            inputs.add(input.has("item") ? input.get("item").getAsString() : "#" + input.get("tag").getAsString());
        }
        inputs.sort(String::compareTo);
        return inputs;
    }

    @Test
    void uniquePocketRecipesAreReachableFromBasicMaterials() throws IOException {
        var available = new HashSet<>(Set.of("#minecraft:wool", "minecraft:stick", "minecraft:paper",
                "minecraft:dandelion", "minecraft:charcoal", "minecraft:sugar", "minecraft:wheat_seeds",
                "minecraft:water_bucket", "minecraft:flint"));
        var pending = new HashMap<String, List<String>>();
        for (String name : supplies()) {
            var recipe = read("recipe", name);
            assertEquals("minecraft:crafting_shapeless", recipe.get("type").getAsString());
            String id = "lastpulse:" + name;
            var output = recipe.getAsJsonObject("result");
            assertEquals(id, output.get("id").getAsString());
            int count = output.get("count").getAsInt();
            assertTrue(count >= 1 && count <= 4, id);
            var inputs = ingredients(recipe);
            assertTrue(inputs.size() >= 2 && inputs.size() <= 4, id);
            assertFalse(pending.containsValue(inputs), id);
            pending.put(id, inputs);
        }
        assertEquals(27, pending.size());
        assertTrue(available.containsAll(pending.get("lastpulse:soap")));
        available.addAll(Set.of("minecraft:glass_bottle", "minecraft:amethyst_shard", "minecraft:poppy",
                "minecraft:glow_berries", "minecraft:spider_eye", "minecraft:slime_ball",
                "minecraft:redstone", "minecraft:blue_orchid", "minecraft:glistering_melon_slice",
                "minecraft:iron_ingot", "minecraft:copper_ingot", "minecraft:diamond", "minecraft:quartz", "lastpulse:circuit"));
        while (!pending.isEmpty()) {
            boolean progress = pending.entrySet().removeIf(entry ->
                    available.containsAll(entry.getValue()) && available.add(entry.getKey()));
            assertTrue(progress, () -> "Unreachable recipes " + pending.keySet());
        }
    }

    @Test
    void surgicalSuppliesAreSingleUseCraftsWithTexturedModels() throws IOException {
        for (String id : List.of("blood_pack", "infusion", "surgical_kit", "defibrillator",
                "circulation_support", "mechanical_prosthesis", "advanced_prosthesis")) {
            assertEquals(1, read("recipe", id).getAsJsonObject("result").get("count").getAsInt());
            try (var stream = getClass().getResourceAsStream("/assets/lastpulse/models/item/" + id + ".json")) {
                assertNotNull(stream, id);
                var model = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                assertFalse(model.getAsJsonArray("elements").isEmpty(), id);
                assertEquals("lastpulse:item/" + id, model.getAsJsonObject("textures").get("0").getAsString());
                assertNotNull(getClass().getResource("/assets/lastpulse/textures/item/" + id + ".png"));
            }
        }
        assertTrue(ingredients(read("recipe", "advanced_prosthesis")).contains("lastpulse:mechanical_prosthesis"));
    }

    private static List<String> supplies() {
        var names = new ArrayList<String>();
        for (var remedy : Remedy.values()) names.add(remedy.id());
        for (var product : Product.values()) names.add(product.id());
        return names;
    }

    @Test
    void pickingUpAnIngredientUnlocksItsRecipe() throws IOException {
        for (String name : supplies()) {
            String id = "lastpulse:" + name;
            var book = read("advancement/recipes/misc", name);
            assertEquals("minecraft:recipes/root", book.get("parent").getAsString());
            var criteria = book.getAsJsonObject("criteria");
            var pickup = criteria.getAsJsonObject("has_ingredient");
            assertEquals("minecraft:inventory_changed", pickup.get("trigger").getAsString());
            String item = pickup.getAsJsonObject("conditions").getAsJsonArray("items").get(0)
                    .getAsJsonObject().get("items").getAsString();
            assertTrue(ingredients(read("recipe", name)).contains(item), id);
            assertEquals(id, criteria.getAsJsonObject("has_the_recipe")
                    .getAsJsonObject("conditions").get("recipe").getAsString());
            var requirements = book.getAsJsonArray("requirements");
            assertEquals(1, requirements.size());
            var alternatives = new HashSet<String>();
            requirements.get(0).getAsJsonArray().forEach(key -> alternatives.add(key.getAsString()));
            assertEquals(criteria.keySet(), alternatives);
            var rewards = book.getAsJsonObject("rewards").getAsJsonArray("recipes");
            assertEquals(1, rewards.size());
            assertEquals(id, rewards.get(0).getAsString());
        }
    }
}
