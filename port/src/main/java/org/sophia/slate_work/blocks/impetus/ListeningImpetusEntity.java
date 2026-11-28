package org.sophia.slate_work.blocks.impetus;

import at.petrak.hexcasting.api.casting.circles.BlockEntityAbstractImpetus;
import at.petrak.hexcasting.api.casting.iota.EntityIota;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota;
import at.petrak.hexcasting.api.utils.TreeList;
import com.mojang.datafixers.util.Pair;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;
import org.sophia.slate_work.SlateWork;
import ram.talia.moreiotas.api.casting.iota.StringIota;

import java.util.List;

public final class ListeningImpetusEntity extends BlockEntityAbstractImpetus {
    public static final int RADIUS = 16;
    public static final String DEFAULT =
        "Hi! You just found out about the default Listening Impetus string. If you send this exact one, it will be triggered. This was a bug, but I kept it because it was funny";

    private String moniker = DEFAULT;

    public ListeningImpetusEntity(BlockPos pos, BlockState state) {
        super(SlateWork.LISTENING_ENTITY.get(), pos, state);
    }

    public String moniker() { return moniker; }

    public void bind(String text) {
        if (!text.isBlank() && !moniker.equals(text)) {
            moniker = text;
            sync();
        }
    }

    @Override
    public void startExecution(@Nullable ServerPlayer player) {
        // A normal right click has no speaker or message to put on the stack.
    }

    boolean hear(ServerPlayer sender, String message, boolean hextended) {
        if (getExecutionState() != null) return false;
        String contents = message.substring(moniker.length()).stripLeading();
        StringIota payload;
        try {
            payload = StringIota.make(contents.isBlank() ? " " : contents);
        } catch (MishapInvalidIota oversized) {
            return false;
        }
        super.startExecution(null);
        var wave = getExecutionState();
        if (wave == null) return true;

        var image = wave.currentImage.withComponent(SlateWork.LISTENING_SPEAKER.get(), sender.getUUID());
        if (hextended) image = image.withComponent(SlateWork.WHISPER_EXTENDED.get(), true);
        var stack = TreeList.<Iota>empty().appended(payload).appended(new EntityIota(sender));
        wave.currentImage = image.copy(stack, image.getParenCount(), image.getParenthesized(),
            image.getEscapeNext(), image.getSimulateNext(), image.getOpsConsumed(), image.getComponents());
        sync();
        return true;
    }

    @Override
    protected void loadModData(ValueInput input) {
        super.loadModData(input);
        var saved = input.getStringOr("string_listen", DEFAULT);
        moniker = saved.isBlank() ? DEFAULT : saved;
    }

    @Override
    protected void saveModData(ValueOutput output) {
        super.saveModData(output);
        output.putString("string_listen", moniker);
    }

    @Override
    public void applyScryingLensOverlay(List<Pair<ItemStack, Component>> lines, BlockState state, BlockPos pos,
                                       Player observer, Level world, Direction hitFace) {
        super.applyScryingLensOverlay(lines, state, pos, observer, world, hitFace);
        var text = moniker.equals(DEFAULT)
            ? Component.translatable("slate_work.scrying.impetus.listening.unbound")
            : Component.translatable("slate_work.scrying.impetus.listening.bound")
                .append(Component.literal(" " + moniker).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        lines.add(Pair.of(new ItemStack(Items.NAME_TAG), text));
    }
}
