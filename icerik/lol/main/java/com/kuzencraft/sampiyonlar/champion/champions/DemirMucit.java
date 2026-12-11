package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Alan;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.YetenekEvrimi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.mac.EpikCanavar;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Demir Mucit (Viktor esinli): kendi bedenini makineyle geliştiren savaş büyücüsü. Parti 20; ortak {@link YetenekEvrimi}
 * ({@link YetenekEvrimi.Tur#SECIM}: parçayla; 100 parça = bir evrim, ulti en son).
 * <ul>
 *   <li>Pasif – Parça Toplayıcı: öldürdüğü minyon / canavar 1, büyük minyon / epik canavar 10, şampiyon katılımı 20 parça.</li>
 *   <li>1 – Kıvılcım Şoku: hedefe büyü hasarı, kendine kalkan; sonraki vuruş ek büyü. Evrim (Hızlı Akım): büyük kalkan + hız.</li>
 *   <li>2 – Bükülme Alanı: gecikmeli alan yavaşlatır, içinde kalan yük biriktirip sersemler. Evrim (Ağır Çekim): öbür
 *       yeteneklerin de yavaşlatır.</li>
 *   <li>3 – Kesici Işın: nişan noktasından bakış yönüne ilerleyen ışın. Evrim (Yankı Dalgası): 1 sn sonra yolunda patlama.</li>
 *   <li>4 – Fırtına Çekirdeği: alan hasarı + kanal kesme, sonra yürüyen fırtına; tekrar basınca nişana gider. Evrim
 *       (Sınırsız Fırtına): hızlı, katılımla büyür ve uzar.</li>
 * </ul>
 * Sayılar {@code lol_degerleri.json → demir_mucit}.
 */
@KayitSirasi(63)
@StilAraligi(20300)
public class DemirMucit extends Champion implements YetenekEvrimi.Evrilen {
	// Görsel stiller (20300-20399; çizimleri istemcide client/efekt/stil/DemirMucitEfektleri)
	public static final int STIL_DM_EMIS = 20301;      // Kıvılcım Şoku (mermi)
	public static final int STIL_DM_KALKAN = 20302;    // kalkan + eldeki boşalma (varlık)
	public static final int STIL_DM_ALAN = 20303;      // Bükülme Alanı (yer)
	public static final int STIL_DM_SERSEM = 20304;    // Bükülme Alanı sersemi (varlık)
	public static final int STIL_DM_ISIN = 20305;      // Kesici Işın (ışın)
	public static final int STIL_DM_ARTCI = 20306;     // artçı dalga (ışın)
	public static final int STIL_DM_FIRTINA = 20307;   // fırtına (yer, kısa ömürlü; fırtına yürüdükçe yenilenir)
	public static final int STIL_DM_YILDIRIM = 20308;  // fırtınanın vuruşu (sütun)
	public static final int STIL_DM_VURUS = 20309;     // normal vuruş (mermi)

	private static final int EMIS = 0, ALAN = 1, ISIN = 2, FIRTINA = 3;

	public DemirMucit() {
		super("demir_mucit", "Viktor");
	}

	static final class Firtina {
		Vec3 konum;
		double yaricap, taban;
		int kalan, ekSure, sayac;
		Vec3 hedefNokta;
		LivingEntity izlenen;
		final Set<UUID> hasarYiyen = new HashSet<>();
	}

	static final class Veri {
		long bosalmaBitis;
		int bosalmaGorsel = -1;
		Firtina firtina;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Güç Aktarımı", "Çekim Alanı", "Hextech Işını", "Sihir Fırtınası"};
	}

	@Override
	public String rol() {
		return "Orta · Savaş Büyücüsü";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Evrimin İhtişamı", "Öldürdüğün minyon ve canavar 1, büyük minyon ve epik canavar 10, şampiyon katılımı 20 parça verir. "
				+ "100 parçada bir yeteneğini evrimleştirirsin (Y); ulti üç temel yetenekten sonra."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Hedefe enerji atar: 60-120 (+%40 YG) büyü; 2 sn 30-130 (+%20 YG) kalkan, 4 sn içindeki sonraki vuruşun +20-120 (+%50 YG) büyü. "
						+ "Evrim: kalkan %60 büyük, 2,5 sn %30 hareket hızı. (9-5 sn)",
				"0,75 sn sonra açılan 4,5 sn'lik bükülme alanı: içindeki düşmanlar %33-45 yavaşlar, 5 yükte 1,5 sn sersemler. "
						+ "Evrim: öbür yeteneklerin isabet ettiği düşmanı 1 sn %20 yavaşlatır. (17-13 sn)",
				"Nişan aldığın noktadan bakış yönüne ilerleyen ışın: 70-230 (+%50 YG) büyü. "
						+ "Evrim: 1 sn sonra ışının yolu 20-140 (+%80 YG) büyüyle patlar. (12-8 sn)",
				"Alana 100-250 (+%60 YG) büyü, kanalları keser; ardından 6,5 sn saniyede 65-145 (+%35 YG) vuran fırtına. "
						+ "Tekrar basınca fırtına nişana yürür. Evrim: fırtına hızlanır, katılımda büyür ve uzar. (120-80 sn)",
		};
	}

	// --- Evrim kuralı (parça) -----------------------------------------------------------------------------------------------

	@Override
	public YetenekEvrimi.Tur evrimTuru() {
		return YetenekEvrimi.Tur.SECIM;
	}

	@Override
	public int parcaBedeli() {
		LolVeri.Sampiyon v = LolVeri.get(id());
		return v == null ? 100 : (int) v.pasif.d("parcaBedeli");
	}

	/** Ulti ancak üç temel yetenek evrildikten sonra. */
	@Override
	public boolean evrilebilir(PlayerState s, int evrilen, int slot) {
		return slot != FIRTINA || (evrilen & 0b0111) == 0b0111;
	}

	private static boolean ev(PlayerState durum, int slot) {
		return YetenekEvrimi.evrildi(durum, slot);
	}

	/** Parça: öldürdüğü minyon / canavar (şampiyonlar {@link #katilim} ile). */
	@Override
	public void oldu(LivingEntity olen, DamageSource kaynak) {
		if (!(kaynak.getEntity() instanceof ServerPlayer p) || Katilim.sampiyonMu(olen)) return;
		PlayerState s = AbilityManager.durumVarsa(p, this);
		if (s == null || s.statlar == null) return;
		LolVeri.Yetenek ps = s.statlar.veri.pasif;
		double n;
		if (olen instanceof Minyon m) n = m.tur() == Minyon.Tur.KUSATMA || m.tur() == Minyon.Tur.SUPER ? ps.d("buyukMinyon") : ps.d("minyon");
		else if (olen instanceof EpikCanavar) n = ps.d("epik");
		else if (olen instanceof Mob && !(olen instanceof Yapi)) n = ps.d("minyon"); // orman canavarı (ve kum havuzunda yaratık)
		else return;
		YetenekEvrimi.parcaEkle(s, (int) n);
	}

	@Override
	public void katilim(ServerPlayer oyuncu, PlayerState durum, LivingEntity olen, int tickOnce) {
		if (!Katilim.sampiyonMu(olen) || durum.statlar == null) return;
		YetenekEvrimi.parcaEkle(durum, (int) durum.statlar.veri.pasif.d("katilim"));
		Veri v = durum.veri();
		Firtina f = v.firtina;
		// Sınırsız Fırtına: fırtına hasarı yemiş şampiyonun katılımında büyür, uzar
		if (f != null && ev(durum, FIRTINA) && f.hasarYiyen.contains(olen.getUUID())) {
			f.yaricap = Math.min(durum.blok(FIRTINA, "evrimAzami"), f.yaricap * (1 + durum.d(FIRTINA, "evrimBuyume")));
			int ek = Math.min(durum.tick(FIRTINA, "evrimEkSure"), durum.tick(FIRTINA, "sure") - f.ekSure);
			if (ek > 0) {
				f.kalan += ek;
				f.ekSure += ek;
			}
		}
	}

	// --- Gösterge / bekleme -------------------------------------------------------------------------------------------------

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case EMIS -> Nisan.hedef(lolBlok(EMIS, "menzil"));
			case ALAN -> Nisan.alan(lolBlok(ALAN, "menzil"), lolBlok(ALAN, "yaricap"));
			case ISIN -> Nisan.cizgi(lolBlok(ISIN, "menzil") + lolBlok(ISIN, "uzunluk"), lolBlok(ISIN, "genislik"));
			case FIRTINA -> aktifSureler != null && aktifSureler[FIRTINA] > 0 ? Nisan.alan(40, lolBlok(FIRTINA, "yaricap"))
					: Nisan.alan(lolBlok(FIRTINA, "menzil"), lolBlok(FIRTINA, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case EMIS -> 7 * 20;
			case ALAN -> 15 * 20;
			case ISIN -> 10 * 20;
			case FIRTINA -> 100 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		return slot == FIRTINA && v.firtina != null;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		if (durum.statlar == null) return false;
		Veri v = durum.veri();
		return switch (slot) {
			case EMIS -> emis(oyuncu, durum, v);
			case ALAN -> alan(oyuncu, durum);
			case ISIN -> isin(oyuncu, durum);
			case FIRTINA -> firtina(oyuncu, durum, v);
			default -> false;
		};
	}

	private static boolean vurulabilir(LivingEntity e) {
		return !(e instanceof Yapi);
	}

	/** Yetenek hasarı + Ağır Çekim (W evrimi: 1 sn %20 yavaşlatma). */
	private static void hasarVer(ServerPlayer oyuncu, PlayerState durum, LivingEntity e, double miktar, boolean miknatis) {
		Hasar.yetenek(oyuncu, e, miktar, Hasar.Tur.BUYU);
		if (miknatis && ev(durum, ALAN) && e.isAlive()) KitleKontrol.yavaslat(e, durum.tick(ALAN, "evrimYavasSure"), durum.d(ALAN, "evrimYavas"));
	}

	// --- 1: Kıvılcım Şoku ----------------------------------------------------------------------------------------------------

	private boolean emis(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = Hedefleme.nisanAlinan(oyuncu, durum.blok(EMIS, "menzil") + 1);
		if (hedef == null || !vurulabilir(hedef)) return false;
		Zamanlayici.sonra(oyuncu, durum.tick(EMIS, "gecikme"), () -> {
			if (!oyuncu.isAlive() || !hedef.isAlive()) return;
			Vec3 bas = Hedefleme.namlu(oyuncu, 0.6, 0.3, 0.2);
			Mermi.firlat(new Mermi(oyuncu, bas, hedef.getBoundingBox().getCenter().subtract(bas).normalize(), durum.blok(EMIS, "hiz") / 20,
					durum.blok(EMIS, "menzil") + 6)
					.takip(hedef)
					.maksIsabet(1)
					.filtre(e -> e == hedef)
					.gorsel(STIL_DM_EMIS, 0.4F)
					.isabet((e, m) -> emisIsabet(oyuncu, durum, v, e)));
			oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.7F, 2.0F);
		});
		return true;
	}

	private void emisIsabet(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity e) {
		ServerLevel level = oyuncu.level();
		hasarVer(oyuncu, durum, e, durum.d(EMIS, "hasar") + durum.ap() * durum.d(EMIS, "apOrani"), true);
		boolean evrim = ev(durum, EMIS);
		double kalkan = LolVeri.seviyeArasi(durum.d(EMIS, "kalkan1"), durum.d(EMIS, "kalkan18"), durum.statlar.seviye) + durum.ap() * durum.d(EMIS, "kalkanAp");
		if (evrim) kalkan *= 1 + durum.d(EMIS, "evrimKalkan");
		int sure = durum.tick(EMIS, "kalkanSure");
		Destek.kalkan(oyuncu, (float) kalkan, sure, "dm_q");
		long simdi = level.getGameTime();
		v.bosalmaBitis = simdi + durum.tick(EMIS, "bosalmaSure");
		if (v.bosalmaGorsel >= 0) GorselEfekt.bitir(level, v.bosalmaGorsel, oyuncu.position());
		v.bosalmaGorsel = GorselEfekt.varlik(level, STIL_DM_KALKAN, oyuncu, evrim ? 1.3 : 1, durum.tick(EMIS, "bosalmaSure"));
		if (evrim) durum.statlar.geciciEkle("hareket", "dm_q_hiz", durum.d(EMIS, "evrimHiz"), durum.tick(EMIS, "evrimHizSure"), simdi);
		level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.5F);
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		if (oyuncu.level().getGameTime() > v.bosalmaBitis || v.bosalmaBitis == 0) return;
		v.bosalmaBitis = 0;
		if (v.bosalmaGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.bosalmaGorsel, oyuncu.position());
		v.bosalmaGorsel = -1;
		Hasar.procHasar(oyuncu, hedef, durum.d(EMIS, "bosalma") + durum.ap() * durum.d(EMIS, "bosalmaAp"), Hasar.Tur.BUYU);
		GorselEfekt.patlama(oyuncu.level(), STIL_DM_YILDIRIM, hedef.getBoundingBox().getCenter(), 0.8, 6);
	}

	@Override
	public int saldiriGorseli(ServerPlayer oyuncu, PlayerState durum) {
		return STIL_DM_VURUS;
	}

	// --- 2: Bükülme Alanı -----------------------------------------------------------------------------------------------------

	private boolean alan(ServerPlayer oyuncu, PlayerState durum) {
		Vec3 nokta = Hedefleme.yereNisan(oyuncu, durum.blok(ALAN, "menzil"));
		if (nokta == null) return false;
		ServerLevel level = oyuncu.level();
		double r = durum.blok(ALAN, "yaricap");
		int gecikme = durum.tick(ALAN, "gecikme"), sure = durum.tick(ALAN, "sure"), aralik = Math.max(1, durum.tick(ALAN, "yukAraligi"));
		double yavas = durum.d(ALAN, "yavas");
		int yukSayisi = (int) durum.d(ALAN, "yukSayisi");
		Map<LivingEntity, Integer> yuk = new HashMap<>();
		Set<LivingEntity> sersem = new HashSet<>();
		Alan a = new Alan(oyuncu, nokta, r, sure).gecikme(gecikme).aralik(aralik)
				.dusmanlara(e -> {
					if (!vurulabilir(e)) return;
					KitleKontrol.yavaslat(e, 20, yavas);
					if (sersem.contains(e)) return;
					int n = yuk.merge(e, 1, Integer::sum);
					if (n >= yukSayisi) {
						sersem.add(e);
						int t = durum.tick(ALAN, "sersem");
						KitleKontrol.sersemlet(e, t);
						GorselEfekt.varlik(level, STIL_DM_SERSEM, e, 1, t);
						level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5F, 1.6F);
					}
				});
		Alan.koy(a);
		GorselEfekt.yer(level, STIL_DM_ALAN, a.merkez, r, gecikme + sure);
		level.playSound(null, nokta.x, nokta.y, nokta.z, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 0.9F, 0.8F);
		return true;
	}

	// --- 3: Kesici Işın -----------------------------------------------------------------------------------------------------

	private boolean isin(ServerPlayer oyuncu, PlayerState durum) {
		Vec3 bas = Hedefleme.yereNisan(oyuncu, durum.blok(ISIN, "menzil"));
		if (bas == null) return false;
		Vec3 yon = Hedefleme.duzBakis(oyuncu);
		ServerLevel level = oyuncu.level();
		double uzunluk = durum.blok(ISIN, "uzunluk"), genislik = durum.blok(ISIN, "genislik");
		double hiz = durum.blok(ISIN, "hiz") / 20;
		Vec3 a = bas.add(0, 0.8, 0);
		Vec3 b = a.add(yon.scale(uzunluk));
		int sure = (int) Math.ceil(uzunluk / hiz);
		GorselEfekt.isin(level, STIL_DM_ISIN, a, b, genislik, sure + 6);
		double hasar = durum.d(ISIN, "hasar") + durum.ap() * durum.d(ISIN, "apOrani");
		Set<LivingEntity> vurulan = new HashSet<>();
		for (int t = 0; t <= sure; t++) {
			double on = Math.min(uzunluk, (t + 1) * hiz), arka = t * hiz;
			Zamanlayici.sonra(oyuncu, t, () -> {
				for (LivingEntity e : Hedefleme.cizgidekiDusmanlar(oyuncu, a.add(yon.scale(Math.max(0, arka - 0.5))), yon, on - arka + 0.5, genislik)) {
					if (vurulabilir(e) && vurulan.add(e)) hasarVer(oyuncu, durum, e, hasar, true);
				}
			});
		}
		if (ev(durum, ISIN)) {
			int gec = sure + durum.tick(ISIN, "artciGecikme");
			double artci = durum.d(ISIN, "artci") + durum.ap() * durum.d(ISIN, "artciAp");
			Zamanlayici.sonra(oyuncu, gec, () -> {
				for (LivingEntity e : Hedefleme.cizgidekiDusmanlar(oyuncu, a, yon, uzunluk, genislik)) {
					if (vurulabilir(e)) hasarVer(oyuncu, durum, e, artci, true);
				}
				GorselEfekt.isin(level, STIL_DM_ARTCI, a, b, genislik * 1.4, 10);
				level.playSound(null, b.x, b.y, b.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6F, 1.5F);
			});
		}
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.8F);
		return true;
	}

	// --- 4: Fırtına Çekirdeği -----------------------------------------------------------------------------------------------

	private boolean firtina(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		if (v.firtina != null) {
			// Tekrar basış: fırtınayı nişana yönlendir (bedelsiz, bekleme yeniden kurulmaz)
			Vec3 n = Hedefleme.yereNisan(oyuncu, 40);
			if (n != null) {
				v.firtina.hedefNokta = n;
				v.firtina.izlenen = null;
			}
			return false;
		}
		Vec3 nokta = Hedefleme.yereNisan(oyuncu, durum.blok(FIRTINA, "menzil"));
		if (nokta == null) return false;
		Firtina f = new Firtina();
		f.konum = nokta;
		f.taban = f.yaricap = durum.blok(FIRTINA, "yaricap");
		f.kalan = durum.tick(FIRTINA, "sure");
		double ilk = durum.d(FIRTINA, "ilk") + durum.ap() * durum.d(FIRTINA, "ilkAp");
		double enYakin = Double.MAX_VALUE;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, nokta, f.yaricap, 4)) {
			if (!vurulabilir(e)) continue;
			hasarVer(oyuncu, durum, e, ilk, true);
			f.hasarYiyen.add(e.getUUID());
			if (e instanceof ServerPlayer p) Kanal.kes(p); // kanalları keser
			double d = e.distanceToSqr(nokta.x, nokta.y, nokta.z);
			if (Katilim.sampiyonMu(e) && d < enYakin) {
				enYakin = d;
				f.izlenen = e;
			}
		}
		v.firtina = f;
		GorselEfekt.sutun(level, STIL_DM_YILDIRIM, nokta, f.yaricap * 0.5, 8, 10);
		level.playSound(null, nokta.x, nokta.y, nokta.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.8F, 1.3F);
		return true;
	}

	private void firtinaTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Firtina f = v.firtina;
		ServerLevel level = oyuncu.level();
		if (--f.kalan <= 0) {
			v.firtina = null;
			return;
		}
		// Yürüme: nişan noktası, yoksa ilk vuruşta çarptığı şampiyon
		double hiz = durum.blok(FIRTINA, "hiz") / 20 * (ev(durum, FIRTINA) ? 1 + durum.d(FIRTINA, "evrimHiz") : 1);
		Vec3 hedef = f.hedefNokta != null ? f.hedefNokta : f.izlenen != null && f.izlenen.isAlive() ? f.izlenen.position() : null;
		if (hedef != null) {
			Vec3 fark = new Vec3(hedef.x - f.konum.x, 0, hedef.z - f.konum.z);
			double d = fark.length();
			if (d > 1.0E-3) f.konum = Hedefleme.zemineOturt(level, f.konum.add(fark.scale(Math.min(1, hiz / d))).add(0, 1, 0), 3);
			if (f.hedefNokta != null && d <= hiz) f.hedefNokta = null;
		}
		if (++f.sayac % 10 == 0) GorselEfekt.yer(level, STIL_DM_FIRTINA, f.konum, f.yaricap, 12);
		if (f.sayac % 20 == 0) {
			double vurus = durum.d(FIRTINA, "vurus") + durum.ap() * durum.d(FIRTINA, "vurusAp");
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, f.konum, f.yaricap, 4)) {
				if (!vurulabilir(e)) continue;
				hasarVer(oyuncu, durum, e, vurus, false); // sürekli hasar Ağır Çekim'yı tetiklemez
				f.hasarYiyen.add(e.getUUID());
				GorselEfekt.sutun(level, STIL_DM_YILDIRIM, e.position(), 0.5, 8, 6);
			}
			level.playSound(null, f.konum.x, f.konum.y, f.konum.z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.5F, 1.6F);
		}
	}

	// --- Tick ----------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		if (v.bosalmaBitis != 0 && simdi > v.bosalmaBitis) {
			v.bosalmaBitis = 0;
			v.bosalmaGorsel = -1;
		}
		if (v.firtina != null) firtinaTick(oyuncu, durum, v);
	}

	private static void sifirla(ServerPlayer oyuncu, Veri v) {
		v.firtina = null;
		v.bosalmaBitis = 0;
		if (v.bosalmaGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.bosalmaGorsel, oyuncu.position());
		v.bosalmaGorsel = -1;
	}

	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		sifirla(oyuncu, v); // fırtına ölünce biter (LoL'de sürer: uyarlanmadı, şampiyon tick'i ölüyken işlemez)
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		sifirla(oyuncu, v);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, 0, 0, v.firtina != null ? v.firtina.kalan : 0};
	}

	@Override
	public com.kuzencraft.sampiyonlar.mac.BotKurali botKurali() {
		return new DemirMucitBotu();
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	public static boolean firtinaVar(PlayerState durum) {
		Veri v = durum.veri();
		return v.firtina != null;
	}

	public static Vec3 firtinaKonumu(PlayerState durum) {
		Veri v = durum.veri();
		return v.firtina == null ? null : v.firtina.konum;
	}

	public static double firtinaYaricapi(PlayerState durum) {
		Veri v = durum.veri();
		return v.firtina == null ? 0 : v.firtina.yaricap;
	}

	public static boolean bosalmaHazir(PlayerState durum) {
		Veri v = durum.veri();
		return v.bosalmaBitis != 0;
	}
}
