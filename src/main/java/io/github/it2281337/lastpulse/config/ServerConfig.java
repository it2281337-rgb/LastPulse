package io.github.it2281337.lastpulse.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import io.github.it2281337.lastpulse.physiology.Rates;
import io.github.it2281337.lastpulse.pharmacology.Rules;

public final class ServerConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue COOP, DEBUG_ENABLED;
    public static final ModConfigSpec.IntValue DEBUG_LEVEL;
    public static final ModConfigSpec.DoubleValue INJURY_SEVERITY;
    private static final ModConfigSpec.DoubleValue BLEEDING, CLOTTING, RECOVERY, HYPOXIA, STRESS;
    private static final ModConfigSpec.EnumValue<DifficultyProfile> PROFILE;
    private static final ModConfigSpec.DoubleValue INFECTION, CUSTOM_SEVERITY, CUSTOM_RECOVERY, CUSTOM_RISK;
    private static double custom(ModConfigSpec.DoubleValue value) {
        return PROFILE.get()==DifficultyProfile.CUSTOM?value.get():1;
    }
    private static final ModConfigSpec.BooleanValue OVERDOSE, TOLERANCE, WITHDRAWAL;

    public static final ModConfigSpec.BooleanValue SEVERE_STATES, FAINTING, AMPUTATIONS;

    public static Rules rules() {
        return PROFILE.get().rules(INFECTION.get()*custom(CUSTOM_RISK), OVERDOSE.get(), TOLERANCE.get(), WITHDRAWAL.get());
    }

    public static double severity() {
        return PROFILE.get().severity * INJURY_SEVERITY.get()*custom(CUSTOM_SEVERITY);
    }

    public static Rates rates() {
        return new Rates(BLEEDING.get(), CLOTTING.get(), RECOVERY.get()*PROFILE.get().recovery*custom(CUSTOM_RECOVERY), HYPOXIA.get(), STRESS.get());
    }

    static {
        var builder = new ModConfigSpec.Builder();
        COOP = builder.translation("lastpulse.configuration.coop").define("coop",true);
        DEBUG_ENABLED = builder.translation("lastpulse.configuration.debugEnabled").define("debugEnabled", true);
        DEBUG_LEVEL = builder.translation("lastpulse.configuration.debugLevel").defineInRange("debugLevel", 2, 2, 4);
        INJURY_SEVERITY = builder.translation("lastpulse.configuration.injurySeverity")
                .defineInRange("injurySeverity", 1.0, 0.25, 2.0);
        BLEEDING = builder.translation("lastpulse.configuration.bleeding").defineInRange("bleeding", 1.0, 0.25, 4.0);
        CLOTTING = builder.translation("lastpulse.configuration.clotting").defineInRange("clotting", 1.0, 0.25, 4.0);
        RECOVERY = builder.translation("lastpulse.configuration.recovery").defineInRange("recovery", 1.0, 0.25, 4.0);
        HYPOXIA = builder.translation("lastpulse.configuration.hypoxia").defineInRange("hypoxia", 1.0, 0.25, 4.0);
        STRESS = builder.translation("lastpulse.configuration.stress").defineInRange("stress", 1.0, 0.25, 4.0);
        PROFILE = builder.translation("lastpulse.configuration.profile").defineEnum("profile", DifficultyProfile.STANDARD);
        CUSTOM_SEVERITY=builder.translation("lastpulse.configuration.customSeverity").defineInRange("customSeverity",1.0,0.5,1.5);
        CUSTOM_RECOVERY=builder.translation("lastpulse.configuration.customRecovery").defineInRange("customRecovery",1.0,0.25,4.0);
        CUSTOM_RISK=builder.translation("lastpulse.configuration.customRisk").defineInRange("customRisk",1.0,0.0,4.0);
        INFECTION = builder.translation("lastpulse.configuration.infectionRisk").defineInRange("infectionRisk",1.0,0.0,4.0);
        OVERDOSE = builder.translation("lastpulse.configuration.overdose").define("overdose",true);
        TOLERANCE = builder.translation("lastpulse.configuration.tolerance").define("tolerance",true);
        WITHDRAWAL = builder.translation("lastpulse.configuration.withdrawal").define("withdrawal",true);
        SEVERE_STATES = builder.translation("lastpulse.configuration.severeStates").define("severeStates", true);
        FAINTING = builder.translation("lastpulse.configuration.fainting").define("fainting", true);
        AMPUTATIONS = builder.translation("lastpulse.configuration.amputations").define("amputations", true);
        SPEC = builder.build();
    }

    private ServerConfig() {}
}
