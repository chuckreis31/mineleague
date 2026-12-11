package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** İstemci → sunucu: Antrenman aracı paneli işlemleri (B14). */
public record AntrenmanPayload(int islem, int deger) implements CustomPacketPayload {
	public static final int DURUM_SOR = 0, BEKLEME_SIFIRLA = 1, CAN_MANA_DOLDUR = 2, ALTIN_VER = 3,
			SEVIYE_AYARLA = 4, KUKLA_DUSMAN = 5, KUKLA_DOST = 6, KUKLA_TEMIZLE = 7,
			MINYON_DEGISTIR = 8, KULE_DEGISTIR = 9, SURE_ILERI = 10;

	public static final Type<AntrenmanPayload> TYPE = new Type<>(Sampiyonlar.id("antrenman"));
	public static final StreamCodec<ByteBuf, AntrenmanPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, AntrenmanPayload::islem,
			ByteBufCodecs.VAR_INT, AntrenmanPayload::deger,
			AntrenmanPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
