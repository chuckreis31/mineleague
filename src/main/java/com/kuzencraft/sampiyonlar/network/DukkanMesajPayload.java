package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci: dükkan işleminin sonucu (hata metni ya da başarı). Dükkan ekranı açıkken ekranın içinde gösterilir;
 * vanilla eylem çubuğu mesajı ekranın arkasında kaldığı için oyuncu reddin sebebini göremiyordu.
 */
public record DukkanMesajPayload(boolean basarili, String metin) implements CustomPacketPayload {
	public static final Type<DukkanMesajPayload> TYPE = new Type<>(Sampiyonlar.id("dukkan_mesaj"));
	public static final StreamCodec<ByteBuf, DukkanMesajPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, DukkanMesajPayload::basarili, ByteBufCodecs.STRING_UTF8, DukkanMesajPayload::metin, DukkanMesajPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
