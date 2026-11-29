package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Sunucu → istemci: şampiyon seçim ekranını aç. */
public record EkranAcPayload() implements CustomPacketPayload {
	public static final EkranAcPayload INSTANCE = new EkranAcPayload();
	public static final Type<EkranAcPayload> TYPE = new Type<>(Sampiyonlar.id("ekran_ac"));
	public static final StreamCodec<ByteBuf, EkranAcPayload> CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
