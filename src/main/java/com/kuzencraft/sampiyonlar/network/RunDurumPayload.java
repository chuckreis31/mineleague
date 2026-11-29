package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci (HUD): ana rün, ikincil ağaç, ana rünün kalan/toplam beklemesi (tick), yük sayısı (Fatih, Tempo, ruh...)
 * ve güçlenmiş mi (dolu Çevik Ayak, hazır Kavrayış, süren Kılıç Yağmuru...).
 */
public record RunDurumPayload(String ana, String ikincil, int kalan, int toplam, int yuk, boolean aktif) implements CustomPacketPayload {
	public static final RunDurumPayload BOS = new RunDurumPayload("", "", 0, 1, 0, false);
	public static final Type<RunDurumPayload> TYPE = new Type<>(Sampiyonlar.id("run_durum"));
	public static final StreamCodec<ByteBuf, RunDurumPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, RunDurumPayload::ana,
			ByteBufCodecs.STRING_UTF8, RunDurumPayload::ikincil,
			ByteBufCodecs.VAR_INT, RunDurumPayload::kalan,
			ByteBufCodecs.VAR_INT, RunDurumPayload::toplam,
			ByteBufCodecs.VAR_INT, RunDurumPayload::yuk,
			ByteBufCodecs.BOOL, RunDurumPayload::aktif, RunDurumPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
