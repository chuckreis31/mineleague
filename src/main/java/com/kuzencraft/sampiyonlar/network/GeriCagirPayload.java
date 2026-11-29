package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** İstemci → sunucu: geri çağırmayı (B) başlat. */
public record GeriCagirPayload() implements CustomPacketPayload {
	public static final GeriCagirPayload INSTANCE = new GeriCagirPayload();
	public static final Type<GeriCagirPayload> TYPE = new Type<>(Sampiyonlar.id("geri_cagir"));
	public static final StreamCodec<ByteBuf, GeriCagirPayload> CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
