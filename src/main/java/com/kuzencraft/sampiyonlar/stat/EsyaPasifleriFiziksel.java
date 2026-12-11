package com.kuzencraft.sampiyonlar.stat;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.HataKalkani;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.Pasif;
import java.util.ArrayList;
import java.util.Comparator;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Fiziksel eşyaların pasifleri ve etkinleri (M1: Dev Deviren, Ölüm Dansı, Cıva Palası, Kara Ağız, Ölüm Hatırası, Gece Kılıcı,
 * Bitmez Açlık, Büyülü Dürbün, Titan Baltası ve ara eşyaları). {@link EsyaPasifleri}'nin kancalarından tek satırla çağrılır;
 * pasifler aynı {@link Pasif} listesinden gelir (json {@code "pasifler"} tipleri), bütün sayılar json'da. Tipler:
 * <ul>
 *   <li>{@code devAvcisi} (Devlerin Düşüşü): şampiyona bonus canına göre %15'e kadar fazla hasar — {@link #cikisCarpani}.</li>
 *   <li>{@code buyutme} (Büyütme): normal vuruş uzaklığa göre %10'a kadar fazla — {@link #cikisCarpani}.</li>
 *   <li>{@code buyuHayatCizgisi} (Büyü Yutan, Kara Ağız): büyü hasarı canı %30'un altına indirecekse yalnız büyü emen kalkan
 *       (+ Kara Ağız'da savaş boyu her şeyden can çalma) — {@link #buyuHayatCizgisi}. Bekleme öbür Hayat Çizgisi'yle ortak.</li>
 *   <li>{@code aciyiYokSay} / {@code meydanOkuma} (Ölüm Dansı): alınan hasarın bir kısmı 3 sn'ye yayılır; katılımda silinir ve
 *       iyileşir — {@link #aciyiErtele}, {@link #katilim}.</li>
 *   <li>{@code agirYara} (Cellat Çağrısı, Ölüm Hatırası): şampiyona fiziksel hasar iyileşmeyi azaltır — {@link #hasarVerildi}.</li>
 *   <li>{@code buyuSavar} (Gece Kılıcı'nın Bozma'sı): sonraki düşman yeteneğini (hasar + kitle kontrol) engeller —
 *       {@link #bozmaEngeller}, {@link #bozmaKk}.</li>
 *   <li>{@code kitlik} / {@code ziyafet} (Bitmez Açlık), {@code gizemliNisan} (Büyülü Dürbün).</li>
 *   <li>{@code yarma} (Hilal Baltası), {@code titanYarma} (Titan Baltası) — {@link #isabet}.</li>
 *   <li>Etkinler ({@link #kullan}): {@code civa} (arınma), {@code hilal}, {@code titanHilal}.</li>
 * </ul>
 */
public final class EsyaPasifleriFiziksel {
	/** Oyuncu başına durum (testler okuyabilsin diye açık). */
	public static final class Durum {
		/** Büyü Yutan / Kara Ağız'ın yalnız büyü emen kalkanı ve bitişi. */
		public double buyuKalkani;
		public long buyuKalkaniBitis;
		/** Kara Ağız'ın can çalmasının bitişi (savaşta uzar). */
		public long agizBitis;
		/** Bozma: hazır olacağı tick; son engelleme tick'i ve kaynağı (aynı tick'teki hasar/kitle kontrol de engellenir). */
		public long bozmaHazir, bozmaPencere = -100;
		UUID bozmaKaynak;
		/** Titan Hilali: güçlü vuruşun son tick'i (yoksa -1). */
		public long titanBitis = -1;
		/** Meydan Okuma iyileşmesi: parça başı miktar, kalan parça, sonraki tick. */
		public double dansParca;
		public int dansKalan;
		long dansSonraki;
	}

	/** Ölüm Dansı'nın ertelediği hasar: {@code kalan} kez {@code tik} gerçek hasar, {@code aralik} tick arayla. */
	private static final class Kanama {
		final UUID oyuncu;
		final double tik;
		final int aralik;
		int kalan;
		long sonraki;

		Kanama(UUID oyuncu, double tik, int kalan, int aralik, long sonraki) {
			this.oyuncu = oyuncu;
			this.tik = tik;
			this.kalan = kalan;
			this.aralik = aralik;
			this.sonraki = sonraki;
		}
	}

	private static final Map<UUID, Durum> DURUMLAR = new HashMap<>();
	private static final List<Kanama> KANAMALAR = new ArrayList<>();

	private EsyaPasifleriFiziksel() {}

	public static Durum durum(ServerPlayer p) {
		return DURUMLAR.computeIfAbsent(p.getUUID(), u -> new Durum());
	}

	/** Testler: bu oyuncunun bekleyen ertelenmiş (Acıyı Yok Say) hasarı. */
	public static double ertelenen(ServerPlayer p) {
		double t = 0;
		for (Kanama k : KANAMALAR) if (k.oyuncu.equals(p.getUUID())) t += k.tik * k.kalan;
		return t;
	}

	public static void sifirla() {
		DURUMLAR.clear();
		KANAMALAR.clear();
	}

	/** Şampiyon değişti / bırakıldı: ondan kalan Acıyı Yok Say kanamalarını siler. */
	static void oyuncuTemizle(UUID oyuncu) {
		KANAMALAR.removeIf(k -> k.oyuncu.equals(oyuncu));
	}

	/** Şampiyon öldü (izleyiciye geçiş dahil): Ölüm Dansı kanamasını ve bekleyen iyileşmeyi temizler. */
	public static void oldu(ServerPlayer p) {
		UUID id = p.getUUID();
		KANAMALAR.removeIf(k -> k.oyuncu.equals(id));
		Durum d = DURUMLAR.get(id);
		if (d != null) d.dansKalan = 0;
	}

	private static Pasif pasif(LivingEntity e, String tip) {
		return EsyaPasifleri.pasif(e, tip);
	}

	// --- Hasar hattı ----------------------------------------------------------------------------------------

	/**
	 * Çıkan hasar çarpanı: Devlerin Düşüşü (şampiyona, bonus cana göre doğrusal, 1500'de %15), Büyütme (normal vuruş,
	 * kenardan kenara uzaklığa göre doğrusal, 500 birimde %10). @param normalVurus otomatik saldırının kendi hasarı (ek değil)
	 */
	public static double cikisCarpani(ServerPlayer kaynak, LivingEntity hedef, boolean normalVurus) {
		if (EsyaPasifleri.pasifler(kaynak).isEmpty()) return 1;
		double c = 1;
		Pasif dev = pasif(kaynak, "devAvcisi");
		if (dev != null && EsyaPasifleri.sampiyon(hedef)) {
			Statlar hs = Hasar.statlar(hedef);
			double bonus = hs == null ? 0 : Math.max(0, hs.bonusCan());
			c *= 1 + dev.d("enFazla") * Math.min(1, bonus / dev.d("bonusCanSiniri"));
		}
		Pasif b = pasif(kaynak, "buyutme");
		if (b != null && normalVurus) {
			double birim = Math.max(0, kaynak.distanceTo(hedef) - (kaynak.getBbWidth() + hedef.getBbWidth()) / 2) * LolVeri.birimBlok();
			c *= 1 + b.d("enFazla") * Math.min(1, birim / b.d("enUzak"));
		}
		return c;
	}

	/**
	 * Bozma (Gece Kılıcı): düşman şampiyonun yetenek hasarı büyü kalkanına takılır. Kalkan harcanınca aynı tick'te aynı
	 * kaynaktan gelen hasar da engellenir (bir yeteneğin birden çok vuruşu; MC uyarlaması). @return engellendi mi
	 */
	public static boolean bozmaEngeller(LivingEntity hedef, ServerPlayer kaynak) {
		if (!(hedef instanceof ServerPlayer p) || kaynak == hedef) return false;
		Pasif x = pasif(p, "buyuSavar");
		if (x == null || !KitleKontrol.dusmanMi(kaynak, p)) return false;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (d.bozmaPencere == simdi && (d.bozmaKaynak == null || d.bozmaKaynak.equals(kaynak.getUUID()))) return true;
		if (simdi < d.bozmaHazir) return false;
		bozmaHarca(p, d, x, simdi, kaynak.getUUID());
		return true;
	}

	/**
	 * Bozma kitle kontrol için ({@link KitleKontrol#bagisikMi}): kalkan hazırsa kitle kontrolü (bir düşman yeteneği) engeller
	 * ve harcanır; aynı tick'te gelen hasar da engellenir. @return bağışık mı
	 */
	public static boolean bozmaKk(LivingEntity e) {
		if (!(e instanceof ServerPlayer p)) return false;
		Pasif x = pasif(p, "buyuSavar");
		if (x == null) return false;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (d.bozmaPencere == simdi) return true;
		if (simdi < d.bozmaHazir) return false;
		bozmaHarca(p, d, x, simdi, null);
		return true;
	}

	private static void bozmaHarca(ServerPlayer p, Durum d, Pasif x, long simdi, UUID kaynak) {
		d.bozmaHazir = simdi + x.tick("bekleme");
		d.bozmaPencere = simdi;
		d.bozmaKaynak = kaynak;
		p.level().sendParticles(new DustParticleOptions(0x301040, 1.2F), p.getX(), p.getY(0.6), p.getZ(), 14, 0.45, 0.6, 0.45, 0);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.8F, 0.6F);
	}

	/**
	 * Büyü Yutan / Kara Ağız: önce yalnız büyü emen kalkan emer; büyü hasarı canı %30'un altına indirecekse (bekleme öbür Hayat
	 * Çizgisi'yle ortak) kalkan kurulur ve bu hasarı da emer. @param son hedefe gidecek büyü hasarı @return kalan
	 */
	public static double buyuHayatCizgisi(LivingEntity hedef, double son) {
		if (!(hedef instanceof ServerPlayer p) || son <= 0) return son;
		long simdi = p.level().getGameTime();
		Durum d = DURUMLAR.get(p.getUUID());
		if (d != null) son = buyuKalkaniEmer(p, d, son, simdi);
		Pasif x = pasif(p, "buyuHayatCizgisi");
		Statlar st = Hasar.statlar(p);
		if (x == null || st == null || son <= 0) return son;
		EsyaPasifleri.Durum ortak = EsyaPasifleri.durum(p);
		if (simdi < ortak.hayatHazir || p.getHealth() + p.getAbsorptionAmount() - son >= p.getMaxHealth() * x.d("esik")) return son;
		d = durum(p);
		double miktar = x.v().has("kalkanSv1") ? LolVeri.seviyeArasi(x.d("kalkanSv1"), x.d("kalkanSv18"), st.seviye)
				: x.d("kalkan") + x.d("bonusAdOrani") * st.bonusAd();
		if (!EsyaPasifleri.yakin(st)) miktar *= x.d("uzakCarpani");
		d.buyuKalkani = miktar;
		d.buyuKalkaniBitis = simdi + x.tick("sure");
		ortak.hayatHazir = simdi + x.tick("bekleme");
		if (x.d("tumCanCalma") > 0) {
			d.agizBitis = simdi + x.tick("canCalmaSure");
			st.geciciEkle("tumCanCalma", "agiz", x.d("tumCanCalma"), x.tick("canCalmaSure"), simdi);
		}
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.8F, 1.4F);
		return buyuKalkaniEmer(p, d, son, simdi);
	}

	private static double buyuKalkaniEmer(ServerPlayer p, Durum d, double son, long simdi) {
		if (d.buyuKalkani <= 0 || simdi >= d.buyuKalkaniBitis) return son;
		double emilen = Math.min(d.buyuKalkani, son);
		d.buyuKalkani -= emilen;
		p.level().sendParticles(new DustParticleOptions(0x9030E0, 0.9F), p.getX(), p.getY(0.6), p.getZ(), 8, 0.4, 0.5, 0.4, 0);
		return son - emilen;
	}

	/**
	 * Acıyı Yok Say (Ölüm Dansı): fiziksel/büyü hasarının bir kısmı (yakın %30, uzak %10) hemen işlemez, 3 sn boyunca
	 * saniyede üçte biri gerçek hasar olarak gelir (kalkanlar emer). @return hemen işleyecek kısım
	 */
	public static double aciyiErtele(LivingEntity hedef, double son, Hasar.Tur tur) {
		if (tur == Hasar.Tur.GERCEK || son <= 0 || !(hedef instanceof ServerPlayer p)) return son;
		Pasif x = pasif(p, "aciyiYokSay");
		Statlar st = Hasar.statlar(p);
		if (x == null || st == null) return son;
		double ertelenen = son * (EsyaPasifleri.yakin(st) ? x.d("yakin") : x.d("uzak"));
		int aralik = Math.max(1, x.tick("aralik"));
		int parca = Math.max(1, (int) Math.round(x.d("sure") / x.d("aralik")));
		KANAMALAR.add(new Kanama(p.getUUID(), ertelenen / parca, parca, aralik, p.level().getGameTime() + aralik));
		return son - ertelenen;
	}

	/** Bir şampiyon hasar verdi ({@link EsyaPasifleri#hasarVerildi}): Ağır Yara, Kara Ağız'ın savaşta uzayan can çalması. */
	static void hasarVerildi(ServerPlayer kaynak, LivingEntity hedef, Hasar.Tur tur, boolean samp, Statlar st, long simdi) {
		if (!samp || hedef == kaynak) return;
		Pasif yara = pasif(kaynak, "agirYara");
		Statlar hs = Hasar.statlar(hedef);
		if (yara != null && tur == Hasar.Tur.FIZIKSEL && hs != null) {
			hs.geciciEkle("iyilesmeAzaltma", "agirYara", yara.d("oran"), yara.tick("sure"), simdi);
		}
		agizUzat(kaynak, st, simdi);
	}

	/** Bir şampiyon oyuncu hasar aldı ({@link EsyaPasifleri#hasarAlindi}): şampiyondan hasar Bozma'nın beklemesini baştan başlatır. */
	static void hasarAlindi(ServerPlayer hedef, boolean sampiyondan, long simdi) {
		if (!sampiyondan) return;
		Pasif x = pasif(hedef, "buyuSavar");
		Durum d = DURUMLAR.get(hedef.getUUID());
		if (x != null && d != null && simdi < d.bozmaHazir && d.bozmaPencere != simdi) d.bozmaHazir = simdi + x.tick("bekleme");
		Statlar st = Hasar.statlar(hedef);
		if (st != null) agizUzat(hedef, st, simdi);
	}

	/** Kara Ağız: can çalması sürerken şampiyonla hasar alışverişi onu uzatır ("savaş bitene kadar"). */
	private static void agizUzat(ServerPlayer p, Statlar st, long simdi) {
		Durum d = DURUMLAR.get(p.getUUID());
		Pasif x = pasif(p, "buyuHayatCizgisi");
		if (d == null || x == null || simdi >= d.agizBitis || x.d("tumCanCalma") <= 0) return;
		long bitis = Math.max(d.agizBitis, simdi + x.tick("canCalmaUzatma"));
		st.geciciEkle("tumCanCalma", "agiz", x.d("tumCanCalma"), (int) (bitis - simdi), simdi);
		d.agizBitis = bitis;
	}

	// --- Normal vuruş ------------------------------------------------------------------------------------

	/**
	 * İsabet etkileri ({@link EsyaPasifleri#isabetEtkileri}, proc içinde; yapılara gelmez): Yarma (Hilal Baltası: hedefin
	 * çevresine SG'nin %40'ı), Titan Yarması (sahibin en yüksek canının %1'i hedefe, %3'ü arkasındakilere; Titan Hilali'nden
	 * sonraki vuruşta %4 / %9). En çok 10 yan hedef.
	 */
	static void isabet(ServerPlayer p, Statlar st, LivingEntity hedef, List<Pasif> l, boolean vurus, long simdi) {
		for (Pasif x : l) {
			switch (x.tip()) {
				case "yarma" -> {
					double h = (EsyaPasifleri.yakin(st) ? x.d("adYakin") : x.d("adUzak")) * st.ad();
					for (LivingEntity e : yanHedefler(p, hedef, x, false)) Hasar.procHasar(p, e, h, Hasar.Tur.FIZIKSEL);
				}
				case "titanYarma" -> {
					Durum d = durum(p);
					boolean guclu = vurus && d.titanBitis >= simdi;
					if (guclu) {
						d.titanBitis = -1;
						aktifBeklemesi(p, x.esya(), simdi); // bekleme güçlü vuruştan sonra başlar
					}
					double carpan = (EsyaPasifleri.yakin(st) ? 1 : x.d("uzakCarpani")) * p.getMaxHealth();
					Hasar.procHasar(p, hedef, (guclu ? x.d("gucluAnaCan") : x.d("anaCan")) * carpan, Hasar.Tur.FIZIKSEL);
					double yan = (guclu ? x.d("gucluYanCan") : x.d("yanCan")) * carpan;
					for (LivingEntity e : yanHedefler(p, hedef, x, true)) Hasar.procHasar(p, e, yan, Hasar.Tur.FIZIKSEL);
					if (guclu) p.level().sendParticles(ParticleTypes.SWEEP_ATTACK, hedef.getX(), hedef.getY(0.6), hedef.getZ(), 3, 0.6, 0.2, 0.6, 0);
				}
				default -> {}
			}
		}
	}

	/** Hedefin çevresindeki ({@code yaricap}) öbür düşmanlar, yakından uzağa en çok {@code enFazla}; {@code arkada}: saldırana göre hedefin arkası. */
	private static List<LivingEntity> yanHedefler(ServerPlayer p, LivingEntity hedef, Pasif x, boolean arkada) {
		Vec3 m = hedef.position();
		Vec3 yon = new Vec3(m.x - p.getX(), 0, m.z - p.getZ());
		List<LivingEntity> l = new ArrayList<>();
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, m, LolVeri.blok(x.d("yaricap")), 3)) {
			if (e == hedef || e instanceof Yapi) continue;
			if (arkada && new Vec3(e.getX() - m.x, 0, e.getZ() - m.z).dot(yon) < 0) continue;
			l.add(e);
		}
		l.sort(Comparator.comparingDouble(e -> e.distanceToSqr(hedef)));
		return l.size() > x.d("enFazla") ? new ArrayList<>(l.subList(0, (int) x.d("enFazla"))) : l;
	}

	// --- Katılım ------------------------------------------------------------------------------------------

	/**
	 * Bir şampiyon öldü, {@code once} tick önce ona hasar vermiştin ({@code champion.Katilim}): Meydan Okuma (kalan ertelenmiş
	 * hasar silinir, bonus SG'nin %75'i 2 sn'de iyileşme), Ziyafet (%15 her şeyden can çalma 8 sn), Gizemli Nişan (+100
	 * menzil 8 sn). Pencere 3 sn.
	 */
	public static void katilim(ServerPlayer p, LivingEntity olen, int once) {
		if (olen == p || !EsyaPasifleri.sampiyon(olen)) return;
		Statlar st = Hasar.statlar(p);
		List<Pasif> l = EsyaPasifleri.pasifler(p);
		if (st == null || l.isEmpty()) return;
		long simdi = p.level().getGameTime();
		for (Pasif x : l) {
			if (once > x.tick("pencere")) continue;
			switch (x.tip()) {
				case "meydanOkuma" -> {
					KANAMALAR.removeIf(k -> k.oyuncu.equals(p.getUUID()));
					Durum d = durum(p);
					int parca = Math.max(1, (int) Math.round(x.d("sure") / x.d("aralik")));
					d.dansParca = x.d("bonusAdOrani") * st.bonusAd() / parca;
					d.dansKalan = parca;
					d.dansSonraki = simdi + Math.max(1, x.tick("aralik"));
					p.level().sendParticles(ParticleTypes.HEART, p.getX(), p.getY(1.1), p.getZ(), 4, 0.4, 0.3, 0.4, 0);
				}
				case "ziyafet" -> st.geciciEkle("tumCanCalma", "ziyafet", x.d("tumCanCalma"), x.tick("sure"), simdi);
				case "gizemliNisan" -> st.geciciEkle("menzil", "gizemliNisan", x.d("menzil"), x.tick("sure"), simdi);
				default -> {}
			}
		}
	}

	// --- Statlar ------------------------------------------------------------------------------------------

	/** Kıtlık (Bitmez Açlık): 5 + bonus SG'nin %13'ü (uzak %10) yetenek hızı ({@link EsyaPasifleri} stat güncellemesinde). */
	static void statGuncelle(ServerPlayer p, Statlar st) {
		Pasif k = pasif(p, "kitlik");
		st.kaliciAyarla("yetenekHizi", "kitlik", k == null ? 0
				: k.d("sabit") + (EsyaPasifleri.yakin(st) ? k.d("bonusAdYakin") : k.d("bonusAdUzak")) * st.bonusAd());
	}

	/** Maç sonu/başı: bu sınıfın stat bonusları kalkar. */
	static void statlariTemizle(Statlar st) {
		st.kaliciAyarla("yetenekHizi", "kitlik", 0);
		for (String k : new String[] {"agiz", "ziyafet", "gizemliNisan", "civa"}) st.geciciKaldir(k);
	}

	// --- Tick ---------------------------------------------------------------------------------------------

	static void tick(MinecraftServer server) {
		if (DURUMLAR.isEmpty() && KANAMALAR.isEmpty()) return;
		for (Map.Entry<UUID, Durum> en : DURUMLAR.entrySet()) {
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			if (p == null) continue;
			Durum d = en.getValue();
			long simdi = p.level().getGameTime();
			if (d.buyuKalkani > 0 && simdi >= d.buyuKalkaniBitis) d.buyuKalkani = 0;
			// Titan Hilali vuruşsuz bittiyse bekleme şimdi başlar
			if (d.titanBitis >= 0 && simdi > d.titanBitis) {
				d.titanBitis = -1;
				Pasif x = pasif(p, "titanYarma");
				if (x != null) aktifBeklemesi(p, x.esya(), simdi);
			}
			if (d.dansKalan > 0) {
				if (!com.kuzencraft.sampiyonlar.mac.Mac.canliMi(p)) {
					d.dansKalan = 0;
				} else if (simdi >= d.dansSonraki) {
					p.heal((float) d.dansParca);
					d.dansKalan--;
					d.dansSonraki = simdi + 5;
				}
			}
		}
		if (KANAMALAR.isEmpty()) return;
		// Önce topla, sonra uygula: kanamayla ölüm katılımı (Meydan Okuma) listeyi değiştirebilir
		List<Runnable> isler = new ArrayList<>();
		for (Iterator<Kanama> it = KANAMALAR.iterator(); it.hasNext();) {
			Kanama k = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(k.oyuncu);
			if (!com.kuzencraft.sampiyonlar.mac.Mac.canliMi(p)) {
				it.remove();
				continue;
			}
			long simdi = p.level().getGameTime();
			if (simdi < k.sonraki) continue;
			k.kalan--;
			k.sonraki = simdi + k.aralik;
			double tik = k.tik;
			isler.add(() -> Hasar.kendiHasari(p, tik));
			if (k.kalan <= 0) it.remove();
		}
		for (Runnable r : isler) HataKalkani.calistir("eşya: Acıyı Yok Say", r);
	}

	// --- Etkinler -----------------------------------------------------------------------------------------

	/** Cıva etkinleri sersem/kökte de kullanılır; havaya kaldırma ve bastırmada değil (LoL Quicksilver). */
	public static boolean kitleKontroldeKullanilir(ServerPlayer p, String esyaId) {
		JsonObject e = esyaId == null || esyaId.isEmpty() ? null : LolVeri.esya(esyaId);
		if (e == null || !e.has("aktif") || !"civa".equals(e.getAsJsonObject("aktif").get("tip").getAsString())) return false;
		return !KitleKontrol.havadaMi(p) && !KitleKontrol.bastirildiMi(p);
	}

	/** Bu sınıftaki etkin tipleri ({@link EsyaPasifleri#kullan}'ın bilinmeyen tipi). @return hata ya da null */
	static String kullan(ServerPlayer p, JsonObject a, long simdi) {
		Statlar st = Hasar.statlar(p);
		ServerLevel level = p.level();
		switch (a.get("tip").getAsString()) {
			case "civa" -> {
				KitleKontrol.arindir(p); // bastırma kalır
				com.kuzencraft.sampiyonlar.champion.Korluk.kaldir(p);
				if (st != null && a.has("hareket")) {
					st.geciciEkle("hareket", "civa", a.get("hareket").getAsDouble(), (int) Math.round(a.get("sure").getAsDouble() * 20), simdi);
				}
				level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY(1.0), p.getZ(), 16, 0.35, 0.7, 0.35, 0.03);
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8F, 1.6F);
			}
			case "hilal" -> {
				if (st == null) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.esya_mesaj.aktif_yok");
				Vec3 bakis = new Vec3(p.getLookAngle().x, 0, p.getLookAngle().z);
				bakis = bakis.lengthSqr() < 1e-6 ? Vec3.ZERO : bakis.normalize();
				Vec3 merkez = p.position().add(bakis.scale(LolVeri.blok(a.get("ileri").getAsDouble())));
				double h = a.get("adOrani").getAsDouble() * st.ad();
				for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, merkez, LolVeri.blok(a.get("yaricap").getAsDouble()), 3)) {
					if (!(e instanceof Yapi)) Hasar.yetenek(p, e, h, Hasar.Tur.FIZIKSEL);
				}
				level.sendParticles(ParticleTypes.SWEEP_ATTACK, merkez.x, p.getY(0.6), merkez.z, 8, 2.0, 0.2, 2.0, 0);
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.8F);
			}
			case "titanHilal" -> {
				durum(p).titanBitis = simdi + Math.round(a.get("pencere").getAsDouble() * 20);
				if (st != null) st.sonrakiSaldiri = simdi; // vuruş zamanlayıcısını sıfırlar
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.5F, 1.4F);
			}
			default -> {
				return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.esya_mesaj.aktif_yok");
			}
		}
		return null;
	}

	/** Eşyanın etkin beklemesini şimdiden başlatır (Titan Hilali: güçlü vuruştan ya da süre bitiminden sonra). */
	private static void aktifBeklemesi(ServerPlayer p, String esyaId, long simdi) {
		JsonObject e = LolVeri.esya(esyaId);
		if (e == null || !e.has("aktif")) return;
		JsonObject a = e.getAsJsonObject("aktif");
		int bekleme = (int) Math.round(a.get("bekleme").getAsDouble() * 20);
		EsyaPasifleri.Durum d = EsyaPasifleri.durum(p);
		d.aktifHazir.put(a.get("ad").getAsString(), simdi + bekleme);
		d.aktifToplam.put(a.get("ad").getAsString(), bekleme);
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("EsyaPasifleriFiziksel", EsyaPasifleriFiziksel::sifirla); } // sıfırlama defteri
}
