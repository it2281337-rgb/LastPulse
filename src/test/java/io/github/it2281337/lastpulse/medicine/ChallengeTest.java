package io.github.it2281337.lastpulse.medicine;

import io.github.it2281337.lastpulse.anatomy.InjuryType;
import io.github.it2281337.lastpulse.anatomy.TissueState;
import io.github.it2281337.lastpulse.anatomy.Wound;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.github.it2281337.lastpulse.medicine.Challenge.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class ChallengeTest {
    private static TissueState injured(InjuryType type) {
        return new TissueState(90, 75, 64, 100, 25, 0, 0, List.of(new Wound(type.id(), 40)),
                List.of(), List.of(), List.of());
    }

    @Test void chooseTaskFromCurrentInjuryAndSupply() {
        var fracture = injured(InjuryType.FRACTURE);
        assertEquals(SPLINT, Challenge.kind(Remedy.SPLINT, fracture));
        assertEquals(ALIGN, Challenge.kind(Remedy.SPLINT, injured(InjuryType.DISLOCATION)));
        assertEquals(EXTRACT, Challenge.kind(Remedy.TWEEZERS, fracture));
        assertEquals(WRAP, Challenge.kind(Remedy.STERILE_BANDAGE, fracture));
        for (var item : List.of(Remedy.ANTISEPTIC, Remedy.COLD_PACK, Remedy.MEDICAL_GLUE)) {
            assertEquals(CLEAN, Challenge.kind(item, fracture));
        }
    }

    @Test void deterministicSeparatedTargetsFitBoardForEveryTask() {
        for (var kind : Challenge.Kind.values()) {
            for (long seed = -128; seed < 128; seed++) {
                var server = new Challenge(kind, seed);
                var view = new Challenge(kind, seed);
                assertTrue(server.steps() >= 3 && server.steps() <= (kind == WRAP ? 13 : 6));
                for (int i = 0; i < server.steps(); i++) {
                    assertEquals(server.x(i), view.x(i));
                    assertEquals(server.y(i), view.y(i));
                    assertTrue(server.x(i) >= 15 && server.x(i) <= 240);
                    assertTrue(server.y(i) >= 15 && server.y(i) <= 80);
                    for (int j = 0; j < i; j++) {
                        if (kind == WRAP && (i-j == 12 || i-j == 1 || i-j == 11)) continue;
                        assertTrue(Math.hypot(server.x(i) - server.x(j), server.y(i) - server.y(j))
                                > 2 * server.radius());
                    }
                }
            }
        }
    }

    @Test void everyTaskCanFinishPerfectlyWithKeyboardTravelAndShortHolds() {
        for (var kind : Challenge.Kind.values()) {
            var task = new Challenge(kind, Long.MAX_VALUE);
            int x = task.x(), y = task.y();
            int elapsed = 0;
            while (!task.done() && elapsed++ < 180) {
                x += Math.clamp(task.x() - x, -4, 4);
                y += Math.clamp(task.y() - y, -4, 4);
                task.tick(x, y, true);
            }
            assertTrue(task.done(), kind.name());
            assertTrue(elapsed >= task.steps() * task.required());
            assertEquals(100, task.quality());
            task.tick(0, 0, false);
            task.tick(1, 1, true);
            assertEquals(task.steps(), task.step());
            assertEquals(100, task.quality());
        }
    }

    @Test void wrapRequiresClosedLoopAndRejectsShortcuts() {
        for (int seed=0; seed<100; seed++) {
            var c = new Challenge(WRAP,seed);
            assertEquals(c.x(0), c.x(12));
            assertEquals(c.y(0), c.y(12));
            c.tick(c.x(),c.y(),true);
            c.tick(128,48,true);
            assertEquals(0,c.step());
            for(int i=0;i<13;i++) c.tick(c.x(),c.y(),true);
            assertTrue(c.done());
        }
    }

    @Test void transferAndAutomaticSupportHaveIndependentBoards() {
        var t=injured(InjuryType.CUT);
        assertEquals(TRANSFER,Challenge.kind(Remedy.INFUSION,t));
        assertEquals(AUTO,Challenge.kind(Remedy.CIRCULATION_SUPPORT,t));
        assertEquals(RESUSCITATION,Challenge.kind(Remedy.DEFIBRILLATOR,t));
        for(var kind:new Challenge.Kind[]{TRANSFER,EXTRACT,ALIGN}) {
            var task=new Challenge(kind,1);
            for(int i=0;i<task.required();i++) task.tick(task.x(),task.y(),true);
            task.tick(255,0,true);
            assertEquals(0,task.step());
            assertTrue(task.quality()<100);
        }
    }

    @Test void manualDialRequiresContactUntilBothSwitchesUnlock() {
        for(int seed=0;seed<32;seed++) {
            var task=new Challenge(RESUSCITATION,seed);
            assertEquals(56,task.x(1));
            assertEquals(112,task.x(0)+task.x(2));
            advance(task);
            task.tick(task.x(),task.y(),false);
            assertEquals(0,task.step());
            advance(task);
            advance(task);
            advance(task);
            task.tick(0,0,false);
            assertEquals(3,task.step());
            advance(task);
            advance(task);
            assertTrue(task.done());
        }
    }

    @Test void automaticPadsKeepTheFirstContactButRejectSkippingTheSecondDrag() {
        var task=new Challenge(AUTO,6);
        advance(task);
        task.tick(task.x(),task.y(),true);
        assertEquals(0,task.step());
        advance(task);
        task.tick(task.x()+28,task.y(),true);
        advance(task);
        assertEquals(2,task.step());
        advance(task);
        task.tick(0,0,false);
        assertEquals(2,task.step());
        advance(task);
        task.tick(task.x()-28,task.y(),true);
        advance(task);
        advance(task);
        assertTrue(task.done());
    }

    private static void advance(Challenge task) {
        for(int i=0;i<task.required();i++) task.tick(task.x(),task.y(),true);
    }

    @Test void instrumentMustTravelBetweenNodes() {
        var task=new Challenge(AMPUTATION,71);
        for(int i=0;i<task.required();i++) task.tick(task.x(),task.y(),true);
        task.tick(task.x(),task.y(),true);
        assertEquals(0,task.step());
        assertEquals(94,task.quality());
    }

    @Test void failedHoldDoesNotAdvanceAndMistakesAreRecoverable() {
        var task = new Challenge(CLEAN, 4);
        for (int tick = 1; tick < task.required(); tick++) task.tick(task.x(), task.y(), true);
        task.tick(0, 0, true);
        assertEquals(0, task.hold());
        assertEquals(0, task.step());
        assertTrue(task.quality() > 90 && task.quality() < 100);
        for (int i = 0; i < 500; i++) {
            task.tick(Integer.MAX_VALUE, Integer.MIN_VALUE, true);
            task.tick(0, 0, false);
        }
        assertEquals(0, task.step());
        assertEquals(0, task.quality());
        for (int i = 0; i < task.steps() * task.required(); i++) task.tick(task.x(), task.y(), true);
        assertTrue(task.done());
    }

    @Test void continuousGesturesResetOnReleaseAndHoldsRewardPrecision() {
        for (var kind : Challenge.Kind.values()) {
            var task = new Challenge(kind, Long.MIN_VALUE);
            for (int tick = 0; tick < task.required(); tick++) task.tick(task.x() + task.radius(), task.y(), true);
            assertEquals(1, task.step());
            if (kind != WRAP) assertTrue(task.quality() < 100);
            boolean dragging=task.continuous();
            task.tick(task.x(), task.y(), false);
            assertEquals(dragging ? 0 : 1, task.step());
            assertTrue(task.quality() >= 90);
        }
    }
}
