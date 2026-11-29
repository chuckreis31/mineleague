package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci (Ar-Ge 13 §3): op {@code /vadi yerlestir} yazınca istemci kalıp (önizleme) modunu açar ({@code ac} = true)
 * ya da kapatır. Kalıbın boyu {@code mac.yerlesim.VadiYerlesimi#YEREL_ALAN}'dan okunur.
 */
public record KalipAcPayload(boolean ac) implements CustomPacketPayload {
	public static final Type<KalipAcPayload> TYPE = new Type<>(Sampiyonlar.id("kalip_ac"));
	public static final StreamCodec<ByteBuf, KalipAcPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, KalipAcPayload::ac, KalipAcPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
