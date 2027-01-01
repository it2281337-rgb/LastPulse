package io.github.it2281337.lastpulse.progression;

import io.github.it2281337.lastpulse.medicine.MedicalItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import java.util.*;

public final class MedicalBag extends Item {
    private final int rows;
    MedicalBag(int rows) {
        super(new Properties().stacksTo(1).component(DataComponents.CONTAINER,ItemContainerContents.EMPTY));
        this.rows=rows;
    }
    @Override public boolean canFitInsideContainerItems() { return false; }

    static boolean accepts(ItemStack stack) {
        return !stack.isEmpty() && !(stack.getItem() instanceof MedicalBag) && MedicalItems.supplyId(stack)!=null && !stack.has(DataComponents.CONTAINER)
                && !stack.has(DataComponents.BUNDLE_CONTENTS) && stack.getCount()<=stack.getMaxStackSize();
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        var bag=player.getItemInHand(hand);
        if(player instanceof ServerPlayer p) {
            if(p.containerMenu!=p.inventoryMenu || bag.getCount()!=1 || p.isSpectator())
                return InteractionResultHolder.fail(bag);
            var contents=bag.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY);
            var stored=contents.stream().toList();
            if(stored.size()>rows*9)
                return InteractionResultHolder.fail(bag);
            var inventory=new SimpleContainer(rows*9);
            contents.copyInto(inventory.getItems());
            boolean recover=stored.stream().anyMatch(s->!s.isEmpty()&&!accepts(s));
            if(recover) p.displayClientMessage(Component.translatable("lastpulse.field.recover"),true);
            if(p.isShiftKeyDown() && !recover) {
                var sorted=stored.stream().filter(s->!s.isEmpty()).sorted(Comparator.comparing(MedicalItems::supplyId)).toList();
                inventory.clearContent();
                for(var s:sorted) inventory.addItem(s.copy());
                bag.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(inventory.getItems()));
                p.displayClientMessage(Component.translatable("lastpulse.field.sorted",sorted.size()),true);
            } else {
                p.openMenu(new SimpleMenuProvider((id,inv,user)->new BagMenu(id,p,hand,bag,inventory,rows),bag.getHoverName()));
            }
            FieldMedicine.signal(p,p.blockPosition());
        }
        return InteractionResultHolder.sidedSuccess(bag,level.isClientSide);
    }

    // One session owns the original unstackable item. Commit every server click,
    // never copy cached contents into another item on close.
    static final class BagMenu extends ChestMenu {
        private final ServerPlayer owner;
        private final InteractionHand hand;
        private final ItemStack bag;
        private ItemContainerContents revision;

        BagMenu(int id,ServerPlayer owner,InteractionHand hand,ItemStack bag,SimpleContainer box,int rows) {
            super(rows==1?MenuType.GENERIC_9x1:MenuType.GENERIC_9x2,id,owner.getInventory(),box,rows);
            this.owner=owner;
            this.hand=hand;
            this.bag=bag;
            revision=bag.get(DataComponents.CONTAINER);
            for(int i=0;i<rows*9;i++) {
                Slot old=slots.get(i);
                Slot slot=new Slot(box,i,old.x,old.y) {
                    @Override public boolean mayPlace(ItemStack stack) {return accepts(stack);}
                };
                slot.index=i;
                slots.set(i,slot);
            }
        }

        @Override public boolean stillValid(Player p) {
            return p==owner && p.isAlive() && p.getItemInHand(hand)==bag && bag.getCount()==1
                    && bag.get(DataComponents.CONTAINER)==revision && super.stillValid(p);
        }

        @Override public void clicked(int id,int button,ClickType type,Player p) {
            if(!stillValid(p) || p.containerMenu!=this || type==ClickType.SWAP || type==ClickType.CLONE
                    || type==ClickType.PICKUP_ALL || type==ClickType.QUICK_CRAFT
                    || (id>=0 && id<slots.size() && getSlot(id).getItem()==bag)) {
                sendAllDataToRemote();
                return;
            }
            super.clicked(id,button,type,p);
            if(stillValid(p)) {
                revision=ItemContainerContents.fromItems(((SimpleContainer)getContainer()).getItems());
                bag.set(DataComponents.CONTAINER,revision);
            }
        }
        @Override public ItemStack quickMoveStack(Player p,int id) {
            if(!stillValid(p) || id<0 || id>=slots.size() || (id>=getContainer().getContainerSize() && !accepts(getSlot(id).getItem()))) return ItemStack.EMPTY;
            return super.quickMoveStack(p,id);
        }
    }
}
