package com.kuzencraft.sampiyonlar.champion.champions;

import com.google.gson.JsonArray;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.UzakBagisiklik;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Hilal Mızrak (Hilal Mızrak esinli): hilal ağızlı mızrağıyla krallığını koruyan yaşlı muhafız komutanı.
 * <ul>
 *   <li>Pasif – Kararlılık: her 3. vuruş ek fiziksel hasar verir ve iyileştirir. Normal vuruşla ya da hücumla vurduğu son
 *       şampiyona 3 sn Meydan Okur.</li>
 *   <li>1 – Üç Pençe Darbesi: sonraki 3 vuruş ek hasarlı, her biri diğer beklemeleri 1 sn kısaltır, 3.'sü havaya kaldırır.</li>
 *   <li>2 – Rüzgâr Şimşek Olur: önüne yelpaze kesikler, ardından uzun, yavaşlatan mızrak saplaması (mermi).</li>
 *   <li>3 – Cüretkâr Hücum: düşmana atılır (Meydan Okunana daha uzaktan), çevreye büyü hasarı + yavaşlatma, saldırı hızı.</li>
 *   <li>4 – Hilal Muhafız: çevresini süpürür (mevcut cana göre), Meydan Okunmayanları itip sersemletir; 4 sn dairesinin
 *       dışındaki şampiyonlardan hasar almaz ({@link UzakBagisiklik}).</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → hilal_mizrak}).
 */
@KayitSirasi(37)
@StilAraligi(6000)
public class HilalMizrak extends Champion {
	// Görsel stiller (6000-6099; çizimleri istemcide client/efekt/stil/HilalMizrakEfektleri)
	public static final int STIL_HM_ISABET = 6001;      // Üç Pençe / Kararlılık vuruşu: kızıl-altın kıvılcım (patlama)
	public static final int STIL_HM_KONI = 6002;        // Rüzgâr Şimşek Olur kesikleri: yelpaze hilaller (ışın a→koni ucu)
	public static final int STIL_HM_MIZRAK = 6003;      // Rüzgâr Şimşek Olur saplaması: uzun beyaz-mavi mızrak ışığı (mermi)
	public static final int STIL_HM_HUCUM = 6004;       // Cüretkâr Hücum izi: altın şimşek şeridi (ışın)
	public static final int STIL_HM_HILAL = 6005;       // Hilal Muhafız süpürmesi: dönen geniş hilal + şok halkası (patlama; boyut = yarıçap)
	public static final int STIL_HM_KORUMA = 6006;      // Hilal Muhafız bağışıklığı: ayakta dönen mızrak halkası (varlık; boyut = yarıçap)
	public static final int STIL_HM_MEYDAN = 6007;      // Meydan Okuma işareti: başta altın hilal (varlık)

	private static final int PENCE = 0, SIMSEK = 1, HUCUM = 2, HILAL = 3;
	/** 3B model: Üç Pençe Darbesi'nin havaya kaldıran 3. vuruşunun klibi ({@code ModelAnimasyon.OZEL + n}; istemcide HilalMizrakModeli). */
	public static final int ANIM_UCUNCU = 0;

	public HilalMizrak() {
		super("hilal_mizrak", "Hilal Mızrak");
	}

	static final class Veri {
		long sonTick;
		int pasifSayac;
		int qKalan;
		long qBitis;
		LivingEntity meydan;
		long meydanBitis;
		int meydanGorsel;
		int wKalan = -1;
		Vec3 wYon;
		boolean atiliyor;
		int rKalan = -1;
		long rBitis;
		int rGorsel;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Ay Doğuşu Serisi", "Dört Kesik Hamlesi", "Sancak Sıçrayışı", "Ay Halkası"};
	}

	@Override
	public String rol() {
		return "Orman · Dövüşçü · Dalıcı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Mızrak Ritmi",
				"Her 3. vuruşun %15-60 SG (+%5-20 YG) ek fiziksel hasar verir ve seni azami canının %2-5'i (+%40-70 YG) kadar iyileştirir. "
						+ "Normal vuruşla ya da Sancak Sıçrayışı'yla vurduğun son şampiyon 3 sn Düelloya Çağrılı olur."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Sonraki 3 vuruşun +15-75 (+%45 bonus SG) fiziksel hasar verir; her biri diğer yeteneklerinin beklemesini 1 sn "
						+ "kısaltır. 3. vuruş hedefi 0,75 sn havaya kaldırır. (7-5 sn)",
				"Önüne 4 kesik savurursun (toplam 30-70 +%30 SG), ardından mızrağını saplarsın: 50-190 (+%90 SG) (+%65 YG) fiziksel, "
						+ "%50 yavaşlatma 1,5 sn. En uzaktaki şampiyon Düelloya Çağrılı olur. (12-8 sn)",
				"Nişangahtaki düşmana hücum edersin (Düelloya Çağrılıysa çok daha uzaktan): çevredekiler 50-150 (+%120 YG) büyü hasarı "
						+ "alır, 0,5 sn %30 yavaşlar. 5 sn %38-70 saldırı hızı. (11 sn)",
				"Mızrağınla çevreni süpürürsün: 75-275 (+%100 bonus SG) (+%110 YG) + mevcut canlarının %15'i fiziksel. Düelloya "
						+ "Çağrılı olmayanlar itilip 0,75 sn sersemler. 4 sn boyunca dairenin dışındaki şampiyonlardan hasar almazsın. (120-100 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case SIMSEK -> Nisan.cizgi(lolBlok(SIMSEK, "menzil"), lolBlok(SIMSEK, "genislik"));
			case HUCUM -> Nisan.hedef(lolBlok(HUCUM, "menzil"));
			case HILAL -> Nisan.cevre(lolBlok(HILAL, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case PENCE -> 7 * 20;
			case SIMSEK -> 12 * 20;
			case HUCUM -> 11 * 20;
			case HILAL -> 120 * 20;
			default -> 0;
		};
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). E hedefe atılma. */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == HUCUM;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case PENCE -> pence(oyuncu, durum, v);
			case SIMSEK -> simsek(oyuncu, durum, v);
			case HUCUM -> hucum(oyuncu, durum, v);
			case HILAL -> hilal(oyuncu, durum, v);
			default -> false;
		};
	}

	private static boolean sampiyon(LivingEntity e) {
		return e instanceof ServerPlayer || e instanceof Kukla;
	}

	private static int kademe(JsonArray esikler, int seviye) {
		int k = 0;
		for (int i = 0; i < esikler.size(); i++) if (seviye >= esikler.get(i).getAsInt()) k = i;
		return k;
	}

	// --- Pasif: Kararlılık ve Meydan Okuma ---------------------------------------------------------------------------

	/** Pasif sayacına bir vuruş ekler; 3.'sünde {@code hedef}e ek hasar + iyileşme. */
	private void pasifVurus(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef) {
		if (durum.statlar == null) return;
		if (++v.pasifSayac < 3) return;
		v.pasifSayac = 0;
		var ps = durum.statlar.veri.pasif;
		int seviye = durum.statlar.seviye;
		int k = kademe(ps.dizi("seviyeler"), seviye);
		if (hedef != null && hedef.isAlive() && !(hedef instanceof Yapi)) {
			double h = durum.ad() * ps.dizi("adOrani").get(k).getAsDouble() + durum.ap() * ps.dizi("apOrani").get(k).getAsDouble();
			Hasar.procHasar(oyuncu, hedef, h, Hasar.Tur.FIZIKSEL);
			GorselEfekt.patlama(oyuncu.level(), STIL_HM_ISABET, hedef.position().add(0, hedef.getBbHeight() * 0.6, 0), 1.3, 8);
		}
		int ik = kademe(ps.dizi("iyilesmeSeviyeleri"), seviye);
		double iyilesme = durum.statlar.maxCan() * ps.dizi("iyilesme").get(ik).getAsDouble() + durum.ap() * ps.dizi("iyilesmeApOrani").get(ik).getAsDouble();
		Destek.iyilestir(oyuncu, (float) iyilesme);
	}

	private void meydanOku(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef) {
		if (!sampiyon(hedef) || !hedef.isAlive() || durum.statlar == null) return;
		ServerLevel level = oyuncu.level();
		int sure = (int) Math.round(durum.statlar.veri.pasif.d("meydanSure") * 20);
		if (v.meydan != null && v.meydanBitis > level.getGameTime()) GorselEfekt.bitir(level, v.meydanGorsel, v.meydan.position());
		v.meydan = hedef;
		v.meydanBitis = level.getGameTime() + sure;
		v.meydanGorsel = GorselEfekt.varlik(level, STIL_HM_MEYDAN, hedef, 1, sure);
	}

	private static boolean meydanOkundu(ServerPlayer oyuncu, Veri v, LivingEntity e) {
		return e != null && e == v.meydan && v.meydanBitis > oyuncu.level().getGameTime();
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		if (v.qKalan > 0 && simdi < v.qBitis) {
			v.qKalan--;
			v.qBitis = simdi + durum.tick(PENCE, "sure");
			// 3B model: 3. vuruşta düz vuruş klibi yerine alttan yukarı savurma (aynı tıkta yayınlanan düz vuruşun yerine geçer)
			if (v.qKalan == 0) {
				com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.yayinla(oyuncu, com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.OZEL + ANIM_UCUNCU, 0);
			}
			if (!(hedef instanceof Yapi) && hedef.isAlive()) {
				Hasar.procHasar(oyuncu, hedef, durum.d(PENCE, "hasar") + durum.bonusAd() * durum.d(PENCE, "bonusAdOrani"), Hasar.Tur.FIZIKSEL);
				if (v.qKalan == 0 && hedef.isAlive()) KitleKontrol.havayaKaldir(hedef, durum.tick(PENCE, "hava"), 1.3);
			}
			int azalt = durum.tick(PENCE, "beklemeAzaltma");
			for (int s = SIMSEK; s <= HILAL; s++) durum.sayaclar[s] = Math.max(0, durum.sayaclar[s] - azalt);
			GorselEfekt.patlama(level, STIL_HM_ISABET, hedef.position().add(0, hedef.getBbHeight() * 0.6, 0), v.qKalan == 0 ? 1.4 : 0.9, 7);
			level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.9F, v.qKalan == 0 ? 0.7F : 1.1F);
		}
		pasifVurus(oyuncu, durum, v, hedef);
		meydanOku(oyuncu, durum, v, hedef);
	}

	// --- 1: Üç Pençe Darbesi --------------------------------------------------------------------------------------------

	private boolean pence(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.qKalan = 3;
		v.qBitis = oyuncu.level().getGameTime() + durum.tick(PENCE, "sure");
		if (durum.statlar != null) durum.statlar.sonrakiSaldiri = 0;
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 1.0F, 1.2F);
		return true;
	}

	// --- 2: Rüzgâr Şimşek Olur ------------------------------------------------------------------------------------------

	private boolean simsek(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.wKalan >= 0) return false;
		ServerLevel level = oyuncu.level();
		Vec3 b = oyuncu.getLookAngle();
		Vec3 duz = new Vec3(b.x, 0, b.z);
		v.wYon = duz.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : duz.normalize();
		// Kesikler: koni (160 derece)
		double r = durum.blok(SIMSEK, "koniMenzil") + 0.4; // kenardan kenara (hedefin yarı genişliği)
		double yarimAci = Math.toRadians(durum.d(SIMSEK, "koniAci") / 2);
		double kesik = durum.d(SIMSEK, "kesikHasar") + durum.ad() * durum.d(SIMSEK, "kesikAdOrani");
		int sayi = (int) durum.d(SIMSEK, "kesikSayi");
		LivingEntity ilk = null;
		double ilkMesafe = Double.MAX_VALUE;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 3)) {
			Vec3 f = new Vec3(e.getX() - oyuncu.getX(), 0, e.getZ() - oyuncu.getZ());
			if (f.lengthSqr() > 0.25 && Math.acos(Math.max(-1, Math.min(1, f.normalize().dot(v.wYon)))) > yarimAci) continue;
			for (int i = 0; i < sayi && e.isAlive(); i++) Hasar.yetenek(oyuncu, e, kesik, Hasar.Tur.FIZIKSEL);
			if (f.length() < ilkMesafe) {
				ilkMesafe = f.length();
				ilk = e;
			}
		}
		if (ilk != null) pasifVurus(oyuncu, durum, v, ilk);
		Vec3 m = oyuncu.position().add(0, 1.0, 0);
		GorselEfekt.isin(level, STIL_HM_KONI, m, m.add(v.wYon.scale(r)), durum.d(SIMSEK, "koniAci"), 8);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 1.2F);
		v.wKalan = Math.max(0, durum.tick(SIMSEK, "gecikme"));
		return true;
	}

	private void saplama(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 bas = oyuncu.position().add(0, 1.1, 0).add(v.wYon.scale(0.6));
		double hiz = durum.blok(SIMSEK, "hiz") / 20;
		double h = durum.d(SIMSEK, "hasar") + durum.ad() * durum.d(SIMSEK, "adOrani") + durum.ap() * durum.d(SIMSEK, "apOrani");
		int yavasSure = (int) Math.round((durum.d(SIMSEK, "yavasSure") + durum.d(SIMSEK, "yavasApEk") * durum.ap() / 100) * 20);
		List<LivingEntity> vurulan = new ArrayList<>();
		Mermi m = new Mermi(oyuncu, bas, v.wYon, hiz, durum.blok(SIMSEK, "menzil"))
				.genislik(Math.max(0.5, durum.blok(SIMSEK, "genislik")))
				.maksIsabet(64)
				.gorsel(STIL_HM_MIZRAK, 1.0F)
				.isabet((e, mm) -> {
					if (e instanceof Yapi) return;
					Hasar.yetenek(oyuncu, e, h, Hasar.Tur.FIZIKSEL);
					KitleKontrol.yavaslat(e, yavasSure, durum.d(SIMSEK, "yavas"));
					GorselEfekt.patlama(level, STIL_HM_ISABET, e.position().add(0, e.getBbHeight() * 0.6, 0), 0.9, 6);
					vurulan.add(e);
				})
				.bitince(son -> saplamaBitti(oyuncu, durum, v, vurulan))
				.engellenince(son -> saplamaBitti(oyuncu, durum, v, vurulan));
		Mermi.firlat(m);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, 1.4F);
	}

	private void saplamaBitti(ServerPlayer oyuncu, PlayerState durum, Veri v, List<LivingEntity> vurulan) {
		if (vurulan.isEmpty() || !oyuncu.isAlive()) return;
		pasifVurus(oyuncu, durum, v, vurulan.getFirst());
		// En uzaktaki şampiyona Meydan Okunur
		LivingEntity en = null;
		for (LivingEntity e : vurulan) {
			if (sampiyon(e) && e.isAlive() && (en == null || e.distanceToSqr(oyuncu) > en.distanceToSqr(oyuncu))) en = e;
		}
		if (en != null) meydanOku(oyuncu, durum, v, en);
	}

	// --- 3: Cüretkâr Hücum ----------------------------------------------------------------------------------------------

	private boolean hucum(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.atiliyor) return false;
		double menzil = durum.blok(HUCUM, "menzil") + 1.2;
		double meydanMenzil = durum.blok(HUCUM, "meydanMenzil") + 1.2;
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, meydanMenzil,
				e -> KitleKontrol.dusmanMi(oyuncu, e) && !(e instanceof Yapi) && (meydanOkundu(oyuncu, v, e) || e.distanceTo(oyuncu) <= menzil));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_dusman_yok_genel"));
			return false;
		}
		ServerLevel level = oyuncu.level();
		Vec3 bas = oyuncu.position();
		double hiz = durum.blok(HUCUM, "hiz") / 20;
		v.atiliyor = true;
		Hareket.atil(oyuncu, hedef, hiz, (int) Math.ceil(bas.distanceTo(hedef.position()) / hiz) + 8, x -> hucumVardi(oyuncu, durum, v, hedef), null);
		GorselEfekt.isin(level, STIL_HM_HUCUM, bas.add(0, 1, 0), hedef.position().add(0, 1, 0), 0.8, 8);
		level.playSound(null, bas.x, bas.y, bas.z, SoundEvents.HORSE_GALLOP, SoundSource.PLAYERS, 1.2F, 1.0F);
		return true;
	}

	private void hucumVardi(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef) {
		v.atiliyor = false;
		if (!oyuncu.isAlive()) return;
		ServerLevel level = oyuncu.level();
		Vec3 m = oyuncu.position();
		double h = durum.d(HUCUM, "hasar") + durum.ap() * durum.d(HUCUM, "apOrani");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, m, durum.blok(HUCUM, "yaricap") + 0.4, 3)) {
			Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU);
			KitleKontrol.yavaslat(e, durum.tick(HUCUM, "yavasSure"), durum.d(HUCUM, "yavas"));
		}
		if (hedef.isAlive()) meydanOku(oyuncu, durum, v, hedef);
		if (durum.statlar != null) {
			double sh = durum.d(HUCUM, "saldiriHizi") + durum.d(HUCUM, "saldiriHiziAp") * durum.ap() / 100;
			durum.statlar.geciciEkle("saldiriHizi", "hm_e", sh, durum.tick(HUCUM, "sure"), level.getGameTime());
		}
		GorselEfekt.patlama(level, STIL_HM_HILAL, m, durum.blok(HUCUM, "yaricap"), 8);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.6F, 1.3F);
	}

	// --- 4: Hilal Muhafız -----------------------------------------------------------------------------------------------

	private boolean hilal(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.rKalan >= 0) return false;
		v.rKalan = Math.max(0, durum.tick(HILAL, "gecikme"));
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 1.0F, 0.7F);
		return true;
	}

	private void hilalSupur(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 m = oyuncu.position();
		double r = durum.blok(HILAL, "yaricap");
		double temel = durum.d(HILAL, "hasar") + durum.bonusAd() * durum.d(HILAL, "bonusAdOrani") + durum.ap() * durum.d(HILAL, "apOrani");
		double itme = durum.blok(HILAL, "itme");
		int itmeSure = Math.max(1, durum.tick(HILAL, "itmeSure"));
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, m, r, 3)) {
			double mevcut = Hasar.lolOlcekli(e) ? e.getHealth() : e.getHealth() * Hasar.VANILLA_OLCEK;
			double h = temel + durum.d(HILAL, "mevcutCanOrani") * mevcut;
			if (!sampiyon(e)) h = Math.min(h, durum.d(HILAL, "birimSinir"));
			Hasar.yetenek(oyuncu, e, h, Hasar.Tur.FIZIKSEL);
			if (!e.isAlive() || meydanOkundu(oyuncu, v, e)) continue;
			KitleKontrol.sersemlet(e, durum.tick(HILAL, "sersem"));
			Vec3 f = new Vec3(e.getX() - m.x, 0, e.getZ() - m.z);
			Vec3 yon = f.lengthSqr() < 1.0E-4 ? oyuncu.getLookAngle().multiply(1, 0, 1).normalize() : f.normalize();
			double yol = Math.max(0.5, itme - f.length());
			Vec3 varis = m.add(yon.scale(f.length() + yol));
			// Zorla yer değiştirme (itme): rakibin kendi atılması değil (Ani Darbe vermez, atılma kesiciye takılmaz)
			Hareket.surukle(e, new Vec3(varis.x, e.getY(), varis.z), yol / itmeSure, itmeSure + 4, null, null);
		}
		int sure = durum.tick(HILAL, "bagisiklikSure");
		UzakBagisiklik.ver(oyuncu, durum.blok(HILAL, "bagisiklikYaricap"), sure);
		if (v.rBitis > level.getGameTime()) GorselEfekt.bitir(level, v.rGorsel, m);
		v.rBitis = level.getGameTime() + sure;
		v.rGorsel = GorselEfekt.varlik(level, STIL_HM_KORUMA, oyuncu, durum.blok(HILAL, "bagisiklikYaricap"), sure);
		GorselEfekt.patlama(level, STIL_HM_HILAL, m, r, 12);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.5F, 0.6F);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6F, 1.4F);
	}

	// --- Tick -----------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		long simdi = oyuncu.level().getGameTime();
		v.sonTick = simdi;
		if (v.qKalan > 0 && simdi >= v.qBitis) v.qKalan = 0;
		if (v.wKalan >= 0 && v.wKalan-- == 0) {
			if (oyuncu.isAlive()) saplama(oyuncu, durum, v);
		}
		if (v.rKalan >= 0 && v.rKalan-- == 0) {
			if (oyuncu.isAlive()) hilalSupur(oyuncu, durum, v);
		}
		if (v.atiliyor && !Hareket.atiliyorMu(oyuncu)) v.atiliyor = false;
		if (v.meydan != null && (v.meydanBitis <= simdi || !v.meydan.isAlive())) v.meydan = null;
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		ServerLevel level = oyuncu.level();
		UzakBagisiklik.kaldir(oyuncu);
		if (v.rBitis > level.getGameTime()) GorselEfekt.bitir(level, v.rGorsel, oyuncu.position());
		if (v.meydan != null && v.meydanBitis > level.getGameTime()) GorselEfekt.bitir(level, v.meydanGorsel, v.meydan.position());
		v.wKalan = -1;
		v.rKalan = -1;
		if (durum.statlar != null) durum.statlar.geciciKaldir("hm_e");
	}

	/** Ölünce süren yetenek durumu biter (dirilince kaldığı yerden sürmesin). */
	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		ServerLevel level = oyuncu.level();
		v.qKalan = 0; // Üç Pençe Darbesi penceresi
		v.wKalan = -1; // bekleyen mızrak saplaması
		v.rKalan = -1; // bekleyen süpürme
		v.atiliyor = false; // hücumun varış geri çağrısı çalışmayacak
		// Hilal Muhafız bağışıklığı ve mızrak halkası
		UzakBagisiklik.kaldir(oyuncu);
		if (v.rBitis > level.getGameTime()) GorselEfekt.bitir(level, v.rGorsel, oyuncu.position());
		v.rBitis = 0;
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.pasifSayac;
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		int[] s = new int[4];
		if (v.qKalan > 0) s[PENCE] = (int) Math.max(0, v.qBitis - v.sonTick);
		s[HILAL] = (int) Math.max(0, v.rBitis - v.sonTick);
		return s;
	}

	// --- Testler için ---------------------------------------------------------------------------------------------------

	public static LivingEntity meydan(PlayerState durum) {
		Veri v = durum.veri();
		return v.meydanBitis > v.sonTick ? v.meydan : null;
	}

	public static int pasifSayac(PlayerState durum) {
		Veri v = durum.veri();
		return v.pasifSayac;
	}
}
