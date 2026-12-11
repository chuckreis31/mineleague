package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.network.DurumPingPayload;
import com.kuzencraft.sampiyonlar.network.SusturPayload;
import com.kuzencraft.sampiyonlar.network.TabloPayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;

/**
 * Maç sırasında Tab'a basılıyken vanilla oyuncu listesinin yerine çıkan skor tablosu (LoL'deki düzen; çizimler özgün):
 * başlıkta ortada takım öldürmeleri, yanlarda takım altını ve Nexus; altında iki takım yan yana (kendi takımın solda,
 * dar ekranda alt alta). Her satır: (ölüyse kırmızı doğma sayacı) portre + seviye (+ takım arkadaşında ulti noktası),
 * ad ve şampiyon/rol, minyon, Ö/Ö/A ve altın (düşmanınki gizli, LoL'deki gibi), 6 eşya + görev yuvası (Alt rol görevinin çizmesi,
 * yalnız doluyken; A16) + totem (rakibin seviye, minyon
 * ve eşyası sunucudan son görüldüğü hâliyle gelir). Sıra sunucudan: rol sırası. Ölü oyuncunun satırı kırmızımsı, kendi satırın altın
 * çerçeveli. Tablo ekrana sığmazsa bütünüyle küçülür. Maç dışında vanilla liste çizilir.
 * <p>Ar-Ge 23 A10 ({@code TabEkPayload}): satırda büyülerin sağında ana rün ve ikincil ağaç; objektif şeridinin ortasında
 * takımların yıktığı kule ve Hiçlik Larvası sayısı (LoL'de herkese açık bilgi).
 */
public class TabEkrani implements HudElement {
	public static volatile TabloPayload tablo = TabloPayload.BOS;
	/** Rünler, kule ve larva sayıları (Ar-Ge 23 A10; IstemciDurumu.sifirla BOS'a çeker). */
	public static volatile com.kuzencraft.sampiyonlar.network.TabEkPayload ek = com.kuzencraft.sampiyonlar.network.TabEkPayload.BOS;

	/** Sıra modları: sunucu rol sırası, altın (yüksek → düşük), KDA. */
	public static final int SIRA_ROL = 0, SIRA_ALTIN = 1, SIRA_KDA = 2;
	private static final Set<String> SUSTURULAN = new HashSet<>();
	private static volatile int siraModu;
	private static boolean imlecBirakildi;

	private record Kutu(int x, int y, int w, int h, String ad, int tur, int altIndeks) {}

	private static final List<Kutu> KUTULAR = new ArrayList<>();
	private static final List<String> GORUNEN_DOST = new ArrayList<>(), GORUNEN_RAKIP = new ArrayList<>();
	private static float sonSol, sonUst, sonOlcek = 1F;
	private static int sonW, sonH;

	/** SampiyonlarClient tek satırla çağırır. */
	public static void ekKaydet() {
		ClientPlayNetworking.registerGlobalReceiver(
				com.kuzencraft.sampiyonlar.network.TabEkPayload.TYPE, (payload, context) -> ek = payload);
		// Susturulan oyuncunun sohbet mesajlarını da istemcide gösterme (B15)
		ClientReceiveMessageEvents.ALLOW_CHAT.register((mesaj, imzali, gonderen, tur, zaman) ->
				gonderen == null || !susturulduMu(gonderen.name()));
	}

	private static final int MAVI = 0xFF5AA8FF, KIRMIZI = 0xFFFF5A50, GRI = 0xFF9A9A90, BEYAZ = 0xFFF0ECE0, ALTIN = AltPanel.ALTIN;
	private static final int SATIR = 22, PORTRE = 18, YUVA = 13;
	/** Satır içi sütunlar (sütun başına göre) */
	private static final int X_SAYAC = 2, X_PORTRE = 16, X_BUYU = X_PORTRE + PORTRE + 3, X_RUN = X_BUYU + 10, X_AD = X_RUN + 8 + 4, AD_W = 62, X_CS = X_AD + AD_W + 4, CS_W = 18,
			X_KDA = X_CS + CS_W + 4, KDA_W = 42, X_ESYA = X_KDA + KDA_W + 4, X_SUSTUR = X_ESYA + TabloPayload.ESYA_YUVASI * (YUVA + 1) + 3 + 3, SUSTUR_W = 12;
	private static final int SUTUN = X_SUSTUR + SUSTUR_W + 4;
	private static final int BASLIK = 18, ARA = 8, OBJEKTIF = 27, SIRALA = 14;

	private final HudElement vanilla;

	public TabEkrani(HudElement vanilla) {
		this.vanilla = vanilla;
	}

	/** Maç sürüyor ve Tab basılı mı? */
	public static boolean acik() {
		Minecraft mc = Minecraft.getInstance();
		return mc.options.keyPlayerList.isDown() && Gorus.macEkrani() && !tablo.satirlar().isEmpty();
	}

	/**
	 * Tablo fareyle kullanılıyor mu (imleç serbest, tıklama tabloya gider)? Oyuncunun ayarı ({@link AtisAyari#tabFareSerbest})
	 * "fare serbest" ise Tab basılıyken hep; "kamera serbest" ise yalnız imleç tuşu da basılıyken (o zamana dek kamera döner,
	 * tıklama oyuna gider).
	 */
	public static boolean etkilesim() {
		return acik() && (AtisAyari.get().tabFareSerbest || SampiyonlarClient.TABLO_IMLEC_TUSU.isDown());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (!acik()) {
			if (vanilla != null) vanilla.extractRenderState(g, delta);
			return;
		}
		ciz(g);
	}

	private static List<TabloPayload.Satir> takimi(List<TabloPayload.Satir> satirlar, int takim) {
		List<TabloPayload.Satir> l = new ArrayList<>();
		for (TabloPayload.Satir s : satirlar) if (s.takim() == takim) l.add(s);
		if (siraModu == SIRA_ALTIN) {
			l.sort(Comparator.comparingInt(TabloPayload.Satir::altin).reversed());
		} else if (siraModu == SIRA_KDA) {
			l.sort(Comparator.comparingDouble((TabloPayload.Satir s) -> (s.oldurme() + s.asist()) / Math.max(1.0, s.olum())).reversed()
					.thenComparing(Comparator.comparingInt((TabloPayload.Satir s) -> s.oldurme() + s.asist()).reversed())
					.thenComparingInt(TabloPayload.Satir::olum));
		}
		return l;
	}

	private void ciz(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		Font f = mc.font;
		List<TabloPayload.Satir> satirlar = tablo.satirlar();
		String benim = mc.player == null ? "" : mc.player.getScoreboardName();
		int ilk = TakimRengi.benim() == 1 ? 1 : 0;
		List<TabloPayload.Satir> dost = takimi(satirlar, ilk), rakip = takimi(satirlar, 1 - ilk);
		int n = Math.max(1, Math.max(dost.size(), rakip.size()));

		// Yan yana mı alt alta mı? (yan yana: ekran genişliği 2 sütuna yetiyorsa)
		boolean yanYana = g.guiWidth() - 8 >= 2 * SUTUN + ARA + 8;
		int govde = n * (SATIR + 2);
		int W = yanYana ? 2 * SUTUN + ARA + 8 : SUTUN + 8;
		int H = BASLIK + OBJEKTIF + SIRALA + 5 + (yanYana ? govde : Math.max(1, dost.size()) * (SATIR + 2) + 10 + Math.max(1, rakip.size()) * (SATIR + 2)) + 6;
		int ustBosluk = 22; // sağ üstteki skor şeridi ve üst orta göstergeler
		float olcek = Math.min(1F, Math.min((g.guiWidth() - 8) / (float) W, (g.guiHeight() - ustBosluk - 4) / (float) H));
		float tx = g.guiWidth() / 2F - W * olcek / 2F;
		sonSol = tx;
		sonUst = ustBosluk;
		sonOlcek = olcek;
		sonW = W;
		sonH = H;
		KUTULAR.clear();
		GORUNEN_DOST.clear();
		for (var s : dost) GORUNEN_DOST.add(s.ad());
		GORUNEN_RAKIP.clear();
		for (var s : rakip) GORUNEN_RAKIP.add(s.ad());

		// İmleç tabloda değilken (kamera serbest ayarı) vurgu yok: fare konumu o sırada kameranın ham hareketidir
		boolean fare = etkilesim();
		double fareX = fare ? (mc.mouseHandler.getScaledXPos(mc.getWindow()) - tx) / olcek : -1;
		double fareY = fare ? (mc.mouseHandler.getScaledYPos(mc.getWindow()) - ustBosluk) / olcek : -1;

		g.pose().pushMatrix();
		g.pose().translate(tx, ustBosluk);
		g.pose().scale(olcek, olcek);

		AltPanel.plaka(g, 0, 0, W, H);
		baslik(g, f, dost, rakip, W);

		objektifler(g, f, W, BASLIK + 1);
		siralaSeridi(g, f, W, BASLIK + OBJEKTIF, fareX, fareY);
		int y0 = BASLIK + OBJEKTIF + SIRALA + 4;
		if (yanYana) {
			takimCiz(g, f, dost, 4, y0, true, benim, fareX, fareY);
			g.fill(4 + SUTUN + ARA / 2, y0, 5 + SUTUN + ARA / 2, y0 + govde, 0x60B89A52);
			takimCiz(g, f, rakip, 4 + SUTUN + ARA, y0, false, benim, fareX, fareY);
		} else {
			int y = takimCiz(g, f, dost, 4, y0, true, benim, fareX, fareY);
			g.fill(4, y + 4, 4 + SUTUN, y + 5, 0x60B89A52);
			takimCiz(g, f, rakip, 4, y + 10, false, benim, fareX, fareY);
		}
		g.pose().popMatrix();
	}

	/** Başlık: ortada "dost ⚔ rakip", solda dost altını ve Nexus'u, sağda rakibinki; üstte süre. */
	private static void baslik(GuiGraphicsExtractor g, Font f, List<TabloPayload.Satir> dost, List<TabloPayload.Satir> rakip, int W) {
		int dO = 0, rO = 0, dA = 0, rA = 0;
		boolean benMavi = TakimRengi.benim() != 1;
		boolean rakipAltini = true; // sunucu düşman altınını göndermez (-1); maç sonunda gönderir
		boolean dostAltini = true; // izleyiciye (takımı yok) iki tarafın altını da gizli olabilir
		for (var s : dost) { dO += s.oldurme(); dA += Math.max(0, s.altin()); if (s.altin() < 0) dostAltini = false; }
		for (var s : rakip) { rO += s.oldurme(); rA += Math.max(0, s.altin()); if (s.altin() < 0) rakipAltini = false; }
		var d = MacHud.durum;
		int dN = benMavi ? d.maviNexus() : d.kirmiziNexus(), rN = benMavi ? d.kirmiziNexus() : d.maviNexus();
		g.fill(1, 1, W - 1, BASLIK, 0xC0060A0E);
		g.fill(1, BASLIK, W - 1, BASLIK + 1, AltPanel.KENAR);
		int orta = W / 2, y = 5;
		String a = String.valueOf(dO), b = String.valueOf(rO);
		g.text(f, "⚔", orta - f.width("⚔") / 2, y, GRI, true);
		g.text(f, a, orta - 7 - f.width(a), y, MAVI, true);
		g.text(f, b, orta + 7, y, KIRMIZI, true);

		// Sol: dost altını + Nexus; sağ: rakip
		String sol = I18n.get("sampiyonlar.tab.nexus", dN);
		if (dostAltini) {
			AltPanel.sikke(g, 8, y);
			g.text(f, String.valueOf(dA), 18, y, ALTIN, true);
			g.text(f, sol, 18 + f.width(String.valueOf(dA)) + 10, y, MAVI, true);
		} else {
			g.text(f, sol, 8, y, MAVI, true);
		}
		String sag = I18n.get("sampiyonlar.tab.nexus", rN);
		if (rakipAltini) {
			String rAs = String.valueOf(rA);
			int sx = W - 8 - f.width(rAs);
			g.text(f, rAs, sx, y, ALTIN, true);
			AltPanel.sikke(g, sx - 10, y);
			g.text(f, sag, sx - 20 - f.width(sag), y, KIRMIZI, true);
		} else {
			g.text(f, sag, W - 8 - f.width(sag), y, KIRMIZI, true);
		}
		// Süre (başlığın üstünde, ortada küçük)
		String sure = String.format("%d:%02d", d.sureSn() / 60, d.sureSn() % 60);
		int sw = f.width(sure) + 8;
		g.fill(orta - sw / 2, -9, orta + sw / 2, 0, 0xE0060A0E);
		g.outline(orta - sw / 2, -9, sw, 10, AltPanel.KENAR);
		g.text(f, sure, orta - f.width(sure) / 2, -8, BEYAZ, false);
	}

	/** Kule simgesi + sayı, Larva simgesi + sayı; {@code solaDogru} ise {@code x} sağ kenar. @return genişlik */
	static int hedefSayilari(GuiGraphicsExtractor g, Font f, int kule, int larva, int x, int y, boolean solaDogru) {
		String k = String.valueOf(kule), l = String.valueOf(larva);
		int w = 9 + 1 + f.width(k) + 6 + 9 + 1 + f.width(l);
		int cx = solaDogru ? x - w : x;
		kuleSimgesi(g, cx, y - 1);
		g.text(f, k, cx + 10, y, BEYAZ, true);
		cx += 10 + f.width(k) + 6;
		ObjektifHud.ikon(g, com.kuzencraft.sampiyonlar.network.ObjektifPayload.LARVA, cx, y - 1, 9, false, 0xFF9060D0);
		g.text(f, l, cx + 10, y, BEYAZ, true);
		return w;
	}

	/** Küçük kule simgesi (9x9, özgün çizim): mazgallı gövde. */
	static void kuleSimgesi(GuiGraphicsExtractor g, int x, int y) {
		int c = 0xFFC8C0A8, k = 0xFF6A6458;
		g.fill(x + 1, y, x + 3, y + 2, c);
		g.fill(x + 4, y, x + 5, y + 2, c);
		g.fill(x + 6, y, x + 8, y + 2, c);
		g.fill(x + 1, y + 2, x + 8, y + 3, c);
		g.fill(x + 2, y + 3, x + 7, y + 9, c);
		g.fill(x + 4, y + 5, x + 5, y + 7, k);
		g.fill(x + 1, y + 8, x + 8, y + 9, k);
	}

	/**
	 * Başlığın altındaki şerit: üst satırda ortada objektif zamanlayıcıları (ejderha, Baron, ...: canlıysa "Canlı", yoksa
	 * doğmasına kalan süre); alt satırda solda takımın, sağda rakibin aldığı ejderhalar türüyle, ruhu ve süren Kadim/Baron süresi.
	 */
	private static void objektifler(GuiGraphicsExtractor g, Font f, int W, int y) {
		var d = ObjektifHud.durum;
		g.fill(1, y, W - 1, y + OBJEKTIF - 2, 0x70000000);
		var l = ObjektifHud.liste();
		int ara = 10, w = -ara;
		for (var o : l) w += 11 + f.width(ObjektifHud.yazi(o)) + ara;
		int cx = W / 2 - w / 2;
		for (var o : l) cx += ObjektifHud.satirIci(g, f, o, cx, y + 2) + ara;
		int ilk = TakimRengi.benim() == 1 ? 1 : 0;
		int ty = y + 14;
		takimEjderleri(g, f, d.takim(ilk), 8, ty, false, MAVI);
		takimEjderleri(g, f, d.takim(1 - ilk), W - 8, ty, true, KIRMIZI);
		// Kule ve Hiçlik Larvası sayıları (Ar-Ge 23 A10): şeridin alt satırında ortada, dostunki solda, rakibinki sağda
		hedefSayilari(g, f, ek.kule(ilk), ek.larva(ilk), W / 2 - 6, ty, true);
		g.text(f, "|", W / 2 - f.width("|") / 2, ty, GRI, false);
		hedefSayilari(g, f, ek.kule(1 - ilk), ek.larva(1 - ilk), W / 2 + 6, ty, false);
	}

	/** Takımın ejderhaları + ruh + süren güçlendirme süreleri; {@code saga} true ise {@code x} sağ kenar. */
	private static void takimEjderleri(GuiGraphicsExtractor g, Font f, com.kuzencraft.sampiyonlar.network.ObjektifPayload.Takim t, int x, int y, boolean saga, int renk) {
		int simdi = MacHud.durum.sureSn();
		List<String> parcalar = new ArrayList<>(); // ikon türü ya da "ruh:tür"
		List<String> yazilar = new ArrayList<>();
		for (String e : t.ejderler()) { parcalar.add(com.kuzencraft.sampiyonlar.network.ObjektifPayload.EJDER + e); yazilar.add(""); }
		if (!t.ruh().isEmpty()) { parcalar.add("ruh:" + t.ruh()); yazilar.add(""); }
		if (t.kadimBitis() > simdi) { parcalar.add(com.kuzencraft.sampiyonlar.network.ObjektifPayload.KADIM); yazilar.add(ObjektifHud.sure(t.kadimBitis() - simdi)); }
		if (t.baronBitis() > simdi) { parcalar.add(com.kuzencraft.sampiyonlar.network.ObjektifPayload.BARON); yazilar.add(ObjektifHud.sure(t.baronBitis() - simdi)); }
		int w = 0;
		for (int i = 0; i < parcalar.size(); i++) w += 11 + (yazilar.get(i).isEmpty() ? 0 : f.width(yazilar.get(i)) + 2) + 1;
		if (parcalar.isEmpty()) {
			String yok = I18n.get("sampiyonlar.tab.ejder_yok");
			g.text(f, yok, saga ? x - f.width(yok) : x, y + 1, GRI, false);
			return;
		}
		int cx = saga ? x - w : x;
		for (int i = 0; i < parcalar.size(); i++) {
			String pr = parcalar.get(i);
			if (pr.startsWith("ruh:")) ObjektifHud.ruhIkonu(g, pr.substring(4), cx, y, 9);
			else ObjektifHud.ikon(g, pr, cx, y, 9, false, renk);
			cx += 11;
			if (!yazilar.get(i).isEmpty()) {
				g.text(f, yazilar.get(i), cx, y + 1, BEYAZ, true);
				cx += f.width(yazilar.get(i)) + 2;
			}
			cx += 1;
		}
	}

	/** Sıralama çubuğu: Rol | Altın | KDA. Yalnız istemci görünüm sırası. */
	private static void siralaSeridi(GuiGraphicsExtractor g, Font f, int W, int y, double fareX, double fareY) {
		String[] adlar = {I18n.get("sampiyonlar.tab.sira.rol"), I18n.get("sampiyonlar.tab.sira.altin"), I18n.get("sampiyonlar.tab.sira.kda")};
		int[] bw = new int[3];
		int toplam = 8;
		for (int i = 0; i < 3; i++) {
			bw[i] = Math.max(38, f.width(adlar[i]) + 10);
			toplam += bw[i];
		}
		int bx = W / 2 - toplam / 2, by = y + 1, bh = 11;
		for (int i = 0; i < 3; i++) {
			boolean secili = siraModu == i;
			boolean hover = fareX >= bx && fareX < bx + bw[i] && fareY >= by && fareY < by + bh;
			g.fill(bx, by, bx + bw[i], by + bh, secili ? 0xC024303C : hover ? 0x9018222C : 0x700C1218);
			g.outline(bx, by, bw[i], bh, secili ? ALTIN : hover ? 0xFF8A7A40 : 0xFF3A4450);
			g.text(f, adlar[i], bx + (bw[i] - f.width(adlar[i])) / 2, by + 2, secili ? ALTIN : BEYAZ, false);
			KUTULAR.add(new Kutu(bx, by, bw[i], bh, "sira", 0, i));
			bx += bw[i] + 4;
		}
	}

	/** Bir takımın satırları; dönüş: son satırın altı. */
	private static int takimCiz(GuiGraphicsExtractor g, Font f, List<TabloPayload.Satir> l, int x, int y, boolean dost, String benim,
			double fareX, double fareY) {
		int renk = dost ? MAVI : KIRMIZI;
		if (l.isEmpty()) {
			g.fill(x, y, x + SUTUN, y + SATIR, 0x60000000);
			g.text(f, I18n.get("sampiyonlar.tab.oyuncu_yok"), x + 6, y + 7, GRI, false);
			return y + SATIR + 2;
		}
		for (TabloPayload.Satir s : l) {
			satirCiz(g, f, s, x, y, renk, s.ad().equals(benim), fareX, fareY);
			y += SATIR + 2;
		}
		return y;
	}

	private static void satirCiz(GuiGraphicsExtractor g, Font f, TabloPayload.Satir s, int x0, int y, int renk, boolean ben,
			double fareX, double fareY) {
		boolean olu = s.oluSn() > 0;
		boolean satirHover = fareX >= x0 && fareX < x0 + SUTUN && fareY >= y && fareY < y + SATIR;
		g.fill(x0, y, x0 + SUTUN, y + SATIR, olu ? 0x90601818 : ben ? 0x80283440 : satirHover ? 0x7818222C : 0x60000000);
		g.fill(x0, y, x0 + 2, y + SATIR, renk);
		if (ben) g.outline(x0, y, SUTUN, SATIR, 0xC0F0C860);
		else if (satirHover) g.outline(x0, y, SUTUN, SATIR, 0x70B89A52);
		KUTULAR.add(new Kutu(x0, y, SUTUN, SATIR, s.ad(), 1, -1));

		// Ölüyse doğma sayacı (portrenin solunda kırmızı)
		if (olu) {
			String t = String.valueOf(s.oluSn());
			g.text(f, t, x0 + X_SAYAC + 12 - f.width(t), y + 7, 0xFFFF5A5A, true);
		}
		// Portre + seviye rozeti
		int px = x0 + X_PORTRE, py = y + 2;
		Champion c = ChampionRegistry.get(s.sampiyon());
		g.fill(px - 1, py - 1, px + PORTRE + 1, py + PORTRE + 1, renk);
		if (c != null) g.blit(RenderPipelines.GUI_TEXTURED, Dokular.portre(c.id()), px, py, 0, 0, PORTRE, PORTRE, PORTRE, PORTRE);
		else g.fill(px, py, px + PORTRE, py + PORTRE, 0xFF303030);
		if (olu) g.fill(px, py, px + PORTRE, py + PORTRE, 0xA0000000);
		String sev = String.valueOf(s.seviye());
		int sw = f.width(sev);
		g.fill(px + PORTRE - sw - 1, py + PORTRE - 7, px + PORTRE + 1, py + PORTRE + 1, 0xE0060A0E);
		g.text(f, sev, px + PORTRE - sw, py + PORTRE - 7, BEYAZ, false);
		// Ulti (yalnız takım arkadaşları): portrenin sağ üstünde nokta; hazırsa yeşil, beklemedeyse gri + saniye
		if (s.ultiSn() >= 0 && c != null) {
			boolean hazir = s.ultiSn() == 0;
			g.fill(px + PORTRE - 4, py - 2, px + PORTRE + 2, py + 4, 0xFF060A0E);
			g.fill(px + PORTRE - 3, py - 1, px + PORTRE + 1, py + 3, hazir ? 0xFF50E070 : 0xFF606060);
			if (!hazir) AltPanel.kucukYazi(g, f, String.valueOf(s.ultiSn()), px + PORTRE + 3, py - 1, 0.6F, GRI, true);
		}

		// Sihirdar büyüleri (herkese açık, bekleme gösterilmez): portrenin sağında iki küçük ikon üst üste
		for (int i = 0; i < 2; i++) {
			String id = i == 0 ? s.buyu1() : s.buyu2();
			if (id.isEmpty()) continue;
			int bx = x0 + X_BUYU, by = y + 2 + i * 9;
			g.fill(bx - 1, by - 1, bx + 9, by + 9, 0xFF0C1218);
			g.pose().pushMatrix();
			g.pose().translate(bx, by);
			g.pose().scale(0.5F, 0.5F);
			g.item(BuyuHud.simge(id), 0, 0);
			g.pose().popMatrix();
		}

		// Ana rün ve ikincil ağaç (Ar-Ge 23 A10): büyülerin sağında üst üste
		var run = ek.run(s.ad());
		if (run != null && !run.ana().isEmpty()) {
			int rx = x0 + X_RUN, ry = y + 2;
			g.fill(rx - 1, ry - 1, rx + 9, ry + 9, 0xFF0C1218);
			g.blit(RenderPipelines.GUI_TEXTURED, Dokular.run(run.ana()), rx, ry, 0, 0, 8, 8, 8, 8);
			if (!run.agac().isEmpty()) g.blit(RenderPipelines.GUI_TEXTURED, Dokular.runAgaci(run.agac()), rx + 1, ry + 10, 0, 0, 6, 6, 6, 6);
		}

		// Ad (+ ödül) ve şampiyon/rol; sığmayan ad kısaltılır
		int ax = x0 + X_AD;
		String ad = s.ad();
		String odul = s.odul() > 0 ? " ⛁" + s.odul() : "";
		while (f.width(ad + odul) > AD_W && ad.length() > 3) ad = ad.substring(0, ad.length() - 1);
		g.text(f, ad, ax, y + 2, ben ? ALTIN : BEYAZ, true);
		if (!odul.isEmpty()) g.text(f, odul, ax + f.width(ad), y + 2, ALTIN, true);
		String sampiyonAdi = c == null ? I18n.get("sampiyonlar.tab.seciliyor") : com.kuzencraft.sampiyonlar.Ceviri.sampiyonAdi(c).getString();
		var rol = com.kuzencraft.sampiyonlar.mac.Roller.bul(s.rol());
		String rk = rol == null ? "" : " " + rol.kisaMetni();
		float o = 0.75F;
		while (f.width(sampiyonAdi + rk) * o > AD_W && sampiyonAdi.length() > 3) sampiyonAdi = sampiyonAdi.substring(0, sampiyonAdi.length() - 1);
		AltPanel.kucukYazi(g, f, sampiyonAdi, ax, y + 13, o, GRI, false);
		if (rol != null) AltPanel.kucukYazi(g, f, rk, ax + f.width(sampiyonAdi) * o, y + 13, o, rol.renk(), false);

		// Minyon, Ö/Ö/A (altında altın)
		String cs = String.valueOf(s.minyon());
		g.text(f, cs, x0 + X_CS + CS_W - f.width(cs), y + 7, 0xFFD8D0B0, true);
		String kda = s.oldurme() + "/" + s.olum() + "/" + s.asist();
		if (s.altin() >= 0) {
			g.text(f, kda, x0 + X_KDA + KDA_W / 2 - f.width(kda) / 2, y + 3, BEYAZ, true);
			String al = String.valueOf(s.altin());
			AltPanel.kucukYazi(g, f, al, x0 + X_KDA + KDA_W / 2F - f.width(al) * o / 2, y + 13, o, ALTIN, false);
		} else {
			g.text(f, kda, x0 + X_KDA + KDA_W / 2 - f.width(kda) / 2, y + 7, BEYAZ, true); // düşman altını gizli
		}

		// Eşyalar: 6 eşya + görev yuvası (Alt rol görevinin çizmesi; yalnız doluyken çizilir) + 1 totem (ayrık)
		for (int i = 0; i < TabloPayload.ESYA_YUVASI; i++) {
			boolean totem = i == TabloPayload.ESYA_YUVASI - 1, gorev = i == TabloPayload.GOREV_YUVASI;
			int ex = x0 + X_ESYA + i * (YUVA + 1) + (totem ? 3 : 0), ey = y + (SATIR - YUVA) / 2;
			String id = i < s.esyalar().size() ? s.esyalar().get(i) : "";
			if (gorev && id.isEmpty()) continue;
			boolean esyaHover = !id.isEmpty() && fareX >= ex && fareX < ex + YUVA && fareY >= ey && fareY < ey + YUVA;
			g.fill(ex, ey, ex + YUVA, ey + YUVA, 0xFF0C1218);
			g.outline(ex, ey, YUVA, YUVA, esyaHover ? ALTIN : totem ? 0xFF8A7A40 : gorev ? 0xFF4A7AB0 : 0xFF2A3440);
			EsyaIkonu.ciz(g, id, ex, ey, YUVA);
			if (!id.isEmpty()) KUTULAR.add(new Kutu(ex, ey, YUVA, YUVA, s.ad(), 2, i));
			// Kendi satırımda tuş etiketleri (eşyalar 5-0, totem ")
			if (ben) AltPanel.kucukYazi(g, f, EsyaHud.tus(i), ex + 1, ey + 1, 0.6F, 0xA0FFFFFF, false);
		}
		// Susturma düğmesi (kendi satırı dışında sağda)
		if (!ben) {
			int sx = x0 + X_SUSTUR, sy = y + (SATIR - SUSTUR_W) / 2;
			boolean sustur = susturulduMu(s.ad());
			boolean shover = fareX >= sx && fareX < sx + SUSTUR_W && fareY >= sy && fareY < sy + SUSTUR_W;
			g.fill(sx, sy, sx + SUSTUR_W, sy + SUSTUR_W, sustur ? 0xA0501414 : shover ? 0x9018222C : 0xA00C1218);
			g.outline(sx, sy, SUSTUR_W, SUSTUR_W, sustur ? 0xFFE05050 : shover ? ALTIN : 0xFF404A58);
			int simgeRenk = sustur ? 0xFFFF6A6A : 0xFFD0D4D8;
			g.fill(sx + 2, sy + 4, sx + 4, sy + 8, simgeRenk);
			g.fill(sx + 4, sy + 3, sx + 6, sy + 9, simgeRenk);
			g.fill(sx + 6, sy + 2, sx + 7, sy + 10, simgeRenk);
			if (sustur) {
				g.fill(sx + 8, sy + 4, sx + 9, sy + 5, 0xFFFF6A6A);
				g.fill(sx + 10, sy + 4, sx + 11, sy + 5, 0xFFFF6A6A);
				g.fill(sx + 9, sy + 5, sx + 10, sy + 7, 0xFFFF6A6A);
				g.fill(sx + 8, sy + 7, sx + 9, sy + 8, 0xFFFF6A6A);
				g.fill(sx + 10, sy + 7, sx + 11, sy + 8, 0xFFFF6A6A);
			} else {
				g.fill(sx + 8, sy + 4, sx + 9, sy + 8, simgeRenk);
				g.fill(sx + 10, sy + 3, sx + 11, sy + 9, simgeRenk);
			}
			KUTULAR.add(new Kutu(sx, sy, SUSTUR_W, SUSTUR_W, s.ad(), 3, 0));
		}
	}

	/** Tabloyla etkileşim sürerken ({@link #etkilesim}) fare imlecini serbest bırak; bitince geri tut (oyun içi ekran yokken). */
	public static void tick(Minecraft mc) {
		if (etkilesim() && mc.gui.screen() == null) {
			if (mc.mouseHandler.isMouseGrabbed()) {
				mc.mouseHandler.releaseMouse();
				imlecBirakildi = true;
			}
		} else if (imlecBirakildi) {
			imlecBirakildi = false;
			if (mc.gui.screen() == null && mc.isWindowActive()) mc.mouseHandler.grabMouse();
		}
	}

	/** MouseHandler.onButton sol tık kancası: satır/eşya pingi, sıralama veya susturma. */
	public static boolean tik(Minecraft mc, int tus) {
		if (!etkilesim() || mc.gui.screen() != null || sonW <= 0 || sonH <= 0) return false;
		if (tus != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) return true;
		double guiX = mc.mouseHandler.getScaledXPos(mc.getWindow());
		double guiY = mc.mouseHandler.getScaledYPos(mc.getWindow());
		double lx = (guiX - sonSol) / sonOlcek;
		double ly = (guiY - sonUst) / sonOlcek;
		if (lx < 0 || ly < 0 || lx > sonW || ly > sonH) return false;
		for (int i = KUTULAR.size() - 1; i >= 0; i--) {
			Kutu k = KUTULAR.get(i);
			if (lx >= k.x && lx < k.x + k.w && ly >= k.y && ly < k.y + k.h) {
				switch (k.tur) {
					case 0 -> { siraModu = k.altIndeks; return true; }
					case 3 -> {
						boolean yeni = !SUSTURULAN.contains(k.ad);
						if (yeni) SUSTURULAN.add(k.ad);
						else SUSTURULAN.remove(k.ad);
						ClientPlayNetworking.send(new SusturPayload(k.ad, yeni));
						return true;
					}
					case 2 -> {
						ClientPlayNetworking.send(new DurumPingPayload(DurumPingPayload.TAB_OYUNCU, k.altIndeks, k.ad));
						return true;
					}
					case 1 -> {
						ClientPlayNetworking.send(new DurumPingPayload(DurumPingPayload.TAB_OYUNCU, -1, k.ad));
						return true;
					}
				}
			}
		}
		return true;
	}

	public static boolean susturulduMu(String ad) {
		return ad != null && SUSTURULAN.contains(ad);
	}

	public static int siraModu() {
		return siraModu;
	}

	public static void sifirla() {
		SUSTURULAN.clear();
		siraModu = SIRA_ROL;
		imlecBirakildi = false;
		KUTULAR.clear();
		GORUNEN_DOST.clear();
		GORUNEN_RAKIP.clear();
	}

	// --- Testler için ---

	public static List<String> gorunenSira(boolean dost) {
		return List.copyOf(dost ? GORUNEN_DOST : GORUNEN_RAKIP);
	}

	/** Hedef ("sira:rol|altin|kda", "satir:<ad>", "esya:<ad>:<idx>", "sustur:<ad>") için pencere piksel koordinatı. */
	public static int[] tikKonumu(Minecraft mc, String hedef) {
		for (Kutu k : KUTULAR) {
			boolean eslesti = switch (k.tur) {
				case 0 -> ("sira:" + (k.altIndeks == 0 ? "rol" : k.altIndeks == 1 ? "altin" : "kda")).equals(hedef);
				case 1 -> ("satir:" + k.ad).equals(hedef);
				case 2 -> ("esya:" + k.ad + ":" + k.altIndeks).equals(hedef);
				case 3 -> ("sustur:" + k.ad).equals(hedef);
				default -> false;
			};
			if (eslesti) {
				double gx = sonSol + (k.x + k.w / 2.0) * sonOlcek;
				double gy = sonUst + (k.y + k.h / 2.0) * sonOlcek;
				var win = mc.getWindow();
				return new int[] {
						(int) Math.round(gx * win.getScreenWidth() / (double) win.getGuiScaledWidth()),
						(int) Math.round(gy * win.getScreenHeight() / (double) win.getGuiScaledHeight())
				};
			}
		}
		return new int[] {-1, -1};
	}
}
