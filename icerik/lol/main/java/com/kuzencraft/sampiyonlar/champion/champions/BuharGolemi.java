package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.CanEsigi;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.KalkanKirma;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Buhar Golemi (Blitzcrank esinli): kazan göğüslü, pistonlu kolları olan eski bir buhar makinesi; çöplükte uyanıp kendine
 * kalp edinmiş.
 * <ul>
 *   <li>Pasif – Mana Bariyeri: bir hasar canını %30'un altına indirecekse azami mananın %35'i kadar kalkan (90 sn).</li>
 *   <li>1 – Roket Kancası: kanca fırlatır; yakaladığını kendine çeker ve sersemletir.</li>
 *   <li>2 – Aşırı Yük: saldırı hızı ve sönen hareket hızı; bitince kısa süre yavaşlarsın.</li>
 *   <li>3 – Güç Yumruğu: sonraki vuruş ek hasar verir ve hedefi havaya kaldırır.</li>
 *   <li>4 – Statik Alan: çevrene elektrik boşaltır (hasar, susturma, kalkanları kırar). Beklemede değilken vuruşların
 *       1 sn sonra patlayan işaret koyar.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → buhar_golemi}). Kanca rüzgar duvarına takılır.
 */
@KayitSirasi(48)
@StilAraligi(16100)
public class BuharGolemi extends Champion {
	// Görsel stiller (16100-16199; çizimleri istemcide client/efekt/stil/BuharGolemiEfektleri)
	public static final int STIL_BG_KANCA = 16101;      // Roket Kancası: pirinç pençe, arkasında buhar ve kıvılcım (mermi)
	public static final int STIL_BG_ZINCIR = 16102;     // kanca zinciri (bağ)
	public static final int STIL_BG_YUMRUK = 16103;     // Güç Yumruğu hazır: elde parlayan turuncu yumruk (varlık)
	public static final int STIL_BG_ALAN = 16104;       // Statik Alan: dışa açılan elektrik kubbesi (patlama, boyut = yarıçap)
	public static final int STIL_BG_ISARET = 16105;     // Statik Alan işareti: hedefin üstünde çatırdayan şimşek (varlık)
	public static final int STIL_BG_HIZ = 16106;        // Aşırı Yük: ayakta buhar halkası, sırtta kıvılcım (varlık)
	public static final int STIL_BG_BARIYER = 16107;    // Mana Bariyeri: gövdede mavi petek kabuk (varlık)
	public static final int STIL_BG_ISABET = 16108;     // elektrik kıvılcımı (patlama)

	private static final int KANCA = 0, YUK = 1, YUMRUK = 2, ALAN = 3;

	/**
	 * 3B model görünüş bayrağı ({@link com.kuzencraft.sampiyonlar.champion.ModelBayraklari}): yüklü yumruk hazır (istemcide
	 * BuharGolemiModeli sağ bilekte bobin halkaları gösterir).
	 */
	public static final int BAYRAK_YUMRUK = 0;
	/** 3B model özel klibi ({@code ModelAnimasyon.OZEL + n}; istemcide BuharGolemiModeli): yüklü yumruğun aşağıdan yukarı vuruşu. */
	private static final int ANIM_YUKARI_YUMRUK = 0;

	public BuharGolemi() {
		super("buhar_golemi", "Blitzcrank");
		CanEsigi.KANCALAR.add(this::bariyer);
	}

	/** Bir hedefteki Statik Alan işaretleri: patlama zamanları (oyun tiki). */
	static final class Isaret {
		final ArrayDeque<Long> zamanlar = new ArrayDeque<>();
		int gorsel;
	}

	static final class Veri {
		long bariyerHazir;
		int wKalan, wToplam, wSonme;
		double wIlk, wSon;
		long yumrukBitis;
		int yumrukGorsel;
		final Map<LivingEntity, Isaret> isaretler = new HashMap<>();
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Roket Kancası", "Aşırı Yük", "Güç Yumruğu", "Statik Alan"};
	}

	@Override
	public String rol() {
		return "Destek · Tutucu";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Mana Bariyeri",
				"Bir hasar canını %30'un altına indirecekse önce azami mananın %35'i kadar kalkan kazanırsın (10 sn). 90 sn'de bir."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Kanca fırlatırsın: ilk düşman 110-310 (+%120 YG) büyü alır, önüne çekilir ve 0,65 sn sersemler. (20-16 sn)",
				"5 sn %30-70 saldırı hızı; %60-80 hareket hızı 2,9 sn'de %10'a iner. Bitince 1,5 sn %30 yavaşlarsın. (15 sn)",
				"5 sn içindeki sonraki vuruşun +%100 SG (+%25 YG) fiziksel verir ve hedefi 1 sn havaya kaldırır; saldırı süresi "
						+ "sıfırlanır. (7-5 sn)",
				"Çevrendeki düşmanlar 275-525 (+%100 YG) büyü alır, 0,5 sn susturulur ve kalkanları kırılır. Beklemede değilken "
						+ "vuruşların hedefe 1 sn sonra patlayan işaret koyar: 50-150 (+%30-50 YG) (+azami mananın %2'si) büyü. (60-20 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case KANCA -> Nisan.cizgi(lolBlok(KANCA, "menzil"), lolBlok(KANCA, "genislik"));
			case ALAN -> Nisan.cevre(lolBlok(ALAN, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case KANCA -> 20 * 20;
			case YUK -> 15 * 20;
			case YUMRUK -> 7 * 20;
			case ALAN -> 60 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case KANCA -> kanca(oyuncu, durum);
			case YUK -> asiriYuk(oyuncu, durum, v);
			case YUMRUK -> gucYumrugu(oyuncu, durum, v);
			case ALAN -> statikAlan(oyuncu, durum);
			default -> false;
		};
	}

	// --- Pasif: Mana Bariyeri ------------------------------------------------------------------------------------------------

	private void bariyer(LivingEntity hedef, double son) {
		if (!(hedef instanceof ServerPlayer p)) return;
		PlayerState durum = AbilityManager.durumVarsa(p, this);
		if (durum == null || durum.statlar == null) return;
		Veri v = durum.veri();
		var pasif = durum.statlar.veri.pasif;
		long simdi = p.level().getGameTime();
		if (simdi < v.bariyerHazir || !CanEsigi.esikAltina(p, son, pasif.d("esik"))) return;
		int sure = (int) Math.round(pasif.d("sure") * 20);
		Destek.kalkan(p, (float) (durum.statlar.maxMana() * pasif.d("manaOrani")), sure, "bg_bariyer");
		v.bariyerHazir = simdi + Math.round(pasif.d("bekleme") * 20);
		GorselEfekt.varlik(p.level(), STIL_BG_BARIYER, p, 1, sure);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.6F);
	}

	// --- 1: Roket Kancası ----------------------------------------------------------------------------------------------------

	private boolean kanca(ServerPlayer oyuncu, PlayerState durum) {
		ServerLevel level = oyuncu.level();
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.4, 0).add(bakis.scale(0.6));
		double hasar = durum.d(KANCA, "hasar") + durum.ap() * durum.d(KANCA, "apOrani");
		int sersem = durum.tick(KANCA, "sersem");
		double cekme = durum.blok(KANCA, "cekmeMesafe");
		Mermi.firlat(new Mermi(oyuncu, bas, bakis, durum.blok(KANCA, "hiz") / 20, durum.blok(KANCA, "menzil"))
				.maksIsabet(1)
				.genislik(durum.blok(KANCA, "genislik") / 2)
				.gorsel(STIL_BG_KANCA, 0.8F)
				.isabet((h, m) -> {
					Hasar.yetenek(oyuncu, h, hasar, Hasar.Tur.BUYU);
					GorselEfekt.patlama(level, STIL_BG_ISABET, h.position().add(0, h.getBbHeight() * 0.6, 0), 1.2, 8);
					level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 1.5F, 1.2F);
					if (!h.isAlive()) return; // LoL: hasardan ölen çekilmez
					// Golem'in önüne (75 birim) çekilir; çekiş sersemletmeye üstün gelir, varınca sersemler
					Vec3 duz = new Vec3(bakis.x, 0, bakis.z);
					duz = duz.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : duz.normalize();
					Vec3 varis = oyuncu.position().add(duz.scale(cekme + oyuncu.getBbWidth() / 2 + h.getBbWidth() / 2));
					double cekisHizi = durum.d(KANCA, "mcCekisHizi");
					int sure = (int) Math.ceil(h.position().distanceTo(varis) / cekisHizi) + 6;
					GorselEfekt.bag(level, STIL_BG_ZINCIR, oyuncu, h, 0.18, sure);
					KitleKontrol.sersemlet(h, sersem);
					Hareket.surukle(h, varis, cekisHizi, sure, x -> KitleKontrol.sersemlet(x, sersem), null);
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 1.5F, 0.6F);
		return true;
	}

	// --- 2: Aşırı Yük --------------------------------------------------------------------------------------------------------

	private boolean asiriYuk(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (durum.statlar == null) return false;
		ServerLevel level = oyuncu.level();
		int sure = durum.tick(YUK, "sure");
		durum.statlar.geciciEkle("saldiriHizi", "bg_w", durum.d(YUK, "saldiriHizi"), sure, level.getGameTime());
		v.wKalan = v.wToplam = sure;
		v.wSonme = Math.max(1, durum.tick(YUK, "sonmeSure"));
		v.wIlk = durum.d(YUK, "hareket");
		v.wSon = durum.d(YUK, "hareketSon");
		hizGuncelle(durum, v, level.getGameTime());
		GorselEfekt.varlik(level, STIL_BG_HIZ, oyuncu, 1, sure);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.2F, 0.6F);
		return true;
	}

	/** Hareket hızı ilk 2,9 sn'de doğrusal söner, sonra sürenin sonuna kadar son değerde kalır. */
	private static void hizGuncelle(PlayerState durum, Veri v, long simdi) {
		int gecen = v.wToplam - v.wKalan;
		double oran = Math.min(1, gecen / (double) v.wSonme);
		double hiz = v.wIlk + (v.wSon - v.wIlk) * oran;
		durum.statlar.geciciEkle("hareket", "bg_w_hiz", hiz, 2, simdi);
	}

	// --- 3: Güç Yumruğu ------------------------------------------------------------------------------------------------------

	private boolean gucYumrugu(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (durum.statlar == null) return false;
		ServerLevel level = oyuncu.level();
		int sure = durum.tick(YUMRUK, "sure");
		if (v.yumrukBitis > level.getGameTime()) GorselEfekt.bitir(level, v.yumrukGorsel, oyuncu.position());
		v.yumrukBitis = level.getGameTime() + sure;
		v.yumrukGorsel = GorselEfekt.varlik(level, STIL_BG_YUMRUK, oyuncu, 1, sure);
		durum.statlar.sonrakiSaldiri = 0; // LoL: saldırı zamanlayıcısını sıfırlar
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 1.5F, 0.8F);
		return true;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (durum.statlar == null || hedef instanceof Yapi) return;
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		if (v.yumrukBitis > simdi) {
			v.yumrukBitis = 0;
			GorselEfekt.bitir(level, v.yumrukGorsel, oyuncu.position());
			// 3B model: yüklü yumruğun klibi aynı tick'teki düz vuruşun yerine geçer (süre veriden)
			com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.yayinla(oyuncu, com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.OZEL + ANIM_YUKARI_YUMRUK, 0);
			double ek = durum.ad() * durum.d(YUMRUK, "adOrani") + durum.ap() * durum.d(YUMRUK, "apOrani");
			Hasar.procHasar(oyuncu, hedef, ek, Hasar.Tur.FIZIKSEL);
			if (hedef.isAlive()) KitleKontrol.havayaKaldir(hedef, durum.tick(YUMRUK, "hava"), 1.6);
			durum.statlar.sonrakiSaldiri = 0;
			GorselEfekt.patlama(level, STIL_BG_ISABET, hedef.position().add(0, hedef.getBbHeight() * 0.5, 0), 1.8, 10);
			level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.PLAYERS, 1.5F, 0.8F);
		}
		// Statik Alan pasifi: R öğrenilmiş ve beklemede değilken her vuruş bir işaret; işaretler 1 sn arayla patlar
		if (durum.statlar.derece[ALAN] > 0 && durum.sayaclar[ALAN] <= 0 && hedef.isAlive()) {
			Isaret is = v.isaretler.computeIfAbsent(hedef, x -> new Isaret());
			int aralik = durum.tick(ALAN, "isaretSure");
			long son = is.zamanlar.isEmpty() ? simdi : Math.max(simdi, is.zamanlar.peekLast());
			is.zamanlar.addLast(son + aralik);
			GorselEfekt.bitir(level, is.gorsel, hedef.position());
			is.gorsel = GorselEfekt.varlik(level, STIL_BG_ISARET, hedef, is.zamanlar.size(), (int) (is.zamanlar.peekLast() - simdi));
		}
	}

	// --- 4: Statik Alan ------------------------------------------------------------------------------------------------------

	private boolean statikAlan(ServerPlayer oyuncu, PlayerState durum) {
		ServerLevel level = oyuncu.level();
		double r = durum.blok(ALAN, "yaricap");
		double hasar = durum.d(ALAN, "hasar") + durum.ap() * durum.d(ALAN, "apOrani");
		int sustur = durum.tick(ALAN, "susturma");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 3)) {
			// LoL: canavarların kalkanı kırılmaz
			if (!(e instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari) && !(e instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar)) {
				KalkanKirma.kir(e);
			}
			Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
			KitleKontrol.sustur(e, sustur);
			GorselEfekt.patlama(level, STIL_BG_ISABET, e.position().add(0, e.getBbHeight() * 0.6, 0), 1.2, 8);
		}
		GorselEfekt.patlama(level, STIL_BG_ALAN, oyuncu.position(), r, 14);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.8F, 1.6F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.5F, 0.6F);
		return true;
	}

	private void isaretTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.isaretler.isEmpty()) return;
		long simdi = oyuncu.level().getGameTime();
		for (Iterator<Map.Entry<LivingEntity, Isaret>> it = v.isaretler.entrySet().iterator(); it.hasNext();) {
			var g = it.next();
			LivingEntity e = g.getKey();
			Isaret is = g.getValue();
			if (!e.isAlive() || e.isRemoved()) {
				GorselEfekt.bitir(oyuncu.level(), is.gorsel, e.position());
				it.remove();
				continue;
			}
			while (!is.zamanlar.isEmpty() && is.zamanlar.peekFirst() <= simdi) {
				is.zamanlar.pollFirst();
				double h = durum.d(ALAN, "isaretHasar") + durum.ap() * durum.d(ALAN, "isaretAp")
						+ (durum.statlar == null ? 0 : durum.statlar.maxMana() * durum.d(ALAN, "isaretMana"));
				// LoL: işaret hedef alınamaz olsa da tükenir
				Hasar.procHasar(oyuncu, e, h, Hasar.Tur.BUYU);
				GorselEfekt.patlama(oyuncu.level(), STIL_BG_ISABET, e.position().add(0, e.getBbHeight() + 0.3, 0), 1.0, 8);
				oyuncu.level().playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.3F, 2.0F);
			}
			if (is.zamanlar.isEmpty()) it.remove();
		}
	}

	// --- Tick ----------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		long simdi = oyuncu.level().getGameTime();
		com.kuzencraft.sampiyonlar.champion.ModelBayraklari.ayarla(oyuncu, BAYRAK_YUMRUK, v.yumrukBitis > simdi);
		if (v.wKalan > 0) {
			v.wKalan--;
			if (v.wKalan > 0) {
				hizGuncelle(durum, v, simdi);
			} else {
				durum.statlar.geciciKaldir("bg_w_hiz");
				// LoL: bitince 1,5 sn %30 yavaşlarsın (sebat ve yavaşlama direnci kısaltır)
				KitleKontrol.kendiYavaslat(oyuncu, durum.tick(YUK, "yavasSure"), durum.d(YUK, "yavas"));
			}
		}
		isaretTick(oyuncu, durum, v);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		ServerLevel level = oyuncu.level();
		if (durum.statlar != null) {
			durum.statlar.geciciKaldir("bg_w_hiz");
			durum.statlar.geciciKaldir("bg_w");
		}
		if (v.yumrukBitis > level.getGameTime()) GorselEfekt.bitir(level, v.yumrukGorsel, oyuncu.position());
		for (Map.Entry<LivingEntity, Isaret> g : v.isaretler.entrySet()) GorselEfekt.bitir(level, g.getValue().gorsel, g.getKey().position());
		v.isaretler.clear();
		v.wKalan = 0;
		v.yumrukBitis = 0;
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, v.wKalan, 0, 0};
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	public static int isaretSayisi(PlayerState durum, LivingEntity hedef) {
		if (!(durum.veri instanceof Veri v)) return 0;
		Isaret is = v.isaretler.get(hedef);
		return is == null ? 0 : is.zamanlar.size();
	}

	public static boolean yumrukHazir(PlayerState durum, long simdi) {
		return durum.veri instanceof Veri v && v.yumrukBitis > simdi;
	}

	public static long bariyerHazir(PlayerState durum) {
		return durum.veri instanceof Veri v ? v.bariyerHazir : 0;
	}

	/** Testler: bariyer beklemesini sıfırla. */
	public static void bariyerSifirla(PlayerState durum) {
		if (durum.veri instanceof Veri v) v.bariyerHazir = 0;
	}

	/** Pasif yuvasının beklemesi (Ar-Ge 23 A17): {kalan, toplam} tick. */
	@Override
	public int[] pasifBeklemesi(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.statlar == null || !(durum.veri instanceof Veri v)) return PASIF_BEKLEMESIZ;
		return kalanBekleme(v.bariyerHazir, oyuncu.level().getGameTime(), Math.round(durum.statlar.veri.pasif.d("bekleme") * 20));
	}
}
