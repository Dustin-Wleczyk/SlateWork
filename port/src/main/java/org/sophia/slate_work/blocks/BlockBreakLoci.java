package org.sophia.slate_work.blocks;

import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota;
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughArgs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import java.util.List;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.sophia.slate_work.casting.actions.ExtractorProgram;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;

public final class BlockBreakLoci extends MountedLocus implements EntityBlock {
    private static final VoxelShape FLOOR = Shapes.or(box(0, 0, 0, 16, 4, 16), box(3, 3, 3, 13, 9, 13));
    private static final VoxelShape CEILING = Shapes.or(box(0, 12, 0, 16, 16, 16), box(3, 7, 3, 13, 13, 13));
    private static final VoxelShape EAST = Shapes.or(box(0, 0, 0, 4, 16, 16), box(7, 3, 3, 9, 13, 13));
    private static final VoxelShape WEST = Shapes.or(box(12, 0, 0, 16, 16, 16), box(7, 3, 3, 13, 13, 13));
    private static final VoxelShape NORTH = Shapes.or(box(0, 0, 12, 16, 16, 16), box(3, 3, 7, 13, 13, 13));
    private static final VoxelShape SOUTH = Shapes.or(box(0, 0, 0, 16, 16, 4), box(3, 3, 3, 13, 13, 9));

    public BlockBreakLoci(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BlockBreakLociEntity(pos, state);
    }

    @Override
    public ControlFlow acceptControlFlow(CastingImage image, CircleCastEnv env, Direction incoming,
            BlockPos pos, BlockState state, ServerLevel world) {
        var stack = image.getStack();
        if (stack.isEmpty()) {
            fakeThrowMishap(pos, state, image, env, new MishapNotEnoughArgs(1, 0));
            return new ControlFlow.Stop();
        }
        if (!(stack.getLast() instanceof ListIota filter)) {
            fakeThrowMishap(pos, state, image, env, MishapInvalidIota.ofType(stack.getLast(), 0, "list"));
            return new ControlFlow.Stop();
        }
        if (!(world.getBlockEntity(pos) instanceof BlockBreakLociEntity extractor)) return new ControlFlow.Stop();

        var result = ExtractorProgram.INSTANCE.run(this, env, image, filter, extractor, state);
        if (result == null) return new ControlFlow.Stop();
        var center = Vec3.atCenterOf(pos);
        world.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.25f, 0.6f);
        world.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        return continueFrom(result, incoming, pos, state, world);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder context) {
        var drops = super.getDrops(state, context);
        if (context.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof BlockBreakLociEntity extractor) {
            for (var drop : drops) {
                if (drop.is(asItem())) drop.set(DataComponents.ENCHANTMENTS, extractor.enchantments());
            }
        }
        return drops;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case UP -> FLOOR;
            case DOWN -> CEILING;
            case EAST -> EAST;
            case WEST -> WEST;
            case NORTH -> NORTH;
            case SOUTH -> SOUTH;
        };
    }
}
