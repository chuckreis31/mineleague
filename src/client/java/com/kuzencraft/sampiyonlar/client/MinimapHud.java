package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.client.efekt.Gosterge;
import net.minecraft.world.phys.Vec3;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.network.KampPayload;
import com.kuzencraft.sampiyonlar.network.MinimapPayload;
import com.kuzencraft.sampiyonlar.network.MinimapPayload.Birim;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * LoL minimapi: maçta sağ altta sabit. Modun kurduğu Vadi'nin kuşbakışı dokusu (mavi üs sol alt, kırmızı sağ üst; başka
 * haritada düz zemin), üstünde yapılar, minyonlar, totemler ve şampiyon portreleri (düşmanlar yalnızca takımının
 * görüşündeyse). Minimapin üstünde takım arkadaşlarının listesi: portre, can çubuğu ve ulti durumu.
 */
public class MinimapHud implements HudElement {
	/**
	 * Dokunun kapsadığı dünya alanı {x0, z0, x1, z1} (araclar/minimap.py ile aynı). Hazır haritanınki setin harita tanımında
	 * ({@link com.kuzencraft.sampiyonlar.mac.HaritaTanimi#minimapSiniri}; SR oynanabilir alana kırpık: dış koridorlar kenara
	 * yakın, LoL minimapi gibi). Üreticinin haritası eski sınırlarda. Tanım yoksa üreticininki (hazır doku zaten çizilmez).
	 */
	private static final double[] URETILEN = {-75, -93, 250, 232};

	/** Sunucunun bildirdiği hazır haritanın tanımı ({@link MinimapPayload#harita}; "" = varsayılan, Ar-Ge 26 §2). */
	private static com.kuzencraft.sampiyonlar.mac.HaritaTanimi hazirHarita() {
		return com.kuzencraft.sampiyonlar.mac.HaritaTanimi.al(durum.harita().isEmpty() ? null : durum.harita());
	}

	private static double[] hazirSinir() {
		return java.util.Objects.requireNonNullElse(hazirHarita().minimapSiniri(), URETILEN);
	}

	/** Hazır haritanın (VadiHaritasi) kabartmalı kuşbakışı dokusu (araclar/minimap.py; yolu tanımda). */
	private static Identifier dokuHazir() {
		return Sampiyonlar.id(java.util.Objects.requireNonNullElse(hazirHarita().minimapDoku(), "textures/gui/minimap.png"));
	}

	/** VadiUretici'nin haritasının dokusu (… vadi). */
	private static final Identifier DOKU_URETILEN = Sampiyonlar.id("textures/gui/minimap_vadi.png");
	private static final int ALTIN = 0xFFFFD060, KOYU = 0xFF0A0A10;
	/** Totem gözü: gizli totem sarı, kontrol totemi pembe-kırmızı, uzak görüş totemi mavi. */
	private static final int GIZLI_TOTEM = 0xFFFFE04A, KONTROL_TOTEM = 0xFFFF5AA0, UZAK_TOTEM = 0xFF4AD0FF;

	/**
	 * Orman kampları (LoL minimapi): sıradan kamp sarı nokta; Mavi Bekçi / Kızıl Dikenli altın halkalı mavi / kırmızı yuvarlak;
	 * ejderha turuncu, Baron mor (daha büyük). Takımın bildiğine göre boş kamp soluk gri ({@code mac.KampBilgisi}: sis kuralı).
	 */
	private static final int KAMP = 0xFFFFD84A, KAMP_BOS = 0xFF6A6450, MAVI_GUC = 0xFF3FB8FF, KIRMIZI_GUC = 0xFFE0262A,
			EJDER = 0xFFFF9A30, BARON = 0xFFB45AFF, HALKA = 0xFFD8B060, HALKA_BOS = 0xFF5A5A5A, ICI_BOS = 0xFF2A2A2A;

	private static volatile MinimapPayload durum = MinimapPayload.BOS;
	private static volatile KampPayload kamplar = KampPayload.BOS;
	/** Akıcı hareket için: önceki konumlar ve paketin geldiği an. */
	private static final Map<Integer, float[]> ONCEKI = new HashMap<>();
	private static long gelis;

	/** Bağlantı kesilince / yeni dünyada ({@link IstemciDurumu}). */
	public static void sifirla() {
		durum = MinimapPayload.BOS;
		kamplar = KampPayload.BOS;
		ONCEKI.clear();
		gelis = 0;
		arkadasPaketi = null;
		arkadasListesi = List.of();
		oluRakipler = List.of();
	}

	public static void al(MinimapPayload p) {
		MinimapPayload eski = durum;
		long simdi = System.currentTimeMillis();
		float t = Math.min(1, (simdi - gelis) / 500F);
		Map<Integer, float[]> yeni = new HashMap<>();
		for (Birim b : eski.birimler()) {
			float[] o = ONCEKI.get(b.id());
			yeni.put(b.id(), o == null ? new float[] {b.x(), b.z()} : new float[] {o[0] + (b.x() - o[0]) * t, o[1] + (b.z() - o[1]) * t});
		}
		ONCEKI.clear();
		ONCEKI.putAll(yeni);
		gelis = simdi;
		durum = p;
	}

	/** Testler için: gelen kamp paketi sayısı (yalnız değişince gelmeli). */
	public static int kampPaketi;

	public static void kamplarGeldi(KampPayload p) {
		kamplar = p;
		kampPaketi++;
	}

	/** Testler için: istemcinin bildiği kamplar. */
	public static KampPayload kamplar() {
		return kamplar;
	}

	/** Testler için. */
	public static MinimapPayload durum() {
		return durum;
	}

	/** Minimapin kenar uzunluğu. */
	public static int boyut(int h) {
		return Math.min(170, (int) (h * 0.40)); // 0.34.6: 110 → 170 (kullanıcı: "biraz daha büyüt")
	}

	/**
	 * Minimapin ekrandaki yeri ve boyutu: {x, y, boyut} = haritanın bütün dokusunun ({@code boyut}×{@code boyut} kare)
	 * sol üst köşesi; dünya ↔ ekran hesabı ({@link #ekranX}, {@link #ekranY}, {@link #dunya}) bu kareyle yapılır. Ekranda
	 * yalnız {@link #kesit} görünür ({@link #gorunurYer}): ARAM köprüsünde alçak, geniş şerit (Ar-Ge 27 C), SR'de bütün kare.
	 * Görünen kısım sağ altta (LoL); alt panel küçülerek de sığmıyorsa ({@link AltPanel#yer}) panelin üstüne çıkar.
	 */
	public static int[] yer(int w, int h) {
		int s = boyut(h);
		float[] k = kesit();
		int sol = Math.round(k[0] * s), sag = Math.round(k[2] * s), alt = Math.round(k[3] * s);
		int x = w - 4 - sag;
		int y = h - 4 - alt;
		if (AltPanel.gorunur()) {
			AltPanel.Yer p = AltPanel.yer(w, h);
			if (x + sol < p.ekranX(p.genislik()) + 4) y = Math.min(y, (int) p.y() - 14 - alt);
		}
		return new int[] {x, y, s};
	}

	/** Ekranda görünen harita dikdörtgeni {x, y, genişlik, yükseklik} ({@link #yer}'in karesinin {@link #kesit}'i). */
	public static int[] gorunurYer(int w, int h) {
		return gorunurYer(yer(w, h));
	}

	static int[] gorunurYer(int[] yer) {
		int s = yer[2];
		float[] k = kesit();
		int sol = Math.round(k[0] * s), ust = Math.round(k[1] * s), sag = Math.round(k[2] * s), alt = Math.round(k[3] * s);
		return new int[] {yer[0] + sol, yer[1] + ust, sag - sol, alt - ust};
	}

	private static final float[] TAM = {0, 0, 1, 1};
	private static String kesitHarita;
	private static float[] kesitOnbellek = TAM;

	/**
	 * Harita dokusunun ekranda gösterilen kısmı: kare içinde {sol, üst, sağ, alt} kesirleri (Ar-Ge 27 C). Hazır haritada doku
	 * alanı ({@code HaritaTanimi.minimapSiniri}) ile oynanabilir çerçevenin ({@code HaritaTanimi.cerceve}) kesişimi: ARAM'ın
	 * köprüsü dokunun ortasında ince bir şerit, çevresi boş; SR'nin çerçevesi dokuyu kapsar (bütün kare, değişmez). Ölçü seçili
	 * haritanın tanımından gelir (sabit yok); üretilen haritada bütün kare.
	 */
	public static float[] kesit() {
		if (durum.doku() != MinimapPayload.DOKU_INDIRILEN) return TAM;
		String id = durum.harita();
		if (id.equals(kesitHarita)) return kesitOnbellek;
		float[] k = TAM;
		com.kuzencraft.sampiyonlar.mac.HaritaTanimi t = hazirHarita();
		double[] a = t.minimapSiniri();
		net.minecraft.world.level.levelgen.structure.BoundingBox c = t.cerceve();
		if (a != null && c != null) {
			double x0 = Math.max(a[0], c.minX()), x1 = Math.min(a[2], c.maxX() + 1);
			double z0 = Math.max(a[1], c.minZ()), z1 = Math.min(a[3], c.maxZ() + 1);
			if (x1 > x0 && z1 > z0) {
				k = new float[] {(float) ((z0 - a[1]) / (a[3] - a[1])), (float) (1 - (x1 - a[0]) / (a[2] - a[0])),
						(float) ((z1 - a[1]) / (a[3] - a[1])), (float) (1 - (x0 - a[0]) / (a[2] - a[0]))};
			}
		}
		kesitHarita = id;
		kesitOnbellek = k;
		return k;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		MinimapPayload d = durum;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || d.birimler().isEmpty() || !SampiyonlarClient.lolHud() && !Gorus.izleyici()) return; // izleyici de görür
		int[] yer = yer(g.guiWidth(), g.guiHeight());
		int x0 = yer[0], y0 = yer[1], s = yer[2];
		int[] gor = gorunurYer(yer);
		int gx = gor[0], gy = gor[1], gw = gor[2], gh = gor[3];
		Font f = mc.font;
		float t = Math.min(1, (System.currentTimeMillis() - gelis) / 500F);

		zeminKesit(g, x0, y0, s, gx, gy, gw, gh, d.doku());
		g.enableScissor(gx, gy, gx + gw, gy + gh); // ARAM şeridinin dışındaki boş kare çizilmez

		byte benimTakim = -1;
		for (Birim b : d.birimler()) if (b.id() == mc.player.getId()) benimTakim = b.takim();

		nisanYolu(g, x0, y0, s, mc);
		// Kamplar en altta (birimler üstlerine çizilir)
		for (KampPayload.Kamp k : kamplar.kamplar()) {
			if (disarida(k.x() + 0.5, k.z() + 0.5)) continue;
			kamp(g, ekranX(k.x() + 0.5, k.z() + 0.5, x0, s), ekranY(k.x() + 0.5, k.z() + 0.5, y0, s), k.tur(), k.canli());
		}

		// Önce minyonlar, sonra yapılar ve totemler, en üstte şampiyonlar
		for (int kat = 0; kat < 3; kat++) {
			for (Birim b : d.birimler()) {
				int tur = b.tur();
				if (kat == 0 && tur != MinimapPayload.MINYON || kat == 1 && tur < MinimapPayload.KULE || kat == 2 && tur != MinimapPayload.SAMPIYON) continue;
				float wx = b.x(), wz = b.z();
				float[] o = ONCEKI.get(b.id());
				if (o != null) {
					wx = o[0] + (b.x() - o[0]) * t;
					wz = o[1] + (b.z() - o[1]) * t;
				}
				if (b.id() == mc.player.getId()) {
					wx = (float) mc.player.getX();
					wz = (float) mc.player.getZ();
				}
				int px = ekranX(wx, wz, x0, s), py = ekranY(wx, wz, y0, s);
				// kırpılmış alanın dışı (çeşme arkası vb.): şampiyon kenarda kalır, diğerleri çizilmez
				if (tur != MinimapPayload.SAMPIYON && disarida(wx, wz)) continue;
				if (tur == MinimapPayload.SAMPIYON) { // görünen şeridin içinde kalsın
					px = Math.max(gx + 3, Math.min(gx + gw - 3, px));
					py = Math.max(gy + 3, Math.min(gy + gh - 3, py));
				}
				int renk = takimRengi(b.takim());
				switch (tur) {
					case MinimapPayload.MINYON -> kare(g, px, py, 1, renk);
					case MinimapPayload.KULE -> kule(g, px, py, renk, b.can());
					case MinimapPayload.INHIBITOR -> inhibitor(g, px, py, renk, b.can());
					case MinimapPayload.NEXUS -> nexus(g, px, py, renk, b.can());
					case MinimapPayload.TOTEM -> totem(g, px, py, renk, "kontrol".equals(b.sampiyon()) ? KONTROL_TOTEM
							: "uzak".equals(b.sampiyon()) ? UZAK_TOTEM : GIZLI_TOTEM);
					default -> {
						if (b.ulti() == -3) continue; // ölü
						boolean ben = b.id() == mc.player.getId();
						int k = 5;
						if (ben) yonOku(g, px, py, mc.player.getYRot());
						g.fill(px - k - 2, py - k - 2, px + k + 2, py + k + 2, KOYU);
						g.fill(px - k - 1, py - k - 1, px + k + 1, py + k + 1, ben ? ALTIN : renk);
						if (!b.sampiyon().isEmpty()) {
							g.blit(RenderPipelines.GUI_TEXTURED, Dokular.portre(b.sampiyon()), px - k, py - k, 0, 0, 2 * k, 2 * k, 2 * k, 2 * k);
						} else {
							g.fill(px - k, py - k, px + k, py + k, KOYU);
						}
						// küçük can çubuğu
						g.fill(px - k - 1, py + k + 1, px + k + 1, py + k + 3, KOYU);
						g.fill(px - k, py + k + 1, px - k + (2 * k) * Math.max(0, b.can()) / 100, py + k + 2,
								canRengi(benimTakim >= 0 ? b.takim() == benimTakim : TakimRengi.dost(b.takim())));
					}
				}
			}
		}

		PingIstemci.minimapCiz(g, f, x0, y0, s);
		g.disableScissor();

		// LoL takım paneli: minimapin üstünde takım arkadaşları, onların üstünde yalnız ÖLÜ rakipler (yaşayan rakip gösterilmez)
		if (TabEkrani.acik()) return; // skor tablosu aynı bilgiyi gösterir; dar ekranda portreler tablonun sütunlarını kapatıyordu
		for (Hucre h : panelYerleri(g.guiWidth(), g.guiHeight())) takimHucresi(g, f, h);
	}

	/** Panelin bir portresi: dairenin sol üst köşesi ve çapı (GUI birimi). */
	public record Hucre(Birim birim, int x, int y, int cap, boolean rakip) {}

	/**
	 * Panelin portre yerleri (çizim ve testler). Yatay: minimapin genişliği 5 yuvaya bölünür; kendi takım minimapin hemen
	 * üstünde (sol→sağ: TOP..SUP), ölü rakipler bir üst sırada (sağa yaslı).
	 */
	public static List<Hucre> panelYerleri(int ekranW, int ekranH) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return List.of();
		MinimapPayload d = durum;
		byte benimTakim = -1;
		for (Birim b : d.birimler()) if (b.id() == mc.player.getId()) benimTakim = b.takim();
		List<Birim> dost = arkadaslar(d, benimTakim, mc.player.getId());
		List<Birim> olu = oluRakipler;
		if (dost.isEmpty() && olu.isEmpty()) return List.of();
		int[] yer = gorunurYer(ekranW, ekranH);
		int x0 = yer[0], s = yer[2], yuva = s / 5;
		int dd = Math.max(PORTRE_MIN, Math.min(PORTRE_MAX, yuva - 5));
		int h = dd + PORTRE_ALT + 3;
		int yy = yer[1] - 4 - h;
		List<Hucre> l = new ArrayList<>();
		for (int i = 0; i < dost.size(); i++) {
			int sag = x0 + yuva * (dost.size() - i); // liste Destek'ten başlar: TOP en solda
			l.add(new Hucre(dost.get(i), sag - dd - 3, yy + 1, dd, false));
		}
		for (int i = 0; i < Math.min(5, olu.size()); i++) l.add(new Hucre(olu.get(i), x0 + s - yuva * i - dd - 3, yy - h + 1, dd, true));
		return l;
	}

	/** Panelin ekranın üstünden bırakacağı boşluk, portre en/en az çapı, portre altındaki can çubuğu payı. */
	private static final int PANEL_UST = 18, PORTRE_MAX = 24, PORTRE_MIN = 12, PORTRE_ALT = 6;
	/** Ölü portrenin örtüsü: yarı saydam orta gri (renk solar, yüz seçilir; TakimPaneliTest pikselden ölçer). */
	private static final int OLU_ORTUSU = 0x78686C74;

	/**
	 * Panelin bir hücresi: yuvarlak portre (takım renkli halka), altında can çubuğu, sağ üstte ulti rozeti; ölüyse portre
	 * tanınacak kadar grileşir, halka takım renginin soluğu olur ve yeniden doğma sayacı yüzü kapatmadan dairenin alt
	 * kenarında görünür (rakipte can/ulti yok).
	 */
	private static void takimHucresi(GuiGraphicsExtractor g, Font f, Hucre h) {
		Birim b = h.birim();
		int px = h.x(), py = h.y(), d = h.cap();
		boolean rakip = h.rakip();
		boolean olu = b.olu();
		int halka = takimRengi(b.takim());
		daire(g, px - 1, py - 1, d + 2, KOYU);
		daire(g, px, py, d, olu ? soluk(halka) : halka);
		int ic = d - 2;
		if (!b.sampiyon().isEmpty()) portreDaire(g, Dokular.portre(b.sampiyon()), px + 1, py + 1, ic);
		else daire(g, px + 1, py + 1, ic, KOYU);
		if (olu) {
			daire(g, px + 1, py + 1, ic, OLU_ORTUSU);
			String t = String.valueOf(Math.max(1, b.dogma()));
			float o = d >= 18 ? 0.8F : 0.65F;
			int sw = (int) Math.ceil(f.width(t) * o) + 4, sh = (int) Math.ceil(7 * o) + 2;
			int sx = px + (d - sw) / 2, sy = py + d - sh + 1;
			g.fill(sx, sy, sx + sw, sy + sh, KOYU);
			AltPanel.kucukYazi(g, f, t, px + d / 2F - f.width(t) * o / 2, sy + 1, o, 0xFFFFFFFF, true);
		}
		if (rakip) return;
		// can çubuğu
		int by = py + d + 1;
		g.fill(px, by, px + d, by + 3, KOYU);
		if (!olu) g.fill(px + 1, by + 1, px + 1 + (d - 2) * Math.max(0, b.can()) / 100, by + 2, canRengi(true));
		// ulti rozeti: hazırsa parlak yeşil "R", beklemedeyse sönük + kalan saniye; ölüyken gösterilmez, öğrenilmemişse sönük
		short u = b.ulti();
		if (!olu && u != -1) {
			boolean hazir = u == 0, ogrenilmedi = u == -2;
			String t = hazir || ogrenilmedi ? "R" : String.valueOf(u);
			float o = 0.7F;
			int bw = Math.max(9, (int) Math.ceil(f.width(t) * o) + 4), bx = px + d + 2 - bw, bY = py - 3;
			if (hazir) g.fill(bx - 1, bY - 1, bx + bw + 1, bY + 9, 0x6050FF70);
			g.fill(bx, bY, bx + bw, bY + 8, KOYU);
			g.fill(bx + 1, bY + 1, bx + bw - 1, bY + 7, hazir ? 0xFF50E070 : 0xFF3A3A40);
			AltPanel.kucukYazi(g, f, t, bx + bw / 2F - f.width(t) * o / 2, bY + 1, o, hazir ? 0xFF06140A : ogrenilmedi ? 0xFF6A6A6A : 0xFFC8C8C8, false);
		}
	}

	/** Oyuncunun takım arkadaşları, paneldeki sırayla (Destek'ten TOP'a). */
	static List<Birim> takimArkadaslari() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return List.of();
		MinimapPayload d = durum;
		for (Birim b : d.birimler()) {
			if (b.id() == mc.player.getId()) return arkadaslar(d, b.takim(), b.id());
		}
		return List.of();
	}

	/** Dost seçiminin büyük portresi ({@link DostSecimEkrani}): takım halkası, üzerindeyken altın; ölüyse gri. */
	static void secimPortresi(GuiGraphicsExtractor g, Birim b, int x, int y, int d, boolean uzerinde) {
		daire(g, x - 2, y - 2, d + 4, uzerinde ? ALTIN : KOYU);
		int dost = 0xFF000000 | TakimRengi.dostRengi();
		daire(g, x, y, d, b.olu() ? soluk(dost) : dost);
		if (!b.sampiyon().isEmpty()) portreDaire(g, Dokular.portre(b.sampiyon()), x + 2, y + 2, d - 4);
		else daire(g, x + 2, y + 2, d - 4, KOYU);
		if (b.olu()) daire(g, x + 2, y + 2, d - 4, OLU_ORTUSU);
	}

	/** Dolu daire ({@code d} çaplı, sol üst köşe x,y): satır satır dolgu. */
	private static void daire(GuiGraphicsExtractor g, int x, int y, int d, int renk) {
		double r = d / 2.0;
		for (int i = 0; i < d; i++) {
			double dy = i + 0.5 - r;
			int dx = (int) Math.round(Math.sqrt(Math.max(0, r * r - dy * dy)));
			g.fill(x + (int) Math.round(r) - dx, y + i, x + (int) Math.round(r) + dx, y + i + 1, renk);
		}
	}

	/** Portreyi daire içine çizer: her satır dokunun o dilimi (doku bütün olarak d×d'ye sığdırılır). */
	private static void portreDaire(GuiGraphicsExtractor g, Identifier doku, int x, int y, int d) {
		double r = d / 2.0;
		for (int i = 0; i < d; i++) {
			double dy = i + 0.5 - r;
			int dx = (int) Math.round(Math.sqrt(Math.max(0, r * r - dy * dy)));
			int bas = (int) Math.round(r) - dx, gen = 2 * dx;
			if (gen <= 0) continue;
			g.blit(RenderPipelines.GUI_TEXTURED, doku, x + bas, y + i, bas, i, gen, 1, d, d);
		}
	}

	/** Takım arkadaşları listesi önbelleği: paket (2 Hz) ya da oyuncu değişince kurulur, her karede değil (Ar-Ge 8 P5). */
	private static MinimapPayload arkadasPaketi;
	private static int arkadasBen = Integer.MIN_VALUE;
	private static List<Birim> arkadasListesi = List.of();
	/** Ölü rakip şampiyonlar (sunucu yalnız bunları yollar; yeniden doğma sayacıyla). */
	private static List<Birim> oluRakipler = List.of();

	private static List<Birim> arkadaslar(MinimapPayload d, byte benimTakim, int benId) {
		if (d == arkadasPaketi && benId == arkadasBen) return arkadasListesi;
		List<Birim> l = new ArrayList<>(), olu = new ArrayList<>();
		for (Birim b : d.birimler()) {
			if (b.tur() != MinimapPayload.SAMPIYON) continue;
			if (b.takim() == benimTakim && b.id() != benId) l.add(b);
			else if (benimTakim >= 0 && b.takim() != benimTakim && b.olu()) olu.add(b);
		}
		olu.sort(java.util.Comparator.comparingInt((Birim b) -> com.kuzencraft.sampiyonlar.mac.Roller.sira(b.rol())).reversed());
		oluRakipler = olu;
		l.sort(java.util.Comparator.comparingInt((Birim b) -> com.kuzencraft.sampiyonlar.mac.Roller.sira(b.rol())).reversed());
		arkadasPaketi = d;
		arkadasBen = benId;
		arkadasListesi = l;
		return l;
	}

	// --- Çizim yardımcıları (IsinlanmaEkrani'ndaki büyük harita da kullanır) ---

	/** Birimin takım rengi (opak): göreli dost/rakip, renk körü paletiyle ({@link TakimRengi#iliskiRengi}). */
	static int takimRengi(int takim) {
		return 0xFF000000 | TakimRengi.iliskiRengi(TakimRengi.dost(takim));
	}

	/** Küçük can çubuğu: dost yeşil, rakip kırmızı; renk körü paletinde yeşil/kırmızı ayrışmadığı için dost mavi, rakip turuncu. */
	static int canRengi(boolean dost) {
		if (GorunumAyari.get().renkKoru) return 0xFF000000 | TakimRengi.iliskiRengi(dost);
		return dost ? 0xFF4AE060 : 0xFFE04A4A;
	}

	/** HUD minimapi: yalnız görünen kesit ({@link #kesit}), çerçeve onun çevresinde; doku kare ({@code s}) ölçüsünde. */
	private static void zeminKesit(GuiGraphicsExtractor g, int x0, int y0, int s, int gx, int gy, int gw, int gh, byte doku) {
		if (gw == s && gh == s) {
			zemin(g, x0, y0, s, doku);
			return;
		}
		g.fill(gx - 2, gy - 2, gx + gw + 2, gy + gh + 2, 0xFF07070A);
		g.fill(gx - 1, gy - 1, gx + gw + 1, gy + gh + 1, 0xFF6E6248);
		if (doku == MinimapPayload.DOKU_INDIRILEN) {
			g.blit(RenderPipelines.GUI_TEXTURED, dokuHazir(), gx, gy, gx - x0, gy - y0, gw, gh, s, s);
		} else {
			g.fill(gx, gy, gx + gw, gy + gh, 0xFF13261A);
		}
	}

	/** Çerçeve ve harita zemini ({@code s}×{@code s} kare). */
	static void zemin(GuiGraphicsExtractor g, int x0, int y0, int s, byte doku) {
		// İnce çerçeve (Xaero gibi): koyu dış çizgi, içte soluk altın
		g.fill(x0 - 2, y0 - 2, x0 + s + 2, y0 + s + 2, 0xFF07070A);
		g.fill(x0 - 1, y0 - 1, x0 + s + 1, y0 + s + 1, 0xFF6E6248);
		// Hazır Vadi haritası (VadiHaritasi) ya da modun ürettiği harita (VadiUretici); başka haritada düz zemin
		if (doku == MinimapPayload.DOKU_INDIRILEN) g.blit(RenderPipelines.GUI_TEXTURED, dokuHazir(), x0, y0, 0, 0, s, s, s, s);
		else if (doku == MinimapPayload.DOKU_URETILEN) g.blit(RenderPipelines.GUI_TEXTURED, DOKU_URETILEN, x0, y0, 0, 0, s, s, s, s);
		else g.fill(x0, y0, x0 + s, y0 + s, 0xFF13261A);
	}

	/**
	 * Dünya → minimap: ekran x'i dünya z'sinden, ekran y'si dünya x'inden (yüksek x yukarıda). Hazır harita LoL'ün Minecraft'a
	 * aynalanmış kopyası (LoL y → MC z): eskiden x sağa, z yukarı çiziliyordu; bu, dünyanın kuşbakışının AYNASIYDI ve üst
	 * koridora giden oyuncu minimapte aşağı iniyordu (kullanıcı, 14 Kasım 2026). Şimdi gerçek kuşbakışının 90° döndürülmüşü:
	 * mavi üs sol altta, Baron sol üstte, ejderha sağ altta (LoL'deki gibi).
	 */
	public static int ekranX(double wx, double wz, int x0, int s) {
		double[] a = alan();
		return x0 + (int) Math.round(Math.max(0, Math.min(1, (wz - a[1]) / (a[3] - a[1]))) * s);
	}

	/** Dünya → minimap ekran y'si (bkz. {@link #ekranX}). */
	public static int ekranY(double wx, double wz, int y0, int s) {
		double[] a = alan();
		return y0 + (int) Math.round((1 - Math.max(0, Math.min(1, (wx - a[0]) / (a[2] - a[0])))) * s);
	}

	/** Minimap ekran noktası → dünya {x, z} ({@link #ekranX}/{@link #ekranY}'nin tersi). */
	static double[] dunya(double px, double py, int x0, int y0, int s) {
		double[] a = alan();
		return new double[] {a[0] + (1 - (py - y0) / s) * (a[2] - a[0]), a[1] + (px - x0) / s * (a[3] - a[1])};
	}

	/** Dünyadaki çember minimap üstünde (haritanın dışına taşan kısmı çizilmez). */
	static void cember(GuiGraphicsExtractor g, int x0, int y0, int s, double wx, double wz, double r, int renk) {
		if (r <= 0) return;
		for (int i = 0; i < 160; i++) {
			double a = i * Math.PI / 80, x = wx + Math.cos(a) * r, z = wz + Math.sin(a) * r;
			if (disarida(x, z)) continue;
			int px = ekranX(x, z, x0, s), py = ekranY(x, z, y0, s);
			g.fill(px, py, px + 1, py + 1, renk);
		}
	}

	/**
	 * Harita boyu çizgi yetenek (Mega Roket, Kristal Ok...) nişan alınırken minimapte gideceği yol: gerçek genişlik (en az
	 * 2 piksel) ve menzille, haritanın kenarında kesilir; menzil haritada biterse ucu işaretli.
	 */
	private static void nisanYolu(GuiGraphicsExtractor g, int x0, int y0, int s, Minecraft mc) {
		Nisan n = Gosterge.aktif;
		if (n == null || n.haritaMenzil() <= 0 || mc.player == null) return;
		Vec3 b = mc.player.getLookAngle();
		Vec3 duz = new Vec3(b.x, 0, b.z);
		if (duz.lengthSqr() < 1.0E-4) return;
		duz = duz.normalize();
		double[] a = alan();
		int r = Math.max(1, (int) Math.round(n.genislik() / 2 * s / Math.abs(a[2] - a[0])));
		int sonX = -1, sonY = -1;
		boolean kenar = false;
		double menzil = n.haritaMenzil();
		if (durum.doku() == MinimapPayload.DOKU_INDIRILEN) { // hazır Vadi: sunucudaki Mermi.haritaMenzili ile aynı
			var y = com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani.yerlesim(mc.level);
			double kx = y == null ? 0 : y.kx(), kz = y == null ? 0 : y.kz();
			menzil = com.kuzencraft.sampiyonlar.mac.yerlesim.VadiMaskesi.yolBoyu(hazirHarita(), mc.player.getX() - kx, mc.player.getZ() - kz, duz.x, duz.z, menzil);
		}
		for (double t = 0; t <= menzil; t++) {
			double x = mc.player.getX() + duz.x * t, z = mc.player.getZ() + duz.z * t;
			if (disarida(x, z)) {
				if (sonX < 0) continue; // doku haritadan dar: kenarda duran oyuncunun yolu dokuya sonradan girer
				kenar = true;
				break;
			}
			int px = ekranX(x, z, x0, s), py = ekranY(x, z, y0, s);
			if (px == sonX && py == sonY) continue;
			g.fill(Math.max(x0, px - r), Math.max(y0, py - r), Math.min(x0 + s, px + r), Math.min(y0 + s, py + r), NISAN_YOLU);
			sonX = px;
			sonY = py;
		}
		if (!kenar && sonX >= 0) g.fill(sonX - 2, sonY - 2, sonX + 2, sonY + 2, 0xFFFFFFFF); // menzilin ya da haritanın bittiği yer
	}

	/** Nişan yolunun rengi (EvrenselHedefTest pikselden arar). */
	private static final int NISAN_YOLU = 0xFFFFE070;

	/** Konum dokunun kapsadığı alanın dışında mı (kırpılan kenar)? */
	public static boolean disarida(double wx, double wz) {
		double[] a = alan();
		return wx < a[0] || wx > a[2] || wz < a[1] || wz > a[3];
	}

	/**
	 * Şu anki dokunun dünya alanı (hazır harita kırpık, üretilen harita eski sınırlarda). Sınırlar yerel; Vadi gerçek dünyaya
	 * yerleştirildiyse yerleşimin kökeniyle kaydırılır (Ar-Ge 13; dönüş yok, doku aynı yöne bakar).
	 */
	private static double[] alan() {
		double[] a = durum.doku() == MinimapPayload.DOKU_INDIRILEN ? hazirSinir() : URETILEN;
		Minecraft mc = Minecraft.getInstance();
		com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi y = com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani.yerlesim(mc.level);
		if (y == null || y.kx() == 0 && y.kz() == 0) return a;
		return new double[] {a[0] + y.kx(), a[1] + y.kz(), a[2] + y.kx(), a[3] + y.kz()};
	}

	/** Kendi oyuncunun bakış yönü: portrenin dışında altın ok (dünya yönü → minimap: sağ = +z, yukarı = +x). */
	static void yonOku(GuiGraphicsExtractor g, int px, int py, float yaw) {
		double r = Math.toRadians(yaw);
		double dx = -Math.sin(r), dz = Math.cos(r);
		g.pose().pushMatrix();
		g.pose().translate(px, py);
		g.pose().rotate((float) Math.atan2(-dx, dz));
		// ok ucu +x'e bakar: dıştan koyu çizgi, içi altın
		g.fill(7, -4, 9, 4, KOYU);
		g.fill(9, -3, 10, 3, KOYU);
		g.fill(10, -2, 11, 2, KOYU);
		g.fill(11, -1, 12, 1, KOYU);
		g.fill(7, -3, 9, 3, ALTIN);
		g.fill(9, -2, 10, 2, ALTIN);
		g.fill(10, -1, 11, 1, ALTIN);
		g.pose().popMatrix();
	}

	/** Kule: koyu çerçeveli takım renginde kare, üstünde mazgal çıkıntısı (minyondan ve inhibitörden ayrılsın). */
	static void kule(GuiGraphicsExtractor g, int px, int py, int renk) {
		kule(g, px, py, renk, 100);
	}

	/**
	 * Yapı ikonlarında can (LoL'deki gibi): ikonun takım rengi alttan yukarı canı kadar dolu, boşalan üst kısım soluk.
	 * Yapı canı herkese açık (Minimap her pakette yüzde gönderir); dolgu piksel satırına yuvarlanır, yani kademeli.
	 */
	static void kule(GuiGraphicsExtractor g, int px, int py, int renk, int can) {
		kare(g, px, py, 2, KOYU);
		g.fill(px - 2, py - 5, px + 2, py - 2, KOYU);
		// Renkli kısım: mazgal (py-4..py-2) + gövde (py-2..py+2) = 6 satır
		int kes = kesim(py - 4, py + 2, can);
		dolgu(g, px - 1, py - 4, px + 1, py - 2, renk, kes);
		dolgu(g, px - 2, py - 2, px + 2, py + 2, renk, kes);
	}

	static void inhibitor(GuiGraphicsExtractor g, int px, int py, int renk, int can) {
		kare(g, px, py, 2, KOYU);
		dolgu(g, px - 2, py - 2, px + 2, py + 2, renk, kesim(py - 2, py + 2, can));
		g.fill(px - 1, py - 1, px + 1, py + 1, KOYU);
	}

	static void nexus(GuiGraphicsExtractor g, int px, int py, int renk, int can) {
		kare(g, px, py, 4, KOYU);
		int kes = kesim(py - 4, py + 4, can);
		dolgu(g, px - 4, py - 4, px + 4, py + 4, renk, kes);
		g.fill(px - 2, py - 2, px + 2, py + 2, 0xFFFFFFFF);
		dolgu(g, px - 1, py - 1, px + 1, py + 1, renk, kes);
	}

	/** Dolgunun başladığı ekran y'si: [ust, alt) aralığında canın yüzdesi kadar alttan; can > 0 ise en az bir satır. */
	public static int kesim(int ust, int alt, int can) {
		int h = alt - ust;
		int dolu = Math.round(h * Math.max(0, Math.min(100, can)) / 100F);
		if (can > 0 && dolu == 0) dolu = 1;
		return alt - dolu;
	}

	/** Dikdörtgen: {@code kes}'in üstü soluk, altı takım renginde. */
	static void dolgu(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int renk, int kes) {
		if (kes > y1) g.fill(x1, y1, x2, Math.min(y2, kes), soluk(renk));
		if (kes < y2) g.fill(x1, Math.max(y1, kes), x2, y2, renk);
	}

	/** Takım renginin soluk hâli (boşalmış can): koyu griyle karışık. */
	static int soluk(int renk) {
		int r = (renk >> 16 & 0xFF) * 30 / 100 + 0x2C * 70 / 100;
		int gg = (renk >> 8 & 0xFF) * 30 / 100 + 0x2C * 70 / 100;
		int b = (renk & 0xFF) * 30 / 100 + 0x2C * 70 / 100;
		return 0xFF000000 | r << 16 | gg << 8 | b;
	}

	/** Totem: takım renginde çerçeveli küçük baklava, ortası totem türünün renginde. */
	static void totem(GuiGraphicsExtractor g, int px, int py, int renk, int goz) {
		g.fill(px - 1, py - 3, px + 1, py + 3, KOYU);
		g.fill(px - 3, py - 1, px + 3, py + 1, KOYU);
		g.fill(px - 1, py - 2, px + 1, py + 2, renk);
		g.fill(px - 2, py - 1, px + 2, py + 1, renk);
		g.fill(px - 1, py - 1, px + 1, py + 1, goz);
	}

	/** Kamp işareti: sıradan kamp küçük sarı nokta, güçlendirme ve epikler altın halkalı renkli yuvarlak (boşsa gri). */
	static void kamp(GuiGraphicsExtractor g, int px, int py, byte tur, boolean canli) {
		if (KampPayload.gozetleme(tur)) {
			// Gözetleme noktası: içi boş halka; kapalı gri, tarafsız beyaz, sahipli takım renginde (dost mavi) ve ortası dolu
			int renk = !canli ? HALKA_BOS : tur == KampPayload.GOZETLEME_DOST ? 0xFF000000 | TakimRengi.dostRengi()
					: tur == KampPayload.GOZETLEME_RAKIP ? 0xFF000000 | TakimRengi.rakipRengi() : 0xFFF0F4FF;
			yuvarlak(g, px, py, 4, KOYU);
			yuvarlak(g, px, py, 3, renk);
			yuvarlak(g, px, py, 2, KOYU);
			if (canli && tur != KampPayload.GOZETLEME) yuvarlak(g, px, py, 1, renk);
			return;
		}
		if (tur == KampPayload.KAMP) {
			yuvarlak(g, px, py, 2, KOYU);
			yuvarlak(g, px, py, 1, canli ? KAMP : KAMP_BOS);
			return;
		}
		int r = tur == KampPayload.EJDER || tur == KampPayload.BARON ? 4 : 3;
		int ic = switch (tur) {
			case KampPayload.MAVI_GUC -> MAVI_GUC;
			case KampPayload.KIRMIZI_GUC -> KIRMIZI_GUC;
			case KampPayload.EJDER -> EJDER;
			default -> BARON;
		};
		yuvarlak(g, px, py, r + 1, KOYU);
		yuvarlak(g, px, py, r, canli ? HALKA : HALKA_BOS);
		yuvarlak(g, px, py, r - 1, canli ? ic : ICI_BOS);
		if (canli && r >= 4) yuvarlak(g, px, py, 1, 0xFFFFFFFF); // epik: ortası parlak
	}

	/** Yarıçap → satır genişlikleri ({@code dy = -r..r-1}); bir kez hesaplanır. */
	private static final int[][] YUVARLAK = new int[9][];

	/** Piksel yuvarlak: yarıçap {@code r}; aynı genişlikteki ardışık satırlar tek dikdörtgen (eskiden satır başına bir fill). */
	static void yuvarlak(GuiGraphicsExtractor g, int px, int py, int r, int renk) {
		int[] w = r >= 0 && r < YUVARLAK.length ? YUVARLAK[r] : null;
		if (w == null) {
			w = new int[2 * Math.max(0, r)];
			for (int dy = -r; dy < r; dy++) {
				double yy = dy + 0.5;
				w[dy + r] = (int) Math.round(Math.sqrt(Math.max(0, r * r - yy * yy)));
			}
			if (r >= 0 && r < YUVARLAK.length) YUVARLAK[r] = w;
		}
		for (int i = 0; i < w.length;) {
			int j = i + 1;
			while (j < w.length && w[j] == w[i]) j++;
			if (w[i] > 0) g.fill(px - w[i], py - r + i, px + w[i], py - r + j, renk);
			i = j;
		}
	}

	static void kare(GuiGraphicsExtractor g, int px, int py, int r, int renk) {
		g.fill(px - r - 1, py - r - 1, px + r + 1, py + r + 1, KOYU);
		g.fill(px - r, py - r, px + r, py + r, renk);
	}
}
