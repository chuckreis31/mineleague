package com.kuzencraft.sampiyonlar.client.model;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import org.jspecify.annotations.Nullable;

/**
 * Bir tetikleyicinin (düz vuruş, yetenek yuvası, geri çağırma) hangi klibi oynatacağı ve süresinin veride nereden
 * okunacağı. Model dosyasında {@code k.yuva(2, Klipler.DONME).toplam("sure").tekrar("donus")} gibi kurulur.
 * <p>Süre sırası (hepsi saniye, hiçbiri kodda yazmaz):
 * <ol>
 *   <li>Sunucu süre yolladıysa o (düz vuruş: saldırı aralığı; geri çağırma: kanal süresi).</li>
 *   <li>{@link #toplam}: yeteneğin verisindeki anahtar ({@code sampiyonlar/<id>.json → yetenekler[yuva].<anahtar>}; dizi
 *       ise 1. derece).</li>
 *   <li>Klibin kendi süresi: şampiyonun {@code mcKlipSuresi.<klip>}'i, yoksa {@code animasyon.json → mcKlipSuresi.<klip>}.</li>
 * </ol>
 * Döngülü klipte bu "toplam süre"dir; bir turun süresi {@link #tekrar} verilmişse toplam / tekrar, değilse klibin kendi süresi.
 */
public final class Baglama {
	/** İlk (ya da tek) klip. */
	public final Klip klip;
	/** {@link #sirayla}: tetikleyici her geldiğinde sıradaki klip (ilk eleman {@link #klip}); null = tek klip. */
	private Klip @Nullable [] sira;
	private @Nullable String toplamAnahtari, tekrarAnahtari;
	private boolean vanilyaSavurma;
	/** Veriden çözülmüş değerler (sn); {@link #coz} doldurur. */
	private float klipSuresi, toplamSure, tekrarSayisi;

	Baglama(Klip klip) {
		this.klip = klip;
	}

	/**
	 * Tetikleyici her geldiğinde sıradaki klip oynar (varlık başına sayaç; düz vuruşta soldan / sağdan / yukarıdan savurma
	 * sırası). Süre kuralı bütün sırada aynıdır (düz vuruşta sunucunun aralığı; değilse ilk klibin süresi).
	 */
	public Baglama sirayla(Klip... digerleri) {
		Klip[] s = new Klip[digerleri.length + 1];
		s[0] = klip;
		System.arraycopy(digerleri, 0, s, 1, digerleri.length);
		this.sira = s;
		return this;
	}

	public int klipSayisi() {
		return sira == null ? 1 : sira.length;
	}

	/** Sıradaki {@code i}. klip (sırayı aşan sayı başa döner). */
	public Klip klip(int i) {
		return sira == null ? klip : sira[Math.floorMod(i, sira.length)];
	}

	/** Bu bağlamanın kliplerinden biri mi (testler). */
	public boolean iceriyor(@Nullable Klip k) {
		for (int i = 0; i < klipSayisi(); i++) {
			if (klip(i) == k) return true;
		}
		return false;
	}

	/** Toplam süre yeteneğin bu anahtarından (ör. {@code "sure"}, {@code "gecikme"}, {@code "kanal"}). */
	public Baglama toplam(String anahtar) {
		this.toplamAnahtari = anahtar;
		return this;
	}

	/** Döngülü klip toplam sürede kaç tur atar: yeteneğin bu anahtarından (ör. {@code "donus"}). */
	public Baglama tekrar(String anahtar) {
		this.tekrarAnahtari = anahtar;
		return this;
	}

	/** Önizlemede ({@code ModelTest}) çekilecek kareler (ilerleme oranı); null = %20, %40, %70. */
	private float @Nullable [] onizleme;

	/**
	 * Önizleme kareleri (yalnız {@code model_onizleme.py} kontak sayfası; oyunu etkilemez): vuruş / hazırlık anı varsayılan
	 * %20-40-70'e düşmüyorsa onu yakalayan oranları ver (ör. vuruşu 0,63'te inen klip için {@code onizleme(0.45F, 0.63F, 0.8F)}).
	 */
	public Baglama onizleme(float... oranlar) {
		this.onizleme = oranlar.clone();
		return this;
	}

	public float @Nullable [] onizlemeKareleri() {
		return onizleme;
	}

	/** Klip oynarken vanilya kol sallaması da sürsün (varsayılan: klip varken bastırılır, kol iki kez oynamasın). */
	public Baglama vanilyaSavurmaKalsin() {
		this.vanilyaSavurma = true;
		return this;
	}

	public boolean vanilyaSavurma() {
		return vanilyaSavurma;
	}

	/** Açılışta bir kez: süreleri veriden okur; eksikse oyunu açtırmaz (sessizce yanlış hızda oynamasın). */
	void coz(String sampiyon, int tetik) {
		LolVeri.Sampiyon veri = LolVeri.get(sampiyon);
		klipSuresi = klipSuresi(sampiyon, veri, klip);
		for (int i = 1; i < klipSayisi(); i++) klipSuresi(sampiyon, veri, klip(i)); // sıradakilerin süresi de veride olsun
		LolVeri.Yetenek y = veri != null && tetik >= 0 && tetik < 4 ? veri.yetenek(tetik) : null;
		toplamSure = anahtar(sampiyon, tetik, y, toplamAnahtari);
		tekrarSayisi = anahtar(sampiyon, tetik, y, tekrarAnahtari);
	}

	private static float anahtar(String sampiyon, int tetik, LolVeri.@Nullable Yetenek y, @Nullable String anahtar) {
		if (anahtar == null) return 0;
		if (y == null || !y.var(anahtar)) {
			throw new IllegalStateException(sampiyon + " modeli: tetikleyici " + tetik + " için '" + anahtar
					+ "' anahtarı veride yok (lol/sampiyonlar/" + sampiyon + ".json → yetenekler)");
		}
		return (float) y.d(anahtar, 1);
	}

	static float klipSuresi(String sampiyon, LolVeri.@Nullable Sampiyon veri, Klip klip) {
		JsonObject ozel = veri == null ? null : veri.nesne("mcKlipSuresi");
		if (ozel != null && ozel.has(klip.ad)) return ozel.get(klip.ad).getAsFloat();
		JsonObject ortak = LolVeri.animasyon().getAsJsonObject("mcKlipSuresi");
		if (ortak != null && ortak.has(klip.ad)) return ortak.get(klip.ad).getAsFloat();
		throw new IllegalStateException(sampiyon + " modeli: '" + klip.ad + "' klibinin süresi veride yok. Ortak klip: "
				+ "lol/animasyon.json → mcKlipSuresi; şampiyonun kendi klibi: lol/sampiyonlar/" + sampiyon + ".json → mcKlipSuresi");
	}

	/** Klibin (döngülüyse bütün döngünün) süresi, tick. @param sunucuTick sunucunun yolladığı süre (0 = yok) */
	public float toplamTick(int tetik, int sunucuTick) {
		if (tetik == com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.DUZ_VURUS && sunucuTick > 0) {
			JsonObject a = LolVeri.animasyon();
			float sn = sunucuTick / 20F * a.get("mcDuzVurusOrani").getAsFloat();
			return 20 * Math.max(a.get("mcDuzVurusEnKisa").getAsFloat(), Math.min(a.get("mcDuzVurusEnUzun").getAsFloat(), sn));
		}
		if (sunucuTick > 0) return sunucuTick;
		return 20 * (toplamSure > 0 ? toplamSure : klipSuresi);
	}

	/** Bir turun süresi, tick (döngüsüz klipte toplam süreyle aynı). */
	public float turTick(float toplamTick) {
		if (!klip.dongulu()) return toplamTick;
		return tekrarSayisi > 0 ? toplamTick / tekrarSayisi : 20 * klipSuresi;
	}
}
