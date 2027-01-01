package io.github.it2281337.lastpulse.medicine;

import io.github.it2281337.lastpulse.anatomy.BodyState;
import io.github.it2281337.lastpulse.infection.Infection;
import io.github.it2281337.lastpulse.pharmacology.Condition;
import io.github.it2281337.lastpulse.pharmacology.Rules;
import io.github.it2281337.lastpulse.pharmacology.Substance;

/** Whole-player items share the same timed inventory checks as local supplies. */
public enum Product {
    SOAP(null), VELIN(Substance.VELIN), SEPTARA(Substance.SEPTARA), VENEX(Substance.VENEX),
    COAGEL(Substance.COAGEL), IMPULS(Substance.IMPULS), SOMNIL(Substance.SOMNIL), REVITA(Substance.REVITA);

    public final Substance substance;
    Product(Substance substance) { this.substance=substance; }
    public String id() { return substance==null ? "soap" : substance.id(); }

    public record Result(BodyState body, Condition condition) {
        public boolean changed(BodyState old,Condition previous) {
            return !body.equals(old) || !condition.equals(previous);
        }
    }

    public Result apply(BodyState body,Condition prior,Rules rules) {
        if(this==SOAP) {
            var clean=Infection.wash(body,prior);
            return new Result(clean.body(),clean.condition());
        }
        if(prior.get(substance).level()>=100) return new Result(body,prior);
        return new Result(body,prior.dose(substance,rules));
    }
}
