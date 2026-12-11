package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** İstemci → sunucu: otomatik saldırı (sol tık). @param hedefId nişangahtaki varlık, yoksa -1 @param yalnizSampiyon yalnız şampiyonları hedefle açık mı */
public record OtomatikSaldiriPayload(int hedefId, boolean yalnizSampiyon) implements CustomPacketPayload {
	public static final Type<OtomatikSaldiriPayload> TYPE = new Type<>(Sampiyonlar.id("otomatik_saldiri"));
	public static final StreamCodec<ByteBuf, OtomatikSaldiriPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, OtomatikSaldiriPayload::hedefId,
			ByteBufCodecs.BOOL, OtomatikSaldiriPayload::yalnizSampiyon,
			OtomatikSaldiriPayload::new);

	public OtomatikSaldiriPayload(int hedefId) {
		this(hedefId, false);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
