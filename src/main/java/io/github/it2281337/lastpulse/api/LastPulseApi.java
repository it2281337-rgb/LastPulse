package io.github.it2281337.lastpulse.api;

import io.github.it2281337.lastpulse.damage.HitKind;
import io.github.it2281337.lastpulse.medicine.Remedy;
import io.github.it2281337.lastpulse.physiology.Rates;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.Event;
import java.util.Locale;
import java.util.Objects;

/** Public integration points. Data pack tags reload with the Minecraft registries. */
public final class LastPulseApi {
    private LastPulseApi() {}

    public static TagKey<DamageType> damage(HitKind kind) {
        return TagKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath(
                "lastpulse","impact/"+kind.name().toLowerCase(Locale.ROOT)));
    }

    public static TagKey<Item> supply(Remedy remedy) {
        return TagKey.create(Registries.ITEM,ResourceLocation.fromNamespaceAndPath(
                "lastpulse","supply/"+remedy.id()));
    }

    /** Posted on the NeoForge game bus before each server physiology step. */
    public static final class ModifyRates extends Event {
        private final ServerPlayer player;
        private Rates rates;
        public ModifyRates(ServerPlayer player,Rates rates) {
            this.player=Objects.requireNonNull(player);
            this.rates=Objects.requireNonNull(rates);
        }
        public ServerPlayer player() { return player; }
        public Rates rates() { return rates; }
        public void setRates(Rates value) { rates=Objects.requireNonNull(value); }
    }
}
