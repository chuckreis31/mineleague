package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci: oyuncu Vadi kalkanı altına girdi; istemci katmanlarının sunucu ayarı ({@code mac/kalkan/KalkanAyari}).
 * {@code tuslar}: maçta başka modların tuşları susturulsun mu ({@code client/TusKalkani}); {@code izinli}: maçta da çalışan
 * mod ad alanı kalıpları (ağ izinleri + yalnız istemci tuş izinleri; sonu {@code *} = önek).
 */
public record KalkanPayload(boolean tuslar, List<String> izinli) implements CustomPacketPayload {
	public static final Type<KalkanPayload> TYPE = new Type<>(Sampiyonlar.id("kalkan"));
	public static final StreamCodec<ByteBuf, KalkanPayload> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, KalkanPayload::tuslar,
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(256)), KalkanPayload::izinli, KalkanPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
