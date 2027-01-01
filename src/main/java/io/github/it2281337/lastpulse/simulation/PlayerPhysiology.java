package io.github.it2281337.lastpulse.simulation;

import io.github.it2281337.lastpulse.LastPulse;
import io.github.it2281337.lastpulse.integration.LegendarySurvival;
import io.github.it2281337.lastpulse.physiology.Survival;
import io.github.it2281337.lastpulse.config.ServerConfig;
import io.github.it2281337.lastpulse.infection.Infection;
import net.minecraft.world.level.block.Blocks;
import io.github.it2281337.lastpulse.network.BodyNetwork;
import io.github.it2281337.lastpulse.persistence.Bodies;
import io.github.it2281337.lastpulse.physiology.Physiology;
import io.github.it2281337.lastpulse.physiology.Vitals;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingUseTotemEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Locale;

public final class PlayerPhysiology {
    public static final ResourceKey<DamageType> COLLAPSE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(LastPulse.MOD_ID, "collapse"));

    private PlayerPhysiology() {}

    public static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(PlayerPhysiology::tick);
        bus.addListener(EventPriority.LOWEST, PlayerPhysiology::heal);
        bus.addListener(EventPriority.LOWEST, PlayerPhysiology::totem);
    }

    private static boolean active(ServerPlayer p) {
        return !(p instanceof FakePlayer) && !p.isCreative() && !p.isSpectator()
                && p.serverLevel().getServer().isSameThread() && !Bodies.readOnly(p);
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.isAlive() || !active(p)) return;
        long tick = p.level().getGameTime();
        if (tick % 5 != 0) return;
        boolean resting = p.isSleeping() || (p.onGround() && !p.isPassenger()
                && !p.isSprinting() && p.getKnownMovement().horizontalDistanceSqr() < 0.0004
                && p.getLastHurtByMobTimestamp() + 100 < p.tickCount && p.hurtTime == 0);
        boolean drowning = p.isUnderWater() && p.getAirSupply() <= 0 && !p.hasEffect(MobEffects.WATER_BREATHING);
        var patient = Bodies.patient(p);
        var before = patient.vitals();
        var body = patient.body();
        var condition = patient.condition();
        var rules = ServerConfig.rules();
        if (tick % 20 == 0) {
            if(resting && io.github.it2281337.lastpulse.progression.FieldMedicine.onCot(p))
                body=io.github.it2281337.lastpulse.progression.FieldMedicine.rest(body);
            var surface = p.level().getBlockState(p.getOnPos());
            boolean dirty = p.onGround() && (surface.is(Blocks.MUD) || surface.is(Blocks.SOUL_SAND)
                    || surface.is(Blocks.MUDDY_MANGROVE_ROOTS) || surface.is(Blocks.MYCELIUM));
            var spread = Infection.step(body, condition.decay(rules), rules, dirty,
                    !dirty && p.isInWater() && !drowning, tick);
            condition = spread.condition();
            body = spread.body();
        }
        var modifiers=new io.github.it2281337.lastpulse.api.LastPulseApi.ModifyRates(p,ServerConfig.rates());
        NeoForge.EVENT_BUS.post(modifiers);
        var result = Physiology.step(body, before, p.getFoodData().getFoodLevel() >= 14,
                resting, drowning, tick, modifiers.rates(), condition, rules,
                ServerConfig.SEVERE_STATES.get(), ServerConfig.FAINTING.get(),
                LegendarySurvival.read(p).orElse(Survival.NEUTRAL));
        var resolved = io.github.it2281337.lastpulse.medicine.Surgery.respond(
                new io.github.it2281337.lastpulse.physiology.PatientState(result.body(), result.vitals(), condition), tick);
        Vitals next = resolved.vitals();
        Bodies.update(p, resolved.body(), next, condition);
        boolean transition = PhysiologyTransition.changed(before, next);
        if (transition) NeoForge.EVENT_BUS.post(new PhysiologyTransition(p, before, next));
        if (transition || tick % 20 == 0) BodyNetwork.vitalsChanged(p);
        if (before.phase() != next.phase() && next.phase() == Vitals.Phase.STABLE) {
            p.displayClientMessage(phaseName(next), true);
        }
        // Use the ordinary hurt -> totem -> death path. Never set HP or call die directly.
        if (next.fatal() && (!before.fatal() || tick % 20 == 0)) {
            var type = p.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(COLLAPSE);
            p.hurt(new DamageSource(type), p.getMaxHealth() + p.getAbsorptionAmount() + 1);
        }
    }

    public static Component phaseName(Vitals v) {
        return Component.translatable("lastpulse.phase." +
                (v.severeShock() ? "severeShock" : v.phase().name().toLowerCase(Locale.ROOT)));
    }

    private static void heal(LivingHealEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !active(p)) return;
        event.setAmount(allowedHealing(p.getHealth(), p.getMaxHealth(), event.getAmount(), Bodies.vitals(p)));
    }

    static float allowedHealing(float hp, float maximum, float amount, Vitals v) {
        if (!Float.isFinite(amount) || !Float.isFinite(hp) || !Float.isFinite(maximum) || hp <= 0) return 0;
        return (float) Math.clamp(maximum * v.healthFraction() - hp, 0, Math.max(0, amount));
    }

    private static void totem(LivingUseTotemEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !active(p)) return;
        var before = Bodies.vitals(p);
        var after = before.afterTotem();
        Bodies.update(p, Bodies.get(p), after);
        if (PhysiologyTransition.changed(before, after)) {
            NeoForge.EVENT_BUS.post(new PhysiologyTransition(p, before, after));
        }
        BodyNetwork.vitalsChanged(p);
    }
}
