package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.network.HaritaHedefPayload;
import com.kuzencraft.sampiyonlar.network.MinimapPayload.Birim;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

/**
 * Evrensel hedefli yetenek / eşyanın haritadan hedef seçimi ({@code champion/HaritaHedefi}): menzil çemberi içinde
 * bir nokta (Mega Cehennem Bombası, Şahin, Kurtuluş). Dost şampiyon {@link DostSecimEkrani}'ndan seçilir. Sunucu yeniden doğrular.
 */
public class HaritaSecimEkrani extends IsinlanmaEkrani {
	private final HaritaHedefPayload istek;

	public HaritaSecimEkrani(HaritaHedefPayload istek) {
		super(baslik(istek), istek.yuva());
		this.istek = istek;
	}

	private static Component baslik(HaritaHedefPayload h) {
		if (h.kaynak() == HaritaHedefPayload.YETENEK) {
			Champion c = ChampionRegistry.get(SampiyonlarClient.durum.sampiyon());
			if (c != null && h.yuva() >= 0 && h.yuva() < 4) return Component.empty().append(Ceviri.yetenekAdi(c, h.yuva()));
		} else {
			var esyalar = EsyaHud.durum.esyalar();
			if (h.yuva() >= 0 && h.yuva() < esyalar.size()) return Component.translatable("sampiyonlar.esya." + esyalar.get(h.yuva()));
		}
		return Component.empty();
	}

	@Override
	protected boolean secilebilir(Birim b) {
		return false; // birim değil nokta seçilir
	}

	@Override
	protected String baslikYazisi() {
		return I18n.get("sampiyonlar.harita_hedef.nokta_sec", getTitle().getString());
	}

	@Override
	protected String ipucu() {
		return I18n.get("sampiyonlar.harita_hedef.nokta_ipucu");
	}

	@Override
	protected void tiklandi(Birim b, double mx, double my) {
		int[] h = harita();
		if (mx < h[0] || my < h[1] || mx > h[0] + h[2] || my > h[1] + h[2]) return;
		double[] d = MinimapHud.dunya(mx, my, h[0], h[1], h[2]);
		if (!menzilde(d)) {
			mesaj = I18n.get("sampiyonlar.harita_hedef.menzil_disi");
			return;
		}
		if (ClientPlayNetworking.canSend(HaritaHedefPayload.TYPE)) {
			ClientPlayNetworking.send(new HaritaHedefPayload(istek.kaynak(), yuva, true, 0, (float) d[0], (float) d[1], 0, 0));
		}
		onClose();
	}

	/** Testler için: dünya (x, z)'nin ekrandaki gerçek pikseli (ekran açık değilse {-1, -1}). */
	public static int[] piksel(Minecraft mc, double x, double z) {
		if (!(mc.gui.screen() instanceof HaritaSecimEkrani e)) return new int[] {-1, -1};
		int[] h = e.harita();
		double o = mc.getWindow().getGuiScale();
		return new int[] {(int) ((MinimapHud.ekranX(x, z, h[0], h[2]) + 0.5) * o), (int) ((MinimapHud.ekranY(x, z, h[1], h[2]) + 0.5) * o)};
	}

	private boolean menzilde(double[] d) {
		var p = Minecraft.getInstance().player;
		return p != null && (istek.menzil() <= 0 || Math.hypot(d[0] - p.getX(), d[1] - p.getZ()) <= istek.menzil());
	}

	@Override
	protected void ustCiz(GuiGraphicsExtractor g, int x0, int y0, int s, int mx, int my) {
		var p = Minecraft.getInstance().player;
		if (p == null) return;
		MinimapHud.cember(g, x0, y0, s, p.getX(), p.getZ(), istek.menzil(), 0xFF9FD8FF);
		if (mx < x0 || my < y0 || mx > x0 + s || my > y0 + s) return;
		double[] d = MinimapHud.dunya(mx, my, x0, y0, s);
		MinimapHud.cember(g, x0, y0, s, d[0], d[1], istek.yaricap(), menzilde(d) ? 0xFFFFD86A : 0xFFFF5A4A);
	}
}
