package io.github.it2281337.lastpulse.medicine;

import io.github.it2281337.lastpulse.anatomy.ZoneId;
import io.github.it2281337.lastpulse.pharmacology.Rules;
import io.github.it2281337.lastpulse.physiology.PatientState;

/** Evaluates a procedure against the current patient, without consuming supplies. */
record Procedure(ZoneId zone, Remedy remedy, Product product) {
    PatientState apply(PatientState patient, Rules rules) {
        return apply(patient, rules, true);
    }

    PatientState apply(PatientState patient, Rules rules, boolean amputations) {
        return apply(patient,rules,amputations,false);
    }

    PatientState apply(PatientState patient, Rules rules, boolean amputations, boolean assisted) {
        if (remedy != null && remedy.isAdvanced()) return Surgery.apply(patient, zone, remedy, amputations, assisted);
        if (product != null) {
            var result = product.apply(patient.body(), patient.condition(), rules);
            return new PatientState(result.body(), patient.vitals(), result.condition());
        }
        var before = patient.body().zones().get(zone);
        var after = remedy == null ? Care.remove(zone, before) : Care.apply(remedy, zone, before);
        return before.equals(after) ? patient
                : new PatientState(patient.body().withZone(zone, after), patient.vitals(), patient.condition());
    }
}
