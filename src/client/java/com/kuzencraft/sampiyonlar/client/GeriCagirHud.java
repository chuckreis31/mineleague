package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.network.GeriCagirDurumPayload;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Geri çağırma kanalı: yetenek çubuğunun üstünde "Üsse dönülüyor" yazısı ve dolan çubuk (LoL'deki gibi). */
public class GeriCagirHud implements HudElement {
	/** Kanalın biteceği istemci oyun zamanı (tick); 0 = kanal yok. */
	private static volatile long bitis;
	private static volatile int toplam = 160;

	public static void durumGeldi(GeriCagirDurumPayload p) {
		Minecraft mc = Minecraft.getInstance();
		toplam = Math.max(1, p.toplam());
		bitis = p.kalan() <= 0 || mc.level == null ? 0 : mc.level.getGameTime() + p.kalan();
	}

	/** Bağlantı kesilince / yeni dünyada ({@link IstemciDurumu}). */
	public static void sifirla() {
		bitis = 0;
	}

	public static boolean kanalda() {
		return bitis != 0;
	}

	/** Testler için: çubuğun toplam süresi (tick; sunucunun bildirdiği gerçek kanal süresi) ve şu anki doluluk oranı (0..1). */
	public static float[] cubuk() {
		Minecraft mc = Minecraft.getInstance();
		float kalan = bitis == 0 || mc.level == null ? 0 : bitis - mc.level.getGameTime();
		return new float[] {toplam, bitis == 0 ? 0 : Math.max(0, Math.min(1, 1 - kalan / toplam))};
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (bitis == 0 || mc.level == null || mc.player == null) return;
		float simdi = mc.level.getGameTime() + delta.getGameTimeDeltaPartialTick(false);
		float kalan = bitis - simdi;
		if (kalan <= -5) {
			bitis = 0;
			return;
		}
		float oran = Math.max(0, Math.min(1, 1 - kalan / toplam));
		Font f = mc.font;
		int w = 120, h = 7;
		int x = g.guiWidth() / 2 - w / 2, y = g.guiHeight() - 100;
		String yazi = net.minecraft.client.resources.language.I18n.get("sampiyonlar.hud.geri_cagir", String.format("%.1f", Math.max(0, kalan / 20F)));
		g.text(f, yazi, g.guiWidth() / 2 - f.width(yazi) / 2, y - 11, 0xFFBFE4FF, true);
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xC0000000);
		g.fill(x, y, x + (int) (w * oran), y + h, 0xFF5AA0FF);
		g.fill(x, y, x + (int) (w * oran), y + 2, 0xFFBFE4FF);
	}
}
