package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * İstemci → sunucu: geri bildirim penceresinden gönderilen geri bildirim ({@code mac/Geribildirim.kaydet}; sunucu bütün
 * alanları yeniden doğrular: aralıklar, metin temizlenir ve 1000 karaktere kırpılır, bekleme süresi).
 * @param puan  0 (verilmedi) - 5
 * @param konu  0 genel, 1 denge, 2 hata, 3 öneri
 * @param metin en çok 1000 karakter (pakette pay bırakılır, sunucu kırpar)
 */
public record GeribildirimPayload(int puan, int konu, String metin) implements CustomPacketPayload {
	public static final Type<GeribildirimPayload> TYPE = new Type<>(Sampiyonlar.id("geribildirim"));
	public static final StreamCodec<ByteBuf, GeribildirimPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, GeribildirimPayload::puan,
			ByteBufCodecs.VAR_INT, GeribildirimPayload::konu,
			ByteBufCodecs.stringUtf8(2000), GeribildirimPayload::metin,
			GeribildirimPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
