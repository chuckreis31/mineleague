package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * İstemci → sunucu: ping (LoL'deki gibi). Sunucu doğrular ({@code mac.Pingler}) ve yalnız takım arkadaşlarına yollar.
 * @param tur   ping türü ({@code Pingler.GENEL ... TOTEM}; SALDIR'ı sunucu hedefe göre kendisi seçer)
 * @param hedef işaretlenen varlığın kimliği (yoksa -1)
 */
public record PingPayload(int tur, double x, double y, double z, int hedef) implements CustomPacketPayload {
	public static final Type<PingPayload> TYPE = new Type<>(Sampiyonlar.id("ping"));
	public static final StreamCodec<ByteBuf, PingPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, PingPayload::tur,
			ByteBufCodecs.DOUBLE, PingPayload::x,
			ByteBufCodecs.DOUBLE, PingPayload::y,
			ByteBufCodecs.DOUBLE, PingPayload::z,
			ByteBufCodecs.VAR_INT, PingPayload::hedef,
			PingPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
