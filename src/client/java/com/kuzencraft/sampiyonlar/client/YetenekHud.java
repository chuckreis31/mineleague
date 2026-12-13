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
		int[] ulti = ultiSeviyeleri();
		var veri = veri();
		if (slot == 3 && !com.kuzencraft.sampiyonlar.stat.Statlar.ultiPuanli(veri)) return false; // Çekiç Mucit
		int enFazla = slot == 3 ? ulti.length : com.kuzencraft.sampiyonlar.stat.Statlar.temelDereceSayisi(veri);
		if (derece >= enFazla) return false;
		int sonraki = derece + 1;
		int gerekli = slot == 3 ? ulti[sonraki - 1] : 2 * sonraki - 1;
		return st.seviye() >= gerekli;
	}

	/** Seçili şampiyonun ulti derece seviyeleri (çoğunda 6/11/16; Mantra Bilgesi 1/6/11/16). */
	private static int[] ultiSeviyeleri() {
		return com.kuzencraft.sampiyonlar.stat.Statlar.ultiSeviyeleri(veri());
	}

	private static com.kuzencraft.sampiyonlar.stat.LolVeri.Sampiyon veri() {
		DurumPayload d = SampiyonlarClient.durum;
		return d == null || d.sampiyon().isEmpty() ? null : com.kuzencraft.sampiyonlar.stat.LolVeri.get(d.sampiyon());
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

		// Şampiyon pasifi (Ar-Ge 23 A7): yük (eskiden portrenin üstündeki sayaç yazısı) ve bekleme bu yuvada
		pasifYuvasi(g, font, c, d, st);

		// LoL: harcanmamış yetenek puanı varsa yeteneklerin üstünde "SEVİYE ATLA! +N" ve geliştirilebilenlerin üstünde ok
		boolean puanVar = st.aktif() && st.puan() > 0 && !mc.player.isSpectator(); // ölüyken gizli (ölüm özetine yer)
		int kayma = CephaneHud.yukseklik(); // mermi göstergesi yetenek sırasının hemen üstünde: üstündeki yazılar kalkar
		CephaneHud.ciz(g, font);
		if (puanVar) {
			String s = net.minecraft.client.resources.language.I18n.get("sampiyonlar.hud.seviye_atla", st.puan());
			int ox = AltPanel.YETENEK_X + (4 * AltPanel.YETENEK_ARA) / 2;
			g.text(font, s, ox - font.width(s) / 2, -22 - kayma, AltPanel.ALTIN, true);
		}

		for (int i = 0; i < 4; i++) {
			int x = AltPanel.YETENEK_X + i * AltPanel.YETENEK_ARA;
			int y = AltPanel.UST;
			int K = AltPanel.YETENEK;
			Champion yc = OduncHud.yuvaSampiyonu(c, i); // ödünç kit (Parti 24): misafire gitmeyen yuva oyuncunun kendi şampiyonundan
			boolean pasif = yc.temelBekleme(i) == 0;
			int aktif = d.aktifSureler().get(i);
			int derece = st.aktif() ? DonusumHud.derece(c, st, i) : 1;
			if (derece == 0 && OduncHud.serbest(c, i)) derece = 1; // serbest yuva öğrenilmemiş de olsa açık

			AltPanel.yuva(g, x, y, K, aktif > 0 ? 0xFFFFE070 : AltPanel.KENAR);
			g.blit(RenderPipelines.GUI_TEXTURED, Dokular.kucukIkon(yc.id(), yc == c ? DonusumHud.ikonYuvasi(c, i) : i), x, y, 0, 0, K, K, K, K);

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
				int enFazla = DonusumHud.dereceSayisi(c, i, ultiSeviyeleri(), com.kuzencraft.sampiyonlar.stat.Statlar.temelDereceSayisi(veri()));
				int nw = 3, ara = 1, top = enFazla * nw + (enFazla - 1) * ara;
				int nx = x + (K - top) / 2;
				for (int n = 0; n < enFazla; n++) {
					g.fill(nx + n * (nw + ara), y + K + 2, nx + n * (nw + ara) + nw, y + K + 4, n < derece ? 0xFFF0C860 : 0xFF2A3038);
				}
				// Mana bedeli (sol üstte küçük)
				int bedel = st.manaBedeli().get(i);
				if (bedel > 0 && derece > 0) AltPanel.kucukYazi(g, font, String.valueOf(bedel), x + 1, y + 1, 0.6F, 0xFF8AB8FF, true);
				// Geliştirilebilir: yuvanın üstünde altın ok kutusu
				if (puanVar && gelistirilebilir(st, i)) okKutusu(g, x + K / 2, -11 - kayma);
			}

			DonusumHud.digerForm(g, font, c, x, y, K, i); // dönüşümlü: öbür formun ikonu ve beklemesi (Parti 21)

			// Aktif etki: kalan süre (ok kutusu varsa onun da üstünde)
			if (aktif > 0) {
				String s = (aktif + 19) / 20 + "s";
				int ay = (puanVar ? -32 : -10) - kayma;
				g.text(font, s, x + K / 2 - font.width(s) / 2, ay, 0xFFFFE070, true);
			}
		}
		OduncHud.sure(g, font, c);
		g.pose().popMatrix();
	}

	/**
	 * Pasif yuvası (LoL'de Q'nun solundaki küçük kare): ikon = şampiyonun pasif yuvası (beklemesiz yetenek yuvası) varsa onun
	 * ikonu, yoksa portresi; beklemesi {@code Champion.pasifBeklemesi} (saat gölgesi + saniye), yükü {@code Champion.pasifYuku}
	 * sağ altta. İmleç serbestken üstüne gelince pasifin adı, açıklaması ve sayaç etiketi ({@code hudYukEtiketi}).
	 */
	static void pasifYuvasi(GuiGraphicsExtractor g, Font font, Champion c, DurumPayload d, com.kuzencraft.sampiyonlar.network.StatPayload st) {
		int x = AltPanel.PASIF_X, y = AltPanel.PASIF_Y, K = AltPanel.PASIF;
		int yuk = c.pasifYuku(d.yuk());
		AltPanel.yuva(g, x, y, K, AltPanel.KENAR);
		int slot = pasifSlotu(c);
		if (slot >= 0) g.blit(RenderPipelines.GUI_TEXTURED, Dokular.kucukIkon(c.id(), slot), x, y, 0, 0, K, K, K, K);
		else g.blit(RenderPipelines.GUI_TEXTURED, Dokular.portre(c.id()), x, y, 0, 0, K, K, K, K);
		if (st.aktif() && st.pasifKalan() > 0 && st.pasifToplam() > 0) {
			AltPanel.saatKarartmasi(g, x, y, K, Math.min(1, st.pasifKalan() / (double) st.pasifToplam()));
			AltPanel.beklemeYazisi(g, font, x, y, K, st.pasifKalan());
		}
		if (yuk > 0) {
			String s = String.valueOf(yuk);
			float o = 0.75F;
			AltPanel.kucukYazi(g, font, s, x + K - font.width(s) * o, y + K - 8 * o + 0.5F, o, 0xFFFFE08A, true);
		}
		// İpucu (imleç serbestken)
		Minecraft mc = Minecraft.getInstance();
		if (mc.mouseHandler.isMouseGrabbed()) return;
		AltPanel.Yer yer = AltPanel.yer(g);
		double mx = (mc.mouseHandler.getScaledXPos(mc.getWindow()) - yer.x()) / yer.olcek();
		double my = (mc.mouseHandler.getScaledYPos(mc.getWindow()) - yer.y()) / yer.olcek();
		if (mx < x || mx >= x + K || my < y || my >= y + K) return;
		g.setTooltipForNextFrame(font, pasifIpucu(c, d.yuk()), java.util.Optional.empty(),
				(int) mc.mouseHandler.getScaledXPos(mc.getWindow()), (int) mc.mouseHandler.getScaledYPos(mc.getWindow()));
	}

	/** Pasifin beklemesiz yetenek yuvası (Gümüş Oklar gibi); yoksa -1 (portre çizilir). */
	public static int pasifSlotu(Champion c) {
		for (int i = 0; i < 4; i++) if (c.temelBekleme(i) == 0) return i;
		return -1;
	}

	/** Pasif ipucu: ad, açıklama, sayaç etiketi. */
	public static java.util.List<net.minecraft.network.chat.Component> pasifIpucu(Champion c, int yuk) {
		java.util.List<net.minecraft.network.chat.Component> l = new java.util.ArrayList<>();
		var ad = com.kuzencraft.sampiyonlar.Ceviri.pasifAdi(c);
		int slot = pasifSlotu(c);
		l.add((ad != null ? ad : slot >= 0 ? com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(c, slot) : com.kuzencraft.sampiyonlar.Ceviri.sampiyonAdi(c))
				.copy().withStyle(net.minecraft.ChatFormatting.GOLD));
		var ac = com.kuzencraft.sampiyonlar.Ceviri.pasifAciklamasi(c);
		if (ac == null && slot >= 0) ac = com.kuzencraft.sampiyonlar.Ceviri.yetenekAciklamasi(c, slot);
		if (ac != null) l.add(ac.copy().withStyle(net.minecraft.ChatFormatting.GRAY));
		String etiket = c.hudYukEtiketi(yuk);
		if (etiket != null) l.add(net.minecraft.network.chat.Component.literal(etiket).withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
		return l;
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
