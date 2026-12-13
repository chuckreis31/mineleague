package com.kuzencraft.sampiyonlar.client.efekt;

import com.kuzencraft.sampiyonlar.client.GorunumAyari;
import com.kuzencraft.sampiyonlar.network.SonVurusPayload;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.world.entity.LivingEntity;

/**
 * Son vuruş göstergesi, istemci (sunucu {@code stat/SonVurus}, {@link SonVurusPayload}): sunucunun gönderdiği düz vuruş
 * hasarım minyonun şu anki canına yetiyorsa (ya da can destek eşyasının infaz eşiğinin altındaysa) minyonun can çubuğu
 * beyaz çizilir ({@code MinyonGorseli}). Can istemcide canlı; yalnız hasar sunucudan gelir, böylece gösterge can düştüğü
 * kare yanar. Yalnız kendi vuruşum, yalnız bende. Ayar: {@link GorunumAyari#sonVurusGostergesi}.
 * {@code IstemciDurumu.sifirla} → {@link #sifirla}.
 */
public final class SonVurusGostergesi {
	/** Göstergedeki çubuğun dolgu rengi (LoL'deki gibi beyaz). */
	public static final int RENK = 0xFFFFFF;

	private static volatile Map<Integer, Float> hasar = Map.of();
	private static volatile float infaz;
	/** Testler için: gösterge rengiyle çizilen minyon çubuğu sayısı (birikir). */
	public static volatile int cizilen;

	private SonVurusGostergesi() {}

	static void init() {
		ClientPlayNetworking.registerGlobalReceiver(SonVurusPayload.TYPE, (p, ctx) -> geldi(p));
	}

	public static void geldi(SonVurusPayload p) {
		Map<Integer, Float> m = new HashMap<>();
		for (SonVurusPayload.Satir s : p.satirlar()) m.put(s.kimlik(), s.hasar());
		hasar = m;
		infaz = p.infaz();
	}

	/** Bağlantı kesilince / yeni dünyada (IstemciDurumu): kimlikler başka dünyada başka varlıklara ait. */
	public static void sifirla() {
		hasar = Map.of();
		infaz = 0;
	}

	/** Testler: sunucudan bu minyonun düz vuruş hasarı geldi mi (yoksa null). */
	public static Float hasar(int kimlik) {
		return hasar.get(kimlik);
	}

	/** Bir düz vuruşum bu minyonu öldürür mü (ayar açık ve sunucu bu minyonu listelediyse)? */
	public static boolean oldurur(LivingEntity m) {
		if (!GorunumAyari.get().sonVurusGostergesi) return false;
		Float h = hasar.get(m.getId());
		float can = m.getHealth();
		if (h == null || can <= 0) return false;
		return can <= h || infaz > 0 && can <= m.getMaxHealth() * infaz;
	}
}
