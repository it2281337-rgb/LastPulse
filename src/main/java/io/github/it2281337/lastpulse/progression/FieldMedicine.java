package io.github.it2281337.lastpulse.progression;

import com.google.common.collect.ImmutableSet;
import io.github.it2281337.lastpulse.LastPulse;
import io.github.it2281337.lastpulse.anatomy.*;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;

import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.*;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.*;
import java.util.function.Supplier;

public final class FieldMedicine {
    private static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks(LastPulse.MOD_ID);
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(LastPulse.MOD_ID);
    private static final DeferredRegister<PoiType> POIS=DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE,LastPulse.MOD_ID);
    private static final DeferredRegister<VillagerProfession> JOBS=DeferredRegister.create(Registries.VILLAGER_PROFESSION,LastPulse.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(Registries.SOUND_EVENT,LastPulse.MOD_ID);
    private static final Supplier<SoundEvent> CHIME=SOUNDS.register("station",()->SoundEvent.createVariableRangeEvent(id("station")));
    static final Supplier<Block> BENCH=station("medical_bench");
    static final Supplier<Block> COT=station("cot");
    private static final Supplier<PoiType> POST=POIS.register("medic",()->new PoiType(Set.copyOf(BENCH.get().getStateDefinition().getPossibleStates()),1,1));
    public static final Supplier<VillagerProfession> MEDIC=JOBS.register("medic",()->new VillagerProfession("lastpulse:medic",
            h->h.value()==POST.get(),h->h.value()==POST.get(),ImmutableSet.of(),ImmutableSet.of(),CHIME.get()));
    public static final Supplier<Item> GUIDE=ITEMS.registerSimpleItem("field_guide",new Item.Properties().stacksTo(1));
    private static final Supplier<Block> CABINET=BLOCKS.register("cabinet",Cabinet::new);

    private static Supplier<Block> station(String key) {
        var block=BLOCKS.register(key,()->new Station(key));
        ITEMS.registerSimpleBlockItem(block);
        return block::get;
    }
    static ResourceLocation id(String key){return ResourceLocation.fromNamespaceAndPath(LastPulse.MOD_ID,key);}
    public static Item item(String key){return BuiltInRegistries.ITEM.get(id(key));}

    public static void register(IEventBus bus) {
        for(var name:List.of("sterilizer","laboratory","scanner","monitor")) station(name);
        ITEMS.registerSimpleBlockItem("cabinet",CABINET);
        ITEMS.register("first_aid_kit",()->new MedicalBag(1));
        ITEMS.register("medical_bag",()->new MedicalBag(2));
        ITEMS.registerSimpleItem("extract");
        ITEMS.registerSimpleItem("circuit");
        BLOCKS.register(bus);
        ITEMS.register(bus);
        POIS.register(bus);
        JOBS.register(bus);
        SOUNDS.register(bus);
        bus.addListener((BlockEntityTypeAddBlocksEvent e)->e.modify(BlockEntityType.BARREL,CABINET.get()));
        NeoForge.EVENT_BUS.addListener(FieldMedicine::trades);
        NeoForge.EVENT_BUS.addListener(FieldMedicine::loot);
    }

    public static void display(CreativeModeTab.Output out) {ITEMS.getEntries().forEach(i->out.accept(i.get()));}
    static void signal(ServerPlayer p,BlockPos pos) {
        p.serverLevel().playSound(null,pos,CHIME.get(),SoundSource.BLOCKS,.55f,1);
        p.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER,pos.getX()+.5,pos.getY()+1.1,pos.getZ()+.5,5,.25,.1,.25,.02);
    }

    public static BodyState rest(BodyState body) {
        var result=body;
        for(var entry:body.zones().entrySet()) {
            var t=entry.getValue();
            if(t.pain()>0 && t.wounds().isEmpty()) result=result.withZone(entry.getKey(),t.withPain(t.pain()-1));
        }
        return result;
    }

    public static boolean onCot(ServerPlayer p){return p.level().getBlockState(p.getOnPos()).is(COT.get());}

    private static void trades(VillagerTradesEvent e) {
        if(e.getType()!=MEDIC.get()) return;
        for(var offer:offers()) e.getTrades().get(offer.level).add((trader,rng)->offer.make());
    }
    public record Offer(int level,Item input,int count,Item output,int amount,int uses) {
        public MerchantOffer make(){return new MerchantOffer(new ItemCost(input,count),new ItemStack(output,amount),uses,level*5,.05f);}
    }
    public static List<Offer> offers() {
        return List.of(new Offer(1,Items.DANDELION,20,Items.EMERALD,1,6),
                new Offer(1,Items.EMERALD,1,item("bandage"),2,8),
                new Offer(2,Items.BROWN_MUSHROOM,14,Items.EMERALD,1,6),
                new Offer(2,Items.EMERALD,3,item("extract"),1,6),
                new Offer(3,Items.EMERALD,5,item("first_aid_kit"),1,3),
                new Offer(3,Items.EMERALD,3,item("sterile_bandage"),2,6),
                new Offer(4,Items.EMERALD,10,item("circuit"),1,3),
                new Offer(4,Items.EMERALD,6,item("surgical_kit"),1,3),
                new Offer(5,Items.EMERALD,18,item("medical_bag"),1,2),
                new Offer(5,Items.EMERALD,14,item("defibrillator"),1,2));
    }

    private static void loot(LootTableLoadEvent e) {
        var name=e.getName();
        if(!name.getNamespace().equals("minecraft") || !Set.of("chests/simple_dungeon","chests/abandoned_mineshaft",
                "chests/village/village_plains_house","chests/shipwreck_supply").contains(name.getPath())) return;
        e.getTable().addPool(LootPool.lootPool().name("lastpulse:field_cache")
                .when(LootItemRandomChanceCondition.randomChance(.35f))
                .add(LootItem.lootTableItem(GUIDE.get()).setWeight(3))
                .add(LootItem.lootTableItem(item("extract")).setWeight(4))
                .add(LootItem.lootTableItem(item("first_aid_kit"))).build());
    }
}
