package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci: geri bildirim penceresi. Düzenli paket değil: yalnız pencere açılırken ({@link #AC}, argümansız
 * {@code /geribildirim}) ve gönderimin sonucunda ({@link #SONUC}) bir kez.
 * @param tur   {@link #AC} ya da {@link #SONUC}
 * @param hedef geri bildirimin gideceği yerler (bit; {@code mac/UzakGonderici.HEDEF_GELISTIRICI}, {@code HEDEF_SAHIP};
 *              0 = yalnız bu sunucuya kaydedilir) — penceredeki "nereye gidiyor" satırı
 * @param hata  {@link #SONUC}: boşsa kaydedildi, değilse ret nedeni ({@code Ceviri.kod})
 */
public record GeribildirimDurumPayload(int tur, int hedef, String hata) implements CustomPacketPayload {
	public static final int AC = 0, SONUC = 1;

	public static final Type<GeribildirimDurumPayload> TYPE = new Type<>(Sampiyonlar.id("geribildirim_durum"));
	public static final StreamCodec<ByteBuf, GeribildirimDurumPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, GeribildirimDurumPayload::tur,
			ByteBufCodecs.VAR_INT, GeribildirimDurumPayload::hedef,
			ByteBufCodecs.stringUtf8(512), GeribildirimDurumPayload::hata,
			GeribildirimDurumPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
