package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.network.MacPayload;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;

/**
 * Sihirdar Vadisi maç göstergesi (LoL düzeni): sağ üstte "dost vs rakip | ⚔ Ö/Ö/A | minyon | süre" şeridi, üst ortada
 * iki Nexus'un canı (seçimde geri sayım), bitişte ortada ZAFER / BOZGUN afişi. Yeniden doğma sayacı alt paneldeki portrede.
 */
public class MacHud implements HudElement {
	public static volatile MacPayload durum = MacPayload.BOS;
	/** Bu karede üstteki parçaların (sağ üst şerit, Nexus çubukları, objektif şeridi) alt kenarı: izleyici şeridi altına çizilir. */
	public static int ustBitis = 16;

	private static final int ALTIN = 0xFFFFD060, BEYAZ = 0xFFFFFFFF;

	private static void nexusCubugu(GuiGraphicsExtractor g, Font f, String ad, int yuzde, int x, int y, int renk) {
		int w = 80;
		g.fill(x - 1, y - 1, x + w + 1, y + 8, 0xE0060A0E);
		g.fill(x, y, x + w * Math.max(0, Math.min(100, yuzde)) / 100, y + 7, (renk & 0x00FFFFFF) | 0xC0000000);
		String s = I18n.get("sampiyonlar.hud.nexus", ad, yuzde);
		AltPanel.kucukYazi(g, f, s, x + w / 2F - f.width(s) * 0.7F / 2, y + 1, 0.7F, BEYAZ, true);
	}

	/** Kendi minyon skorun (Tab tablosundaki satırından). */
	private static int benimMinyon() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return 0;
		String ad = mc.player.getScoreboardName();
		for (var s : TabEkrani.tablo.satirlar()) if (s.ad().equals(ad)) return s.minyon();
		return 0;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		MacPayload d = durum;
		Minecraft mc = Minecraft.getInstance();
		if (d.asama() == 0 || mc.player == null || !Gorus.macBenim()) return;
		Font f = mc.font;
		int orta = g.guiWidth() / 2;
		// Göreli takım renkleri (dost mavi, rakip kırmızı; renk körü paletinde turuncu: TakimRengi)
		final int dostRenk = 0xFF000000 | TakimRengi.dostRengi(), rakipRenk = 0xFF000000 | TakimRengi.rakipRengi();
		ustBitis = 16; // sağ üst şeridin altı
		boolean benMavi = TakimRengi.benim() != 1;
		int dostSkor = benMavi ? d.maviSkor() : d.kirmiziSkor(), rakipSkor = benMavi ? d.kirmiziSkor() : d.maviSkor();

		// Sağ üst şerit (LoL düzeni): "dost vs rakip | ⚔ Ö/Ö/A | CS | süre"
		int seritSol;
		{
			String a = String.valueOf(dostSkor), vs = " " + I18n.get("sampiyonlar.hud.vs") + " ", b = String.valueOf(rakipSkor);
			String kda = d.takim() >= 0 ? "⚔ " + d.oldurme() + "/" + d.olum() + "/" + d.asist() : "";
			String cs = d.takim() >= 0 ? I18n.get("sampiyonlar.hud.cs", benimMinyon()) : "";
			String sure = d.asama() == 1 ? I18n.get("sampiyonlar.hud.secim", d.kalanSn()) : String.format("%d:%02d", d.sureSn() / 60, d.sureSn() % 60);
			int ara = 10;
			int w = f.width(a + vs + b) + ara + (kda.isEmpty() ? 0 : f.width(kda) + ara) + (cs.isEmpty() ? 0 : f.width(cs) + ara) + f.width(sure) + 10;
			int x = g.guiWidth() - w - 2, y = 2;
			seritSol = x;
			g.fill(x, y, x + w, y + 13, 0xD0060A0E);
			g.fill(x, y + 13, x + w, y + 14, AltPanel.KENAR);
			int tx = x + 5, ty = y + 3;
			g.text(f, a, tx, ty, dostRenk, true);
			tx += f.width(a);
			g.text(f, vs, tx, ty, 0xFFA0A0A0, true);
			tx += f.width(vs);
			g.text(f, b, tx, ty, rakipRenk, true);
			tx += f.width(b) + ara;
			if (!kda.isEmpty()) {
				g.fill(tx - ara / 2, ty, tx - ara / 2 + 1, ty + 8, 0x50FFFFFF);
				g.text(f, kda, tx, ty, BEYAZ, true);
				tx += f.width(kda) + ara;
				g.fill(tx - ara / 2, ty, tx - ara / 2 + 1, ty + 8, 0x50FFFFFF);
				g.text(f, cs, tx, ty, 0xFFD8D0B0, true);
				tx += f.width(cs) + ara;
			}
			g.fill(tx - ara / 2, ty, tx - ara / 2 + 1, ty + 8, 0x50FFFFFF);
			g.text(f, sure, tx, ty, d.asama() == 1 ? ALTIN : BEYAZ, true);
		}

		// Üst orta: iki Nexus'un canı (Tab açıkken tablo başlığında)
		if (!TabEkrani.acik() && d.asama() >= 2) {
			// Dar ekranda şerit çubuklara biniyorsa çubuklar şeridin altına iner
			int ny = seritSol < orta + 3 + 80 + 4 ? 20 : 4;
			nexusCubugu(g, f, "Nexus", benMavi ? d.maviNexus() : d.kirmiziNexus(), orta - 3 - 80, ny, dostRenk);
			nexusCubugu(g, f, "Nexus", benMavi ? d.kirmiziNexus() : d.maviNexus(), orta + 3, ny, rakipRenk);
			// Objektif zamanlayıcıları (ejderha, Baron, ...): Nexus çubuklarının altında kısa hâli; Tab'da ayrıntılı
			int obj = d.asama() == 2 ? ObjektifHud.ustSerit(g, f, orta, ny + 11) : 0;
			ustBitis = Math.max(ustBitis, ny + 11 + obj); // izleyici şeridi bunun altına (Ar-Ge 23 A15)
		} else if (d.asama() == 1) {
			String s = I18n.get("sampiyonlar.hud.secim", d.kalanSn());
			g.text(f, s, orta - f.width(s) / 2, 6, ALTIN, true);
		}

		// Yeniden doğma sayacı alt paneldeki portrede (LoL); panel yoksa (ör. yaratıcı) ortada küçük yazı
		if (d.oluSn() > 0 && d.asama() == 2 && !AltPanel.gorunur()) {
			String s = I18n.get("sampiyonlar.hud.yeniden_dogma", d.oluSn());
			g.text(f, s, orta - f.width(s) / 2, g.guiHeight() / 2 + 20, 0xFFFF6A6A, true);
		}

		// Bitiş: ortada büyük ZAFER / BOZGUN afişi, altında kapanış sayacı
		if (d.asama() == 3 && d.kazanan() >= 0) {
			boolean biz = TakimRengi.dost(d.kazanan());
			String baslik = I18n.get(biz ? "sampiyonlar.hud.zafer" : "sampiyonlar.hud.bozgun");
			int renk = biz ? 0xFFF0C860 : 0xFFE05A50;
			int cy = g.guiHeight() / 3;
			float o = Math.min(4F, (g.guiWidth() - 20) / (float) Math.max(1, f.width(baslik)));
			int bw = (int) (f.width(baslik) * o) + 60, bh = (int) (9 * o) + 12;
			g.fillGradient(orta - bw / 2, cy - bh / 2, orta + bw / 2, cy + bh / 2, 0xC0101820, 0xE0060A0E);
			g.fill(orta - bw / 2, cy - bh / 2, orta + bw / 2, cy - bh / 2 + 1, renk);
			g.fill(orta - bw / 2, cy + bh / 2 - 1, orta + bw / 2, cy + bh / 2, renk);
			g.pose().pushMatrix();
			g.pose().translate(orta, cy - 4 * o);
			g.pose().scale(o, o);
			g.text(f, baslik, -f.width(baslik) / 2, 0, renk, true);
			g.pose().popMatrix();
			String s = I18n.get(biz ? "sampiyonlar.hud.bitis_dost" : "sampiyonlar.hud.bitis_rakip", d.kalanSn());
			g.text(f, s, orta - f.width(s) / 2, cy + bh / 2 + 4, 0xFFD8D0B0, true);
		}
	}
}
