package com.kuzencraft.sampiyonlar.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

/**
 * Görünüm ayarları (Ar-Ge 27 C, teşhis sorun 8): {@link GorunumAyari}'nın bütün alanları tek ekranda, her satırda kısa
 * açıklama (TR + EN). Kaydırıcılar efekt yoğunlukları (%30–100), seçim baş üstü ad, aç/kapa diğerleri; her değişiklik hemen
 * kaydedilir ({@code config/sampiyonlar-gorunum.json}). Yalnız istemci: sunucuya bir şey gitmez. Açma yolu: atış ayar ekranının
 * (X) "Görünüm" düğmesi ya da {@code /mineleague gorunum} ({@code /mineleague display}). Görünüş {@link AtisAyarEkrani} ile aynı.
 */
public class GorunumAyarEkrani extends OlcekliEkran {
	private static final int PW = 380, SATIR = 21, UST = 26, KONTROL = 168;
	private static final int ALTIN = AltPanel.ALTIN, YAZI = AltPanel.YAZI, SOLUK = 0xFF8C93A0;

	/** Bir ayar satırı: anahtar (çeviri {@code sampiyonlar.gorunum.<anahtar>} + {@code .aciklama}). */
	private record Satir(String anahtar, int y) {}

	private record Dugme(String kimlik, int x, int y, int w, int h, Runnable tik) {
		boolean icinde(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	/** Kaydırıcı: değer 0,3–1; sürüklenirken {@code ayarla} çağrılır. */
	private record Kaydirici(String kimlik, int x, int y, int w, int h, Function<GorunumAyari, Float> oku, Consumer<Float> ayarla) {
		boolean icinde(double mx, double my) {
			return mx >= x - 2 && mx < x + w + 2 && my >= y - 2 && my < y + h + 2;
		}

		float deger(double mx) {
			float t = (float) Math.max(0, Math.min(1, (mx - x) / w));
			return Math.round((0.3F + 0.7F * t) * 20) / 20F; // %5 adım
		}
	}

	private final Screen onceki;
	private final List<Satir> satirlar = new ArrayList<>();
	private final List<Dugme> dugmeler = new ArrayList<>();
	private final List<Kaydirici> kaydiricilar = new ArrayList<>();
	private Kaydirici surukle;
	private Button kapatDugmesi, varsayilanDugmesi;
	private int px, py, ph;

	public GorunumAyarEkrani() {
		this(null);
	}

	public GorunumAyarEkrani(Screen onceki) {
		super(Component.translatable("sampiyonlar.gorunum.baslik"), PW + 20, UST + 14 * SATIR + 34);
		this.onceki = onceki;
	}

	@Override
	protected void kur() {
		ph = UST + 14 * SATIR + 30;
		px = (sg - PW) / 2;
		py = (sy - ph) / 2;
		kapatDugmesi = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.ekran.kapat"), b -> onClose())
				.bounds(px + PW - 52, py + ph - 22, 44, 15).build());
		varsayilanDugmesi = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.gorunum.varsayilan"), b -> {
			GorunumAyari.varsayilan();
			GorunumAyari.kaydet();
		}).bounds(px + 8, py + ph - 22, 96, 15).build());
		yenile();
	}

	private void yenile() {
		satirlar.clear();
		dugmeler.clear();
		kaydiricilar.clear();
		int kx = px + PW - 10 - KONTROL;
		int y = py + UST;
		// Efekt yoğunlukları
		satir("efekt_yogunlugu", y);
		kaydiricilar.add(new Kaydirici("efekt_yogunlugu", kx + 4, y + 6, KONTROL - 44, 6, a -> a.efektYogunlugu, v -> GorunumAyari.get().efektYogunlugu = v));
		y += SATIR;
		satir("dost_efekt_yogunlugu", y);
		kaydiricilar.add(new Kaydirici("dost_efekt_yogunlugu", kx + 4, y + 6, KONTROL - 44, 6, a -> a.dostEfektYogunlugu, v -> GorunumAyari.get().dostEfektYogunlugu = v));
		y += SATIR;
		// Baş üstü ad: üç seçenek
		satir("ad", y);
		GorunumAyari.Ad[] adlar = GorunumAyari.Ad.values();
		int bw = (KONTROL - 2 * 3) / 3;
		for (int i = 0; i < adlar.length; i++) {
			GorunumAyari.Ad ad = adlar[i];
			dugmeler.add(new Dugme("ad_" + ad.name().toLowerCase(Locale.ROOT), kx + i * (bw + 3), y + 2, bw, 14, () -> GorunumAyari.get().ad = ad));
		}
		y += SATIR;
		// Aç/kapa
		for (String a : List.of("alan_kenari_takim_rengi", "mermi_isin_isareti", "yakin_dost_saydam", "savas_yazilari", "hasar_kenar_uyarisi",
				"dusuk_can_uyarisi", "son_mermi_uyarisi", "kk_orta_gosterge", "hasar_yonu", "son_vurus_gostergesi", "renk_koru")) {
			satir(a, y);
			dugmeler.add(new Dugme(a, kx + KONTROL - 64, y + 2, 64, 14, () -> degistir(a)));
			y += SATIR;
		}
	}

	private void satir(String anahtar, int y) {
		satirlar.add(new Satir(anahtar, y));
	}

	/** Aç/kapa alanı (anahtar → GorunumAyari alanı). */
	static boolean acik(GorunumAyari a, String anahtar) {
		return switch (anahtar) {
			case "alan_kenari_takim_rengi" -> a.alanKenariTakimRengi;
			case "mermi_isin_isareti" -> a.mermiIsinIsareti;
			case "yakin_dost_saydam" -> a.yakinDostSaydam;
			case "savas_yazilari" -> a.savasYazilari;
			case "hasar_kenar_uyarisi" -> a.hasarKenarUyarisi;
			case "dusuk_can_uyarisi" -> a.dusukCanUyarisi;
			case "son_mermi_uyarisi" -> a.sonMermiUyarisi;
			case "kk_orta_gosterge" -> a.kkOrtaGosterge;
			case "hasar_yonu" -> a.hasarYonu;
			case "son_vurus_gostergesi" -> a.sonVurusGostergesi;
			case "renk_koru" -> a.renkKoru;
			default -> false;
		};
	}

	static void degistir(String anahtar) {
		GorunumAyari a = GorunumAyari.get();
		boolean v = !acik(a, anahtar);
		switch (anahtar) {
			case "alan_kenari_takim_rengi" -> a.alanKenariTakimRengi = v;
			case "mermi_isin_isareti" -> a.mermiIsinIsareti = v;
			case "yakin_dost_saydam" -> a.yakinDostSaydam = v;
			case "savas_yazilari" -> a.savasYazilari = v;
			case "hasar_kenar_uyarisi" -> a.hasarKenarUyarisi = v;
			case "dusuk_can_uyarisi" -> a.dusukCanUyarisi = v;
			case "son_mermi_uyarisi" -> a.sonMermiUyarisi = v;
			case "kk_orta_gosterge" -> a.kkOrtaGosterge = v;
			case "hasar_yonu" -> a.hasarYonu = v;
			case "son_vurus_gostergesi" -> a.sonVurusGostergesi = v;
			case "renk_koru" -> a.renkKoru = v;
			default -> {}
		}
	}

	@Override
	protected void ciz(GuiGraphicsExtractor g, int mx, int my, float a) {
		AltPanel.plaka(g, px, py, px + PW, py + ph);
		g.centeredText(this.font, I18n.get("sampiyonlar.gorunum.baslik"), px + PW / 2, py + 7, ALTIN);
		g.fill(px + 8, py + 19, px + PW - 8, py + 20, AltPanel.KENAR);
		GorunumAyari ayar = GorunumAyari.get();
		int x0 = px + 10, etiketEn = PW - 20 - KONTROL - 8;
		for (int i = 0; i < satirlar.size(); i++) {
			Satir s = satirlar.get(i);
			if (i > 0) g.fill(px + 8, s.y() - 2, px + PW - 8, s.y() - 1, 0x404A5560);
			g.text(this.font, kirp(I18n.get("sampiyonlar.gorunum." + s.anahtar()), etiketEn), x0, s.y() + 1, YAZI, true);
			String ac = I18n.get("sampiyonlar.gorunum." + s.anahtar() + ".aciklama");
			float o = 0.7F;
			AltPanel.kucukYazi(g, this.font, kirp(ac, (int) (etiketEn / o)), x0, s.y() + 11, o, SOLUK, false);
		}
		for (Kaydirici k : kaydiricilar) {
			float v = k.oku().apply(ayar);
			boolean ust = k.icinde(mx, my) || k == surukle;
			g.fill(k.x(), k.y() + 2, k.x() + k.w(), k.y() + 4, 0xFF2A323C);
			int dolu = k.x() + Math.round((v - 0.3F) / 0.7F * k.w());
			g.fill(k.x(), k.y() + 2, dolu, k.y() + 4, ALTIN);
			g.fill(dolu - 2, k.y() - 1, dolu + 2, k.y() + k.h() + 1, ust ? 0xFFFFFFFF : AltPanel.KENAR_ACIK);
			g.text(this.font, Math.round(v * 100) + "%", k.x() + k.w() + 8, k.y() - 1, YAZI, true);
		}
		for (Dugme d : dugmeler) {
			boolean secik = secikMi(ayar, d.kimlik());
			boolean ust = d.icinde(mx, my);
			g.fill(d.x(), d.y(), d.x() + d.w(), d.y() + d.h(), secik ? 0xFF2D4A38 : ust ? 0xFF253240 : 0xFF141C24);
			g.outline(d.x(), d.y(), d.w(), d.h(), secik ? ALTIN : ust ? AltPanel.KENAR_ACIK : AltPanel.KENAR);
			g.centeredText(this.font, kirp(dugmeMetni(ayar, d.kimlik()), d.w() - 4), d.x() + d.w() / 2, d.y() + 3, secik ? ALTIN : YAZI);
		}
		widgetlar(g, mx, my, a);
	}

	private static boolean secikMi(GorunumAyari ayar, String kimlik) {
		if (kimlik.startsWith("ad_")) return ayar.ad.name().toLowerCase(Locale.ROOT).equals(kimlik.substring(3));
		return acik(ayar, kimlik);
	}

	private static String dugmeMetni(GorunumAyari ayar, String kimlik) {
		if (kimlik.startsWith("ad_")) return I18n.get("sampiyonlar.gorunum.ad." + kimlik.substring(3));
		return I18n.get(acik(ayar, kimlik) ? "sampiyonlar.gorunum.acik" : "sampiyonlar.gorunum.kapali");
	}

	@Override
	protected boolean tiklandi(MouseButtonEvent e, boolean ciftTik) {
		if (super.tiklandi(e, ciftTik)) return true;
		if (e.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
		for (Kaydirici k : kaydiricilar) {
			if (k.icinde(e.x(), e.y())) {
				surukle = k;
				k.ayarla().accept(k.deger(e.x()));
				GorunumAyari.kaydet();
				return true;
			}
		}
		for (Dugme d : dugmeler) {
			if (d.icinde(e.x(), e.y())) {
				d.tik().run();
				GorunumAyari.kaydet();
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (surukle != null) {
			surukle.ayarla().accept(surukle.deger(sanal(e.x())));
			return true;
		}
		return super.mouseDragged(e, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		if (surukle != null) {
			surukle = null;
			GorunumAyari.kaydet();
		}
		return super.mouseReleased(e);
	}

	@Override
	public void onClose() {
		GorunumAyari.kaydet();
		minecraft.gui.setScreen(onceki);
	}

	// --- Testler için ---

	public static int[] dugmeKonumu(Minecraft mc, String kimlik) {
		if (!(mc.gui.screen() instanceof GorunumAyarEkrani ek)) return new int[] {-1, -1};
		for (Dugme d : ek.dugmeler) {
			if (d.kimlik().equals(kimlik)) return ek.piksel(d.x() + d.w() / 2.0, d.y() + d.h() / 2.0);
		}
		for (Kaydirici k : ek.kaydiricilar) {
			if (k.kimlik().equals(kimlik)) return ek.piksel(k.x() + k.w() / 2.0, k.y() + k.h() / 2.0);
		}
		return new int[] {-1, -1};
	}

	/** Düğme/kaydırıcı çakışması, panel dışı ve sığmayan etiket ya da açıklama (bu dilde). */
	public static List<String> yerlesimSorunlari(Minecraft mc) {
		if (!(mc.gui.screen() instanceof GorunumAyarEkrani ek)) return List.of("görünüm ayar ekranı açık değil");
		List<String> sorunlar = new ArrayList<>();
		Map<String, int[]> kutular = new LinkedHashMap<>();
		for (Dugme d : ek.dugmeler) kutular.put(d.kimlik(), new int[] {d.x(), d.y(), d.x() + d.w(), d.y() + d.h()});
		for (Kaydirici k : ek.kaydiricilar) kutular.put(k.kimlik(), new int[] {k.x(), k.y(), k.x() + k.w() + 30, k.y() + k.h()});
		for (Button b : new Button[] {ek.kapatDugmesi, ek.varsayilanDugmesi}) {
			if (b != null) kutular.put(b.getMessage().getString(), new int[] {b.getX(), b.getY(), b.getX() + b.getWidth(), b.getY() + b.getHeight()});
		}
		List<String> adlar = new ArrayList<>(kutular.keySet());
		for (int i = 0; i < adlar.size(); i++) {
			int[] r = kutular.get(adlar.get(i));
			if (r[0] < ek.px || r[1] < ek.py || r[2] > ek.px + PW || r[3] > ek.py + ek.ph) sorunlar.add(adlar.get(i) + " panel dışında");
			for (int j = i + 1; j < adlar.size(); j++) {
				int[] s = kutular.get(adlar.get(j));
				if (r[0] < s[2] && s[0] < r[2] && r[1] < s[3] && s[1] < r[3]) sorunlar.add(adlar.get(i) + " ∩ " + adlar.get(j));
			}
		}
		int etiketEn = PW - 20 - KONTROL - 8;
		for (Satir s : ek.satirlar) {
			String ad = I18n.get("sampiyonlar.gorunum." + s.anahtar()), ac = I18n.get("sampiyonlar.gorunum." + s.anahtar() + ".aciklama");
			if (ek.font.width(ad) > etiketEn) sorunlar.add(s.anahtar() + " etiketi sığmıyor");
			if (ek.font.width(ac) * 0.7F > etiketEn) sorunlar.add(s.anahtar() + " açıklaması sığmıyor");
		}
		for (Dugme d : ek.dugmeler) {
			if (ek.font.width(dugmeMetni(GorunumAyari.get(), d.kimlik())) > d.w() - 4) sorunlar.add(d.kimlik() + " düğme metni sığmıyor");
		}
		return sorunlar;
	}
}
