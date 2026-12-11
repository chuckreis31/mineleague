package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/**
 * Modun kendi ses olayları (Ar-Ge 25). Dosyalar {@code assets/sampiyonlar/sounds/...}, eşleme {@code sounds.json}.
 * P2 arayüz sesleri {@code araclar/arayuz_sesleri.py} ile sentezlenir (özgün). Hepsi Minecraft'ın "Arayüz" (UI) ses
 * kategorisinde çalar: oyuncu Seçenekler → Müzik ve Sesler → Arayüz kaydırıcısıyla kısar. Sunucudan çalan kişisel arayüz
 * sesi {@link Sesler#arayuz}, istemcide {@code SimpleSoundInstance.forUI}.
 */
public final class ModSesleri {
	private static final List<SoundEvent> HEPSI = new ArrayList<>();

	public static final SoundEvent DUKKAN_AL = kaydet("arayuz.dukkan_al");
	public static final SoundEvent DUKKAN_SAT = kaydet("arayuz.dukkan_sat");
	public static final SoundEvent DUKKAN_GERI_AL = kaydet("arayuz.dukkan_geri_al");
	public static final SoundEvent ESYA_DONUSTU = kaydet("arayuz.esya_donustu");
	public static final SoundEvent ALTIN = kaydet("arayuz.altin");
	public static final SoundEvent OLDURME_ODULU = kaydet("arayuz.oldurme_odulu");
	public static final SoundEvent SEVIYE_ATLA = kaydet("arayuz.seviye_atla");
	public static final SoundEvent YETENEK_YUKSELT = kaydet("arayuz.yetenek_yukselt");
	public static final SoundEvent HAZIR_DEGIL = kaydet("arayuz.hazir_degil");
	public static final SoundEvent PING_GENEL = kaydet("arayuz.ping_genel");
	public static final SoundEvent PING_TEHLIKE = kaydet("arayuz.ping_tehlike");
	public static final SoundEvent PING_SALDIR = kaydet("arayuz.ping_saldir");
	public static final SoundEvent PING_KAYIP = kaydet("arayuz.ping_kayip");
	public static final SoundEvent KULE_HEDEF = kaydet("arayuz.kule_hedef");
	public static final SoundEvent MENZIL_DISI = kaydet("arayuz.menzil_disi");

	private ModSesleri() {}

	private static SoundEvent kaydet(String ad) {
		var id = Sampiyonlar.id(ad);
		SoundEvent s = Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
		HEPSI.add(s);
		return s;
	}

	/** Mod açılışında çağrılır (sınıfı yükler, kayıt donmadan önce). */
	public static void init() {}

	/** Kayıtlı bütün mod sesleri (test: her birinin sounds.json satırı ve .ogg dosyası var mı). */
	public static List<SoundEvent> hepsi() {
		return Collections.unmodifiableList(HEPSI);
	}

	/** Ping türünün sesi (4 aile: genel bilgi, tehlike, saldırı, kayıp/görüş). */
	public static SoundEvent ping(int tur) {
		return switch (tur) {
			case Pingler.TEHLIKE, Pingler.GERI_CEKIL -> PING_TEHLIKE;
			case Pingler.SALDIR, Pingler.HEPSI_GIR, Pingler.ITTIR -> PING_SALDIR;
			case Pingler.KAYIP, Pingler.GORUS_YOK -> PING_KAYIP;
			default -> PING_GENEL;
		};
	}
}
