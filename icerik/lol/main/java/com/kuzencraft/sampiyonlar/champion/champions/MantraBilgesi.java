package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Alan;
import com.kuzencraft.sampiyonlar.champion.Bag;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.mac.EkGorus;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Mantra Bilgesi (Karma esinli): sözüyle yeteneklerini güçlendiren bilge. Parti 18; W ortak {@link Bag}'ı kullanır.
 * <ul>
 *   <li>Pasif – Birikmiş Kor: hasar veren yetenekleri her rakip şampiyon için ultinin beklemesini 4 sn kısaltır.</li>
 *   <li>1 – Alev Küresi: ilk birimde patlayan, yavaşlatan küre. Güçlüsü daha büyük, ardında yavaşlatıp patlayan bir alan bırakır.</li>
 *   <li>2 – Odak Bağı: rakibe hasar ve 2 sn bağ; bağ kopmazsa yine hasar ve kök. Güçlüsü kökü uzatır, Mantra Bilgesi'ni iyileştirir.</li>
 *   <li>3 – Cesaret Kalkanı: dosta kalkan ve hız. Güçlüsü kalkanı büyütür, çevredeki dostlara da yayar.</li>
 *   <li>4 – Sözün Gücü: sonraki temel yetenek güçlenir (1. seviyede başlar, 4 derece).</li>
 * </ul>
 * Güçlü yeteneklerin ek sayıları ultinin derecesiyle büyür ({@code r*} anahtarları). Sayılar LoL verisinden
 * ({@code lol_degerleri.json → mantra_bilgesi}).
 */
@KayitSirasi(56)
@StilAraligi(18200)
public class MantraBilgesi extends Champion {
	// Görsel stiller (18200-18299; çizimleri istemcide client/efekt/stil/MantraBilgesiEfektleri)
	public static final int STIL_MB_KURE = 18201;       // Alev Küresi (mermi)
	public static final int STIL_MB_KURE_G = 18202;     // güçlü Alev Küresi (mermi)
	public static final int STIL_MB_PATLAMA = 18203;    // küre patlaması (patlama)
	public static final int STIL_MB_ALAN = 18204;       // güçlü kürenin yavaşlatan alanı (yer)
	public static final int STIL_MB_BAG = 18205;        // Odak Bağı (bağ)
	public static final int STIL_MB_KOK = 18206;        // bağ tutunca kök (varlık)
	public static final int STIL_MB_KALKAN = 18207;     // Cesaret Kalkanı (varlık)
	public static final int STIL_MB_MANTRA = 18208;     // Sözün Gücü: ellerde yanan söz (varlık)

	private static final int KURE = 0, ODAK = 1, CESARET = 2, MANTRA = 3;

	public MantraBilgesi() {
		super("mantra_bilgesi", "Karma");
	}

	static final class Veri {
		boolean mantra;
		long mantraBitis;
		int mantraGorsel;
		Bag bag;
		long botMantra;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"İçindeki Alev", "Değişmez Karar", "Esin", "Mantra"};
	}

	@Override
	public String rol() {
		return "Destek · Büyülü Destek";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Güçlenen Ateş", "Hasar veren yeteneklerin isabet ettiği her rakip şampiyon için Sözün Gücü'nün beklemesi 4 sn kısalır."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Bir alev küresi atarsın; ilk düşmanda patlar: çevreye 60-260 (+%70 YG) büyü ve 1,5 sn %40 yavaşlatma. "
						+ "Güçlü: +40-220 (+%30 YG) hasar; küre durduğu yerde 1,5 sn %50 yavaşlatan bir alan bırakır, alan 40-310 (+%50 YG) büyüyle patlar. (9-5 sn)",
				"Rakibe 40-140 (+%45 YG) büyü ve 2 sn bağ. Bağ kopmazsa (çok uzaklaşmazsa) yine aynı hasar ve 1,6-2 sn kök. "
						+ "Güçlü: kök +0,5-1,25 sn; başta ve bağ tutunca eksik canının %17'si (+%1/100 YG) kadar iyileşirsin. (12 sn)",
				"Dosta ya da kendine 2,5 sn 80-280 (+%60 YG) kalkan ve 2 sn %40 hareket hızı. "
						+ "Güçlü: kalkan +45-165 (+%45 YG); hedefin çevresindeki dost şampiyonlara da 45-165 (+%45 YG) kalkan ve %15 hız. (10-8 sn)",
				"Sonraki 8 sn içinde kullandığın temel yetenek güçlenir. 1. seviyede açıktır, 1/6/11/16'da derece alır. (40-34 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case KURE -> Nisan.cizgi(lolBlok(KURE, "menzil"), lolBlok(KURE, aktifSureler != null && aktifSureler[MANTRA] > 0 ? "rGenislik" : "genislik"));
			case ODAK -> Nisan.hedef(lolBlok(ODAK, "menzil"));
			case CESARET -> Nisan.dost(lolBlok(CESARET, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case KURE -> 7 * 20;
			case ODAK -> 12 * 20;
			case CESARET -> 9 * 20;
			case MANTRA -> 38 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		if (durum.statlar == null) return false;
		Veri v = durum.veri();
		return switch (slot) {
			case KURE -> kure(oyuncu, durum, v);
			case ODAK -> odak(oyuncu, durum, v);
			case CESARET -> cesaret(oyuncu, durum, v);
			case MANTRA -> mantra(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Ortak --------------------------------------------------------------------------------------------------------------

	/** Güçlü yeteneğin ultinin derecesine bağlı sayısı. */
	private static double r(PlayerState durum, int slot, String anahtar) {
		return durum.statlar == null ? 0 : durum.statlar.veri.yetenek(slot).d(anahtar, durum.derece(MANTRA));
	}

	private static boolean sampiyonMu(LivingEntity e) {
		return e instanceof ServerPlayer || e instanceof Kukla;
	}

	/** Söz harcanır mı? (sürüyorsa harcanır: true) */
	private static boolean sozHarca(ServerPlayer oyuncu, Veri v) {
		if (!v.mantra || oyuncu.level().getGameTime() > v.mantraBitis) return false;
		v.mantra = false;
		if (v.mantraGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.mantraGorsel, oyuncu.position());
		v.mantraGorsel = 0;
		return true;
	}

	/** Pasif: rakip şampiyona isabet eden hasarlı yetenek → Sözün Gücü beklemesi −4 sn. */
	private static void kor(PlayerState durum, LivingEntity e) {
		if (!sampiyonMu(e) || durum.statlar == null) return;
		int indir = (int) Math.round(durum.statlar.veri.pasif.d("indirim") * 20);
		durum.sayaclar[MANTRA] = Math.max(0, durum.sayaclar[MANTRA] - indir);
	}

	private static void hasarVer(ServerPlayer oyuncu, PlayerState durum, LivingEntity e, double miktar) {
		Hasar.yetenek(oyuncu, e, miktar, Hasar.Tur.BUYU);
		kor(durum, e);
	}

	// --- 1: Alev Küresi ------------------------------------------------------------------------------------------------------

	private boolean kure(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		boolean guclu = sozHarca(oyuncu, v);
		Vec3 yon = oyuncu.getLookAngle();
		Zamanlayici.sonra(oyuncu, durum.tick(KURE, "gecikme"), () -> {
			if (!oyuncu.isAlive()) return;
			ServerLevel level = oyuncu.level();
			double r = durum.blok(KURE, "yaricap");
			double hasar = durum.d(KURE, "hasar") + durum.ap() * durum.d(KURE, "apOrani")
					+ (guclu ? r(durum, KURE, "rHasar") + durum.ap() * durum.d(KURE, "rApOrani") : 0);
			double genislik = durum.blok(KURE, guclu ? "rGenislik" : "genislik");
			Vec3 bas = Hedefleme.namlu(oyuncu, 0.6, 0.3, 0.2);
			Mermi.firlat(new Mermi(oyuncu, bas, yon, durum.blok(KURE, "hiz") / 20, durum.blok(KURE, "menzil"))
					.genislik(genislik / 2 + 0.25)
					.maksIsabet(1)
					.gorsel(guclu ? STIL_MB_KURE_G : STIL_MB_KURE, guclu ? 0.75F : 0.5F)
					.isabet((ilk, m) -> {
						for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, m.konum(), r, 3)) {
							if (e instanceof Yapi) continue;
							hasarVer(oyuncu, durum, e, hasar);
							if (e.isAlive()) KitleKontrol.yavaslat(e, durum.tick(KURE, "yavasSure"), durum.d(KURE, "yavas"));
						}
						GorselEfekt.patlama(level, STIL_MB_PATLAMA, m.konum(), r, 9);
						level.playSound(null, m.konum().x, m.konum().y, m.konum().z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0F, 1.1F);
					})
					.bitince(son -> {
						if (guclu) alevAlani(oyuncu, durum, son);
					}));
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.8F, 1.3F);
		});
		return true;
	}

	/** Güçlü kürenin alanı: içindekiler yavaşlar, süre sonunda patlar. */
	private void alevAlani(ServerPlayer oyuncu, PlayerState durum, Vec3 nokta) {
		ServerLevel level = oyuncu.level();
		double r = durum.blok(KURE, "yaricap");
		int sure = durum.tick(KURE, "rAlanSure");
		double patlama = r(durum, KURE, "rPatlama") + durum.ap() * durum.d(KURE, "rPatlamaApOrani");
		double yavas = durum.d(KURE, "rAlanYavas");
		Alan a = new Alan(oyuncu, nokta, r, sure).aralik(5)
				.dusmanlara(e -> {
					if (!(e instanceof Yapi)) KitleKontrol.yavaslat(e, 7, yavas);
				})
				.bitince(al -> {
					for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, al.merkez, r, 3)) {
						if (!(e instanceof Yapi)) hasarVer(oyuncu, durum, e, patlama);
					}
					GorselEfekt.patlama(level, STIL_MB_PATLAMA, al.merkez.add(0, 0.5, 0), r * 1.1, 10);
					level.playSound(null, al.merkez.x, al.merkez.y, al.merkez.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6F, 1.4F);
				});
		Alan.koy(a);
		GorselEfekt.yer(level, STIL_MB_ALAN, a.merkez, r, sure);
	}

	// --- 2: Odak Bağı --------------------------------------------------------------------------------------------------------

	private boolean odak(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = Hedefleme.nisanAlinan(oyuncu, durum.blok(ODAK, "menzil") + 1);
		if (hedef == null || hedef instanceof Yapi) return false;
		boolean guclu = sozHarca(oyuncu, v);
		Zamanlayici.sonra(oyuncu, durum.tick(ODAK, "gecikme"), () -> {
			if (!oyuncu.isAlive() || !hedef.isAlive()) return;
			ServerLevel level = oyuncu.level();
			double hasar = durum.d(ODAK, "hasar") + durum.ap() * durum.d(ODAK, "apOrani");
			hasarVer(oyuncu, durum, hedef, hasar);
			if (guclu) yenilen(oyuncu, durum);
			if (!hedef.isAlive()) return;
			int sure = durum.tick(ODAK, "sure");
			String takim = Takimlar.takimi(oyuncu);
			if (takim != null) EkGorus.aciga(takim, hedef, Mac.oyunSuresi() + sure);
			if (v.bag != null) v.bag.kes();
			v.bag = Bag.kur(oyuncu, hedef, durum.blok(ODAK, "kopma"), sure, STIL_MB_BAG, 0.12)
					.bitince(b -> {
						hasarVer(oyuncu, durum, hedef, hasar);
						int kok = durum.tick(ODAK, "kok") + (guclu ? (int) Math.round(r(durum, ODAK, "rKok") * 20) : 0);
						if (hedef.isAlive()) {
							KitleKontrol.kokle(hedef, kok);
							GorselEfekt.varlik(level, STIL_MB_KOK, hedef, 1, kok);
							if (takim != null) EkGorus.aciga(takim, hedef, Mac.oyunSuresi() + kok);
						}
						if (guclu) yenilen(oyuncu, durum);
						level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.0F, 0.7F);
					})
					.kopunca(b -> level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.8F, 1.2F));
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6F, 1.6F);
		});
		return true;
	}

	/** Güçlü Odak Bağı: eksik canın %17'si (+%1/100 YG) kadar iyileşme (LoL ölçeğinde). */
	private static void yenilen(ServerPlayer oyuncu, PlayerState durum) {
		double azami = Hasar.lolCan(oyuncu), simdi = Hasar.lolCan(oyuncu, oyuncu.getHealth());
		double oran = durum.d(ODAK, "rIyilesme") + durum.ap() * durum.d(ODAK, "rIyilesmeApOrani");
		double miktar = Math.max(0, azami - simdi) * oran;
		if (miktar > 0) Destek.iyilestir(oyuncu, (float) miktar);
	}

	// --- 3: Cesaret Kalkanı --------------------------------------------------------------------------------------------------

	private boolean cesaret(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = Hedefleme.nisanAlinanDost(oyuncu, durum.blok(CESARET, "menzil") + 1);
		if (hedef == null) hedef = oyuncu;
		boolean guclu = sozHarca(oyuncu, v);
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		int sure = durum.tick(CESARET, "sure");
		double kalkan = durum.d(CESARET, "kalkan") + durum.ap() * durum.d(CESARET, "apOrani")
				+ (guclu ? r(durum, CESARET, "rKalkan") + durum.ap() * durum.d(CESARET, "rApOrani") : 0);
		Destek.kalkan(hedef, (float) kalkan, sure, "mb_e");
		hizVer(hedef, durum.d(CESARET, "hiz"), durum.tick(CESARET, "hizSure"), simdi);
		GorselEfekt.varlik(level, STIL_MB_KALKAN, hedef, guclu ? 1.4 : 1, sure);
		if (guclu) {
			double yan = r(durum, CESARET, "rYanKalkan") + durum.ap() * durum.d(CESARET, "rYanApOrani");
			for (LivingEntity d : KitleKontrol.alandakiDostlar(oyuncu, hedef.position(), durum.blok(CESARET, "rYaricap"), 4)) {
				if (d == hedef || !sampiyonMu(d)) continue;
				Destek.kalkan(d, (float) yan, sure, "mb_e_yan");
				hizVer(d, durum.d(CESARET, "rYanHiz"), durum.tick(CESARET, "hizSure"), simdi);
				GorselEfekt.varlik(level, STIL_MB_KALKAN, d, 1, sure);
			}
		}
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8F, 1.5F);
		return true;
	}

	private static void hizVer(LivingEntity e, double oran, int sure, long simdi) {
		Statlar st = Hasar.statlar(e);
		if (st != null) st.geciciEkle("hareket", "mb_e_hiz", oran, sure, simdi);
	}

	// --- 4: Sözün Gücü -------------------------------------------------------------------------------------------------------

	private boolean mantra(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		int sure = durum.tick(MANTRA, "sure");
		v.mantra = true;
		v.mantraBitis = level.getGameTime() + sure;
		if (v.mantraGorsel > 0) GorselEfekt.bitir(level, v.mantraGorsel, oyuncu.position());
		v.mantraGorsel = GorselEfekt.varlik(level, STIL_MB_MANTRA, oyuncu, 1, sure);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0F, 1.2F);
		return true;
	}

	// --- Tick / HUD ----------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		if (v.mantra && simdi > v.mantraBitis) sozHarca(oyuncu, v);
		if (v.bag != null && !v.bag.aktif()) v.bag = null;
		// Bot: menzildeki rakip şampiyona yetenek atmadan önce sözü açar (genel yetenek seçimi sonra güçlü yeteneği atar)
		if (oyuncu instanceof com.kuzencraft.sampiyonlar.mac.Bot && !v.mantra && durum.sayaclar[MANTRA] <= 0 && simdi >= v.botMantra
				&& durum.statlar.derece[MANTRA] > 0 && (durum.sayaclar[KURE] <= 0 || durum.sayaclar[ODAK] <= 0)) {
			v.botMantra = simdi + 20;
			double menzil = durum.blok(KURE, "menzil") * 0.9;
			boolean rakip = false;
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), menzil, 6)) {
				if (sampiyonMu(e)) {
					rakip = true;
					break;
				}
			}
			if (rakip) AbilityManager.useAbility(oyuncu, new YetenekKullanPayload(MANTRA, 0, 0));
		}
	}

	private void sifirla(ServerPlayer oyuncu, Veri v) {
		sozHarca(oyuncu, v);
		v.mantra = false;
		if (v.bag != null) v.bag.kes();
		v.bag = null;
	}

	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		sifirla(oyuncu, v);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		Zamanlayici.temizle(oyuncu);
		sifirla(oyuncu, v);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		int bag = v.bag != null && v.bag.aktif() ? v.bag.kalan() : 0;
		int soz = 0;
		if (v.mantra && durum.statlar != null) soz = 1;
		return new int[] {0, bag, 0, soz};
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	public static boolean sozAcik(PlayerState durum) {
		Veri v = durum.veri();
		return v.mantra;
	}

	public static Bag bag(PlayerState durum) {
		Veri v = durum.veri();
		return v.bag;
	}
}
