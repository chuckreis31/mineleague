package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci ({@code stat/EtkiListesi}, değişince): güçlendirme/zayıflatma çubuğu (Ar-Ge 23 A1-A2, LoL).
 * @param kendi oyuncunun kendi etkileri
 * @param hedef incelenen birimin varlık kimliği (yoksa -1); rakip yalnız görülürken (sis)
 * @param hedefEtkileri incelenen birimin etkileri
 */
public record EtkiPayload(List<Etki> kendi, int hedef, List<Etki> hedefEtkileri) implements CustomPacketPayload {
	/**
	 * Bir etki.
	 * @param kalan kalan süre (tick; -1 = süresiz)
	 * @param toplam toplam süre (tick; saat gölgesi)
	 * @param yuk yük sayısı (0 = yazılmaz)
	 * @param ikon {@code textures/gui/etki/<ikon>.png}, {@code esya:<id>} ya da {@code run:<id>}
	 * @param ad ad çeviri anahtarı
	 * @param aciklama açıklama çeviri anahtarı
	 * @param arg açıklamanın argümanları (biçimlenmiş)
	 */
	public record Etki(String id, boolean guclendirme, int kalan, int toplam, int yuk, String ikon, String ad, String aciklama,
			List<String> arg) {
		public static final StreamCodec<ByteBuf, Etki> CODEC = StreamCodec.of(Etki::yaz, Etki::oku);

		private static void yaz(ByteBuf b, Etki e) {
			ByteBufCodecs.STRING_UTF8.encode(b, e.id);
			ByteBufCodecs.BOOL.encode(b, e.guclendirme);
			ByteBufCodecs.VAR_INT.encode(b, e.kalan + 1);
			ByteBufCodecs.VAR_INT.encode(b, e.toplam);
			ByteBufCodecs.VAR_INT.encode(b, e.yuk);
			ByteBufCodecs.STRING_UTF8.encode(b, e.ikon);
			ByteBufCodecs.STRING_UTF8.encode(b, e.ad);
			ByteBufCodecs.STRING_UTF8.encode(b, e.aciklama);
			ByteBufCodecs.VAR_INT.encode(b, e.arg.size());
			for (String a : e.arg) ByteBufCodecs.STRING_UTF8.encode(b, a);
		}

		private static Etki oku(ByteBuf b) {
			String id = ByteBufCodecs.STRING_UTF8.decode(b);
			boolean g = ByteBufCodecs.BOOL.decode(b);
			int kalan = ByteBufCodecs.VAR_INT.decode(b) - 1, toplam = ByteBufCodecs.VAR_INT.decode(b), yuk = ByteBufCodecs.VAR_INT.decode(b);
			String ikon = ByteBufCodecs.STRING_UTF8.decode(b), ad = ByteBufCodecs.STRING_UTF8.decode(b), ac = ByteBufCodecs.STRING_UTF8.decode(b);
			int n = Math.min(8, ByteBufCodecs.VAR_INT.decode(b));
			List<String> arg = new ArrayList<>(n);
			for (int i = 0; i < n; i++) arg.add(ByteBufCodecs.STRING_UTF8.decode(b));
			return new Etki(id, g, kalan, toplam, yuk, ikon, ad, ac, arg);
		}

		/** Süresiz mi (ejderha yükü, ruh)? */
		public boolean suresiz() {
			return kalan < 0;
		}
	}

	/** {@code DegisinceGonder} karşılaştırması: kalan yerine bitiş zamanı (her pakette azalan kalan değişiklik sayılmasın). */
	public record Anahtar(String id, boolean guclendirme, int bitis, int toplam, int yuk, String ikon, List<String> arg) {}

	public static final EtkiPayload BOS = new EtkiPayload(List.of(), -1, List.of());
	public static final Type<EtkiPayload> TYPE = new Type<>(Sampiyonlar.id("etki"));
	public static final StreamCodec<ByteBuf, EtkiPayload> CODEC = StreamCodec.composite(
			Etki.CODEC.apply(ByteBufCodecs.list(64)), EtkiPayload::kendi,
			ByteBufCodecs.VAR_INT, p -> p.hedef + 1,
			Etki.CODEC.apply(ByteBufCodecs.list(64)), EtkiPayload::hedefEtkileri,
			(k, h, he) -> new EtkiPayload(k, h - 1, he));

	/** Karşılaştırma içeriği ({@code simdi} sunucu tick'i). */
	public List<Object> anahtar(int simdi) {
		List<Object> l = new ArrayList<>(kendi.size() + hedefEtkileri.size() + 1);
		for (Etki e : kendi) l.add(anahtar(e, simdi));
		l.add(hedef);
		for (Etki e : hedefEtkileri) l.add(anahtar(e, simdi));
		return l;
	}

	private static Anahtar anahtar(Etki e, int simdi) {
		return new Anahtar(e.id, e.guclendirme, e.kalan < 0 ? -1 : simdi + e.kalan, e.toplam, e.yuk, e.ikon, e.arg);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
