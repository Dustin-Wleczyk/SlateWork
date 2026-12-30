package org.sophia.slate_work.blocks.entities;

import at.petrak.hexcasting.api.block.HexBlockEntity;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.sophia.slate_work.SlateWork;

public final class SaveLociEntity extends HexBlockEntity {
    private CastingImage saved = new CastingImage();

    public SaveLociEntity(BlockPos pos, BlockState state) {
        super(SlateWork.MAINFRAME_ENTITY.get(), pos, state);
    }

    public CastingImage saved() { return saved; }

    public CastingImage swap(CastingImage incoming) {
        var previous = saved;
        saved = incoming;
        sync();
        return previous;
    }

    @Override protected void loadModData(ValueInput input) {
        saved = input.read("save", CastingImage.getCODEC()).orElseGet(CastingImage::new);
    }

    @Override protected void saveModData(ValueOutput output) {
        output.store("save", CastingImage.getCODEC(), saved);
    }
}
