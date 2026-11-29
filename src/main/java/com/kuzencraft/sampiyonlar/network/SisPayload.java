package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Sunucu → istemci: savaş sisi. Bu takımın göremediği varlıkların kimlikleri (çeyrek saniyede bir). Boş = her şey görünür. */
public record SisPayload(List<Integer> gizli) implements CustomPacketPayload {
	public static final Type<SisPayload> TYPE = new Type<>(Sampiyonlar.id("sis"));
	public static final StreamCodec<ByteBuf, SisPayload> CODEC =
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(4096)).map(SisPayload::new, SisPayload::gizli);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
