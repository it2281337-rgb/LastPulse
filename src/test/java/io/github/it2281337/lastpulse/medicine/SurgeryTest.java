package io.github.it2281337.lastpulse.medicine;

import io.github.it2281337.lastpulse.anatomy.*;
import io.github.it2281337.lastpulse.physiology.*;
import io.github.it2281337.lastpulse.pharmacology.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static io.github.it2281337.lastpulse.anatomy.ZoneId.*;
import static io.github.it2281337.lastpulse.medicine.Remedy.*;
import static org.junit.jupiter.api.Assertions.*;

class SurgeryTest {
    private static final PatientState HEALTHY = PatientState.healthy();

    private static PatientState injured(ZoneId zone, InjuryType wound) {
        var t = new TissueState(10,0,0,20,20,0,0,List.of(new Wound(wound.id(),80)),List.of(),List.of(),List.of());
        return new PatientState(BodyState.healthy().withZone(zone,t),Vitals.healthy(),Condition.healthy());
    }

    private static PatientState action(PatientState patient, ZoneId zone, Remedy remedy) {
        return new Procedure(zone,remedy,null).apply(patient,Rules.DEFAULT,true);
    }

    @Test void patientWithoutMotorControlCanReceiveButCannotUseEquipment() {
        var faint=new Vitals(80,0,0,80,40,80,80,5,0,0,100,10,Vitals.Phase.FAINT);
        var patient=new PatientState(BodyState.healthy(),faint,Condition.healthy());
        var device=new Procedure(CHEST,DEFIBRILLATOR,null);
        assertEquals(patient,device.apply(patient,Rules.DEFAULT,true,false));
        var helped=device.apply(patient,Rules.DEFAULT,true,true);
        assertTrue(Surgery.armed(helped.body().zones().get(CHEST)));
        assertEquals(helped,device.apply(helped,Rules.DEFAULT,true,true));
    }

    @Test void surgeryChecksTargetAndServerSetting() {
        var op = new Procedure(LEFT_FOREARM,SURGICAL_KIT,null);
        var broken = injured(LEFT_FOREARM,InjuryType.FRACTURE);
        assertEquals(HEALTHY, op.apply(HEALTHY,Rules.DEFAULT));
        assertEquals(broken,op.apply(broken,Rules.DEFAULT,false));
        var lost = op.apply(broken,Rules.DEFAULT,true);
        assertEquals(0,lost.vitals().clotting());
        assertTrue(Physiology.bleeds(lost.body().zones().get(LEFT_UPPER_ARM)));
        assertEquals(0,lost.body().zones().get(LEFT_HAND).functionality());
        assertEquals(lost,op.apply(lost,Rules.DEFAULT,true));
        assertEquals(lost,action(lost,LEFT_HAND,ADVANCED_PROSTHESIS));
        assertEquals(TissueState.healthy(),lost.body().zones().get(RIGHT_HAND));
        assertFalse(Limbs.lost(Surgery.failure(broken,LEFT_FOREARM,SURGICAL_KIT).body().zones().get(LEFT_FOREARM)));
    }

    @Test void dressingThenFittingWearUpgradeAndBreak() {
        var lost = action(injured(LEFT_SHIN,InjuryType.FRACTURE),LEFT_SHIN,SURGICAL_KIT);
        var care = action(lost,LEFT_THIGH,STERILE_BANDAGE);
        assertFalse(care.equals(lost));
        var result = new Physiology.Result(care.body(),care.vitals());
        for (int tick=5;tick<=7000;tick+=5)
            result=Physiology.step(result.body(),result.vitals(),true,true,false,tick,Rates.DEFAULT);
        var ready = new PatientState(result.body(),result.vitals(),care.condition());
        assertFalse(ready.vitals().fatal());
        var fitted=action(ready,LEFT_FOOT,MECHANICAL_PROSTHESIS);
        assertEquals(60,fitted.body().zones().get(LEFT_THIGH).functionality());
        assertEquals(fitted,action(fitted,LEFT_SHIN,MECHANICAL_PROSTHESIS));
        var upgraded=action(fitted,LEFT_SHIN,ADVANCED_PROSTHESIS);
        assertEquals(90,upgraded.body().zones().get(LEFT_FOOT).functionality());
        var worn=Limbs.hit(upgraded.body(),LEFT_FOOT,5);
        for (var zone:Limbs.group(LEFT_FOOT)) assertEquals(81,worn.zones().get(zone).functionality());
        var broken=Limbs.hit(worn,LEFT_SHIN,100);
        assertEquals(0,broken.zones().get(LEFT_FOOT).functionality());
        assertTrue(Limbs.lost(broken.zones().get(LEFT_THIGH)));
    }

    @Test void internalOperationAndFluidsAreBounded() {
        var lung = injured(CHEST,InjuryType.LUNG_TRAUMA);
        var result = action(lung,CHEST,SURGICAL_KIT);
        assertEquals(40,result.body().zones().get(CHEST).wounds().getFirst().severity());
        assertEquals(HEALTHY,action(HEALTHY,CHEST,BLOOD_PACK));
        var low = new Vitals(87,0,0,75,60,65,90,75,0,0,70,0,Vitals.Phase.STABLE);
        var patient = new PatientState(HEALTHY.body(),low,HEALTHY.condition());
        assertEquals(100,action(patient,CHEST,BLOOD_PACK).vitals().blood());
        assertEquals(90,action(patient,CHEST,INFUSION).vitals().clotting());
    }

    @Test void automaticRescueOnceWithoutUnconsciousInput() {
        for (var item:List.of(CIRCULATION_SUPPORT,DEFIBRILLATOR)) {
            var armed = action(HEALTHY,CHEST,item);
            assertEquals(armed,action(armed,CHEST,item));
            var stopped = new Vitals(10,0,0,0,0,0,new OrganState(85),0,0,0,100,10,
                    Vitals.Phase.CRITICAL,0,Vitals.Rhythm.ARREST);
            var patient = new PatientState(armed.body(),stopped,armed.condition());
            assertEquals(patient,action(patient,CHEST,BLOOD_PACK));
            var saved = Surgery.respond(patient,10);
            assertTrue(saved.vitals().motorControl());
            assertFalse(Surgery.armed(saved.body().zones().get(CHEST)));
            assertSame(saved,Surgery.respond(saved,20));
            for(int t=20;t<=2000;t+=20) armed=Surgery.respond(armed,t);
            assertFalse(Surgery.armed(armed.body().zones().get(CHEST)));
        }
    }
}
