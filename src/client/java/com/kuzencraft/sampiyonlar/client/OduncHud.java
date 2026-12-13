package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.KitOdunc;
import com.kuzencraft.sampiyonlar.network.OduncPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;

/**
 * Ödünç kitin HUD'u (Parti 24, {@code champion/KitOdunc}; Viego'nun ele geçirmesi): {@link YetenekHud} yuvaları ödünç
 * şampiyonun ikonlarını çizer (durum paketi onun kimliğiyle gelir); misafire gitmeyen yuvanın ikonu / adı / göstergesi
 * {@link #yuvaSampiyonu} ile oyuncunun kendi şampiyonundan. Tek yuva kipinde (Parti 25, Sylas'ın Gasp'ı) durum paketi
 * sahibin kimliğiyle gelir; ödünç yuvanın ikonu / adı / göstergesi misafirden, şerit yalnız o yuvanın üstünde. Yuvaların üstünde kalan süre şeridi. Durum
 * {@link KitOdunc#istemciDurumu} (sunucu {@link OduncPayload}).
 */
public final class OduncHud {
	private OduncHud() {}

	static void init() {
		ClientPlayNetworking.registerGlobalReceiver(OduncPayload.TYPE, (payload, context) -> KitOdunc.istemciAyarla(payload, simdi()));
	}

	static void sifirla() {
		KitOdunc.istemciAyarla(null, 0);
	}

	private static long simdi() {
		Minecraft mc = Minecraft.getInstance();
		return mc.level == null ? 0 : mc.level.getGameTime();
	}

	/** Bu yuvanın ikonu, adı ve göstergesi hangi şampiyondan ({@code c} = durum paketindeki şampiyon)? */
	public static Champion yuvaSampiyonu(Champion c, int slot) {
		if (c == null) return null;
		String id = KitOdunc.istemciYuvaSampiyonu(c.id(), slot);
		Champion y = id.equals(c.id()) ? c : ChampionRegistry.get(id);
		return y == null ? c : y;
	}

	/** Bu yuva oyuncunun kendi şampiyonunun ödünç sürerken bedelsiz açık yuvası mı (öğrenilmemiş de olsa kullanılır)? */
	public static boolean serbest(Champion c, int slot) {
		OduncPayload o = KitOdunc.istemciDurumu();
		return c != null && !o.bos() && o.misafir().equals(c.id()) && (o.yuvalar() & (1 << slot)) == 0 && (o.serbest() & (1 << slot)) != 0;
	}

	/** Yetenek yuvalarının üstüne kalan süre şeridi ve etiketi (YetenekHud'un matrisinde). */
	static void sure(GuiGraphicsExtractor g, Font font, Champion c) {
		OduncPayload o = KitOdunc.istemciDurumu();
		if (c == null || o.bos()) return;
		boolean tam = o.misafir().equals(c.id()), tekYuva = !tam && o.asil().equals(c.id()); // tek yuva: HUD sahibinde (Sylas)
		if (!tam && !tekYuva) return;
		int kalan = KitOdunc.istemciKalan(simdi());
		if (kalan <= 0) return;
		int x = AltPanel.YETENEK_X, w = 4 * AltPanel.YETENEK_ARA - 2, y = AltPanel.UST - 5;
		if (tekYuva && o.yuvalar() != 0) { // şerit yalnız ödünç yuvaların üstünde
			int ilk = Integer.numberOfTrailingZeros(o.yuvalar()), son = 31 - Integer.numberOfLeadingZeros(o.yuvalar());
			x = AltPanel.YETENEK_X + ilk * AltPanel.YETENEK_ARA;
			w = (son - ilk + 1) * AltPanel.YETENEK_ARA - 2;
		}
		g.fill(x - 1, y - 1, x + w + 1, y + 3, 0xE00A0E12);
		g.fill(x, y, x + (int) Math.round(w * Math.min(1.0, kalan / (double) Math.max(1, o.toplam()))), y + 2, 0xFF58E0C0);
		String anahtar = "sampiyonlar.odunc." + o.asil();
		String ad = I18n.get(anahtar);
		if (ad.equals(anahtar)) ad = ""; // şampiyon etiket vermemiş
		String s = (ad.isEmpty() ? "" : ad + " ") + String.format("%.1f", kalan / 20.0);
		AltPanel.kucukYazi(g, font, s, x + w / 2F - font.width(s) * 0.35F, y - 8, 0.7F, 0xFF9FF5E0, true);
	}
}
