package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * İstemci → sunucu: seçim ekranındaki şampiyon. Boş metin = şampiyonu bırak.
 * @param kilitle true: "Kilitle" düğmesi (seçimi kesinleştirir); false: maç seçiminde karta tıklama (ön seçim, takım görür)
 */
public record SecimPayload(String sampiyon, boolean kilitle) implements CustomPacketPayload {
	public static final Type<SecimPayload> TYPE = new Type<>(Sampiyonlar.id("secim"));
	public static final StreamCodec<ByteBuf, SecimPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.stringUtf8(64), SecimPayload::sampiyon, ByteBufCodecs.BOOL, SecimPayload::kilitle, SecimPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
