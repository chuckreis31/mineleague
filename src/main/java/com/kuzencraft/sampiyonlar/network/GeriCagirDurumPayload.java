package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Sunucu → istemci: geri çağırma kanalı (kalan tick, toplam tick; kalan 0 = bitti ya da iptal). */
public record GeriCagirDurumPayload(int kalan, int toplam) implements CustomPacketPayload {
	public static final Type<GeriCagirDurumPayload> TYPE = new Type<>(Sampiyonlar.id("geri_cagir_durum"));
	public static final StreamCodec<ByteBuf, GeriCagirDurumPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, GeriCagirDurumPayload::kalan, ByteBufCodecs.VAR_INT, GeriCagirDurumPayload::toplam,
			GeriCagirDurumPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
