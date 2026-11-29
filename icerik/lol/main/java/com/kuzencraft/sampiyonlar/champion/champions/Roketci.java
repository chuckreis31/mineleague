package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Roketçi (Roketçi esinli): iki silahlı, öldürdükçe coşan nişancı.
 * <ul>
 *   <li>Z – Değiştir: makineli (saldırdıkça saldırı hızı birikir) ↔ roketatar (mana harcar, menzil + alan hasarı).</li>
 *   <li>X – Şok: kısa yüklemeden sonra ilk düşmana çarpan elektrik atışı; hasar + yavaşlatma.</li>
 *   <li>C – Çatırtı Tuzakları: üç tuzak atar; üstüne basan şampiyon köklenir, çevresindekiler büyü hasarı alır.</li>
 *   <li>V – Mega Roket: haritayı aşan roket ilk şampiyonda patlar; uzağa gittikçe ve hedefin eksik canıyla güçlenir.</li>
 *   <li>Pasif – Heyecan: katılım (3 sn içinde vurduğun şampiyon, epik canavar ya da kule ölürse) hız ve saldırı hızı verir.</li>
 * </ul>
 * Sayılar LoL verisinden (data/sampiyonlar/lol_degerleri.json, "roketci").
 */
@KayitSirasi(12)
@StilAraligi(1200)
public class Roketci extends Champion {
	// Görsel stiller (1200-1299; çizimleri istemcide client/efekt/stil/RoketciEfektleri)
	// Roketçi (Roketçi esinli; pembe-camgöbeği)
	public static final int STIL_RC_MERMI = 1201;       // makineli mermisi: kısa pembe iz (mermi)
	public static final int STIL_RC_ROKET = 1202;       // roket: gövde + alev izi (mermi)
	public static final int STIL_RC_PATLAMA = 1203;     // roket patlaması: pembe-turuncu top + halka (patlama)
	public static final int STIL_RC_SOK = 1204;         // Şok: camgöbeği elektrik mermisi (mermi)
	public static final int STIL_RC_TUZAK = 1205;       // çatırtı tuzağı: dişli turuncu halka (yer)
	public static final int STIL_RC_KOK = 1206;         // tuzağa yakalanan: ayakta kapanan dişler (varlık)
	public static final int STIL_RC_MEGA = 1207;        // Mega Roket: büyük köpekbalığı roket (mermi)
	public static final int STIL_RC_MEGA_PATLAMA = 1208; // Mega Roket patlaması (patlama)

	/**
	 * 3B model görünüş bayrağı ({@link com.kuzencraft.sampiyonlar.champion.ModelBayraklari}): roketatar biçimi (istemcide
	 * RoketciModeli: omuzda roketatar, sırtta makineli, eldeki makineli gizli). Yalnız görüntü.
	 */
	public static final int BAYRAK_ROKET = 0;
	/** 3B model: roketatar biçiminin düz vuruş klibi ({@code ModelAnimasyon.OZEL + n}; istemcide RoketciModeli). */
	public static final int ANIM_ROKET = 0;
	public static final int STIL_RC_HEYECAN = 1209;     // Heyecan: pembe yıldızlar ve hız halkası (varlık)
	public static final int STIL_RC_ATIS = 1210;        // Şok yüklenmesi: namluda camgöbeği flaş (patlama)

	private static final int DEGISTIR = 0, SOK = 1, TUZAK = 2, MEGA = 3;
	/** Mega Roket göstergesi: küresel, ama çizgiyi 60 blokla sınırla. */
	private static final double MEGA_GOSTERGE = 60;

	public Roketci() {
		super("roketci", "Roketçi");
	}

	static final class Tuzak {
		final Vec3 konum;
		final long kurulma, bitis;
		final int gorselId;

		Tuzak(Vec3 konum, long kurulma, long bitis, int gorselId) {
			this.konum = konum;
			this.kurulma = kurulma;
			this.bitis = bitis;
			this.gorselId = gorselId;
		}
	}

	static final class Veri {
		boolean roket;
		int minigunYuk;
		int minigunKalan;
		/** Şok yüklenmesi: kalan tick (0 = yok). */
		int sokYukleme;
		Vec3 sokYon;
		int megaYukleme;
		Vec3 megaYon;
		final List<Tuzak> tuzaklar = new ArrayList<>();
		/** Bu tuzak kümesinin köklediği şampiyonlar (her biri bir kez). */
		final Set<UUID> tuzakVurulan = new HashSet<>();
		int heyecanYuk;
		int heyecanKalan;
		int heyecanSure;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Silah Değiş Tokuşu", "Kıvılcımlı Atış", "Isırgan Mayınlar", "Elveda Roketi"};
	}

	@Override
	public String rol() {
		return "Nişancı · Coşkulu";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Coşku Dalgası",
				"3 sn içinde vurduğun şampiyon, epik canavar, kule ya da inhibitör ölürse 6 sn boyunca azalan +%175 hareket ve +%25 saldırı hızı (şampiyonlarla 5 kata kadar)."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Silah değiştir. Makineli: saldırdıkça 3 kata kadar +%30-130 saldırı hızı. Roket: 20 mana, +100-200 menzil, %110 SG ve çevreye aynı hasar, %10 yavaş. (0,9 sn)",
				"Yüklenip elektrik atışı yapar: ilk düşmana 10-210 (+%140 SG) fiziksel hasar, 2 sn %40-80 yavaşlatma. (8-4 sn)",
				"3 tuzak atar (5 sn). Basan şampiyon 1,5 sn köklenir; çevredekiler 90-290 (+%100 YG) büyü hasarı alır. (24-10 sn)",
				"Küresel roket ilk şampiyonda patlar: uzaklıkla %10→%100, 200-500 (+%120 bonus SG) + eksik canın %25-35'i; çevreye %80. (85-45 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case SOK -> Nisan.cizgi(lolBlok(SOK, "menzil"), lolBlok(SOK, "genislik"));
			case TUZAK -> Nisan.alan(lolBlok(TUZAK, "menzil"), lolBlok(TUZAK, "patlamaYaricap"));
			case MEGA -> Nisan.cizgi(MEGA_GOSTERGE, lolBlok(MEGA, "genislik")).haritada(lolBlok(MEGA, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case DEGISTIR -> 18;
			case SOK -> 6 * 20;
			case TUZAK -> 17 * 20;
			case MEGA -> 65 * 20;
			default -> 0;
		};
	}

	// --- Yetenekler ---------------------------------------------------------------------------------------

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		switch (slot) {
			case DEGISTIR -> {
				v.roket = !v.roket;
				silahAyarla(durum, v);
				level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.PLAYERS, 1.0F,
						v.roket ? 0.7F : 1.4F);
				oyuncu.sendOverlayMessage(Component.translatable(v.roket ? "sampiyonlar.mesaj.roketci.roketatar" : "sampiyonlar.mesaj.roketci.makineli"));
				return true;
			}
			case SOK -> {
				if (v.sokYukleme > 0) return false;
				// LoL: yükleme süresi 0,6 sn; her %100 bonus saldırı hızı 0,08 sn kısaltır (en az 0,4 sn). Yüklerken köklenir.
				Statlar st = durum.statlar;
				double bonusAs = st == null ? 0 : Math.max(0, st.bonus("saldiriHizi"));
				double sure = Math.max(durum.d(SOK, "enAzAtisSure"), durum.d(SOK, "atisSure") - durum.d(SOK, "atisSureAzalma") * bonusAs);
				v.sokYukleme = Math.max(1, (int) Math.round(sure * 20));
				v.sokYon = oyuncu.getLookAngle();
				KitleKontrol.kokle(oyuncu, v.sokYukleme);
				GorselEfekt.patlama(level, STIL_RC_ATIS, Hedefleme.namlu(oyuncu, 1.8), 0.8, v.sokYukleme);
				level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6F, 2.0F);
				return true;
			}
			case TUZAK -> {
				tuzakAt(oyuncu, durum, v);
				return true;
			}
			case MEGA -> {
				if (v.megaYukleme > 0) return false;
				v.megaYukleme = Math.max(1, durum.tick(MEGA, "atisSure"));
				Vec3 b = oyuncu.getLookAngle();
				v.megaYon = new Vec3(b.x, 0, b.z).lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : new Vec3(b.x, 0, b.z).normalize();
				KitleKontrol.kokle(oyuncu, v.megaYukleme);
				level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.5F, 0.5F);
				return true;
			}
			default -> {
				return false;
			}
		}
	}

	/** Roket biçiminin kalıcı statları: +menzil, saldırı hızı cezası. */
	private static void silahAyarla(PlayerState durum, Veri v) {
		Statlar st = durum.statlar;
		if (st == null) return;
		st.kaliciAyarla("menzil", "rc_roket", v.roket ? durum.d(DEGISTIR, "roketMenzil") : 0);
		st.kaliciAyarla("saldiriHiziAzaltma", "rc_roket", v.roket ? durum.d(DEGISTIR, "roketSaldiriHiziCeza") : 0);
	}

	private static void minigunAyarla(PlayerState durum, Veri v) {
		if (durum.statlar == null) return;
		// LoL: ilk kat en yüksek bonusun yarısı, sonrakiler çeyreği (3 katta tamamı)
		double enFazla = durum.d(DEGISTIR, "minigunSaldiriHizi");
		double bonus = v.minigunYuk <= 0 ? 0
				: enFazla * (durum.d(DEGISTIR, "minigunIlkKat") + durum.d(DEGISTIR, "minigunSonrakiKat") * (v.minigunYuk - 1));
		durum.statlar.kaliciAyarla("saldiriHizi", "rc_minigun", bonus);
	}

	private void sokAt(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 bas = Hedefleme.namlu(oyuncu, 1.8);
		double hiz = LolVeri.blok(durum.d(SOK, "hiz")) / 20.0;
		Mermi.firlat(new Mermi(oyuncu, bas, v.sokYon, hiz, durum.blok(SOK, "menzil"))
				.genislik(durum.blok(SOK, "genislik") / 2 + 0.3) // +0,3: hedefin isabet kutusu payı (Minecraft)
				.gorsel(STIL_RC_SOK, 0.6F)
				.isabet((h, m) -> {
					AbilityManager.ekHasar(oyuncu, h, durum.d(SOK, "hasar") + durum.ad() * durum.d(SOK, "adOrani"), Hasar.Tur.FIZIKSEL);
					KitleKontrol.yavaslat(h, durum.tick(SOK, "yavaslatmaSure"), durum.d(SOK, "yavaslatma"));
					GorselEfekt.patlama(level, STIL_RC_ATIS, h.getBoundingBox().getCenter(), 1.2, 8);
					level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.4F, 2.0F);
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.4F, 1.8F);
	}

	private void tuzakAt(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		for (Tuzak t : v.tuzaklar) GorselEfekt.bitir(level, t.gorselId, t.konum);
		v.tuzaklar.clear();
		v.tuzakVurulan.clear();
		Vec3 merkez = com.kuzencraft.sampiyonlar.champion.Hedefleme.yereNisan(oyuncu, durum.blok(TUZAK, "menzil"));
		if (merkez == null) merkez = oyuncu.position(); // altında zemin olmayan boşluğa nişan: ayağının dibine
		Vec3 b = oyuncu.getLookAngle();
		Vec3 yan = new Vec3(-b.z, 0, b.x);
		yan = yan.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : yan.normalize();
		int adet = (int) durum.d(TUZAK, "adet");
		double aralik = durum.blok(TUZAK, "aralik");
		long simdi = level.getGameTime();
		long kurulma = simdi + durum.tick(TUZAK, "dusus") + durum.tick(TUZAK, "kurulma");
		long bitis = simdi + durum.tick(TUZAK, "dusus") + durum.tick(TUZAK, "sure");
		for (int i = 0; i < adet; i++) {
			// Yandaki tuzaklar da kendi zeminine (yokuşta gömülmesin / havada kalmasın)
			Vec3 p = com.kuzencraft.sampiyonlar.champion.Hedefleme.zemineOturt(level, merkez.add(yan.scale((i - (adet - 1) / 2.0) * aralik)), 2.0);
			int id = GorselEfekt.yer(level, STIL_RC_TUZAK, p, 0.9, (int) (bitis - simdi)); // tuzağın kendisi ~1 blok
			v.tuzaklar.add(new Tuzak(p, kurulma, bitis, id));
		}
		level.playSound(null, merkez.x, merkez.y, merkez.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.2F, 0.8F);
	}

	private void tuzakTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.tuzaklar.isEmpty()) return;
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		// Algılama yarıçapı kenardan: tuzağın 115 birimi + hedefin yarı genişliği
		double algi = durum.blok(TUZAK, "algilama");
		double patlama = durum.blok(TUZAK, "patlamaYaricap");
		Iterator<Tuzak> it = v.tuzaklar.iterator();
		while (it.hasNext()) {
			Tuzak t = it.next();
			if (simdi >= t.bitis) {
				it.remove();
				continue;
			}
			if (simdi < t.kurulma) continue;
			LivingEntity basan = null;
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, t.konum, algi + 0.5, 2.0)) { // +0,5: aday arama payı, kesin sınır aşağıda
				if (!Katilim.sampiyonMu(e) || v.tuzakVurulan.contains(e.getUUID())) continue;
				double d = Math.hypot(e.getX() - t.konum.x, e.getZ() - t.konum.z) - e.getBbWidth() / 2;
				if (d <= algi) {
					basan = e;
					break;
				}
			}
			if (basan == null) continue;
			it.remove();
			GorselEfekt.bitir(level, t.gorselId, t.konum);
			v.tuzakVurulan.add(basan.getUUID());
			KitleKontrol.kokle(basan, durum.tick(TUZAK, "kok"));
			GorselEfekt.varlik(level, STIL_RC_KOK, basan, 0.9, durum.tick(TUZAK, "kok"));
			double hasar = durum.d(TUZAK, "hasar") + durum.ap() * durum.d(TUZAK, "apOrani");
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, t.konum, patlama, 3.0)) {
				AbilityManager.ekHasar(oyuncu, e, hasar, Hasar.Tur.BUYU);
			}
			GorselEfekt.patlama(level, STIL_RC_PATLAMA, t.konum.add(0, 0.5, 0), 1.4, 10);
			level.playSound(null, t.konum.x, t.konum.y, t.konum.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.7F, 1.5F);
		}
	}

	private void megaAt(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.4, 0).add(v.megaYon.scale(1.5));
		double hiz = LolVeri.blok(durum.d(MEGA, "hiz")) / 20.0;
		double sonHiz = LolVeri.blok(durum.d(MEGA, "sonHiz")) / 20.0;
		Mermi.firlat(new Mermi(oyuncu, bas, v.megaYon, hiz, Mermi.haritaMenzili(level, bas, v.megaYon, durum.blok(MEGA, "menzil")))
				.genislik(durum.blok(MEGA, "genislik") / 2)
				.hizlan(durum.blok(MEGA, "hizlanma"), sonHiz)
				.duvardanGecer()
				.dikeyPay(durum.d(MEGA, "mcDikeyPay"))
				.filtre(Katilim::sampiyonMu)
				.gorsel(STIL_RC_MEGA, 1.6F)
				.isabet((h, m) -> megaPatla(oyuncu, durum, h, m.gidilen())));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 2.0F, 0.6F);
	}

	/** Mega Roket hasarı: uzaklıkla en azdan (%10) en çoğa ölçeklenen taban + eksik can yüzdesi (canavarlara en fazla 1200). */
	static double megaHasar(PlayerState durum, LivingEntity h, double gidilenBlok) {
		double lolMesafe = gidilenBlok * LolVeri.birimBlok();
		double olcek = Math.min(1, lolMesafe / durum.d(MEGA, "olcekMesafe"));
		double enAz = durum.d(MEGA, "enAzHasar") + durum.bonusAd() * durum.d(MEGA, "enAzBonusAdOrani");
		double enCok = durum.d(MEGA, "hasar") + durum.bonusAd() * durum.d(MEGA, "bonusAdOrani");
		double taban = enAz + (enCok - enAz) * olcek;
		double olcekCan = Hasar.lolOlcekli(h) ? 1 : Hasar.VANILLA_OLCEK;
		double eksik = Math.max(0, (h.getMaxHealth() - h.getHealth()) * olcekCan) * durum.d(MEGA, "eksikCan");
		if (!Katilim.sampiyonMu(h) || h instanceof com.kuzencraft.sampiyonlar.champion.LolBirimi) {
			eksik = Math.min(eksik, durum.d(MEGA, "canavarSiniri"));
		}
		return taban + eksik;
	}

	private void megaPatla(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double gidilen) {
		ServerLevel level = oyuncu.level();
		Vec3 p = hedef.getBoundingBox().getCenter();
		double yaricap = durum.blok(MEGA, "alanYaricap");
		List<LivingEntity> cevre = new ArrayList<>(KitleKontrol.alandakiDusmanlar(oyuncu, p, yaricap, 3.0));
		AbilityManager.ekHasar(oyuncu, hedef, megaHasar(durum, hedef, gidilen), Hasar.Tur.FIZIKSEL);
		for (LivingEntity e : cevre) {
			if (e == hedef) continue;
			AbilityManager.ekHasar(oyuncu, e, megaHasar(durum, e, gidilen) * durum.d(MEGA, "alanCarpan"), Hasar.Tur.FIZIKSEL);
		}
		GorselEfekt.patlama(level, STIL_RC_MEGA_PATLAMA, p, yaricap, 16);
		level.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.0F, 0.8F);
	}

	// --- Otomatik saldırı -----------------------------------------------------------------------------------

	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		if (!v.roket || durum.statlar == null) return true;
		double bedel = durum.d(DEGISTIR, "roketMana");
		if (durum.statlar.mana < bedel) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.roketci.roket_mana"));
			return false;
		}
		durum.statlar.mana -= bedel;
		return true;
	}

	@Override
	public double saldiriCarpani(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		// 3B model: roketatar biçiminde düz vuruş klibinin yerine roket atışı (düz vuruş tetiğinden sonra yayınlanır)
		if (v.roket) com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.yayinla(oyuncu, com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.OZEL + ANIM_ROKET, 0);
		return v.roket ? durum.d(DEGISTIR, "roketAdOrani") : 1;
	}

	@Override
	public int saldiriGorseli(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.roket ? STIL_RC_ROKET : STIL_RC_MERMI;
	}

	@Override
	public double saldiriGorselBoyutu(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.roket ? 1.0 : 0.4;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		if (v.roket) {
			// Roket çevresindeki düşmanlara aynı hasarı verir (yapılara alan hasarı yok)
			Vec3 p = hedef.getBoundingBox().getCenter();
			double r = durum.blok(DEGISTIR, "roketYaricap");
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, p, r, 2.5)) {
				if (e == hedef) continue;
				Hasar.procHasar(oyuncu, e, hasar, Hasar.Tur.FIZIKSEL);
			}
			GorselEfekt.patlama(level, STIL_RC_PATLAMA, p, Math.min(r, 2.2), 10);
			level.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.5F, 1.6F);
		} else {
			v.minigunYuk = Math.min((int) durum.d(DEGISTIR, "minigunYuk"), v.minigunYuk + 1);
			v.minigunKalan = durum.tick(DEGISTIR, "minigunSure");
			minigunAyarla(durum, v);
		}
	}

	// --- Pasif ------------------------------------------------------------------------------------------------

	@Override
	public void katilim(ServerPlayer oyuncu, PlayerState durum, LivingEntity olen, int tickOnce) {
		if (durum.statlar == null) return;
		var pasif = durum.statlar.veri.pasif;
		if (tickOnce > Math.round(pasif.d("yardimSure") * 20)) return;
		boolean sampiyon = Katilim.sampiyonMu(olen) && !(olen instanceof com.kuzencraft.sampiyonlar.champion.LolBirimi);
		boolean epik = olen instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar;
		boolean kule = (olen instanceof Yapi y && y.kuleMi()) || olen instanceof com.kuzencraft.sampiyonlar.mac.Inhibitor;
		if (!sampiyon && !epik && !kule) return;
		Veri v = durum.veri();
		int enFazla = (int) pasif.d("enFazlaYuk");
		v.heyecanYuk = sampiyon ? Math.min(enFazla, v.heyecanYuk + 1) : Math.max(1, v.heyecanYuk);
		v.heyecanSure = (int) Math.round(pasif.d("sure") * 20);
		v.heyecanKalan = v.heyecanSure;
		durum.statlar.kaliciAyarla("saldiriHizi", "rc_heyecan", pasif.d("saldiriHizi") * v.heyecanYuk);
		GorselEfekt.varlik(oyuncu.level(), STIL_RC_HEYECAN, oyuncu, 0.9, v.heyecanSure);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.8F);
		oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.roketci.heyecan", v.heyecanYuk));
	}

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		com.kuzencraft.sampiyonlar.champion.ModelBayraklari.ayarla(oyuncu, BAYRAK_ROKET, v.roket); // yalnız değişince yazar
		if (v.sokYukleme > 0 && --v.sokYukleme == 0) sokAt(oyuncu, durum, v);
		if (v.megaYukleme > 0 && --v.megaYukleme == 0) megaAt(oyuncu, durum, v);
		tuzakTick(oyuncu, durum, v);
		// Makineli katları: 2,5 sn saldırmazsan birer birer düşer
		if (v.minigunYuk > 0 && --v.minigunKalan <= 0) {
			v.minigunYuk--;
			v.minigunKalan = durum.tick(DEGISTIR, "minigunSure");
			minigunAyarla(durum, v);
		}
		if (v.heyecanKalan > 0 && durum.statlar != null) {
			v.heyecanKalan--;
			// Hareket hızı bonusu süre boyunca sıfıra iner
			double oran = v.heyecanKalan / (double) Math.max(1, v.heyecanSure);
			durum.statlar.kaliciAyarla("hareket", "rc_heyecan", durum.statlar.veri.pasif.d("hareketHizi") * oran);
			if (v.heyecanKalan == 0) {
				v.heyecanYuk = 0;
				durum.statlar.kaliciAyarla("saldiriHizi", "rc_heyecan", 0);
				durum.statlar.kaliciAyarla("hareket", "rc_heyecan", 0);
			}
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		// Statlar şampiyonla birlikte atılır; dünyadaki tuzak görselleri kendiliğinden söner
	}

	/** Ölünce süren yetenek durumu biter (dirilince kaldığı yerden sürmesin). */
	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		// Yüklenen Şok ve Mega Roket atılmaz
		v.sokYukleme = 0;
		v.megaYukleme = 0;
		// Makineli katları ve Heyecan biter (silah biçimi kalır)
		v.minigunYuk = 0;
		v.minigunKalan = 0;
		minigunAyarla(durum, v);
		v.heyecanYuk = 0;
		v.heyecanKalan = 0;
		if (durum.statlar != null) {
			durum.statlar.kaliciAyarla("saldiriHizi", "rc_heyecan", 0);
			durum.statlar.kaliciAyarla("hareket", "rc_heyecan", 0);
		}
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return (v.roket ? 10 : 0) + v.minigunYuk;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return yuk >= 10 ? com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.roketci.roket") : com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.roketci", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {v.roket ? 0 : (v.minigunYuk > 0 ? v.minigunKalan : 0), v.sokYukleme, 0, v.megaYukleme};
	}
}
