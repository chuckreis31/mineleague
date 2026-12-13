package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * İstemci → sunucu: takım seçme lobisinde bir işlem ({@code mac/Lobi.islem}; her biri sunucuda yetki ve takım sınırıyla
 * denetlenir).
 * @param islem işlem türü (aşağıdaki sabitler)
 * @param hedef takım ("mavi"/"kirmizi"), oyuncu adı, rol kimliği ({@link #ROL}), harita ({@link #HARITA}) ya da mod ({@link #MOD})
 *              kimliği (işleme göre; boş olabilir)
 * @param sayi  bot zorluğu (0 kolay, 1 orta, 2 zor) ya da taşınacak bölüm ({@link LobiPayload#MAVI}...)
 */
public record LobiIslemPayload(int islem, String hedef, int sayi) implements CustomPacketPayload {
	/** Herkes: kendisi için. */
	public static final int KATIL = 0, IZLEYICI_OL = 1, DEGIS_ISTE = 2, DEGIS_KABUL = 3, DEGIS_RET = 4, ROL = 5;
	/** Yalnız yönetici (op). */
	public static final int BOT_EKLE = 10, BOT_CIKAR = 11, BOT_DOLDUR = 12, TASI = 13, BASLAT = 14, IPTAL = 15, HARITA = 16, MOD = 17;

	public static final Type<LobiIslemPayload> TYPE = new Type<>(Sampiyonlar.id("lobi_islem"));
	public static final StreamCodec<ByteBuf, LobiIslemPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, LobiIslemPayload::islem,
			ByteBufCodecs.stringUtf8(64), LobiIslemPayload::hedef,
			ByteBufCodecs.VAR_INT, LobiIslemPayload::sayi,
			LobiIslemPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
