package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.client.kalip.KalipModu;
import com.kuzencraft.sampiyonlar.network.KalkanPayload;
import com.mojang.blaze3d.platform.InputConstants;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

/**
 * Vadi kalkanının istemci tuş katmanı (Ar-Ge 14 §6): maçta <b>başka modların</b> tuş atamaları susar: basılı sayılmaz
 * ({@code isDown}), tıklaması tüketilir ({@code consumeClick}), tuş olayı eşleşmez ({@code matches}). Kanca genel
 * ({@code client/mixin/TusKalkaniMixin}, bütün {@link KeyMapping}'ler); mod adına özel kod yok.
 * <ul>
 *   <li>Neden bütün yabancı tuşlar (kullanıcı, 21 Kasım 2026): Combat Roll'un takla tuşu (R) hareketi istemcide yapar
 *       ({@code isDown} → hız), sunucuya giden paketi ağ duvarı sustursa da oyuncu atılır. Sunucu hareketi istemciden aldığı
 *       için tek çare tuşun kendisi.</li>
 *   <li>Serbest: vanilya atamaları ({@code Options}'ın kendi alanları; onlar {@code SampiyonlarClient.vanilyaYut}'ta), modun
 *       kendi tuşları, sunucunun izin listesindeki modlar ({@link KalkanPayload#izinli}: sesli sohbet, emote, gölgelendirici...;
 *       atamanın kategorisinin ad alanı ya da adının bir parçası kalıba uyarsa). İzinli mod da modun tuşuyla aynı tuştaysa
 *       susar (eski çakışma kuralı).</li>
 *   <li>"Modun tuşu" = modun kategorisinde ({@link SampiyonlarClient#KATEGORI}) kayıtlı atamalar, maçta iş görmeyen Vadi
 *       yerleştirme kalıbı tuşları hariç. Oyuncu tuşu Kontroller'den taşırsa çakışma da taşınır (her tick yeniden bakılır).</li>
 *   <li>Yalnız maçta ({@link Gorus#macta} ve {@link SampiyonlarClient#modEtkin}); maç dışında hiçbir tuşa dokunulmaz (sessiz
 *       mod). Sunucu sahibi katmanı kapatabilir ({@link KalkanPayload}).</li>
 * </ul>
 * Kapsamadığı: tuşu {@code KeyMapping} yerine doğrudan klavye durumundan okuyan modlar (ör. kendi kısayol sistemi olanlar).
 */
public final class TusKalkani {
	private TusKalkani() {}

	/** Sunucunun tuş katmanı ayarı (kalkan başlarken gelir; bağlantı başına varsayılan açık). */
	public static volatile boolean sunucuIzni = true;
	/** Bu tick'te katman çalışıyor mu (tick başında hesaplanır; kancalar her çağrıda yalnız buna ve kümeye bakar). */
	static volatile boolean aktif;
	/** Modun maçta iş gören tuşlarının şu anki fiziksel tuşları. */
	private static volatile Set<InputConstants.Key> bizimTuslar = Set.of();
	/** Sunucunun maçta serbest bıraktığı mod ad alanı kalıpları (sonu {@code *} = önek). */
	private static final List<String> VARSAYILAN_IZINLI = List.of("sampiyonlar");
	private static volatile List<String> izinli = VARSAYILAN_IZINLI;
	/** Atama → izinli mi (kalıplar değişince boşalır; yalnız istemci iş parçacığı). */
	private static final Map<KeyMapping, Boolean> IZIN_ONBELLEGI = new IdentityHashMap<>();
	private static Set<KeyMapping> vanilya;
	/** Testler için: susan atamalardan tüketilen tıklama sayısı. */
	public static volatile int yutulan;

	public static void init() {
		ClientTickEvents.START_CLIENT_TICK.register(TusKalkani::tick);
		ClientPlayNetworking.registerGlobalReceiver(KalkanPayload.TYPE, (payload, ctx) -> {
			sunucuIzni = payload.tuslar();
			izinliAyarla(payload.izinli());
		});
	}

	/** {@link IstemciDurumu}: yeni bağlantıda sunucu ayarı varsayılana. */
	static void sifirla() {
		sunucuIzni = true;
		aktif = false;
		bizimTuslar = Set.of();
		izinliAyarla(VARSAYILAN_IZINLI);
	}

	/** Sunucunun izin listesi (testler de çağırır). */
	public static void izinliAyarla(List<String> l) {
		List<String> yeni = new java.util.ArrayList<>(VARSAYILAN_IZINLI);
		for (String k : l) if (!yeni.contains(k)) yeni.add(k);
		izinli = List.copyOf(yeni);
		synchronized (IZIN_ONBELLEGI) {
			IZIN_ONBELLEGI.clear();
		}
	}

	private static void tick(Minecraft mc) {
		boolean simdi = sunucuIzni && mc.player != null && mc.options != null && Gorus.macta() && SampiyonlarClient.modEtkin();
		if (!simdi) {
			aktif = false;
			return;
		}
		Set<InputConstants.Key> tuslar = new HashSet<>();
		List<KeyMapping> kalip = List.of(KalipModu.ONAY_TUSU, KalipModu.IPTAL_TUSU, KalipModu.DONDUR_TUSU, KalipModu.YUKARI_TUSU,
				KalipModu.ASAGI_TUSU);
		for (KeyMapping k : mc.options.keyMappings) {
			if (k.getCategory() != SampiyonlarClient.KATEGORI || kalip.contains(k) || k.isUnbound()) continue;
			tuslar.add(KeyMappingHelper.getBoundKeyOf(k));
		}
		bizimTuslar = tuslar;
		aktif = true;
	}

	/** Mixin: bu atama (şu an {@code tus}'a bağlı) susar mı? Çok sık çağrılır: önce ucuz denetimler. */
	public static boolean susar(KeyMapping k, InputConstants.Key tus) {
		if (!aktif || k.getCategory() == SampiyonlarClient.KATEGORI || k.isUnbound()) return false;
		if (vanilyaMi(k)) return false;
		if (bizimTuslar.contains(tus)) return true; // modun tuşuyla çakışan: izinli de olsa
		return !izinliMi(k);
	}

	/** Atama sunucunun izin listesindeki bir moda mı ait: kategorinin ad alanı ya da adın bir parçası kalıba uyuyor. */
	public static boolean izinliMi(KeyMapping k) {
		synchronized (IZIN_ONBELLEGI) {
			Boolean b = IZIN_ONBELLEGI.get(k);
			if (b == null) IZIN_ONBELLEGI.put(k, b = izinliHesapla(k, izinli));
			return b;
		}
	}

	static boolean izinliHesapla(KeyMapping k, List<String> kaliplar) {
		List<String> adlar = new java.util.ArrayList<>();
		String kategori = k.getCategory().id().getNamespace();
		if (!kategori.equals("minecraft")) adlar.add(kategori); // Combat Roll vanilya "Hareket" kategorisinde: ad alanı sayılmaz
		for (String p : k.getName().split("[.:]")) if (!p.isEmpty()) adlar.add(p);
		for (String ad : adlar) {
			for (String kalip : kaliplar) {
				if (kalip.endsWith("*") ? ad.startsWith(kalip.substring(0, kalip.length() - 1)) : ad.equals(kalip)) return true;
			}
		}
		return false;
	}

	/** Vanilya ataması mı: {@link Options}'ın kendi {@code KeyMapping} alanlarından biri (modların eklediği liste hariç). */
	public static boolean vanilyaMi(KeyMapping k) {
		Set<KeyMapping> v = vanilya;
		if (v == null) {
			Options o = Minecraft.getInstance().options;
			if (o == null) return false;
			v = vanilya = vanilyaTuslari(o);
		}
		return v.contains(k);
	}

	private static Set<KeyMapping> vanilyaTuslari(Options o) {
		Set<KeyMapping> s = Collections.newSetFromMap(new IdentityHashMap<>());
		for (Field f : Options.class.getDeclaredFields()) {
			// keyMappings = bütün liste (Fabric modların atamalarını ekler); mixin'in eklediği alanlar sentetik/ön ekli
			if (Modifier.isStatic(f.getModifiers()) || f.getName().equals("keyMappings") || f.getName().contains("$")) continue;
			try {
				if (f.getType() == KeyMapping.class) {
					f.setAccessible(true);
					if (f.get(o) instanceof KeyMapping k) s.add(k);
				} else if (f.getType() == KeyMapping[].class) {
					f.setAccessible(true);
					if (f.get(o) instanceof KeyMapping[] d) Collections.addAll(s, d);
				}
			} catch (ReflectiveOperationException | RuntimeException e) {
				// erişilemeyen alan: atla (vanilya sayılmaz, susmaz da: yalnız modun tuşlarıyla çakışırsa)
			}
		}
		// Yalnız vanilya kategorisindekiler (bir mod Options'a alan eklese bile kendi kategorisindeyse vanilya sayılmaz)
		s.removeIf(k -> !k.getCategory().id().getNamespace().equals("minecraft"));
		return s;
	}
}
