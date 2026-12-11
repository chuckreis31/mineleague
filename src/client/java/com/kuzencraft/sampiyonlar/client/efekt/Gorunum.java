package com.kuzencraft.sampiyonlar.client.efekt;

import com.kuzencraft.sampiyonlar.network.GorunumPayload;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/**
 * İstemcide birimlerin görünen durumu (Ar-Ge 23 ortak veri hattı; sunucu {@code stat/BirimGorunumu}, {@link GorunumPayload}).
 * Liste her pakette tamdır: listede olmayan birimde halka, KK çubuğu, infaz çizgisi, kalkan, sabır yok. Sunucu yalnız
 * görülen birimleri yolladığından sisteki rakibin durumu burada hiç yoktur. {@code IstemciDurumu.sifirla} → {@link #sifirla}.
 */
public final class Gorunum {
	private static volatile Map<Integer, GorunumPayload.Satir> satirlar = Map.of();
	private static volatile Map<Integer, GorunumPayload.Canavar> canavarlar = Map.of();
	/** Testler için: gelen paket sayısı. */
	public static volatile int paketSayisi;

	private Gorunum() {}

	static void init() {
		ClientPlayNetworking.registerGlobalReceiver(GorunumPayload.TYPE, (p, ctx) -> geldi(p));
	}

	public static void geldi(GorunumPayload p) {
		Map<Integer, GorunumPayload.Satir> s = new HashMap<>();
		for (GorunumPayload.Satir r : p.satirlar()) s.put(r.kimlik(), r);
		Map<Integer, GorunumPayload.Canavar> c = new HashMap<>();
		for (GorunumPayload.Canavar r : p.canavarlar()) c.put(r.kimlik(), r);
		satirlar = s;
		canavarlar = c;
		paketSayisi++;
	}

	/** Bağlantı kesilince / yeni dünyada (IstemciDurumu): kimlikler başka dünyada başka varlıklara ait. */
	public static void sifirla() {
		satirlar = Map.of();
		canavarlar = Map.of();
		CanCubugu.erimeSifirla();
	}

	public static boolean bos() {
		return satirlar.isEmpty() && canavarlar.isEmpty();
	}

	/** Birimin satırı; yoksa null. */
	public static GorunumPayload.Satir satir(Entity e) {
		return satirlar.get(e.getId());
	}

	public static GorunumPayload.Satir satir(int kimlik) {
		return satirlar.get(kimlik);
	}

	public static Map<Integer, GorunumPayload.Satir> satirlar() {
		return satirlar;
	}

	public static Map<Integer, GorunumPayload.Canavar> canavarlar() {
		return canavarlar;
	}

	public static boolean var(Entity e, int bit) {
		GorunumPayload.Satir s = satir(e);
		return s != null && s.var(bit);
	}

	/** Etkin KK'nin kalan oranı (0..1) ve kalan tick; KK yoksa / bittiyse null. */
	public static float[] kk(GorunumPayload.Satir s, float kesir) {
		Minecraft mc = Minecraft.getInstance();
		if (s == null || s.kk() == 0 || s.kkToplam() <= 0 || mc.level == null) return null;
		float kalan = s.kkBitis() - (mc.level.getGameTime() + kesir);
		if (kalan <= 0) return null;
		return new float[] {Math.min(1, kalan / s.kkToplam()), kalan};
	}

	/** "Görüldün" (A11): kendi satırımda bit var mı? */
	public static boolean goruldum() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && var(mc.player, GorunumPayload.GORULDUN);
	}
}
