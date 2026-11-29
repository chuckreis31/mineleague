package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.network.DurumPayload;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * Alt paneldeki 4 yetenek ({@link AltPanel} yerleşimi): beklemede saat yönünde açılan gölge ve saniye, sol altta tuş,
 * altında derece noktaları; puan varsa üstte "SEVİYE ATLA! +N" ve geliştirilebilenlerin üstünde ok (LoL düzeni).
 */
public class YetenekHud implements HudElement {
	/** Sunucudaki {@code Statlar.artirilabilir} ile aynı kural (temel: derece r için seviye 2r-1; ulti 6/11/16). */
	public static boolean gelistirilebilir(com.kuzencraft.sampiyonlar.network.StatPayload st, int slot) {
		int derece = st.derece().get(slot);
		int enFazla = slot == 3 ? 3 : 5;
		if (derece >= enFazla) return false;
		int sonraki = derece + 1;
		int gerekli = slot == 3 ? new int[] {6, 11, 16}[sonraki - 1] : 2 * sonraki - 1;
		return st.seviye() >= gerekli;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		DurumPayload d = SampiyonlarClient.durum;
		if (mc.player == null) return;

		gizlilikKarartmasi(g);

		if (d.sampiyon().isEmpty() || !AltPanel.gorunur()) return;
		Champion c = ChampionRegistry.get(d.sampiyon());
		if (c == null) return;

		Font font = mc.font;
		var st = SampiyonlarClient.stat;
		AltPanel.ac(g);

		// Şampiyona özel sayaç yazısı (ör. Kara Büyücü'nün Gücü) portrenin üstünde
		String etiket = c.hudYukEtiketi(d.yuk());
		if (etiket != null) g.text(font, etiket, AltPanel.PORTRE_X - 3, -11, 0xFFC890FF, true);

		// LoL: harcanmamış yetenek puanı varsa yeteneklerin üstünde "SEVİYE ATLA! +N" ve geliştirilebilenlerin üstünde ok
		boolean puanVar = st.aktif() && st.puan() > 0 && !mc.player.isSpectator(); // ölüyken gizli (ölüm özetine yer)
		if (puanVar) {
			String s = net.minecraft.client.resources.language.I18n.get("sampiyonlar.hud.seviye_atla", st.puan());
			int ox = AltPanel.YETENEK_X + (4 * AltPanel.YETENEK_ARA) / 2;
			g.text(font, s, ox - font.width(s) / 2, -22, AltPanel.ALTIN, true);
		}

		for (int i = 0; i < 4; i++) {
			int x = AltPanel.YETENEK_X + i * AltPanel.YETENEK_ARA;
			int y = AltPanel.UST;
			int K = AltPanel.YETENEK;
			boolean pasif = c.temelBekleme(i) == 0;
			int aktif = d.aktifSureler().get(i);
			int derece = st.aktif() ? st.derece().get(i) : 1;

			AltPanel.yuva(g, x, y, K, aktif > 0 ? 0xFFFFE070 : AltPanel.KENAR);
			g.blit(RenderPipelines.GUI_TEXTURED, Dokular.kucukIkon(c.id(), i), x, y, 0, 0, K, K, K, K);

			int sayac = d.sayaclar().get(i);
			int maks = Math.max(1, d.maksSayaclar().get(i));
			if (st.aktif() && derece == 0) {
				// Öğrenilmemiş: koyu gri
				g.fill(x, y, x + K, y + K, 0xC0101010);
			} else if (sayac > 0) {
				AltPanel.saatKarartmasi(g, x, y, K, sayac / (double) maks);
				AltPanel.beklemeYazisi(g, font, x, y, K, sayac);
			} else if (pasif) {
				// Pasif yük noktaları (ör. Gümüş Oklar)
				int yuk = d.yuk();
				for (int n = 0; n < 3; n++) {
					int px = x + 5 + n * 5;
					g.fill(px, y + K - 5, px + 4, y + K - 2, n < yuk ? 0xFFFFFFFF : 0x90000000);
				}
			} else if (st.aktif() && com.kuzencraft.sampiyonlar.stat.KaynakCubugu.Tur.of(st.kaynak()).bedelli && st.mana() < st.manaBedeli().get(i)) {
				// Mana yetersiz: mavi örtü (LoL)
				g.fill(x, y, x + K, y + K, 0x903050C0);
			}

			// Tuş harfi (sol alt köşede küçük etiket); pasifte gösterilmez
			if (!pasif) {
				String harf = SampiyonlarClient.TUSLAR[i].getTranslatedKeyMessage().getString();
				if (harf.length() > 2) harf = harf.substring(0, 2);
				int w = font.width(harf);
				g.fill(x - 1, y + K - 8, x + w + 1, y + K + 1, 0xE00A0E12);
				g.text(font, harf, x, y + K - 7, 0xFFE8E4D8, false);
			}

			if (st.aktif()) { // pasif yuvalar da derece alır (Gümüş Oklar)
				// Derece noktaları (yuvanın altında; LoL'deki gibi dolu = altın)
				int enFazla = i == 3 ? 3 : 5;
				int nw = 3, ara = 1, top = enFazla * nw + (enFazla - 1) * ara;
				int nx = x + (K - top) / 2;
				for (int n = 0; n < enFazla; n++) {
					g.fill(nx + n * (nw + ara), y + K + 2, nx + n * (nw + ara) + nw, y + K + 4, n < derece ? 0xFFF0C860 : 0xFF2A3038);
				}
				// Mana bedeli (sol üstte küçük)
				int bedel = st.manaBedeli().get(i);
				if (bedel > 0 && derece > 0) AltPanel.kucukYazi(g, font, String.valueOf(bedel), x + 1, y + 1, 0.6F, 0xFF8AB8FF, true);
				// Geliştirilebilir: yuvanın üstünde altın ok kutusu
				if (puanVar && gelistirilebilir(st, i)) okKutusu(g, x + K / 2, -11);
			}

			// Aktif etki: kalan süre (ok kutusu varsa onun da üstünde)
			if (aktif > 0) {
				String s = (aktif + 19) / 20 + "s";
				int ay = puanVar ? -32 : -10;
				g.text(font, s, x + K / 2 - font.width(s) / 2, ay, 0xFFFFE070, true);
			}
		}
		g.pose().popMatrix();
	}

	/** Seviye atlama oku: altın çerçeveli küçük kutu, içinde yukarı bakan ok (özgün çizim). */
	private static void okKutusu(GuiGraphicsExtractor g, int ortaX, int y) {
		int w = 14, h = 10, x = ortaX - w / 2;
		g.fill(x, y, x + w, y + h, 0xE0182430);
		g.outline(x, y, w, h, AltPanel.ALTIN);
		for (int r = 0; r < 3; r++) {
			g.fill(ortaX - 1 - r, y + 3 + r, ortaX + 1 + r, y + 4 + r, 0xFFFFE07A);
		}
	}

	/** Gizliyken ekran kenarları morumsu kararır: görünmez olduğunu birinci şahısta da anla. */
	private static void gizlilikKarartmasi(GuiGraphicsExtractor g) {
		float gizlilik = EfektDurumu.yerelGizlilikOrani();
		if (gizlilik <= 0) return;
		int w = g.guiWidth(), h = g.guiHeight();
		int a = (int) (0x90 * gizlilik);
		int koyu = (a << 24) | 0x1A0F2E;
		int seffaf = 0x001A0F2E;
		int kalinlik = Math.max(24, h / 5);
		g.fillGradient(0, 0, w, kalinlik, koyu, seffaf);
		g.fillGradient(0, h - kalinlik, w, h, seffaf, koyu);
		g.fill(0, 0, w, h, ((int) (0x28 * gizlilik) << 24) | 0x1A0F2E);
	}
}
