package com.kuzencraft.sampiyonlar.stat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GeciciOznitelik;
import com.kuzencraft.sampiyonlar.champion.KaliciYuk;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.Pasif;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Tank / dövüşçü eşyalarının pasif ve etkinleri (M4). {@link EsyaPasifleri}'nin kancalarından (ve {@code Hasar},
 * {@code Katilim}, {@code KitleKontrol}, {@code Minyon}) tek satırla çağrılır; pasifler aynı {@link Pasif} listesinden gelir,
 * bütün sayılar json'da ({@code lol_degerleri.json → ekonomi.esyalar}). Tipler:
 * <ul>
 *   <li>{@code zorbalik} (Hükümdar Zırhı): bonus canın %'si SG + eksik cana göre toplam SG artışı.</li>
 *   <li>{@code asiriYuk} (Deney Zırhı): ulti atışında süreli saldırı/hareket hızı.</li>
 *   <li>{@code kalpCeligi} (Dev Kalbi): yakındaki rakip şampiyona dolan güçlü vuruş, kalıcı can, büyüme.</li>
 *   <li>{@code warmogKalbi} / {@code warmogCanliligi} (Yaşam Zırhı): hasarsız kalınca yenilenme, eşya canının %12'si.</li>
 *   <li>{@code katliam} (Obur Çizmeler): şampiyon katılımında her şeyden can çalma yükü.</li>
 *   <li>{@code odak} + {@code temelHiz} (Ejder Mızrağı): yetenek hasarı yükü → yetenek/ek hasarı artışı; temel yetenek hızı.</li>
 *   <li>{@code ayYukselisi} (Karanlık Ay): 2 sn'de aynı şampiyona iki ayrı isabet → %can ek hasar + kalkan.</li>
 *   <li>{@code kaptan} / {@code cikarmaEkibi} (Kalyon Kıran): 5. vuruşta (yapılara da) ek hasar; yakındaki kuşatma/süper minyona direnç.</li>
 *   <li>{@code dogaGucu} (Yaban Pelerini): büyü hasarı/hareketsizlik yükleri → büyü direnci + hareket hızı.</li>
 *   <li>{@code ucurum} (Derinlik Maskesi): 700 birimdeki rakip şampiyonlar %12 fazla büyü hasarı alır.</li>
 *   <li>{@code kanliYarma} (Obur Balta): Yarma + can çalma; {@code issizlik} (Hayalet Alev): öldürünce alan hasarı.</li>
 *   <li>{@code kisHusu} (Kış Habercisi, Ebedî Kış): bonus mananın %'si can; {@code ebedilik} (Ebedî Kış): kitle kontrolde kalkan.</li>
 *   <li>{@code buyuKilici} eki (Buz Eldiveni): güçlü vuruş yavaşlatan buz alanı bırakır ({@link #buyuKiliciEk}).</li>
 *   <li>{@code dirilis} (Diriliş Kılıcı): ölümcül hasarda ölüm ertelenir, 4 sn durağanlık, sonra temel canın %50'si + mana
 *       ({@link com.kuzencraft.sampiyonlar.champion.OlumErteleme}).</li>
 *   <li>Etkin {@code hidraDalgasi} (Obur Balta, Lanet Baltası, Sarsıntı Baltası): önündeki düşmanlara SG hasarı; can çalma, yavaşlatma, hız.</li>
 * </ul>
 */
public final class EsyaPasifleriDovuscu {
	/** Dev Kalbi'nin kalıcı can yükü ({@link KaliciYuk}). */
	public static final String KALP = "esya.kalpCeligi";
	/** Obur Çizmeler'in katılım yükü ({@link KaliciYuk}). */
	public static final String KATLIAM = "esya.katliam";

	/** Oyuncu başına durum (testler okuyabilsin diye açık). */
	public static final class Durum {
		/** Ejder Mızrağı: yük, bitiş, sonraki yük alınabilecek tick. */
		public int odakYuk;
		public long odakBitis, odakKilit;
		/** Karanlık Ay: hazır olacağı tick; hedef kimliği → son isabet tick'i. */
		public long ayHazir;
		final Map<Integer, Long> ayIsabet = new HashMap<>();
		/** Kalyon Kıran: yük ve bitişi. */
		public int kaptanYuk;
		public long kaptanBitis;
		/** Sarsılmaz: yük, bitiş, sonraki yük alınabilecek tick. */
		public int dogaYuk;
		public long dogaBitis, dogaKilit;
		/** Deney Zırhı: Aşırı Yük'ün sonraki hazır olduğu tick. */
		public long asiriHazir;
		/** Yaşam Zırhı: son şampiyon hasarı / son öbür hasar. */
		public long sonSampiyonHasari = -100000, sonDigerHasar = -100000;
		/** Diriliş Kılıcı: Yeniden Doğuş'un sonraki hazır olduğu tick. */
		public long dirilisHazir;
		/** Ebedî Kış: kalkanın sonraki hazır olduğu tick. */
		public long ebediHazir;
		/** Hayalet Alev: Issızlık'ın sonraki hazır olduğu tick (şampiyon olmayan öldürmeler). */
		public long issizHazir;
		/** Sarsıntı Baltası: azalan hareket hızı (toplam, başlangıç, bitiş). */
		public double hizToplam;
		public long hizBaslangic, hizBitis;
		/** Hükümdar Zırhı: Hesap Sorma'nın şu an verdiği SG (kendini büyütmesin diye). */
		double zorbalikHesap;
		/** Dev Kalbi: hedef kimliği → {dolum (tick), son menzilde görülme, hazır (0/1), bekleme bitişi}. */
		final Map<Integer, long[]> kalp = new HashMap<>();
	}

	/** Buz Eldiveni'nin buz alanı. */
	private record BuzAlani(UUID kaynak, ServerLevel level, Vec3 merkez, double yaricap, long bitis, double oran) {}

	private static final Map<UUID, Durum> DURUMLAR = new HashMap<>();
	private static final List<BuzAlani> BUZ_ALANLARI = new ArrayList<>();
	/** Çıkarma Ekibi: minyon varlık kimliği → {zırh/BD bonusu, bitiş tick'i}. */
	private static final Map<Integer, double[]> MINYON_DIRENCI = new HashMap<>();

	private EsyaPasifleriDovuscu() {}

	public static Durum durum(ServerPlayer p) {
		return DURUMLAR.computeIfAbsent(p.getUUID(), u -> new Durum());
	}

	public static void sifirla() {
		DURUMLAR.clear();
		BUZ_ALANLARI.clear();
		MINYON_DIRENCI.clear();
	}

	/** Şampiyon değişti / bırakıldı: ondan kaynaklanan buz alanlarını siler. */
	static void oyuncuTemizle(UUID oyuncu) {
		BUZ_ALANLARI.removeIf(b -> b.kaynak.equals(oyuncu));
	}

	private static Pasif pasif(LivingEntity e, String tip) {
		return EsyaPasifleri.pasif(e, tip);
	}

	private static boolean sampiyon(LivingEntity e) {
		return EsyaPasifleri.sampiyon(e);
	}

	private static double lol(LivingEntity hedef, float kayip) {
		return Hasar.lolOlcekli(hedef) ? kayip : kayip * Hasar.VANILLA_OLCEK;
	}

	/** Can çalma (normal vuruş can çalması) bu ek hasara da işler (Obur Balta, Dev Kalbi, Kalyon Kıran). */
	private static void canCal(ServerPlayer p, Statlar st, LivingEntity hedef, float kayip) {
		if (kayip <= 0 || hedef instanceof Yapi || st.bonus("canCalma") <= 0) return;
		Destek.iyilestir(p, (float) (lol(hedef, kayip) * st.bonus("canCalma")), false);
	}

	// --- Kurulum (EsyaPasifleri.guncelle / statlariTemizle) --------------------------------------------------------

	/** Eşyalar değişti: artık olmayan pasiflerin bonusları kalkar, eşyaya bağlı yükler (Dev Kalbi, Katliam) silinir. */
	static void guncelle(ServerPlayer p, Statlar st) {
		// TAHMİN: LoL'de eşya satılınca yükleri gider (wiki yazmıyor; Şan gibi eşyaya bağlı sayıldı)
		if (pasif(p, "kalpCeligi") == null) KaliciYuk.ayarla(p, KALP, 0);
		Pasif k = pasif(p, "katliam");
		if (k == null) KaliciYuk.ayarla(p, KATLIAM, 0);
		else KaliciYuk.ayarla(p, KATLIAM, Math.min(k.d("enFazla"), KaliciYuk.al(p, KATLIAM)));
		if (pasif(p, "dogaGucu") == null) {
			Durum d = DURUMLAR.get(p.getUUID());
			if (d != null) d.dogaYuk = 0;
		}
		if (st != null) statGuncelle(p, st);
	}

	/** Maç başı/sonu: bu sınıfın stat bonusları kalkar. */
	static void statlariTemizle(Statlar st) {
		for (String s : new String[] {"ad"}) st.kaliciAyarla(s, "zorbalik", 0);
		st.kaliciAyarla("can", "kalpCeligi", 0);
		st.kaliciAyarla("can", "warmog", 0);
		st.kaliciAyarla("can", "kisHusu", 0);
		st.kaliciAyarla("tumCanCalma", "katliam", 0);
		st.kaliciAyarla("temelYetenekHizi", "temelHiz", 0);
		st.kaliciAyarla("buyuDirenci", "dogaGucu", 0);
		st.kaliciAyarla("hareket", "dogaGucu", 0);
		for (String k : new String[] {"asiriYukHiz", "asiriYukHareket", "hidraHiz"}) st.geciciKaldir(k);
	}

	/** Statlara bağlı pasifler (eşya değişince ve tick'te): Zorbalık, Yaşam Zırhı Canlılığı, Kış Huşusu, Dev Kalbi, Katliam, Ejder Gücü. */
	private static void statGuncelle(ServerPlayer p, Statlar st) {
		Durum d = durum(p);
		Pasif z = pasif(p, "zorbalik");
		double zorbalik = 0;
		if (z != null) {
			double eksik = 1 - p.getHealth() / Math.max(1, p.getMaxHealth());
			double hesap = z.d("eksikCanAd") * Math.min(1, eksik / z.d("eksikCanEsigi")) * (st.ad() - d.zorbalikHesap);
			d.zorbalikHesap = hesap;
			zorbalik = z.d("bonusCanAdOrani") * st.bonusCan() + hesap;
		} else d.zorbalikHesap = 0;
		st.kaliciAyarla("ad", "zorbalik", zorbalik);
		Pasif w = pasif(p, "warmogCanliligi");
		st.kaliciAyarla("can", "warmog", w == null ? 0 : w.d("esyaCanOrani") * esyaCani(p));
		Pasif kh = pasif(p, "kisHusu");
		st.kaliciAyarla("can", "kisHusu", kh == null ? 0 : kh.d("bonusManaCanOrani") * Math.max(0, st.bonus("mana")));
		st.kaliciAyarla("can", "kalpCeligi", pasif(p, "kalpCeligi") == null ? 0 : KaliciYuk.al(p, KALP));
		Pasif k = pasif(p, "katliam");
		st.kaliciAyarla("tumCanCalma", "katliam", k == null ? 0 : k.d("yukBasi") * KaliciYuk.al(p, KATLIAM));
		Pasif t = pasif(p, "temelHiz");
		st.kaliciAyarla("temelYetenekHizi", "temelHiz", t == null ? 0 : t.d("miktar"));
		if (pasif(p, "dogaGucu") == null) { // Sarsılmaz'ın bonusu oyuncu tick'inde; eşya gidince burada kalkar
			st.kaliciAyarla("buyuDirenci", "dogaGucu", 0);
			st.kaliciAyarla("hareket", "dogaGucu", 0);
		}
	}

	/** Eşyaların statlarından gelen can (LoL "item health": eşya pasiflerinin ve süreli etkilerin canı sayılmaz). */
	static double esyaCani(ServerPlayer p) {
		com.kuzencraft.sampiyonlar.mac.Mac.Istatistik s = com.kuzencraft.sampiyonlar.mac.Mac.istatistik(p);
		if (s == null) return 0;
		double t = 0;
		for (int i = 0; i < com.kuzencraft.sampiyonlar.mac.Dukkan.yuvaSayisi(s) && i < s.esyalar.size(); i++) {
			JsonObject e = LolVeri.esya(s.esyalar.get(i));
			if (e == null) continue;
			JsonElement c = e.getAsJsonObject("statlar").get("can");
			if (c != null) t += c.getAsDouble();
		}
		return t;
	}

	// --- Hasar hattı ----------------------------------------------------------------------------------------------

	/**
	 * Çıkan hasar çarpanı ({@code Hasar.ver}, direnç sonrası): Odak (Ejder Mızrağı: yetenek ve ek hasarı yük başına %3) ve Bozgun
	 * (Derinlik Maskesi: maske sahibine 700 birimdeki rakip şampiyonlar her kaynaktan %12 fazla büyü hasarı alır).
	 */
	public static double cikisCarpani(ServerPlayer kaynak, LivingEntity hedef, Hasar.Tur tur, boolean otomatik, boolean proc) {
		double c = 1;
		Pasif o = pasif(kaynak, "odak");
		if (o != null && !otomatik && hedef != kaynak) {
			Durum d = DURUMLAR.get(kaynak.getUUID());
			if (d != null && d.odakYuk > 0 && kaynak.level().getGameTime() < d.odakBitis) c *= 1 + o.d("yuzde") * d.odakYuk;
		}
		if (tur == Hasar.Tur.BUYU && sampiyon(hedef)) {
			double u = ucurumOrani(hedef);
			if (u > 0) c *= 1 + u;
		}
		return c;
	}

	private static double ucurumOrani(LivingEntity hedef) {
		if (hedef.level().getServer() == null) return 0;
		for (ServerPlayer s : hedef.level().getServer().getPlayerList().getPlayers()) {
			Pasif x = pasif(s, "ucurum");
			if (x == null || s == hedef || !com.kuzencraft.sampiyonlar.mac.Mac.canliMi(s) || s.level() != hedef.level() || !KitleKontrol.dusmanMi(s, hedef)) continue;
			if (s.distanceTo(hedef) <= LolVeri.blok(x.d("yaricap"))) return x.d("oran");
		}
		return 0;
	}

	/** Bir şampiyon hasar verdi ({@link EsyaPasifleri#hasarVerildi}): Odak yükü, Karanlık Ay, Sarsılmaz yenilemesi. */
	static void hasarVerildi(ServerPlayer kaynak, LivingEntity hedef, float kayip, Hasar.Tur tur, boolean otomatik, boolean proc) {
		if (kayip <= 0 || hedef == kaynak || EsyaPasifleri.pasifler(kaynak).isEmpty()) return;
		if (hedef.isAlive() ? !KitleKontrol.dusmanMi(kaynak, hedef) : kaynak.isAlliedTo(hedef)) return;
		Statlar st = Hasar.statlar(kaynak);
		if (st == null) return;
		long simdi = kaynak.level().getGameTime();
		Pasif o = pasif(kaynak, "odak");
		// Odak: yetenek hasarı (ek hasar değil) yük verir; bir atış saniyede en çok bir yük (wiki Spear of Shojin V14.20)
		if (o != null && !otomatik && !proc && !(hedef instanceof Yapi)) {
			Durum d = durum(kaynak);
			if (simdi >= d.odakKilit) {
				d.odakYuk = simdi < d.odakBitis ? Math.min((int) o.d("enFazla"), d.odakYuk + 1) : 1;
				d.odakBitis = simdi + o.tick("sure");
				d.odakKilit = simdi + o.tick("kilit");
			}
		}
		Pasif ay = pasif(kaynak, "ayYukselisi");
		if (ay != null && !proc && sampiyon(hedef)) ayYukselisi(kaynak, st, hedef, ay, simdi);
		Pasif doga = pasif(kaynak, "dogaGucu");
		if (doga != null && sampiyon(hedef)) {
			Durum d = durum(kaynak);
			if (d.dogaYuk > 0) d.dogaBitis = simdi + doga.tick("sure"); // senin hasarın da yükleri tazeler
		}
	}

	/** Ay Yükselişi (Karanlık Ay): aynı şampiyona 2 sn içinde iki ayrı isabet (vuruş ya da yetenek) → %can fiziksel + kalkan. */
	private static void ayYukselisi(ServerPlayer p, Statlar st, LivingEntity hedef, Pasif x, long simdi) {
		Durum d = durum(p);
		if (simdi < d.ayHazir) return;
		Long once = d.ayIsabet.get(hedef.getId());
		if (once == null || once == simdi || simdi - once > x.tick("pencere")) {
			if (once == null || once != simdi) d.ayIsabet.put(hedef.getId(), simdi); // aynı tick'teki ikinci hasar ayrı isabet değil
			return;
		}
		d.ayIsabet.clear();
		d.ayHazir = simdi + x.tick("bekleme");
		boolean yakin = EsyaPasifleri.yakin(st);
		double h = x.d("maxCanOrani") * (yakin ? 1 : x.d("uzakCanCarpani")) * Hasar.lolCan(hedef, hedef.getMaxHealth());
		Hasar.procHasar(p, hedef, h, Hasar.Tur.FIZIKSEL);
		double kalkan = (x.d("kalkanSabit") + x.d("bonusAdOrani") * st.bonusAd()) * (yakin ? 1 : x.d("uzakKalkanCarpani"));
		Destek.kalkan(p, (float) kalkan, x.tick("kalkanSure"), "ayYukselisi");
		p.level().sendParticles(ParticleTypes.END_ROD, hedef.getX(), hedef.getY(1.0), hedef.getZ(), 14, 0.3, 0.5, 0.3, 0.05);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 0.7F);
	}

	/** Bir şampiyon oyuncu hasar aldı ({@link EsyaPasifleri#hasarAlindi}): Yaşam Zırhı sayaçları, Sarsılmaz yükü. */
	static void hasarAlindi(ServerPlayer hedef, LivingEntity saldiran, float kayip, Hasar.Tur tur) {
		if (kayip <= 0 || EsyaPasifleri.pasifler(hedef).isEmpty()) return;
		long simdi = hedef.level().getGameTime();
		boolean samp = saldiran != null && saldiran != hedef && sampiyon(saldiran);
		Durum d = durum(hedef);
		if (samp) d.sonSampiyonHasari = simdi;
		else d.sonDigerHasar = simdi;
		Pasif x = pasif(hedef, "dogaGucu");
		if (x != null && samp) {
			if (tur == Hasar.Tur.BUYU && simdi >= d.dogaKilit) {
				dogaYukle(hedef, d, x, 1, simdi);
				d.dogaKilit = simdi + x.tick("kilit");
			} else if (d.dogaYuk > 0) d.dogaBitis = simdi + x.tick("sure");
		}
	}

	private static void dogaYukle(ServerPlayer p, Durum d, Pasif x, int yuk, long simdi) {
		boolean doluydu = d.dogaYuk >= x.d("enFazla");
		d.dogaYuk = (int) Math.min(x.d("enFazla"), (simdi < d.dogaBitis ? d.dogaYuk : 0) + yuk);
		d.dogaBitis = simdi + x.tick("sure");
		if (!doluydu && d.dogaYuk >= x.d("enFazla")) {
			p.level().sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY(1.0), p.getZ(), 12, 0.4, 0.6, 0.4, 0);
		}
	}

	/** Kitle kontrol uygulandı ({@code KitleKontrol.kkBildir}): Sarsılmaz (hareketsizleştirilen sahip), Ebedî Kış (uygulayan sahip). */
	public static void kitleKontrol(LivingEntity e, Entity kaynak, int tick, boolean hareketsiz) {
		if (tick <= 0) return;
		ServerPlayer uygulayan = kaynak instanceof ServerPlayer sp ? sp : Runler.baglamdaki();
		if (hareketsiz && e instanceof ServerPlayer p && uygulayan != null && uygulayan != p && sampiyon(uygulayan)) {
			Pasif x = pasif(p, "dogaGucu");
			if (x != null) dogaYukle(p, durum(p), x, (int) x.d("hareketsizYuk"), p.level().getGameTime());
		}
		if (uygulayan == null || uygulayan == e || !sampiyon(e) || !KitleKontrol.dusmanMi(uygulayan, e)) return;
		Pasif x = pasif(uygulayan, "ebedilik");
		Statlar st = Hasar.statlar(uygulayan);
		if (x == null || st == null || !hareketsiz && !EsyaPasifleri.yakin(st)) return; // yavaşlatma yalnız yakın dövüşte
		Durum d = durum(uygulayan);
		long simdi = uygulayan.level().getGameTime();
		if (simdi < d.ebediHazir) return;
		d.ebediHazir = simdi + x.tick("bekleme");
		double kalkan = x.d("sabit") + x.d("manaOrani") * st.mana;
		int rakip = 0;
		for (LivingEntity r : KitleKontrol.alandakiDusmanlar(uygulayan, uygulayan.position(), LolVeri.blok(x.d("cokluYaricap")), 6)) if (sampiyon(r)) rakip++;
		if (rakip > 1) kalkan *= 1 + x.d("cokluEk");
		Destek.kalkan(uygulayan, (float) kalkan, x.tick("kalkanSure"), "ebedilik");
		uygulayan.level().sendParticles(ParticleTypes.SNOWFLAKE, uygulayan.getX(), uygulayan.getY(1.0), uygulayan.getZ(), 16, 0.4, 0.6, 0.4, 0.02);
	}

	// --- Normal vuruş ------------------------------------------------------------------------------------------

	/**
	 * Normal vuruş isabeti ({@link EsyaPasifleri#isabetEtkileri}, yapılar da gelir): Kaptan (Kalyon Kıran: her vuruş yük, 5. vuruş
	 * şampiyona/epik canavara/yapıya ek hasar) ve Dev Yutumu (Dev Kalbi: dolan hedefe güçlü vuruş).
	 */
	static void isabet(ServerPlayer p, LivingEntity hedef, boolean vurus) {
		if (!vurus || !hedef.isAlive()) return;
		Statlar st = Hasar.statlar(p);
		if (st == null || EsyaPasifleri.pasifler(p).isEmpty()) return;
		long simdi = p.level().getGameTime();
		Pasif k = pasif(p, "kaptan");
		if (k != null) kaptan(p, st, hedef, k, simdi);
		Pasif kc = pasif(p, "kalpCeligi");
		if (kc != null && sampiyon(hedef)) kalpVurusu(p, st, hedef, kc, simdi);
	}

	private static void kaptan(ServerPlayer p, Statlar st, LivingEntity hedef, Pasif x, long simdi) {
		Durum d = durum(p);
		if (simdi > d.kaptanBitis) d.kaptanYuk = 0;
		int sinir = (int) x.d("vurus") - 1; // tooltip "4 yük": 5. vuruş harcar
		boolean uygun = sampiyon(hedef) || KaliciYuk.epik(hedef) || hedef instanceof Yapi;
		if (d.kaptanYuk < sinir || !uygun) {
			d.kaptanYuk = Math.min(sinir, d.kaptanYuk + 1);
			d.kaptanBitis = simdi + x.tick("yukSure");
			return;
		}
		d.kaptanYuk = 0;
		boolean yapi = hedef instanceof Yapi;
		double carpan = EsyaPasifleri.yakin(st) ? 1 : x.d("uzakCarpani");
		double h = carpan * (yapi ? x.d("yapiTemelAdOrani") * st.temelAd() + x.d("yapiMaxCanOrani") * p.getMaxHealth()
				: x.d("temelAdOrani") * st.temelAd() + x.d("maxCanOrani") * p.getMaxHealth());
		if (hedef instanceof com.kuzencraft.sampiyonlar.mac.VadiYapisi y) {
			Hasar.proc(() -> com.kuzencraft.sampiyonlar.mac.VadiYapisi.yetenekHasari(p, y, h, Hasar.Tur.FIZIKSEL));
		} else if (yapi) {
			Hasar.proc(() -> Hasar.ver(p, hedef, h, Hasar.Tur.FIZIKSEL, true)); // Nexus normal vuruş hasarı ister
		} else {
			canCal(p, st, hedef, Hasar.procHasar(p, hedef, h, Hasar.Tur.FIZIKSEL));
		}
		p.level().sendParticles(ParticleTypes.EXPLOSION, hedef.getX(), hedef.getY(0.5), hedef.getZ(), 1, 0, 0, 0, 0);
		p.level().playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5F, 0.6F);
	}

	private static void kalpVurusu(ServerPlayer p, Statlar st, LivingEntity hedef, Pasif x, long simdi) {
		long[] k = durum(p).kalp.get(hedef.getId());
		if (k == null || k[2] == 0) return;
		k[2] = 0;
		k[0] = 0;
		k[3] = simdi + x.tick("hedefBekleme");
		double h = x.d("sabit") + x.d("maxCanOrani") * p.getMaxHealth();
		canCal(p, st, hedef, Hasar.procHasar(p, hedef, h, Hasar.Tur.FIZIKSEL));
		KaliciYuk.ekle(p, KALP, h * x.d("kaliciOran"));
		statGuncelle(p, st);
		StatMotoru.uygula(p, st);
		p.level().sendParticles(ParticleTypes.HEART, hedef.getX(), hedef.getY(1.0), hedef.getZ(), 6, 0.4, 0.4, 0.4, 0);
		p.level().playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.0F, 1.0F);
	}

	/** Dev Kalbi: bu hedefe güçlü vuruş hazır mı (testler)? */
	public static boolean kalpHazir(ServerPlayer p, LivingEntity hedef) {
		Durum d = DURUMLAR.get(p.getUUID());
		long[] k = d == null ? null : d.kalp.get(hedef.getId());
		return k != null && k[2] == 1;
	}

	/**
	 * Obur Balta'nın Yarması ({@code kanliYarma}; {@link EsyaPasifleriFiziksel}'deki {@code yarma} ile aynı, can çalma da işler):
	 * hedefin çevresindeki öbür düşmanlara SG'nin %40'ı (uzak %20). Proc içinde çağrılır ({@link EsyaPasifleri#isabetEtkileri}).
	 */
	static void yarma(ServerPlayer p, Statlar st, LivingEntity hedef, Pasif x) {
		if (!"kanliYarma".equals(x.tip())) return;
		double h = (EsyaPasifleri.yakin(st) ? x.d("adYakin") : x.d("adUzak")) * st.ad();
		List<LivingEntity> l = new ArrayList<>();
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, hedef.position(), LolVeri.blok(x.d("yaricap")), 3)) {
			if (e != hedef && !(e instanceof Yapi)) l.add(e);
		}
		l.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(hedef)));
		for (int i = 0; i < l.size() && i < x.d("enFazla"); i++) canCal(p, st, l.get(i), Hasar.procHasar(p, l.get(i), h, Hasar.Tur.FIZIKSEL));
	}

	/** Büyü Kılıcı'nın eki (Buz Eldiveni): güçlü vuruş hedefin çevresinde yavaşlatan buz alanı bırakır. */
	static void buyuKiliciEk(ServerPlayer p, Statlar st, LivingEntity hedef, Pasif x) {
		if (x.d("alanYaricap") <= 0) return;
		double oran = EsyaPasifleri.yakin(st) ? x.d("yavaslatmaYakin") : x.d("yavaslatmaUzak");
		BUZ_ALANLARI.add(new BuzAlani(p.getUUID(), p.level(), hedef.position(), LolVeri.blok(x.d("alanYaricap")),
				p.level().getGameTime() + x.tick("alanSure"), oran));
		buzAlaniUygula(p, BUZ_ALANLARI.get(BUZ_ALANLARI.size() - 1));
	}

	private static void buzAlaniUygula(ServerPlayer p, BuzAlani a) {
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, a.merkez, a.yaricap, 3)) {
			if (!(e instanceof Yapi)) KitleKontrol.yavaslat(e, 12, a.oran);
		}
	}

	/** Bekleyen buz alanı sayısı (testler). */
	public static int buzAlaniSayisi() {
		return BUZ_ALANLARI.size();
	}

	// --- Yetenek / katılım ------------------------------------------------------------------------------------

	/** Yetenek kullanıldı ({@link EsyaPasifleri#yetenekKullanildi}): Aşırı Yük (Deney Zırhı, ulti). */
	static void yetenekKullanildi(ServerPlayer p, int slot) {
		if (slot != 3) return;
		Pasif x = pasif(p, "asiriYuk");
		Statlar st = Hasar.statlar(p);
		if (x == null || st == null) return;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (simdi < d.asiriHazir) return;
		d.asiriHazir = simdi + x.tick("bekleme");
		boolean yakin = EsyaPasifleri.yakin(st);
		st.geciciEkle("saldiriHizi", "asiriYukHiz", yakin ? x.d("saldiriHiziYakin") : x.d("saldiriHiziUzak"), x.tick("sure"), simdi);
		st.geciciEkle("hareket", "asiriYukHareket", yakin ? x.d("hareketYakin") : x.d("hareketUzak"), x.tick("sure"), simdi);
		p.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY(1.0), p.getZ(), 20, 0.4, 0.6, 0.4, 0.1);
	}

	/**
	 * Bir birim öldü, {@code once} tick önce ona hasar vermiştin ({@code champion.Katilim}): Katliam (Obur Çizmeler: şampiyon
	 * katılımı yük), Issızlık (Hayalet Alev: öldürdüğün birimin çevresine, şampiyon katılımında 3 sn penceresiyle daha büyük alan).
	 */
	public static void katilim(ServerPlayer p, LivingEntity olen, int once, boolean olduren) {
		if (olen == p || EsyaPasifleri.pasifler(p).isEmpty()) return;
		Statlar st = Hasar.statlar(p);
		if (st == null) return;
		boolean samp = sampiyon(olen);
		Pasif k = pasif(p, "katliam");
		if (k != null && samp && !p.isAlliedTo(olen)) {
			KaliciYuk.ayarla(p, KATLIAM, Math.min(k.d("enFazla"), KaliciYuk.al(p, KATLIAM) + 1));
			statGuncelle(p, st);
		}
		Pasif x = pasif(p, "issizlik");
		Pasif yakma = pasif(p, "yakma");
		if (x == null || yakma == null || p.isAlliedTo(olen)) return;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (samp ? once > x.tick("sampiyonPencere") : !olduren || simdi < d.issizHazir) return;
		if (!samp) d.issizHazir = simdi + x.tick("bekleme");
		double tik = yakma.d("sabit") + yakma.d("bonusCanOrani") * st.bonusCan();
		double h = tik * (samp ? x.d("sampiyonCarpani") : x.d("carpan"));
		double r = LolVeri.blok(samp ? x.d("sampiyonYaricap") : x.d("yaricap"));
		Vec3 m = olen.position();
		Hasar.proc(() -> {
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, m, r, 3)) if (e != olen && !(e instanceof Yapi)) Hasar.procHasar(p, e, h, Hasar.Tur.BUYU);
		});
		((ServerLevel) p.level()).sendParticles(ParticleTypes.SOUL_FIRE_FLAME, m.x, m.y + 0.5, m.z, 30, r * 0.4, 0.3, r * 0.4, 0.02);
	}

	// --- Minyonlar (Çıkarma Ekibi) --------------------------------------------------------------------------------

	/** {@code Minyon.zirh()/buyuDirenci()}: Çıkarma Ekibi'nin verdiği ek direnç (yoksa 0). */
	public static double minyonDirenci(LivingEntity m) {
		if (MINYON_DIRENCI.isEmpty()) return 0;
		double[] v = MINYON_DIRENCI.get(m.getId());
		return v == null || v[1] < m.level().getGameTime() ? 0 : v[0];
	}

	private static void cikarmaEkibi(ServerPlayer p, Statlar st, Pasif x, long simdi) {
		double bonus = x.d("direnc") + x.d("seviyeBasi") * Math.max(0, st.seviye - x.d("artisBaslangic") + 1);
		if (!EsyaPasifleri.yakin(st)) bonus *= x.d("uzakCarpani");
		double r = LolVeri.blok(x.d("yaricap"));
		// Dost minyonlar (KitleKontrol.alandakiDostlar minyonları saymaz: LoL'de destek etkileri minyona gitmez)
		for (com.kuzencraft.sampiyonlar.mac.Minyon m : p.level().getEntitiesOfClass(com.kuzencraft.sampiyonlar.mac.Minyon.class,
				p.getBoundingBox().inflate(r, 4, r), m -> m.isAlive() && p.isAlliedTo(m) && m.distanceTo(p) <= r)) {
			if (m.tur() != com.kuzencraft.sampiyonlar.mac.Minyon.Tur.KUSATMA && m.tur() != com.kuzencraft.sampiyonlar.mac.Minyon.Tur.SUPER) continue;
			double[] eski = MINYON_DIRENCI.get(m.getId());
			// İki Kalyon Kıran üst üste binmez: en büyüğü
			if (eski != null && eski[1] >= simdi && eski[0] > bonus) continue;
			MINYON_DIRENCI.put(m.getId(), new double[] {bonus, simdi + 30});
		}
	}

	// --- Tick -------------------------------------------------------------------------------------------------

	static void tick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (EsyaPasifleri.pasifler(p).isEmpty()) continue;
			com.kuzencraft.sampiyonlar.champion.HataKalkani.calistir("dövüşçü eşyaları (" + p.getScoreboardName() + ")", () -> oyuncuTick(p));
		}
		if (!BUZ_ALANLARI.isEmpty()) {
			for (Iterator<BuzAlani> it = BUZ_ALANLARI.iterator(); it.hasNext();) {
				BuzAlani a = it.next();
				ServerPlayer p = server.getPlayerList().getPlayer(a.kaynak);
				long simdi = a.level.getGameTime();
				if (p == null || simdi > a.bitis) {
					it.remove();
					continue;
				}
				if (simdi % 5 == 0) buzAlaniUygula(p, a);
				if (simdi % 3 == 0) {
					for (int i = 0; i < 10; i++) {
						double t = i * Math.PI / 5;
						a.level.sendParticles(ParticleTypes.SNOWFLAKE, a.merkez.x + Math.cos(t) * a.yaricap, a.merkez.y + 0.15,
								a.merkez.z + Math.sin(t) * a.yaricap, 1, 0, 0.02, 0, 0);
					}
				}
			}
		}
		if (!MINYON_DIRENCI.isEmpty() && server.getTickCount() % 100 == 0) {
			long simdi = server.overworld().getGameTime();
			MINYON_DIRENCI.values().removeIf(v -> v[1] < simdi - 100);
		}
	}

	private static void oyuncuTick(ServerPlayer p) {
		Statlar st = Hasar.statlar(p);
		if (st == null || !p.isAlive() || p.isSpectator()) return;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (simdi % 5 == 0) statGuncelle(p, st);
		for (Pasif x : EsyaPasifleri.pasifler(p)) {
			switch (x.tip()) {
				case "kalpCeligi" -> {
					if (simdi % 10 == 0) kalpTick(p, d, x, simdi);
					if (simdi % 20 == 0) {
						double boyut = Math.min(x.d("boyutSiniri"), x.d("boyutBin") * st.maxCan() / 1000.0);
						if (boyut > 0) GeciciOznitelik.ekle(p, Attributes.SCALE, com.kuzencraft.sampiyonlar.Sampiyonlar.id("kalp_celigi"), boyut,
								AttributeModifier.Operation.ADD_MULTIPLIED_BASE, 30);
					}
				}
				case "warmogKalbi" -> {
					if (simdi % Math.max(1, x.tick("aralik")) != 0 || st.bonusCan() < x.d("bonusCanEsigi")) break;
					if (simdi - d.sonSampiyonHasari < x.tick("sampiyonSure") || simdi - d.sonDigerHasar < x.tick("digerSure")) break;
					if (p.getHealth() >= p.getMaxHealth()) break;
					Destek.iyilestir(p, (float) (x.d("maxCanOrani") * p.getMaxHealth()), false);
					if (simdi % 20 == 0) p.level().sendParticles(ParticleTypes.HEART, p.getX(), p.getY(1.2), p.getZ(), 1, 0.3, 0.3, 0.3, 0);
				}
				case "dogaGucu" -> {
					if (d.dogaYuk > 0 && simdi >= d.dogaBitis) d.dogaYuk = 0;
					boolean dolu = d.dogaYuk >= x.d("enFazla");
					st.kaliciAyarla("buyuDirenci", "dogaGucu", dolu ? x.d("buyuDirenci") : 0);
					st.kaliciAyarla("hareket", "dogaGucu", dolu ? x.d("hareket") : 0);
				}
				case "cikarmaEkibi" -> {
					if (simdi % 10 == 0) cikarmaEkibi(p, st, x, simdi);
				}
				default -> {}
			}
		}
		if (d.odakYuk > 0 && simdi >= d.odakBitis) d.odakYuk = 0;
		if (simdi < d.hizBitis) { // Sarsıntı Baltası: hız doğrusal azalır
			double kalan = d.hizToplam * (d.hizBitis - simdi) / (double) Math.max(1, d.hizBitis - d.hizBaslangic);
			st.geciciEkle("hareket", "hidraHiz", kalan, 2, simdi);
		}
	}

	/** Dev Yutumu dolumu: 700 birimdeki her rakip şampiyon için 0,5 sn'de bir tık; 3 sn'de dolar, 5 sn menzil dışında kalınca sıfırlanır. */
	private static void kalpTick(ServerPlayer p, Durum d, Pasif x, long simdi) {
		double r = LolVeri.blok(x.d("menzil"));
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, p.position(), r, 6)) {
			if (!sampiyon(e) || e.distanceTo(p) > r) continue;
			long[] k = d.kalp.computeIfAbsent(e.getId(), i -> new long[4]);
			if (simdi < k[3]) continue; // hedef başına bekleme
			k[1] = simdi;
			if (k[2] == 1) continue;
			k[0] += 10;
			if (k[0] >= x.tick("dolumSure")) {
				k[2] = 1;
				p.level().sendParticles(new DustParticleOptions(0xC02030, 1.4F), e.getX(), e.getY(1.1), e.getZ(), 10, 0.3, 0.4, 0.3, 0);
			}
		}
		d.kalp.values().removeIf(k -> simdi >= k[3] && simdi - k[1] > x.tick("unutmaSure"));
	}

	// --- Yeniden Doğuş (Diriliş Kılıcı) ----------------------------------------------------------------------------

	/**
	 * Ölüm erteleyici ({@link com.kuzencraft.sampiyonlar.champion.OlumErteleme}): Yeniden Doğuş hazırsa ölüm olmaz; oyuncu
	 * {@code sure} sn durağan kalır (hasar almaz, hareket edemez: Kum Saati'nin durağanlığı), sonra temel canının %50'si ve
	 * manası geri gelir. Öldüren katılım almaz (LoL: ölüm olmadı).
	 */
	private static boolean dirilis(LivingEntity e, net.minecraft.world.damagesource.DamageSource kaynak) {
		if (!(e instanceof ServerPlayer p)) return false;
		Pasif x = pasif(p, "dirilis");
		Statlar st = Hasar.statlar(p);
		if (x == null || st == null) return false;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (simdi < d.dirilisHazir) return false;
		d.dirilisHazir = simdi + x.tick("bekleme");
		int sure = Math.max(1, x.tick("sure"));
		p.setHealth(1);
		EsyaPasifleri.durum(p).durgunBitis = simdi + sure;
		KitleKontrol.durgunlastir(p, sure);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8F, 1.2F);
		com.kuzencraft.sampiyonlar.champion.Zamanlayici.sonra(p, sure, () -> {
			if (!p.isAlive()) return;
			p.setHealth((float) Math.max(1, x.d("temelCanOrani") * (st.maxCan() - st.bonusCan())));
			st.mana = Math.min(st.maxMana(), Math.max(st.mana, x.d("manaOrani") * st.maxMana()));
			p.level().sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY(1.0), p.getZ(), 30, 0.4, 0.8, 0.4, 0.3);
		});
		return true;
	}

	// --- Etkinler ------------------------------------------------------------------------------------------------

	/** Bu sınıftaki etkin tipleri ({@link EsyaPasifleri#kullan}). @return hata ya da null */
	static String kullan(ServerPlayer p, JsonObject a, long simdi) {
		Statlar st = Hasar.statlar(p);
		if (st == null || !"hidraDalgasi".equals(a.get("tip").getAsString())) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.esya_mesaj.aktif_yok");
		ServerLevel level = p.level();
		Vec3 bakis = new Vec3(p.getLookAngle().x, 0, p.getLookAngle().z);
		bakis = bakis.lengthSqr() < 1e-6 ? Vec3.ZERO : bakis.normalize();
		Vec3 merkez = p.position().add(bakis.scale(LolVeri.blok(d(a, "ileri"))));
		double h = d(a, "adOrani") * st.ad();
		boolean canCalmali = a.has("canCalmali") && a.get("canCalmali").getAsBoolean();
		int sampiyonSayisi = 0;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, merkez, LolVeri.blok(d(a, "yaricap")), 3)) {
			if (e instanceof Yapi) continue;
			float kayip = Hasar.yetenek(p, e, h, Hasar.Tur.FIZIKSEL);
			if (canCalmali) canCal(p, st, e, kayip);
			if (d(a, "yavaslatma") > 0) KitleKontrol.yavaslat(e, (int) Math.round(d(a, "yavaslatmaSure") * 20), d(a, "yavaslatma"));
			if (sampiyon(e)) sampiyonSayisi++;
		}
		// Sarsıntı Baltası: isabet eden her şampiyon için azalan hareket hızı
		if (sampiyonSayisi > 0 && d(a, "hizYuk") > 0) {
			Durum d = durum(p);
			d.hizToplam = d(a, "hizYuk") * sampiyonSayisi;
			d.hizBaslangic = simdi;
			d.hizBitis = simdi + Math.max(1, Math.round(d(a, "hizSure") * 20));
			st.geciciEkle("hareket", "hidraHiz", d.hizToplam, 2, simdi);
		}
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, merkez.x, p.getY(0.6), merkez.z, 10, 2.2, 0.2, 2.2, 0);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.7F);
		return null;
	}

	private static double d(JsonObject a, String k) {
		return a.has(k) ? a.get(k).getAsDouble() : 0;
	}

	static {
		com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("EsyaPasifleriDovuscu", EsyaPasifleriDovuscu::sifirla); // sıfırlama defteri
		com.kuzencraft.sampiyonlar.champion.OlumErteleme.ERTELEYICILER.add(EsyaPasifleriDovuscu::dirilis); // Yeniden Doğuş
	}
}
