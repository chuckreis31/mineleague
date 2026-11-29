package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.network.TeslimPayload;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;

/**
 * Teslim / yeniden başlatma oylaması (LoL'deki gibi ekranın sağında): başlık, her seçmen için bir kutucuk (yeşil evet,
 * kırmızı hayır, gri bekliyor), "evet/gerekli" sayısı, kalan süre çubuğu ve oy vermediysen /ff evet | /ff hayir ipucu.
 */
public class TeslimHud implements HudElement {
	/** Son durum (tur 0 = gösterme). Testler okuyabilir. */
	public static volatile TeslimPayload durum = new TeslimPayload(0, 0, 0, 0, 0, 0, -1);
	/** Oylamanın biteceği istemci oyun zamanı (paket gelmezse kendiliğinden kapanır). */
	private static volatile long bitis;
	private static volatile int toplam = 1;

	/** Bağlantı kesilince / yeni dünyada ({@link IstemciDurumu}). */
	public static void sifirla() {
		durum = new TeslimPayload(0, 0, 0, 0, 0, 0, -1);
		bitis = 0;
	}

	public static void al(TeslimPayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (p.tur() != durum.tur() || p.kalan() > toplam) toplam = Math.max(1, p.kalan());
		durum = p;
		bitis = mc.level == null ? 0 : mc.level.getGameTime() + p.kalan();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		TeslimPayload d = durum;
		if (d.tur() == 0 || mc.level == null || mc.player == null) return;
		float kalan = bitis - (mc.level.getGameTime() + delta.getGameTimeDeltaPartialTick(false));
		if (kalan < -20) { // sunucu kapattı ya da paket gelmedi
			durum = new TeslimPayload(0, 0, 0, 0, 0, 0, -1);
			return;
		}
		Font f = mc.font;
		String baslik = I18n.get(d.tur() == 1 ? "sampiyonlar.hud.teslim" : "sampiyonlar.hud.teslim_yeniden");
		String sayi = I18n.get("sampiyonlar.hud.teslim_sayi", d.evet(), d.gerekli());
		int kutu = 9, ara = 3;
		int w = Math.max(Math.max(f.width(baslik), f.width(sayi)), d.secmen() * (kutu + ara)) + 12;
		int x = g.guiWidth() - w - 6, y = 30; // sağ üst: K/Ö/A'nın altında, minimapin üstünde
		g.fill(x, y, x + w, y + 46, 0xB0101418);
		g.fill(x, y, x + w, y + 1, 0xFFC8AA6E);
		g.text(f, baslik, x + 6, y + 4, 0xFFF0E6D2, true);
		// Seçmen kutucukları: önce evetler, sonra hayırlar, kalanı bekliyor
		int kx = x + 6, ky = y + 16;
		for (int i = 0; i < d.secmen(); i++) {
			int renk = i < d.evet() ? 0xFF3FBF5A : i < d.evet() + d.hayir() ? 0xFFD23C3C : 0xFF5A5F66;
			g.fill(kx, ky, kx + kutu, ky + kutu, 0xFF000000);
			g.fill(kx + 1, ky + 1, kx + kutu - 1, ky + kutu - 1, renk);
			kx += kutu + ara;
		}
		g.text(f, sayi, x + 6, y + 28, 0xFFBFC5CC, true);
		float oran = Math.max(0, Math.min(1, kalan / toplam));
		g.fill(x + 6, y + 40, x + w - 6, y + 42, 0xFF2A2E33);
		g.fill(x + 6, y + 40, x + 6 + (int) ((w - 12) * oran), y + 42, 0xFFC8AA6E);
		if (d.oyum() < 0) {
			String ipucu = I18n.get("sampiyonlar.hud.teslim_ipucu");
			g.text(f, ipucu, x - f.width(ipucu) - 4, y + 28, 0xFFFFE08A, true); // kutunun solunda (altı minimap)
		}
	}
}
