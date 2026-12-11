package com.kuzencraft.sampiyonlar.client.efekt;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;

/**
 * "Görüldün" göz simgesi (Ar-Ge 23 A11): çalıdayken / görünmezken / kamuflajlıyken rakip seni görüyorsa (totem, Kâhin
 * Merceği, Kontrol Totemi, yetenek, çalıya giren rakip...) nişangahın üstünde kırmızı göz ve "Görüldün". Karar sunucuda
 * ({@code mac/Sis.goruldu} → {@code stat/BirimGorunumu}, yalnız kendi satırında), istemci yalnız gösterir. Sessiz mod:
 * bit gelmezse hiçbir şey çizilmez.
 */
public final class GorulduSimgesi implements HudElement {
	/** Testler için: son karede çizildi mi. */
	public static volatile boolean cizildi;

	static void kaydet() {
		HudElementRegistry.addLast(Sampiyonlar.id("goruldun"), new GorulduSimgesi());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		cizildi = false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.hud.isHidden() || !Gorunum.goruldum()) return;
		int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2 - 46;
		// Hafif nabız (göz açılıp kapanmaz, parlaklığı oynar)
		float nabiz = 0.75F + 0.25F * (float) Math.sin(System.currentTimeMillis() / 180.0);
		int a = Math.round(255 * nabiz) << 24;
		int dis = a | 0xE03030, ic = a | 0xFFF0F0, bebek = 0xFF200808;
		// Badem biçimli göz: satır satır genişlik (piksel sanat, özgün)
		int[] yarim = {3, 6, 8, 9, 9, 8, 6, 3};
		int y0 = cy - yarim.length;
		for (int i = 0; i < yarim.length; i++) {
			int w = yarim[i] * 2, y = y0 + i * 2;
			g.fill(cx - w, y, cx + w, y + 2, dis);
			if (yarim[i] > 2) g.fill(cx - w + 3, y, cx + w - 3, y + 2, ic);
		}
		g.fill(cx - 4, cy - 5, cx + 4, cy + 5, a | 0xC02020);
		g.fill(cx - 2, cy - 3, cx + 2, cy + 3, bebek);
		String s = I18n.get("sampiyonlar.savas.goruldun");
		g.text(mc.font, s, cx - mc.font.width(s) / 2, cy + 10, a | 0xFF6060, true);
		cizildi = true;
	}
}
