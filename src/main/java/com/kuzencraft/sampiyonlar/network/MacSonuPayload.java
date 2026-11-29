package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci: maç sonu ekranı (LoL'deki gibi). Maç bitince bir kez; {@code /sampiyon sonuc} yeniden yollar.
 * @param sureSn  maçın süresi (sn)
 * @param kazanan 0 mavi, 1 kırmızı, -1 yok
 */
public record MacSonuPayload(int sureSn, int kazanan, Takim mavi, Takim kirmizi, List<Satir> satirlar) implements CustomPacketPayload {
	public static final Type<MacSonuPayload> TYPE = new Type<>(Sampiyonlar.id("mac_sonu"));
	public static final StreamCodec<ByteBuf, MacSonuPayload> CODEC = StreamCodec.of(MacSonuPayload::yaz, MacSonuPayload::oku);

	/** Takım toplamları. */
	public record Takim(int oldurme, int kule, int inhibitor, int ejder, int baron) {}

	/**
	 * @param takim   0 mavi, 1 kırmızı
	 * @param esyalar eşya simgeleri ({@code Dukkan.ikonlar}; boş metin = boş yuva)
	 * @param hasar   şampiyonlara verilen toplam hasar; {@code alinan} alınan; {@code iyilestirme} iyileştirme + kalkan
	 */
	public record Satir(String ad, int takim, String sampiyon, int seviye, int oldurme, int olum, int asist, int minyon, int altin,
			List<String> esyalar, int hasar, int alinan, int iyilestirme, int totemKoy, int totemKir) {
		/** LoL KDA oranı: (öldürme + asist) / ölüm (ölüm 0 ise 1 sayılır). */
		public double kda() {
			return (oldurme + asist) / (double) Math.max(1, olum);
		}
	}

	public Takim takim(int t) {
		return t == 1 ? kirmizi : mavi;
	}

	/** MVP puanı: KDA oranı + her 1000 şampiyon hasarı için 1. */
	public static double puan(Satir s) {
		return s.kda() + s.hasar() / 1000.0;
	}

	/** MVP satırının sırası (kazanan takımdan; kazanan yoksa herkesten); oyuncu yoksa -1. */
	public int mvp() {
		int en = -1;
		for (int i = 0; i < satirlar.size(); i++) {
			Satir s = satirlar.get(i);
			if (kazanan >= 0 && s.takim() != kazanan) continue;
			if (en < 0 || puan(s) > puan(satirlar.get(en))) en = i;
		}
		return en;
	}

	private static void takimYaz(ByteBuf b, Takim t) {
		for (int v : new int[] {t.oldurme, t.kule, t.inhibitor, t.ejder, t.baron}) ByteBufCodecs.VAR_INT.encode(b, v);
	}

	private static Takim takimOku(ByteBuf b) {
		int[] v = new int[5];
		for (int i = 0; i < v.length; i++) v[i] = ByteBufCodecs.VAR_INT.decode(b);
		return new Takim(v[0], v[1], v[2], v[3], v[4]);
	}

	private static void yaz(ByteBuf b, MacSonuPayload p) {
		ByteBufCodecs.VAR_INT.encode(b, p.sureSn);
		ByteBufCodecs.VAR_INT.encode(b, p.kazanan + 1);
		takimYaz(b, p.mavi);
		takimYaz(b, p.kirmizi);
		ByteBufCodecs.VAR_INT.encode(b, p.satirlar.size());
		for (Satir s : p.satirlar) {
			ByteBufCodecs.STRING_UTF8.encode(b, s.ad);
			ByteBufCodecs.STRING_UTF8.encode(b, s.sampiyon);
			for (int v : new int[] {s.takim, s.seviye, s.oldurme, s.olum, s.asist, s.minyon, s.altin, s.hasar, s.alinan, s.iyilestirme,
					s.totemKoy, s.totemKir}) {
				ByteBufCodecs.VAR_INT.encode(b, Math.max(0, v));
			}
			ByteBufCodecs.VAR_INT.encode(b, s.esyalar.size());
			for (String e : s.esyalar) ByteBufCodecs.STRING_UTF8.encode(b, e);
		}
	}

	private static MacSonuPayload oku(ByteBuf b) {
		int sure = ByteBufCodecs.VAR_INT.decode(b);
		int kazanan = ByteBufCodecs.VAR_INT.decode(b) - 1;
		Takim mavi = takimOku(b), kirmizi = takimOku(b);
		int n = ByteBufCodecs.VAR_INT.decode(b);
		List<Satir> l = new ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			String ad = ByteBufCodecs.STRING_UTF8.decode(b);
			String sampiyon = ByteBufCodecs.STRING_UTF8.decode(b);
			int[] v = new int[12];
			for (int j = 0; j < v.length; j++) v[j] = ByteBufCodecs.VAR_INT.decode(b);
			int m = ByteBufCodecs.VAR_INT.decode(b);
			List<String> esyalar = new ArrayList<>(m);
			for (int j = 0; j < m; j++) esyalar.add(ByteBufCodecs.STRING_UTF8.decode(b));
			l.add(new Satir(ad, v[0], sampiyon, v[1], v[2], v[3], v[4], v[5], v[6], esyalar, v[7], v[8], v[9], v[10], v[11]));
		}
		return new MacSonuPayload(sure, kazanan, mavi, kirmizi, l);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
