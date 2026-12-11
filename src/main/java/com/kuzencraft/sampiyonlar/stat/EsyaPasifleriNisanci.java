package com.kuzencraft.sampiyonlar.stat;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.Pasif;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Nişancı / suikastçı eşyalarının pasifleri ve etkinleri (M3: Titrek Kama, Seri Top, Şimşek Kılıcı, Burç Yıkan, Ayaz Kini,
 * Kıvılcım Bıçağı, Haraççı, Yaban Okları, Döngü Kılıcı, Öz Biçen, İblis Okları, Derin Avcısı, Kasırga Sadağı, Son Eşik, Hayalet
 * Kılıç, Engerek Dişi, Karanlık Pala, Kibir, Fırtına Usturası ve ara eşyaları Orak, Avcı Sapanı). {@link EsyaPasifleri}'nin
 * kancalarından tek satırla çağrılır; pasifler aynı {@link Pasif} listesinden (json {@code "pasifler"} tipleri), bütün sayılar
 * json'da. Tipler:
 * <ul>
 *   <li>{@code enerji} (LoL Energized): yürüdükçe (24 birimde 1) ve vurdukça (6) yük; 100'de sonraki vuruş boşaltır. Boşalınca
 *       {@code keskinNisanci} (+büyü hasarı; doluyken menzil), {@code yildirim} (+büyü hasarı, hız), {@code gokKubbe} (anlık can
 *       yüzdesi + ölümcüllük), {@code kivilcimZinciri} (zincirleme şimşek); {@code elektrikCarpmasi} vuruş başına ek yük;
 *       {@code galvaniz} yetenek hasarıyla boşaltır.</li>
 *   <li>İsabet ({@link #isabet}): {@code askinlik}, {@code batir}, {@code ruzgarOfkesi} (ek oklar), {@code golge} + {@code karsitlik},
 *       {@code pratik} + {@code saganak}, {@code hasat}, {@code geceSinsisi}, Açılış Yaylımı'nın gerçek hasarı.</li>
 *   <li>Hasar ({@link #hasarVerildi}): {@code infaz}, {@code kalipPatlayici}, {@code sabotaj}, {@code aciSoguk}, {@code onIkiden},
 *       {@code kalkanKiran}, {@code galvaniz}.</li>
 *   <li>Katılım ({@link #katilim}): {@code akis}, {@code yucelik}, {@code sabotaj}, {@code vergi}. Ulti: {@code acilisYaylimi}.</li>
 *   <li>Tick: Enerji yürüyüşü, {@code musallat}, {@code geceSinsisi} görünmezlik sayacı, {@code karartma} (totem kapatma).
 *       Etkin: {@code hayaletAdimi}. Dükkân: Orak'ın minyon altını ({@link #minyonAltini}).</li>
 * </ul>
 */
public final class EsyaPasifleriNisanci {
	/** Oyuncu başına durum (testler okuyabilsin diye açık). */
	public static final class Durum {
		/** Enerji yükü (0..100) ve yürüyüş ölçümü için son konum. */
		public double enerji;
		double sonX, sonZ;
		boolean konumVar;
		/** Batır: biriken vuruş ve yükün bitişi. */
		public int batirYuk;
		public long batirBitis;
		/** Karşıtlık: sıradaki vuruş Karanlık mı; yükler ve bitişleri. */
		public boolean karanlikSirada;
		public int isikYuk, karanlikYuk;
		public long isikBitis, karanlikBitis;
		/** Pratik: eşyada biriken kalıcı kritik şansı; Sağanak'ın hazır olacağı tick. */
		public double pratikKritik;
		public long saganakHazir;
		/** Açılış Yaylımı: kalan güçlü vuruş, bitiş, bekleme; bu vuruş zorla mı kritik, gerçek hasar bekliyor mu. */
		public int yaylimKalan;
		public long yaylimBitis, yaylimHazir;
		boolean yaylimZorla, yaylimGercek;
		/** On İkiden (Avcı Sapanı), Kalıp Patlayıcı beklemeleri; Sabotaj hazır mı. */
		public long onIkidenHazir, kalipHazir;
		public boolean sabotaj;
		/** Yücelik (Kibir) kalıcı yükleri. */
		public int kibirYuk;
		/** Gece Sinsisi: görülmeden geçen tick, hazır mı, hazırlığın bitişi (görülene dek sınırsız). */
		public int gorunmezTick;
		public boolean sinsiHazir;
		public long sinsiBitis = Long.MAX_VALUE;
		/** Karartma: bitiş ve bekleme. */
		public long karartmaBitis, karartmaHazir;
		/** Hasat (Orak): son vuruşla öldürülen minyon; bitti mi. */
		public int hasatMinyon;
		public boolean hasatBitti;
	}

	private static final Map<UUID, Durum> DURUMLAR = new HashMap<>();
	/** Kalkan Kıran zehri: hedef varlık kimliği → {bitiş tick'i, kalkan azaltma oranı}. */
	private static final Map<Integer, double[]> ZEHIR = new HashMap<>();
	/** Zehri uygulayan eşya (etki çubuğunun ikonu ve adı için; hedef varlık kimliği → eşya kimliği). */
	private static final Map<Integer, String> ZEHIR_ESYA = new HashMap<>();
	/** Karartma'nın kapattığı rakip totemler: totem kimliği → kapalılığın bittiği tick. */
	private static final Map<Integer, Long> KARARTILAN = new HashMap<>();
	/** Zincirleme isabette (Kıvılcım Zinciri, Rüzgâr Öfkesi okları): ikincil hedefte Enerji/ok/yük yeniden tetiklenmesin. */
	private static boolean zincirde;
	/** Gece Sinsisi: oyuncu rakiplerce görülmüyor mu (sis); testler değiştirir. */
	public static Predicate<ServerPlayer> gorunmez = EsyaPasifleriNisanci::sisteGizli;

	private EsyaPasifleriNisanci() {}

	public static Durum durum(ServerPlayer p) {
		return DURUMLAR.computeIfAbsent(p.getUUID(), u -> new Durum());
	}

	public static void sifirla() {
		DURUMLAR.clear();
		ZEHIR.clear();
		ZEHIR_ESYA.clear();
		KARARTILAN.clear();
		zincirde = false;
	}

	/** Şampiyon değişti / bırakıldı: tutarlı yaşam döngüsü (nişancı eşyalarının eşyaya bağlı durumu kalır). */
	static void oyuncuTemizle(UUID oyuncu) {}

	private static Pasif pasif(LivingEntity e, String tip) {
		return EsyaPasifleri.pasif(e, tip);
	}

	private static double yakinUzak(Pasif x, Statlar st, String yakin, String uzak) {
		return EsyaPasifleri.yakin(st) ? x.d(yakin) : x.d(uzak);
	}

	private static boolean sisteGizli(ServerPlayer p) {
		String takim = Takimlar.takimi(p);
		if (takim == null || !com.kuzencraft.sampiyonlar.mac.Sis.aktif()) return false;
		return com.kuzencraft.sampiyonlar.mac.Sis.gizliMi(Takimlar.MAVI.equals(takim) ? Takimlar.KIRMIZI : Takimlar.MAVI, p);
	}

	// --- Normal vuruş ------------------------------------------------------------------------------------------

	/**
	 * Açılış Yaylımı ({@link EsyaPasifleri#saldiriCarpani}): güçlü vuruş varsa harcar. Doğal kritik değilse vuruş zorla kritik
	 * olur (kritik bonusunun %80'i, {@link #kritikCarpani}); doğal kritikse isabette ek gerçek hasar. @return zorla kritik mi
	 */
	public static boolean zorunluKritik(ServerPlayer p, LivingEntity hedef, boolean kritik) {
		Pasif x = pasif(p, "acilisYaylimi");
		if (x == null) return false;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (d.yaylimKalan <= 0 || simdi > d.yaylimBitis) return false;
		if (--d.yaylimKalan <= 0) {
			Statlar st = Hasar.statlar(p);
			if (st != null) st.geciciKaldir("acilisYaylimi");
		}
		d.yaylimZorla = !kritik;
		d.yaylimGercek = kritik;
		return !kritik;
	}

	/** Açılış Yaylımı'nın zorla kritiği: kritik bonusunun yalnız %80'i. */
	public static double kritikCarpani(ServerPlayer p, double c) {
		Durum d = DURUMLAR.get(p.getUUID());
		if (d == null || !d.yaylimZorla) return c;
		d.yaylimZorla = false;
		Pasif x = pasif(p, "acilisYaylimi");
		return x == null ? c : 1 + x.d("kritikOrani") * (c - 1);
	}

	/**
	 * İsabet etkileri ({@link EsyaPasifleri#isabetEtkileri}, proc içinde; yapılara gelmez). @param vurus gerçek normal vuruş
	 * (yeteneklerin isabet etkisi değil)
	 */
	static void isabet(ServerPlayer p, Statlar st, LivingEntity hedef, List<Pasif> l, boolean vurus, long simdi) {
		Durum d = durum(p);
		for (Pasif x : l) {
			if (!hedef.isAlive()) return;
			switch (x.tip()) {
				case "golge" -> Hasar.procHasar(p, hedef, x.d("sabit") + x.d("bonusAdOrani") * st.bonusAd() + x.d("apOrani") * st.ap(), Hasar.Tur.BUYU);
				case "hasat" -> {
					if (vurus) p.heal((float) x.d("iyilesme"));
				}
				default -> {}
			}
		}
		if (zincirde || !hedef.isAlive()) return; // ikincil hedef: yalnız düz isabet etkileri
		// Enerji: dolu vuruş boşaltır; yoksa vuruş (ve isabetli yetenek) yük verir
		Pasif enerji = pasif(p, "enerji");
		if (enerji != null) {
			if (vurus && d.enerji >= enerji.d("enFazla")) {
				d.enerji = 0;
				enerjiBosalt(p, st, hedef, l, simdi);
			} else {
				Pasif ek = pasif(p, "elektrikCarpmasi");
				d.enerji = Math.min(enerji.d("enFazla"), d.enerji + enerji.d("vurus") + (vurus && ek != null ? ek.d("ekYuk") : 0));
			}
		}
		if (!vurus) return;
		if (d.yaylimGercek) { // Açılış Yaylımı: doğal kritik vuruş ayrıca %15 gerçek hasar
			d.yaylimGercek = false;
			Pasif x = pasif(p, "acilisYaylimi");
			if (x != null && hedef.isAlive()) {
				Hasar.procHasar(p, hedef, x.d("gercekOrani") * st.ad() * EsyaPasifleri.sonKritikCarpani, Hasar.Tur.GERCEK);
			}
		}
		boolean samp = EsyaPasifleri.sampiyon(hedef);
		for (Pasif x : l) {
			if (!hedef.isAlive()) return;
			switch (x.tip()) {
				case "askinlik" -> {
					PlayerState s = AbilityManager.durum(p);
					if (s != null) for (int i = 0; i < 3; i++) s.sayaclar[i] -= (int) Math.round(s.sayaclar[i] * x.d("oran"));
				}
				case "batir" -> {
					if (simdi > d.batirBitis) d.batirYuk = 0;
					if (d.batirYuk >= x.d("vurus") - 1) {
						d.batirYuk = 0;
						double eksik = 1 - hedef.getHealth() / Math.max(1e-6, hedef.getMaxHealth());
						double h = LolVeri.seviyeArasi(x.d("hasarSv1"), x.d("hasarSv18"), st.seviye) * (EsyaPasifleri.yakin(st) ? 1 : x.d("uzakCarpani"))
								* (1 + x.d("enFazlaArtis") * Math.max(0, Math.min(1, eksik)));
						Hasar.procHasar(p, hedef, h, Hasar.Tur.FIZIKSEL);
						((ServerLevel) p.level()).sendParticles(ParticleTypes.SQUID_INK, hedef.getX(), hedef.getY(0.6), hedef.getZ(), 10, 0.3, 0.3, 0.3, 0.05);
					} else {
						d.batirYuk++;
						d.batirBitis = simdi + x.tick("yukSure");
					}
				}
				case "karsitlik" -> {
					if (samp) karsitlik(st, d, x, simdi);
				}
				case "pratik" -> {
					d.pratikKritik = Math.min(x.d("enFazla"), d.pratikKritik + yakinUzak(x, st, "kritikYakin", "kritikUzak"));
					st.kaliciAyarla("kritik", "pratik", d.pratikKritik);
				}
				case "saganak" -> {
					if (simdi < d.saganakHazir) d.saganakHazir -= (long) ((EsyaPasifleri.sonKritik ? x.d("kritikAzaltma") : x.d("vurusAzaltma")) * 20);
					if (samp && simdi >= d.saganakHazir) {
						d.saganakHazir = simdi + x.tick("bekleme");
						st.geciciEkle("saldiriHizi", "saganak", x.d("saldiriHizi"), x.tick("sure"), simdi);
					}
				}
				case "onIkiden" -> d.onIkidenHazir -= (long) (x.d("vurusAzaltma") * 20);
				case "geceSinsisi" -> {
					if (samp && d.sinsiHazir && simdi <= d.sinsiBitis) {
						d.sinsiHazir = false;
						d.gorunmezTick = 0;
						Hasar.procHasar(p, hedef, x.d("taban") + x.d("olumculBasi") * st.bonus("olumculluk"), Hasar.Tur.GERCEK);
						((ServerLevel) p.level()).sendParticles(ParticleTypes.SCULK_SOUL, hedef.getX(), hedef.getY(0.6), hedef.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
					}
				}
				case "ruzgarOfkesi" -> {
					if (!EsyaPasifleri.yakin(st)) ruzgarOfkesi(p, st, hedef, x);
				}
				default -> {}
			}
		}
	}

	/** Karşıtlık (Son Eşik): şampiyona vuruşlar Aydınlık (zırh + BD) ve Karanlık (% zırh ve büyü delme) arasında değişir. */
	private static void karsitlik(Statlar st, Durum d, Pasif x, long simdi) {
		int sure = x.tick("sure"), enFazla = (int) x.d("enFazla");
		if (d.karanlikSirada) {
			d.karanlikYuk = simdi > d.karanlikBitis ? 1 : Math.min(enFazla, d.karanlikYuk + 1);
			d.karanlikBitis = simdi + sure;
			st.geciciEkle("yuzdeZirhDelme", "sonEsikKZ", d.karanlikYuk * x.d("karanlikDelme"), sure, simdi);
			st.geciciEkle("yuzdeBuyuDelme", "sonEsikKB", d.karanlikYuk * x.d("karanlikDelme"), sure, simdi);
		} else {
			d.isikYuk = simdi > d.isikBitis ? 1 : Math.min(enFazla, d.isikYuk + 1);
			d.isikBitis = simdi + sure;
			double deger = Math.round(LolVeri.seviyeArasi(x.d("isikSv1"), x.d("isikSv18"), st.seviye));
			st.geciciEkle("zirh", "sonEsikIZ", d.isikYuk * deger, sure, simdi);
			st.geciciEkle("buyuDirenci", "sonEsikIB", d.isikYuk * deger, sure, simdi);
		}
		d.karanlikSirada = !d.karanlikSirada;
	}

	/**
	 * Rüzgâr Öfkesi (Kasırga Sadağı): ana hedef dışında sana en yakın {@code ok} düşmana (saldırı menzili + 65 birim) ok; her ok
	 * SG'nin %60'ı fiziksel (ana vuruş kritikse aynı çarpanla), engellenebilir mermi, varınca isabet etkileri.
	 */
	private static void ruzgarOfkesi(ServerPlayer p, Statlar st, LivingEntity hedef, Pasif x) {
		ServerLevel level = p.level();
		double r = st.menzilBlok() + LolVeri.blok(x.d("ekMenzil"));
		List<LivingEntity> adaylar = new ArrayList<>();
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, p.position(), r, 3)) {
			if (e != hedef && !(e instanceof Yapi) && OtomatikSaldiri.hedefOlabilir(p, e)) adaylar.add(e);
		}
		adaylar.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
		double hasar = x.d("adOrani") * st.ad() * (EsyaPasifleri.sonKritik ? EsyaPasifleri.sonKritikCarpani : 1);
		for (int i = 0; i < Math.min((int) x.d("ok"), adaylar.size()); i++) {
			LivingEntity e = adaylar.get(i);
			Vec3 bas = p.getEyePosition().add(0, -0.3, 0);
			Vec3 son = e.getBoundingBox().getCenter();
			double uzaklik = bas.distanceTo(son);
			GorselEfekt.mermi(level, GorselEfekt.STIL_OTOMATIK, bas, son.subtract(bas), OtomatikSaldiri.MERMI_HIZI, uzaklik + 2, 0.3, e);
			Zamanlayici.sonra(p, Math.max(1, (int) Math.ceil(uzaklik / OtomatikSaldiri.MERMI_HIZI)), () -> {
				if (!e.isAlive() || Mermi.engellendi(level, bas, e.getBoundingBox().getCenter(), p)) return; // rüzgar duvarı
				Hasar.ver(p, e, hasar, Hasar.Tur.FIZIKSEL, true);
				ikincilIsabet(p, e);
			});
		}
	}

	/** Zincirleme ikincil hedef: isabet etkileri (Enerji, ok, yük tetiklenmeden). */
	private static void ikincilIsabet(ServerPlayer p, LivingEntity e) {
		if (!e.isAlive() || zincirde) return;
		zincirde = true;
		try {
			EsyaPasifleri.isabetEtkileri(p, e, false, false);
		} finally {
			zincirde = false;
		}
	}

	/** Enerji boşaldı: dolu vuruşun (ya da Galvaniz'in) etkileri hedefe. */
	private static void enerjiBosalt(ServerPlayer p, Statlar st, LivingEntity hedef, List<Pasif> l, long simdi) {
		ServerLevel level = p.level();
		st.geciciKaldir("keskinNisanci");
		for (Pasif x : l) {
			if (!hedef.isAlive()) break;
			switch (x.tip()) {
				case "keskinNisanci" -> Hasar.procHasar(p, hedef, x.d("hasar"), Hasar.Tur.BUYU);
				case "yildirim" -> {
					Hasar.procHasar(p, hedef, x.d("hasar"), Hasar.Tur.BUYU);
					st.geciciEkle("hareket", "yildirim", x.d("hareket"), x.tick("sure"), simdi);
				}
				case "gokKubbe" -> {
					double h = yakinUzak(x, st, "canYakin", "canUzak") * Hasar.lolCan(hedef, hedef.getHealth());
					if (!EsyaPasifleri.sampiyon(hedef)) h = Math.min(h, x.d("birimSiniri"));
					Hasar.procHasar(p, hedef, h, Hasar.Tur.FIZIKSEL);
					st.geciciEkle("olumculluk", "gokKubbe", yakinUzak(x, st, "olumculYakin", "olumculUzak"), x.tick("sure"), simdi);
				}
				case "kivilcimZinciri" -> kivilcimZinciri(p, st, hedef, x);
				default -> {}
			}
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, hedef.getX(), hedef.getY(0.6), hedef.getZ(), 14, 0.3, 0.4, 0.3, 0.2);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.25F, 1.8F);
	}

	/**
	 * Kıvılcım Zinciri (Kıvılcım Bıçağı): ana hedeften başlayıp her seferinde 500 birimdeki en yakın (vurulmamış) düşmana sıçrar;
	 * seviyeye göre 4-8 hedef. Her hedefe 60 (şampiyon dışına 90) büyü hasarı; ikincil hedeflere isabet etkileri. Sıçramanın yolunu
	 * rüzgar duvarı keserse zincir orada biter.
	 */
	private static void kivilcimZinciri(ServerPlayer p, Statlar st, LivingEntity hedef, Pasif x) {
		ServerLevel level = p.level();
		int n = (int) Math.floor(LolVeri.seviyeArasi(x.d("hedefSv1"), x.d("hedefSv18"), st.seviye) + 1e-9);
		List<LivingEntity> vurulan = new ArrayList<>();
		vurulan.add(hedef);
		LivingEntity simdiki = hedef;
		double r = LolVeri.blok(x.d("sicrama"));
		while (vurulan.size() < n) {
			LivingEntity sonraki = null;
			double en = Double.MAX_VALUE;
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, simdiki.position(), r, 3)) {
				if (vurulan.contains(e) || e instanceof Yapi || !OtomatikSaldiri.hedefOlabilir(p, e)) continue;
				double u = e.distanceToSqr(simdiki);
				if (u < en) {
					en = u;
					sonraki = e;
				}
			}
			if (sonraki == null) break;
			Vec3 a = simdiki.getBoundingBox().getCenter(), b = sonraki.getBoundingBox().getCenter();
			if (Mermi.engellendi(level, a, b, p)) break; // rüzgar duvarı
			for (int i = 0; i <= 8; i++) {
				Vec3 k = a.lerp(b, i / 8.0);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, k.x, k.y, k.z, 1, 0.05, 0.05, 0.05, 0);
			}
			vurulan.add(sonraki);
			simdiki = sonraki;
		}
		for (LivingEntity e : vurulan) {
			if (!e.isAlive()) continue;
			Hasar.procHasar(p, e, EsyaPasifleri.sampiyon(e) ? x.d("sampiyonHasari") : x.d("digerHasari"), Hasar.Tur.BUYU);
			if (e != hedef) ikincilIsabet(p, e);
		}
	}

	/** Öz Biçen'in Büyü Kılıcı ({@link EsyaPasifleri#isabetEtkileri}): kritik şansına göre ek hasar ve bonus hasardan mana. */
	static void buyuKiliciEk(ServerPlayer p, Statlar st, LivingEntity hedef, Pasif x, double h) {
		if (!x.v().has("kritikEk")) return;
		double ek = x.d("kritikEk") * st.kritik();
		if (ek > 0 && hedef.isAlive()) Hasar.procHasar(p, hedef, ek, Hasar.Tur.FIZIKSEL);
		if (st.veri.kaynak == LolVeri.Kaynak.MANA) st.mana = Math.min(st.maxMana(), st.mana + x.d("manaOrani") * (h + ek));
	}

	// --- Hasar hattı ----------------------------------------------------------------------------------------

	/** Bir şampiyon hasar verdi ({@link EsyaPasifleri#hasarVerildi}, pasifleri varken). */
	static void hasarVerildi(ServerPlayer kaynak, LivingEntity hedef, Hasar.Tur tur, boolean otomatik, boolean proc, boolean samp, Statlar st,
			long simdi) {
		if (hedef == kaynak || !KitleKontrol.dusmanMi(kaynak, hedef)) return;
		Durum d = durum(kaynak);
		boolean yetenek = !otomatik && !proc;
		boolean epik = hedef instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar;
		for (Pasif x : EsyaPasifleri.pasifler(kaynak)) {
			if (!hedef.isAlive()) return;
			switch (x.tip()) {
				case "infaz" -> {
					if (samp && hedef.getHealth() < hedef.getMaxHealth() * x.d("esik")) {
						double can = Hasar.lolCan(hedef, hedef.getHealth() + hedef.getAbsorptionAmount());
						Hasar.procHasar(kaynak, hedef, can * 4 + 10, Hasar.Tur.GERCEK);
						((ServerLevel) kaynak.level()).sendParticles(ParticleTypes.CRIT, hedef.getX(), hedef.getY(0.6), hedef.getZ(), 20, 0.3, 0.5, 0.3, 0.3);
					}
				}
				case "kalipPatlayici" -> {
					if (yetenek && (samp || epik) && simdi >= d.kalipHazir) {
						d.kalipHazir = simdi + x.tick("bekleme");
						double h = yakinUzak(x, st, "tabanYakin", "tabanUzak") + yakinUzak(x, st, "olumculYakin", "olumculUzak") * st.bonus("olumculluk");
						Hasar.procHasar(kaynak, hedef, h, Hasar.Tur.GERCEK);
					}
				}
				case "sabotaj" -> {
					if (otomatik && !proc && d.sabotaj && (hedef instanceof Yapi y && y.kuleMi() || epik)) {
						d.sabotaj = false;
						sabotaj(kaynak, st, hedef, x);
					}
				}
				case "aciSoguk" -> {
					if (yetenek && !(hedef instanceof Yapi) && hedef.getHealth() <= hedef.getMaxHealth() * x.d("esik")) {
						KitleKontrol.yavaslat(hedef, x.tick("sure"), x.d("yavaslatma"));
					}
				}
				case "onIkiden" -> {
					if (samp && simdi >= d.onIkidenHazir) {
						d.onIkidenHazir = simdi + x.tick("bekleme");
						Hasar.procHasar(kaynak, hedef, x.d("hasar"), Hasar.Tur.BUYU);
					}
				}
				case "kalkanKiran" -> {
					if (!samp) break;
					double[] z = ZEHIR.get(hedef.getId());
					if (z != null && simdi <= z[0]) break; // zehir sürerken yenilenmez
					double oran = yakinUzak(x, st, "yakin", "uzak");
					com.kuzencraft.sampiyonlar.champion.Destek.kalkanlariAzalt(hedef, oran);
					ZEHIR.put(hedef.getId(), new double[] {simdi + x.tick("sure"), oran});
					ZEHIR_ESYA.put(hedef.getId(), x.esya());
				}
				case "galvaniz" -> {
					Pasif enerji = pasif(kaynak, "enerji");
					if (yetenek && samp && enerji != null && d.enerji >= enerji.d("enFazla")) {
						d.enerji = 0;
						List<Pasif> l = EsyaPasifleri.pasifler(kaynak);
						Hasar.proc(() -> enerjiBosalt(kaynak, st, hedef, l, simdi));
					}
				}
				default -> {}
			}
		}
	}

	/** Sabotaj: kuleye ya da epik canavara 3 sn'de, 0.25 sn arayla gerçek hasar. */
	private static void sabotaj(ServerPlayer p, Statlar st, LivingEntity hedef, Pasif x) {
		double toplam = yakinUzak(x, st, "tabanYakin", "tabanUzak") + yakinUzak(x, st, "olumculYakin", "olumculUzak") * st.bonus("olumculluk");
		int aralik = Math.max(1, x.tick("aralik"));
		int parca = Math.max(1, (int) Math.round(x.d("sure") / x.d("aralik")));
		double tik = toplam / parca;
		for (int i = 1; i <= parca; i++) {
			Zamanlayici.sonra(p.level(), (long) i * aralik, () -> {
				if (!hedef.isAlive() || !p.isAlive()) return;
				if (hedef instanceof com.kuzencraft.sampiyonlar.mac.VadiYapisi y) com.kuzencraft.sampiyonlar.mac.VadiYapisi.yetenekHasari(p, y, tik, Hasar.Tur.GERCEK);
				else Hasar.procHasar(p, hedef, tik, Hasar.Tur.GERCEK);
			});
		}
		p.level().sendParticles(ParticleTypes.EXPLOSION, hedef.getX(), hedef.getY(0.5), hedef.getZ(), 1, 0, 0, 0, 0);
	}

	/** Kalkan Kıran zehri: zehirli hedefin kazandığı kalkan çarpanı ({@code champion.Destek} kalkan verirken). */
	public static double kalkanCarpani(LivingEntity e) {
		if (ZEHIR.isEmpty()) return 1;
		double[] z = ZEHIR.get(e.getId());
		return z == null || e.level().getGameTime() > z[0] ? 1 : 1 - z[1];
	}

	/** Okuma ({@code stat/EtkiListesi}): hedefteki Kalkan Kıran zehri; yoksa null. {@code kalan} tick, {@code oran} kalkan azaltması. */
	public record ZehirGorunumu(String esya, int kalan, double oran) {}

	public static ZehirGorunumu zehir(LivingEntity e) {
		if (ZEHIR.isEmpty()) return null;
		double[] z = ZEHIR.get(e.getId());
		long simdi = e.level().getGameTime();
		String esya = ZEHIR_ESYA.get(e.getId());
		if (z == null || esya == null || simdi > z[0]) return null;
		return new ZehirGorunumu(esya, (int) Math.max(1, z[0] - simdi), z[1]);
	}

	// --- Yetenek, katılım, dükkân -------------------------------------------------------------------------------

	/** Bir yetenek kullanıldı ({@link EsyaPasifleri#yetenekKullanildi}): ulti Açılış Yaylımı'nı başlatır. */
	static void yetenekKullanildi(ServerPlayer p, int slot) {
		if (slot != 3) return;
		Pasif x = pasif(p, "acilisYaylimi");
		Statlar st = Hasar.statlar(p);
		if (x == null || st == null) return;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (simdi < d.yaylimHazir) return;
		d.yaylimKalan = (int) x.d("vurus");
		d.yaylimBitis = simdi + x.tick("sure");
		d.yaylimHazir = simdi + x.tick("bekleme");
		st.geciciEkle("saldiriHizi", "acilisYaylimi", x.d("saldiriHizi"), x.tick("sure"), simdi);
	}

	/**
	 * Bir şampiyon öldü, {@code once} tick önce ona hasar vermiştin ({@code champion.Katilim}): Akış (ulti beklemesi iadesi),
	 * Yücelik (kalıcı yük + SG), Sabotaj (sonraki yapı/epik vuruşu), Vergi (öldürene altın). Pencere 3 sn.
	 */
	public static void katilim(ServerPlayer p, LivingEntity olen, int once, boolean oldurdu) {
		if (olen == p || !EsyaPasifleri.sampiyon(olen)) return;
		Statlar st = Hasar.statlar(p);
		List<Pasif> l = EsyaPasifleri.pasifler(p);
		if (st == null || l.isEmpty()) return;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		for (Pasif x : l) {
			if (x.v().has("pencere") && once > x.tick("pencere")) continue;
			switch (x.tip()) {
				case "akis" -> {
					PlayerState s = AbilityManager.durum(p);
					if (s != null) {
						int iade = (int) Math.round(s.maksSayaclar[3] * (x.d("taban") + x.d("olumculBasi") * st.bonus("olumculluk")));
						s.sayaclar[3] = Math.max(0, s.sayaclar[3] - iade);
					}
				}
				case "yucelik" -> {
					d.kibirYuk++;
					double ad = yakinUzak(x, st, "tabanYakin", "tabanUzak") + yakinUzak(x, st, "yukYakin", "yukUzak") * d.kibirYuk;
					st.geciciEkle("ad", "kibir", ad, x.tick("sure"), simdi);
				}
				case "sabotaj" -> d.sabotaj = true;
				case "vergi" -> {
					if (oldurdu) com.kuzencraft.sampiyonlar.mac.Dukkan.altinVer(p, (int) x.d("altin"));
				}
				default -> {}
			}
		}
	}

	/** Hasat (Orak): son vuruşla öldürülen minyonun ek altını ({@code mac.Minyonlar}). @return eklenecek altın */
	public static int minyonAltini(ServerPlayer p) {
		Pasif x = pasif(p, "hasat");
		if (x == null) return 0;
		Durum d = durum(p);
		if (d.hasatBitti) return 0;
		int ek = (int) x.d("altin");
		if (++d.hasatMinyon >= x.d("sinir")) {
			d.hasatBitti = true;
			ek += (int) x.d("tamamAltin");
		}
		return ek;
	}

	// --- Totemler (Karartma) ------------------------------------------------------------------------------------

	/** Bu rakip gizli totem Karartma'yla açığa çıkmış ve kapalı mı ({@code mac.Totemler}). */
	public static boolean karartildi(com.kuzencraft.sampiyonlar.mac.Totem t) {
		if (KARARTILAN.isEmpty()) return false;
		Long son = KARARTILAN.get(t.getId());
		return son != null && t.level().getGameTime() <= son;
	}

	/** Karartma sürerken kapalı totemlere vuruşun ek isabeti (totem canı vuruş sayısı; {@code mac.Totem}). */
	public static int totemEkVurus(ServerPlayer p, com.kuzencraft.sampiyonlar.mac.Totem t) {
		Pasif x = pasif(p, "karartma");
		Durum d = DURUMLAR.get(p.getUUID());
		if (x == null || d == null || p.level().getGameTime() >= d.karartmaBitis || !karartildi(t)) return 0;
		Statlar st = Hasar.statlar(p);
		return st == null ? 0 : (int) yakinUzak(x, st, "totemYakin", "totemUzak");
	}

	/** Karartma: rakip gizli totem seni görünce başlar; sürerken 400 birimdeki rakip gizli totemleri kapatır (çıkınca 2 sn kalır). */
	private static void karartma(ServerPlayer p, Pasif x, Durum d, long simdi) {
		String takim = Takimlar.takimi(p);
		if (takim == null) return;
		List<com.kuzencraft.sampiyonlar.mac.Totem> rakip = new ArrayList<>();
		for (com.kuzencraft.sampiyonlar.mac.Totem t : com.kuzencraft.sampiyonlar.mac.Totemler.canli()) {
			if (t.isAlive() && !t.kontrol() && t.level() == p.level() && !takim.equals(t.takim())) rakip.add(t);
		}
		if (simdi >= d.karartmaBitis && simdi >= d.karartmaHazir) {
			for (com.kuzencraft.sampiyonlar.mac.Totem t : rakip) {
				double g = com.kuzencraft.sampiyonlar.mac.Totemler.gorus(t);
				if (!com.kuzencraft.sampiyonlar.mac.Totemler.kapali(t) && t.distanceToSqr(p) <= g * g) {
					d.karartmaBitis = simdi + x.tick("sure");
					d.karartmaHazir = simdi + x.tick("bekleme");
					p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SCULK_CLICKING, SoundSource.PLAYERS, 0.8F, 0.8F);
					break;
				}
			}
		}
		if (simdi >= d.karartmaBitis) return;
		double r = LolVeri.blok(x.d("menzil"));
		for (com.kuzencraft.sampiyonlar.mac.Totem t : rakip) {
			if (t.distanceToSqr(p) <= r * r) KARARTILAN.put(t.getId(), simdi + x.tick("kalma"));
		}
	}

	// --- Statlar ------------------------------------------------------------------------------------------

	/** Pratik (Yaban Okları): eşyada biriken kritik şansı ({@link EsyaPasifleri} stat güncellemesinde). */
	static void statGuncelle(ServerPlayer p, Statlar st) {
		Durum d = DURUMLAR.get(p.getUUID());
		st.kaliciAyarla("kritik", "pratik", d == null || pasif(p, "pratik") == null ? 0 : d.pratikKritik);
	}

	/** Maç sonu/başı: bu sınıfın stat bonusları kalkar. */
	static void statlariTemizle(Statlar st) {
		st.kaliciAyarla("kritik", "pratik", 0);
		for (String k : new String[] {"keskinNisanci", "yildirim", "gokKubbe", "sonEsikIZ", "sonEsikIB", "sonEsikKZ", "sonEsikKB", "saganak",
				"acilisYaylimi", "kibir", "musallat", "hayaletAdimi"}) st.geciciKaldir(k);
	}

	// --- Tick ---------------------------------------------------------------------------------------------

	static void tick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			List<Pasif> l = EsyaPasifleri.pasifler(p);
			Statlar st = Hasar.statlar(p);
			if (l.isEmpty() || st == null) continue;
			Durum d = durum(p);
			long simdi = p.level().getGameTime();
			boolean olu = !p.isAlive() || p.isSpectator() || com.kuzencraft.sampiyonlar.mac.Mac.oluMu(p);
			if (olu) { // ölünce giden güçler (Yücelik, Sabotaj)
				st.geciciKaldir("kibir");
				d.sabotaj = false;
				d.konumVar = false;
				continue;
			}
			for (Pasif x : l) {
				switch (x.tip()) {
					case "enerji" -> {
						double dx = p.getX() - d.sonX, dz = p.getZ() - d.sonZ;
						double yol = Math.sqrt(dx * dx + dz * dz);
						if (d.konumVar && yol <= x.d("mcIsinlanmaSiniri")) {
							d.enerji = Math.min(x.d("enFazla"), d.enerji + yol * LolVeri.birimBlok() / x.d("birim"));
						}
					}
					case "keskinNisanci" -> {
						Pasif e = pasif(p, "enerji");
						if (e != null && d.enerji >= e.d("enFazla")) {
							st.geciciEkle("menzil", "keskinNisanci", Math.min(x.d("enFazlaMenzil"), x.d("menzilOrani") * st.menzil()), 5, simdi);
						} else st.geciciKaldir("keskinNisanci");
					}
					case "musallat" -> {
						EsyaPasifleri.Durum ed = EsyaPasifleri.durum(p);
						if (simdi - Math.max(ed.sonSampiyonaHasar, ed.sonSampiyondanHasar) >= x.tick("savasSure")) {
							st.geciciEkle("hareketDuz", "musallat", yakinUzak(x, st, "yakin", "uzak"), 5, simdi);
						} else st.geciciKaldir("musallat");
					}
					case "geceSinsisi" -> {
						if (gorunmez.test(p)) {
							if (++d.gorunmezTick >= x.tick("gorunmezSure")) {
								d.sinsiHazir = true;
								d.sinsiBitis = Long.MAX_VALUE;
							}
						} else {
							d.gorunmezTick = 0;
							if (d.sinsiHazir && d.sinsiBitis == Long.MAX_VALUE) d.sinsiBitis = simdi + x.tick("hazirSure");
							if (simdi > d.sinsiBitis) d.sinsiHazir = false;
						}
					}
					case "karartma" -> karartma(p, x, d, simdi);
					default -> {}
				}
			}
			d.sonX = p.getX();
			d.sonZ = p.getZ();
			d.konumVar = true;
			if (d.enerji >= 100 && simdi % 10 == 0) {
				p.level().sendParticles(new DustParticleOptions(0x80E0FF, 0.7F), p.getX(), p.getY(0.5), p.getZ(), 2, 0.3, 0.4, 0.3, 0);
			}
		}
		if (server.getTickCount() % 20 == 0) {
			ZEHIR.values().removeIf(z -> z[0] < server.overworld().getGameTime() - 20);
			ZEHIR_ESYA.keySet().retainAll(ZEHIR.keySet());
			KARARTILAN.values().removeIf(t -> t < server.overworld().getGameTime() - 20);
		}
	}

	// --- Etkinler -----------------------------------------------------------------------------------------

	/** Bu sınıftaki etkin tipleri ({@link EsyaPasifleri#kullan}). @return hata ya da null */
	static String kullan(ServerPlayer p, JsonObject a, long simdi) {
		Statlar st = Hasar.statlar(p);
		if (st == null) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.esya_mesaj.aktif_yok");
		boolean yakin = EsyaPasifleri.yakin(st);
		switch (a.get("tip").getAsString()) {
			case "hayaletAdimi" -> {
				double oran = a.get(yakin ? "hareketYakin" : "hareketUzak").getAsDouble();
				int sure = (int) Math.round(a.get(yakin ? "sureYakin" : "sureUzak").getAsDouble() * 20);
				st.geciciEkle("hareket", "hayaletAdimi", oran, sure, simdi);
				p.level().sendParticles(ParticleTypes.SOUL, p.getX(), p.getY(0.5), p.getZ(), 12, 0.35, 0.5, 0.35, 0.02);
				p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.7F, 1.4F);
			}
			default -> {
				return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.esya_mesaj.aktif_yok");
			}
		}
		return null;
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("EsyaPasifleriNisanci", EsyaPasifleriNisanci::sifirla); } // sıfırlama defteri
	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("EsyaPasifleriNisanci.gorunmez", () -> gorunmez = EsyaPasifleriNisanci::sisteGizli); }
}
