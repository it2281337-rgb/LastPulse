package io.github.it2281337.lastpulse.damage;

import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.github.it2281337.lastpulse.anatomy.TissueState;
import io.github.it2281337.lastpulse.anatomy.BodyState;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EquipmentSlot;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static io.github.it2281337.lastpulse.anatomy.ZoneId.*;
import static io.github.it2281337.lastpulse.damage.HitKind.*;
import static org.junit.jupiter.api.Assertions.*;

class PlayerDamageTest {
    // All tags used here are flat in the pinned Minecraft release.
    private static boolean contains(TagKey<DamageType> tag, String source) {
        var id = tag.location();
        var path = "/data/" + id.getNamespace() + "/tags/damage_type/" + id.getPath() + ".json";
        try (var stream = PlayerDamageTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, path);
            var reader = new InputStreamReader(stream, StandardCharsets.UTF_8);
            return JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("values")
                    .contains(new JsonPrimitive(source));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static HitKind kind(String source, boolean blade, boolean bites) {
        return ImpactTypes.classify(tag -> contains(tag, source), blade, bites);
    }

    @Test
    void resolveSourcesUsingShippedTags() {
        for (String fire : List.of("lava", "in_fire", "on_fire", "hot_floor", "campfire", "fireball")) {
            assertEquals(FIRE, kind("minecraft:" + fire, false, false));
        }
        for (String spike : List.of("cactus", "trident", "stalagmite", "falling_stalactite", "thorns")) {
            assertEquals(PUNCTURE, kind("minecraft:" + spike, false, false));
        }
        assertEquals(ARROW, kind("minecraft:arrow", true, true));
        assertEquals(FROST, kind("minecraft:freeze", false, false));
        assertEquals(POISON, kind("neoforge:poison", false, false));
        assertEquals(FALL, kind("minecraft:fall", false, false));
        assertEquals(CRUSH, kind("minecraft:falling_anvil", false, false));
        assertEquals(EXPLOSION, kind("minecraft:player_explosion", true, false));
        assertEquals(UNKNOWN, kind("other:player_attack", true, true));
    }

    @Test
    void environmentalDamageIsOptionalAndDoesNotGenerateImpactWounds() throws IOException {
        try (var stream = getClass().getResourceAsStream("/data/lastpulse/tags/damage_type/ignored.json")) {
            assertNotNull(stream);
            var values = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonArray("values");
            for (var name : List.of("dehydration", "hyperthermia", "hypothermia")) {
                assertTrue(values.asList().stream().filter(e -> e.isJsonObject()).map(e -> e.getAsJsonObject())
                        .anyMatch(e -> e.get("id").getAsString().equals("legendarysurvivaloverhaul:" + name)
                                && !e.get("required").getAsBoolean()), name);
            }
        }
    }

    @Test
    void onlyMeleeUsesWeaponOrBite() {
        assertEquals(CUT, kind("minecraft:player_attack", true, false));
        assertEquals(CUT, kind("minecraft:mob_attack", true, true));
        assertEquals(TEAR, kind("minecraft:mob_attack", false, true));
        assertEquals(BLUNT, kind("minecraft:mob_attack", false, false));
        assertEquals(BLUNT, kind("minecraft:generic", true, true));
        for (String ignored : List.of("out_of_world", "generic_kill", "starve", "drown", "outside_border")) {
            assertTrue(contains(ImpactTypes.IGNORED, "minecraft:" + ignored));
        }
    }

    @Test void traumaticLossRequiresPermissionAndWornProsthesesDoNotBleed() {
        var limb = new TissueState(15,0,0,15,20,0,0,List.of(),List.of(),List.of(),List.of());
        var body = BodyState.healthy().withZone(LEFT_SHIN,limb);
        var off = PlayerDamage.distribute(body,LEFT_SHIN,CRUSH,9,0,1,slot -> false,1,false);
        assertFalse(io.github.it2281337.lastpulse.anatomy.Limbs.lost(off.body().zones().get(LEFT_FOOT)));
        var on = PlayerDamage.distribute(body,LEFT_SHIN,CRUSH,9,0,1,slot -> false,1,true);
        assertTrue(on.reopened());
        var fitted = io.github.it2281337.lastpulse.anatomy.Limbs.device(on.body(),LEFT_FOOT,
                io.github.it2281337.lastpulse.medicine.Remedy.MECHANICAL_PROSTHESIS,100);
        var hit = PlayerDamage.distribute(fitted,LEFT_FOOT,CUT,5,0,1,slot -> false,1,true);
        assertFalse(hit.reopened());
        assertEquals(48,hit.body().zones().get(LEFT_SHIN).functionality());
    }

    @Test
    void oneMitigatedBudgetForBothZones() {
        var body = BodyState.healthy();
        var fall = PlayerDamage.distribute(body, LEFT_SHIN, FALL, 10, 0, 1, slot -> false, 1);
        assertEquals(40, fall.body().zones().get(LEFT_SHIN).wounds().getFirst().severity());
        assertEquals(10, fall.body().zones().get(RIGHT_SHIN).wounds().getFirst().severity());
        assertFalse(fall.reopened());
        var blast = PlayerDamage.distribute(body, HEAD, EXPLOSION, 10, 10, 1,
                slot -> slot == EquipmentSlot.HEAD, 1);
        assertEquals(40, blast.body().zones().get(HEAD).wounds().getFirst().severity());
        assertEquals(13, blast.body().zones().get(CHEST).wounds().getFirst().severity());
        for (var kind : HitKind.values()) {
            var blocked = PlayerDamage.distribute(body, LEFT_SHIN, kind, 0, 20, 1, slot -> false, 1);
            assertSame(body, blocked.body());
            assertFalse(blocked.reopened());
        }
        var minor = PlayerDamage.distribute(body, LEFT_SHIN, FALL, 4, 0, 1, slot -> false, 1);
        assertSame(TissueState.healthy(), minor.body().zones().get(RIGHT_SHIN));
    }

    @Test
    void respectPostMitigationDamageAndArmorSlots() {
        assertEquals(EquipmentSlot.HEAD, PlayerDamage.slot(HEAD));
        assertEquals(EquipmentSlot.CHEST, PlayerDamage.slot(LEFT_FOREARM));
        assertEquals(EquipmentSlot.LEGS, PlayerDamage.slot(RIGHT_SHIN));
        assertEquals(EquipmentSlot.FEET, PlayerDamage.slot(LEFT_FOOT));
        assertEquals(0, PlayerDamage.localDamage(0, 9, false));
        assertEquals(0, PlayerDamage.localDamage(Double.NaN, 0, true));
        assertEquals(3, PlayerDamage.localDamage(3, 0, false));
        assertEquals(3, PlayerDamage.localDamage(3, 7, true));
        assertEquals(4.05, PlayerDamage.localDamage(3, 7, false), 1e-6);
        for (double finalLoss : List.of(0.0, 0.1, 0.5, 1.0, 2.0)) {
            double local = PlayerDamage.localDamage(finalLoss, 2, false);
            assertTrue(local <= finalLoss * 1.35);
            if (finalLoss == 0) {
                assertSame(TissueState.healthy(), Injuries.apply(TissueState.healthy(), CHEST, CUT, local, 0));
            }
        }
    }
}
