package com.kuzencraft.sampiyonlar.client.efekt;

import com.kuzencraft.sampiyonlar.mac.EpikCanavar;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Minyon, canavar, kukla ve çağrılmış birim ({@code Yoldas}) can çubukları (LoL'deki gibi başın üstünde, takım renginde;
 * son vuruşu görebilmek için şart). Kameraya dönük; 28 bloktan uzaktakiler çizilmez.
 * <p>
 * Ar-Ge 27 (sorun 3, 4): ekrandaki boy türüne göre sınırlı ({@code gorunum.json → gosterge → mc<Tür>EnDar/EnGenis}; minyon
 * çubuğu şampiyonunkinden belirgin küçük, yakında da). Yakından uzağa yerleşir: şampiyon bloğunun ({@link SampiyonGorseli})
 * altında kalan çubuk soluklaşır ({@code mcSolukAlfa}; tam canlı minyonunki hiç çizilmez); daha yakın bir minyon çubuğunun altında kalan tam canlı minyonun
 * çubuğu çizilmez (bilgi taşımaz, sakin anda onlarca çubuk iç içe giriyordu), hasar almışsa bir çubuk boyu yukarı kayar,
 * yer yoksa soluk çizilir. Çağrılmış birim, kukla ve canavar gizlenmez.
 * <p>
 * Çizilen her çubuk can çubuğuna bakarak nişanın adayıdır ({@link CubukNisani}; pay {@code mcNisanPayiBirim} × çubuk eni).
 */
final class MinyonGorseli {
	private static final double MENZIL = 28;
	/** Testler: son karede soluk çizilen ve çakıştığı için çizilmeyen minyon çubuğu sayısı. */
	public static int soluk, gizlenen;

	private MinyonGorseli() {}

	private record Aday(LivingEntity m, Vec3 p, double uzak2) {}

	static void ciz(Ciz c) {
		var level = Minecraft.getInstance().level;
		if (level == null) return;
		// Şampiyon blokları önce yerleşir: minyon çubuğu onların altında kalırsa soluklaşır
		SampiyonGorseli.hazirla(c);
		List<Aday> adaylar = new ArrayList<>();
		for (Entity e : level.entitiesForRendering()) {
			boolean epik = e instanceof EpikCanavar;
			boolean canavar = e instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari || epik;
			boolean kukla = e instanceof com.kuzencraft.sampiyonlar.champion.Kukla;
			// Çağrılmış birimler (Tibbers, örümcek yavrusu, Hiçlik yaratığı, taret, bitki): minyon gibi takım renginde
			boolean yoldas = e instanceof com.kuzencraft.sampiyonlar.champion.Yoldas;
			if (!(e instanceof Minyon || canavar || kukla || yoldas) || !((LivingEntity) e).isAlive()) continue;
			if (KatmanAnahtari.minyonKapali && e instanceof Minyon) continue; // testler: minyon katmanı
			if (com.kuzencraft.sampiyonlar.client.Gorus.sisde(e)) continue;
			LivingEntity m = (LivingEntity) e;
			Vec3 p = m.getPosition(c.kesir);
			double u2 = p.distanceToSqr(c.kamera);
			if (u2 > MENZIL * MENZIL) continue;
			adaylar.add(new Aday(m, p, u2));
		}
		adaylar.sort(java.util.Comparator.comparingDouble(Aday::uzak2));
		double solukAlfa = GostergeYerlesimi.ayar("mcSolukAlfa");
		float kkYazi = (float) (GostergeYerlesimi.ayar("mcAdEnKucuk") * GostergeYerlesimi.ayar("mcKkYaziOrani"));
		// Can çubuğuna bakarak nişan (CubukNisani): çizilen çubuk aday; ince çubuğa pay çubuk eni oranıyla; kukla şampiyon sınıfında
		double birimPayi = GostergeYerlesimi.ayar("mcNisanPayiBirim");
		List<double[]> yerlesen = new ArrayList<>();
		soluk = 0;
		gizlenen = 0;
		for (Aday a : adaylar) {
			LivingEntity m = a.m;
			Entity e = m;
			boolean epik = e instanceof EpikCanavar;
			boolean canavar = e instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari || epik;
			boolean kukla = e instanceof com.kuzencraft.sampiyonlar.champion.Kukla;
			boolean yoldas = e instanceof com.kuzencraft.sampiyonlar.champion.Yoldas;
			boolean minyon = e instanceof Minyon;
			Vec3 p = a.p;
			float oran = Math.max(0, Math.min(1, m.getHealth() / Math.max(1, m.getMaxHealth())));
			float uzun = yoldas ? (m.getBbWidth() > 1 ? 1.1F : 0.7F) : kukla ? 1.3F : epik ? 3.0F : canavar ? (m.getBbWidth() > 1 ? 1.6F : 0.9F)
					: ((Minyon) m).tur() == Minyon.Tur.KUSATMA || ((Minyon) m).tur() == Minyon.Tur.SUPER ? 1.1F : 0.8F;
			int rgb = yoldas ? CanCubugu.takimRengi(e) : kukla ? (e.getTeam() != null && Minecraft.getInstance().player != null && e.getTeam() == Minecraft.getInstance().player.getTeam()
					? CanCubugu.dost() : CanCubugu.rakip()) : epik ? ((EpikCanavar) m).renk() & 0xFFFFFF : canavar ? 0xFFB040
					: com.kuzencraft.sampiyonlar.client.TakimRengi.renk(((Minyon) m).mavi(), CanCubugu.dost(), CanCubugu.rakip());
			// Son vuruş göstergesi: bir düz vuruşum öldürürse çubuk beyaz (LoL Last Hit Assist), gizlenmez
			boolean sonVurus = minyon && SonVurusGostergesi.oldurur(m);
			if (sonVurus) rgb = SonVurusGostergesi.RENK;
			// Kukla şampiyon yerine geçer: şampiyon çubuğuyla aynı (kalın, 100 canda bir çentik); minyon çubuğu ince
			float kalin = kukla ? 0.13F : epik ? 0.16F : canavar ? 0.1F : uzun * 0.11F;
			// Ekrandaki boy sınırı (türün temel boyuna göre: kuşatma minyonu sıradakinden biraz uzun kalır)
			String tur = kukla ? "Sampiyon" : epik ? "Epik" : canavar ? "Canavar" : yoldas ? "Yoldas" : "Minyon";
			double temel = kukla ? 1.3 : epik ? 3.0 : canavar ? 1.6 : yoldas ? 1.1 : 0.8;
			float s = GostergeYerlesimi.sinirla(c, CanCubugu.yer(c, m, p, kukla ? 0.12 : epik ? 0.5 : 0.35), uzun,
					GostergeYerlesimi.ayar("mc" + tur + "EnDar") * uzun / temel,
					GostergeYerlesimi.ayar("mc" + tur + "EnGenis") * uzun / temel);
			uzun *= s;
			kalin *= s;
			// Kukla (şampiyon gibi): isim etiketinin altında kalsın, üst üste binmesin
			double pay = (kukla ? 0.12 : epik ? 0.5 : 0.35) * Math.max(1, s);
			Vec3 tepe = CanCubugu.yer(c, m, p, pay);
			float alfa = 1;
			double[] e0 = GostergeYerlesimi.ekranda(c, tepe);
			if (e0 != null && !kukla) {
				double w = (uzun / 2.0 + kalin * 0.3) / e0[2], h = (kalin / 2.0 + kalin * 0.3) / e0[2];
				double[] r = {e0[0] - w, e0[0] + w, e0[1] - h, e0[1] + h};
				boolean sampiyonAltinda = false;
				for (double[] b : SampiyonGorseli.EKRAN) sampiyonAltinda |= GostergeYerlesimi.kesisir(r, b);
				if (sampiyonAltinda) {
					// Tam canlı minyonun çubuğu bilgi taşımaz: şampiyon bloğunun altında gizlenir; hasarlı (son vuruş) soluk kalır
					if (minyon && oran > 0.999F && !sonVurus && !KkCubugu.var(Gorunum.satir(m), c.kesir)) {
						gizlenen++;
						continue;
					}
					alfa = (float) solukAlfa;
					soluk++;
				} else if (minyon && cakisir(r, yerlesen)) {
					var satir = Gorunum.satir(m);
					if (oran > 0.999F && !sonVurus && !KkCubugu.var(satir, c.kesir)) {
						gizlenen++;
						continue;
					}
					// Hasarlı: bir çubuk boyu yukarı (son vuruş için okunur kalsın); yer yoksa soluk
					double dy = (r[3] - r[2]) * 1.3;
					double[] yukari = {r[0], r[1], r[2] + dy, r[3] + dy};
					if (!cakisir(yukari, yerlesen)) {
						tepe = tepe.add(GostergeYerlesimi.yukari.scale(dy * e0[2]));
						r = yukari;
					} else {
						alfa = (float) solukAlfa;
						soluk++;
					}
				}
				yerlesen.add(r);
				CubukNisani.aday(m.getId(), false, e0[2], r[0], r[1], r[2], r[3], birimPayi * (r[1] - r[0]));
			} else if (e0 != null) {
				double w = (uzun / 2.0 + kalin * 0.3) / e0[2], h = (kalin / 2.0 + kalin * 0.3) / e0[2];
				CubukNisani.aday(m.getId(), true, e0[2], e0[0] - w, e0[0] + w, e0[1] - h, e0[1] + h, birimPayi * 2 * w);
			}
			// Ar-Ge 23 A6: eriyen iz, kalkan, infaz çizgisi, Ağır Yara, KK çubuğu (görünüm verisi gelen birimde)
			CanCubugu.alfa = alfa;
			float kk = minyon || yoldas || e0 == null ? 0 : GostergeYerlesimi.yaziK(e0[2], kkYazi);
			CanCubugu.birimCiz(c, m, tepe, uzun, kalin, oran, CanCubugu.cubukRengi(m, rgb), kukla ? (int) (m.getMaxHealth() / 100) : 0, false, kk);
			CanCubugu.alfa = 1;
			if (yoldas) CanCubugu.yoldasCizilen++;
			if (sonVurus) SonVurusGostergesi.cizilen++;
			if (m instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari oc) Halkalar.sabir(c, oc, tepe, uzun, kalin);
		}
	}

	private static boolean cakisir(double[] r, List<double[]> liste) {
		for (double[] b : liste) if (GostergeYerlesimi.kesisir(r, b)) return true;
		return false;
	}
}
