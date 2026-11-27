package com.sqdecor.network;

import java.util.List;

import com.sqdecor.SQDecor;
import com.sqdecor.block.entity.DigitalSignBlockEntity;
import com.sqdecor.block.sign.DigitalSignBlock;
import com.sqdecor.registry.ModSounds;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record DigitalSignPayload(BlockPos pos, List<String> lines, int rgb) implements CustomPacketPayload {

    public static final Type<DigitalSignPayload> TYPE = new Type<>(SQDecor.id("digital_sign"));

    public static final StreamCodec<ByteBuf, DigitalSignPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, DigitalSignPayload::pos,
            ByteBufCodecs.stringUtf8(DigitalSignBlockEntity.MAX_LINE * 4)
                    .apply(ByteBufCodecs.list(DigitalSignBlockEntity.LINES)), DigitalSignPayload::lines,
            ByteBufCodecs.INT, DigitalSignPayload::rgb,
            DigitalSignPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DigitalSignPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            Level level = player.level();
            BlockPos pos = payload.pos();
            if (!level.isLoaded(pos) || !player.canInteractWithBlock(pos, 4.0) || !player.mayBuild()) return;
            if (!(level.getBlockState(pos).getBlock() instanceof DigitalSignBlock)) return;
            if (level.getBlockEntity(pos) instanceof DigitalSignBlockEntity be) {
                be.set(payload.lines(), payload.rgb());
                ModSounds.play(level, pos, ModSounds.MARQUEE, 0.4f);
            }
        });
    }
}
