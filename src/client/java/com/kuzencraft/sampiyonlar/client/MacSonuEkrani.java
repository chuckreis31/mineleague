package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.network.MacSonuPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

/**
 * LoL tarzı maç sonu ekranı ({@link MacSonuPayload}): maç bitince herkese açılır. Başlık (ZAFER / BOZGUN, süre), iki sekme:
 * <ul>
 * <li>Özet: iki takım tablosu (önce kendi takımın); her oyuncu için portre + seviye, ad, şampiyon, K/Ö/A, minyon, altın,
 * eşyalar, şampiyonlara verilen hasar (çubuklu), alınan hasar, iyileştirme + kalkan, totem (dikilen/kırılan); takım
 * başlığında öldürme, kule, inhibitör, ejder, Baron. MVP (kazanan takımda en yüksek KDA + hasar) altın yıldızla.</li>
 * <li>Hasar grafiği: oyuncu başına verilen / alınan hasar ve iyileştirme çubukları.</li>
 * </ul>
 * Esc ya da ✕ kapatır; {@code /sampiyon sonuc} yeniden açar. "Geri bildirim ver" düğmesi {@link GeribildirimEkrani}'ni açar
 * (yalnız basınca; kapanınca bu ekrana dönülür). Yanındaki küçük "Veri paylaşımı: Açık/Kapalı" düğmesi oyuncunun anonim maç verisi
 * seçimini değiştirir ({@link VeriPaylasimi}). Maç sonrası dönüşte (boyut değişimi, yükleme ekranı) kapanırsa
 * kullanıcı kapatmadıysa kendiliğinden yeniden açılır. Çizim 420 birim genişlikte sanal düzende yapılır, ekrana sığacak kadar küçültülür.
 */
public class MacSonuEkrani extends Screen {
	public static volatile MacSonuPayload son;
	/** Kullanıcı kapatana kadar açık kalsın (yükleme ekranından sonra yeniden açılır). */
	private static boolean acikKalsin;
	/** 0 Özet, 1 Hasar grafiği. */
	static int sekme;

	private static final int W = 420, SATIR = 20, PORTRE = 16, YUVA = 10;
	private static final int MAVI = 0xFF4A8AFF, KIRMIZI = 0xFFFF4A4A, GRI = 0xFFA0A0A0, BEYAZ = 0xFFFFFFFF, ALTIN = 0xFFFFD060,
			YESIL = 0xFF5AD06A, ZAFER = 0xFFFFC94A, BOZGUN = 0xFFD04040;
	// Özet sütunları (sanal x; ortası)
	private static final int X_AD = 22, X_KDA = 120, X_CS = 155, X_ALTIN = 184, X_ESYA = 201, X_HASAR = 304, X_ALINAN = 337,
			X_IYI = 370, X_TOTEM = 404;

	public MacSonuEkrani() {
		super(Component.translatable("sampiyonlar.mac_sonu.baslik"));
	}

	// --- Akış ------------------------------------------------------------------------------------

	/** Sunucudan tablo geldi: ekranı aç. */
	public static void al(MacSonuPayload p) {
		son = p;
		acikKalsin = true;
		sekme = 0; // yeni sonuç Özet'le açılır
		Minecraft mc = Minecraft.getInstance();
		if (!(mc.gui.screen() instanceof LevelLoadingScreen)) mc.gui.setScreen(new MacSonuEkrani());
	}

	/** İstemci tick'i: yükleme ekranı (maç sonrası dönüş) ekranı kapattıysa yeniden aç; başka ekran açıldıysa bırak. */
	public static void tick(Minecraft mc) {
		if (!acikKalsin || son == null || mc.player == null || mc.level == null) return;
		Screen s = mc.gui.screen();
		if (s == null) mc.gui.setScreen(new MacSonuEkrani());
		else if (!(s instanceof MacSonuEkrani) && !(s instanceof LevelLoadingScreen)) acikKalsin = false;
	}

	/** Yeni maç (seçim) başladı ya da bağlantı koptu: ekran bir daha kendiliğinden açılmaz. */
	public static void birak(boolean temizle) {
		acikKalsin = false;
		if (temizle) son = null;
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() instanceof MacSonuEkrani) mc.gui.setScreen(null);
	}

	public static boolean acik() {
		return Minecraft.getInstance().gui.screen() instanceof MacSonuEkrani;
	}

	@Override
	public void onClose() {
		acikKalsin = false;
		super.onClose();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// --- Düzen ----------------------------------------------------------------------------------

	private int benimTakim() {
		Minecraft mc = Minecraft.getInstance();
		String ad = mc.player == null ? "" : mc.player.getScoreboardName();
		for (MacSonuPayload.Satir s : son.satirlar()) if (s.ad().equals(ad)) return s.takim();
		return TakimRengi.benim();
	}

	private boolean dost(int takim) {
		int b = benimTakim();
		return b < 0 ? takim == 0 : takim == b;
	}

	private int yukseklik() {
		int n = son.satirlar().size();
		return sekme == 0 ? 46 + 2 * (24 + 6) + Math.max(n, 2) * (SATIR + 1) + 14 : 46 + 16 + Math.max(n, 1) * 24 + 14;
	}

	/** Sanal → ekran ölçeği. */
	private float olcek() {
		return Math.min(1F, Math.min((this.width - 8) / (float) W, (this.height - 8) / (float) yukseklik()));
	}

	private float[] koken() {
		float s = olcek();
		return new float[] {(this.width - W * s) / 2F, Math.max(4F, (this.height - yukseklik() * s) / 2F)};
	}

	/** Sekme ve kapatma kutuları (sanal): {x, y, w, h}. */
	private static int[] sekmeKutusu(int i) {
		return new int[] {4 + i * 92, 30, 88, 12};
	}

	private static final int[] KAPAT = {W - 16, 4, 12, 12};
	/** "Geri bildirim ver" düğmesi (sekmelerle aynı satırda, sağda): basınca sunucudan pencere istenir. */
	private static final int[] GERIBILDIRIM = {W - 4 - 104, 30, 104, 12};
	/** "Veri paylaşımı: Açık/Kapalı" (sekmelerle geri bildirim düğmesi arası): oyuncunun maç verisi seçimi. */
	private static final int[] VERI = {188, 30, 118, 12};

	private static boolean icinde(int[] k, double x, double y) {
		return x >= k[0] && x < k[0] + k[2] && y >= k[1] && y < k[1] + k[3];
	}

	/** Testler için: sekme düğmesinin gerçek piksel merkezi ({-1,-1}: ekran kapalı). */
	public static int[] sekmeMerkezi(Minecraft mc, int i) {
		if (!(mc.gui.screen() instanceof MacSonuEkrani e)) return new int[] {-1, -1};
		float s = e.olcek();
		float[] o = e.koken();
		int[] k = sekmeKutusu(i);
		double g = mc.getWindow().getGuiScale();
		return new int[] {(int) ((o[0] + (k[0] + k[2] / 2F) * s) * g), (int) ((o[1] + (k[1] + k[3] / 2F) * s) * g)};
	}

	/** Testler için: "Geri bildirim ver" düğmesinin gerçek piksel merkezi ({-1,-1}: ekran kapalı). */
	public static int[] geribildirimMerkezi(Minecraft mc) {
		if (!(mc.gui.screen() instanceof MacSonuEkrani e)) return new int[] {-1, -1};
		float s = e.olcek();
		float[] o = e.koken();
		int[] k = GERIBILDIRIM;
		double g = mc.getWindow().getGuiScale();
		return new int[] {(int) ((o[0] + (k[0] + k[2] / 2F) * s) * g), (int) ((o[1] + (k[1] + k[3] / 2F) * s) * g)};
	}

	/** Testler için: "Veri paylaşımı" düğmesinin gerçek piksel merkezi ({-1,-1}: ekran kapalı). */
	public static int[] veriMerkezi(Minecraft mc) {
		if (!(mc.gui.screen() instanceof MacSonuEkrani e)) return new int[] {-1, -1};
		float s = e.olcek();
		float[] o = e.koken();
		int[] k = VERI;
		double g = mc.getWindow().getGuiScale();
		return new int[] {(int) ((o[0] + (k[0] + k[2] / 2F) * s) * g), (int) ((o[1] + (k[1] + k[3] / 2F) * s) * g)};
	}

	// --- Çizim ------------------------------------------------------------------------------------

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
		super.extractRenderState(g, mx, my, a);
		if (son == null) return;
		g.fill(0, 0, this.width, this.height, 0xA0000000);
		float s = olcek();
		float[] o = koken();
		double vx = (mx - o[0]) / s, vy = (my - o[1]) / s;
		g.pose().pushMatrix();
		g.pose().translate(o[0], o[1]);
		g.pose().scale(s, s);
		Font f = this.font;
		int h = yukseklik();
		g.fill(0, 0, W, h, 0xE0101018);
		g.outline(0, 0, W, h, 0xFF8A7A40);

		// Başlık: ZAFER / BOZGUN, süre
		int benim = benimTakim();
		String baslik;
		int renk;
		if (son.kazanan() < 0) {
			baslik = I18n.get("sampiyonlar.mac_sonu.berabere");
			renk = GRI;
		} else if (benim < 0) {
			baslik = I18n.get(son.kazanan() == 0 ? "sampiyonlar.mac_sonu.mavi_kazandi" : "sampiyonlar.mac_sonu.kirmizi_kazandi");
			renk = son.kazanan() == 0 ? MAVI : KIRMIZI;
		} else {
			boolean kazandi = benim == son.kazanan();
			baslik = I18n.get(kazandi ? "sampiyonlar.mac.zafer" : "sampiyonlar.mac.bozgun");
			renk = kazandi ? ZAFER : BOZGUN;
		}
		g.pose().pushMatrix();
		g.pose().translate(W / 2F, 5);
		g.pose().scale(2F, 2F);
		g.centeredText(f, baslik, 0, 0, renk);
		g.pose().popMatrix();
		String sure = I18n.get("sampiyonlar.mac_sonu.sure", String.format(Locale.ROOT, "%d:%02d", son.sureSn() / 60, son.sureSn() % 60));
		g.text(f, sure, 6, 8, GRI, false);

		// Sekmeler ve kapatma
		String[] adlar = {I18n.get("sampiyonlar.mac_sonu.sekme_ozet"), I18n.get("sampiyonlar.mac_sonu.sekme_grafik")};
		for (int i = 0; i < 2; i++) {
			int[] k = sekmeKutusu(i);
			boolean secili = sekme == i, uzerinde = icinde(k, vx, vy);
			g.fill(k[0], k[1], k[0] + k[2], k[1] + k[3], secili ? 0xFF3A3220 : uzerinde ? 0xFF2A2A34 : 0xFF1A1A22);
			g.outline(k[0], k[1], k[2], k[3], secili ? ALTIN : 0xFF4A4A58);
			g.centeredText(f, adlar[i], k[0] + k[2] / 2, k[1] + 2, secili ? ALTIN : BEYAZ);
		}
		g.fill(KAPAT[0], KAPAT[1], KAPAT[0] + KAPAT[2], KAPAT[1] + KAPAT[3], icinde(KAPAT, vx, vy) ? 0xFF603030 : 0xFF302020);
		g.centeredText(f, "✕", KAPAT[0] + KAPAT[2] / 2, KAPAT[1] + 2, BEYAZ);
		int[] gb = GERIBILDIRIM;
		boolean gbUst = icinde(gb, vx, vy);
		g.fill(gb[0], gb[1], gb[0] + gb[2], gb[1] + gb[3], gbUst ? 0xFF2A3A2A : 0xFF1A221A);
		g.outline(gb[0], gb[1], gb[2], gb[3], gbUst ? ALTIN : 0xFF4A6A4A);
		g.centeredText(f, f.plainSubstrByWidth(I18n.get("sampiyonlar.geribildirim.dugme"), gb[2] - 4), gb[0] + gb[2] / 2, gb[1] + 2, gbUst ? ALTIN : YESIL);

		// Veri paylaşımı (küçük): açık yeşil, kapalı gri
		boolean paylas = VeriPaylasimi.paylas(), veriUst = icinde(VERI, vx, vy);
		g.fill(VERI[0], VERI[1], VERI[0] + VERI[2], VERI[1] + VERI[3], veriUst ? 0xFF2A2A34 : 0xFF1A1A22);
		g.outline(VERI[0], VERI[1], VERI[2], VERI[3], veriUst ? ALTIN : 0xFF4A4A58);
		String veri = I18n.get("sampiyonlar.veri.dugme", I18n.get(paylas ? "sampiyonlar.veri.acik" : "sampiyonlar.veri.kapali"));
		g.pose().pushMatrix();
		g.pose().translate(VERI[0] + VERI[2] / 2F, VERI[1] + 3);
		g.pose().scale(0.8F, 0.8F);
		g.centeredText(f, f.plainSubstrByWidth(veri, (int) ((VERI[2] - 4) / 0.8F)), 0, 0, veriUst ? ALTIN : paylas ? YESIL : GRI);
		g.pose().popMatrix();

		if (sekme == 0) ozet(g, f, 46);
		else grafik(g, f, 46);
		// Alt satır: veri düğmesinin üstündeyken onun açıklaması
		g.centeredText(f, I18n.get(veriUst ? "sampiyonlar.veri.dugme_ipucu" : "sampiyonlar.mac_sonu.ipucu"), W / 2, h - 11, 0xFF707080);
		g.pose().popMatrix();
	}

	/** Önce kendi takımım. */
	private int[] takimSirasi() {
		int ilk = benimTakim() == 1 ? 1 : 0;
		return new int[] {ilk, 1 - ilk};
	}

	private static String sayi(int v) {
		return v >= 10000 ? String.format(Locale.ROOT, "%.1fk", v / 1000.0) : String.valueOf(v);
	}

	private void ozet(GuiGraphicsExtractor g, Font f, int y) {
		int mvp = son.mvp();
		int enHasar = 1;
		for (MacSonuPayload.Satir s : son.satirlar()) enHasar = Math.max(enHasar, s.hasar());
		for (int takim : takimSirasi()) {
			int renk = dost(takim) ? MAVI : KIRMIZI;
			MacSonuPayload.Takim t = son.takim(takim);
			// Takım başlığı
			g.fill(4, y, W - 4, y + 12, 0xC0101018);
			g.fill(4, y + 11, W - 4, y + 12, renk);
			// İzleyici (takımı yok): "takımın / rakip" değil, takımın adı
			String ad = benimTakim() < 0 ? I18n.get(takim == 0 ? "sampiyonlar.takim.mavi" : "sampiyonlar.takim.kirmizi")
					: I18n.get(dost(takim) ? "sampiyonlar.tab.takimin" : "sampiyonlar.tab.rakip")
							+ I18n.get(takim == 0 ? "sampiyonlar.tab.mavi_taraf" : "sampiyonlar.tab.kirmizi_taraf");
			if (son.kazanan() == takim) ad += "  " + I18n.get("sampiyonlar.mac_sonu.kazanan");
			g.text(f, ad, 8, y + 2, renk, true);
			String ozet = I18n.get("sampiyonlar.mac_sonu.takim_ozet", t.oldurme(), t.kule(), t.inhibitor(), t.ejder(), t.baron());
			g.text(f, ozet, W - 8 - f.width(ozet), y + 2, BEYAZ, true);
			// Sütun başlıkları
			int hy = y + 14;
			g.text(f, I18n.get("sampiyonlar.mac_sonu.oyuncu"), X_AD, hy, GRI, false);
			ortala(g, f, I18n.get("sampiyonlar.mac_sonu.kda"), X_KDA, hy, GRI);
			ortala(g, f, I18n.get("sampiyonlar.mac_sonu.cs"), X_CS, hy, GRI);
			ortala(g, f, I18n.get("sampiyonlar.tab.altin"), X_ALTIN, hy, GRI);
			g.text(f, I18n.get("sampiyonlar.tab.esyalar"), X_ESYA, hy, GRI, false);
			ortala(g, f, I18n.get("sampiyonlar.mac_sonu.hasar"), X_HASAR, hy, GRI);
			ortala(g, f, I18n.get("sampiyonlar.mac_sonu.alinan"), X_ALINAN, hy, GRI);
			ortala(g, f, I18n.get("sampiyonlar.mac_sonu.iyilestirme"), X_IYI, hy, GRI);
			ortala(g, f, I18n.get("sampiyonlar.mac_sonu.totem"), X_TOTEM, hy, GRI);
			y += 24;
			int adet = 0;
			for (int i = 0; i < son.satirlar().size(); i++) {
				MacSonuPayload.Satir s = son.satirlar().get(i);
				if (s.takim() != takim) continue;
				satir(g, f, s, y, renk, i == mvp, enHasar);
				y += SATIR + 1;
				adet++;
			}
			if (adet == 0) {
				g.fill(4, y, W - 4, y + SATIR, 0x90000000);
				g.text(f, I18n.get("sampiyonlar.tab.oyuncu_yok"), X_AD, y + 6, GRI, false);
				y += SATIR + 1;
			}
			y += 6;
		}
	}

	private static void ortala(GuiGraphicsExtractor g, Font f, String m, int x, int y, int renk) {
		g.text(f, m, x - f.width(m) / 2, y, renk, false);
	}

	private void portre(GuiGraphicsExtractor g, Font f, MacSonuPayload.Satir s, int px, int py, int renk) {
		Champion c = ChampionRegistry.get(s.sampiyon());
		if (c != null) g.blit(RenderPipelines.GUI_TEXTURED, Dokular.portre(c.id()), px, py, 0, 0, PORTRE, PORTRE, PORTRE, PORTRE);
		else g.fill(px, py, px + PORTRE, py + PORTRE, 0xFF303030);
		g.outline(px - 1, py - 1, PORTRE + 2, PORTRE + 2, renk);
		String sev = String.valueOf(s.seviye());
		g.fill(px + PORTRE - f.width(sev) - 1, py + PORTRE - 7, px + PORTRE + 1, py + PORTRE + 1, 0xE0000000);
		g.text(f, sev, px + PORTRE - f.width(sev), py + PORTRE - 7, BEYAZ, false);
	}

	private void satir(GuiGraphicsExtractor g, Font f, MacSonuPayload.Satir s, int y, int renk, boolean mvp, int enHasar) {
		Minecraft mc = Minecraft.getInstance();
		boolean ben = mc.player != null && s.ad().equals(mc.player.getScoreboardName());
		g.fill(4, y, W - 4, y + SATIR, ben ? 0xB0303848 : 0x90000000);
		g.fill(4, y, 6, y + SATIR, renk);
		if (mvp) g.outline(4, y, W - 8, SATIR, ALTIN);
		portre(g, f, s, 8, y + 2, renk);

		// Ad (+ MVP), şampiyon
		Champion c = ChampionRegistry.get(s.sampiyon());
		String ad = f.plainSubstrByWidth(s.ad(), X_KDA - 22 - X_AD - (mvp ? 26 : 0));
		g.text(f, ad, X_AD + 6, y + 2, ben ? ALTIN : BEYAZ, true);
		if (mvp) g.text(f, "★MVP", X_AD + 6 + f.width(ad) + 3, y + 2, ALTIN, true);
		String sampiyon = c == null ? "-" : com.kuzencraft.sampiyonlar.Ceviri.sampiyonAdi(c).getString();
		g.text(f, f.plainSubstrByWidth(sampiyon, X_KDA - 22 - X_AD), X_AD + 6, y + 11, GRI, false);

		// K/Ö/A (+ oran), minyon, altın
		ortala(g, f, s.oldurme() + "/" + s.olum() + "/" + s.asist(), X_KDA, y + 2, BEYAZ);
		ortala(g, f, String.format(Locale.ROOT, "%.1f", s.kda()), X_KDA, y + 11, s.kda() >= 3 ? ALTIN : GRI);
		ortala(g, f, String.valueOf(s.minyon()), X_CS, y + 6, BEYAZ);
		ortala(g, f, sayi(s.altin()), X_ALTIN, y + 6, ALTIN);

		// Eşyalar: 6 + görev yuvası (Alt rol görevinin çizmesi; yalnız doluyken) + totem
		for (int i = 0; i < com.kuzencraft.sampiyonlar.network.TabloPayload.ESYA_YUVASI; i++) {
			boolean totem = i == com.kuzencraft.sampiyonlar.network.TabloPayload.ESYA_YUVASI - 1, gorev = i == com.kuzencraft.sampiyonlar.network.TabloPayload.GOREV_YUVASI;
			String id = i < s.esyalar().size() ? s.esyalar().get(i) : "";
			if (gorev && id.isEmpty()) continue;
			int ex = X_ESYA + i * (YUVA + 1), ey = y + 5;
			g.fill(ex, ey, ex + YUVA, ey + YUVA, 0xFF14141C);
			g.outline(ex, ey, YUVA, YUVA, totem ? 0xFF8A7A40 : gorev ? 0xFF4A7AB0 : 0xFF3A3A48);
			EsyaIkonu.ciz(g, id, ex, ey, YUVA);
		}

		// Hasar (oyundaki en yükseğe göre çubuk), alınan, iyileştirme, totem
		ortala(g, f, sayi(s.hasar()), X_HASAR, y + 3, BEYAZ);
		int bw = 30, bx = X_HASAR - bw / 2;
		g.fill(bx, y + 13, bx + bw, y + 16, 0xFF26262E);
		g.fill(bx, y + 13, bx + Math.round(bw * s.hasar() / (float) enHasar), y + 16, renk == MAVI ? 0xFF5A9AFF : 0xFFFF6A5A);
		ortala(g, f, sayi(s.alinan()), X_ALINAN, y + 6, 0xFFC8C8D0);
		ortala(g, f, sayi(s.iyilestirme()), X_IYI, y + 6, YESIL);
		ortala(g, f, s.totemKoy() + "/" + s.totemKir(), X_TOTEM, y + 6, 0xFFFFE04A);
	}

	private void grafik(GuiGraphicsExtractor g, Font f, int y) {
		// Gösterge
		int lx = 8;
		for (String[] l : new String[][] {{"sampiyonlar.mac_sonu.hasar", "1"}, {"sampiyonlar.mac_sonu.alinan", "2"}, {"sampiyonlar.mac_sonu.iyilestirme", "3"}}) {
			int r = switch (l[1]) {
				case "1" -> 0xFFFF8A4A;
				case "2" -> 0xFF8A8A9A;
				default -> YESIL;
			};
			g.fill(lx, y + 2, lx + 8, y + 7, r);
			String m = I18n.get(l[0]);
			g.text(f, m, lx + 11, y, BEYAZ, false);
			lx += 11 + f.width(m) + 14;
		}
		y += 16;
		int en = 1;
		for (MacSonuPayload.Satir s : son.satirlar()) en = Math.max(en, Math.max(s.hasar(), Math.max(s.alinan(), s.iyilestirme())));
		int mvp = son.mvp();
		int bx = 112, bw = W - 8 - bx - 34;
		List<MacSonuPayload.Satir> sirali = new ArrayList<>();
		for (int t : takimSirasi()) for (MacSonuPayload.Satir s : son.satirlar()) if (s.takim() == t) sirali.add(s);
		for (MacSonuPayload.Satir s : sirali) {
			int renk = dost(s.takim()) ? MAVI : KIRMIZI;
			g.fill(4, y, W - 4, y + 22, 0x90000000);
			g.fill(4, y, 6, y + 22, renk);
			portre(g, f, s, 9, y + 3, renk);
			boolean mv = son.satirlar().indexOf(s) == mvp;
			g.text(f, f.plainSubstrByWidth(s.ad(), bx - 34), 30, y + 3, mv ? ALTIN : BEYAZ, true);
			Champion c = ChampionRegistry.get(s.sampiyon());
			g.text(f, f.plainSubstrByWidth(c == null ? "-" : com.kuzencraft.sampiyonlar.Ceviri.sampiyonAdi(c).getString(), bx - 34), 30, y + 12, GRI, false);
			cubuk(g, f, bx, y + 2, bw, 7, s.hasar(), en, renk == MAVI ? 0xFF5A9AFF : 0xFFFF6A5A, BEYAZ);
			cubuk(g, f, bx, y + 10, bw, 5, s.alinan(), en, 0xFF8A8A9A, 0xFFC8C8D0);
			cubuk(g, f, bx, y + 16, bw, 4, s.iyilestirme(), en, YESIL, YESIL);
			y += 24;
		}
	}

	private static void cubuk(GuiGraphicsExtractor g, Font f, int x, int y, int w, int h, int v, int en, int renk, int yaziRenk) {
		int uz = Math.round(w * v / (float) en);
		g.fill(x, y, x + w, y + h, 0xFF1C1C24);
		if (uz > 0) g.fill(x, y, x + uz, y + h, renk);
		// Sayı çubuğun sağında (küçük)
		g.pose().pushMatrix();
		g.pose().translate(x + w + 3, y + (h - 6) / 2F);
		g.pose().scale(0.75F, 0.75F);
		g.text(f, sayi(v), 0, 0, yaziRenk, false);
		g.pose().popMatrix();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean ciftTik) {
		if (son == null || e.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(e, ciftTik);
		float s = olcek();
		float[] o = koken();
		double vx = (e.x() - o[0]) / s, vy = (e.y() - o[1]) / s;
		for (int i = 0; i < 2; i++) {
			if (icinde(sekmeKutusu(i), vx, vy)) {
				sekme = i;
				return true;
			}
		}
		if (icinde(KAPAT, vx, vy)) {
			onClose();
			return true;
		}
		if (icinde(VERI, vx, vy)) {
			VeriPaylasimi.ayarla(!VeriPaylasimi.paylas()); // istemci ayarı + sunucuya bildirim
			return true;
		}
		if (icinde(GERIBILDIRIM, vx, vy)) {
			// Pencereyi sunucu açar (argümansız /geribildirim): nereye gideceğini o bilir; kendiliğinden açılmaz
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null) mc.player.connection.sendCommand("geribildirim");
			return true;
		}
		return super.mouseClicked(e, ciftTik);
	}
}
