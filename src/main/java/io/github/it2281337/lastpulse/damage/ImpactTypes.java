package io.github.it2281337.lastpulse.damage;

import io.github.it2281337.lastpulse.LastPulse;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;

import java.util.function.Predicate;

final class ImpactTypes {
    static final TagKey<DamageType> IGNORED = tag("ignored");
    private static final TagKey<DamageType> MELEE = tag("melee");
    private static final TagKey<DamageType> POISON = tag("poison");
    private static final TagKey<DamageType> ARROW = tag("arrow");
    private static final TagKey<DamageType> PUNCTURE = tag("puncture");
    private static final TagKey<DamageType> CRUSH = tag("crush");
    private static final TagKey<DamageType> BLUNT = tag("blunt");
    private static final TagKey<EntityType<?>> BITING = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(LastPulse.MOD_ID, "biting"));

    private ImpactTypes() {}

    private static TagKey<DamageType> tag(String id) {
        return TagKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(LastPulse.MOD_ID, id));
    }

    private static final java.util.Map<TagKey<DamageType>,HitKind> CUSTOM=new java.util.LinkedHashMap<>();
    static {
        for(var kind:HitKind.values()) CUSTOM.put(io.github.it2281337.lastpulse.api.LastPulseApi.damage(kind),kind);
    }

    static HitKind of(DamageSource source) {
        for(var entry:CUSTOM.entrySet()) if(source.is(entry.getKey())) return entry.getValue();
        var weapon = source.getWeaponItem();
        boolean blade = weapon != null && (weapon.is(ItemTags.SWORDS) || weapon.is(ItemTags.AXES));
        var attacker = source.getEntity();
        return classify(source::is, blade, attacker != null && attacker.getType().is(BITING));
    }

    static HitKind classify(Predicate<TagKey<DamageType>> matches, boolean blade, boolean bites) {
        if (matches.test(POISON)) return HitKind.POISON;
        if (matches.test(ARROW)) return HitKind.ARROW;
        if (matches.test(PUNCTURE)) return HitKind.PUNCTURE;
        if (matches.test(CRUSH)) return HitKind.CRUSH;
        if (matches.test(DamageTypeTags.IS_EXPLOSION)) return HitKind.EXPLOSION;
        if (matches.test(DamageTypeTags.IS_FIRE) || matches.test(DamageTypeTags.IS_LIGHTNING)) return HitKind.FIRE;
        if (matches.test(DamageTypeTags.IS_FREEZING)) return HitKind.FROST;
        if (matches.test(DamageTypeTags.IS_FALL)) return HitKind.FALL;
        if (matches.test(MELEE)) {
            if (blade) return HitKind.CUT;
            return bites ? HitKind.TEAR : HitKind.BLUNT;
        }
        if (matches.test(BLUNT)) return HitKind.BLUNT;
        if (matches.test(DamageTypeTags.IS_PROJECTILE)) return HitKind.PUNCTURE;
        return HitKind.UNKNOWN;
    }
}
