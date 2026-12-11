package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.network.StatPayload;
import com.kuzencraft.sampiyonlar.stat.KaynakCubugu;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;

/**
 * LoL tarzı can/mana barı (şampiyon seçiliyken kalplerin, açlığın ve tecrübe çubuğunun yerine): alt panelde
 * yeteneklerin altında sayılı can barı (kalkan beyaz, 100 canlık çentikler), altında kaynak çubuğu
 * ({@link KaynakCubugu}: mana, enerji, akış, pasif yük ya da boş).
 * Seviye ve TP portrede ({@link AltPanel}), yetenek puanı yeteneklerin üstünde ({@link YetenekHud}).
 */
public class StatHud implements HudElement {
	/** Şampiyon seçiliyken vanilla can/açlık/zırh/TP gizlensin mi? */
	public static boolean aktif() {
		Minecraft mc = Minecraft.getInstance();
		return SampiyonlarClient.stat.aktif() && mc.player != null && !mc.player.isSpectator()
				&& !mc.player.getAbilities().instabuild;
	}

	/** Vanilla HUD parçasını şampiyon seçiliyken gizleyen sarmalayıcı. */
	public static HudElement gizle(HudElement vanilla) {
		return (g, d) -> {
			if (!aktif() && vanilla != null) vanilla.extractRenderState(g, d);
		};
	}

	/** Saniyelik yenilenme yazısı ({@code onda} = ×10): "+1.6". */
	public static String yenilenmeYazisi(int onda) {
		return "+" + String.format(java.util.Locale.ROOT, "%.1f", onda / 10.0);
	}

	private static void yenilenme(GuiGraphicsExtractor g, Font f, int onda, int sag, float y, int renk) {
		String r = yenilenmeYazisi(onda);
		float o = 0.6F;
		AltPanel.kucukYazi(g, f, r, sag - f.width(r) * o, y, o, renk, true);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (!AltPanel.gorunur()) return;
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		StatPayload s = SampiyonlarClient.stat;
		Font f = mc.font;
		AltPanel.ac(g);
		int x0 = AltPanel.CUBUK_X, w = AltPanel.CUBUK_W;

		// Can barı: yeşil can (düşükken kırmızı), beyaz kalkan; LoL'deki gibi 100 canlık çentikler
		boolean olu = p.isSpectator();
		float can = olu ? 0 : p.getHealth(), max = Math.max(1, p.getMaxHealth()), kalkan = olu ? 0 : p.getAbsorptionAmount();
		float toplam = Math.max(max, can + kalkan);
		int hy = AltPanel.CAN_Y, hh = AltPanel.CAN_H;
		g.fill(x0 - 1, hy - 1, x0 + w + 1, hy + hh + 1, 0xFF05080A);
		g.fill(x0, hy, x0 + w, hy + hh, 0xFF1A1414);
		int canW = (int) (w * can / toplam), kalkanW = (int) (w * kalkan / toplam);
		boolean dusuk = can / max < 0.3F;
		g.fillGradient(x0, hy, x0 + canW, hy + hh, dusuk ? 0xFFE05040 : 0xFF4CC85A, dusuk ? 0xFF8A2018 : 0xFF1E7A2E);
		g.fill(x0 + canW, hy, x0 + canW + kalkanW, hy + hh, 0xFFE8E8E8);
		g.fill(x0, hy, x0 + canW, hy + 1, dusuk ? 0x60FFFFFF : 0x50FFFFFF);
		for (int c = 100; c < toplam; c += 100) {
			int cx = x0 + (int) (w * c / toplam);
			g.fill(cx, hy, cx + 1, hy + (c % 1000 == 0 ? hh : hh / 2), 0xA0000000);
		}
		String canYazi = Math.round(can) + (kalkan > 0 ? " (+" + Math.round(kalkan) + ")" : "") + " / " + Math.round(max);
		g.text(f, canYazi, x0 + w / 2 - f.width(canYazi) / 2, hy + 1, 0xFFFFFFFF, true);
		// Saniyelik yenilenme sağ uçta (LoL; Ar-Ge 23 A8)
		if (!olu && s.canYenilenme() > 0) yenilenme(g, f, s.canYenilenme(), x0 + w - 2, hy + 2.5F, 0xFFC8F0C0);

		// Kaynak çubuğu (stat/KaynakCubugu: mana mavi, enerji sarı, akış beyaz, pasif yük kırmızı; yoksa boş koyu şerit).
		// Başın üstündeki çubukla (CanCubugu) aynı tür ve renk.
		int my = AltPanel.MANA_Y, mh = AltPanel.MANA_H;
		g.fill(x0 - 1, my - 1, x0 + w + 1, my + mh + 1, 0xFF05080A);
		g.fill(x0, my, x0 + w, my + mh, 0xFF12161E);
		KaynakCubugu.Tur tur = KaynakCubugu.Tur.of(s.kaynak());
		if (tur.cubuk() && s.maxMana() > 0) {
			int manaW = (int) (w * Math.min(1, s.mana() / (float) s.maxMana()));
			g.fillGradient(x0, my, x0 + manaW, my + mh, tur.ust, tur.alt);
			if (tur.parlar(s.mana(), s.maxMana())) {
				// Dolu (akış: kalkan hazır): açık çerçeve ve yanıp sönen parıltı
				float n = (float) (0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 160.0));
				g.fill(x0, my, x0 + w, my + mh, ((int) (40 + 60 * n) << 24) | 0xFFFFFF);
				g.outline(x0 - 1, my - 1, w + 2, mh + 2, 0xFFFFFFFF);
			}
			String m = s.mana() + " / " + s.maxMana();
			float o = 0.7F;
			AltPanel.kucukYazi(g, f, m, x0 + w / 2F - f.width(m) * o / 2, my + 1, o, 0xFFFFFFFF, true);
			if (s.kaynakYenilenme() > 0) yenilenme(g, f, s.kaynakYenilenme(), x0 + w - 2, my + 1.5F, 0xFFC8DCFF);
		}
		g.pose().popMatrix();
	}
}
