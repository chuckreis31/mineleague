package com.kuzencraft.sampiyonlar.client.efekt;

import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.ustte;

import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.network.GorunumPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.phys.Vec3;

/**
 * Baş üstü kitle kontrol çubuğu (Ar-Ge 23 A5): sersemletme, kök, susturma, alay, havaya kaldırma, büyüleme, korku, bastırma,
 * dönüşüm sürerken can (ve kaynak) çubuğunun altında daralan beyaz süre çubuğu ve altında durum adı (SERSEMLEDİ / STUNNED;
 * {@code sampiyonlar.savas.kk.<tür>}). Süre sunucudan ({@code KitleKontrol.kkDurumu} → {@link GorunumPayload}: bitiş oyun
 * zamanı + toplam), istemci kendi saatiyle daraltır; sisteki birimin satırı gelmediği için çubuğu da yoktur.
 */
public final class KkCubugu {
	public static final int ZEMIN = 0x18181C, DOLGU = 0xF4F4F4;
	/** Testler için: son karede çizilen durum adları. */
	public static final List<String> CIZILEN = new ArrayList<>();
	private static long sonKare = -1;

	private KkCubugu() {}

	/** Türün çeviri anahtarı ({@code sampiyonlar.savas.kk.sersem}...). */
	public static String anahtar(int tur) {
		KitleKontrol.KkTuru[] t = KitleKontrol.KkTuru.values();
		if (tur <= 0 || tur >= t.length) return null;
		return "sampiyonlar.savas.kk." + t[tur].name().toLowerCase(Locale.ROOT);
	}

	/**
	 * @param tepe, uzun, kalin can çubuğununkiler @param kaynak altında kaynak çubuğu var mı
	 */
	static void ciz(Ciz c, GorunumPayload.Satir s, Vec3 tepe, float uzun, float kalin, boolean kaynak) {
		long kare = (long) Math.floor(c.zaman * 1000);
		if (kare != sonKare) {
			sonKare = kare;
			CIZILEN.clear();
		}
		float[] kk = Gorunum.kk(s, c.kesir);
		String anahtar = anahtar(s.kk());
		if (kk == null || anahtar == null) return;
		Vec3 bakis = tepe.subtract(c.kamera);
		Vec3 sag = new Vec3(-bakis.z, 0, bakis.x);
		if (sag.lengthSqr() < 1.0E-6) return;
		sag = sag.normalize();
		Vec3 ust = sag.cross(bakis).normalize();
		if (ust.y < 0) ust = ust.scale(-1);
		var rt = ustte("beyaz");
		double ust0 = -CanCubugu.altKenar(kalin, kaynak) - kalin * 0.65; // vurgu şeridinin (SampiyonTanima.SERIT) altında
		double h = kalin * 0.5, yarim = uzun * 0.42, kenar = kalin * 0.18;
		double y1 = ust0, y0 = ust0 - h;
		int koyu = renk(ZEMIN, 1, false), dolu = renk(DOLGU, 1, false);
		// Çerçeve (üst, alt, sol, sağ) + dolu / boş: üst üste binmez
		c.dortgen(rt, tepe, sag, ust, -yarim - kenar, yarim + kenar, y1, y1 + kenar, koyu);
		c.dortgen(rt, tepe, sag, ust, -yarim - kenar, yarim + kenar, y0 - kenar, y0, koyu);
		c.dortgen(rt, tepe, sag, ust, -yarim - kenar, -yarim, y0, y1, koyu);
		c.dortgen(rt, tepe, sag, ust, yarim, yarim + kenar, y0, y1, koyu);
		double bitis = -yarim + 2 * yarim * kk[0];
		if (bitis > -yarim) c.dortgen(rt, tepe, sag, ust, -yarim, bitis, y0, y1, dolu);
		if (bitis < yarim) c.dortgen(rt, tepe, sag, ust, bitis, yarim, y0, y1, koyu);
		String ad = I18n.get(anahtar);
		CIZILEN.add(ad);
		Vec3 yazi = tepe.add(ust.scale(y0 - kenar - kalin * 0.5));
		c.yazi(yazi, ad, 0xFFFFFFFF, 0.62F * Math.max(1, uzun / 1.3F));
	}
}
