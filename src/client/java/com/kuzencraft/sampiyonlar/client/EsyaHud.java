package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.network.EnvanterPayload;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/** Maçta alt panelin sağında (LoL düzeni): 3 × 2 eşya yuvası (5-0 tuşları), totem (" tuşu), geri çağırma (B) ve altın. */
public class EsyaHud implements HudElement {
	public static volatile EnvanterPayload durum = EnvanterPayload.BOS;

	static final int YUVA = 18;

	/** Yuvanın tuş etiketi (Kontroller'deki atamaya göre; varsayılan eşyalar 5-0, totem "). */
	public static String tus(int yuva) {
		net.minecraft.client.KeyMapping k = yuva == com.kuzencraft.sampiyonlar.mac.Totemler.YUVA ? SampiyonlarClient.TOTEM_TUSU
				: yuva >= 0 && yuva < SampiyonlarClient.ESYA_TUSLARI.length ? SampiyonlarClient.ESYA_TUSLARI[yuva] : null;
		if (k == null) return "";
		String s = k.getTranslatedKeyMessage().getString();
		return s.length() > 2 ? s.substring(0, 2) : s;
	}

	/** Bir yuvayı çiz (çerçeve, simge, adet). */
	static void yuvaCiz(GuiGraphicsExtractor g, Font f, int x, int y, String id, int adet, int cerceve) {
		g.fill(x, y, x + YUVA, y + YUVA, 0xC0141418);
		g.outline(x, y, YUVA, YUVA, cerceve);
		if (id == null || id.isEmpty()) return;
		EsyaIkonu.ciz(g, id, x + 1, y + 1, 16);
		if (adet > 1) g.text(f, String.valueOf(adet), x + YUVA - 1 - f.width(String.valueOf(adet)), y + YUVA - 8, 0xFFFFFFFF, true);
	}

	/**
	 * Etkin eşyanın beklemesi (LoL'deki gibi): yuvanın kalan oranı kadarı alttan karartılır, ortada kalan saniye.
	 * Sunucu yarım saniyede bir gönderir; arada istemci tick'iyle azaltılır ki sayı akıcı insin.
	 */
	static void beklemeCiz(GuiGraphicsExtractor g, Font f, int x, int y, int kalanTick, int toplamTick) {
		int kalan = Math.max(0, kalanTick - gecenTick());
		if (kalan <= 0) return;
		double oran = toplamTick > 0 ? Math.min(1, kalan / (double) toplamTick) : 1;
		int h = (int) Math.ceil((YUVA - 2) * oran);
		g.fill(x + 1, y + YUVA - 1 - h, x + YUVA - 1, y + YUVA - 1, 0xB0000000);
		String sn = String.valueOf((kalan + 19) / 20);
		g.text(f, sn, x + (YUVA - f.width(sn)) / 2, y + 5, 0xFFFFFFFF, true);
	}

	/** Son envanter paketinden beri geçen istemci tick'i (paket yarım saniyede bir gelir). */
	private static int gecenTick() {
		Minecraft mc = Minecraft.getInstance();
		return mc.level == null ? 0 : (int) Math.max(0, Math.min(20, mc.level.getGameTime() - alindi));
	}

	/**
	 * Orman yavrusu yuvasında ödül (treat) sayısı (LoL eşyanın üstünde yük gösterir): sağ altta yeşil. Yalnız yavru
	 * eşyasında ve sunucu sayıyı gönderdiyse.
	 * @param k yuvanın simge boyu
	 */
	static void yavruSayisi(GuiGraphicsExtractor g, Font f, int x, int y, int k, String id) {
		int odul = durum.yavru().odul();
		if (odul < 0 || id == null || id.isEmpty()) return;
		com.google.gson.JsonObject e = com.kuzencraft.sampiyonlar.stat.LolVeri.esya(id);
		if (e == null || !e.has("yavru")) return;
		String n = String.valueOf(odul);
		g.text(f, n, x + k - f.width(n), y + k - 7, 0xFF7CF07C, true);
	}

	/** Bir sonraki evrim eşiği (15, sonra 35): ödül/hedef yazısı için. */
	static int yavruHedefi(int odul) {
		com.google.gson.JsonArray e = com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.veri().getAsJsonArray("evrim");
		return odul < e.get(0).getAsInt() ? e.get(0).getAsInt() : e.get(1).getAsInt();
	}

	/** Son paketin geldiği istemci oyun zamanı. */
	static volatile long alindi;

	public static void guncelle(EnvanterPayload p) {
		durum = p;
		Minecraft mc = Minecraft.getInstance();
		alindi = mc.level == null ? 0 : mc.level.getGameTime();
	}

	/** Alt paneldeki 16'lık yuva: simge, adet, tuş (sol altta küçük). */
	private static void panelYuvasi(GuiGraphicsExtractor g, Font f, int x, int y, String id, int adet, int kenar, String tus) {
		int K = AltPanel.ESYA;
		AltPanel.yuva(g, x, y, K, kenar);
		if (id != null && !id.isEmpty()) {
			EsyaIkonu.ciz(g, id, x, y, K);
			if (adet > 1) g.text(f, String.valueOf(adet), x + K - f.width(String.valueOf(adet)), y + K - 7, 0xFFFFFFFF, true);
		}
		if (!tus.isEmpty()) AltPanel.kucukYazi(g, f, tus, x + 1, y + K - 5, 0.6F, 0xC0E8E4D8, true);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		EnvanterPayload d = durum;
		Minecraft mc = Minecraft.getInstance();
		if (!d.mac() || mc.player == null || mc.gui.screen() instanceof DukkanEkrani || !AltPanel.gorunur()) return;
		Font f = mc.font;
		AltPanel.ac(g);
		int K = AltPanel.ESYA, ara = AltPanel.ESYA_ARA;
		int x0 = AltPanel.ESYA_X + 4, y0 = AltPanel.UST;
		// LoL düzeni: 3 × 2 eşya, sağda totem ve altında geri çağırma; altta ortada altın
		for (int i = 0; i < 6; i++) {
			int x = x0 + (i % 3) * ara, y = y0 + (i / 3) * ara;
			String id = i < d.esyalar().size() ? d.esyalar().get(i) : "";
			panelYuvasi(g, f, x, y, id, i < d.adetler().size() ? d.adetler().get(i) : 0, AltPanel.KENAR, tus(i));
			yavruSayisi(g, f, x, y, K, id);
			int kalan = Math.max(0, (i < d.beklemeler().size() ? d.beklemeler().get(i) : 0) - gecenTick());
			int toplamB = i < d.toplamBeklemeler().size() ? d.toplamBeklemeler().get(i) : 0;
			if (kalan > 0) {
				AltPanel.saatKarartmasi(g, x, y, K, toplamB > 0 ? Math.min(1, kalan / (double) toplamB) : 1);
				AltPanel.beklemeYazisi(g, f, x, y, K, Math.max(20, kalan));
			}
		}
		int tx = AltPanel.TOTEM_X;
		if (!d.totem().isEmpty()) {
			boolean goz = com.kuzencraft.sampiyonlar.mac.Gozcu.GOZ.equals(d.totem());
			panelYuvasi(g, f, tx, y0, d.totem(), 0, goz ? 0xFFC070FF : 0xFFB89A52, tus(com.kuzencraft.sampiyonlar.mac.Totemler.YUVA));
			if (goz) {
				// Gözcü Gözü: kalan süre (240 sn) altta mor; son 15 sn kırmızı
				String sn = String.valueOf(d.totemDolum());
				AltPanel.kucukYazi(g, f, sn, tx + K - f.width(sn) * 0.7F, y0 + K - 6, 0.7F, d.totemDolum() <= 15 ? 0xFFFF6060 : 0xFFE0A0FF, true);
			} else if (d.totemSarj() <= 0) {
				AltPanel.saatKarartmasi(g, tx, y0, K, 1);
				AltPanel.beklemeYazisi(g, f, tx, y0, K, d.totemDolum() * 20);
			} else {
				String n = String.valueOf(d.totemSarj());
				g.text(f, n, tx + K - f.width(n), y0 + K - 7, 0xFFFFE060, true);
			}
		} else {
			AltPanel.yuva(g, tx, y0, K, 0xFF8A7A40);
		}
		// Geri çağırma yuvası (totemin altında; LoL: B)
		int gy = y0 + ara;
		AltPanel.yuva(g, tx, gy, K, 0xFF3A6A9A);
		if (geriCagirSimge == null) geriCagirSimge = new ItemStack(net.minecraft.world.item.Items.RECOVERY_COMPASS);
		g.item(geriCagirSimge, tx, gy);
		String b = SampiyonlarClient.GERI_CAGIR_TUSU.getTranslatedKeyMessage().getString();
		AltPanel.kucukYazi(g, f, b.length() > 2 ? b.substring(0, 2) : b, tx + 1, gy + K - 5, 0.6F, 0xC0E8E4D8, true);

		// Altın: sikke + sayı, eşyaların altında ortada
		String altin = String.valueOf(d.altin());
		int aw = 9 + f.width(altin), ax = (AltPanel.ESYA_X + AltPanel.ESYA_SAG) / 2 - aw / 2, ay = AltPanel.ALTIN_Y;
		g.fill(AltPanel.ESYA_X + 3, ay - 1, AltPanel.ESYA_SAG - 3, ay + 9, 0xC0060A0E);
		AltPanel.sikke(g, ax, ay);
		g.text(f, altin, ax + 9, ay, AltPanel.ALTIN, true);
		hedefCiz(g, f, d, AltPanel.ESYA_X + 4, ay - 1);
		gorevYuvasiCiz(g, d, AltPanel.ESYA_SAG - 4 - HEDEF, ay - 1);
		if (d.dukkanda()) {
			String ip = net.minecraft.client.resources.language.I18n.get("sampiyonlar.hud.dukkan");
			g.text(f, ip, (AltPanel.ESYA_X + AltPanel.ESYA_SAG) / 2 - f.width(ip) / 2, -11, 0xFF9AE0A0, true);
		}
		g.pose().popMatrix();
	}

	/** Görev yuvası açık mı (Alt rol görevi tamamlandı: sunucu eşya listesini bir uzatır; son eleman o yuvadır)? */
	public static boolean gorevYuvasiAcik(EnvanterPayload d) {
		return d.esyalar().size() > com.kuzencraft.sampiyonlar.network.TabloPayload.GOREV_YUVASI;
	}

	/** Görev yuvasındaki eşya (çizme) ya da "". */
	public static String gorevEsyasi(EnvanterPayload d) {
		return gorevYuvasiAcik(d) ? d.esyalar().get(com.kuzencraft.sampiyonlar.network.TabloPayload.GOREV_YUVASI) : "";
	}

	/**
	 * Görev yuvası (A16; LoL "Role Quest slot": Alt rol görevinin çizmesi): altın şeridinin sağında küçük simge, yalnız yuva
	 * açıkken (boşken mavi boş çerçeve). Tuşu yok: çizmenin etkini olmaz.
	 */
	static void gorevYuvasiCiz(GuiGraphicsExtractor g, EnvanterPayload d, int x, int y) {
		if (!gorevYuvasiAcik(d)) return;
		g.fill(x - 1, y - 1, x + HEDEF + 1, y + HEDEF + 1, 0xFF4A7AB0);
		g.fill(x, y, x + HEDEF, y + HEDEF, 0xFF0C1218);
		EsyaIkonu.ciz(g, gorevEsyasi(d), x, y, HEDEF);
	}

	/** Hedef eşya simgesinin boyu (altın şeridinin solunda). */
	static final int HEDEF = 10;

	/**
	 * Hedef eşya (dükkânda sağ çift tık): altın şeridinin solunda küçük simge. Dükkândayken ve parası yeten sıradaki parça
	 * varsa çerçeve parlar ve hedef tuşu ({@code H}) yazılır: tek tuşla alınabilir.
	 */
	static void hedefCiz(GuiGraphicsExtractor g, Font f, EnvanterPayload d, int x, int y) {
		if (d.hedef().isEmpty()) return;
		java.util.List<String> sahip = new java.util.ArrayList<>(d.esyalar());
		while (sahip.size() < com.kuzencraft.sampiyonlar.mac.Dukkan.yuvaSayisi()) sahip.add("");
		boolean hazir = d.dukkanda() && com.kuzencraft.sampiyonlar.mac.DukkanKurali.siradakiParca(d.hedef(), sahip, d.altin(), id -> true) != null;
		boolean yanip = hazir && (System.currentTimeMillis() / 400) % 2 == 0;
		g.fill(x - 1, y - 1, x + HEDEF + 1, y + HEDEF + 1, yanip ? 0xFFFFE070 : hazir ? AltPanel.ALTIN : AltPanel.KENAR);
		g.fill(x, y, x + HEDEF, y + HEDEF, 0xFF0C1218);
		EsyaIkonu.ciz(g, d.hedef(), x, y, HEDEF);
		if (hazir) {
			String t = SampiyonlarClient.HEDEF_TUSU.getTranslatedKeyMessage().getString();
			AltPanel.kucukYazi(g, f, t.length() > 2 ? t.substring(0, 2) : t, x + HEDEF + 2, y + 2, 0.6F, 0xFFFFE070, true);
		}
	}

	/** Geri çağırma yuvasının simgesi (ilk çizimde: eşya bileşenleri yüklenmeden ItemStack kurulamaz). */
	private static ItemStack geriCagirSimge;
}
