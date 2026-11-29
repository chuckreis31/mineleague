package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → yalnız vuran oyuncu: otomatik saldırının sonucu (vuruş hissi: nişangah işareti, kıvılcım, çarpma sesi).
 * @param sonuc {@link #ISABET}, {@link #KRITIK}, {@link #MENZIL_DISI}, {@link #KORUNUYOR}
 */
public record VurusPayload(int hedefId, int sonuc) implements CustomPacketPayload {
	public static final int ISABET = 0, KRITIK = 1, MENZIL_DISI = 2, KORUNUYOR = 3;
	public static final Type<VurusPayload> TYPE = new Type<>(Sampiyonlar.id("vurus"));
	public static final StreamCodec<ByteBuf, VurusPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, VurusPayload::hedefId, ByteBufCodecs.VAR_INT, VurusPayload::sonuc, VurusPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
