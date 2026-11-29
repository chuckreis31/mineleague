package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Oyuncunun maç verisi paylaşım seçimi (iki yönlü; Ar-Ge 12 §3). İstemci → sunucu: girişte ve seçim değişince istemci
 * ayarını bildirir ({@code mac/MacVerisi}; sunucu bilmediği oyuncuyu açık sayar). Sunucu → istemci: {@code /mineleague veri
 * ac|kapat} komutuyla değişen seçimi istemci ayarına yazdırır (ayar istemcide durur, bütün sunucularda geçerli).
 */
public record VeriTercihiPayload(boolean paylas) implements CustomPacketPayload {
	public static final Type<VeriTercihiPayload> TYPE = new Type<>(Sampiyonlar.id("veri_tercihi"));
	public static final StreamCodec<ByteBuf, VeriTercihiPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, VeriTercihiPayload::paylas, VeriTercihiPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
