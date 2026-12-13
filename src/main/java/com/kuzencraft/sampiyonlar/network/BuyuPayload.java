package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * İstemci → sunucu: sihirdar büyüsü. id boşsa yuvadakini kullan (G/H); doluysa o yuvaya bu büyüyü seç.
 * cubukHedef: nişangâh bir şampiyonun baş üstü bloğundaysa o varlığın kimliği, yoksa -1 ({@link YetenekKullanPayload}).
 */
public record BuyuPayload(int yuva, String id, int cubukHedef) implements CustomPacketPayload {
	public static final Type<BuyuPayload> TYPE = new Type<>(Sampiyonlar.id("buyu"));
	public static final StreamCodec<ByteBuf, BuyuPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, BuyuPayload::yuva, ByteBufCodecs.STRING_UTF8, BuyuPayload::id,
			ByteBufCodecs.VAR_INT, BuyuPayload::cubukHedef, BuyuPayload::new);

	public BuyuPayload(int yuva, String id) {
		this(yuva, id, -1);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
