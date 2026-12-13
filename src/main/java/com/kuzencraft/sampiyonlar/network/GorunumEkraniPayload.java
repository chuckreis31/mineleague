package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Sunucu → istemci: görünüm ayar ekranını aç ({@code /mineleague gorunum}; ayarların kendisi yalnız istemcide). */
public record GorunumEkraniPayload() implements CustomPacketPayload {
	public static final GorunumEkraniPayload INSTANCE = new GorunumEkraniPayload();
	public static final Type<GorunumEkraniPayload> TYPE = new Type<>(Sampiyonlar.id("gorunum_ekrani"));
	public static final StreamCodec<ByteBuf, GorunumEkraniPayload> CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
