package dev.stickcraft.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.UUID;

/** The name under an icon, and whose desktop it is on. Where the file is stays on that computer. */
public record FileRef(String name, UUID owner) {
    public static final Codec<FileRef> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.string(0, 64).fieldOf("name").forGetter(FileRef::name), UUIDUtil.CODEC.fieldOf("owner").forGetter(FileRef::owner)).apply(i, FileRef::new));
    public static final StreamCodec<ByteBuf, FileRef> STREAM = StreamCodec.composite(ByteBufCodecs.stringUtf8(64), FileRef::name, UUIDUtil.STREAM_CODEC, FileRef::owner, FileRef::new);
}
