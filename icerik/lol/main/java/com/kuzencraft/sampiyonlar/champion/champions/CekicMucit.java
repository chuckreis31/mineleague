package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Donusum;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Itme;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.mac.OrmanYavrusu;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Çekiç Mucit (Jayce esinli): çekiçle topu arasında dönüşen mucit. Parti 21; iki formu ortak {@link Donusum}.
 * <ul>
 *   <li>Pasif – Çift Devre: her dönüşümde kısa süre hareket hızı.</li>
 *   <li>Çekiç (yakın, 125): 1 Gök Sıçrayışı (hedefe sıçrayıp çevreye hasar, yavaşlatma), 2 Kıvılcım Halesi (çevrede süren
 *       hasar; çekiçteki vuruşlar mana verir), 3 Sarsıcı Vuruş (azami cana göre hasar, geri savurma).</li>
 *   <li>Top (uzak, 500): 1 Yüklü Gülle (patlayan gülle; kemerden geçerse güçlenir), 2 Aşırı Devir (3 hızlı vuruş),
 *       3 Hız Kemeri (dostlara hız veren kemer).</li>
 *   <li>4 – Topa / Çekice Geçiş: form değiştirir; ilk vuruş topta zırh kırar, çekiçte ek büyü hasarı; çekiçte zırh/BD.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → cekic_mucit}); temel yetenekler 6 derece, dönüşüm seviyeyle güçlenir.
 */
@KayitSirasi(66)
@StilAraligi(21300)
public class CekicMucit extends Champion implements Donusum.Donusen {
	// Görsel stiller (21300-21399; çizimleri istemcide client/efekt/stil/CekicMucitEfektleri)
	public static final int STIL_CM_INIS = 21301;      // Gök Sıçrayışı inişi (patlama)
	public static final int STIL_CM_HALE = 21302;      // Kıvılcım Halesi (varlık)
	public static final int STIL_CM_SARSINTI = 21303;  // Sarsıcı Vuruş (patlama)
	public static final int STIL_CM_GULLE = 21304;     // Yüklü Gülle (mermi)
	public static final int STIL_CM_GULLE_G = 21305;   // güçlü gülle (mermi)
	public static final int STIL_CM_PATLAMA = 21306;   // gülle patlaması (patlama)
	public static final int STIL_CM_KEMER = 21307;     // Hız Kemeri (ışın: iki uç arası)
	public static final int STIL_CM_DEVIR = 21308;     // Aşırı Devir (varlık)
	public static final int STIL_CM_DONUSUM = 21309;   // dönüşüm (varlık)

	/** Görünüş bayrağı: top formu (model dosyası ikinci biçime geçer: elde top). */
	public static final int BAYRAK_TOP = 0;

	public static final int SICRAYIS = 0, HALE = 1, SARSINTI = 2, GECIS = 3;
	public static final int GULLE = 0, DEVIR = 1, KEMER = 2;
	public static final int CEKIC = 0, TOP = 1;

	public CekicMucit() {
		super("cekic_mucit", "Jayce");
	}

	static final class Veri implements Donusum.Sahibi {
		final Donusum donusum = new Donusum();
		/** Kıvılcım Halesi ve Aşırı Devir'in kalan süresi (tick). */
		int haleTick, devirTick;
		int haleGorsel;
		int devirKalan;
		/** Dönüşümden sonraki ilk normal vuruş: çekiçte ek büyü, topta zırh kırma. */
		boolean cekicVurusu, topVurusu;
		Kemer kemer;
		double kemerOran, devirCarpani;
		/** Testler: kemerden geçip güçlenen gülle sayısı. */
		int gucluGulle;
		/** Kemere değen dostların son değme zamanı (hız 3 sn'de azalır). */
		final Map<UUID, Long> kemerDegen = new HashMap<>();

		@Override
		public Donusum donusum() {
			return donusum;
		}
	}

	/** Hız Kemeri: iki uç (zemin) arası çizgi. */
	record Kemer(Vec3 a, Vec3 b, long bitis, double yaricap, int gorsel) {}

	private static final Donusum.Tanim TANIM = new Donusum.Tanim(new double[] {125, 500}, false, BAYRAK_TOP);

	@Override
	public Donusum.Tanim donusumTanimi() {
		var v = lol();
		return v == null ? TANIM : new Donusum.Tanim(new double[] {v.sayi("menzil"), v.sayi("topMenzil")}, false, BAYRAK_TOP);
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Göklere!", "Şimşek Sahası", "Gürleyen Darbe", "Merkür Topu",
				"Şok Patlaması", "Hiper Yük", "Hızlandırma Geçidi", "Merkür Çekici"};
	}

	@Override
	public String rol() {
		return "Üst · Uzak Savaşçı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Hextech Kapasitör", "Her dönüşümde 0,75 sn 30 hareket hızı kazanırsın."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Çekiç: rakibe sıçrarsın; inişte çevreye 60-310 (+%135 bonus SG) fiziksel hasar ve 2 sn %35-60 yavaşlatma. (16-6 sn)",
				"Çekiç: 4 sn çevrendeki rakiplere saniyede 35-110 (+%25 YG) büyü hasarı. Pasif: çekiçteki her normal vuruş 15-25 mana verir. (10 sn)",
				"Çekiç: yakındaki rakibe azami canının %8-22'si (+%100 bonus SG) büyü hasarı (canavara en çok 200-700) ve onu geri savurursun. (20-10 sn)",
				"Topa geçersin (500 menzil, uzak vuruş); topun ilk vuruşu 5 sn hedefin zırh ve büyü direncini %20-35 azaltır. (6 sn)",
				"Top: patlayan bir gülle atarsın; ilk isabette çevreye 80-285 (+%130 bonus SG) fiziksel hasar. Hız Kemeri'nden geçerse "
						+ "%40 fazla hasar verir, hızlanır, daha uzağa gider ve daha geniş patlar. (8 sn)",
				"Top: sonraki 3 normal vuruşun 4 sn içinde %360 saldırı hızıyla ve vuruş başına %70-110 SG hasarla. (13-5 sn)",
				"Top: önüne bir hız kemeri kurarsın (4 sn); içinden geçen dostlar %35-60 hareket hızı kazanır (3 sn'de azalır). (16 sn)",
				"Çekice geçersin (yakın); çekiçteyken bonus zırh ve büyü direnci 5-26 (+%7,5 bonus SG); ilk vuruş +25-130 (+%30 bonus SG) büyü hasarı. (6 sn)",
		};
	}

	// --- Form ----------------------------------------------------------------------------------------------------------------

	private static int form(PlayerState durum) {
		Donusum d = Donusum.of(durum);
		return d == null ? CEKIC : d.form();
	}

	@Override
	public void formStatlari(ServerPlayer oyuncu, PlayerState durum, int form) {
		Statlar st = durum.statlar;
		// Çekiç duruşu: bonus zırh ve büyü direnci (dönüşümün derecesi seviyeyle)
		double d = form == CEKIC ? durum.d(GECIS, "cekicDirenc") + st.bonusAd() * durum.d(GECIS, "cekicDirencOrani") : 0;
		st.kaliciAyarla("zirh", "cm_cekic", d);
		st.kaliciAyarla("buyuDirenci", "cm_cekic", d);
	}

	@Override
	public void formDegisti(ServerPlayer oyuncu, PlayerState durum, int eski, int yeni) {
		Veri v = durum.veri();
		v.cekicVurusu = yeni == CEKIC;
		v.topVurusu = yeni == TOP;
		// Formdan çıkınca biten etkiler: Kıvılcım Halesi çekiçte, Aşırı Devir topta kalır
		if (yeni == TOP) haleBitir(oyuncu, v);
		if (yeni == CEKIC) devirBitir(durum, v);
		// Pasif – Çift Devre
		if (durum.statlar != null) {
			durum.statlar.geciciEkle("hareketDuz", "cm_devre", durum.statlar.veri.pasif.d("hiz"),
					(int) Math.round(durum.statlar.veri.pasif.d("sure") * 20), oyuncu.level().getGameTime());
		}
		durum.statlar.sonrakiSaldiri = Math.min(durum.statlar.sonrakiSaldiri, oyuncu.level().getGameTime() + 4);
		GorselEfekt.varlik(oyuncu.level(), STIL_CM_DONUSUM, oyuncu, yeni, 12);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), yeni == TOP ? SoundEvents.PISTON_EXTEND : SoundEvents.ANVIL_PLACE,
				SoundSource.PLAYERS, 0.6F, yeni == TOP ? 1.2F : 1.6F);
	}

	// --- Gösterge, bekleme, kullanım -----------------------------------------------------------------------------------------

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return nisanFormda(slot, Donusum.istemciFormu(this));
	}

	@Override
	public Nisan nisan(int slot, PlayerState durum) {
		return nisanFormda(slot, form(durum));
	}

	private Nisan nisanFormda(int slot, int form) {
		if (form == CEKIC) {
			return switch (slot) {
				case SICRAYIS -> Nisan.hedef(lolBlok(SICRAYIS, "menzil"));
				case HALE -> Nisan.cevre(lolBlok(HALE, "yaricap"));
				case SARSINTI -> Nisan.hedef(lolBlok(SARSINTI, "menzil") + 1);
				default -> Nisan.YOK;
			};
		}
		return switch (slot) {
			case GULLE -> Nisan.cizgi(lolBlok(Donusum.VERI_BASI + GULLE, "menzil"), lolBlok(Donusum.VERI_BASI + GULLE, "genislik"));
			case KEMER -> Nisan.duvar(lolBlok(Donusum.VERI_BASI + KEMER, "menzil"), lolBlok(Donusum.VERI_BASI + KEMER, "genislik"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case 0 -> 10 * 20;
			case 1 -> 10 * 20;
			case 2 -> 15 * 20;
			case 3 -> 6 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == SICRAYIS && form(durum) == CEKIC;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		if (durum.statlar == null) return false;
		Veri v = durum.veri();
		if (slot == GECIS) return Donusum.degistir(oyuncu, durum);
		if (form(durum) == CEKIC) {
			return switch (slot) {
				case SICRAYIS -> sicrayis(oyuncu, durum);
				case HALE -> hale(oyuncu, durum, v);
				case SARSINTI -> sarsinti(oyuncu, durum);
				default -> false;
			};
		}
		return switch (slot) {
			case GULLE -> gulle(oyuncu, durum, v);
			case DEVIR -> devir(oyuncu, durum, v);
			case KEMER -> kemer(oyuncu, durum, v);
			default -> false;
		};
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		int[] a = new int[4];
		Veri v = durum.veri();
		if (v == null) return a;
		if (form(durum) == CEKIC) a[HALE] = v.haleTick;
		if (form(durum) == TOP && v.devirKalan > 0) a[DEVIR] = v.devirTick;
		return a;
	}

	private static boolean canavarMi(LivingEntity e) {
		return OrmanYavrusu.canavarMi(e);
	}

	// --- Çekiç 1: Gök Sıçrayışı ----------------------------------------------------------------------------------------------

	private boolean sicrayis(ServerPlayer oyuncu, PlayerState durum) {
		LivingEntity hedef = Hedefleme.nisanAlinan(oyuncu, durum.blok(SICRAYIS, "menzil") + 0.6);
		if (hedef == null) return false;
		double yatay = Math.hypot(hedef.getX() - oyuncu.getX(), hedef.getZ() - oyuncu.getZ());
		double hiz = Math.max(0.4, yatay / Math.max(1, durum.tick(SICRAYIS, "sure")));
		Vec3 nokta = hedef.position();
		// Sayılar şimdi okunur: iniş anında oyuncu topa geçmiş olabilir (durum.d o zaman topun yeteneğini okur)
		double r = durum.blok(SICRAYIS, "yaricap");
		double hasar = durum.d(SICRAYIS, "hasar") + durum.bonusAd() * durum.d(SICRAYIS, "bonusAdOrani");
		double canavar = durum.d(SICRAYIS, "canavarEk"), yavas = durum.d(SICRAYIS, "yavas");
		int yavasSure = durum.tick(SICRAYIS, "yavasSure");
		Hareket.atilYay(oyuncu, nokta, hiz, durum.d(SICRAYIS, "mcTepe"), durum.d(SICRAYIS, "mcTepeEnCok"),
				k -> inis(oyuncu, r, hasar, canavar, yavas, yavasSure), null);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8F, 0.7F);
		return true;
	}

	private void inis(ServerPlayer oyuncu, double r, double hasar, double canavar, double yavas, int yavasSure) {
		if (!oyuncu.isAlive()) return;
		ServerLevel level = oyuncu.level();
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 3)) {
			if (e instanceof Yapi) continue;
			Hasar.yetenek(oyuncu, e, hasar + (canavarMi(e) ? canavar : 0), Hasar.Tur.FIZIKSEL);
			if (e.isAlive()) KitleKontrol.yavaslat(e, yavasSure, yavas);
		}
		GorselEfekt.patlama(level, STIL_CM_INIS, oyuncu.position().add(0, 0.2, 0), r, 10);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.0F, 0.9F);
	}

	// --- Çekiç 2: Kıvılcım Halesi --------------------------------------------------------------------------------------------

	private boolean hale(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		int sure = durum.tick(HALE, "sure");
		haleBitir(oyuncu, v);
		v.haleTick = sure + 1; // son vuruş (sure. tick) bitişten önce işlesin
		double r = durum.blok(HALE, "yaricap");
		double hasar = durum.d(HALE, "saniyelik") + durum.ap() * durum.d(HALE, "apOrani");
		v.haleGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_CM_HALE, oyuncu, r, sure);
		for (int t = 20; t <= sure; t += 20) {
			Zamanlayici.sonra(oyuncu, t, () -> haleVurusu(oyuncu, durum, v, r, hasar));
		}
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.4F, 1.6F);
		return true;
	}

	private void haleVurusu(ServerPlayer oyuncu, PlayerState durum, Veri v, double r, double hasar) {
		if (v.haleGorsel == 0 || form(durum) != CEKIC) return;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 3)) {
			if (!(e instanceof Yapi)) Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
		}
	}

	private static void haleBitir(ServerPlayer oyuncu, Veri v) {
		v.haleTick = 0;
		if (v.haleGorsel != 0) GorselEfekt.bitir(oyuncu.level(), v.haleGorsel, oyuncu.position());
		v.haleGorsel = 0;
	}

	// --- Çekiç 3: Sarsıcı Vuruş ----------------------------------------------------------------------------------------------

	private boolean sarsinti(ServerPlayer oyuncu, PlayerState durum) {
		LivingEntity hedef = Hedefleme.nisanAlinan(oyuncu, durum.blok(SARSINTI, "menzil") + 1);
		if (hedef == null || hedef instanceof Yapi) return false;
		int gecikme = durum.tick(SARSINTI, "gecikme");
		KitleKontrol.kokle(hedef, gecikme + 1);
		double yuzde = durum.d(SARSINTI, "yuzde"), ek = durum.bonusAd() * durum.d(SARSINTI, "bonusAdOrani");
		double sinir = durum.d(SARSINTI, "canavarSinir"), itme = durum.blok(SARSINTI, "itme"), itmeHizi = durum.d(SARSINTI, "mcItmeHizi");
		Zamanlayici.sonra(oyuncu, gecikme, () -> {
			if (!oyuncu.isAlive() || !hedef.isAlive()) return;
			double hasar = yuzde * Hasar.lolCan(hedef) + ek;
			if (canavarMi(hedef)) hasar = Math.min(hasar, sinir);
			Hasar.yetenek(oyuncu, hedef, hasar, Hasar.Tur.BUYU);
			ServerLevel level = oyuncu.level();
			GorselEfekt.patlama(level, STIL_CM_SARSINTI, hedef.position().add(0, hedef.getBbHeight() * 0.5, 0), 1.2, 8);
			level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.8F, 0.8F);
			if (!hedef.isAlive()) return;
			Vec3 yon = new Vec3(hedef.getX() - oyuncu.getX(), 0, hedef.getZ() - oyuncu.getZ());
			if (yon.lengthSqr() < 1.0E-4) yon = Hedefleme.duzBakis(oyuncu);
			Itme.it(oyuncu, hedef, yon, itme, itmeHizi, 0, null, null);
		});
		return true;
	}

	// --- Top 1: Yüklü Gülle --------------------------------------------------------------------------------------------------

	private boolean gulle(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		// Sayılar şimdi okunur (gecikmede çekice geçse de gülle topun güllesi)
		double menzil = durum.blok(GULLE, "menzil"), gucluMenzil = durum.blok(GULLE, "gucluMenzil");
		double genislik = durum.blok(GULLE, "genislik"), hiz = durum.blok(GULLE, "hiz") / 20, gucluHiz = durum.blok(GULLE, "gucluHiz") / 20;
		double r = durum.blok(GULLE, "yaricap"), gucluR = durum.blok(GULLE, "gucluYaricap");
		double hasar = durum.d(GULLE, "hasar") + durum.bonusAd() * durum.d(GULLE, "bonusAdOrani");
		double carpan = durum.d(GULLE, "gucluCarpan"), canavar = durum.d(GULLE, "canavarEk");
		Zamanlayici.sonra(oyuncu, Math.max(1, durum.tick(GULLE, "gecikme")), () -> {
			if (!oyuncu.isAlive()) return;
			Vec3 yon = Hedefleme.duzBakis(oyuncu);
			Vec3 bas = Hedefleme.namlu(oyuncu, 0.6, 0.3, 0.2);
			// Kemerden geçiyor mu: gülle yolunun kemer çizgisini kestiği uzaklık (yoksa NaN)
			double kesisim = kemerKesisimi(oyuncu, v, bas, yon, menzil);
			boolean guclu = !Double.isNaN(kesisim);
			if (guclu) v.gucluGulle++;
			Mermi m = new Mermi(oyuncu, bas, yon, hiz, guclu ? gucluMenzil : menzil)
					.genislik(genislik / 2 + 0.25)
					.maksIsabet(1)
					.gorsel(guclu ? STIL_CM_GULLE_G : STIL_CM_GULLE, guclu ? 0.7F : 0.5F)
					.isabet((ilk, mm) -> {
						boolean g = guclu && mm.gidilen() >= kesisim;
						gullePatlat(oyuncu, mm.konum(), g ? gucluR : r, hasar * (g ? carpan : 1), canavar, g);
					});
			if (guclu) m.hizlan(kesisim, gucluHiz);
			Mermi.firlat(m);
			oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.0F, 0.7F);
		});
		return true;
	}

	private void gullePatlat(ServerPlayer oyuncu, Vec3 p, double r, double hasar, double canavar, boolean guclu) {
		ServerLevel level = oyuncu.level();
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, p, r, 3)) {
			if (e instanceof Yapi) continue;
			Hasar.yetenek(oyuncu, e, hasar + (canavarMi(e) ? canavar : 0), Hasar.Tur.FIZIKSEL);
		}
		GorselEfekt.patlama(level, STIL_CM_PATLAMA, p, r * (guclu ? 1.2 : 1), 10);
		level.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, guclu ? 0.9F : 0.6F, 1.3F);
	}

	/** Gülle yolu (yatay düzlemde) kemer çizgisini kesiyorsa atıştan uzaklığı (blok), değilse NaN. */
	static double kemerKesisimi(ServerPlayer oyuncu, Veri v, Vec3 bas, Vec3 yon, double menzil) {
		Kemer k = v.kemer;
		if (k == null || k.bitis() < oyuncu.level().getGameTime()) return Double.NaN;
		double dx = yon.x, dz = yon.z;
		double yatay = Math.hypot(dx, dz);
		if (yatay < 1.0E-4) return Double.NaN;
		dx /= yatay;
		dz /= yatay;
		double ex = k.b().x - k.a().x, ez = k.b().z - k.a().z;
		double payda = dx * ez - dz * ex;
		if (Math.abs(payda) < 1.0E-6) return Double.NaN;
		double wx = k.a().x - bas.x, wz = k.a().z - bas.z;
		double t = (wx * ez - wz * ex) / payda;   // gülle yolu boyunca (blok)
		double u = (wx * dz - wz * dx) / payda;   // kemer boyunca (0..1)
		double pay = k.yaricap() / Math.hypot(ex, ez);
		if (t < 0 || t > menzil || u < -pay || u > 1 + pay) return Double.NaN;
		return t;
	}

	// --- Top 2: Aşırı Devir --------------------------------------------------------------------------------------------------

	private boolean devir(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Statlar st = durum.statlar;
		int sure = durum.tick(DEVIR, "sure");
		v.devirKalan = (int) durum.d(DEVIR, "vurus");
		v.devirTick = sure;
		v.devirCarpani = durum.d(DEVIR, "adCarpani");
		st.geciciEkle("saldiriHizi", "cm_devir", durum.d(DEVIR, "saldiriHizi"), sure, oyuncu.level().getGameTime());
		st.sonrakiSaldiri = 0; // vuruş zamanlayıcısı sıfırlanır
		GorselEfekt.varlik(oyuncu.level(), STIL_CM_DEVIR, oyuncu, 1, sure);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6F, 1.8F);
		return true;
	}

	private static void devirBitir(PlayerState durum, Veri v) {
		v.devirKalan = 0;
		v.devirTick = 0;
		if (durum.statlar != null) durum.statlar.geciciKaldir("cm_devir");
	}

	@Override
	public double saldiriCarpani(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		if (form(durum) == TOP && v.devirKalan > 0) return v.devirCarpani;
		return 1;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		Statlar st = durum.statlar;
		if (st == null) return;
		int f = form(durum);
		if (f == TOP && v.devirKalan > 0 && --v.devirKalan <= 0) devirBitir(durum, v);
		if (f == CEKIC && st.derece[HALE] > 0) { // Kıvılcım Halesi pasifi: çekiçteki vuruş mana verir
			var y = st.veri.yetenek(HALE);
			st.mana = Math.min(st.maxMana(), st.mana + y.d("manaGeri", Math.max(1, st.derece[HALE])));
		}
		if (hedef instanceof Yapi) return;
		if (f == CEKIC && v.cekicVurusu) {
			v.cekicVurusu = false;
			double ek = durum.d(GECIS, "cekicHasar") + durum.bonusAd() * durum.d(GECIS, "cekicHasarOrani");
			Hasar.procHasar(oyuncu, hedef, ek, Hasar.Tur.BUYU);
			GorselEfekt.patlama(oyuncu.level(), STIL_CM_SARSINTI, hedef.position().add(0, hedef.getBbHeight() * 0.5, 0), 0.8, 6);
		} else if (f == TOP && v.topVurusu) {
			v.topVurusu = false;
			Statlar hs = Hasar.statlar(hedef);
			if (hs != null) {
				long simdi = oyuncu.level().getGameTime();
				int sure = durum.tick(GECIS, "topKirmaSure");
				hs.geciciEkle("zirhAzaltma", "cm_kirma", durum.d(GECIS, "topKirma"), sure, simdi);
				hs.geciciEkle("buyuDirenciAzaltma", "cm_kirma", durum.d(GECIS, "topKirma"), sure, simdi);
			}
		}
	}

	// --- Top 3: Hız Kemeri ---------------------------------------------------------------------------------------------------

	private boolean kemer(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 merkez = Hedefleme.yereNisan(oyuncu, durum.blok(KEMER, "menzil"));
		Vec3 bakis = Hedefleme.duzBakis(oyuncu);
		Vec3 yan = new Vec3(-bakis.z, 0, bakis.x).normalize().scale(durum.blok(KEMER, "genislik") / 2);
		int sure = durum.tick(KEMER, "sure");
		if (v.kemer != null && v.kemer.gorsel() != 0) GorselEfekt.bitir(level, v.kemer.gorsel(), v.kemer.a());
		Vec3 a = merkez.subtract(yan), b = merkez.add(yan);
		int gorsel = GorselEfekt.isin(level, STIL_CM_KEMER, a.add(0, 0.1, 0), b.add(0, 0.1, 0), 0.6, sure);
		v.kemerOran = durum.d(KEMER, "hiz");
		v.kemer = new Kemer(a, b, level.getGameTime() + sure, durum.blok(KEMER, "kalinlik"), gorsel);
		level.playSound(null, merkez.x, merkez.y, merkez.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.5F);
		return true;
	}

	/** Noktanın kemer çizgisine yatay uzaklığı (blok). */
	private static double kemerUzakligi(Kemer k, Vec3 p) {
		double ex = k.b().x - k.a().x, ez = k.b().z - k.a().z;
		double l2 = ex * ex + ez * ez;
		double u = l2 < 1.0E-6 ? 0 : Math.max(0, Math.min(1, ((p.x - k.a().x) * ex + (p.z - k.a().z) * ez) / l2));
		double x = k.a().x + ex * u, z = k.a().z + ez * u;
		return Math.hypot(p.x - x, p.z - z);
	}

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (v.haleTick > 0 && --v.haleTick == 0) haleBitir(oyuncu, v);
		if (v.devirTick > 0 && --v.devirTick == 0) devirBitir(durum, v);
		long simdi = oyuncu.level().getGameTime();
		Kemer k = v.kemer;
		if (k != null && k.bitis() >= simdi) {
			for (LivingEntity e : KitleKontrol.alandakiDostlar(oyuncu, k.a().add(k.b()).scale(0.5), k.a().distanceTo(k.b()) / 2 + 2, 3)) {
				if (e instanceof ServerPlayer && kemerUzakligi(k, e.position()) <= k.yaricap() + e.getBbWidth() / 2) v.kemerDegen.put(e.getUUID(), simdi);
			}
		} else if (k != null) {
			v.kemer = null;
		}
		if (v.kemerDegen.isEmpty()) return;
		// Kemere değen dost: %35-60 hız, 3 sn'de azalarak biter
		int sure = Math.max(1, (int) Math.round(durum.statlar.veri.yetenek(Donusum.VERI_BASI + KEMER).d("hizSure") * 20));
		double oran = v.kemerOran;
		var it = v.kemerDegen.entrySet().iterator();
		while (it.hasNext()) {
			var en = it.next();
			long gecen = simdi - en.getValue();
			ServerPlayer dost = oyuncu.level().getServer().getPlayerList().getPlayer(en.getKey());
			if (gecen > sure || dost == null) {
				it.remove();
				continue;
			}
			Statlar ds = Hasar.statlar(dost);
			if (ds != null) ds.geciciEkle("hareket", "cm_kemer", oran * (1 - gecen / (double) sure), 2, oyuncu.level().getGameTime());
		}
	}

	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		haleBitir(oyuncu, v);
		devirBitir(durum, v);
		v.cekicVurusu = v.topVurusu = false;
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		var s = com.kuzencraft.sampiyonlar.champion.AbilityManager.durumVarsa(oyuncu, this);
		if (s == null) return;
		Veri v = s.veri();
		haleBitir(oyuncu, v);
		if (v.kemer != null && v.kemer.gorsel() != 0) GorselEfekt.bitir(oyuncu.level(), v.kemer.gorsel(), v.kemer.a());
		v.kemer = null;
		if (s.statlar != null) {
			s.statlar.kaliciAyarla("zirh", "cm_cekic", 0);
			s.statlar.kaliciAyarla("buyuDirenci", "cm_cekic", 0);
			s.statlar.geciciKaldir("cm_devir");
		}
	}

	@Override
	public com.kuzencraft.sampiyonlar.mac.BotKurali botKurali() {
		return new CekicMucitBotu();
	}
}
