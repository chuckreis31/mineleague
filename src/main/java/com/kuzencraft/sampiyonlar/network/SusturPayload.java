package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** İstemci → sunucu: Tab satırındaki oyuncuyu sustur / susturmayı kaldır. */
public record SusturPayload(String hedefAd, boolean sustur) implements CustomPacketPayload {
	public static final Type<SusturPayload> TYPE = new Type<>(Sampiyonlar.id("sustur"));
	public static final StreamCodec<ByteBuf, SusturPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.stringUtf8(64), SusturPayload::hedefAd,
			ByteBufCodecs.BOOL, SusturPayload::sustur,
			SusturPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
