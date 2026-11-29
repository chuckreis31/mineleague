package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Alan;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.HedefliAtis;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Korsan Kraliçe (Korsan Kraliçe esinli): iki tabancalı, gemisinin güvertesinden kurşun yağdıran korsan kaptanı.
 * <ul>
 *   <li>Pasif – Aşk Dokunuşu: yeni bir hedefe ilk vuruş SG'nin %50-100'ü ek fiziksel hasar (minyonlara yarısı, yapılara
 *       yok); işaret başka düşmana vurunca geçer. Her yeni işaret Güverte Edası'nın beklemesini 2 sn kısaltır.</li>
 *   <li>1 – Çifte Atış: nişangahtaki hedefe kurşun, arkasındaki bir düşmana seker (500 birim, öncelik dar koni). İlk hedef
 *       ölürse sekme kritik vurur (%150). İki isabet de isabet etkilerini ve Aşk Dokunuşu'nu uygular.</li>
 *   <li>2 – Salınım: 4 sn hasar almazsan +30-50, 3 sn sonra +60-100 hareket hızı; basınca hemen tamamı ve 4 sn +%40-100
 *       saldırı hızı.</li>
 *   <li>3 – Yağmur Yağdır: 0,25 sn sonra nişan noktasına 2 sn kurşun yağar: toplam 90-210 (+%120 YG) büyü, %40 yavaşlatma.</li>
 *   <li>4 – Kurşun Zamanı: 3 sn kanal (yerinde kalır); önündeki 30 derecelik koniye 14/16/18 dalga kurşun, dalga başı 20-40
 *       (+%60 SG +%25 YG) fiziksel, dalgalar ayrı ayrı kritik vurur (%145). Kurşunlar rüzgar duvarına ve duvara takılır.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → korsan_kralice}).
 */
@KayitSirasi(45)
@StilAraligi(6500)
public class KorsanKralice extends Champion {
	// Görsel stiller (6500-6599; çizimleri istemcide client/efekt/stil/KorsanKraliceEfektleri)
	public static final int STIL_KRK_KURSUN = 6501;      // Çifte Atış / normal vuruş: altın kurşun, kızıl iz (mermi)
	public static final int STIL_KRK_ATIS = 6502;        // namlu flaşı, kurşun isabeti (patlama)
	public static final int STIL_KRK_YAGMUR = 6503;      // Yağmur Yağdır: yerde altın halka + yağan kurşun çizgileri (yer)
	public static final int STIL_KRK_DALGA = 6504;       // Kurşun Zamanı dalgası: ince altın çizgi (mermi)
	public static final int STIL_KRK_ISARET = 6505;      // Aşk Dokunuşu işareti: hedefin üstünde pembe yıldız (varlık)
	public static final int STIL_KRK_SALINIM = 6506;     // Salınım: ayakta dönen pembe-altın halka (varlık)

	private static final int CIFTE = 0, SALINIM = 1, YAGMUR = 2, KURSUN = 3;

	public KorsanKralice() {
		super("korsan_kralice", "Korsan Kraliçe");
	}

	/** Bekleyen iş (Kurşun Zamanı dalgasının hedefe varışı). */

	static final class Veri {
		LivingEntity isaretli;
		int isaretGorsel;
		long sonHasar = -100000;
		/** Salınım basıldı: hasar alınana kadar hareket bonusunun tamamı. */
		boolean wTam;
		boolean rAktif;
		Vec3 rYon;
		long rBas;
		int rDalga;
		int salinimGorsel, salinimKademe;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Seken Kurşun", "Güverte Edası", "Kurşun Sağanağı", "Bordadan Yaylım Ateşi"};
	}

	@Override
	public String rol() {
		return "Nişancı · Kuşatmacı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"İlk İzlenim",
				"Yeni bir hedefe ilk normal vuruşun (ve Seken Kurşun'un) SG'nin %50-100'ü (seviyeye göre) ek fiziksel hasar verir; "
						+ "minyonlara yarısı, yapılara yok. İşaret başka bir düşmana vurunca geçer. Her yeni işaret Güverte Edası'nın beklemesini 2 sn kısaltır."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Nişangahtaki hedefe kurşun: 20-120 (+%100 SG) (+%35 YG) fiziksel; kurşun arkasındaki bir düşmana seker ve aynısını vurur. "
						+ "İlk hedef ölürse sekme kritik vurur (%150). (7-3 sn)",
				"4 sn hasar almazsan +30-50 hareket hızı, 3 sn sonra +60-100. Basınca bonusun tamamı hemen gelir ve 4 sn +%40-100 saldırı hızı kazanırsın. (12 sn)",
				"0,25 sn sonra nişan noktasına 2 sn boyunca kurşun yağar: toplam 90-210 (+%120 YG) büyü hasarı ve %40 (+100 YG başına %6) yavaşlatma. (18-14 sn)",
				"3 sn kanal yaparsın (yerinde kalırsın): önündeki 30 derecelik koniye 14/16/18 dalga kurşun; dalga başı 20-40 (+%60 SG) (+%25 YG) "
						+ "fiziksel, her dalga ayrı kritik vurur (%145). (120-100 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case CIFTE -> Nisan.hedef(lolBlok(CIFTE, "sekmeMenzil") + 4);
			case YAGMUR -> Nisan.alan(lolBlok(YAGMUR, "menzil"), lolBlok(YAGMUR, "yaricap"));
			case KURSUN -> Nisan.cizgi(lolBlok(KURSUN, "menzil"), lolBlok(KURSUN, "menzil") * Math.tan(Math.toRadians(15)) * 2);
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case CIFTE -> 5 * 20;
			case SALINIM -> 12 * 20;
			case YAGMUR -> 16 * 20;
			case KURSUN -> 110 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		if (durum.statlar == null) return false;
		if (v.rAktif && slot != KURSUN) Kanal.kes(oyuncu); // başka yetenek Kurşun Zamanı'nı keser
		return switch (slot) {
			case CIFTE -> cifteAtis(oyuncu, durum, v);
			case SALINIM -> salinim(oyuncu, durum, v);
			case YAGMUR -> yagmur(oyuncu, durum);
			case KURSUN -> kursunZamani(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Pasif: Aşk Dokunuşu ------------------------------------------------------------------------------------------

	/** Yeni hedefse ek hasar + işaret + Salınım beklemesi azalır. */
	private void askDokunusu(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef) {
		if (hedef instanceof Yapi || hedef == v.isaretli || !hedef.isAlive()) return;
		ServerLevel level = oyuncu.level();
		if (v.isaretli != null && v.isaretGorsel > 0) GorselEfekt.bitir(level, v.isaretGorsel, v.isaretli.position());
		v.isaretli = hedef;
		v.isaretGorsel = GorselEfekt.varlik(level, STIL_KRK_ISARET, hedef, 1, 20 * 60);
		var p = durum.statlar.veri.pasif;
		double oran = LolVeri.seviyeArasi(p.d("adOraniSv1"), p.d("adOraniSv18"), durum.statlar.seviye);
		if (hedef instanceof com.kuzencraft.sampiyonlar.mac.Minyon) oran *= p.d("minyonCarpani");
		Hasar.procHasar(oyuncu, hedef, durum.ad() * oran, Hasar.Tur.FIZIKSEL);
		durum.sayaclar[SALINIM] = Math.max(0, durum.sayaclar[SALINIM] - (int) Math.round(p.d("wAzalma") * 20));
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.6F);
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (durum.statlar == null) return;
		askDokunusu(oyuncu, durum, durum.veri(), hedef);
	}

	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		return !v.rAktif; // kanal sırasında normal vuruş yok
	}

	@Override
	public int saldiriGorseli(ServerPlayer oyuncu, PlayerState durum) {
		return STIL_KRK_KURSUN;
	}

	@Override
	public double saldiriGorselBoyutu(ServerPlayer oyuncu, PlayerState durum) {
		return 0.3;
	}

	// --- 1: Çifte Atış ---------------------------------------------------------------------------------------------------

	private boolean cifteAtis(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		// Menzil: saldırı menzili (bonus saldırı menzili dahil, kenardan kenara)
		double menzil = OtomatikSaldiri.halkaMenzili(oyuncu, durum) + 0.6;
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, menzil, e -> !(e instanceof Yapi) && OtomatikSaldiri.hedefOlabilir(oyuncu, e));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.hedef_yok", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, CIFTE)));
			return false;
		}
		ServerLevel level = oyuncu.level();
		double hasar = durum.d(CIFTE, "hasar") + durum.ad() * durum.d(CIFTE, "adOrani") + durum.ap() * durum.d(CIFTE, "apOrani");
		Vec3 bas = Hedefleme.namlu(oyuncu, 0.6);
		Vec3 yatay = new Vec3(hedef.getX() - oyuncu.getX(), 0, hedef.getZ() - oyuncu.getZ());
		HedefliAtis.at(oyuncu, hedef, bas, durum.blok(CIFTE, "hiz") / 20, STIL_KRK_KURSUN, 0.5, e -> {
			Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.FIZIKSEL);
			OtomatikSaldiri.yetenekIsabeti(oyuncu, e, 1, () -> askDokunusu(oyuncu, durum, v, e));
			GorselEfekt.patlama(level, STIL_KRK_ATIS, e.getBoundingBox().getCenter(), 0.9, 5);
			sek(oyuncu, durum, v, e, yatay, hasar, !e.isAlive());
		});
		GorselEfekt.patlama(level, STIL_KRK_ATIS, bas, 0.7, 4);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.4F, 1.9F);
		return true;
	}

	/** Sekme hedefi: 500 birimde 20/40/110 derece önceliği, sonra 150 birimde 160 derece; aynı kademede en yakın. */
	static LivingEntity sekmeHedefi(ServerPlayer oyuncu, PlayerState durum, LivingEntity ilk, Vec3 yatay) {
		Vec3 yon = yatay.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : yatay.normalize();
		Vec3 merkez = ilk.position();
		double uzak = durum.blok(CIFTE, "sekmeMenzil"), yakin = durum.blok(CIFTE, "yakinSekme");
		List<LivingEntity> adaylar = oyuncu.level().getEntitiesOfClass(LivingEntity.class, ilk.getBoundingBox().inflate(uzak + 1),
				e -> e != ilk && !(e instanceof Yapi) && OtomatikSaldiri.hedefOlabilir(oyuncu, e));
		var acilar = durum.statlar.veri.yetenek(CIFTE).dizi("acilar");
		for (int k = 0; k <= acilar.size(); k++) {
			double aci = k < acilar.size() ? acilar.get(k).getAsDouble() : durum.d(CIFTE, "yakinAci");
			double r = k < acilar.size() ? uzak : yakin;
			LivingEntity en = null;
			double enIyi = Double.MAX_VALUE;
			for (LivingEntity e : adaylar) {
				Vec3 fark = new Vec3(e.getX() - merkez.x, 0, e.getZ() - merkez.z);
				double d = fark.length() - e.getBbWidth() / 2;
				if (d > r) continue;
				double a = fark.lengthSqr() < 1.0E-6 ? 0 : Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, fark.normalize().dot(yon)))));
				if (a > aci / 2) continue;
				if (d < enIyi) {
					enIyi = d;
					en = e;
				}
			}
			if (en != null) return en;
		}
		return null;
	}

	private void sek(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity ilk, Vec3 yatay, double hasar, boolean kritik) {
		LivingEntity ikinci = sekmeHedefi(oyuncu, durum, ilk, yatay);
		ServerLevel level = oyuncu.level();
		Vec3 bas = ilk.getBoundingBox().getCenter();
		if (ikinci == null) {
			// Boş sekme: kurşun hedefin arkasına düşer
			Vec3 y = yatay.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : yatay.normalize();
			GorselEfekt.mermi(level, STIL_KRK_KURSUN, bas, y, 0.4, LolVeri.blok(176), 0.4, null);
			return;
		}
		double h = kritik ? hasar * durum.d(CIFTE, "olumKritik") : hasar;
		HedefliAtis.at(oyuncu, ikinci, bas, durum.blok(CIFTE, "sekmeHiz") / 20, STIL_KRK_KURSUN, kritik ? 0.8 : 0.5, e -> {
			Hasar.yetenek(oyuncu, e, h, Hasar.Tur.FIZIKSEL);
			OtomatikSaldiri.yetenekIsabeti(oyuncu, e, 1, () -> askDokunusu(oyuncu, durum, v, e));
			GorselEfekt.patlama(level, STIL_KRK_ATIS, e.getBoundingBox().getCenter(), kritik ? 1.6 : 0.9, 6);
			if (kritik) level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4F, 1.8F);
		});
	}

	// --- 2: Salınım ------------------------------------------------------------------------------------------------------

	private boolean salinim(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		int sure = durum.tick(SALINIM, "sure");
		durum.statlar.geciciEkle("saldiriHizi", "kk_salinim", durum.d(SALINIM, "saldiriHizi"), sure, level.getGameTime());
		v.wTam = true;
		GorselEfekt.varlik(level, STIL_KRK_SALINIM, oyuncu, 1.1, sure);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ARMOR_EQUIP_GOLD.value(), SoundSource.PLAYERS, 1.0F, 1.2F);
		return true;
	}

	/** Salınım hareket bonusu (LoL birimi): 0, 1. kademe ya da 2. kademe. */
	private static double salinimBonusu(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (durum.statlar.derece[SALINIM] <= 0) return 0;
		if (v.wTam) return durum.d(SALINIM, "hareket2");
		long gecen = oyuncu.level().getGameTime() - v.sonHasar;
		int ilk = durum.tick(SALINIM, "savasDisi");
		if (gecen >= ilk + durum.tick(SALINIM, "ikinciKademe")) return durum.d(SALINIM, "hareket2");
		if (gecen >= ilk) return durum.d(SALINIM, "hareket1");
		return 0;
	}

	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (hasar <= 0 || !(hedef instanceof ServerPlayer p)) return;
		PlayerState durum = AbilityManager.durumVarsa(p, this);
		if (durum == null) return;
		Veri v = durum.veri();
		v.sonHasar = p.level().getGameTime();
		v.wTam = false;
	}

	// --- 3: Yağmur Yağdır --------------------------------------------------------------------------------------------------

	private boolean yagmur(ServerPlayer oyuncu, PlayerState durum) {
		Vec3 yer = Hedefleme.yereNisan(oyuncu, durum.blok(YAGMUR, "menzil"));
		if (yer == null) return false;
		ServerLevel level = oyuncu.level();
		double r = durum.blok(YAGMUR, "yaricap");
		int gecikme = durum.tick(YAGMUR, "gecikme"), sure = durum.tick(YAGMUR, "sure"), aralik = Math.max(1, durum.tick(YAGMUR, "aralik"));
		int vurus = Math.max(1, sure / aralik);
		double toplam = durum.d(YAGMUR, "hasar") + durum.ap() * durum.d(YAGMUR, "apOrani");
		double yavas = durum.d(YAGMUR, "yavas") + durum.ap() / 100 * durum.d(YAGMUR, "yavasYuzAp");
		Alan.koy(new Alan(oyuncu, yer, r, sure).gecikme(gecikme).aralik(aralik).dusmanlara(e -> {
			Hasar.yetenek(oyuncu, e, toplam / vurus, Hasar.Tur.BUYU);
			KitleKontrol.yavaslat(e, aralik + 2, yavas);
		}));
		GorselEfekt.yer(level, STIL_KRK_YAGMUR, yer, r, gecikme + sure);
		com.kuzencraft.sampiyonlar.mac.EkGorus.alan(com.kuzencraft.sampiyonlar.champion.Takimlar.takimi(oyuncu), yer, r,
				com.kuzencraft.sampiyonlar.mac.Mac.oyunSuresi() + gecikme + sure, false);
		level.playSound(null, yer.x, yer.y, yer.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.2F, 0.8F);
		return true;
	}

	// --- 4: Kurşun Zamanı --------------------------------------------------------------------------------------------------

	private boolean kursunZamani(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.rAktif) return false;
		Vec3 b = oyuncu.getLookAngle();
		Vec3 duz = new Vec3(b.x, 0, b.z);
		v.rYon = duz.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : duz.normalize();
		v.rAktif = true;
		v.rDalga = 0;
		v.rBas = oyuncu.level().getGameTime();
		// 3B model: kurşun dalgası klibi kanal kadar sürer; kesilirse durur
		Runnable bitti = () -> {
			v.rAktif = false;
			com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.dur(oyuncu, KURSUN);
		};
		Kanal.baslat(oyuncu, durum.tick(KURSUN, "sure"), true, null, bitti, bitti);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.PLAYERS, 1.2F, 0.6F);
		return true;
	}

	/** {@code i}. dalganın kanal başından itibaren zamanı (tick). */
	private static double dalgaZamani(PlayerState durum, int i) {
		int n = (int) durum.d(KURSUN, "dalga");
		double ilk = durum.d(KURSUN, "ilkDalga"), son = durum.d(KURSUN, "sonDalga");
		return (n <= 1 ? ilk : ilk + (son - ilk) * i / (n - 1)) * 20;
	}

	private void dalgaAt(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.4, 0);
		double menzil = durum.blok(KURSUN, "menzil");
		double hiz = durum.blok(KURSUN, "hiz") / 20;
		double yarimAci = durum.d(KURSUN, "aci") / 2;
		double gen = durum.blok(KURSUN, "genislik") / 2;
		Statlar st = durum.statlar;
		double taban = durum.d(KURSUN, "hasar") + durum.ad() * durum.d(KURSUN, "adOrani") + durum.ap() * durum.d(KURSUN, "apOrani");
		// Görsel: 6 kurşun akışı (±3, ±9, ±15 derece)
		for (int k : new int[] {-15, -9, -3, 3, 9, 15}) {
			double a = Math.toRadians(k + (v.rDalga % 2 == 0 ? 0.8 : -0.8));
			Vec3 y = new Vec3(v.rYon.x * Math.cos(a) - v.rYon.z * Math.sin(a), 0, v.rYon.x * Math.sin(a) + v.rYon.z * Math.cos(a));
			GorselEfekt.mermi(level, STIL_KRK_DALGA, bas.add(y.scale(0.8)), y, hiz, menzil, 0.6, null);
		}
		// Hasar: konideki her düşman dalga başına bir kurşun; varınca (uzaklık / hız) hesaplanır
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, oyuncu.getBoundingBox().inflate(menzil + 1),
				x -> KitleKontrol.dusmanMi(oyuncu, x))) {
			Vec3 fark = new Vec3(e.getX() - oyuncu.getX(), 0, e.getZ() - oyuncu.getZ());
			double d = fark.length();
			if (d - e.getBbWidth() / 2 > menzil || d < 1.0E-4) continue;
			double aci = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, fark.normalize().dot(v.rYon)))));
			double pay = Math.toDegrees(Math.atan2(gen + e.getBbWidth() / 2, Math.max(0.5, d)));
			if (aci > yarimAci + pay) continue;
			Vec3 son = e.getBoundingBox().getCenter();
			if (Hedefleme.isinSonu(oyuncu, bas, son.subtract(bas), bas.distanceTo(son)).distanceTo(son) > 0.8) continue; // duvar arkası
			boolean kritik = st.kritik() > 0 && EsyaPasifleri.kritikZar.getAsDouble() < st.kritik();
			double hasar = taban * (kritik ? durum.d(KURSUN, "kritikCarpani") : 1);
			Vec3 basF = bas;
			Zamanlayici.sonra(oyuncu, Math.max(1, (long) Math.ceil(d / hiz)), () -> {
				if (!e.isAlive() || Mermi.engellendi(level, basF, e.getBoundingBox().getCenter(), oyuncu)) return;
				Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.FIZIKSEL);
				if (kritik) GorselEfekt.patlama(level, STIL_KRK_ATIS, e.getBoundingBox().getCenter(), 0.8, 4);
			});
		}
		GorselEfekt.patlama(level, STIL_KRK_ATIS, bas.add(v.rYon.scale(1.4)), 0.8, 3);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.FIREWORK_ROCKET_BLAST_FAR, SoundSource.PLAYERS, 0.7F, 1.6F);
	}

	// --- Tick / HUD ---------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		// Salınım hareket bonusu
		double bonus = salinimBonusu(oyuncu, durum, v);
		durum.statlar.kaliciAyarla("hareketDuz", "kk_salinim", bonus);
		int kademe = bonus <= 0 ? 0 : bonus >= durum.d(SALINIM, "hareket2") ? 2 : 1;
		if (kademe != v.salinimKademe) {
			if (v.salinimGorsel > 0) GorselEfekt.bitir(level, v.salinimGorsel, oyuncu.position());
			v.salinimGorsel = kademe == 2 ? GorselEfekt.varlik(level, STIL_KRK_SALINIM, oyuncu, 0.7, 20 * 600) : 0;
			v.salinimKademe = kademe;
		}
		// Kurşun Zamanı dalgaları
		if (v.rAktif) {
			long gecen = simdi - v.rBas;
			int n = (int) durum.d(KURSUN, "dalga");
			while (v.rDalga < n && dalgaZamani(durum, v.rDalga) <= gecen) {
				dalgaAt(oyuncu, durum, v);
				v.rDalga++;
			}
		}
		if (v.isaretli != null && !v.isaretli.isAlive()) {
			GorselEfekt.bitir(level, v.isaretGorsel, v.isaretli.position());
			v.isaretli = null;
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		Kanal.kes(oyuncu);
		if (durum.statlar != null) durum.statlar.kaliciAyarla("hareketDuz", "kk_salinim", 0);
		ServerLevel level = oyuncu.level();
		if (v.isaretli != null) GorselEfekt.bitir(level, v.isaretGorsel, v.isaretli.position());
		if (v.salinimGorsel > 0) GorselEfekt.bitir(level, v.salinimGorsel, oyuncu.position());
		Zamanlayici.temizle(oyuncu);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, v.salinimKademe == 2 ? 1 : 0, 0, v.rAktif ? 1 : 0};
	}

	// --- Testler için -----------------------------------------------------------------------------------------------------

	public static LivingEntity isaretli(PlayerState durum) {
		Veri v = durum.veri();
		return v.isaretli;
	}

	public static boolean ultiSuruyor(PlayerState durum) {
		Veri v = durum.veri();
		return v.rAktif;
	}

	public static int atilanDalga(PlayerState durum) {
		Veri v = durum.veri();
		return v.rDalga;
	}

	/** Test: son hasar zamanını geriye alır (savaş dışı süresini beklemeden ölçmek için). */
	public static void savasDisi(PlayerState durum, long tickOnce, long simdi) {
		Veri v = durum.veri();
		v.sonHasar = simdi - tickOnce;
		v.wTam = false;
	}
}
