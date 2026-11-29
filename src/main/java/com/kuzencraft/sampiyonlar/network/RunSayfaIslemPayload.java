package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * İstemci → sunucu: rün sayfası koleksiyonunda bir işlem (stat/RunSayfalari#islem: yeni, kaydet, adlandir, kopyala, sil, sec).
 * hedef: "s:no" oyuncu sayfası, "h:ad" hazır sayfa, "" öneri. Sunucu her alanı doğrular.
 */
public record RunSayfaIslemPayload(String islem, String hedef, String ad, String dize) implements CustomPacketPayload {
	public static final Type<RunSayfaIslemPayload> TYPE = new Type<>(Sampiyonlar.id("run_sayfa_islem"));
	public static final StreamCodec<ByteBuf, RunSayfaIslemPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.stringUtf8(16), RunSayfaIslemPayload::islem,
			ByteBufCodecs.stringUtf8(96), RunSayfaIslemPayload::hedef,
			ByteBufCodecs.stringUtf8(128), RunSayfaIslemPayload::ad,
			ByteBufCodecs.stringUtf8(256), RunSayfaIslemPayload::dize,
			RunSayfaIslemPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
