package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * İstemci → sunucu: "basılı tutulabilen yeteneğin tuşu bırakıldı" (LoL "basılı tut" biçimi; bkz.
 * {@link com.kuzencraft.sampiyonlar.champion.Champion#tutulabilir}).
 */
public record YetenekBirakPayload(int slot) implements CustomPacketPayload {
	public static final Type<YetenekBirakPayload> TYPE = new Type<>(Sampiyonlar.id("yetenek_birak"));
	public static final StreamCodec<ByteBuf, YetenekBirakPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, YetenekBirakPayload::slot,
			YetenekBirakPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
