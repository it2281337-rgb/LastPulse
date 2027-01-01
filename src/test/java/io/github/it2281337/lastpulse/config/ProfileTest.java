package io.github.it2281337.lastpulse.config;

import io.github.it2281337.lastpulse.anatomy.BodyState;
import io.github.it2281337.lastpulse.physiology.Physiology;
import io.github.it2281337.lastpulse.physiology.Vitals;
import io.github.it2281337.lastpulse.physiology.Rates;
import io.github.it2281337.lastpulse.medicine.Product;
import io.github.it2281337.lastpulse.pharmacology.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.it2281337.lastpulse.config.DifficultyProfile.*;

class ProfileTest {
    @Test void recoveryWithoutSuppliesDependsOnFoodAndProfile() {
        for (var profile : DifficultyProfile.values()) {
            double recovery = profile.recovery * (profile == DifficultyProfile.CUSTOM ? 1.2 : 1);
            var rates = new Rates(1, 1, recovery, 1, 1);
            for (boolean fed : new boolean[]{true, false}) {
                var body = BodyState.healthy();
                var vitals = new Vitals(80, 0, 0, 75, 40, 100, 100, 100, 0, 0, 100, 0, Vitals.Phase.STABLE);
                for (int tick = 5; tick <= 200; tick += 5) {
                    var next = Physiology.step(body, vitals, fed, false, false, tick, rates);
                    body = next.body();
                    vitals = next.vitals();
                }
                assertEquals(80 + (fed ? 1.2 * recovery : 0), vitals.blood(), 1e-6, profile.name());
                assertEquals(Vitals.Phase.STABLE, vitals.phase());
            }
        }
    }

    @Test void presetsScaleWorldRatesAndRespectSwitches() {
        assertEquals(Rules.DEFAULT, STANDARD.rules(1,true,true,true));
        assertTrue(EASY.severity < STANDARD.severity && STANDARD.severity < HARDCORE.severity);
        assertTrue(EASY.recovery > STANDARD.recovery && STANDARD.recovery > HARDCORE.recovery);
        assertEquals(new Rules(.2,false,false,false), EASY.rules(.5,false,false,false));
        assertEquals(1.6,HARDCORE.rules(1,true,true,true).infectionRisk());
        assertEquals(4,HARDCORE.rules(4,true,true,true).infectionRisk());
        assertEquals(0,HARDCORE.rules(0,true,true,true).infectionRisk());
    }

    @Test void customUsesWorldRatesWithoutPresetScaling() {
        assertEquals(STANDARD.rules(.45,true,false,false),CUSTOM.rules(.45,true,false,false));
        assertEquals(1.0,CUSTOM.severity);
        assertEquals(1.0,CUSTOM.recovery);
    }

    @Test void cleanAndSaturatedTargetsDoNotConsumeProducts() {
        var body=BodyState.healthy();
        var clean=Condition.healthy();
        assertFalse(Product.SOAP.apply(body,clean,Rules.DEFAULT).changed(body,clean));
        for(var s:Substance.values()) {
            var product=Product.valueOf(s.name());
            var c=clean;
            for(int i=0;i<3;i++) c=product.apply(body,c,Rules.DEFAULT).condition();
            assertEquals(100,c.get(s).level());
            assertFalse(product.apply(body,c,Rules.DEFAULT).changed(body,c));
        }
    }
}
