package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** İstemci → sunucu: dükkan işlemi. islem: 0 satın al (id), 1 sat (yuva), 2 kullan (yuva; eşyalar 5-0, totem "), 3 geri al (son işlem),
 * 4 hedef eşya seç/kaldır (id; aynı ya da "" kaldırır), 5 hedefin sıradaki parçasını al. */
public record DukkanPayload(int islem, String id, int yuva) implements CustomPacketPayload {
	public static final int AL = 0, SAT = 1, KULLAN = 2, GERI_AL = 3, HEDEF = 4, HEDEF_AL = 5;
	public static final Type<DukkanPayload> TYPE = new Type<>(Sampiyonlar.id("dukkan"));
	public static final StreamCodec<ByteBuf, DukkanPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, DukkanPayload::islem, ByteBufCodecs.STRING_UTF8, DukkanPayload::id,
			ByteBufCodecs.VAR_INT, DukkanPayload::yuva, DukkanPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
