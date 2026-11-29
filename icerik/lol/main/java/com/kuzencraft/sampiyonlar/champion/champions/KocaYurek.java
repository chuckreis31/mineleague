package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.YonluKalkan;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Koca Yürek (Koca Yürek esinli): kocaman bıyıklı, güler yüzlü dağ adamı; sırtında bir kasa kapısından dövülmüş dev kalkan.
 * <ul>
 *   <li>Pasif – Sarsıcı Darbeler: vuruşların ve Kış Isırığı yığın koyar (dostların vuruşları da ekler); 4. yığında hedef
 *       büyü hasarı alır ve sersemler, sonra bir süre bağışıktır (bu sürede vuruşların ek hasar verir).</li>
 *   <li>1 – Kış Isırığı: buz fırlatır; vurduğunu yavaşlatır, bir yığın koyar.</li>
 *   <li>2 – Arkamda Dur: bir dosta atılır, ikiniz de zırh ve büyü direnci kazanırsınız.</li>
 *   <li>3 – Kırılmaz: kalkanını önüne kaldırır; önden gelen mermileri durdurur, önden gelen ilk hasarı yok eder,
 *       sonrakileri azaltır.</li>
 *   <li>4 – Buzul Yarığı: yeri yarar; yoldakiler havaya kalkar (ilk şampiyon uzaklığa göre daha uzun), yarık yavaşlatan buz
 *       alanı bırakır.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → koca_yurek}). Kış Isırığı rüzgar duvarına takılır; Kırılmaz ortak
 * {@link YonluKalkan} ile.
 */
@KayitSirasi(29)
@StilAraligi(4900)
public class KocaYurek extends Champion {
	// Görsel stiller (4900-4999; çizimleri istemcide client/efekt/stil/KocaYurekEfektleri)
	public static final int STIL_KY_BUZ = 4901;         // Kış Isırığı: dönen buz kütlesi (mermi)
	public static final int STIL_KY_KALKAN = 4902;      // Kırılmaz: önde dev kapı kalkanı (varlık; boyut = kalkanın yatay açısı, derece)
	public static final int STIL_KY_YARIK = 4903;       // Buzul Yarığı: yerden fışkıran buz sivrileri (ışın)
	public static final int STIL_KY_BUZ_ALAN = 4904;    // Buzul Yarığı alanı: yerde buz şeridi (ışın)
	public static final int STIL_KY_YIGIN = 4905;       // Sarsıcı Darbeler: hedefin üstünde yığın kadar buz yumruğu (varlık; boyut = yığın)
	public static final int STIL_KY_ISABET = 4906;      // buz kırığı (patlama)
	public static final int STIL_KY_DIRENC = 4907;      // Arkamda Dur: gövdede buz kalkan parıltısı (varlık)

	private static final int ISIRIK = 0, ARKAMDA = 1, KIRILMAZ = 2, YARIK = 3;

	public KocaYurek() {
		super("koca_yurek", "Koca Yürek");
	}

	static final class Yigin {
		int sayi;
		long bitis;
		int gorsel;
	}

	/** İlerleyen Buzul Yarığı. */
	static final class Dalga {
		final Vec3 bas, yon;
		final double menzil;
		double gidilen;
		boolean ilkSampiyon;
		final Set<LivingEntity> vurulan = new HashSet<>();

		Dalga(Vec3 bas, Vec3 yon, double menzil) {
			this.bas = bas;
			this.yon = yon;
			this.menzil = menzil;
		}
	}

	/** Buz alanı (çizgi). */
	record BuzAlani(Vec3 bas, Vec3 yon, double uzunluk, long bitis) {}

	static final class Veri {
		final Map<LivingEntity, Yigin> yiginlar = new HashMap<>();
		final Map<LivingEntity, Long> bagisik = new HashMap<>();
		final Map<LivingEntity, Double> sonTetik = new HashMap<>();
		int rKalan = -1;
		Vec3 rYon;
		Dalga dalga;
		BuzAlani alan;
		boolean atiliyor;
		LivingEntity atilmaDostu;
		int eGorsel;
		long eBitis;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Buz Fırlatışı", "Omuz Omuza", "Demir Kapı", "Parçalanan Tundra"};
	}

	@Override
	public String rol() {
		return "Destek · Tank";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Gümleyen Yumruklar",
				"Vuruşların ve Buz Fırlatışı hedefe yığın koyar (4 sn); dostların vuruşları da yığın ekler. 4. yığında hedef 26-196 büyü "
						+ "alır ve 1,25-1,75 sn sersemler; sonra 8-4 sn bağışıktır, bu sürede vuruşların %40'ı kadar ek büyü verir."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Önüne buz fırlatırsın: ilk düşmana 75-255 (+azami canının %2,5'i) büyü; %70 yavaşlatma (2 sn'de azalır) ve bir "
						+ "Gümleyen Yumruklar yığını. (8-6 sn)",
				"Nişangahtaki dosta atılır, en yakın düşman şampiyonla onun arasına inersin. 3 sn dosta 20-40 (+bonus zırh/büyü "
						+ "direncinin %12'si), sana 20-40 (+%36) zırh ve büyü direnci. (12-8 sn)",
				"3-4 sn kalkanını baktığın yöne kaldırırsın: önden gelen düşman mermileri kalkanda durur, önden gelen ilk şampiyon "
						+ "hasarı yok olur, sonrakiler %35-55 azalır. %10 hareket hızı. (16-8 sn)",
				"Yarım saniye sonra önündeki yeri yararsın: yoldaki düşmanlar 150-350 (+%60 YG) büyü alır ve havaya kalkar (ilk "
						+ "şampiyon uzaklığa göre 0,6-2 sn, diğerleri 0,6 sn). Yarık 4 sn %40-60 yavaşlatan buz alanı bırakır. (130-100 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case ISIRIK -> Nisan.cizgi(lolBlok(ISIRIK, "menzil"), lolBlok(ISIRIK, "genislik"));
			case ARKAMDA -> Nisan.dost(lolBlok(ARKAMDA, "menzil"));
			case YARIK -> Nisan.cizgi(lolBlok(YARIK, "menzil"), lolBlok(YARIK, "genislik"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case ISIRIK -> 8 * 20;
			case ARKAMDA -> 12 * 20;
			case KIRILMAZ -> 16 * 20;
			case YARIK -> 130 * 20;
			default -> 0;
		};
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). W dosta atılma. */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == ARKAMDA;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case ISIRIK -> isirik(oyuncu, durum, v);
			case ARKAMDA -> arkamda(oyuncu, durum, v);
			case KIRILMAZ -> kirilmaz(oyuncu, durum, v);
			case YARIK -> yarik(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Pasif: Sarsıcı Darbeler ---------------------------------------------------------------------------------------------

	private static int kademe(PlayerState durum) {
		var p = durum.statlar.veri.pasif;
		var esikler = p.dizi("seviyeler");
		int k = 1;
		for (int i = 0; i < esikler.size(); i++) if (durum.statlar.seviye >= esikler.get(i).getAsInt()) k = i + 1;
		return k;
	}

	/** Hedefe bir yığın ekler; 4. yığında patlar. @param braumKoyar false: dost vuruşu (yalnız var olan yığına eklenir) */
	private void yiginEkle(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef, boolean braumKoyar) {
		if (durum.statlar == null || hedef instanceof Yapi || !hedef.isAlive() || !KitleKontrol.dusmanMi(oyuncu, hedef)) return;
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		Long bag = v.bagisik.get(hedef);
		if (bag != null && bag > simdi) return;
		var p = durum.statlar.veri.pasif;
		Yigin y = v.yiginlar.get(hedef);
		if (y != null && y.bitis <= simdi) {
			GorselEfekt.bitir(level, y.gorsel, hedef.position());
			v.yiginlar.remove(hedef);
			y = null;
		}
		if (y == null) {
			if (!braumKoyar) return;
			y = new Yigin();
			v.yiginlar.put(hedef, y);
		}
		y.sayi++;
		int sure = (int) Math.round(p.d("yiginSure") * 20);
		y.bitis = simdi + sure;
		GorselEfekt.bitir(level, y.gorsel, hedef.position());
		if (y.sayi >= (int) p.d("yiginEnCok")) {
			v.yiginlar.remove(hedef);
			double h = LolVeri.seviyeArasi(p.d("hasar", 1), p.d("hasar", 2), durum.statlar.seviye);
			Hasar.procHasar(oyuncu, hedef, h, Hasar.Tur.BUYU);
			int k = kademe(durum);
			KitleKontrol.sersemlet(hedef, (int) Math.round(p.d("sersem", k) * 20));
			v.bagisik.put(hedef, simdi + Math.round(p.d("bagisiklik", k) * 20));
			v.sonTetik.put(hedef, h);
			GorselEfekt.varlik(level, STIL_KY_YIGIN, hedef, 4, 16);
			GorselEfekt.patlama(level, STIL_KY_ISABET, hedef.position().add(0, hedef.getBbHeight() * 0.6, 0), 1.6, 10);
			level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.2F, 0.7F);
		} else {
			y.gorsel = GorselEfekt.varlik(level, STIL_KY_YIGIN, hedef, y.sayi, sure);
		}
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (durum.statlar == null || hedef instanceof Yapi) return;
		Veri v = durum.veri();
		Long bag = v.bagisik.get(hedef);
		if (bag != null && bag > oyuncu.level().getGameTime()) {
			// Bağışıklık sırasında: tetikleme hasarının %40'ı ek büyü
			Double son = v.sonTetik.get(hedef);
			if (son != null) Hasar.procHasar(oyuncu, hedef, son * durum.statlar.veri.pasif.d("ekOran"), Hasar.Tur.BUYU);
			return;
		}
		yiginEkle(oyuncu, durum, v, hedef, true);
	}

	/** Dost şampiyonların normal vuruşları, Koca Yürek'in yığın koyduğu hedefe yığın ekler. */
	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (!Hasar.otomatikAktif() || !(kaynak.getEntity() instanceof ServerPlayer vuran) || hedef.level().getServer() == null) return;
		for (ServerPlayer p : hedef.level().getServer().getPlayerList().getPlayers()) {
			if (p == vuran || !KitleKontrol.dostMu(p, vuran)) continue;
			PlayerState d = AbilityManager.durumVarsa(p, this);
			if (d == null) continue;
			Veri v = d.veri();
			if (v.yiginlar.containsKey(hedef)) yiginEkle(p, d, v, hedef, false);
		}
	}

	// --- 1: Kış Isırığı ------------------------------------------------------------------------------------------------------

	private boolean isirik(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.4, 0).add(bakis.scale(0.6));
		double h = durum.d(ISIRIK, "hasar") + durum.d(ISIRIK, "canOrani") * Hasar.lolCan(oyuncu);
		Mermi.firlat(new Mermi(oyuncu, bas, bakis, durum.blok(ISIRIK, "hiz") / 20, durum.blok(ISIRIK, "menzil"))
				.genislik(durum.blok(ISIRIK, "genislik") / 2)
				.maksIsabet(1)
				.gorsel(STIL_KY_BUZ, 0.8F)
				.isabet((e, m) -> {
					Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU);
					KitleKontrol.yavaslatAzalan(e, durum.tick(ISIRIK, "yavasSure"), durum.d(ISIRIK, "yavas"));
					yiginEkle(oyuncu, durum, v, e, true);
					GorselEfekt.patlama(level, STIL_KY_ISABET, e.position().add(0, e.getBbHeight() * 0.6, 0), 1.2, 8);
					level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0F, 1.3F);
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 1.5F, 0.5F);
		return true;
	}

	// --- 2: Arkamda Dur ------------------------------------------------------------------------------------------------------

	private boolean arkamda(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.atiliyor) return false;
		LivingEntity dost = Hedefleme.nisanAlinanDost(oyuncu, durum.blok(ARKAMDA, "menzil") + 1.2);
		if (dost == null || dost == oyuncu) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_dost_yok"));
			return false;
		}
		// En yakın düşman şampiyonun tarafına in (yoksa dostun ötesine)
		LivingEntity dusman = null;
		double enYakin = Double.MAX_VALUE;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, dost.position(), durum.blok(ARKAMDA, "aramaMenzil"), 4)) {
			if (!Katilim.sampiyonMu(e)) continue;
			double d = e.distanceToSqr(dost);
			if (d < enYakin) {
				enYakin = d;
				dusman = e;
			}
		}
		Vec3 yon = dusman != null ? dusman.position().subtract(dost.position()) : dost.position().subtract(oyuncu.position());
		yon = new Vec3(yon.x, 0, yon.z);
		yon = yon.lengthSqr() < 1.0E-4 ? Hedefleme.duzBakis(oyuncu) : yon.normalize();
		Vec3 varis = dost.position().add(yon.scale(dost.getBbWidth() / 2 + 1.0));
		int sure = Math.max(2, durum.tick(ARKAMDA, "atilmaSure"));
		double hiz = Math.max(0.6, oyuncu.position().distanceTo(varis) / sure);
		v.atiliyor = true;
		v.atilmaDostu = dost;
		Hareket.atilDuvarAsar(oyuncu, varis, hiz, sure + 14, x -> { // birime atılma duvar aşar
			v.atiliyor = false;
			direncVer(oyuncu, durum, dost);
		}, null);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_STEP, SoundSource.PLAYERS, 1.5F, 0.8F);
		return true;
	}

	private void direncVer(ServerPlayer oyuncu, PlayerState durum, LivingEntity dost) {
		if (durum.statlar == null) return;
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		int sure = durum.tick(ARKAMDA, "sure");
		double taban = durum.d(ARKAMDA, "direnc");
		double bz = durum.statlar.bonusZirh(), bb = durum.statlar.bonus("buyuDirenci");
		durum.statlar.geciciEkle("zirh", "ky_w_zirh", taban + durum.d(ARKAMDA, "kendiOran") * bz, sure, simdi);
		durum.statlar.geciciEkle("buyuDirenci", "ky_w_bd", taban + durum.d(ARKAMDA, "kendiOran") * bb, sure, simdi);
		Statlar ds = Hasar.statlar(dost);
		if (ds != null) {
			ds.geciciEkle("zirh", "ky_w_dost_zirh", taban + durum.d(ARKAMDA, "dostOran") * bz, sure, simdi);
			ds.geciciEkle("buyuDirenci", "ky_w_dost_bd", taban + durum.d(ARKAMDA, "dostOran") * bb, sure, simdi);
		}
		GorselEfekt.varlik(level, STIL_KY_DIRENC, oyuncu, 1, sure);
		GorselEfekt.varlik(level, STIL_KY_DIRENC, dost, 1, sure);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 1.5F, 0.7F);
	}

	// --- 3: Kırılmaz ---------------------------------------------------------------------------------------------------------

	private boolean kirilmaz(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 yon = Hedefleme.duzBakis(oyuncu);
		int sure = durum.tick(KIRILMAZ, "sure");
		YonluKalkan.ver(oyuncu, yon, durum.d(KIRILMAZ, "azaltma"), durum.blok(KIRILMAZ, "kalkanMesafe") + oyuncu.getBbWidth() / 2 + 0.6, sure, true);
		if (durum.statlar != null) durum.statlar.geciciEkle("hareket", "ky_e", durum.d(KIRILMAZ, "hareket"), sure, level.getGameTime());
		if (v.eBitis > level.getGameTime()) GorselEfekt.bitir(level, v.eGorsel, oyuncu.position());
		float yaw = (float) Math.toDegrees(Math.atan2(-yon.x, yon.z));
		v.eGorsel = GorselEfekt.varlik(level, STIL_KY_KALKAN, oyuncu, yaw, sure);
		v.eBitis = level.getGameTime() + sure;
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 1.0F, 0.8F);
		return true;
	}

	// --- 4: Buzul Yarığı -----------------------------------------------------------------------------------------------------

	private boolean yarik(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.rKalan >= 0 || v.dalga != null) return false;
		v.rYon = Hedefleme.duzBakis(oyuncu);
		v.rKalan = Math.max(0, durum.tick(YARIK, "gecikme"));
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.POLAR_BEAR_WARNING, SoundSource.PLAYERS, 1.5F, 0.6F);
		return true;
	}

	private void yarikBaslat(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double menzil = durum.blok(YARIK, "menzil");
		Vec3 bas = oyuncu.position();
		v.dalga = new Dalga(bas, v.rYon, menzil);
		Vec3 son = bas.add(v.rYon.scale(menzil));
		int yol = (int) Math.ceil(menzil / (durum.blok(YARIK, "hiz") / 20));
		int alanSure = durum.tick(YARIK, "alanSure");
		v.alan = new BuzAlani(bas, v.rYon, menzil, level.getGameTime() + yol + alanSure);
		GorselEfekt.isin(level, STIL_KY_YARIK, bas.add(0, 0.05, 0), son.add(0, 0.05, 0), durum.blok(YARIK, "genislik"), yol + 10);
		GorselEfekt.isin(level, STIL_KY_BUZ_ALAN, bas, son, durum.blok(YARIK, "genislik"), yol + alanSure);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 2.0F, 0.5F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8F, 0.8F);
	}

	private void dalgaTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Dalga d = v.dalga;
		ServerLevel level = oyuncu.level();
		double adim = durum.blok(YARIK, "hiz") / 20;
		double onceki = d.gidilen;
		d.gidilen = Math.min(d.menzil, d.gidilen + adim);
		double r = durum.blok(YARIK, "genislik") / 2;
		double h = durum.d(YARIK, "hasar") + durum.ap() * durum.d(YARIK, "apOrani");
		int enAz = (int) Math.round(durum.d(YARIK, "havaEnAz") * 20);
		double enCok = durum.d(YARIK, "havaEnCok");
		for (double s = onceki; s <= d.gidilen + 1.0E-6; s += 0.5) {
			Vec3 k = d.bas.add(d.yon.scale(Math.min(s, d.gidilen)));
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, k, r + 0.3, 3)) {
				if (!d.vurulan.add(e)) continue;
				Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU);
				int sure = enAz;
				if (!d.ilkSampiyon && Katilim.sampiyonMu(e)) {
					d.ilkSampiyon = true;
					double oran = Math.min(1, e.position().distanceTo(d.bas) / d.menzil);
					sure = (int) Math.round((durum.d(YARIK, "havaEnAz") + (enCok - durum.d(YARIK, "havaEnAz")) * oran) * 20);
					ilkHavaSuresi = sure;
				}
				KitleKontrol.havayaKaldir(e, sure, 1.6);
				GorselEfekt.patlama(level, STIL_KY_ISABET, e.position().add(0, 0.5, 0), 1.6, 10);
			}
		}
		if (d.gidilen >= d.menzil) v.dalga = null;
	}

	/** Testler için: ilk şampiyonun havaya kalkma süresi (tick). */
	private static int ilkHavaSuresi;

	// --- Tick ----------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		v.bagisik.values().removeIf(t -> t <= simdi);
		v.sonTetik.keySet().removeIf(e -> !v.bagisik.containsKey(e));
		for (Iterator<Map.Entry<LivingEntity, Yigin>> it = v.yiginlar.entrySet().iterator(); it.hasNext();) {
			var g = it.next();
			if (g.getValue().bitis <= simdi || !g.getKey().isAlive()) it.remove();
		}
		if (v.rKalan >= 0 && v.rKalan-- == 0) yarikBaslat(oyuncu, durum, v);
		// Atılma engele takılıp zaman aşımına uğradıysa (varinca çağrılmaz) dirençler yine verilir
		if (v.atiliyor && !Hareket.atiliyorMu(oyuncu)) {
			v.atiliyor = false;
			if (v.atilmaDostu != null && v.atilmaDostu.isAlive()) direncVer(oyuncu, durum, v.atilmaDostu);
		}
		if (v.dalga != null) dalgaTick(oyuncu, durum, v);
		if (v.alan != null) {
			if (v.alan.bitis() <= simdi) {
				v.alan = null;
			} else {
				int aralik = Math.max(1, durum.tick(YARIK, "yavasAralik"));
				if (simdi % aralik == 0) {
					double oran = durum.d(YARIK, "yavas");
					for (LivingEntity e : Hedefleme.cizgidekiDusmanlar(oyuncu, v.alan.bas().add(0, 0.9, 0), v.alan.yon(), v.alan.uzunluk(),
							durum.blok(YARIK, "genislik") / 2)) {
						if (!(e instanceof Yapi)) KitleKontrol.yavaslat(e, aralik + 2, oran);
					}
				}
			}
		}
		if (v.eBitis > simdi && !YonluKalkan.aktif(oyuncu)) {
			v.eBitis = 0;
			GorselEfekt.bitir(level, v.eGorsel, oyuncu.position());
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		ServerLevel level = oyuncu.level();
		YonluKalkan.kaldir(oyuncu);
		if (v.eBitis > level.getGameTime()) GorselEfekt.bitir(level, v.eGorsel, oyuncu.position());
		for (Yigin y : v.yiginlar.values()) GorselEfekt.bitir(level, y.gorsel, oyuncu.position());
		v.yiginlar.clear();
		v.dalga = null;
		v.alan = null;
		v.rKalan = -1;
		v.atiliyor = false;
	}

	/** Ölünce yarıda kalan atılma ve bekleyen yarık biter (yoksa dirilince üsten direnç verir / yarık açardı). */
	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		v.atiliyor = false;
		v.rKalan = -1;
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		return new int[4];
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	public static int yigin(ServerPlayer oyuncu, LivingEntity hedef) {
		PlayerState d = AbilityManager.durum(oyuncu);
		if (d == null || !(d.veri instanceof Veri v)) return 0;
		Yigin y = v.yiginlar.get(hedef);
		return y == null || y.bitis <= oyuncu.level().getGameTime() ? 0 : y.sayi;
	}

	public static boolean bagisikMi(ServerPlayer oyuncu, LivingEntity hedef) {
		PlayerState d = AbilityManager.durum(oyuncu);
		if (d == null || !(d.veri instanceof Veri v)) return false;
		Long b = v.bagisik.get(hedef);
		return b != null && b > oyuncu.level().getGameTime();
	}

	public static boolean buzAlaniVar(PlayerState durum) {
		Veri v = durum.veri();
		return v.alan != null;
	}

	public static int sonIlkHavaSuresi() {
		return ilkHavaSuresi;
	}
}
