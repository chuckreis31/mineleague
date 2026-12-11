package com.kuzencraft.sampiyonlar.stat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.HataKalkani;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.champion.LolBirimi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.DoubleSupplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Eşya pasifleri ve etkin eşyalar (LoL). Her eşyanın json'daki {@code "pasifler"} listesi buradaki genel kancalara bağlanır;
 * şampiyon sınıfları bunları bilmez. Kancalar:
 * <ul>
 *   <li>{@link #saldiriCarpani} / {@link #isabetEtkileri}: normal vuruşun kritiği ve isabet etkileri (Sis Kenarı, Gazap, Büyü Kılıcı...).</li>
 *   <li>{@link #hasarVerildi} / {@link #hasarAlindi}: {@link Hasar} hattından; yetenek isabeti (Yankı, Azap, Mana Akışı), Oyma,
 *       Dikenler, savaş takibi.</li>
 *   <li>{@link #cikisCarpani}, {@link #gelenVurus}, {@link #buyuKalkaniEmer}, {@link #hayatCizgisi}, {@link #asiriIyilesme}.</li>
 *   <li>{@link #tick}: yükler, auralar (Yakma, Kışın Dokunuşu), Keder, Büyü Kalkanı, yanmalar, bölgeler.</li>
 *   <li>{@link #yetenekKullanildi}: Büyü Kılıcı'nı doldurur. {@link #kullan}: etkin eşyalar (5-0 tuşları).</li>
 * </ul>
 * LoL'deki "eşsiz" kuralı: aynı adlı pasiften yalnızca biri (en pahalı eşyanınki) çalışır.
 * Bütün sayılar {@code lol_degerleri.json → ekonomi.esyalar}.
 */
public final class EsyaPasifleri {
	/** Etkin bir pasif: adı, tipi, json değerleri ve geldiği eşya. */
	public record Pasif(String ad, String tip, JsonObject v, String esya) {
		double d(String k) {
			return v.has(k) ? v.get(k).getAsDouble() : 0;
		}

		int tick(String k) {
			return (int) Math.round(d(k) * 20);
		}
	}

	/** Oyuncu başına pasif durumu (testler okuyabilsin diye açık). */
	public static final class Durum {
		public long buyuKiliciBitis = -1, buyuKiliciHazir;
		public int ofkeYuk, hayaletSayac;
		public long ofkeBitis;
		public long sonSampiyonSavasi = -100000, savasBaslangic;
		public long sonHasarOlayi = -100000;
		public long sonSampiyonaHasar = -100000, sonSampiyondanHasar = -100000;
		public long hayatHazir;
		public long sonBuyuHasari;
		public double buyuKalkani;
		public long umutsuzlukSonraki;
		public int manaYuk;
		public long manaYukSonraki, manaYukSon = -1;
		public double gozyasiMana;
		public long yankiHazir;
		/** Işık Kalkanı aşırı iyileşmesinden gelen bonus can ve bitişi. */
		public double isikAsiriCan;
		public long isikAsiriBitis;
		public int sonSlot = -1;
		public long sonYetenek = -100000;
		public long durgunBitis;
		final Map<Integer, long[]> ucVurus = new HashMap<>();
		final Map<Integer, Long> isikBekleme = new HashMap<>();
		final Map<Integer, Long> sisBekleme = new HashMap<>();
		final Map<Integer, Long> sokBekleme = new HashMap<>();
		final Map<String, Long> aktifHazir = new HashMap<>();
		final Map<String, Integer> aktifToplam = new HashMap<>();
	}

	private record Yanma(UUID kaynak, LivingEntity hedef, String ad, double tikHasar, double canavarEk, double canavarSiniri,
			int aralik, long baslangic, long bitis) {}

	private record Bolge(UUID kaynak, ServerLevel level, Vec3 merkez, double yaricap, long baslangic, long bitis, double tikHasar,
			double mrAzaltma) {}

	private record Isik(UUID kaynak, ServerLevel level, Vec3 merkez, long zaman, JsonObject v) {}

	private static final Map<UUID, List<Pasif>> PASIFLER = new HashMap<>();
	private static final Map<UUID, Durum> DURUMLAR = new HashMap<>();
	/** Oyma yükleri: hedef varlık kimliği → {yük, bitiş}. */
	private static final Map<Integer, long[]> OYMA = new HashMap<>();
	private static final List<Yanma> YANMALAR = new ArrayList<>();
	private static final List<Bolge> BOLGELER = new ArrayList<>();
	private static final List<Isik> ISIKLAR = new ArrayList<>();
	/** Kritik zarı (0..1); testler sabitler. */
	public static DoubleSupplier kritikZar = Math::random;
	/** Son normal vuruş kritik miydi? (testler için) */
	public static boolean sonKritik;
	/** Son normal vuruşun kritik çarpanı (kritik değilse 1); kritikte ek hasar vermeyen şampiyonlar (Buz Okçusu) geri alır. */
	public static double sonKritikCarpani = 1;

	private EsyaPasifleri() {}

	private static JsonObject eko() {
		return LolVeri.ekonomi();
	}

	// --- Kurulum ------------------------------------------------------------------------------------------

	/** Eşyalar değişince (satın alma/satış) etkin pasifleri yeniden hesapla. */
	public static void guncelle(ServerPlayer p, List<String> esyalar) {
		Map<String, Pasif> adla = new HashMap<>();
		Map<String, Integer> fiyat = new HashMap<>();
		for (String id : esyalar) {
			JsonObject e = LolVeri.esya(id);
			if (e == null || !e.has("pasifler")) continue;
			int altin = e.get("altin").getAsInt();
			for (JsonElement el : e.getAsJsonArray("pasifler")) {
				JsonObject v = el.getAsJsonObject();
				String ad = v.get("ad").getAsString();
				// Eşsiz: aynı addan en pahalı eşyanınki
				if (adla.containsKey(ad) && fiyat.get(ad) >= altin) continue;
				adla.put(ad, new Pasif(ad, v.get("tip").getAsString(), v, id));
				fiyat.put(ad, altin);
			}
		}
		List<Pasif> eski = PASIFLER.get(p.getUUID());
		boolean kalkanYeni = adla.values().stream().anyMatch(x -> x.tip.equals("buyuKalkani"))
				&& (eski == null || eski.stream().noneMatch(x -> x.tip.equals("buyuKalkani")));
		if (adla.isEmpty()) PASIFLER.remove(p.getUUID());
		else PASIFLER.put(p.getUUID(), new ArrayList<>(adla.values()));
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (kalkanYeni) {
			d.sonBuyuHasari = simdi; // Rünik Kalkan: alındıktan 15 sn sonra dolar
			d.buyuKalkani = 0;
		}
		if (pasif(p, "buyuKalkani") == null) d.buyuKalkani = 0;
		Statlar st = Hasar.statlar(p);
		if (st != null) statGuncelle(p, st, d);
		EsyaPasifleriTank.guncelle(p, st); // Şan, Hiçlik Direnci, Şövalye Andı bağı
		EsyaPasifleriBuyucu.guncelle(p, st); // Zamansız, Denetim, Ruh Emme
		EsyaPasifleriDovuscu.guncelle(p, st); // Dev Kalbi, Katliam, Zorbalık...
		EsyaPasifleriDestek.guncelle(p, st); // Destek son eşyaları + 3. kademe çizmeler
	}

	public static void sifirla() {
		PASIFLER.clear();
		DURUMLAR.clear();
		OYMA.clear();
		YANMALAR.clear();
		BOLGELER.clear();
		ISIKLAR.clear();
		EsyaPasifleriTank.sifirla();
		EsyaPasifleriFiziksel.sifirla();
		EsyaPasifleriBuyucu.sifirla();
		EsyaPasifleriDovuscu.sifirla();
		EsyaPasifleriNisanci.sifirla();
		EsyaPasifleriDestek.sifirla();
	}

	/** Maç sonu/başı: pasiflerden gelen kalıcı bonusları kaldır. */
	public static void statlariTemizle(Statlar st) {
		st.kaliciAyarla("ad", "pence", 0);
		st.kaliciAyarla("ad", "husu", 0);
		st.kaliciAyarla("ap", "husu", 0);
		st.kaliciAyarla("mana", "gozyasi", 0);
		for (String k : new String[] {"ofke", "cabukluk", "cosku", "kislik", "oyma", "dikenler", "nefretSisi", "buyuKilici"}) st.geciciKaldir(k);
		EsyaPasifleriTank.statlariTemizle(st);
		EsyaPasifleriFiziksel.statlariTemizle(st);
		EsyaPasifleriBuyucu.statlariTemizle(st);
		EsyaPasifleriDovuscu.statlariTemizle(st);
		EsyaPasifleriNisanci.statlariTemizle(st);
		EsyaPasifleriDestek.statlariTemizle(st);
	}

	public static List<Pasif> pasifler(LivingEntity e) {
		List<Pasif> l = e instanceof ServerPlayer p ? PASIFLER.get(p.getUUID()) : null;
		return l == null ? List.of() : l;
	}

	/** Bu tipte (ilk) etkin pasif ya da null. */
	public static Pasif pasif(LivingEntity e, String tip) {
		for (Pasif x : pasifler(e)) if (x.tip.equals(tip)) return x;
		return null;
	}

	public static Durum durum(ServerPlayer p) {
		return DURUMLAR.computeIfAbsent(p.getUUID(), u -> new Durum());
	}

	private static Durum durumVarsa(LivingEntity e) {
		return e instanceof ServerPlayer p ? DURUMLAR.get(p.getUUID()) : null;
	}

	/** Şampiyon mu: istatistikli oyuncu ya da antrenman kuklası ({@link com.kuzencraft.sampiyonlar.champion.Kukla} şampiyon sayılır). */
	public static boolean sampiyon(LivingEntity e) {
		return e instanceof ServerPlayer && Hasar.statlar(e) != null || e instanceof com.kuzencraft.sampiyonlar.champion.Kukla;
	}

	private static boolean canavar(LivingEntity e) {
		return e instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari || e instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar;
	}

	static boolean yakin(Statlar st) {
		return st.yakin();
	}

	/** Seviyeye göre: taban + artış × (seviye − başlangıç + 1), başlangıçtan önce taban. */
	private static double seviyeli(double taban, double artis, int baslangic, int seviye) {
		return taban + artis * Math.max(0, seviye - baslangic + 1);
	}

	private static int seviye(LivingEntity e) {
		Statlar st = Hasar.statlar(e);
		return st == null ? 1 : st.seviye;
	}

	private static double savasSure() {
		return eko().get("sampiyonSavasiSure").getAsDouble() * 20;
	}

	public static boolean savasta(Durum d, long simdi) {
		return simdi - d.sonSampiyonSavasi <= savasSure();
	}

	private static void savasGuncelle(Durum d, long simdi) {
		if (!savasta(d, simdi)) d.savasBaslangic = simdi;
		d.sonSampiyonSavasi = simdi;
	}

	// --- Durağanlık (Kum Saati) -------------------------------------------------------------------------

	public static boolean durgunMu(LivingEntity e) {
		Durum d = durumVarsa(e);
		return d != null && e.level().getGameTime() < d.durgunBitis;
	}

	// --- Hasar hattı kancaları ------------------------------------------------------------------------------

	/** Çıkan hasar çarpanı: Izdırap (savaşta saniyede +%2, en fazla %6), Kor Çiçeği (canı %40'ın altındakine büyü/gerçek ×1.2). */
	public static double cikisCarpani(ServerPlayer kaynak, LivingEntity hedef, Hasar.Tur tur) {
		List<Pasif> l = pasifler(kaynak);
		if (l.isEmpty()) return 1;
		double c = 1;
		long simdi = kaynak.level().getGameTime();
		for (Pasif x : l) {
			switch (x.tip) {
				case "izdirap" -> {
					Durum d = durum(kaynak);
					if (savasta(d, simdi)) {
						long yuk = Math.min((long) x.d("enFazla"), (simdi - d.savasBaslangic) / 20);
						c *= 1 + x.d("yuzde") * yuk;
					}
				}
				case "korCicegi" -> {
					if (tur != Hasar.Tur.FIZIKSEL && hedef.getHealth() < hedef.getMaxHealth() * x.d("esik")) c *= x.d("carpan");
				}
				default -> {}
			}
		}
		return c * EsyaPasifleriDestek.cikisCarpani(kaynak, hedef);
	}

	/** Sağlam Kaya (Bekçi Zırhı): gelen normal vuruş hasarı sabit azalır (en fazla %20). */
	public static double gelenVurus(LivingEntity hedef, double son) {
		Pasif x = pasif(hedef, "kayaGibi");
		if (x == null || son <= 0) return son;
		return son - Math.min(x.d("azaltma"), son * x.d("enFazlaOran"));
	}

	/** Rünik Kalkan: büyü hasarını önce büyü kalkanı emer; büyü hasarı yemek kalkanın dolma sayacını sıfırlar. */
	public static double buyuKalkaniEmer(LivingEntity hedef, double son) {
		Durum d = durumVarsa(hedef);
		if (d == null || son <= 0) return son;
		d.sonBuyuHasari = hedef.level().getGameTime();
		if (d.buyuKalkani <= 0) return son;
		double emilen = Math.min(d.buyuKalkani, son);
		d.buyuKalkani -= emilen;
		if (hedef.level() instanceof ServerLevel level) {
			level.sendParticles(new DustParticleOptions(0xB070FF, 0.8F), hedef.getX(), hedef.getY(0.6), hedef.getZ(), 6, 0.4, 0.5, 0.4, 0);
		}
		return son - emilen;
	}

	/** Hayat Çizgisi (Kalkanlı Yay, Pençe Eldiveni): can %30'un altına inecekse önce kalkan. */
	public static void hayatCizgisi(LivingEntity hedef, double son) {
		if (EsyaPasifleriTank.canliKosum(hedef, son)) return; // Canlı Koşum (aynı Hayat Çizgisi grubu)
		Pasif x = pasif(hedef, "hayatCizgisi");
		if (x == null || !(hedef instanceof ServerPlayer p)) return;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (simdi < d.hayatHazir) return;
		if (p.getHealth() + p.getAbsorptionAmount() - son >= p.getMaxHealth() * x.d("esik")) return;
		Statlar st = Hasar.statlar(p);
		if (st == null) return;
		double miktar = x.v.has("maxManaOrani") ? st.maxMana() * x.d("maxManaOrani")
				: x.v.has("bonusCanOrani") ? st.bonusCan() * x.d("bonusCanOrani")
				: yakin(st) ? seviyeli(x.d("kalkanYakin"), x.d("seviyeBasiYakin"), (int) x.d("artisBaslangic"), st.seviye)
				: seviyeli(x.d("kalkanUzak"), x.d("seviyeBasiUzak"), (int) x.d("artisBaslangic"), st.seviye);
		// Pençe Eldiveni'ninki 4.5 sn'de söner, Kalkanlı Yay'ınki 3 sn sabit kalır (wiki V26)
		if (x.d("sonme") > 0) Destek.sonenKalkan(p, (float) miktar, x.tick("sure"), "hayatCizgisi");
		else Destek.kalkan(p, (float) miktar, x.tick("sure"), "hayatCizgisi");
		d.hayatHazir = simdi + x.tick("bekleme");
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
	}

	/** Kan Kalkanı (Kan İçen): canı aşan can çalma kalkana dönüşür (seviyeye göre bir üst sınıra kadar). */
	public static void asiriIyilesme(ServerPlayer p, double asan) {
		Pasif x = pasif(p, "icorKalkani");
		if (x == null || asan <= 0) return;
		double sinir = seviyeli(x.d("taban"), x.d("seviyeBasi"), (int) x.d("artisBaslangic"), seviye(p));
		double ekle = Math.min(asan, sinir - Destek.kalkanKalan(p, "icor"));
		if (ekle > 0.01) Destek.kalkan(p, (float) ekle, 20 * 60 * 60, "icor");
	}

	/** Bir şampiyon hasar verdi (bizim hattımız). */
	public static void hasarVerildi(ServerPlayer kaynak, LivingEntity hedef, float kayip, Hasar.Tur tur, boolean otomatik, boolean proc) {
		EsyaPasifleriTank.hasarVerildi(kaynak, hedef, kayip, tur, otomatik, proc); // Fedakârlık iyileşmesi, Fırtına Akını
		EsyaPasifleriDovuscu.hasarVerildi(kaynak, hedef, kayip, tur, otomatik, proc); // Odak, Ay Yükselişi, Sarsılmaz
		EsyaPasifleriDestek.hasarVerildi(kaynak, hedef, kayip, otomatik, proc); // Zaz'Zak, Hayalperest Mor, Kızıl İonia
		if (kayip > 0) com.kuzencraft.sampiyonlar.mac.DestekGorevi.hasarVerildi(kaynak, hedef, otomatik, proc); // Destek görevi dürtme altını
		Karisimlar.hasarVerildi(kaynak, hedef, kayip, tur, proc); // Büyücülük / Hiddet Karışımı
		if (kayip <= 0 || Hasar.statlar(kaynak) == null) return;
		Durum d = durum(kaynak);
		long simdi = kaynak.level().getGameTime();
		if (!proc) d.sonHasarOlayi = simdi; // Yakma'yı kendi hasarı açık tutmasın
		boolean samp = sampiyon(hedef);
		if (samp) {
			savasGuncelle(d, simdi);
			d.sonSampiyonaHasar = simdi;
		}
		List<Pasif> l = pasifler(kaynak);
		if (l.isEmpty()) return;
		Statlar st = Hasar.statlar(kaynak);
		EsyaPasifleriFiziksel.hasarVerildi(kaynak, hedef, tur, samp, st, simdi); // Ağır Yara, Kara Ağız
		EsyaPasifleriBuyucu.hasarVerildi(kaynak, hedef, kayip, tur, otomatik, proc, samp, st, simdi); // büyü Ağır Yara, Kötü Alev, Kırağı, Uzak Atış...
		EsyaPasifleriNisanci.hasarVerildi(kaynak, hedef, tur, otomatik, proc, samp, st, simdi); // Haraççı, Burç Yıkan, Yılan Dişi...
		for (Pasif x : l) {
			switch (x.tip) {
				case "zirhKirma" -> {
					if (tur != Hasar.Tur.FIZIKSEL || !samp) break;
					long[] o = OYMA.computeIfAbsent(hedef.getId(), k -> new long[2]);
					if (simdi > o[1]) o[0] = 0;
					o[0] = Math.min((long) x.d("enFazla"), o[0] + 1);
					o[1] = simdi + x.tick("sure");
					// Kukla şampiyon sayılır ama statları yok (Ar-Ge 9 Ç4): yük tutulur, zırh azaltması yalnız statlı hedefe
					Statlar hs = Hasar.statlar(hedef);
					if (hs != null) hs.geciciEkle("zirhAzaltma", "oyma", o[0] * x.d("yuzde"), x.tick("sure"), simdi);
				}
				case "hizlanma" -> {
					if ("fiziksel".equals(x.v.get("tetik").getAsString()) && tur == Hasar.Tur.FIZIKSEL) {
						st.geciciEkle("hareketDuz", "cosku", yakin(st) ? x.d("yakin") : x.d("uzak"), x.tick("sure"), simdi);
					}
				}
				default -> {}
			}
		}
		if (!otomatik && !proc && hedef != kaynak && KitleKontrol.dusmanMi(kaynak, hedef)) yetenekIsabeti(kaynak, hedef, kayip, d, l, st, simdi);
	}

	/** Yetenek hasarı bir düşmana işledi: Yankı, Azap, Nefret Sisi, Mana Akışı. */
	private static void yetenekIsabeti(ServerPlayer p, LivingEntity hedef, float kayip, Durum d, List<Pasif> l, Statlar st, long simdi) {
		for (Pasif x : l) {
			switch (x.tip) {
				case "yanki" -> {
					if (simdi < d.yankiHazir) break;
					d.yankiHazir = simdi + x.tick("bekleme");
					yanki(p, hedef, x, st);
				}
				case "azap" -> {
					if (hedef instanceof Yapi) break;
					double tik = x.d("sabit") + x.d("maxCanOrani") * Hasar.lolCan(hedef, hedef.getMaxHealth());
					YANMALAR.removeIf(y -> y.hedef == hedef && y.kaynak.equals(p.getUUID()) && y.ad.equals(x.ad));
					YANMALAR.add(new Yanma(p.getUUID(), hedef, x.ad, tik, x.d("canavarEk"), x.d("canavarSiniri"), x.tick("aralik"), simdi,
							simdi + x.tick("sure")));
				}
				case "nefretSisi" -> {
					if (d.sonSlot != 3 || simdi - d.sonYetenek > x.tick("ultiPenceresi") || !sampiyon(hedef)) break;
					Long hazir = d.sisBekleme.get(hedef.getId());
					if (hazir != null && simdi < hazir) break;
					d.sisBekleme.put(hedef.getId(), simdi + x.tick("hedefBekleme"));
					// LoL: yarıçap = 250 + 2^(hasar/100), en fazla 550
					double yaricap = Math.min(550, 250 + Math.pow(2, kayip / 100.0));
					BOLGELER.add(new Bolge(p.getUUID(), p.level(), hedef.position(), LolVeri.blok(yaricap), simdi, simdi + x.tick("sure"),
							(x.d("sabit") + x.d("apOrani") * st.ap()) / 4, x.d("buyuDirenciAzaltma")));
				}
				case "manaYuku" -> {
					manaYukuHarca(p, d, x, hedef, simdi);
				}
				case "sok" -> {
					if (!sampiyon(hedef)) break;
					Long hazir = d.sokBekleme.get(hedef.getId());
					if (hazir != null && simdi < hazir) break;
					d.sokBekleme.put(hedef.getId(), simdi + x.tick("hedefBekleme"));
					double oran = yakin(st) ? x.d("yetenekManaYakin") : x.d("yetenekManaUzak");
					Hasar.procHasar(p, hedef, oran * st.maxMana(), Hasar.Tur.FIZIKSEL);
				}
				default -> {}
			}
		}
	}

	/**
	 * Mana Akışı dolunca dönüşen eşyalar (Mana Kılıcı → Uyanmış Mana Kılıcı, Melek Asası → Uyanmış Melek Asası): pasifin
	 * {@code donusum} alanı. Dolu Gözyaşı'yla alınan eşya da hemen dönüşür (LoL).
	 */
	private static void donusumBak(ServerPlayer p, Durum d, List<Pasif> l) {
		for (Pasif x : l) {
			if (!"manaYuku".equals(x.tip) || !x.v.has("donusum") || d.gozyasiMana < x.d("enFazla")) continue;
			if (com.kuzencraft.sampiyonlar.mac.Dukkan.donustur(p, x.esya, x.v.get("donusum").getAsString())) return;
		}
	}

	static void manaYukuHarca(ServerPlayer p, Durum d, Pasif x, LivingEntity hedef, long simdi) {
		if (d.manaYuk <= 0 || d.manaYukSon == simdi || d.gozyasiMana >= x.d("enFazla")) return;
		d.manaYuk--;
		d.manaYukSon = simdi; // bir atışta bir kez
		d.gozyasiMana = Math.min(x.d("enFazla"), d.gozyasiMana + x.d("mana") * (sampiyon(hedef) ? x.d("sampiyonCarpani") : 1));
		Statlar st = Hasar.statlar(p);
		if (st != null) statGuncelle(p, st, d);
	}

	/** Yankı: hedefe ve çevresindeki düşmanlara büyü hasarı; artan yankılar ana hedefe %20'şer. */
	private static void yanki(ServerPlayer p, LivingEntity hedef, Pasif x, Statlar st) {
		double hasar = x.d("sabit") + x.d("apOrani") * st.ap();
		int yuk = (int) x.d("yuk");
		List<LivingEntity> digerleri = new ArrayList<>(KitleKontrol.alandakiDusmanlar(p, hedef.position(), LolVeri.blok(x.d("yaricap")), 3));
		digerleri.remove(hedef);
		digerleri.sort(Comparator.comparingDouble(e -> e.distanceToSqr(hedef)));
		List<LivingEntity> vurulan = new ArrayList<>(digerleri.subList(0, Math.min(yuk - 1, digerleri.size())));
		int kalan = yuk - 1 - vurulan.size();
		Hasar.procHasar(p, hedef, hasar, Hasar.Tur.BUYU);
		ServerLevel level = p.level();
		// Artan her yük ana hedefe %20 daha vurur, 0,25 sn arayla (wiki Luden's Echo)
		int aralik = Math.max(1, x.tick("kalanAralik"));
		for (int i = 1; i <= kalan; i++) {
			Zamanlayici.sonra(level, (long) i * aralik, () -> {
				if (hedef.isAlive() && p.isAlive()) Hasar.procHasar(p, hedef, hasar * x.d("kalanOrani"), Hasar.Tur.BUYU);
			});
		}
		// Yan hedeflere küre: ana hedeften çıkar, 0,528 sn'de varır (mermi: yolunu rüzgar duvarı keserse vurmaz)
		int varis = Math.max(1, x.tick("gecikme"));
		Vec3 bas = hedef.getBoundingBox().getCenter();
		for (LivingEntity e : vurulan) {
			double mesafe = bas.distanceTo(e.getBoundingBox().getCenter());
			com.kuzencraft.sampiyonlar.champion.GorselEfekt.mermi(level, com.kuzencraft.sampiyonlar.champion.GorselEfekt.STIL_OTOMATIK, bas,
					e.getBoundingBox().getCenter().subtract(bas), Math.max(0.05, mesafe / varis), mesafe + 4, 0.4, e); // +4: takip payı (MC)
			Zamanlayici.sonra(level, varis, () -> {
				if (!e.isAlive() || !p.isAlive()) return;
				if (com.kuzencraft.sampiyonlar.champion.Mermi.engellendi(level, bas, e.getBoundingBox().getCenter(), p)) return;
				Hasar.procHasar(p, e, hasar, Hasar.Tur.BUYU);
			});
		}
		level.sendParticles(ParticleTypes.SONIC_BOOM, hedef.getX(), hedef.getY(0.6), hedef.getZ(), 1, 0, 0, 0, 0);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.4F);
	}

	/** Bir şampiyon oyuncu hasar aldı (bizim hattımızdan; kaynak şampiyon ya da birim). */
	public static void hasarAlindi(ServerPlayer hedef, LivingEntity saldiran, float kayip, Hasar.Tur tur, boolean otomatik) {
		if (kayip <= 0 || Hasar.statlar(hedef) == null) return;
		Durum d = durum(hedef);
		long simdi = hedef.level().getGameTime();
		d.sonHasarOlayi = simdi;
		if (saldiran != null && sampiyon(saldiran) && saldiran != hedef) {
			savasGuncelle(d, simdi);
			d.sonSampiyondanHasar = simdi;
		}
		EsyaPasifleriFiziksel.hasarAlindi(hedef, saldiran != null && sampiyon(saldiran) && saldiran != hedef, simdi); // Bozma, Kara Ağız
		EsyaPasifleriDovuscu.hasarAlindi(hedef, saldiran, kayip, tur); // Yaşam Zırhı, Sarsılmaz
		Pasif x = pasif(hedef, "dikenler");
		if (x != null && otomatik && saldiran != null && saldiran != hedef && saldiran.isAlive() && !(saldiran instanceof Yapi)) {
			Statlar st = Hasar.statlar(hedef);
			Hasar.procHasar(hedef, saldiran, x.d("sabit") + x.d("bonusZirhOrani") * st.bonusZirh(), Hasar.Tur.BUYU);
			Statlar ss = Hasar.statlar(saldiran);
			if (ss != null) ss.geciciEkle("iyilesmeAzaltma", "dikenler", eko().get("agirYara").getAsDouble(), x.tick("agirYaraSure"), simdi);
		}
	}

	// --- Normal vuruş -------------------------------------------------------------------------------------

	/**
	 * Normal vuruşun çarpanı: kritik (şans eşyalardan, hasar %175 + Yıldız Kılıcı), Işık Kalkanı Vuruşu (zorunlu kritik +
	 * iyileşme), hedefin kritik azaltması (Kehanet Kalkanı).
	 */
	public static double saldiriCarpani(ServerPlayer p, Statlar st, LivingEntity hedef) {
		boolean kritik = st.kritik() > 0 && kritikZar.getAsDouble() < st.kritik();
		kritik |= EsyaPasifleriNisanci.zorunluKritik(p, hedef, kritik); // İblis Okları: Açılış Yaylımı
		var sd = com.kuzencraft.sampiyonlar.champion.AbilityManager.durum(p);
		if (!kritik && sd != null && sd.sampiyon != null && sd.sampiyon.zorunluKritik(p, sd, hedef)) kritik = true; // Parti 17: Dört Kurşun'un 4. kurşunu
		long simdi = p.level().getGameTime();
		Pasif isik = pasif(p, "isikVurusu");
		boolean isikVurdu = false;
		if (isik != null && sampiyon(hedef)) {
			Durum d = durum(p);
			Long hazir = d.isikBekleme.get(hedef.getId());
			if (hazir == null || simdi >= hazir) {
				d.isikBekleme.put(hedef.getId(), simdi + isik.tick("hedefBekleme"));
				kritik = true;
				isikVurdu = true;
				double eksik = p.getMaxHealth() - p.getHealth();
				double iy = (yakin(st) ? isik.d("iyilesmeYakin") : isik.d("iyilesmeUzak")) * st.temelAd()
						+ isik.d("eksikCanOrani") * eksik;
				p.heal((float) iy);
				// Canı aşan iyileşme 8 sn bonus can olur; her taşma süreyi yeniler (wiki Sundered Sky)
				if (iy > eksik && isik.d("asiriCanSure") > 0) {
					long bitis = d.isikAsiriBitis;
					d.isikAsiriCan = (simdi < bitis ? d.isikAsiriCan : 0) + (iy - eksik);
					d.isikAsiriBitis = simdi + isik.tick("asiriCanSure");
					com.kuzencraft.sampiyonlar.champion.Destek.azamiCanEkle(p, d.isikAsiriCan, isik.tick("asiriCanSure"), "isik_asiri");
				}
				p.level().sendParticles(ParticleTypes.END_ROD, hedef.getX(), hedef.getY(0.6), hedef.getZ(), 10, 0.3, 0.4, 0.3, 0.05);
			}
		}
		sonKritik = kritik;
		sonKritikCarpani = 1;
		if (!kritik) return 1;
		// Işık Kalkanı Vuruşu (wiki Sundered Sky V26.01): %160 kritik, kritik hasarı bonuslarının %80'i eklenir
		double c = isikVurdu ? (1 + isik.d("kritikBonus") + isik.d("kritikHasarOrani") * st.bonus("kritikHasari")) * st.kritikHasarCarpani()
				: (eko().get("kritikHasarTaban").getAsDouble() + st.bonus("kritikHasari")) * st.kritikHasarCarpani();
		Pasif azalt = pasif(hedef, "kritikAzaltma");
		if (azalt != null) c *= 1 - azalt.d("oran");
		p.level().sendParticles(ParticleTypes.CRIT, hedef.getX(), hedef.getY(0.7), hedef.getZ(), 12, 0.3, 0.3, 0.3, 0.2);
		c = EsyaPasifleriNisanci.kritikCarpani(p, c); // Açılış Yaylımı: zorla kritik %80
		sonKritikCarpani = c;
		return c;
	}

	/**
	 * Normal vuruş isabet etkileri (vuruştan hemen sonra). Yetenekler de çağırabilir (Kaşif'in Gizemli Atışı LoL'de isabet
	 * etkilerini uygular). @param vurus true: gerçek normal vuruş (Kaynayan Vuruş yükü sayılır)
	 */
	public static void isabetEtkileri(ServerPlayer p, LivingEntity hedef, boolean vurus) {
		isabetEtkileri(p, hedef, vurus, true);
	}

	/** @param buyuKiliciTetikler false: Büyü Kılıcı (Spellblade) harcanmaz (normal vuruş olmayan isabet; ör. Alfa Saldırısı) */
	public static void isabetEtkileri(ServerPlayer p, LivingEntity hedef, boolean vurus, boolean buyuKiliciTetikler) {
		Runler.isabet(p, hedef, vurus); // rünler (Seri Saldırı, Ölümcül Tempo, Kavrayış, Yıkım...)
		EsyaPasifleriBuyucu.isabet(p, hedef, vurus); // Kadim Isırık, Kutsama (eşyasız dost da taşır)
		EsyaPasifleriDovuscu.isabet(p, hedef, vurus); // Kaptan (yapılara da), Dev Yutumu
		EsyaPasifleriDestek.isabet(p, hedef, vurus, buyuKiliciTetikler); // Kan Şarkısı Büyü Kılıcı + Zayıflık
		Statlar st = Hasar.statlar(p);
		List<Pasif> l = pasifler(p);
		if (st == null || l.isEmpty() || hedef instanceof Yapi || !hedef.isAlive()) return;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		boolean hayalet = false;
		for (Pasif x : l) {
			if (!x.tip.equals("ofke") || !vurus) continue;
			d.ofkeYuk = simdi <= d.ofkeBitis ? Math.min((int) x.d("enFazla"), d.ofkeYuk + 1) : 1;
			d.ofkeBitis = simdi + x.tick("sure");
			st.geciciEkle("saldiriHizi", "ofke", d.ofkeYuk * x.d("saldiriHizi"), x.tick("sure"), simdi);
			if (d.ofkeYuk >= x.d("enFazla") && ++d.hayaletSayac >= x.d("hayaletVurus")) {
				d.hayaletSayac = 0;
				hayalet = true;
			}
		}
		Hasar.proc(() -> {
			for (Pasif x : l) {
				switch (x.tip) {
					case "isabetHasari" -> isabetHasari(p, st, hedef, x);
					case "buyuKilici" -> {
						if (!buyuKiliciTetikler || simdi > d.buyuKiliciBitis) break;
						d.buyuKiliciBitis = -1;
						d.buyuKiliciHazir = simdi + x.tick("bekleme");
						st.geciciKaldir("buyuKilici"); // Ruh Kılıcı: saldırı hızı güçlü vuruşla biter
						double h = x.d("temelAdOrani") * st.temelAd() + x.d("apOrani") * st.ap();
						Hasar.procHasar(p, hedef, h, Hasar.Tur.valueOf(x.v.get("hasarTuru").getAsString()));
						EsyaPasifleriTank.buyuKiliciEk(p, st, hedef, x); // Alacakaranlık: iyileşme + isabet etkileri tekrar
						EsyaPasifleriDovuscu.buyuKiliciEk(p, st, hedef, x); // Buz Eldiveni: buz alanı
						EsyaPasifleriNisanci.buyuKiliciEk(p, st, hedef, x, h); // Öz Biçen: kritik ek hasarı, mana
						p.level().sendParticles(ParticleTypes.ENCHANTED_HIT, hedef.getX(), hedef.getY(0.6), hedef.getZ(), 15, 0.3, 0.4, 0.3, 0.2);
					}
					case "ucVurus" -> {
						if (!sampiyon(hedef)) break;
						long[] u = d.ucVurus.computeIfAbsent(hedef.getId(), k -> new long[2]);
						if (simdi > u[1]) u[0] = 0;
						u[0]++;
						u[1] = simdi + x.tick("yukSure");
						if (u[0] >= x.d("vurus")) {
							u[0] = 0;
							KitleKontrol.yavaslat(hedef, x.tick("sure"), x.d("yavaslatma"));
						}
					}
					case "hizlanma" -> {
						if ("isabet".equals(x.v.get("tetik").getAsString())) {
							st.geciciEkle("hareketDuz", "cabukluk", yakin(st) ? x.d("yakin") : x.d("uzak"), x.tick("sure"), simdi);
						}
					}
					case "manaYuku" -> {
						if (x.v.get("isabette").getAsBoolean()) manaYukuHarca(p, d, x, hedef, simdi);
					}
					case "sok" -> {
						if (sampiyon(hedef)) Hasar.procHasar(p, hedef, x.d("vurusManaOrani") * st.maxMana(), Hasar.Tur.FIZIKSEL);
					}
					default -> {
						EsyaPasifleriTank.isabet(p, st, hedef, x, vurus); // Gemi Batıran
						EsyaPasifleriDovuscu.yarma(p, st, hedef, x); // Obur Balta'nın can çalan Yarması
					}
				}
			}
			EsyaPasifleriFiziksel.isabet(p, st, hedef, l, vurus, simdi); // Yarma (Hilal / Titan Baltası)
			EsyaPasifleriNisanci.isabet(p, st, hedef, l, vurus, simdi); // Enerji, Batır, Rüzgâr Öfkesi, Karşıtlık...
		});
		if (hayalet && hedef.isAlive()) {
			// Hayalet Vuruş: isabet hasarları ikinci kez (Kavisli Yay'ın isabet hasarı dahil)
			Hasar.proc(() -> {
				if (st.bonus("isabet") > 0) Hasar.procHasar(p, hedef, st.bonus("isabet"), Hasar.Tur.FIZIKSEL);
				for (Pasif x : l) if (x.tip.equals("isabetHasari")) isabetHasari(p, st, hedef, x);
			});
			p.level().sendParticles(ParticleTypes.WITCH, hedef.getX(), hedef.getY(0.6), hedef.getZ(), 10, 0.3, 0.4, 0.3, 0.05);
		}
	}

	private static void isabetHasari(ServerPlayer p, Statlar st, LivingEntity hedef, Pasif x) {
		if (x.v.has("sadeceMinyon") && x.v.get("sadeceMinyon").getAsBoolean() && !(hedef instanceof com.kuzencraft.sampiyonlar.mac.Minyon)) return;
		if (!hedef.isAlive()) return;
		double h = x.d("sabit");
		double oran = yakin(st) ? x.d("anlikCanYakin") : x.d("anlikCanUzak");
		if (oran > 0) {
			double ek = oran * Hasar.lolCan(hedef, hedef.getHealth());
			if (hedef instanceof LolBirimi && x.v.has("birimSiniri")) ek = Math.min(ek, x.d("birimSiniri"));
			h += ek;
		}
		if (h > 0) Hasar.procHasar(p, hedef, h, Hasar.Tur.valueOf(x.v.get("hasarTuru").getAsString()));
	}

	/** Bir yetenek başarıyla kullanıldı (AbilityManager). */
	public static void yetenekKullanildi(ServerPlayer p, int slot) {
		EsyaPasifleriTank.yetenekKullanildi(p, slot); // Kırağı Sancağı
		EsyaPasifleriBuyucu.yetenekKullanildi(p, slot); // Ebedilik
		EsyaPasifleriDovuscu.yetenekKullanildi(p, slot); // Aşırı Yük
		EsyaPasifleriNisanci.yetenekKullanildi(p, slot); // İblis Okları
		EsyaPasifleriDestek.yetenekKullanildi(p); // Kan Şarkısı
		com.kuzencraft.sampiyonlar.mac.DestekGorevi.yetenekKullanildi(p); // dürtme: yetenek başına bir yük
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		d.sonSlot = slot;
		d.sonYetenek = simdi;
		Pasif x = pasif(p, "buyuKilici");
		if (x != null && simdi >= d.buyuKiliciHazir) {
			d.buyuKiliciBitis = simdi + x.tick("sure");
			// Ruh Kılıcı (wiki Lich Bane V26.10): güçlü vuruş beklerken +%50 bonus saldırı hızı
			Statlar st = Hasar.statlar(p);
			if (st != null && x.d("saldiriHizi") > 0) st.geciciEkle("saldiriHizi", "buyuKilici", x.d("saldiriHizi"), x.tick("sure"), simdi);
		}
	}

	// --- Tick -----------------------------------------------------------------------------------------------

	public static void tick(MinecraftServer server) {
		// Korumasız END_SERVER_TICK: buradan çıkan istisna sunucuyu durdurur (Ar-Ge 9 Ç3). Bir oyuncunun hatası ötekileri,
		// bir süreli kayıt döngüsünün hatası ötekileri durdurmaz.
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			HataKalkani.calistir("eşya pasifleri tick (" + p.getScoreboardName() + ")", () -> oyuncuDongusu(p));
		}
		korumali("eşya: yanmalar", () -> yanmaTick(server), YANMALAR);
		korumali("eşya: bölgeler", () -> bolgeTick(server), BOLGELER);
		korumali("eşya: ışıklar", () -> isikTick(server), ISIKLAR);
		EsyaPasifleriTank.tick(server); // tank/destek/büyücü eşyaları (kendi hata kalkanıyla)
		HataKalkani.calistir("eşya: fiziksel", () -> EsyaPasifleriFiziksel.tick(server));
		HataKalkani.calistir("eşya: büyücü", () -> EsyaPasifleriBuyucu.tick(server));
		HataKalkani.calistir("eşya: dövüşçü", () -> EsyaPasifleriDovuscu.tick(server));
		HataKalkani.calistir("eşya: nişancı", () -> EsyaPasifleriNisanci.tick(server));
		HataKalkani.calistir("eşya: destek", () -> EsyaPasifleriDestek.tick(server));
	}

	/** Süreli kayıt döngüsü: hata verirse loglanır ve liste boşaltılır (bozuk kayıt her tick yeniden patlamasın). */
	private static void korumali(String yer, Runnable is, java.util.Collection<?> kayitlar) {
		if (!HataKalkani.calistir(yer, is)) kayitlar.clear();
	}

	private static void oyuncuDongusu(ServerPlayer p) {
		List<Pasif> l = PASIFLER.get(p.getUUID());
		Statlar st = Hasar.statlar(p);
		if (l == null || st == null) return;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (simdi < d.durgunBitis && simdi % 3 == 0) {
			p.level().sendParticles(new DustParticleOptions(0xFFD060, 1.2F), p.getX(), p.getY(1.0), p.getZ(), 6, 0.35, 0.9, 0.35, 0);
		}
		if (!p.isAlive() || p.isSpectator()) return;
		for (Pasif x : l) pasifTick(p, st, d, x, simdi);
		donusumBak(p, d, l);
		if (simdi % 10 == 0) statGuncelle(p, st, d);
	}

	/**
	 * Oyuncunun şampiyonu değişti / bırakıldı ({@code AbilityManager}): ondan kaynaklanan süreli kayıtlar (yanma, Nefret
	 * Sisi bölgesi, Kurtuluş ışığı) silinir. Eşyalar ve pasif durumu (beklemeler, yükler) kalır: onlar eşyaya bağlı.
	 */
	public static void oyuncuTemizle(UUID oyuncu) {
		YANMALAR.removeIf(y -> y.kaynak.equals(oyuncu));
		BOLGELER.removeIf(b -> b.kaynak.equals(oyuncu));
		ISIKLAR.removeIf(i -> i.kaynak.equals(oyuncu));
		EsyaPasifleriTank.oyuncuTemizle(oyuncu);
		EsyaPasifleriFiziksel.oyuncuTemizle(oyuncu);
		EsyaPasifleriBuyucu.oyuncuTemizle(oyuncu);
		EsyaPasifleriDovuscu.oyuncuTemizle(oyuncu);
		EsyaPasifleriNisanci.oyuncuTemizle(oyuncu);
		EsyaPasifleriDestek.oyuncuTemizle(oyuncu);
	}


	private static void pasifTick(ServerPlayer p, Statlar st, Durum d, Pasif x, long simdi) {
		ServerLevel level = p.level();
		switch (x.tip) {
			case "manaYuku" -> {
				if (d.manaYuk >= x.d("enFazlaYuk")) d.manaYukSonraki = simdi + x.tick("aralik");
				else if (d.manaYukSonraki == 0) d.manaYukSonraki = simdi + x.tick("aralik");
				else if (simdi >= d.manaYukSonraki) {
					d.manaYuk++;
					d.manaYukSonraki = simdi + x.tick("aralik");
				}
			}
			case "yakma" -> {
				if (simdi - d.sonHasarOlayi > x.tick("sure") || simdi % 20 != 0) break;
				double h = x.d("sabit") + x.d("bonusCanOrani") * st.bonusCan();
				double r = LolVeri.blok(x.d("yaricap"));
				List<LivingEntity> hedefler = KitleKontrol.alandakiDusmanlar(p, p.position(), r, 3);
				Hasar.proc(() -> {
					for (LivingEntity e : hedefler) {
						if (e instanceof Yapi) continue;
						boolean minyon = e instanceof com.kuzencraft.sampiyonlar.mac.Minyon;
						double c = minyon ? x.d("minyonCarpani") : canavar(e) ? x.d("canavarCarpani") : 1;
						float kayip = Hasar.procHasar(p, e, h * c, Hasar.Tur.BUYU);
						// İnfaz (wiki Sunfire Aegis / Bami's Cinder): bir tık daha ölecek minyon hemen ölür
						if (minyon && x.v.has("infaz") && x.v.get("infaz").getAsBoolean() && e.isAlive() && kayip > 0 && e.getHealth() <= kayip) {
							Hasar.procHasar(p, e, e.getHealth() * 4 + 10, Hasar.Tur.GERCEK);
						}
					}
				});
				for (int i = 0; i < 16; i++) {
					double a = i * Math.PI / 8;
					level.sendParticles(ParticleTypes.FLAME, p.getX() + Math.cos(a) * r, p.getY() + 0.2, p.getZ() + Math.sin(a) * r, 1, 0, 0.05, 0, 0);
				}
			}
			case "kislik" -> {
				if (simdi % 10 != 0) break;
				for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, p.position(), LolVeri.blok(x.d("yaricap")), 4)) {
					Statlar es = Hasar.statlar(e);
					if (es != null && e instanceof ServerPlayer) es.geciciEkle("saldiriHiziAzaltma", "kislik", x.d("saldiriHiziAzaltma"), 15, simdi);
				}
			}
			case "umutsuzluk" -> {
				if (!savasta(d, simdi)) break;
				if (d.umutsuzlukSonraki < d.savasBaslangic) d.umutsuzlukSonraki = d.savasBaslangic + x.tick("aralik");
				if (simdi < d.umutsuzlukSonraki) break;
				d.umutsuzlukSonraki = simdi + x.tick("aralik");
				double h = st.bonusCan() * x.d("bonusCanOrani");
				double[] toplam = {0};
				List<LivingEntity> hedefler = KitleKontrol.alandakiDusmanlar(p, p.position(), LolVeri.blok(x.d("yaricap")), 4);
				Hasar.proc(() -> {
					for (LivingEntity e : hedefler) if (sampiyon(e)) toplam[0] += Hasar.procHasar(p, e, h, Hasar.Tur.BUYU);
				});
				if (toplam[0] > 0) {
					p.heal((float) (toplam[0] * x.d("iyilesmeOrani")));
					level.sendParticles(ParticleTypes.SCULK_SOUL, p.getX(), p.getY(0.6), p.getZ(), 8, 0.5, 0.5, 0.5, 0.02);
				}
			}
			case "buyuKalkani" -> {
				if (simdi - d.sonBuyuHasari >= x.tick("bekleme")) d.buyuKalkani = p.getMaxHealth() * x.d("maxCanOrani");
			}
			case "tukenmez" -> {
				if (simdi % 20 != 0) break;
				double m = simdi - d.sonSampiyonaHasar <= x.tick("savasSure") ? x.d("savasMana") : x.d("mana");
				if (st.veri.kaynak == LolVeri.Kaynak.MANA) st.mana = Math.min(st.maxMana(), st.mana + m);
				else p.heal((float) (m * x.d("iyilesmeOrani")));
			}
			case "dayaniklilik" -> {
				if (simdi % 20 != 0 || simdi - d.sonSampiyondanHasar > x.tick("sure")) break;
				double eksik = Math.min(x.d("enFazlaEksik"), (1 - p.getHealth() / p.getMaxHealth()) * 100);
				p.heal((float) (eksik * (yakin(st) ? x.d("yakin") : x.d("uzak"))));
			}
			default -> {}
		}
	}

	/** Statlara bağlı pasifler: Yakalayan Pençeler (temel SG'nin %50'si), Huşu (manadan SG/YG), Mana Akışı'nın birikmiş manası. */
	private static void statGuncelle(ServerPlayer p, Statlar st, Durum d) {
		Pasif pence = pasif(p, "temelAdBonusu");
		st.kaliciAyarla("ad", "pence", pence == null ? 0 : pence.d("oran") * st.temelAd());
		st.kaliciAyarla("mana", "gozyasi", pasif(p, "manaYuku") == null ? 0 : d.gozyasiMana);
		Pasif husu = pasif(p, "husu");
		st.kaliciAyarla("ad", "husu", husu == null ? 0 : husu.d("adManaOrani") * st.maxMana());
		st.kaliciAyarla("ap", "husu", husu == null ? 0 : husu.d("apBonusManaOrani") * st.bonus("mana"));
		EsyaPasifleriFiziksel.statGuncelle(p, st); // Kıtlık
		EsyaPasifleriBuyucu.statGuncelle(p, st); // Boşluk Aşısı, Zamansız, İlk Işık, Ahenk
		EsyaPasifleriNisanci.statGuncelle(p, st); // Pratik
		EsyaPasifleriDestek.statGuncelle(p, st); // Tezyürüyüş Çizmeleri, Ebedi Yol
	}

	private static void yanmaTick(MinecraftServer server) {
		if (YANMALAR.isEmpty()) return;
		List<Runnable> isler = new ArrayList<>();
		for (Iterator<Yanma> it = YANMALAR.iterator(); it.hasNext();) {
			Yanma y = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(y.kaynak);
			long simdi = y.hedef.level().getGameTime();
			if (p == null || !com.kuzencraft.sampiyonlar.mac.Mac.canliMi(y.hedef) || simdi > y.bitis) {
				it.remove();
				continue;
			}
			// İlk tik bir aralık sonra; süre boyunca tam sure/aralik tik (Azap: 3 sn'de 6)
			if (simdi <= y.baslangic || (simdi - y.baslangic) % y.aralik != 0) continue;
			double h = y.tikHasar;
			if (canavar(y.hedef)) {
				h += y.canavarEk;
				if (y.canavarSiniri > 0) h = Math.min(h, y.canavarSiniri);
			}
			double hh = h;
			isler.add(() -> Hasar.procHasar(p, y.hedef, hh, Hasar.Tur.BUYU));
			if (y.hedef.level() instanceof ServerLevel level) {
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, y.hedef.getX(), y.hedef.getY(0.5), y.hedef.getZ(), 2, 0.25, 0.4, 0.25, 0.01);
			}
		}
		isler.forEach(Runnable::run);
	}

	private static void bolgeTick(MinecraftServer server) {
		if (BOLGELER.isEmpty()) return;
		List<Runnable> isler = new ArrayList<>();
		for (Iterator<Bolge> it = BOLGELER.iterator(); it.hasNext();) {
			Bolge b = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(b.kaynak);
			long simdi = b.level.getGameTime();
			if (p == null || simdi > b.bitis) {
				it.remove();
				continue;
			}
			for (int i = 0; i < 6; i++) {
				double a = (simdi * 0.2 + i) * Math.PI / 3;
				b.level.sendParticles(new DustParticleOptions(0x8020A0, 1.0F), b.merkez.x + Math.cos(a) * b.yaricap, b.merkez.y + 0.15,
						b.merkez.z + Math.sin(a) * b.yaricap, 1, 0, 0, 0, 0);
			}
			if (simdi <= b.baslangic || (simdi - b.baslangic) % 5 != 0) continue; // 0.25 sn'de bir
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, b.merkez, b.yaricap, 3)) {
				Statlar es = Hasar.statlar(e);
				if (es != null) es.geciciEkle("buyuDirenci", "nefretSisi", -b.mrAzaltma, 10, simdi);
				isler.add(() -> Hasar.procHasar(p, e, b.tikHasar, Hasar.Tur.BUYU));
			}
		}
		isler.forEach(Runnable::run);
	}

	private static void isikTick(MinecraftServer server) {
		if (ISIKLAR.isEmpty()) return;
		List<Isik> vakti = new ArrayList<>();
		for (Iterator<Isik> it = ISIKLAR.iterator(); it.hasNext();) {
			Isik i = it.next();
			long simdi = i.level.getGameTime();
			double r = LolVeri.blok(i.v.get("yaricap").getAsDouble());
			if (simdi % 4 == 0) {
				for (int k = 0; k < 12; k++) {
					double a = k * Math.PI / 6;
					i.level.sendParticles(ParticleTypes.END_ROD, i.merkez.x + Math.cos(a) * r, i.merkez.y + 0.2, i.merkez.z + Math.sin(a) * r, 1, 0, 0.1, 0, 0);
				}
			}
			if (simdi >= i.zaman) {
				vakti.add(i);
				it.remove();
			}
		}
		for (Isik i : vakti) {
			ServerPlayer p = server.getPlayerList().getPlayer(i.kaynak);
			if (p == null) continue;
			Statlar st = Hasar.statlar(p);
			double guc = 1 + (st == null ? 0 : st.bonus("iyilestirmeGucu"));
			double r = LolVeri.blok(i.v.get("yaricap").getAsDouble());
			for (LivingEntity e : KitleKontrol.alandakiDostlar(p, i.merkez, r, 4)) {
				double iy = LolVeri.seviyeArasi(i.v.get("iyilesmeSv1").getAsDouble(), i.v.get("iyilesmeSv18").getAsDouble(), seviye(e));
				Destek.iyilestir(e, (float) (iy * guc));
			}
			Hasar.proc(() -> {
				for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, i.merkez, r, 4)) {
					if (sampiyon(e)) Hasar.procHasar(p, e, e.getMaxHealth() * i.v.get("maxCanOrani").getAsDouble(), Hasar.Tur.GERCEK);
				}
			});
			for (int k = 0; k < 30; k++) {
				i.level.sendParticles(ParticleTypes.END_ROD, i.merkez.x, i.merkez.y + k * 0.4, i.merkez.z, 2, 0.3, 0.1, 0.3, 0.01);
			}
			i.level.playSound(null, i.merkez.x, i.merkez.y, i.merkez.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.4F);
		}
	}

	// --- Etkin eşyalar -------------------------------------------------------------------------------------

	/** Eşya tuşu (5-0): eşyanın etkin özelliği. @return hata mesajı, "" (kullanılmadı, mesaj yok) ya da null */
	public static String kullan(ServerPlayer p, String esyaId) {
		JsonObject e = LolVeri.esya(esyaId);
		if (e == null || !e.has("aktif")) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.esya_mesaj.aktif_yok");
		JsonObject a = e.getAsJsonObject("aktif");
		String ad = a.get("ad").getAsString();
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (durgunMu(p)) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.esya_mesaj.duragan");
		Long hazir = d.aktifHazir.get(ad);
		if (hazir != null && simdi < hazir) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.esya_mesaj.hazir_degil", com.kuzencraft.sampiyonlar.Ceviri.ref("sampiyonlar.esya." + esyaId + ".aktif"),
				String.format("%.0f", (hazir - simdi) / 20.0));
		ServerLevel level = p.level();
		switch (a.get("tip").getAsString()) {
			case "zamanDurdur" -> {
				int sure = (int) Math.round(a.get("sure").getAsDouble() * 20);
				d.durgunBitis = simdi + sure;
				KitleKontrol.durgunlastir(p, sure);
				p.sendOverlayMessage(Component.translatable("sampiyonlar.esya_mesaj.zaman_durdu").withStyle(ChatFormatting.GOLD));
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.0F, 1.6F);
			}
			case "yavaslatmaDalgasi" -> {
				int sure = (int) Math.round(a.get("sure").getAsDouble() * 20);
				double r = LolVeri.blok(a.get("yaricap").getAsDouble());
				for (LivingEntity h : KitleKontrol.alandakiDusmanlar(p, p.position(), r, 3)) KitleKontrol.yavaslat(h, sure, a.get("oran").getAsDouble());
				for (int i = 0; i < 24; i++) {
					double t = i * Math.PI / 12;
					level.sendParticles(ParticleTypes.CLOUD, p.getX() + Math.cos(t) * r, p.getY() + 0.2, p.getZ() + Math.sin(t) * r, 1, 0, 0, 0, 0);
				}
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.6F, 0.6F);
			}
			case "madalyon" -> {
				Statlar st = Hasar.statlar(p);
				double guc = 1 + (st == null ? 0 : st.bonus("iyilestirmeGucu"));
				for (LivingEntity dost : KitleKontrol.alandakiDostlar(p, p.position(), LolVeri.blok(a.get("yaricap").getAsDouble()), 4)) {
					if (!sampiyon(dost)) continue;
					double m = seviyeli(a.get("taban").getAsDouble(), a.get("seviyeBasi").getAsDouble(), a.get("artisBaslangic").getAsInt(), seviye(dost));
					Destek.kalkan(dost, (float) (m * guc), (int) Math.round(a.get("sure").getAsDouble() * 20), "madalyon");
				}
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ARMOR_EQUIP_GOLD.value(), SoundSource.PLAYERS, 1.0F, 1.2F);
			}
			case "and" -> { // Şövalye Andı: nişangahtaki dost
				String h = EsyaPasifleriTank.and(p, a);
				if (h != null) return h;
			}
			case "hidraDalgasi" -> { // Obur Balta, Lanet Baltası, Sarsıntı Baltası
				String h = EsyaPasifleriDovuscu.kullan(p, a, simdi);
				if (h != null) return h;
			}
			case "hayaletAdimi" -> { // Hayalet Kılıç
				String h = EsyaPasifleriNisanci.kullan(p, a, simdi);
				if (h != null) return h;
			}
			case "kurtulus" -> {
				double menzil = LolVeri.blok(a.get("menzil").getAsDouble());
				if (com.kuzencraft.sampiyonlar.champion.HaritaHedefi.sorEsya(p, esyaId, menzil, LolVeri.blok(a.get("yaricap").getAsDouble()))) return ""; // harita açıldı: kullanılmadı
				boolean haritadan = com.kuzencraft.sampiyonlar.champion.HaritaHedefi.noktaSecildi(p);
				Vec3 hedef = haritadan ? com.kuzencraft.sampiyonlar.champion.HaritaHedefi.nokta(p, menzil) : Hedefleme.yereNisan(p, menzil);
				if (hedef == null && haritadan) return "";
				if (hedef == null) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.esya_mesaj.isik_zemin");
				ISIKLAR.add(new Isik(p.getUUID(), level, hedef, simdi + Math.round(a.get("gecikme").getAsDouble() * 20), a));
			}
			case "roketKusagi", "somutMana", "simsek", "arit", "savasMarsi" -> { // büyücü / destek etkinleri
				String h = EsyaPasifleriBuyucu.kullan(p, a, simdi);
				if (h != null) return h;
			}
			default -> {
				String h = EsyaPasifleriFiziksel.kullan(p, a, simdi); // Cıva, Hilal, Titan Hilali
				if (h != null) return h;
			}
		}
		int bekleme = (int) Math.round(a.get("bekleme").getAsDouble() * 20);
		d.aktifHazir.put(ad, simdi + bekleme);
		d.aktifToplam.put(ad, bekleme);
		return null;
	}

	/** Etkin eşyanın son kullanımdaki toplam bekleme süresi (tick; HUD'daki karartma oranı için; yoksa 0). */
	public static int aktifToplamBekleme(ServerPlayer p, String esyaId) {
		JsonObject e = LolVeri.esya(esyaId);
		if (e == null || !e.has("aktif")) return 0;
		Durum d = DURUMLAR.get(p.getUUID());
		String ad = e.getAsJsonObject("aktif").get("ad").getAsString();
		Integer t = d == null ? null : d.aktifToplam.get(ad);
		return t == null ? (int) Math.round(e.getAsJsonObject("aktif").get("bekleme").getAsDouble() * 20) : t;
	}

	/** Etkin eşyanın kalan bekleme süresi (tick; hazırsa 0). */
	public static int aktifBekleme(ServerPlayer p, String esyaId) {
		JsonObject e = LolVeri.esya(esyaId);
		if (e == null || !e.has("aktif")) return 0;
		Durum d = DURUMLAR.get(p.getUUID());
		if (d == null) return 0;
		Long hazir = d.aktifHazir.get(e.getAsJsonObject("aktif").get("ad").getAsString());
		return hazir == null ? 0 : (int) Math.max(0, hazir - p.level().getGameTime());
	}

	/** Antrenman aracı: oyuncunun bütün etkin eşya beklemelerini sıfırlar. */
	public static void aktifBeklemeSifirla(ServerPlayer p) {
		Durum d = DURUMLAR.get(p.getUUID());
		if (d != null) {
			d.aktifHazir.clear();
			d.aktifToplam.clear();
		}
		com.kuzencraft.sampiyonlar.mac.Dukkan.gonder(p);
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("EsyaPasifleri.kritikZar", () -> { kritikZar = Math::random; sonKritik = false; sonKritikCarpani = 1; }); } // sıfırlama defteri: durum: Dukkan.sifirla (maç sonu, sunucu duruşu)
}
