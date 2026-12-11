package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci ({@code champion/KitOdunc}): oyuncu şu an başka bir şampiyonun kitini ödünç kullanıyor. {@code asil}
 * oyuncunun kendi şampiyonu, {@code misafir} ödünç kit; {@code yuvalar} misafire giden yuvaların bit alanı (öbür yuvaların
 * ikonu, adı ve göstergesi asıl şampiyondan); {@code serbest} asıl şampiyonun ödünç sürerken bedelsiz açık yuvaları;
 * {@code kalan} / {@code toplam} tick. Boş paket ({@link #BOS}) ödüncün bittiğini söyler.
 */
public record OduncPayload(String asil, String misafir, int yuvalar, int serbest, int kalan, int toplam) implements CustomPacketPayload {
	public static final Type<OduncPayload> TYPE = new Type<>(Sampiyonlar.id("odunc"));
	public static final StreamCodec<ByteBuf, OduncPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, OduncPayload::asil,
			ByteBufCodecs.STRING_UTF8, OduncPayload::misafir,
			ByteBufCodecs.VAR_INT, OduncPayload::yuvalar,
			ByteBufCodecs.VAR_INT, OduncPayload::serbest,
			ByteBufCodecs.VAR_INT, OduncPayload::kalan,
			ByteBufCodecs.VAR_INT, OduncPayload::toplam,
			OduncPayload::new);

	public static final OduncPayload BOS = new OduncPayload("", "", 0, 0, 0, 0);

	public boolean bos() {
		return misafir.isEmpty();
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
