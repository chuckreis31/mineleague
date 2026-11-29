package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Mod sürümü el sıkışması ({@link SurumKontrol}): sunucu girişte kendi sürümünü yollar, istemci kendi sürümüyle cevap verir.
 * İki yönde de kayıtlı: sunucu {@code canSend} ile istemcinin bu kanalı tanıdığını (el sıkışmalı sürüm) anlar.
 */
public record SurumPayload(String surum) implements CustomPacketPayload {
	public static final Type<SurumPayload> TYPE = new Type<>(Sampiyonlar.id("surum"));
	public static final StreamCodec<ByteBuf, SurumPayload> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(64), SurumPayload::surum, SurumPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
