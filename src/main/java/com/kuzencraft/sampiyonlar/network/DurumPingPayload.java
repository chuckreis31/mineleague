package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * İstemci → sunucu: durum pingi (yetenek, büyü, eşya altını, objektif, can/kaynak).
 * Değerleri sunucu okur, istemci sayısına güvenilmez.
 */
public record DurumPingPayload(int kategori, int indeks, String ekId) implements CustomPacketPayload {
	public static final int YETENEK = 0, BUYU = 1, ESYA = 2, OBJE = 3, CAN_MANA = 4, TAB_OYUNCU = 5;

	public static final Type<DurumPingPayload> TYPE = new Type<>(Sampiyonlar.id("durum_ping"));
	public static final StreamCodec<ByteBuf, DurumPingPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, DurumPingPayload::kategori,
			ByteBufCodecs.VAR_INT, DurumPingPayload::indeks,
			ByteBufCodecs.stringUtf8(64), DurumPingPayload::ekId,
			DurumPingPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
