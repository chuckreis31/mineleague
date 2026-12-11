package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * İstemci → sunucu (Ar-Ge 23 A15): izleyici yayınında görüş seçimi ({@link #GORUS}, değer {@code IzleyiciPayload.TAM...KIRMIZI})
 * ya da kameraya kilitlenme ({@link #KAMERA}, değer oyuncunun varlık kimliği, -1 = bırak). Sunucu yalnız tam görüşlü
 * izleyiciden kabul eder ({@code mac/IzleyiciYayini.istek}).
 */
public record IzleyiciIstekPayload(byte islem, int deger) implements CustomPacketPayload {
	public static final Type<IzleyiciIstekPayload> TYPE = new Type<>(Sampiyonlar.id("izleyici_istek"));
	public static final byte GORUS = 0, KAMERA = 1;

	public static final StreamCodec<ByteBuf, IzleyiciIstekPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BYTE, IzleyiciIstekPayload::islem,
			ByteBufCodecs.VAR_INT, IzleyiciIstekPayload::deger,
			IzleyiciIstekPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
