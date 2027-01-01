package io.github.it2281337.lastpulse.progression;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

final class Cabinet extends BarrelBlock {
    Cabinet() {super(Properties.ofFullCopy(Blocks.BARREL));}

    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player p,BlockHitResult hit) {
        if(!level.isClientSide && level.getBlockEntity(pos) instanceof BarrelBlockEntity cabinet)
            p.openMenu(new SimpleMenuProvider(cabinet::createMenu,cabinet.hasCustomName()?cabinet.getDisplayName():getName()));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
