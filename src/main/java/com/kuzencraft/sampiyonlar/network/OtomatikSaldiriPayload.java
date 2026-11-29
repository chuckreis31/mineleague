package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** İstemci → sunucu: otomatik saldırı (sol tık). @param hedefId nişangahtaki varlık, yoksa -1 */
public record OtomatikSaldiriPayload(int hedefId) implements CustomPacketPayload {
	public static final Type<OtomatikSaldiriPayload> TYPE = new Type<>(Sampiyonlar.id("otomatik_saldiri"));
	public static final StreamCodec<ByteBuf, OtomatikSaldiriPayload> CODEC =
			ByteBufCodecs.VAR_INT.map(OtomatikSaldiriPayload::new, OtomatikSaldiriPayload::hedefId);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
