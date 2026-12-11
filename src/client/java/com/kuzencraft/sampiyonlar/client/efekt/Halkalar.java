package com.kuzencraft.sampiyonlar.client.efekt;

import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.ustte;

import com.kuzencraft.sampiyonlar.client.Gorus;
import com.kuzencraft.sampiyonlar.mac.OrmanCanavari;
import com.kuzencraft.sampiyonlar.network.GorunumPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Dünya içi güç halkaları (Ar-Ge 23 A3) ve orman canavarının çekme sınırı (A9). Veri sunucudan ({@link Gorunum}): yalnız
 * izleyenin gördüğü birimler gelir, sisteki rakibin halkası hiç çizilmez. Hepsi özgün çizim ({@link Ciz} yapı taşları):
 * <ul>
 *   <li>Mavi güç: ayak altında dönen mavi çember + yörüngede dört mavi yıldız (rün).</li>
 *   <li>Kırmızı güç: ayak çevresinde titreşen kızıl alev dilleri + koyu kızıl çember.</li>
 *   <li>Baron Eli: geniş mor çember ters yönde döner, mor kıvılcımlar yükselir; güçlendirilmiş geri çağırmada gövdeyi
 *       saran mor sarmal; Baron'lu minyonda mor aura.</li>
 *   <li>Ejderha Yönü (Kadim): beyaz-altın alev halkası.</li>
 *   <li>Büyü kalkanı (Banshee / Gecenin Kıyısı / yetenek): gövdeyi saran, dönen mor koruyucu küre.</li>
 * </ul>
 * Kendi şampiyonunda birinci şahısta çizilmez (ekranı kaplamasın); üçüncü şahısta çizilir.
 */
public final class Halkalar {
	public static final int MAVI = 0x3C8CFF, KIRMIZI = 0xFF4A1C, BARON = 0xA040FF, YON = 0xFFE6A0, KALKAN = 0x7A30E8,
			SABIR = 0xFFB040, SABIR_DONUS = 0x7AA0C8;
	/** Testler için: son karede çizilen halkalar ("kimlik:tür"). */
	public static final List<String> CIZILEN = new ArrayList<>();

	private Halkalar() {}

	static void ciz(Ciz c) {
		CIZILEN.clear();
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || Gorunum.bos()) return;
		for (Map.Entry<Integer, GorunumPayload.Satir> en : Gorunum.satirlar().entrySet()) {
			GorunumPayload.Satir s = en.getValue();
			if ((s.bitler() & (GorunumPayload.MAVI | GorunumPayload.KIRMIZI | GorunumPayload.BARON | GorunumPayload.YON
					| GorunumPayload.BUYU_SIPERI | GorunumPayload.GUCLU_DONUS | GorunumPayload.BARON_MINYON)) == 0) continue;
			Entity e = mc.level.getEntity(en.getKey());
			if (!(e instanceof LivingEntity l) || !l.isAlive() || Ciz.kendiGozunden(e) || Gorus.sisde(e)) continue;
			if (mc.player != null && e.isInvisibleTo(mc.player)) continue;
			Vec3 ayak = l.getPosition(c.kesir).add(0, 0.06, 0);
			float boy = Math.max(0.6F, l.getBbHeight()), gen = Math.max(0.5F, l.getBbWidth());
			float t = c.zaman;
			float yakin = mc.player != null && e == mc.player ? 0.75F : 1F;
			if (s.var(GorunumPayload.MAVI)) mavi(c, ayak, gen, t, yakin, en.getKey());
			if (s.var(GorunumPayload.KIRMIZI)) kirmizi(c, ayak, gen, t, yakin, en.getKey());
			if (s.var(GorunumPayload.BARON)) baron(c, ayak, gen, t, yakin, en.getKey());
			if (s.var(GorunumPayload.YON)) yon(c, ayak, gen, t, yakin, en.getKey());
			if (s.var(GorunumPayload.BUYU_SIPERI)) kalkan(c, ayak, boy, gen, t, en.getKey());
			if (s.var(GorunumPayload.GUCLU_DONUS)) sarmal(c, ayak, boy, gen, t, en.getKey());
			if (s.var(GorunumPayload.BARON_MINYON)) baronMinyon(c, ayak, boy, gen, t, en.getKey());
		}
		cekmeSinirlari(c);
	}

	/** Mavi güç: dönen mavi çember, yörüngede dört yıldız (rün). */
	private static void mavi(Ciz c, Vec3 ayak, float gen, float t, float a, int id) {
		float r = 0.55F + gen * 0.45F;
		c.yatay(katki("halka_ince"), ayak, r, t * 0.06F, renk(MAVI, 0.85F * a, true));
		c.yatay(katki("daire"), ayak.add(0, -0.01, 0), r * 0.95F, 0, renk(0x123A80, 0.35F * a, true));
		for (int i = 0; i < 4; i++) {
			double ac = t * 0.06 + i * Math.PI / 2;
			Vec3 p = ayak.add(Math.cos(ac) * r, 0.18 + 0.05 * Math.sin(t * 0.2 + i), Math.sin(ac) * r);
			c.kure(katki("yildiz"), p, 0.22F, t * 0.1F, renk(0x8CC8FF, 0.9F * a, true));
		}
		CIZILEN.add(id + ":mavi");
	}

	/** Kırmızı güç: titreşen kızıl alev dilleri. */
	private static void kirmizi(Ciz c, Vec3 ayak, float gen, float t, float a, int id) {
		float r = 0.45F + gen * 0.4F;
		c.yatay(katki("halka_kalin"), ayak.add(0, 0.01, 0), r, -t * 0.04F, renk(0xB01808, 0.7F * a, true));
		int n = 10;
		for (int i = 0; i < n; i++) {
			float ac = (float) (i * Math.PI * 2 / n);
			float titre = 0.75F + 0.25F * (float) Math.sin(t * 0.45 + i * 1.7);
			Vec3 p = ayak.add(Math.cos(ac) * r, 0, Math.sin(ac) * r);
			c.dikey(katki("parilti"), p, 0.26F, 0.5F * titre, ac + (float) Math.PI / 2, 0.15F, renk(KIRMIZI, 0.85F * a, true));
		}
		CIZILEN.add(id + ":kirmizi");
	}

	/** Baron Eli: geniş mor çember (ters yönde) + yükselen mor kıvılcımlar. */
	private static void baron(Ciz c, Vec3 ayak, float gen, float t, float a, int id) {
		float r = 0.75F + gen * 0.5F;
		c.yatay(katki("halka_kalin"), ayak.add(0, 0.02, 0), r, -t * 0.05F, renk(BARON, 0.75F * a, true));
		c.yatay(katki("halka_ince"), ayak.add(0, 0.03, 0), r * 1.12F, t * 0.03F, renk(0xD8A0FF, 0.6F * a, true));
		for (int i = 0; i < 5; i++) {
			float evre = ((t * 0.035F) + i / 5F) % 1F;
			double ac = i * 1.256 + t * 0.02;
			Vec3 p = ayak.add(Math.cos(ac) * r * 0.9, evre * 1.4, Math.sin(ac) * r * 0.9);
			c.kure(katki("parilti"), p, 0.18F * (1 - evre), 0, renk(0xC070FF, (1 - evre) * a, true));
		}
		CIZILEN.add(id + ":baron");
	}

	/** Ejderha Yönü: beyaz-altın alev halkası (Kırmızı'dan geniş, daha uzun ve yavaş alevler). */
	private static void yon(Ciz c, Vec3 ayak, float gen, float t, float a, int id) {
		float r = 0.9F + gen * 0.5F;
		c.yatay(katki("halka_ince"), ayak.add(0, 0.04, 0), r, t * 0.02F, renk(0xFFF4D0, 0.8F * a, true));
		int n = 14;
		for (int i = 0; i < n; i++) {
			float ac = (float) (i * Math.PI * 2 / n + t * 0.01);
			float titre = 0.7F + 0.3F * (float) Math.sin(t * 0.3 + i * 2.3);
			Vec3 p = ayak.add(Math.cos(ac) * r, 0, Math.sin(ac) * r);
			int rgb = i % 2 == 0 ? YON : 0xFFFFFF;
			c.dikey(katki("parilti"), p, 0.3F, 0.7F * titre, ac + (float) Math.PI / 2, -0.1F, renk(rgb, 0.75F * a, true));
		}
		CIZILEN.add(id + ":yon");
	}

	/** Büyü kalkanı: gövdeyi saran, dönen mor küre (iki halka + parıltı). */
	private static void kalkan(Ciz c, Vec3 ayak, float boy, float gen, float t, int id) {
		Vec3 m = ayak.add(0, boy * 0.55, 0);
		float b = Math.max(boy, gen) * 1.35F;
		float nabiz = 0.85F + 0.15F * (float) Math.sin(t * 0.25);
		// Katkı karışımı açık gökte beyaza doyar: doygun mor, düşük parlaklık
		c.kure(katki("halka_kalin"), m, b, t * 0.05F, renk(KALKAN, 0.45F * nabiz, true));
		c.kure(katki("halka_ince"), m, b * 1.05F, -t * 0.08F, renk(0xA070FF, 0.4F * nabiz, true));
		c.kure(katki("parilti"), m, b * 0.9F, 0, renk(0x4A10A0, 0.3F, true));
		CIZILEN.add(id + ":kalkan");
	}

	/** Güçlendirilmiş geri çağırma (Baron Eli): gövdeyi saran yükselen mor sarmal. */
	private static void sarmal(Ciz c, Vec3 ayak, float boy, float gen, float t, int id) {
		float r = 0.55F + gen * 0.3F;
		int n = 18;
		for (int kol = 0; kol < 2; kol++) {
			for (int i = 0; i < n; i++) {
				float y = i / (float) n;
				double ac = y * Math.PI * 4 + t * 0.25 + kol * Math.PI;
				Vec3 p = ayak.add(Math.cos(ac) * r, y * boy * 1.2, Math.sin(ac) * r);
				c.kure(katki("parilti"), p, 0.2F, 0, renk(kol == 0 ? BARON : 0xE0B0FF, 0.9F * (1 - y * 0.5F), true));
			}
		}
		CIZILEN.add(id + ":sarmal");
	}

	/** Baron Eli'nin güçlendirdiği minyon: mor aura. */
	private static void baronMinyon(Ciz c, Vec3 ayak, float boy, float gen, float t, int id) {
		float r = 0.4F + gen * 0.6F;
		c.yatay(katki("halka_ince"), ayak, r, t * 0.07F, renk(BARON, 0.8F, true));
		c.kure(katki("parilti"), ayak.add(0, boy * 0.5, 0), Math.max(boy, gen) * 1.4F, 0, renk(0x6A20B0, 0.35F, true));
		CIZILEN.add(id + ":baron_minyon");
	}

	// --- A9: orman canavarının sabrı -----------------------------------------------------------------------------------

	/** Saldırıya geçmiş canavarın kampı çevresinde çekme sınırı halkası (tasma yarıçapı, json {@code orman.tasma}). */
	private static void cekmeSinirlari(Ciz c) {
		Minecraft mc = Minecraft.getInstance();
		for (GorunumPayload.Canavar k : Gorunum.canavarlar().values()) {
			if (!(mc.level.getEntity(k.kimlik()) instanceof OrmanCanavari m) || !m.isAlive()) continue;
			Vec3 ev = new Vec3(k.evX(), k.evY() + 0.08, k.evZ());
			if (ev.distanceToSqr(c.kamera) > 60 * 60) continue;
			int parca = 72;
			int argb = renk(k.donuyor() ? SABIR_DONUS : SABIR, 0.55F, true);
			Vec3 onceki = null;
			for (int i = 0; i <= parca; i++) {
				double a = i * Math.PI * 2 / parca + c.zaman * 0.004;
				Vec3 n = new Vec3(ev.x + Math.cos(a) * k.tasma(), ev.y, ev.z + Math.sin(a) * k.tasma());
				if (onceki != null && i % 2 == 0) c.zeminSerit(katki("serit"), onceki, n, 0.12F, argb, 0, 1);
				onceki = n;
			}
			CIZILEN.add(k.kimlik() + ":cekme");
		}
	}

	/**
	 * Sabır oranı (1 = dolu, 0 = sıfırlanıyor): canavarın kampına ve kovaladığına uzaklığı tasmaya göre (sıfırlanma
	 * {@code OrmanCanavari}'de: kamptan tasmadan uzak ya da hedef 2×tasmadan uzak). Dönüyorsa 0.
	 */
	public static float sabirOrani(OrmanCanavari m, GorunumPayload.Canavar k) {
		if (k.donuyor()) return 0;
		double ev = Math.hypot(m.getX() - k.evX(), m.getZ() - k.evZ());
		float o = (float) (1 - ev / Math.max(0.1, k.tasma()));
		if (k.hedef() >= 0 && Minecraft.getInstance().level.getEntity(k.hedef()) instanceof Entity h) {
			o = Math.min(o, (float) (1 - h.distanceTo(m) / Math.max(0.1, 2 * k.tasma())));
		}
		return Math.max(0, Math.min(1, o));
	}

	/** Testler için: son çizilen sabır oranı (çizilmediyse -1). */
	public static volatile float sonSabir = -1;

	/** Can çubuğunun üstünde ince sabır çubuğu (A9): amber dolu kısım daralır; dönerken mavi-gri ve boş. */
	static void sabir(Ciz c, OrmanCanavari m, Vec3 tepe, float uzun, float kalin) {
		GorunumPayload.Canavar k = Gorunum.canavarlar().get(m.getId());
		if (k == null) return;
		float o = sabirOrani(m, k);
		sonSabir = o;
		Vec3 bakis = tepe.subtract(c.kamera);
		Vec3 sag = new Vec3(-bakis.z, 0, bakis.x);
		if (sag.lengthSqr() < 1.0E-6) return;
		sag = sag.normalize();
		Vec3 ust = sag.cross(bakis).normalize();
		if (ust.y < 0) ust = ust.scale(-1);
		var rt = ustte("beyaz");
		double kenar = kalin * 0.3, y0 = kalin / 2.0 + kenar + kalin * 0.25, y1 = y0 + kalin * 0.4, yarim = uzun / 2.0;
		int koyu = renk(CanCubugu.ZEMIN, 1, false);
		int dolu = renk(k.donuyor() ? SABIR_DONUS : o < 0.3F ? 0xFF5030 : SABIR, 1, false);
		c.dortgen(rt, tepe, sag, ust, -yarim - kenar, yarim + kenar, y1, y1 + kenar * 0.6, koyu);
		c.dortgen(rt, tepe, sag, ust, -yarim - kenar, -yarim, y0, y1, koyu);
		c.dortgen(rt, tepe, sag, ust, yarim, yarim + kenar, y0, y1, koyu);
		double b = -yarim + uzun * (k.donuyor() ? 1 : o);
		if (b > -yarim) c.dortgen(rt, tepe, sag, ust, -yarim, b, y0, y1, dolu);
		if (b < yarim) c.dortgen(rt, tepe, sag, ust, b, yarim, y0, y1, koyu);
	}
}
