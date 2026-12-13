package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.client.AtisAyari.Mod;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

/**
 * Ayarlar ekranı (X tuşu): 4 yetenek ve 2 sihirdar büyüsü için yuva başına Hızlı / Göstergeli / Normal seçimi,
 * "Hepsini uygula", "Yalnız şampiyonları hedefle" (aç/kapa ↔ basılı tut) tercihi ve skor tablosunda (Tab) farenin
 * davranışı (fare serbest ↔ kamera serbest; {@link AtisAyari#tabFareSerbest}).
 */
public class AtisAyarEkrani extends OlcekliEkran {
	private static final int PW = 340, PH = 246;
	private static final int ALTIN = AltPanel.ALTIN, YAZI = AltPanel.YAZI, SOLUK = 0xFF8C93A0;
	private static final Mod[] MODLAR = {Mod.HIZLI, Mod.GOSTERGELI, Mod.NORMAL};

	private record Dugme(String kimlik, int x, int y, int w, int h, Runnable tik) {
		boolean icinde(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private final List<Dugme> dugmeler = new ArrayList<>();
	private Button kapatDugmesi, gorunumDugmesi;
	private int px, py;

	public AtisAyarEkrani() {
		super(Component.translatable("sampiyonlar.ayar.baslik"), 360, 266);
	}

	@Override
	protected void kur() {
		px = (sg - PW) / 2;
		py = (sy - PH) / 2;
		kapatDugmesi = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.ekran.kapat"), b -> onClose())
				.bounds(px + PW - 52, py + PH - 22, 44, 15).build());
		// Ar-Ge 27 C: görünüm ayarları (efekt yoğunluğu, ad, uyarılar, renk körü paleti)
		gorunumDugmesi = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.gorunum.ac_dugme"),
				b -> minecraft.gui.setScreen(new GorunumAyarEkrani(this))).bounds(px + 8, py + PH - 22, 96, 15).build());
		yenileDugmeler();
	}

	private void yenileDugmeler() {
		dugmeler.clear();
		int x0 = px + 10;
		int sag = px + PW - 10;
		int btnW = 58, ara = 4;
		int grupX = sag - (btnW * 3 + ara * 2);

		// Hepsini uygula satırı
		int y = py + 24;
		for (int m = 0; m < MODLAR.length; m++) {
			Mod mod = MODLAR[m];
			dugmeler.add(new Dugme("hepsi_" + mod.anahtar, grupX + m * (btnW + ara), y, btnW, 14, () -> {
				AtisAyari.get().hepsiniAyarla(mod);
				AtisAyari.get().kaydet();
				SampiyonlarClient.modYenilendi();
			}));
		}

		// 4 yetenek
		y = py + 48;
		for (int i = 0; i < 4; i++) {
			int slot = i;
			for (int m = 0; m < MODLAR.length; m++) {
				Mod mod = MODLAR[m];
				dugmeler.add(new Dugme("yetenek_" + slot + "_" + mod.anahtar, grupX + m * (btnW + ara), y, btnW, 14, () -> {
					AtisAyari.get().yetenekAyarla(slot, mod);
					AtisAyari.get().kaydet();
					SampiyonlarClient.modYenilendi();
				}));
			}
			y += 19;
		}

		// 2 sihirdar büyüsü
		y += 4;
		for (int i = 0; i < 2; i++) {
			int slot = i;
			for (int m = 0; m < MODLAR.length; m++) {
				Mod mod = MODLAR[m];
				dugmeler.add(new Dugme("buyu_" + slot + "_" + mod.anahtar, grupX + m * (btnW + ara), y, btnW, 14, () -> {
					AtisAyari.get().buyuAyarla(slot, mod);
					AtisAyari.get().kaydet();
					SampiyonlarClient.modYenilendi();
				}));
			}
			y += 19;
		}

		// Yalnız şampiyonları hedefle modu (Aç/Kapa vs Basılı tut)
		int zY = y + 6;
		int zW = 92;
		dugmeler.add(new Dugme("yalniz_ac_kapa", sag - zW * 2 - ara, zY, zW, 15, () -> {
			AtisAyari.get().yalnizSampiyonBasiliTut = false;
			AtisAyari.get().kaydet();
		}));
		dugmeler.add(new Dugme("yalniz_basili_tut", sag - zW, zY, zW, 15, () -> {
			AtisAyari.get().yalnizSampiyonBasiliTut = true;
			AtisAyari.get().kaydet();
		}));
		// Skor tablosunda (Tab) fare: imleç serbest ↔ kamera serbest
		int tY = zY + 21;
		dugmeler.add(new Dugme("tab_fare_serbest", sag - zW * 2 - ara, tY, zW, 15, () -> {
			AtisAyari.get().tabFareSerbest = true;
			AtisAyari.get().kaydet();
		}));
		dugmeler.add(new Dugme("tab_kamera_serbest", sag - zW, tY, zW, 15, () -> {
			AtisAyari.get().tabFareSerbest = false;
			AtisAyari.get().kaydet();
		}));
		// X veya kapat düğmesi için x0 değişkeni kullanılmadı uyarısı olmasın
		if (x0 < 0) dugmeler.clear();
	}

	@Override
	protected void ciz(GuiGraphicsExtractor g, int mx, int my, float a) {
		AltPanel.plaka(g, px, py, px + PW, py + PH);
		g.centeredText(this.font, I18n.get("sampiyonlar.ayar.baslik"), px + PW / 2, py + 7, ALTIN);
		g.fill(px + 8, py + 19, px + PW - 8, py + 20, AltPanel.KENAR);

		AtisAyari ayar = AtisAyari.get();
		int x0 = px + 10;
		int etiketEn = PW - 20 - (58 * 3 + 8) - 6;

		// Hepsini uygula
		g.text(this.font, kirp(I18n.get("sampiyonlar.ayar.atis.hepsi"), etiketEn), x0, py + 27, SOLUK, true);
		g.fill(px + 8, py + 42, px + PW - 8, py + 43, 0x604A5560);

		Champion c = ChampionRegistry.get(SampiyonlarClient.durum.sampiyon());
		int y = py + 48;
		for (int i = 0; i < 4; i++) {
			String tus = SampiyonlarClient.TUSLAR[i].getTranslatedKeyMessage().getString();
			String ad = c != null ? Ceviri.yetenekAdi(c, i).getString() : I18n.get("sampiyonlar.ayar.atis.yetenek", i + 1);
			g.text(this.font, kirp("[" + tus + "] " + ad, etiketEn), x0, y + 3, YAZI, true);
			y += 19;
		}
		y += 4;
		List<String> buyuler = BuyuHud.durum.buyuler();
		for (int i = 0; i < 2; i++) {
			String tus = SampiyonlarClient.BUYU_TUSLARI[i].getTranslatedKeyMessage().getString();
			String ad = i < buyuler.size() && !buyuler.get(i).isEmpty()
					? Ceviri.buyuAdi(buyuler.get(i)).getString()
					: I18n.get("sampiyonlar.ayar.atis.buyu", i + 1);
			g.text(this.font, kirp("[" + tus + "] " + ad, etiketEn), x0, y + 3, YAZI, true);
			y += 19;
		}
		int zY = y + 6;
		String zTus = SampiyonlarClient.YALNIZ_SAMPIYON_TUSU.getTranslatedKeyMessage().getString();
		g.text(this.font, kirp(I18n.get("sampiyonlar.ayar.atis.yalniz_sampiyon", zTus), PW - 20 - 192), x0, zY + 4, YAZI, true);
		int tY = zY + 21;
		String tabTus = Minecraft.getInstance().options.keyPlayerList.getTranslatedKeyMessage().getString();
		g.text(this.font, kirp(I18n.get("sampiyonlar.ayar.tab.fare", tabTus), PW - 20 - 192), x0, tY + 4, YAZI, true);
		String imlecTus = SampiyonlarClient.TABLO_IMLEC_TUSU.getTranslatedKeyMessage().getString();
		String ipucu = I18n.get(ayar.tabFareSerbest ? "sampiyonlar.ayar.tab.ipucu_fare" : "sampiyonlar.ayar.tab.ipucu_kamera", tabTus, imlecTus);
		AltPanel.kucukYazi(g, this.font, ipucu, x0, tY + 20, 0.75F, SOLUK, false);

		for (Dugme d : dugmeler) {
			boolean secik = secikMi(ayar, d.kimlik());
			boolean ust = d.icinde(mx, my);
			g.fill(d.x(), d.y(), d.x() + d.w(), d.y() + d.h(),
					secik ? 0xFF2D4A38 : ust ? 0xFF253240 : 0xFF141C24);
			g.outline(d.x(), d.y(), d.w(), d.h(),
					secik ? ALTIN : ust ? AltPanel.KENAR_ACIK : AltPanel.KENAR);
			g.centeredText(this.font, dugmeMetni(d.kimlik()), d.x() + d.w() / 2, d.y() + 3, secik ? ALTIN : YAZI);
		}
		widgetlar(g, mx, my, a);
	}

	private static boolean secikMi(AtisAyari ayar, String kimlik) {
		if (kimlik.equals("yalniz_ac_kapa")) return !ayar.yalnizSampiyonBasiliTut;
		if (kimlik.equals("yalniz_basili_tut")) return ayar.yalnizSampiyonBasiliTut;
		if (kimlik.equals("tab_fare_serbest")) return ayar.tabFareSerbest;
		if (kimlik.equals("tab_kamera_serbest")) return !ayar.tabFareSerbest;
		if (kimlik.startsWith("yetenek_")) {
			String[] p = kimlik.split("_");
			return ayar.yetenekModu(Integer.parseInt(p[1])).anahtar.equals(p[2]);
		}
		if (kimlik.startsWith("buyu_")) {
			String[] p = kimlik.split("_");
			return ayar.buyuModu(Integer.parseInt(p[1])).anahtar.equals(p[2]);
		}
		if (kimlik.startsWith("hepsi_")) {
			String m = kimlik.substring("hepsi_".length());
			for (int i = 0; i < 4; i++) if (!ayar.yetenekModu(i).anahtar.equals(m)) return false;
			for (int i = 0; i < 2; i++) if (!ayar.buyuModu(i).anahtar.equals(m)) return false;
			return true;
		}
		return false;
	}

	private static String dugmeMetni(String kimlik) {
		if (kimlik.equals("yalniz_ac_kapa")) return I18n.get("sampiyonlar.ayar.atis.ac_kapa");
		if (kimlik.equals("yalniz_basili_tut")) return I18n.get("sampiyonlar.ayar.atis.basili_tut");
		if (kimlik.equals("tab_fare_serbest")) return I18n.get("sampiyonlar.ayar.tab.fare_serbest");
		if (kimlik.equals("tab_kamera_serbest")) return I18n.get("sampiyonlar.ayar.tab.kamera_serbest");
		String m = kimlik.substring(kimlik.lastIndexOf('_') + 1);
		return I18n.get("sampiyonlar.ayar.atis.mod." + m);
	}

	@Override
	protected boolean tiklandi(MouseButtonEvent e, boolean ciftTik) {
		if (super.tiklandi(e, ciftTik)) return true;
		if (e.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
		for (Dugme d : dugmeler) {
			if (d.icinde(e.x(), e.y())) {
				d.tik().run();
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (SampiyonlarClient.ATIS_AYAR_TUSU.matches(e)) {
			TusOku.basiliSay(SampiyonlarClient.ATIS_AYAR_TUSU);
			onClose();
			return true;
		}
		return super.keyPressed(e);
	}

	// --- Testler için ---

	public static int[] dugmeKonumu(Minecraft mc, String kimlik) {
		if (!(mc.gui.screen() instanceof AtisAyarEkrani ek)) return new int[] {-1, -1};
		for (Dugme d : ek.dugmeler) {
			if (d.kimlik().equals(kimlik)) return ek.piksel(d.x() + d.w() / 2.0, d.y() + d.h() / 2.0);
		}
		return new int[] {-1, -1};
	}

	public static List<String> yerlesimSorunlari(Minecraft mc) {
		if (!(mc.gui.screen() instanceof AtisAyarEkrani ek)) return List.of("atış ayar ekranı açık değil");
		List<String> sorunlar = new ArrayList<>();
		Map<String, int[]> kutular = new LinkedHashMap<>();
		for (Dugme d : ek.dugmeler) kutular.put(d.kimlik(), new int[] {d.x(), d.y(), d.x() + d.w(), d.y() + d.h()});
		if (ek.gorunumDugmesi != null) {
			kutular.put("gorunum", new int[] {ek.gorunumDugmesi.getX(), ek.gorunumDugmesi.getY(),
					ek.gorunumDugmesi.getX() + ek.gorunumDugmesi.getWidth(), ek.gorunumDugmesi.getY() + ek.gorunumDugmesi.getHeight()});
		}
		if (ek.kapatDugmesi != null) {
			kutular.put("kapat", new int[] {ek.kapatDugmesi.getX(), ek.kapatDugmesi.getY(),
					ek.kapatDugmesi.getX() + ek.kapatDugmesi.getWidth(), ek.kapatDugmesi.getY() + ek.kapatDugmesi.getHeight()});
		}
		List<String> adlar = new ArrayList<>(kutular.keySet());
		for (int i = 0; i < adlar.size(); i++) {
			int[] r = kutular.get(adlar.get(i));
			if (r[0] < ek.px || r[1] < ek.py || r[2] > ek.px + PW || r[3] > ek.py + PH) {
				sorunlar.add(adlar.get(i) + " panel dışında");
			}
			for (int j = i + 1; j < adlar.size(); j++) {
				int[] s = kutular.get(adlar.get(j));
				if (r[0] < s[2] && s[0] < r[2] && r[1] < s[3] && s[1] < r[3]) {
					sorunlar.add(adlar.get(i) + " ∩ " + adlar.get(j));
				}
			}
		}
		return sorunlar;
	}
}
