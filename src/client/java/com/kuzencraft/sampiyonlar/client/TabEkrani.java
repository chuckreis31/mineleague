package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.network.TabloPayload;
import java.util.ArrayList;
import java.util.List;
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
 * ad ve şampiyon/rol, minyon, Ö/Ö/A ve altın (düşmanınki gizli, LoL'deki gibi), 6 eşya + totem (rakibin seviye, minyon
 * ve eşyası sunucudan son görüldüğü hâliyle gelir). Sıra sunucudan: rol sırası. Ölü oyuncunun satırı kırmızımsı, kendi satırın altın
 * çerçeveli. Tablo ekrana sığmazsa bütünüyle küçülür. Maç dışında vanilla liste çizilir.
 */
public class TabEkrani implements HudElement {
	public static volatile TabloPayload tablo = TabloPayload.BOS;

	private static final int MAVI = 0xFF5AA8FF, KIRMIZI = 0xFFFF5A50, GRI = 0xFF9A9A90, BEYAZ = 0xFFF0ECE0, ALTIN = AltPanel.ALTIN;
	private static final int SATIR = 22, PORTRE = 18, YUVA = 13;
	/** Satır içi sütunlar (sütun başına göre) */
	private static final int X_SAYAC = 2, X_PORTRE = 16, X_BUYU = X_PORTRE + PORTRE + 3, X_AD = X_BUYU + 8 + 4, AD_W = 62, X_CS = X_AD + AD_W + 4, CS_W = 18,
			X_KDA = X_CS + CS_W + 4, KDA_W = 42, X_ESYA = X_KDA + KDA_W + 4;
	private static final int SUTUN = X_ESYA + 7 * (YUVA + 1) + 3 + 4;
	private static final int BASLIK = 18, ARA = 8, OBJEKTIF = 27;

	private final HudElement vanilla;

	public TabEkrani(HudElement vanilla) {
		this.vanilla = vanilla;
	}

	/** Maç sürüyor ve Tab basılı mı? */
	public static boolean acik() {
		Minecraft mc = Minecraft.getInstance();
		return mc.options.keyPlayerList.isDown() && Gorus.macEkrani() && !tablo.satirlar().isEmpty();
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
		int H = BASLIK + OBJEKTIF + 6 + (yanYana ? govde : Math.max(1, dost.size()) * (SATIR + 2) + 10 + Math.max(1, rakip.size()) * (SATIR + 2)) + 6;
		int ustBosluk = 22; // sağ üstteki skor şeridi ve üst orta göstergeler
		float olcek = Math.min(1F, Math.min((g.guiWidth() - 8) / (float) W, (g.guiHeight() - ustBosluk - 4) / (float) H));
		g.pose().pushMatrix();
		g.pose().translate(g.guiWidth() / 2F - W * olcek / 2F, ustBosluk);
		g.pose().scale(olcek, olcek);

		AltPanel.plaka(g, 0, 0, W, H);
		baslik(g, f, dost, rakip, W);

		objektifler(g, f, W, BASLIK + 1);
		int y0 = BASLIK + OBJEKTIF + 6;
		if (yanYana) {
			takimCiz(g, f, dost, 4, y0, true, benim);
			g.fill(4 + SUTUN + ARA / 2, y0, 5 + SUTUN + ARA / 2, y0 + govde, 0x60B89A52);
			takimCiz(g, f, rakip, 4 + SUTUN + ARA, y0, false, benim);
		} else {
			int y = takimCiz(g, f, dost, 4, y0, true, benim);
			g.fill(4, y + 4, 4 + SUTUN, y + 5, 0x60B89A52);
			takimCiz(g, f, rakip, 4, y + 10, false, benim);
		}
		g.pose().popMatrix();
	}

	/** Başlık: ortada "dost ⚔ rakip", solda dost altını ve Nexus'u, sağda rakibinki; üstte süre. */
	private static void baslik(GuiGraphicsExtractor g, Font f, List<TabloPayload.Satir> dost, List<TabloPayload.Satir> rakip, int W) {
		int dO = 0, rO = 0, dA = 0, rA = 0;
		boolean rakipAltini = true; // sunucu düşman altınını göndermez (-1); maç sonunda gönderir
		boolean dostAltini = true; // izleyiciye (takımı yok) iki tarafın altını da gizli olabilir
		for (var s : dost) { dO += s.oldurme(); dA += Math.max(0, s.altin()); if (s.altin() < 0) dostAltini = false; }
		for (var s : rakip) { rO += s.oldurme(); rA += Math.max(0, s.altin()); if (s.altin() < 0) rakipAltini = false; }
		var d = MacHud.durum;
		boolean benMavi = TakimRengi.benim() != 1;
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

	/** Bir takımın satırları; dönüş: son satırın altı. */
	private static int takimCiz(GuiGraphicsExtractor g, Font f, List<TabloPayload.Satir> l, int x, int y, boolean dost, String benim) {
		int renk = dost ? MAVI : KIRMIZI;
		if (l.isEmpty()) {
			g.fill(x, y, x + SUTUN, y + SATIR, 0x60000000);
			g.text(f, I18n.get("sampiyonlar.tab.oyuncu_yok"), x + 6, y + 7, GRI, false);
			return y + SATIR + 2;
		}
		for (TabloPayload.Satir s : l) {
			satirCiz(g, f, s, x, y, renk, s.ad().equals(benim));
			y += SATIR + 2;
		}
		return y;
	}

	private static void satirCiz(GuiGraphicsExtractor g, Font f, TabloPayload.Satir s, int x0, int y, int renk, boolean ben) {
		boolean olu = s.oluSn() > 0;
		g.fill(x0, y, x0 + SUTUN, y + SATIR, olu ? 0x90601818 : ben ? 0x80283440 : 0x60000000);
		g.fill(x0, y, x0 + 2, y + SATIR, renk);
		if (ben) g.outline(x0, y, SUTUN, SATIR, 0xC0F0C860);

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

		// Eşyalar: 6 eşya + 1 totem (ayrık)
		for (int i = 0; i < TabloPayload.ESYA_YUVASI; i++) {
			boolean totem = i == TabloPayload.ESYA_YUVASI - 1;
			int ex = x0 + X_ESYA + i * (YUVA + 1) + (totem ? 3 : 0), ey = y + (SATIR - YUVA) / 2;
			g.fill(ex, ey, ex + YUVA, ey + YUVA, 0xFF0C1218);
			g.outline(ex, ey, YUVA, YUVA, totem ? 0xFF8A7A40 : 0xFF2A3440);
			String id = i < s.esyalar().size() ? s.esyalar().get(i) : "";
			EsyaIkonu.ciz(g, id, ex, ey, YUVA);
			// Kendi satırımda tuş etiketleri (eşyalar 5-0, totem ")
			if (ben) AltPanel.kucukYazi(g, f, EsyaHud.tus(i), ex + 1, ey + 1, 0.6F, 0xA0FFFFFF, false);
		}
	}
}
