package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci: seçili iki sihirdar büyüsü, kalan/toplam bekleme (tick), Çarpma yükü, Işınlanma kanalının kalanı/toplamı
 * (tick; 0 = kanal yok) ve Işınlanma'nın Serbest Işınlanma'ya dönüşüp dönüşmediği.
 */
public record BuyuDurumPayload(List<String> buyuler, List<Integer> kalan, List<Integer> toplam, int carpmaYuk, int kanal, int kanalToplam,
		boolean serbest) implements CustomPacketPayload {
	public static final BuyuDurumPayload BOS = new BuyuDurumPayload(List.of(), List.of(), List.of(), 0, 0, 0, false);
	public static final Type<BuyuDurumPayload> TYPE = new Type<>(Sampiyonlar.id("buyu_durum"));
	public static final StreamCodec<ByteBuf, BuyuDurumPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(2)), BuyuDurumPayload::buyuler,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(2)), BuyuDurumPayload::kalan,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(2)), BuyuDurumPayload::toplam,
			ByteBufCodecs.VAR_INT, BuyuDurumPayload::carpmaYuk,
			ByteBufCodecs.VAR_INT, BuyuDurumPayload::kanal,
			ByteBufCodecs.VAR_INT, BuyuDurumPayload::kanalToplam,
			ByteBufCodecs.BOOL, BuyuDurumPayload::serbest, BuyuDurumPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
