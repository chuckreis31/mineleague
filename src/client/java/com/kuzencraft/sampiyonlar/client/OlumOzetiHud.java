package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.network.OlumOzetiPayload;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Ölüm özeti paneli (LoL'deki Death Recap): ölüyken, yeniden doğma sayacının altında. Son 10 sn'de sana hasar veren her
 * kaynak: portre/ikon, ad, toplam ve yüzde, hasar türlerine bölünmüş çubuk; altında yetenek / normal vuruş satırları
 * (fiziksel turuncu, büyü mavi, gerçek beyaz). Kalkanın emdiği kısım gri yazılır. Tuşla ({@code OZET_TUSU}, varsayılan O)
 * açılıp kapanır; varsayılan açık.
 */
public class OlumOzetiHud implements HudElement {
	public static volatile OlumOzetiPayload ozet;
	/** Panel açık mı (oyuncu tuşla kapatabilir; tercih oturum boyunca kalır). */
	public static boolean acik = true;

	public static final int FIZIKSEL = 0xFFFF8C3A, BUYU = 0xFF5AA8FF, GERCEK = 0xFFF2F2F2;
	private static final int GENISLIK = 220, SATIR = 9, BASLIK = 13, EN_COK_KAYNAK = 5, EN_COK_SATIR = 3;

	public static int renk(int tur) {
		return tur == OlumOzetiPayload.BUYU ? BUYU : tur == OlumOzetiPayload.GERCEK ? GERCEK : FIZIKSEL;
	}

	/** Ölüm ekranında mı (maçta, yeniden doğma sayacı işliyor)? */
	public static boolean gorunur() {
		var d = MacHud.durum;
		return ozet != null && d.asama() == 2 && d.oluSn() > 0;
	}

	public static void al(OlumOzetiPayload p) {
		ozet = p;
	}

	public static void sifirla() {
		ozet = null;
	}

	private static String sayi(float f) {
		return String.valueOf(Math.round(f));
	}

	/** Panelin yüksekliği (ölçeksiz). */
	static int yukseklik(OlumOzetiPayload o) {
		int h = BASLIK + 4;
		int n = Math.min(EN_COK_KAYNAK, o.kaynaklar().size());
		for (int i = 0; i < n; i++) h += 14 + Math.min(EN_COK_SATIR, o.kaynaklar().get(i).satirlar().size()) * SATIR + 3;
		if (n == 0) h += 12;
		return h + 22;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !gorunur()) return;
		OlumOzetiPayload o = ozet;
		Font f = mc.font;
		int orta = g.guiWidth() / 2;
		// Ölüm başlığının alt yazısının altında (doğma sayacı alt paneldeki portrede)
		int ust = g.guiHeight() / 2 + 30;
		String tus = SampiyonlarClient.OZET_TUSU.getTranslatedKeyMessage().getString();
		if (!acik) {
			String s = I18n.get("sampiyonlar.olum_ozeti.kapali", tus);
			g.text(f, s, orta - f.width(s) / 2, ust, 0xFFB0B0B0, true);
			return;
		}
		int h = yukseklik(o);
		// Alt panele binmesin: önce küçülür (en az %60), yetmezse yukarı kayar (başlığın alt yazısını örter)
		int alt = Math.min(g.guiHeight(), AltPanel.ust(g)) - 4;
		float olcek = Math.max(0.6F, Math.min(1F, (alt - ust) / (float) h));
		ust = Math.max(4, Math.min(ust, (int) (alt - h * olcek)));
		g.pose().pushMatrix();
		g.pose().translate(orta - GENISLIK * olcek / 2f, ust);
		g.pose().scale(olcek, olcek);
		ciz(g, f, o, tus, h);
		g.pose().popMatrix();
	}

	private static void ciz(GuiGraphicsExtractor g, Font f, OlumOzetiPayload o, String tus, int h) {
		int w = GENISLIK;
		g.fill(0, 0, w, h, 0xEE101018);
		g.fill(0, 0, w, BASLIK, 0xE0281418);
		g.fill(0, BASLIK - 1, w, BASLIK, 0xFFB03030);
		g.text(f, I18n.get("sampiyonlar.olum_ozeti.baslik"), 5, 3, 0xFFFF7070, true);
		String ipucu = I18n.get("sampiyonlar.olum_ozeti.ipucu", tus);
		g.text(f, ipucu, w - f.width(ipucu) - 5, 3, 0xFF808080, false);

		float toplam = o.toplam();
		int y = BASLIK + 4;
		if (o.kaynaklar().isEmpty()) {
			String s = I18n.get("sampiyonlar.olum_ozeti.bos");
			g.text(f, s, w / 2 - f.width(s) / 2, y + 2, 0xFFB0B0B0, true);
			y += 12;
		}
		int n = Math.min(EN_COK_KAYNAK, o.kaynaklar().size());
		for (int i = 0; i < n; i++) {
			OlumOzetiPayload.Kaynak k = o.kaynaklar().get(i);
			float kt = k.toplam();
			// Portre / ikon (12x12)
			ikon(g, k, 5, y);
			String ad = f.plainSubstrByWidth(k.ad().getString(), w - 80);
			g.text(f, ad, 20, y + 2, k.olduren() ? 0xFFFF5050 : 0xFFFFFFFF, true);
			if (k.olduren()) g.text(f, "⚔", 20 + f.width(ad) + 3, y + 2, 0xFFFF5050, true);
			String sag = sayi(kt) + "  " + (toplam > 0 ? Math.round(kt * 100 / toplam) : 0) + "%";
			g.text(f, sag, w - f.width(sag) - 5, y + 2, 0xFFFFD060, true);
			// Hasar türüne bölünmüş çubuk
			int bx = 20, bw = w - 25, by = y + 11;
			g.fill(bx, by, bx + bw, by + 2, 0xFF303038);
			int x = bx;
			for (int t = 0; t < 3; t++) {
				float m = 0;
				for (OlumOzetiPayload.Satir s : k.satirlar()) if (s.tur() == t) m += s.miktar();
				int pw = kt > 0 ? Math.round(bw * m / kt) : 0;
				if (pw > 0) g.fill(x, by, Math.min(bx + bw, x + pw), by + 2, renk(t));
				x += pw;
			}
			y += 14;
			int sn = Math.min(EN_COK_SATIR, k.satirlar().size());
			for (int j = 0; j < sn; j++) {
				OlumOzetiPayload.Satir s = k.satirlar().get(j);
				if (!k.sampiyon().isEmpty() && s.yuva() >= 0 && s.yuva() <= 3) {
					g.blit(RenderPipelines.GUI_TEXTURED, Dokular.kucukIkon(k.sampiyon(), s.yuva()), 24, y, 0, 0, 8, 8, 8, 8);
				} else {
					g.fill(26, y + 3, 30, y + 7, renk(s.tur()));
				}
				String sa = f.plainSubstrByWidth(s.ad().getString(), w - 110);
				g.text(f, sa, 35, y, 0xFFD0D0D0, false);
				String m = sayi(s.miktar());
				int mx = w - f.width(m) - 5;
				g.text(f, m, mx, y, renk(s.tur()), false);
				if (s.kalkan() >= 0.5F) {
					String ks = I18n.get("sampiyonlar.olum_ozeti.kalkan", sayi(s.kalkan()));
					g.text(f, ks, mx - f.width(ks) - 4, y, 0xFF8A8A9A, false);
				}
				y += SATIR;
			}
			y += 3;
		}
		// Alt satırlar: toplam (+ kalkanın emdiği), altında türler
		g.fill(0, y - 1, w, y, 0x40FFFFFF);
		String t = I18n.get("sampiyonlar.olum_ozeti.toplam", sayi(toplam));
		g.text(f, t, 5, y + 2, 0xFFFFD060, true);
		float kalkan = o.kalkan();
		if (kalkan >= 0.5F) {
			String s = I18n.get("sampiyonlar.olum_ozeti.kalkan", sayi(kalkan));
			g.text(f, s, w - 5 - f.width(s), y + 2, 0xFF8A8A9A, false);
		}
		y += 10;
		int x = w - 5;
		String[] anahtar = {"sampiyonlar.olum_ozeti.gercek", "sampiyonlar.olum_ozeti.buyu", "sampiyonlar.olum_ozeti.fiziksel"};
		int[] tur = {OlumOzetiPayload.GERCEK, OlumOzetiPayload.BUYU, OlumOzetiPayload.FIZIKSEL};
		for (int i = 0; i < 3; i++) {
			float m = o.tur(tur[i]);
			if (m < 0.5F) continue;
			String s = I18n.get(anahtar[i], sayi(m));
			x -= f.width(s);
			g.text(f, s, x, y + 2, renk(tur[i]), false);
			x -= 8;
		}
	}

	private static void ikon(GuiGraphicsExtractor g, OlumOzetiPayload.Kaynak k, int x, int y) {
		g.fill(x - 1, y - 1, x + 13, y + 13, k.olduren() ? 0xFFB03030 : 0xFF404048);
		if (k.tur() == OlumOzetiPayload.SAMPIYON && !k.sampiyon().isEmpty()) {
			g.blit(RenderPipelines.GUI_TEXTURED, Dokular.portre(k.sampiyon()), x, y, 0, 0, 12, 12, 12, 12);
			return;
		}
		ItemStack it = new ItemStack(switch (k.tur()) {
			case OlumOzetiPayload.KULE -> Items.STONE_BRICKS;
			case OlumOzetiPayload.MINYON -> Items.IRON_SWORD;
			case OlumOzetiPayload.CANAVAR -> Items.BONE;
			case OlumOzetiPayload.EPIK -> Items.DRAGON_HEAD;
			case OlumOzetiPayload.CEVRE -> Items.LAVA_BUCKET;
			default -> Items.ZOMBIE_HEAD;
		});
		g.fill(x, y, x + 12, y + 12, 0xFF202028);
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(0.75F, 0.75F);
		g.item(it, 0, 0);
		g.pose().popMatrix();
	}
}
