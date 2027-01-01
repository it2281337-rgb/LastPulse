package io.github.it2281337.lastpulse.medicine;

import io.github.it2281337.lastpulse.LastPulse;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;
import java.util.function.Supplier;

public final class MedicalItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LastPulse.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, LastPulse.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, LastPulse.MOD_ID);
    private static final EnumMap<Remedy, DeferredItem<Supply>> SUPPLIES = new EnumMap<>(Remedy.class);
    private static final EnumMap<Product, DeferredItem<Supply>> PRODUCTS = new EnumMap<>(Product.class);
    static final Supplier<SoundEvent> WRAP = sound("wrap");
    static final Supplier<SoundEvent> SNAP = sound("snap");
    static final Supplier<SoundEvent> PEEL = sound("peel");
    public static final Supplier<SoundEvent> STEP = sound("step");
    public static final Supplier<SoundEvent> SLIP = sound("slip");

    static final Supplier<SoundEvent> SUCCESS = sound("surgery_success");
    static final Supplier<SoundEvent> ERROR = sound("surgery_error");

    private MedicalItems() {}

    private static final java.util.Map<net.minecraft.tags.TagKey<Item>,Remedy> ALIASES=new java.util.HashMap<>();
    static {
        for(var r:Remedy.values()) ALIASES.put(io.github.it2281337.lastpulse.api.LastPulseApi.supply(r),r);
    }
    public static Remedy remedy(ItemStack stack) {
        if(stack.isEmpty()) return null;
        if(stack.getItem() instanceof Supply item) return item.remedy;
        if(stack.has(net.minecraft.core.component.DataComponents.CONTAINER)
                || stack.has(net.minecraft.core.component.DataComponents.BUNDLE_CONTENTS)) return null;
        return stack.getTags().map(ALIASES::get).filter(java.util.Objects::nonNull)
                .filter(r->(r==Remedy.TWEEZERS)==stack.isDamageableItem())
                .min(java.util.Comparator.naturalOrder()).orElse(null);
    }

    public static Product product(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof Supply item ? item.product : null;
    }

    public static String supplyId(ItemStack stack) {
        var product = product(stack);
        var remedy = remedy(stack);
        if(product!=null) return product.id();
        if(remedy==null) return null;
        if(stack.getItem() instanceof Supply) return remedy.id();
        var key=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem())+"#"+remedy.id();
        return key.length()<=192?key:null;
    }

    private static Supplier<SoundEvent> sound(String id) {
        return SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(LastPulse.MOD_ID, id)));
    }

    public static void register(IEventBus bus) {
        for (Remedy remedy : Remedy.values()) {
            var props = new Item.Properties();
            if (remedy == Remedy.TWEEZERS) props.durability(32);
            else props.stacksTo(16);
            SUPPLIES.put(remedy, ITEMS.registerItem(remedy.id(), p -> new Supply(p, remedy, null), props));
        }
        for (Product product : Product.values()) {
            PRODUCTS.put(product, ITEMS.registerItem(product.id(), p -> new Supply(p, null, product),
                    new Item.Properties().stacksTo(16)));
        }
        TABS.register("medicine", () -> CreativeModeTab.builder()
                .title(Component.translatable("lastpulse.tab"))
                .icon(() -> SUPPLIES.get(Remedy.STERILE_BANDAGE).get().getDefaultInstance())
                .displayItems((params, out) -> {
                    SUPPLIES.values().forEach(item -> out.accept(item.get()));
                    PRODUCTS.values().forEach(item -> out.accept(item.get()));
                    io.github.it2281337.lastpulse.progression.FieldMedicine.display(out);
                })
                .build());
        ITEMS.register(bus);
        TABS.register(bus);
        SOUNDS.register(bus);
    }

    static final class Supply extends Item {
        final Remedy remedy;

        final Product product;
        Supply(Properties props, Remedy remedy, Product product) {
            super(props);
            this.remedy = remedy;
            this.product = product;
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer server) Treatment.use(server, hand);
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
        }

        @Override public void appendHoverText(ItemStack stack, TooltipContext context,
                                             List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable(getDescriptionId() + ".hint").withStyle(ChatFormatting.AQUA));
            lines.add(Component.translatable(remedy != null && remedy.requiresBoard()
                    ? "lastpulse.care.advancedMenu" : product == null ? "lastpulse.controls" : "lastpulse.product.controls")
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
