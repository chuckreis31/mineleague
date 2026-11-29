package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** İstemci → sunucu: yetenek derecesini artır (Ctrl + 1/2/3/4). */
public record DereceArtirPayload(int slot) implements CustomPacketPayload {
	public static final Type<DereceArtirPayload> TYPE = new Type<>(Sampiyonlar.id("derece_artir"));
	public static final StreamCodec<ByteBuf, DereceArtirPayload> CODEC =
			ByteBufCodecs.VAR_INT.map(DereceArtirPayload::new, DereceArtirPayload::slot);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
