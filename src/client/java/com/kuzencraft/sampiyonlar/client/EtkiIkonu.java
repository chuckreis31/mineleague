package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.network.EtkiPayload;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.Identifier;

/**
 * Etki karesinin ikonu (Ar-Ge 23 A2): {@code esya:<id>} eşya ikonu ({@link EsyaIkonu}), {@code run:<id>} rün ikonu, öbürleri
 * {@code textures/gui/etki/<ikon>.png} ({@code araclar/etki_ikonlari.py}, içerikte {@code icerik/lol/araclar/etki_ikonlari.py});
 * dokusu olmayan etkiye yedek çizim: türünün renginde koyu kare ve adının baş harfi.
 */
public final class EtkiIkonu {
	/** Çerçeve renkleri: güçlendirme yeşil, süresiz güçlendirme (yük, ruh) mavi, zayıflatma kırmızı. */
	public static final int GUCLU = 0xFF5ACB6A, KALICI = 0xFF5A9AF0, ZAYIF = 0xFFE0483C;

	private static final Map<String, Optional<Identifier>> DOKU = new ConcurrentHashMap<>();

	private EtkiIkonu() {}

	/** Etki dokusu (yoksa null). */
	public static Identifier doku(String ikon) {
		if (ikon == null || ikon.isEmpty()) return null;
		// Doku yolu küçük harf (stat_saldiriHizi -> stat_saldirihizi; araclar/etki_ikonlari.py öyle yazar)
		String yol = ikon.toLowerCase(java.util.Locale.ROOT);
		if (!Identifier.isValidPath(yol)) return null;
		return DOKU.computeIfAbsent(yol, k -> {
			Identifier d = Sampiyonlar.id("textures/gui/etki/" + k + ".png");
			return Minecraft.getInstance().getResourceManager().getResource(d).isPresent() ? Optional.of(d) : Optional.empty();
		}).orElse(null);
	}

	/** Testler: bu etkinin dokusu var mı (yoksa yedek çizim)? */
	public static boolean dokusuVar(EtkiPayload.Etki e) {
		return e.ikon().startsWith("esya:") || e.ikon().startsWith("run:") || doku(e.ikon()) != null;
	}

	public static void unut() {
		DOKU.clear();
	}

	public static int cerceve(EtkiPayload.Etki e) {
		return !e.guclendirme() ? ZAYIF : e.suresiz() ? KALICI : GUCLU;
	}

	/** Yalnız ikon ({@code boyut} kare). */
	public static void ciz(GuiGraphicsExtractor g, Font f, EtkiPayload.Etki e, int x, int y, int boyut) {
		String ikon = e.ikon();
		if (ikon.startsWith("esya:")) {
			EsyaIkonu.ciz(g, ikon.substring(5), x, y, boyut);
			return;
		}
		if (ikon.startsWith("run:")) {
			g.blit(RenderPipelines.GUI_TEXTURED, Dokular.run(ikon.substring(4)), x, y, 0, 0, boyut, boyut, boyut, boyut);
			return;
		}
		Identifier d = doku(ikon);
		if (d != null) {
			g.blit(RenderPipelines.GUI_TEXTURED, d, x, y, 0, 0, boyut, boyut, boyut, boyut);
			return;
		}
		// Yedek: türün renginde koyu kare + adın baş harfi
		int renk = cerceve(e);
		g.fill(x, y, x + boyut, y + boyut, (renk & 0x00FFFFFF) | 0x60000000);
		String ad = I18n.get(e.ad());
		String harf = ad.isEmpty() ? "?" : ad.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
		float o = Math.min(1F, (boyut - 2) / 8F);
		AltPanel.kucukYazi(g, f, harf, x + (boyut - f.width(harf) * o) / 2F, y + (boyut - 8 * o) / 2F + 0.5F, o, 0xFFFFFFFF, true);
	}

	/**
	 * Tam kare: koyu zemin, ikon, türünün renginde çerçeve, geçen süre kadar saat yönünde gölge
	 * ({@link AltPanel#saatKarartmasi}), sağ altta yük sayısı.
	 */
	public static void kare(GuiGraphicsExtractor g, Font f, EtkiPayload.Etki e, int x, int y, int boyut) {
		g.fill(x, y, x + boyut, y + boyut, AltPanel.PLAKA_IC);
		ciz(g, f, e, x, y, boyut);
		int kalan = EtkiHud.kalan(e);
		if (kalan > 0 && e.toplam() > 0) AltPanel.saatKarartmasi(g, x, y, boyut, 1 - Math.min(1, kalan / (double) e.toplam()));
		g.outline(x - 1, y - 1, boyut + 2, boyut + 2, cerceve(e));
		// Bitmek üzereyken çerçeve yanıp söner (son 2 sn)
		if (kalan > 0 && kalan < 40 && (kalan / 5) % 2 == 0) g.outline(x - 1, y - 1, boyut + 2, boyut + 2, 0xFFFFFFFF);
		if (e.yuk() > 0) {
			String y2 = String.valueOf(e.yuk());
			float o = boyut >= 12 ? 0.6F : 0.5F;
			AltPanel.kucukYazi(g, f, y2, x + boyut - f.width(y2) * o, y + boyut - 8 * o + 0.5F, o, 0xFFFFFFFF, true);
		}
	}
}
