package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Donusum;
import com.kuzencraft.sampiyonlar.network.DonusumPayload;
import com.kuzencraft.sampiyonlar.network.StatPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * Dönüşümlü şampiyonun HUD'u (Parti 21, {@code champion/Donusum}): {@link YetenekHud} yuvalarında şu anki formun ikonları
 * ({@code <id>_0..3}, ikinci formda {@code <id>_4..7}), her Q W E yuvasının üstünde öbür formun küçük ikonu ve beklemesi
 * (LoL'deki gibi: formdan çıkınca da işleyen süre görünür). Durum {@link Donusum#istemciDurumu} (sunucu {@link DonusumPayload}).
 */
public final class DonusumHud {
	private DonusumHud() {}

	static void init() {
		ClientPlayNetworking.registerGlobalReceiver(DonusumPayload.TYPE, (payload, context) -> Donusum.istemciAyarla(payload));
	}

	/** Bu yuvada çizilecek ikonun sırası ({@code Dokular.kucukIkon}). */
	public static int ikonYuvasi(Champion c, int slot) {
		return Donusum.tanim(c) != null && Donusum.istemciFormu(c) == 1 ? Donusum.AD_BASI + slot : slot;
	}

	/** Yuvanın gösterilen derecesi: ikinci formda derecesini ultiden alan yetenek (Vahşi Cadı) ultinin derecesini gösterir. */
	public static int derece(Champion c, StatPayload st, int slot) {
		Donusum.Tanim t = Donusum.tanim(c);
		if (t != null && slot < 3 && t.ikinciUltiDerecesi() && Donusum.istemciFormu(c) == 1) return st.derece().get(3);
		return st.derece().get(slot);
	}

	/** Gösterilen derece noktası sayısı. */
	public static int dereceSayisi(Champion c, int slot, int[] ultiSeviyeleri, int temel) {
		Donusum.Tanim t = Donusum.tanim(c);
		boolean ulti = slot == 3 || (t != null && t.ikinciUltiDerecesi() && Donusum.istemciFormu(c) == 1);
		return ulti ? ultiSeviyeleri.length : temel;
	}

	/** Q W E yuvasının üstüne öbür formun küçük ikonu (beklemedeyse karartma + saniye). */
	public static void digerForm(GuiGraphicsExtractor g, Font font, Champion c, int x, int y, int K, int slot) {
		if (slot > 2 || Donusum.tanim(c) == null) return;
		DonusumPayload d = Donusum.istemciDurumu();
		if (!c.id().equals(d.sampiyon())) return;
		int k = K / 2, kx = x + (K - k) / 2, ky = y - k - 3;
		int ikon = d.form() == 1 ? slot : Donusum.AD_BASI + slot;
		AltPanel.yuva(g, kx, ky, k, AltPanel.KENAR);
		g.blit(RenderPipelines.GUI_TEXTURED, Dokular.kucukIkon(c.id(), ikon), kx, ky, 0, 0, k, k, k, k);
		int sayac = d.sayaclar().get(slot);
		if (sayac > 0) {
			AltPanel.saatKarartmasi(g, kx, ky, k, sayac / (double) Math.max(1, d.maksSayaclar().get(slot)));
			String s = String.valueOf((sayac + 19) / 20);
			AltPanel.kucukYazi(g, font, s, kx + k / 2F - font.width(s) * 0.35F, ky + k / 2F - 3, 0.7F, 0xFFFFFFFF, true);
		}
	}
}
