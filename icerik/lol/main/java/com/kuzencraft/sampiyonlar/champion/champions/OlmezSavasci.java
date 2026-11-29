package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.OlumEsigi;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Ölmez Savaşçı (Ölmez Savaşçı esinli): kurt postu omuzluklu, dev çift elli kılıçlı kuzey savaşçısı; gözlerinde kızıl öfke.
 * <ul>
 *   <li>Pasif – Savaş Öfkesi: kaynak Öfke (en çok 100). Vuruş 5, kritik 10, öldürme 10 Öfke; 8 sn savaşmazsan söner.
 *       Öfke kritik şansı verir (%0-50).</li>
 *   <li>1 – Kan Hırsı: pasif eksik cana göre saldırı gücü; kullanınca bütün Öfkeyi yakıp iyileşir.</li>
 *   <li>2 – Alaycı Kükreme: çevredeki düşman şampiyonların bonus saldırı gücü düşer; sırtı dönükler yavaşlar.</li>
 *   <li>3 – Dönen Kesik: hedef yere döne döne atılır, yoldakilere fiziksel hasar; kritik vuruşlar beklemesini kısaltır.</li>
 *   <li>4 – Ölümsüz Öfke: 5 sn canın eşiğin altına inmez ({@link OlumEsigi}), anında Öfke kazanırsın.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → olmez_savasci}). Mermi yeteneği yok.
 */
@KayitSirasi(31)
@StilAraligi(value = 10010, boyut = 10)
public class OlmezSavasci extends Champion {
	// Görsel stiller (10010-10019; çizimleri istemcide client/efekt/stil/OlmezSavasciEfektleri)
	public static final int STIL_OS_KAN = 10011;        // Kan Hırsı: gövdede kırmızı kan girdabı (varlık)
	public static final int STIL_OS_KUKREME = 10012;    // Alaycı Kükreme: kızıl şok halkası (patlama, boyut = yarıçap)
	public static final int STIL_OS_LANET = 10013;      // Kükreme laneti: başın üstünde kırmızı kafatası işareti (varlık)
	public static final int STIL_OS_DONEN = 10014;      // Dönen Kesik: çevresinde dönen kılıç izi (varlık)
	public static final int STIL_OS_OFKE = 10015;       // Ölümsüz Öfke: kızıl alev aurası (varlık)
	public static final int STIL_OS_ISABET = 10016;     // kızıl kesik kıvılcımı (patlama)

	private static final int KAN = 0, KUKREME = 1, KESIK = 2, OFKE = 3;

	public OlmezSavasci() {
		super("olmez_savasci", "Ölmez Savaşçı");
		OlumEsigi.init();
	}

	static final class Veri {
		double ofke;
		long sonSavas = -100000;
		final Map<LivingEntity, Long> lanetli = new HashMap<>();
		final Set<LivingEntity> eVurulan = new HashSet<>();
		int eGorsel;
		long rBitis;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Kan ve Sebat", "Alay Eden Haykırış", "Kasırga Kesiği", "Ölüme İnat"};
	}

	@Override
	public String rol() {
		return "Dövüşçü · Üst · Öfke";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Kabaran Hiddet",
				"Kaynağın Öfke (en çok 100): vuruş 5, kritik 10, öldürme 10 Öfke. 8 sn hasar vermez ya da almazsan saniyede 5 Öfke "
						+ "söner. Öfke başına %0,5 kritik şansı (en çok %50)."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Pasif: eksik canının %1'i başına 0,22-0,89 saldırı gücü (en çok 20-80). Kullanınca bütün Öfkeni yakıp 30-70 "
						+ "(+%30 YG) + Öfke başına 0,5-2,3 (+%1,2 YG) iyileşirsin. (12 sn)",
				"Çevrendeki düşman şampiyonların bonus saldırı gücü 4 sn 20-80 azalır; 3,25 sn sana sırtı dönükken %30-50 yavaşlarlar. (14 sn)",
				"Nişangahtaki yere döne döne atılırsın: yoldaki düşmanlara 80-240 (+%100 bonus SG, +%80 YG) fiziksel; vurduğun her "
						+ "düşman 2 (şampiyon 5) Öfke. Kritik vuruşların beklemeyi 0,75 sn (şampiyona 1,5) kısaltır. (12-8 sn)",
				"5 sn canın 30-70'in altına inmez, ölemezsin; anında 50-100 Öfke kazanırsın. (120-80 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case KUKREME -> Nisan.cevre(lolBlok(KUKREME, "yaricap"));
			case KESIK -> Nisan.yon(lolBlok(KESIK, "menzil")).duvarAsan();
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case KAN -> 12 * 20;
			case KUKREME -> 14 * 20;
			case KESIK -> 12 * 20;
			case OFKE -> 120 * 20;
			default -> 0;
		};
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). E atılma. */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == KESIK;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case KAN -> kanHirsi(oyuncu, durum, v);
			case KUKREME -> kukreme(oyuncu, durum, v);
			case KESIK -> kesik(oyuncu, durum, v);
			case OFKE -> olumsuzOfke(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Pasif: Savaş Öfkesi -------------------------------------------------------------------------------------------------

	private static void ofkeEkle(PlayerState durum, Veri v, double miktar, long simdi) {
		if (durum.statlar == null) return;
		v.ofke = Math.max(0, Math.min(durum.statlar.veri.pasif.d("enCok"), v.ofke + miktar));
		v.sonSavas = simdi;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		var p = durum.statlar.veri.pasif;
		long simdi = oyuncu.level().getGameTime();
		// Yapıya vuruş Öfke vermez ama sönmeyi sıfırlar
		ofkeEkle(durum, v, hedef instanceof Yapi ? 0 : kritik ? p.d("kritik") : p.d("vurus"), simdi);
		// Dönen Kesik: kritik vuruş beklemesini kısaltır (şampiyona iki katı)
		if (kritik && !(hedef instanceof Yapi) && durum.sayaclar[KESIK] > 0) {
			double sn = Katilim.sampiyonMu(hedef) ? durum.d(KESIK, "kritikAzaltmaSampiyon") : durum.d(KESIK, "kritikAzaltma");
			durum.sayaclar[KESIK] = Math.max(0, durum.sayaclar[KESIK] - (int) Math.round(sn * 20));
		}
	}

	/** Hasar verip alınca Öfke sönmesi ertelenir. */
	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (hedef.level().getServer() == null) return;
		if (hedef instanceof ServerPlayer p) {
			PlayerState d = AbilityManager.durumVarsa(p, this);
			if (d != null) ((Veri) d.veri()).sonSavas = p.level().getGameTime();
		}
		if (kaynak.getEntity() instanceof ServerPlayer p && p != hedef) {
			PlayerState d = AbilityManager.durumVarsa(p, this);
			if (d != null) ((Veri) d.veri()).sonSavas = p.level().getGameTime();
		}
	}

	@Override
	public void oldu(LivingEntity olen, DamageSource kaynak) {
		if (!(kaynak.getEntity() instanceof ServerPlayer p) || p == olen || olen instanceof Yapi || p.isAlliedTo(olen)) return;
		PlayerState d = AbilityManager.durumVarsa(p, this);
		if (d == null || d.statlar == null) return;
		ofkeEkle(d, d.veri(), d.statlar.veri.pasif.d("oldurme"), p.level().getGameTime());
	}

	// --- 1: Kan Hırsı --------------------------------------------------------------------------------------------------------

	private boolean kanHirsi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double ap = durum.ap();
		double iyilesme = durum.d(KAN, "iyilesme") + ap * durum.d(KAN, "iyilesmeApOrani")
				+ v.ofke * (durum.d(KAN, "ofkeBasi") + ap * durum.d(KAN, "ofkeBasiApOrani"));
		sonIyilesme = iyilesme;
		v.ofke = 0;
		Destek.iyilestir(oyuncu, (float) iyilesme);
		GorselEfekt.varlik(level, STIL_OS_KAN, oyuncu, 1, 24);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.6F, 1.4F);
		return true;
	}

	/** Testler için: son Kan Hırsı iyileşmesi (LoL). */
	private static double sonIyilesme;

	private static void kanHirsiPasifi(ServerPlayer oyuncu, PlayerState durum) {
		double ad = 0;
		if (durum.statlar.derece[KAN] > 0) {
			double eksik = Math.max(0, Math.min(durum.d(KAN, "eksikSinir"), 1 - oyuncu.getHealth() / oyuncu.getMaxHealth())) * 100;
			ad = Math.min(durum.d(KAN, "adEnCok"), eksik * durum.d(KAN, "adEksikOrani"));
		}
		durum.statlar.kaliciAyarla("ad", "os_q", ad);
	}

	// --- 2: Alaycı Kükreme ---------------------------------------------------------------------------------------------------

	private boolean kukreme(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		double r = durum.blok(KUKREME, "yaricap");
		int sure = durum.tick(KUKREME, "sure"), lanet = durum.tick(KUKREME, "lanetSure");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 4)) {
			if (!Katilim.sampiyonMu(e)) continue;
			Statlar st = Hasar.statlar(e);
			if (st != null) {
				st.geciciKaldir("os_w");
				double azalt = Math.min(durum.d(KUKREME, "adAzaltma"), Math.max(0, st.bonusAd()));
				st.geciciEkle("ad", "os_w", -azalt, sure, simdi);
			}
			v.lanetli.put(e, simdi + lanet);
			GorselEfekt.varlik(level, STIL_OS_LANET, e, 1, lanet);
		}
		GorselEfekt.patlama(level, STIL_OS_KUKREME, oyuncu.position(), r, 14);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1.5F, 0.8F);
		return true;
	}

	/** Sırtı Ölmez Savaşçı'ya dönük mü? (bakışı ile ona giden yön arasındaki açı 90°'den büyük) */
	static boolean sirtiDonuk(LivingEntity e, LivingEntity savasci) {
		Vec3 bakis = Vec3.directionFromRotation(0, e.getYRot());
		Vec3 ona = new Vec3(savasci.getX() - e.getX(), 0, savasci.getZ() - e.getZ());
		return ona.lengthSqr() > 1.0E-4 && bakis.dot(ona.normalize()) < 0;
	}

	// --- 3: Dönen Kesik ------------------------------------------------------------------------------------------------------

	private boolean kesik(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (Hareket.atiliyorMu(oyuncu)) return false;
		ServerLevel level = oyuncu.level();
		double menzil = durum.blok(KESIK, "menzil");
		Vec3 hedef = Hedefleme.yereNisan(oyuncu, menzil + 1.5);
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 duz = new Vec3(bakis.x, 0, bakis.z);
		duz = duz.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : duz.normalize();
		if (hedef == null) hedef = oyuncu.position().add(duz.scale(menzil));
		// Duvara nişan alındıysa (bakış ışını duvarda kesildi) duvarın ardına: LoL'de Dönen Kesik ince duvarı aşar
		Vec3 hfark = new Vec3(hedef.x - oyuncu.getX(), 0, hedef.z - oyuncu.getZ());
		if (hfark.lengthSqr() > 1.0E-4) {
			com.kuzencraft.sampiyonlar.champion.DuvarAsimi t = com.kuzencraft.sampiyonlar.champion.DuvarAsimi.hesapla(level, oyuncu, oyuncu.position(), hfark, menzil);
			if (t.asar() && t.gecisler().getFirst().giris() <= hfark.length() + 1.0) hedef = t.varis();
		}
		Vec3 fark = new Vec3(hedef.x - oyuncu.getX(), 0, hedef.z - oyuncu.getZ());
		if (fark.length() > menzil) hedef = oyuncu.position().add(fark.normalize().scale(menzil)).add(0, hedef.y - oyuncu.getY(), 0);
		double hiz = Math.max(0.6, durum.blok(KESIK, "hiz") / 20);
		double uzaklik = oyuncu.position().distanceTo(hedef);
		v.eVurulan.clear();
		double r = durum.blok(KESIK, "yaricap");
		double h = durum.d(KESIK, "hasar") + durum.bonusAd() * durum.d(KESIK, "bonusAdOrani") + durum.ap() * durum.d(KESIK, "apOrani");
		kesikVur(oyuncu, durum, v, oyuncu.position(), r, h);
		if (v.eGorsel != 0) GorselEfekt.bitir(level, v.eGorsel, oyuncu.position());
		int maks = (int) Math.ceil(uzaklik / hiz) + 8;
		v.eGorsel = GorselEfekt.varlik(level, STIL_OS_DONEN, oyuncu, r, maks);
		final double hasar = h;
		Hareket.atilDuvarAsar(oyuncu, hedef, hiz, maks, x -> {
			kesikVur(oyuncu, durum, v, oyuncu.position(), r, hasar);
			GorselEfekt.bitir(level, v.eGorsel, oyuncu.position());
			v.eGorsel = 0;
		}, konum -> kesikVur(oyuncu, durum, v, konum, r, hasar));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.5F, 0.7F);
		return true;
	}

	private void kesikVur(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 konum, double r, double hasar) {
		ServerLevel level = oyuncu.level();
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, konum, r + 0.3, 3)) {
			if (!v.eVurulan.add(e)) continue;
			Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.FIZIKSEL);
			ofkeEkle(durum, v, Katilim.sampiyonMu(e) ? durum.d(KESIK, "ofkeSampiyon") : durum.d(KESIK, "ofke"), level.getGameTime());
			GorselEfekt.patlama(level, STIL_OS_ISABET, e.position().add(0, e.getBbHeight() * 0.6, 0), 1.3, 8);
		}
	}

	// --- 4: Ölümsüz Öfke -----------------------------------------------------------------------------------------------------

	private boolean olumsuzOfke(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		int sure = durum.tick(OFKE, "sure");
		OlumEsigi.ver(oyuncu, durum.d(OFKE, "enAzCan"), sure);
		ofkeEkle(durum, v, durum.d(OFKE, "ofke"), level.getGameTime());
		v.rBitis = level.getGameTime() + sure;
		GorselEfekt.varlik(level, STIL_OS_OFKE, oyuncu, 1, sure);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.5F, 1.6F);
		return true;
	}

	// --- Tick ----------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		long simdi = oyuncu.level().getGameTime();
		var p = durum.statlar.veri.pasif;
		// Öfke sönmesi
		if (simdi - v.sonSavas > Math.round(p.d("sonmeBekleme") * 20) && v.ofke > 0) v.ofke = Math.max(0, v.ofke - p.d("sonme") / 20);
		durum.statlar.kaliciAyarla("kritik", "os_ofke", v.ofke / p.d("enCok") * p.d("kritikEnCok"));
		kanHirsiPasifi(oyuncu, durum);
		// Kükreme laneti: sırtı dönük olan yavaşlar
		var it = v.lanetli.entrySet().iterator();
		while (it.hasNext()) {
			var en = it.next();
			LivingEntity e = en.getKey();
			if (en.getValue() <= simdi || !e.isAlive()) {
				it.remove();
				continue;
			}
			if (sirtiDonuk(e, oyuncu)) KitleKontrol.yavaslat(e, 3, durum.d(KUKREME, "yavas"));
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		OlumEsigi.kaldir(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v) || durum.statlar == null) return;
		durum.statlar.kaliciAyarla("kritik", "os_ofke", 0);
		durum.statlar.kaliciAyarla("ad", "os_q", 0);
		v.ofke = 0;
		v.lanetli.clear();
	}

	/** Ölünce süren yetenek durumu biter (dirilince kaldığı yerden sürmesin). */
	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		// Dönen Kesik yarıda kaldı: varış geri çağrısı çalışmaz, dönen kılıç görseli burada kapanır
		if (v.eGorsel != 0) GorselEfekt.bitir(oyuncu.level(), v.eGorsel, oyuncu.position());
		v.eGorsel = 0;
		v.eVurulan.clear();
		// Ölümsüz Öfke penceresi
		OlumEsigi.kaldir(oyuncu);
		v.rBitis = 0;
	}

	/** Öfke, kaynak çubuğunun yerinde (LoL'deki gibi; dolunca parlar). */
	@Override
	public com.kuzencraft.sampiyonlar.stat.KaynakCubugu.Yuk kaynakYuku(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return new com.kuzencraft.sampiyonlar.stat.KaynakCubugu.Yuk(v.ofke, durum.statlar.veri.pasif.d("enCok"));
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return (int) Math.floor(v.ofke);
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.olmez_savasci", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, 0, 0, 0};
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	public static double ofke(PlayerState durum) {
		Veri v = durum.veri();
		return v.ofke;
	}

	public static void ofkeAyarla(PlayerState durum, double ofke) {
		Veri v = durum.veri();
		v.ofke = ofke;
		v.sonSavas = Long.MAX_VALUE / 4;
	}

	public static boolean lanetliMi(PlayerState durum, LivingEntity e) {
		Veri v = durum.veri();
		return v.lanetli.containsKey(e);
	}

	public static double sonIyilesme() {
		return sonIyilesme;
	}
}
