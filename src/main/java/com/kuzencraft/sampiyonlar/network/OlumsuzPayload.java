package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → herkes: şu an hasar verilemeyen (ölümsüz: {@code Olumsuzluk}, ölüm eşiği: {@code OlumEsigi}) birimlerin kimlikleri.
 * İstemci bunların can çubuğunu dost/rakip ayırmadan altın renkte çizer (LoL'deki gibi). Değişince ve doluyken saniyede bir.
 */
public record OlumsuzPayload(List<Integer> kimlikler) implements CustomPacketPayload {
	public static final Type<OlumsuzPayload> TYPE = new Type<>(Sampiyonlar.id("olumsuz"));
	public static final StreamCodec<ByteBuf, OlumsuzPayload> CODEC =
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(1024)).map(OlumsuzPayload::new, OlumsuzPayload::kimlikler);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
