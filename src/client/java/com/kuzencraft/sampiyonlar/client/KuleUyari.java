package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.network.KuleUyariPayload;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;

/**
 * Kule hedef uyarısı (LoL'deki gibi; sunucu yalnız hedef alınan oyuncuya yollar). Kilitlenme anında bir kez özgün iki
 * darbeli uyarı sesi ({@code ModSesleri.KULE_HEDEF}) ve ekranın köşelerinde amber çerçeve (kule hedefte kaldıkça sönük
 * kalır; Ar-Ge 27 C: kırmızı hasar/düşük can kenarından ayrı biçim); kule hedefte kaldıkça kuleden sana kırmızı çizgi
 * ({@code efekt.KuleUyariGorseli}).
 */
public class KuleUyari implements HudElement {
	/** Seni hedef alan kulenin varlık kimliği (-1 = yok). */
	private static volatile int kuleId = -1;
	/** Son kilitlenmenin istemci oyun zamanı (tick). */
	private static volatile long baslangic = Long.MIN_VALUE / 2;
	/** Testler için: alınan kilitlenme uyarısı sayısı (her biri bir ses). */
	public static volatile int sayac;
	/** Kenar parlamasının süresi (tick). */
	private static final float PARLAMA = 20;

	public static void al(KuleUyariPayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (!p.aktif()) {
			if (p.kuleId() == kuleId) kuleId = -1;
			return;
		}
		kuleId = p.kuleId();
		baslangic = mc.level == null ? 0 : mc.level.getGameTime();
		sayac++;
		// Özgün iki darbeli alarm (Ar-Ge 25 P2; konumsuz, yalnız sana)
		mc.getSoundManager().play(SimpleSoundInstance.forUI(com.kuzencraft.sampiyonlar.mac.ModSesleri.KULE_HEDEF, 1.0F, 0.8F));
	}

	/** Seni hedef alan kule (yoksa -1). */
	public static int kule() {
		return kuleId;
	}

	/** Kilitlenmeden beri geçen tick (kesirli). */
	public static float gecen(float kesir) {
		Minecraft mc = Minecraft.getInstance();
		return mc.level == null ? Float.MAX_VALUE : mc.level.getGameTime() - baslangic + kesir;
	}

	/** Maç bitince / dünyadan çıkınca. */
	public static void sifirla() {
		kuleId = -1;
	}

	/** Amber (kırmızı hasar/düşük can kenarından ve beyaz KK parlamasından ayrı ton). */
	public static final int RENK = 0xFFB01E;
	/** Testler için: son karede köşe çerçevesinin alfası (0 = çizilmedi). */
	public static volatile float sonAlfa;

	/**
	 * Ekranın dört köşesinde amber köşe çerçevesi (Ar-Ge 27 C): kilitlenmede 1 sn atarak parlar, kule hedefte kaldıkça sönük
	 * kalır. Biçimi (köşe çerçevesi) ve tonu, kenar boyunca parlayan kırmızı hasar / düşük can uyarısından
	 * ({@link KendiDurumHud}) ayrışır; üçü birden gelince köşeler kırmızı tavana eklenmez.
	 */
	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (kuleId < 0) {
			sonAlfa = 0;
			return;
		}
		float t = gecen(delta.getGameTimeDeltaPartialTick(false));
		if (t < 0) return;
		float a;
		if (t <= PARLAMA) a = 0.55F + 0.4F * (float) Math.abs(Math.sin(t / PARLAMA * Math.PI * 2)); // iki atım
		else a = 0.5F;
		sonAlfa = a;
		int w = g.guiWidth(), h = g.guiHeight();
		int kol = Math.max(16, Math.min(w, h) / 7), kal = 3, pay = 3;
		int renk = ((int) (a * 255) << 24) | RENK, golge = ((int) (a * 110) << 24) | RENK;
		for (int kx = 0; kx < 2; kx++) {
			for (int ky = 0; ky < 2; ky++) {
				int x = kx == 0 ? pay : w - pay, y = ky == 0 ? pay : h - pay, sx = kx == 0 ? 1 : -1, sy = ky == 0 ? 1 : -1;
				kose(g, x, y, sx, sy, kol, kal, renk);
				kose(g, x + sx * kal, y + sy * kal, sx, sy, kol - kal, 2, golge); // içte yumuşak ikinci çizgi
			}
		}
	}

	/** {@code (x, y)} köşesinden {@code sx, sy} yönüne L biçimi. */
	private static void kose(GuiGraphicsExtractor g, int x, int y, int sx, int sy, int kol, int kal, int renk) {
		g.fill(Math.min(x, x + sx * kol), Math.min(y, y + sy * kal), Math.max(x, x + sx * kol), Math.max(y, y + sy * kal), renk);
		g.fill(Math.min(x, x + sx * kal), Math.min(y + sy * kal, y + sy * kol), Math.max(x, x + sx * kal), Math.max(y + sy * kal, y + sy * kol), renk);
	}
}
