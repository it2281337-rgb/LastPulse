package io.github.it2281337.lastpulse.progression;

import io.github.it2281337.lastpulse.anatomy.*;
import io.github.it2281337.lastpulse.persistence.Bodies;
import io.github.it2281337.lastpulse.mobility.Downed;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public final class Station extends Block {
    public final String key;
    Station(String key) {
        super(Properties.of().strength(2).sound(SoundType.METAL).noOcclusion());
        this.key=key;
        registerDefaultState(defaultBlockState().setValue(HorizontalDirectionalBlock.FACING,net.minecraft.core.Direction.NORTH));
    }
    @Override protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(HorizontalDirectionalBlock.FACING);
    }
    @Override public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext c) {
        return defaultBlockState().setValue(HorizontalDirectionalBlock.FACING,c.getHorizontalDirection().getOpposite());
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext ctx) {
        return key.equals("cot")?box(0,0,0,16,8,16):super.getShape(state,world,pos,ctx);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,
                                                        Player player,InteractionHand hand,BlockHitResult hit) {
        if(hand!=InteractionHand.MAIN_HAND) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if(player instanceof ServerPlayer p) operate(p,pos,stack);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        if(player instanceof ServerPlayer p)operate(p,pos,p.getMainHandItem());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    public void operate(ServerPlayer p,BlockPos pos,ItemStack held) {
        if(!p.isAlive() || p.isSpectator() || Downed.locked(p) || p.containerMenu!=p.inventoryMenu
                || held!=p.getMainHandItem() || !p.level().getBlockState(pos).is(this)
                || p.distanceToSqr(pos.getCenter())>36) return;
        var body=Bodies.get(p);
        var vitals=Bodies.vitals(p);
        Component message=Component.translatable("lastpulse.field."+key);
        switch(key) {
            case "medical_bench" -> produce(p,pos,held,FieldMedicine.item("cloth"),Items.STRING,"bandage",2);
            case "sterilizer" -> produce(p,pos,held,FieldMedicine.item("bandage"),Items.CHARCOAL,"sterile_bandage",1);
            case "laboratory" -> produce(p,pos,held,FieldMedicine.item("extract"),Items.REDSTONE,"circuit",1);
            case "scanner" -> {
                var worst=body.zones().entrySet().stream().min(java.util.Comparator.comparingInt(e->e.getValue().functionality())).orElseThrow();
                var t=worst.getValue();
                message=t.functionality()==100?Component.translatable("lastpulse.screen.clear"):
                        Component.translatable("lastpulse.field.scan",Component.translatable("lastpulse.zone."+worst.getKey().id()),t.functionality(),t.bone(),t.infection());
                FieldMedicine.signal(p,pos);
            }
            case "monitor" -> {
                message=Component.translatable("lastpulse.field.reading",Math.round(vitals.oxygen()),Math.round(vitals.pressure()),
                    String.format(java.util.Locale.ROOT,"%.2f",vitals.internal()),Math.round(vitals.clotting()));
                FieldMedicine.signal(p,pos);
            }
        }
        p.displayClientMessage(message,true);
    }
    private void produce(ServerPlayer p,BlockPos pos,ItemStack held,Item input,Item catalyst,String output,int count) {
        var other=p.getOffhandItem();
        if(!held.is(input) || !other.is(catalyst) || held==other || p.getCooldowns().isOnCooldown(input)) return;
        if(!p.isCreative()) {
            held.shrink(1);
            other.shrink(1);
        }
        p.getCooldowns().addCooldown(input,10);
        var product=new ItemStack(FieldMedicine.item(output),count);
        if(!p.getInventory().add(product)) p.drop(product,false);
        FieldMedicine.signal(p,pos);
    }
}
