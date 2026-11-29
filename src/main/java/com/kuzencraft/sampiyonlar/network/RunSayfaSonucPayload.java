package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci: rün sayfaları. {@link #AC}: koleksiyon ekranını aç (/sampiyon runler); {@link #SONUC}: bir
 * {@link RunSayfaIslemPayload} işleminin sonucu (hata "" = tamam; değilse Ceviri.kod biçiminde hata).
 */
public record RunSayfaSonucPayload(int tur, String islem, String hata) implements CustomPacketPayload {
	public static final int AC = 0, SONUC = 1;
	public static final Type<RunSayfaSonucPayload> TYPE = new Type<>(Sampiyonlar.id("run_sayfa_sonuc"));
	public static final StreamCodec<ByteBuf, RunSayfaSonucPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, RunSayfaSonucPayload::tur,
			ByteBufCodecs.stringUtf8(16), RunSayfaSonucPayload::islem,
			ByteBufCodecs.stringUtf8(512), RunSayfaSonucPayload::hata,
			RunSayfaSonucPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
