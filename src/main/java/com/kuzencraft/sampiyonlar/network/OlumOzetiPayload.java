package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → yalnız ölen oyuncu: ölüm özeti (LoL'deki Death Recap). Ölmeden önceki son ~10 saniyede sana hasar veren
 * her kaynak (şampiyon, kule, minyon, canavar, çevre) ve kullandığı yetenek/otomatik saldırı, hasar türüyle.
 * Miktarlar LoL canı cinsinden; {@code kalkan} o satırdaki hasarın kalkanlarca emilen kısmı (toplamın içinde).
 */
public record OlumOzetiPayload(List<Kaynak> kaynaklar) implements CustomPacketPayload {
	public static final Type<OlumOzetiPayload> TYPE = new Type<>(Sampiyonlar.id("olum_ozeti"));

	/** Kaynak türleri. */
	public static final int SAMPIYON = 0, KULE = 1, MINYON = 2, CANAVAR = 3, EPIK = 4, CEVRE = 5, DIGER = 6;
	/** Satır yuvaları: 0-3 yetenekler. */
	public static final int PASIF = 4, OTOMATIK = 5, EK = 6, YOK = 7;
	/** Hasar türleri ({@code Hasar.Tur} sırasıyla). */
	public static final int FIZIKSEL = 0, BUYU = 1, GERCEK = 2;

	public record Satir(Component ad, int yuva, int tur, float miktar, float kalkan) {
		public static final StreamCodec<RegistryFriendlyByteBuf, Satir> CODEC = StreamCodec.composite(
				ComponentSerialization.TRUSTED_STREAM_CODEC, Satir::ad, ByteBufCodecs.VAR_INT, Satir::yuva, ByteBufCodecs.VAR_INT, Satir::tur,
				ByteBufCodecs.FLOAT, Satir::miktar, ByteBufCodecs.FLOAT, Satir::kalkan, Satir::new);
	}

	/** @param sampiyon şampiyon id'si (portre için; şampiyon değilse boş) @param olduren son vuruşu yapan kaynak mı */
	public record Kaynak(Component ad, int tur, String sampiyon, boolean olduren, List<Satir> satirlar) {
		public static final StreamCodec<RegistryFriendlyByteBuf, Kaynak> CODEC = StreamCodec.composite(
				ComponentSerialization.TRUSTED_STREAM_CODEC, Kaynak::ad, ByteBufCodecs.VAR_INT, Kaynak::tur,
				ByteBufCodecs.STRING_UTF8, Kaynak::sampiyon, ByteBufCodecs.BOOL, Kaynak::olduren,
				Satir.CODEC.apply(ByteBufCodecs.list()), Kaynak::satirlar, Kaynak::new);

		public float toplam() {
			float t = 0;
			for (Satir s : satirlar) t += s.miktar();
			return t;
		}
	}

	public static final StreamCodec<RegistryFriendlyByteBuf, OlumOzetiPayload> CODEC = StreamCodec.composite(
			Kaynak.CODEC.apply(ByteBufCodecs.list()), OlumOzetiPayload::kaynaklar, OlumOzetiPayload::new);

	public float toplam() {
		float t = 0;
		for (Kaynak k : kaynaklar) t += k.toplam();
		return t;
	}

	public float kalkan() {
		float t = 0;
		for (Kaynak k : kaynaklar) for (Satir s : k.satirlar()) t += s.kalkan();
		return t;
	}

	/** Bir hasar türünün toplamı. */
	public float tur(int tur) {
		float t = 0;
		for (Kaynak k : kaynaklar) for (Satir s : k.satirlar()) if (s.tur() == tur) t += s.miktar();
		return t;
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
