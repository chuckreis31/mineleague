package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci (Ar-Ge 13 §3): op {@code /vadi yerlestir} yazınca istemci kalıp (önizleme) modunu açar ({@code ac} = true)
 * ya da kapatır. Kalıbın boyu, maskesi ve işaretleri {@code harita}'nın tanımından okunur (sunucunun seçili haritası;
 * "" = varsayılan harita).
 */
public record KalipAcPayload(boolean ac, String harita) implements CustomPacketPayload {
	public static final Type<KalipAcPayload> TYPE = new Type<>(Sampiyonlar.id("kalip_ac"));
	public static final StreamCodec<ByteBuf, KalipAcPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, KalipAcPayload::ac, ByteBufCodecs.stringUtf8(64), KalipAcPayload::harita, KalipAcPayload::new);

	/** Varsayılan haritanın kalıbı. */
	public KalipAcPayload(boolean ac) {
		this(ac, "");
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
