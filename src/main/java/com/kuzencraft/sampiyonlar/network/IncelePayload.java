package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * İstemci → sunucu: istatistik kutusunda değerleri görülecek birim (nişangahtaki / son bakılan; -1 = yok). Yalnız
 * değişince gider. Sunucu ({@code stat/IstatistikBilgisi}) her gönderimde sis ve görünmezliği yeniden denetler.
 */
public record IncelePayload(int kimlik) implements CustomPacketPayload {
	public static final Type<IncelePayload> TYPE = new Type<>(Sampiyonlar.id("incele"));
	public static final StreamCodec<ByteBuf, IncelePayload> CODEC =
			ByteBufCodecs.VAR_INT.map(IncelePayload::new, IncelePayload::kimlik);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
