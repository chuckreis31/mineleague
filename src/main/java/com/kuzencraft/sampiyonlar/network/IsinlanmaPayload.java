package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Işınlanma'nın haritadan hedef seçimi (iki yönlü). Sunucu → istemci: {@code yuva} için harita
 * ekranını aç ({@code hedef} = {@link #EKRAN_AC}). İstemci → sunucu: haritada tıklanan dost birimin varlık kimliği.
 */
public record IsinlanmaPayload(int yuva, int hedef) implements CustomPacketPayload {
	public static final int EKRAN_AC = -1;
	public static final Type<IsinlanmaPayload> TYPE = new Type<>(Sampiyonlar.id("isinlanma"));
	public static final StreamCodec<ByteBuf, IsinlanmaPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, IsinlanmaPayload::yuva, ByteBufCodecs.VAR_INT, IsinlanmaPayload::hedef, IsinlanmaPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
