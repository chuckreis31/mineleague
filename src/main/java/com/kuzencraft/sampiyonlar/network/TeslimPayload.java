package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci: takımının süren teslim/yeniden başlatma oylaması (mac.Teslim), yarım saniyede bir.
 * @param tur     0 oylama yok (HUD kapanır), 1 teslim, 2 yeniden başlatma
 * @param gerekli kabul için gereken evet
 * @param secmen  oy verebilecek bağlı insan oyuncu sayısı
 * @param kalan   oylamanın bitmesine kalan tick
 * @param oyum    bu oyuncunun oyu: -1 vermedi, 0 hayır, 1 evet
 */
public record TeslimPayload(int tur, int evet, int hayir, int gerekli, int secmen, int kalan, int oyum) implements CustomPacketPayload {
	public static final Type<TeslimPayload> TYPE = new Type<>(Sampiyonlar.id("teslim"));
	public static final StreamCodec<ByteBuf, TeslimPayload> CODEC = StreamCodec.of(TeslimPayload::yaz, TeslimPayload::oku);

	private static void yaz(ByteBuf b, TeslimPayload p) {
		for (int v : new int[] {p.tur, p.evet, p.hayir, p.gerekli, p.secmen, p.kalan, p.oyum}) ByteBufCodecs.VAR_INT.encode(b, v);
	}

	private static TeslimPayload oku(ByteBuf b) {
		int[] v = new int[7];
		for (int i = 0; i < v.length; i++) v[i] = ByteBufCodecs.VAR_INT.decode(b);
		return new TeslimPayload(v[0], v[1], v[2], v[3], v[4], v[5], v[6]);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
