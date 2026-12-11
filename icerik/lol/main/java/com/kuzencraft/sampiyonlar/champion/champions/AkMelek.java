package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.Olumsuzluk;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Ak Melek (Kayle esinli): savaştıkça kanatları açılan, seviyeyle göğe yükselen adalet meleği. Orta ve üst koridorda oynanır.
 * <ul>
 *   <li>Pasif – İlahi Yükseliş: her vuruş bir Gayret yığını (5 sn, en çok 5; yığın başı %6 saldırı hızı; 5 yığında %10 hız).
 *       6. seviyede menzil 525'e çıkar (uzak saldırı), 11. seviyede 5 yığındayken vuruşlar ileri alev dalgası atar,
 *       16. seviyede menzil 625 ve Gayret hep dolu.</li>
 *   <li>1 – Işık Patlaması: ışık kılıcı ilk düşmanda durup artı biçiminde genişler: alandaki bütün düşmanlara hasar,
 *       yavaşlatma, %15 zırh ve büyü direnci azaltma.</li>
 *   <li>2 – Göksel Lütuf: kendini ve bir dostu iyileştirir, ikinize kısa süre hız verir.</li>
 *   <li>3 – Yıldız Ateşi Kılıcı: vuruşlar ek büyü hasarı verir; etkin: sonraki vuruş eksik canın yüzdesi kadar vurur
 *       (6. seviyeden önce menzili 525).</li>
 *   <li>4 – İlahi Yargı: dostu ya da kendini 2,5 sn ölümsüz kılar ({@link Olumsuzluk}); sonra çevresine kılıçlar yağar.</li>
 * </ul>
 * Işık Patlaması rüzgar duvarına takılır ({@link Mermi}).
 */
@KayitSirasi(35)
@StilAraligi(14300)
public class AkMelek extends Champion {
	// Görsel stiller (14300-14399; çizimleri istemcide client/efekt/stil/AkMelekEfektleri)
	public static final int STIL_AM_ISIK = 14301;        // Işık Patlaması: altın ışık kılıcı (mermi)
	public static final int STIL_AM_OK = 14302;          // uzak normal vuruş: küçük altın-beyaz ışık oku (mermi)
	public static final int STIL_AM_ISABET = 14303;      // altın ışık isabeti (patlama)
	public static final int STIL_AM_SIFA = 14304;        // Göksel Lütuf: yükselen altın tüyler (patlama)
	public static final int STIL_AM_BAG = 14305;         // Göksel Lütuf: Ak Melek'ten dosta altın ışık (bağ)
	public static final int STIL_AM_ALEV = 14306;        // Yıldız Ateşi Kılıcı etkin: elde alevli kılıç parıltısı (varlık)
	public static final int STIL_AM_KALKAN = 14307;      // İlahi Yargı: hedefi saran altın kubbe + yerde yarıçap halkası (varlık, boyut = yarıçap)
	public static final int STIL_AM_KILIC = 14308;       // İlahi Yargı: gökten inen alevli altın kılıç (sütun)
	public static final int STIL_AM_YARGI = 14309;       // İlahi Yargı patlaması: yerde altın-turuncu ışık halkası (patlama, boyut = yarıçap)
	public static final int STIL_AM_DALGA = 14310;       // 11. seviye alev dalgası: ileri akan turuncu-altın dalga (ışın)
	public static final int STIL_AM_KANAT = 14311;       // 5 Gayret: sırtta altın parıltı (varlık; kanatları 3B model açar)
	/** 3B model görünüş bayrağı ({@code ModelBayraklari}): 5 Gayret yığınında kanatlar tam açılır (istemcide AkMelekModeli). */
	public static final int BAYRAK_KANAT = 0;

	private static final int ISIK = 0, LUTUF = 1, KILIC = 2, YARGI = 3;

	public AkMelek() {
		super("ak_melek", "Kayle");
	}

	static final class Yargi {
		final LivingEntity hedef;
		int kalan;

		Yargi(LivingEntity hedef, int kalan) {
			this.hedef = hedef;
			this.kalan = kalan;
		}
	}

	static final class Veri {
		int yigin;
		long yiginBitis;
		long kilicBitis;
		int kanatGorsel;
		final List<Yargi> yargilar = new ArrayList<>();
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Işık Patlaması", "Göksel Lütuf", "Yıldız Ateşi Kılıcı", "İlahi Yargı"};
	}

	@Override
	public String rol() {
		return "Büyücü · Dövüşçü (Orta · Üst)";
	}

	@Override
	public String[] pasif() {
		return new String[] {"İlahi Yükseliş",
				"Her vuruş 5 sn'lik bir Gayret yığını verir (en çok 5): yığın başına %6 saldırı hızı, 5 yığında %10 hareket hızı. "
						+ "6. seviye: menzil 525 (uzak saldırı). 11. seviye: 5 yığındayken vuruşların ileri 20-41 (+%10 bonus SG +%25 YG) "
						+ "büyü hasarlı alev dalgası atar. 16. seviye: menzil 625 ve Gayret hep dolu."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Önüne ışık kılıcı atarsın: ilk düşmanda genişler, çevresindeki bütün düşmanlar 60-180 (+%60 bonus SG +%50 YG) büyü alır, 2 sn %25-45 yavaşlar, zırhı ve büyü "
						+ "direnci 4 sn %15 düşer. (10-8 sn)",
				"Nişangahtaki dostu (yoksa yakındaki canı en düşük dostu) ve kendini 55-155 (+%25 YG) iyileştirirsin; ikiniz 2 sn "
						+ "%24-40 (+100 YG başına %8) hızlanırsınız. (15 sn)",
				"Vuruşların 15-35 (+%10 bonus SG +%20 YG) ek büyü verir. Etkin: 6 sn içindeki sonraki vuruşun hedefin eksik canının "
						+ "%8-10'u (+100 YG başına %1,5) büyü hasarı verir (canavarlara en çok 400); 6. seviyeden önce menzili 525. (8-6 sn)",
				"Nişangahtaki dostu (yoksa kendini) 2,5 sn ölümsüz kılarsın; süre sonunda çevresine kılıçlar yağar: 200-400 (+%100 "
						+ "bonus SG +%70 YG) büyü. (140-80 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case ISIK -> Nisan.cizgi(lolBlok(ISIK, "menzil"), lolBlok(ISIK, "genislik"));
			case LUTUF -> Nisan.dost(lolBlok(LUTUF, "menzil"));
			case YARGI -> Nisan.dost(lolBlok(YARGI, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case ISIK -> 10 * 20;
			case LUTUF -> 15 * 20;
			case KILIC -> 8 * 20;
			case YARGI -> 140 * 20;
			default -> 0;
		};
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.yigin;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return yuk <= 0 ? null : "✦ " + yuk;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case ISIK -> isik(oyuncu, durum);
			case LUTUF -> lutuf(oyuncu, durum);
			case KILIC -> kilic(oyuncu, durum, v);
			case YARGI -> yargi(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Pasif: İlahi Yükseliş -----------------------------------------------------------------------------------------

	private static int seviye(PlayerState durum) {
		return durum.statlar == null ? 1 : durum.statlar.seviye;
	}

	private static boolean esik(PlayerState durum, int i) {
		return durum.statlar != null && seviye(durum) >= durum.statlar.veri.pasif.d("seviyeler", i);
	}

	/** Seviyeden gelen ek menzil (blok): 6. seviye +350, 16. seviye +100 daha. */
	private static double seviyeMenzili(PlayerState durum) {
		if (durum.statlar == null) return 0;
		var p = durum.statlar.veri.pasif;
		double m = 0;
		if (esik(durum, 1)) m += p.d("menzil6");
		if (esik(durum, 3)) m += p.d("menzil16");
		return LolVeri.blok(m);
	}

	private boolean kilicAktif(ServerPlayer oyuncu, Veri v) {
		return oyuncu.level().getGameTime() < v.kilicBitis;
	}

	/**
	 * Her hedefe geçerli ek menzil: seviye menzili ve (6. seviyeden önce) etkin Yıldız Ateşi Kılıcı'nın 525 menzili. İstemcideki
	 * menzil halkası, istemcinin hedef araması ve botlar bunu kullanır; sunucu doğrulaması da aynı değeri kullanır.
	 */
	@Override
	public double surekliEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return azamiEkSaldiriMenzili(oyuncu, durum);
	}

	/** Yıldız Ateşi Kılıcı etkinken (6. seviyeden önce) vuruş 525 menzilden atılır. */
	@Override
	public double ekSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		return azamiEkSaldiriMenzili(oyuncu, durum);
	}

	/** Seviye menzili + (6. seviyeden önce) etkin Yıldız Ateşi Kılıcı'nın 525 menzili. Saldırı denetimi bunu kullanır. */
	@Override
	public double azamiEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return 0;
		if (esik(durum, 1) || !kilicAktif(oyuncu, v)) return seviyeMenzili(durum);
		return Math.max(0, durum.blok(KILIC, "menzil") - durum.statlar.menzilBlok());
	}

	@Override
	public boolean uzakSaldiri(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		if (esik(durum, 1)) return true;
		Veri v = durum.veri();
		// Güçlü vuruş 200 birimden uzaktaki hedefe uzak saldırı olarak gider (LoL)
		return kilicAktif(oyuncu, v) && hedef != null && oyuncu.distanceTo(hedef) - hedef.getBbWidth() / 2 > LolVeri.blok(200);
	}

	@Override
	public int saldiriGorseli(ServerPlayer oyuncu, PlayerState durum) {
		return STIL_AM_OK;
	}

	@Override
	public double saldiriGorselBoyutu(ServerPlayer oyuncu, PlayerState durum) {
		return 0.45;
	}

	/** Gayret yığınlarının saldırı/hareket hızı bonuslarını tazeler. */
	private void gayretUygula(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Statlar st = durum.statlar;
		if (st == null) return;
		var p = st.veri.pasif;
		long simdi = oyuncu.level().getGameTime();
		int kalan = (int) Math.max(1, v.yiginBitis - simdi);
		st.geciciEkle("saldiriHizi", "am_gayret", p.d("yiginSh") * v.yigin, kalan, simdi);
		if (v.yigin >= (int) p.d("maksYigin")) st.geciciEkle("hareket", "am_gayret_hiz", p.d("hiz"), kalan, simdi);
		else st.geciciKaldir("am_gayret_hiz");
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		Statlar st = durum.statlar;
		if (st == null) return;
		var p = st.veri.pasif;
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		int maks = (int) p.d("maksYigin");
		boolean doluydu = v.yigin >= maks;
		v.yigin = Math.min(maks, v.yigin + 1);
		v.yiginBitis = simdi + Math.round(p.d("yiginSure") * 20);
		gayretUygula(oyuncu, durum, v);
		if (!(hedef instanceof Yapi) && hedef.isAlive()) {
			// Yıldız Ateşi Kılıcı: her vuruş ek büyü; etkinse eksik canın yüzdesi
			if (st.derece[KILIC] > 0) {
				double ek = durum.d(KILIC, "hasar") + durum.bonusAd() * durum.d(KILIC, "bonusAdOrani") + durum.ap() * durum.d(KILIC, "apOrani");
				Hasar.procHasar(oyuncu, hedef, ek, Hasar.Tur.BUYU);
			}
			if (kilicAktif(oyuncu, v) && hedef.isAlive()) {
				v.kilicBitis = 0;
				double oran = durum.d(KILIC, "eksikOran") + durum.ap() * durum.d(KILIC, "eksikApOrani");
				double eksik = Hasar.lolOlcekli(hedef) ? hedef.getMaxHealth() - hedef.getHealth()
						: (hedef.getMaxHealth() - hedef.getHealth()) * Hasar.VANILLA_OLCEK;
				double ek = oran * eksik;
				if (hedef instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari || hedef instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar) {
					ek = Math.min(ek, durum.d(KILIC, "canavarSinir"));
				}
				if (ek > 0) Hasar.procHasar(oyuncu, hedef, ek, Hasar.Tur.BUYU);
				GorselEfekt.patlama(level, STIL_AM_ISABET, hedef.position().add(0, hedef.getBbHeight() * 0.6, 0), 1.4, 10);
			}
		}
		// 11. seviye: Gayret doluyken alev dalgası (3 kutu, toplam 18°)
		if (esik(durum, 2) && (doluydu || v.yigin >= maks)) dalga(oyuncu, durum, hedef);
	}

	private void dalga(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		var p = durum.statlar.veri.pasif;
		ServerLevel level = oyuncu.level();
		Vec3 yon = hedef.position().subtract(oyuncu.position());
		yon = new Vec3(yon.x, 0, yon.z);
		if (yon.lengthSqr() < 1.0E-4) yon = new Vec3(oyuncu.getLookAngle().x, 0, oyuncu.getLookAngle().z);
		yon = yon.normalize();
		double uz = LolVeri.blok(p.d("dalgaMenzil")), gen = LolVeri.blok(p.d("dalgaGenislik"));
		Vec3 bas = oyuncu.position().add(0, 1.0, 0).subtract(yon.scale(LolVeri.blok(75)));
		double yarimAci = Math.toRadians(p.d("dalgaAci") / 2);
		Set<LivingEntity> vurulan = new LinkedHashSet<>();
		for (double a : new double[] {-yarimAci, 0, yarimAci}) {
			double c = Math.cos(a), s = Math.sin(a);
			Vec3 y = new Vec3(yon.x * c - yon.z * s, 0, yon.x * s + yon.z * c);
			vurulan.addAll(Hedefleme.cizgidekiDusmanlar(oyuncu, bas, y, uz, gen));
			if (a == 0) GorselEfekt.isin(level, STIL_AM_DALGA, bas, bas.add(y.scale(uz)), gen, 8);
		}
		double hasar = LolVeri.seviyeArasi(p.d("dalgaHasar", 1), p.d("dalgaHasar", 2), seviye(durum))
				+ durum.bonusAd() * p.d("dalgaBonusAd") + durum.ap() * p.d("dalgaAp");
		for (LivingEntity e : vurulan) {
			if (!(e instanceof Yapi)) Hasar.procHasar(oyuncu, e, hasar, Hasar.Tur.BUYU);
		}
	}

	// --- 1: Işık Patlaması ---------------------------------------------------------------------------------------------

	private boolean isik(ServerPlayer oyuncu, PlayerState durum) {
		ServerLevel level = oyuncu.level();
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0).add(bakis.scale(0.6));
		double hasar = durum.d(ISIK, "hasar") + durum.bonusAd() * durum.d(ISIK, "bonusAdOrani") + durum.ap() * durum.d(ISIK, "apOrani");
		Mermi.firlat(new Mermi(oyuncu, bas, bakis, durum.blok(ISIK, "hiz") / 20, durum.blok(ISIK, "menzil"))
				.genislik(durum.blok(ISIK, "genislik") / 2 + 0.2)
				.maksIsabet(1)
				.gorsel(STIL_AM_ISIK, 0.8F)
				.isabet((e, m) -> isikPatlamasi(oyuncu, durum, e, bakis, hasar)));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, 1.3F);
		return true;
	}

	/**
	 * LoL: kılıç ilk çarptığı düşmanda durur ve genişler; isabet noktasının 100 birim önünü merkez alan artı biçimli alandaki
	 * bütün düşmanlar hasar, yavaşlatma ve direnç azaltma alır (orta daire 100, yanlar 150 × 125, geri 100 × 90, ileri 400 × 90).
	 */
	private void isikPatlamasi(ServerPlayer oyuncu, PlayerState durum, LivingEntity ilk, Vec3 bakis, double hasar) {
		ServerLevel level = oyuncu.level();
		Vec3 yon = new Vec3(bakis.x, 0, bakis.z);
		if (yon.lengthSqr() < 1.0E-4) yon = new Vec3(1, 0, 0);
		yon = yon.normalize();
		Vec3 yan = new Vec3(-yon.z, 0, yon.x);
		Vec3 merkez = ilk.position().add(yon.scale(durum.blok(ISIK, "patlamaOne")));
		Vec3 orta = merkez.add(0, ilk.getBbHeight() * 0.5, 0);
		Set<LivingEntity> vurulan = new LinkedHashSet<>();
		vurulan.add(ilk);
		vurulan.addAll(KitleKontrol.alandakiDusmanlar(oyuncu, merkez, durum.blok(ISIK, "patlamaYaricap"), 3));
		double yanU = durum.blok(ISIK, "yanUzunluk"), yanG = durum.blok(ISIK, "yanGenislik") / 2;
		vurulan.addAll(Hedefleme.cizgidekiDusmanlar(oyuncu, orta, yan, yanU, yanG));
		vurulan.addAll(Hedefleme.cizgidekiDusmanlar(oyuncu, orta, yan.scale(-1), yanU, yanG));
		vurulan.addAll(Hedefleme.cizgidekiDusmanlar(oyuncu, orta, yon.scale(-1), durum.blok(ISIK, "geriUzunluk"), durum.blok(ISIK, "geriGenislik") / 2));
		vurulan.addAll(Hedefleme.cizgidekiDusmanlar(oyuncu, orta, yon, durum.blok(ISIK, "ileriUzunluk"), durum.blok(ISIK, "ileriGenislik") / 2));
		long simdi = level.getGameTime();
		int sure = durum.tick(ISIK, "azaltmaSure");
		for (LivingEntity e : vurulan) {
			if (e instanceof Yapi || !e.isAlive()) continue;
			Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
			KitleKontrol.yavaslat(e, durum.tick(ISIK, "yavasSure"), durum.d(ISIK, "yavas"));
			Statlar hs = Hasar.statlar(e);
			if (hs != null) {
				hs.geciciEkle("zirhAzaltma", "am_q", durum.d(ISIK, "direncAzaltma"), sure, simdi);
				hs.geciciEkle("buyuDirenciAzaltma", "am_q", durum.d(ISIK, "direncAzaltma"), sure, simdi);
			}
			GorselEfekt.patlama(level, STIL_AM_ISABET, e.position().add(0, e.getBbHeight() * 0.6, 0), 1.2, 8);
		}
		// Artı biçimli genişleme
		GorselEfekt.isin(level, STIL_AM_ISIK, orta.subtract(yan.scale(yanU)), orta.add(yan.scale(yanU)), yanG, 8);
		GorselEfekt.isin(level, STIL_AM_ISIK, orta.subtract(yon.scale(durum.blok(ISIK, "geriUzunluk"))),
				orta.add(yon.scale(durum.blok(ISIK, "ileriUzunluk"))), durum.blok(ISIK, "ileriGenislik") / 2, 8);
		GorselEfekt.patlama(level, STIL_AM_ISABET, orta, durum.blok(ISIK, "patlamaYaricap") + 0.6, 10);
	}

	// --- 2: Göksel Lütuf -----------------------------------------------------------------------------------------------

	/** Nişangahtaki dost; yoksa menzildeki canı en düşük dost şampiyon (kendin hariç); yoksa null. */
	private static LivingEntity dostSec(ServerPlayer oyuncu, double menzil) {
		if (Hedefleme.kendineAtis()) return null;
		LivingEntity d = Hedefleme.nisanAlinanDost(oyuncu, menzil + 1.2);
		if (d != null) return d;
		LivingEntity en = null;
		for (LivingEntity e : KitleKontrol.alandakiDostlar(oyuncu, oyuncu.position(), menzil, 4)) {
			if (e == oyuncu || !Katilim.sampiyonMu(e)) continue;
			if (en == null || e.getHealth() / e.getMaxHealth() < en.getHealth() / en.getMaxHealth()) en = e;
		}
		return en;
	}

	private boolean lutuf(ServerPlayer oyuncu, PlayerState durum) {
		ServerLevel level = oyuncu.level();
		LivingEntity dost = dostSec(oyuncu, durum.blok(LUTUF, "menzil"));
		double iy = durum.d(LUTUF, "iyilesme") + durum.ap() * durum.d(LUTUF, "apOrani");
		double hiz = durum.d(LUTUF, "hiz") + durum.ap() * durum.d(LUTUF, "hizAp");
		int sure = durum.tick(LUTUF, "sure");
		List<LivingEntity> l = new ArrayList<>();
		l.add(oyuncu);
		if (dost != null) l.add(dost);
		for (LivingEntity e : l) {
			Destek.iyilestir(e, (float) iy);
			Statlar hs = Hasar.statlar(e);
			if (hs != null) hs.geciciEkle("hareket", "am_w", hiz, sure, level.getGameTime());
			GorselEfekt.patlama(level, STIL_AM_SIFA, e.position().add(0, 0.2, 0), 1.2, 16);
		}
		if (dost != null) GorselEfekt.bag(level, STIL_AM_BAG, oyuncu, dost, 0.3, 10);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.4F, 1.2F);
		return true;
	}

	// --- 3: Yıldız Ateşi Kılıcı -------------------------------------------------------------------------------------

	private boolean kilic(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		int sure = durum.tick(KILIC, "sure");
		v.kilicBitis = oyuncu.level().getGameTime() + sure;
		GorselEfekt.varlik(oyuncu.level(), STIL_AM_ALEV, oyuncu, 1, sure);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.8F, 1.6F);
		return true;
	}

	// --- 4: İlahi Yargı --------------------------------------------------------------------------------------------------

	private boolean yargi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = Hedefleme.nisanAlinanDost(oyuncu, durum.blok(YARGI, "menzil") + 1.2);
		if (hedef == null) hedef = oyuncu;
		int sure = durum.tick(YARGI, "sure");
		Olumsuzluk.ver(hedef, sure);
		v.yargilar.add(new Yargi(hedef, sure));
		ServerLevel level = oyuncu.level();
		GorselEfekt.varlik(level, STIL_AM_KALKAN, hedef, durum.blok(YARGI, "yaricap"), sure);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.4F, 1.4F);
		return true;
	}

	private void yargiBitti(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		ServerLevel level = oyuncu.level();
		if (hedef.level() != level) return;
		Vec3 m = hedef.position();
		double r = durum.blok(YARGI, "yaricap");
		double hasar = durum.d(YARGI, "hasar") + durum.bonusAd() * durum.d(YARGI, "bonusAdOrani") + durum.ap() * durum.d(YARGI, "apOrani");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, m, r, 4)) {
			Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
		}
		// Gökten kılıçlar: ortada bir, çevrede halka
		GorselEfekt.sutun(level, STIL_AM_KILIC, m, 0.5, 14, 16);
		for (int i = 0; i < 8; i++) {
			double a = i * Math.PI / 4;
			GorselEfekt.sutun(level, STIL_AM_KILIC, m.add(Math.cos(a) * r * 0.7, 0, Math.sin(a) * r * 0.7), 0.35, 14, 16);
		}
		GorselEfekt.patlama(level, STIL_AM_YARGI, m.add(0, 0.1, 0), r, 16);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 1.0F, 1.4F);
	}

	// --- Tick ----------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		Statlar st = durum.statlar;
		if (st == null) return;
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		int maks = (int) st.veri.pasif.d("maksYigin");
		if (esik(durum, 3)) {
			// 16. seviye: Gayret hep dolu
			if (v.yigin < maks || v.yiginBitis - simdi < Math.round(st.veri.pasif.d("mcDoluYenileme") * 20)) {
				v.yigin = maks;
				v.yiginBitis = simdi + Math.round(st.veri.pasif.d("mcDoluSure") * 20);
				gayretUygula(oyuncu, durum, v);
			}
		} else if (v.yigin > 0 && simdi >= v.yiginBitis) {
			v.yigin = 0;
			st.geciciKaldir("am_gayret");
			st.geciciKaldir("am_gayret_hiz");
		}
		// 5 yığında (Coşku) kanatlar: 3B modelde açılır (görünüş bayrağı, yalnız değişince yazılır), parıltı efekti
		com.kuzencraft.sampiyonlar.champion.ModelBayraklari.ayarla(oyuncu, BAYRAK_KANAT, v.yigin >= maks);
		if (v.yigin >= maks && simdi % 20 == 0) GorselEfekt.varlik(level, STIL_AM_KANAT, oyuncu, 1, 22);
		for (Iterator<Yargi> it = v.yargilar.iterator(); it.hasNext();) {
			Yargi y = it.next();
			if (--y.kalan <= 0) {
				it.remove();
				yargiBitti(oyuncu, durum, y.hedef);
			}
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		v.yigin = 0;
		v.yargilar.clear();
		if (durum.statlar != null) {
			durum.statlar.geciciKaldir("am_gayret");
			durum.statlar.geciciKaldir("am_gayret_hiz");
		}
	}

	// --- Testler için ----------------------------------------------------------------------------------------------------

	public static int gayret(PlayerState durum) {
		Veri v = durum.veri();
		return v.yigin;
	}

	public static boolean kilicHazir(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return oyuncu.level().getGameTime() < v.kilicBitis;
	}
}
