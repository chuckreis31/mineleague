package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → yalnız hedef alınan oyuncu: kule seni hedef aldı ({@code aktif}) ya da bıraktı. Savaş sisi yüzünden başka
 * oyunculara gitmez. İstemci kilitlenme anında uyarı sesi çalar, ekran kenarını kırmızı parlatır ve kule hedefte kaldıkça
 * kuleden sana kırmızı bir çizgi çizer (LoL'deki kule hedef uyarısı).
 */
public record KuleUyariPayload(int kuleId, boolean aktif) implements CustomPacketPayload {
	public static final Type<KuleUyariPayload> TYPE = new Type<>(Sampiyonlar.id("kule_uyari"));
	public static final StreamCodec<ByteBuf, KuleUyariPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, KuleUyariPayload::kuleId, ByteBufCodecs.BOOL, KuleUyariPayload::aktif,
			KuleUyariPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
