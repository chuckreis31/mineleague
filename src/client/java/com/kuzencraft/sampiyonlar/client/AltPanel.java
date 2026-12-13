package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.network.StatPayload;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * Alt orta HUD'un ortak yerleşimi (LoL'deki alt panel düzeni; çizimler özgün): solda istatistik kutusu (maçta, {@link IstatistikHud}), portre + seviye + TP, ortada
 * ana rün + şampiyon pasifi + 4 yetenek + 2 sihirdar büyüsü ve altında can/mana çubukları, sağda 6 eşya + totem ve altın.
 * <p>
 * Bütün parçalar (YetenekHud, StatHud, BuyuHud, RunHud, EsyaHud) aynı yerel koordinatlarda çizer: {@link #ac} panelin
 * sol üst köşesine taşır ve ölçekler; ölçek ekran genişliğine göre küçülür ki minimap ve dar pencerelerde çakışmasın.
 * Bu sınıf kendisi de bir HUD parçası: arka plakaları ve portreyi çizer (öbür parçalardan önce).
 */
public class AltPanel implements HudElement {
	// --- Yerel yerleşim (ölçek 1'de GUI pikseli) ---
	/** Portre (kare, yuvarlatılmış köşe hissi için çerçeveli) */
	public static final int PORTRE_X = 3, PORTRE_Y = 10, PORTRE = 34;
	/** Ana plaka: rün + yetenekler + büyüler + çubuklar */
	public static final int ANA_X = 40;
	public static final int UST = 5;
	public static final int RUN = 16, RUN_X = ANA_X + 4, RUN_Y = UST + 3;
	/** Şampiyon pasifi (Ar-Ge 23 A7; LoL'deki gibi Q'nun solunda, ana rün onun soluna kaydı). */
	public static final int PASIF = 18, PASIF_X = RUN_X + RUN + 3, PASIF_Y = UST + 2;
	public static final int YETENEK = 22, YETENEK_ARA = 24, YETENEK_X = PASIF_X + PASIF + 3;
	public static final int BUYU = 18, BUYU_ARA = 20, BUYU_X = YETENEK_X + 4 * YETENEK_ARA + 2, BUYU_Y = UST + 2;
	public static final int ANA_SAG = BUYU_X + 2 * BUYU_ARA + 2;
	public static final int CUBUK_X = ANA_X + 4, CUBUK_W = ANA_SAG - 4 - CUBUK_X;
	public static final int CAN_Y = UST + YETENEK + 6, CAN_H = 10, MANA_Y = CAN_Y + CAN_H + 1, MANA_H = 7;
	/** Eşya plakası */
	public static final int ESYA_X = ANA_SAG + 4, ESYA = 16, ESYA_ARA = 17;
	public static final int TOTEM_X = ESYA_X + 4 + 3 * ESYA_ARA + 2;
	public static final int ESYA_SAG = TOTEM_X + ESYA + 4;
	public static final int ALTIN_Y = UST + 2 * ESYA_ARA + 3;
	public static final int YUKSEKLIK = MANA_Y + MANA_H + 4;

	// --- Renkler (özgün palet; LoL'ün renk mantığı: dost mavi, rakip kırmızı, can yeşil, mana mavi, altın sarı) ---
	public static final int PLAKA = 0xE60C1218, PLAKA_IC = 0xFF161F27, KENAR = 0xFF6E5E36, KENAR_ACIK = 0xFFB89A52,
			ALTIN = 0xFFF0C860, YAZI = 0xFFE8E4D8, SOLUK = 0xFF8C8C80;

	/** Panelin ekrandaki yeri: sol üst köşe ve ölçek. */
	public record Yer(float x, float y, float olcek, int genislik) {
		public float alt() {
			return y + YUKSEKLIK * olcek;
		}

		public float ust() {
			return y;
		}

		/** Yerel (x, y) → ekran. */
		public int ekranX(float yerel) {
			return Math.round(x + yerel * olcek);
		}

		public int ekranY(float yerel) {
			return Math.round(y + yerel * olcek);
		}
	}

	/** Eşya plakası çizilsin mi (maçta)? */
	public static boolean esyaPlakasi() {
		return EsyaHud.durum.mac();
	}

	/** Panel görünüyor mu? (şampiyon seçili, LoL istatistikleri geldi, yaratıcı modda değil) */
	public static boolean gorunur() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && SampiyonlarClient.stat.aktif() && !SampiyonlarClient.durum.sampiyon().isEmpty()
				&& !mc.player.getAbilities().instabuild && (!mc.player.isSpectator() || EsyaHud.durum.mac());
	}

	/** Panelin genişliği (maç dışında eşya plakası yok). */
	public static int genislik() {
		return esyaPlakasi() ? ESYA_SAG : ANA_SAG;
	}

	/**
	 * Panelin yeri: alt ortada; minimapla çakışacaksa önce küçülür (en az %75), o da yetmezse minimap yukarı kalkar
	 * ({@link MinimapHud#yer}) ve panel tam boyda kalır. Maç dışında vanilla hotbarın üstünde durur.
	 */
	public static Yer yer(int w, int h) {
		int gen = genislik();
		// İstatistik kutusu portrenin soluna taşar (IstatistikHud): panel ortada kalır, taşan kısım da ekrana sığsın
		float olcek = Math.min(1F, (w - 8) / (float) (gen + 2 * IstatistikHud.solTasma()));
		if (esyaPlakasi()) {
			int mmX = w - MinimapHud.boyut(h) - 4;
			float sigar = 2F * (mmX - 4 - w / 2F) / gen;
			if (sigar >= 0.75F) olcek = Math.min(olcek, sigar);
		}
		float alt = esyaPlakasi() ? h - 1 : h - 24;
		return new Yer(w / 2F - gen * olcek / 2F, alt - YUKSEKLIK * olcek, olcek, gen);
	}

	public static Yer yer(GuiGraphicsExtractor g) {
		return yer(g.guiWidth(), g.guiHeight());
	}

	/** Pozu panele taşı (çağıran popMatrix yapar). */
	public static Yer ac(GuiGraphicsExtractor g) {
		Yer y = yer(g);
		g.pose().pushMatrix();
		g.pose().translate(y.x(), y.y());
		g.pose().scale(y.olcek(), y.olcek());
		return y;
	}

	/** Panelin üst kenarı (ekran); üstüne çıkan yazılar (eylem çubuğu, ölüm özeti) bunu geçmesin. */
	public static int ust(GuiGraphicsExtractor g) {
		return ust(g.guiWidth(), g.guiHeight());
	}

	public static int ust(int w, int h) {
		if (!gorunur()) return h - 22 - 27;
		Yer y = yer(w, h);
		// Seviye atlama yazısı ve okları panelin 22 birim üstüne kadar çıkar; etki çubuğu (EtkiHud) 14 birim
		int ust = (SampiyonlarClient.stat.puan() > 0 ? 24 : 12) + CephaneHud.yukseklik(); // mermi göstergesi (CephaneHud) de
		if (EtkiHud.gorunur()) ust = Math.max(ust, 1 - EtkiHud.Y);
		return (int) Math.floor(y.y() - ust * y.olcek());
	}

	// --- Ortak çizim yardımcıları ---

	/** Özgün plaka: koyu dolgu, iki tonlu ince kenar, üst kenarda açık çizgi. */
	public static void plaka(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
		g.fill(x0, y0, x1, y1, PLAKA);
		g.outline(x0, y0, x1 - x0, y1 - y0, KENAR);
		g.fill(x0 + 1, y0, x1 - 1, y0 + 1, KENAR_ACIK);
		// Köşe süsleri (küçük kareler)
		for (int[] k : new int[][] {{x0 - 1, y0 - 1}, {x1 - 2, y0 - 1}, {x0 - 1, y1 - 2}, {x1 - 2, y1 - 2}}) {
			g.fill(k[0], k[1], k[0] + 3, k[1] + 3, KENAR_ACIK);
		}
	}

	/** Yuva çerçevesi: koyu iç, ince kenar. */
	public static void yuva(GuiGraphicsExtractor g, int x, int y, int boyut, int kenar) {
		g.fill(x, y, x + boyut, y + boyut, PLAKA_IC);
		g.outline(x - 1, y - 1, boyut + 2, boyut + 2, kenar);
	}

	/**
	 * Bekleme karartması (LoL'deki gibi saat yönünde açılan gölge): {@code kalan} 1 → bütün yuva karanlık, 0 → açık.
	 * Gölge 12 yönünden başlayıp saat yönünde çekilir; ayrıca bütün yuva hafifçe kısılır.
	 */
	public static void saatKarartmasi(GuiGraphicsExtractor g, int x, int y, int boyut, double kalan) {
		if (kalan <= 0) return;
		g.fill(x, y, x + boyut, y + boyut, 0x50000000);
		double sinir = (1 - Math.min(1, kalan)) * Math.PI * 2;
		double m = boyut / 2.0;
		for (int sy = 0; sy < boyut; sy++) {
			int bas = -1;
			for (int sx = 0; sx <= boyut; sx++) {
				boolean koyu = false;
				if (sx < boyut) {
					double dx = sx + 0.5 - m, dy = sy + 0.5 - m;
					double a = Math.atan2(dx, -dy);
					if (a < 0) a += Math.PI * 2;
					koyu = a >= sinir;
				}
				if (koyu && bas < 0) bas = sx;
				else if (!koyu && bas >= 0) {
					g.fill(x + bas, y + sy, x + sx, y + sy + 1, 0x90000000);
					bas = -1;
				}
			}
		}
	}

	/** Bekleme saniyesi (LoL: 1 sn altında ondalıklı) yuvanın ortasında; uzun sayı küçük yazılır. */
	public static void beklemeYazisi(GuiGraphicsExtractor g, Font f, int x, int y, int boyut, int kalanTick) {
		String sn = kalanTick >= 20 ? String.valueOf((kalanTick + 19) / 20) : String.format("%.1f", kalanTick / 20.0);
		float o = f.width(sn) > boyut - 2 ? (boyut - 2F) / f.width(sn) : 1F;
		g.pose().pushMatrix();
		g.pose().translate(x + boyut / 2F, y + boyut / 2F);
		g.pose().scale(o, o);
		g.text(f, sn, -f.width(sn) / 2, -4, 0xFFFFFFFF, true);
		g.pose().popMatrix();
	}

	/** Küçük yazı (ölçekli). */
	public static void kucukYazi(GuiGraphicsExtractor g, Font f, String s, float x, float y, float olcek, int renk, boolean golge) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(olcek, olcek);
		g.text(f, s, 0, 0, renk, golge);
		g.pose().popMatrix();
	}

	/** Altın sikkesi (özgün çizim: iki tonlu daire hissi). */
	public static void sikke(GuiGraphicsExtractor g, int x, int y) {
		g.fill(x + 1, y, x + 6, y + 7, 0xFF8A6A1A);
		g.fill(x, y + 1, x + 7, y + 6, 0xFF8A6A1A);
		g.fill(x + 1, y + 1, x + 6, y + 6, 0xFFE8B83A);
		g.fill(x + 2, y + 2, x + 5, y + 5, 0xFFFFE07A);
		g.fill(x + 3, y + 2, x + 4, y + 5, 0xFFB8862A);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (!gorunur()) return;
		Minecraft mc = Minecraft.getInstance();
		Font f = mc.font;
		StatPayload s = SampiyonlarClient.stat;
		Champion c = ChampionRegistry.get(SampiyonlarClient.durum.sampiyon());
		boolean olu = mc.player.isSpectator() || MacHud.durum.oluSn() > 0 && MacHud.durum.asama() == 2;

		// Ölüyken dünya grileşir (LoL'deki gibi): yarı saydam gri örtü
		if (olu) g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0x55303438);

		Yer y = ac(g);
		// Ana plaka ve eşya plakası
		plaka(g, ANA_X, 0, ANA_SAG, YUKSEKLIK);
		if (esyaPlakasi()) plaka(g, ESYA_X, 0, ESYA_SAG, YUKSEKLIK);

		// Portre: ana plakanın soluna taşan kare çerçeve, altında seviye rozeti, solunda TP çubuğu
		int px = PORTRE_X, py = PORTRE_Y;
		g.fill(px - 3, py - 3, px + PORTRE + 3, py + PORTRE + 3, 0xFF0A0E12);
		g.outline(px - 3, py - 3, PORTRE + 6, PORTRE + 6, KENAR);
		g.outline(px - 2, py - 2, PORTRE + 4, PORTRE + 4, KENAR_ACIK);
		if (c != null) g.blit(RenderPipelines.GUI_TEXTURED, Dokular.portre(c.id()), px, py, 0, 0, PORTRE, PORTRE, PORTRE, PORTRE);
		// TP: portrenin alt kenarında mor ince çubuk
		if (s.tpGerekli() > 0) {
			int dolu = (int) ((long) PORTRE * s.tp() / Math.max(1, s.tpGerekli()));
			g.fill(px, py + PORTRE - 2, px + PORTRE, py + PORTRE, 0xC0201830);
			g.fill(px, py + PORTRE - 2, px + Math.min(PORTRE, dolu), py + PORTRE, 0xFFA868F0);
		}
		if (olu) {
			g.fill(px, py, px + PORTRE, py + PORTRE, 0xB0101010);
			int sn = MacHud.durum.oluSn();
			if (sn > 0) {
				String t = String.valueOf(sn);
				g.pose().pushMatrix();
				g.pose().translate(px + PORTRE / 2F, py + PORTRE / 2F);
				g.pose().scale(2, 2);
				g.text(f, t, -f.width(t) / 2, -4, 0xFFFF6A5A, true);
				g.pose().popMatrix();
			}
		}
		// Seviye rozeti (portrenin sol altında)
		String sv = String.valueOf(s.seviye());
		int rw = Math.max(11, f.width(sv) + 4), rx = px - 4, ry = py + PORTRE - 8;
		g.fill(rx, ry, rx + rw, ry + 11, 0xFF0A0E12);
		g.outline(rx, ry, rw, 11, KENAR_ACIK);
		g.text(f, sv, rx + (rw - f.width(sv)) / 2 + 1, ry + 2, YAZI, false);
		g.pose().popMatrix();
	}
}
