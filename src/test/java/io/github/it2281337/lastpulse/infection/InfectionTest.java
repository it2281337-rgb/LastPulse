package io.github.it2281337.lastpulse.infection;

import io.github.it2281337.lastpulse.anatomy.*;
import io.github.it2281337.lastpulse.medicine.Remedy;
import io.github.it2281337.lastpulse.pharmacology.*;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static io.github.it2281337.lastpulse.anatomy.ZoneId.*;
import static io.github.it2281337.lastpulse.infection.Infection.*;
import static org.junit.jupiter.api.Assertions.*;

class InfectionTest {
    private static TissueState cut(int size, int dirt, int infection, Remedy cover) {
        return new TissueState(100-size, 90, 100, 100, 5, dirt, infection,
                List.of(new Wound(InjuryType.CUT.id(), size)), List.of(),
                cover == null ? List.of() : List.of(new Dressing(cover.type(), 100)), List.of());
    }

    private static Result run(TissueState t, double risk, boolean dirty, int seconds) {
        var rules = new Rules(risk, true, true, true);
        var r = new Result(BodyState.healthy().withZone(LEFT_HAND, t), Condition.healthy());
        for (int i = 1; i <= seconds; i++)
            r = step(r.body(), r.condition(), rules, dirty, false, i * 20L);
        return r;
    }

    @Test void healthyStableAndMinorWoundsCanRecoverWithoutSupplies() {
        var normal = step(BodyState.healthy(), Condition.healthy(), Rules.DEFAULT, false, false, 400);
        assertSame(BodyState.healthy(), normal.body());
        assertSame(Condition.healthy(), normal.condition());
        var minor = run(cut(16, 10, 4, null), 1.6, false, 100);
        assertEquals(0, minor.body().zones().get(LEFT_HAND).infection());
        assertEquals(0, minor.body().zones().get(LEFT_HAND).contamination());
        assertEquals(Condition.healthy(), minor.condition());
        var dirty = step(BodyState.healthy(), Condition.healthy(), Rules.DEFAULT, true, true, 100);
        assertEquals(2, dirty.condition().grime());
        assertSame(BodyState.healthy(), dirty.body());
    }

    @Test void environmentAndCoveringsChangeRisk() {
        var exposed = run(cut(20, 2, 0, null), 1, true, 60);
        var sterile = run(cut(20, 2, 0, Remedy.STERILE_BANDAGE), 1, true, 60);
        var cloth = run(cut(20, 2, 0, Remedy.CLOTH), 1, true, 60);
        assertEquals(100, exposed.condition().grime());
        var infection = exposed.body().zones().get(LEFT_HAND).infection();
        assertTrue(infection > 0);
        assertEquals(infection, cloth.body().zones().get(LEFT_HAND).infection());
        assertEquals(0, sterile.body().zones().get(LEFT_HAND).infection());
        assertEquals(0, run(cut(20, 2, 0, null), 1, false, 60).body().zones().get(LEFT_HAND).infection());
    }

    @Test void transferIsSparseAndCannotCascadeWithinOneTick() {
        var body = BodyState.healthy().withZone(LEFT_HAND, cut(50, 90, 81, null));
        var early = step(body, Condition.healthy(), Rules.DEFAULT, false, false, 300);
        assertEquals(0, early.body().zones().get(LEFT_FOREARM).infection());
        var next = step(body, Condition.healthy(), Rules.DEFAULT, false, false, 400);
        assertTrue(next.body().zones().get(LEFT_FOREARM).infection() > 0);
        assertEquals(2, next.body().zones().values().stream().filter(t -> t.infection() > 0).count());
        assertTrue(next.condition().systemic() > 0);
        assertTrue(next.condition().temperature() > 0);
        var treated = step(body, Condition.healthy().dose(Substance.SEPTARA, Rules.DEFAULT),
                Rules.DEFAULT, false, false, 400);
        assertEquals(0, treated.body().zones().get(LEFT_FOREARM).infection());
        assertTrue(treated.body().zones().get(LEFT_HAND).infection() < 81);
    }

    @Test void washingOnlyCleansExposedDirtAndNeverErasesRecordsOrMedication() {
        var exposed = cut(20, 45, 10, null);
        var wrapped = cut(20, 45, 10, Remedy.BANDAGE);
        var body = BodyState.healthy().withZone(HEAD, exposed).withZone(LEFT_FOOT, wrapped);
        var c = new Condition(85, 9, 12, Map.of()).dose(Substance.VELIN, Rules.DEFAULT);
        var wash = wash(body, c);
        assertEquals(35, wash.condition().grime());
        assertEquals(c.drugs(), wash.condition().drugs());
        assertEquals(9, wash.condition().systemic());
        assertEquals(12, wash.condition().temperature());
        assertEquals(cut(20, 20, 10, null), wash.body().zones().get(HEAD));
        assertEquals(wrapped, wash.body().zones().get(LEFT_FOOT));
        var rinse = step(body, c, Rules.DEFAULT, false, true, 100);
        assertEquals(80, rinse.condition().grime());
        assertEquals(40, rinse.body().zones().get(HEAD).contamination());
        assertEquals(45, body.zones().get(HEAD).contamination());
    }

    @Test void profilesAndLongRunAreBoundedAndDeterministic() {
        var injury = cut(75, 70, 0, null);
        int easy = run(injury, .4, true, 50).body().zones().get(LEFT_HAND).infection();
        int normal = run(injury, 1, true, 50).body().zones().get(LEFT_HAND).infection();
        int hard = run(injury, 1.6, true, 50).body().zones().get(LEFT_HAND).infection();
        assertTrue(0 < easy && easy < normal && normal < hard);
        assertEquals(0, run(injury, 0, true, 500).body().zones().get(LEFT_HAND).infection());
        var result = run(injury, 4, true, 10000);
        assertEquals(100, result.condition().temperature());
        assertEquals(100, result.condition().systemic());
        assertEquals(100, result.body().zones().get(LEFT_HAND).infection());
        assertEquals(run(injury, 1, true, 60), run(injury, Double.NaN, true, 60));
    }
}
