package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Zincir Bekçisi: kancasıyla düşmanı yakalayan, feneriyle dostunu kurtaran bir destek.
 * <ul>
 *   <li>Pasif – Ruh Hasadı: yakınında ölen her düşmanın ruhunu toplar; her 2 ruh +1 zırh (en çok +10).</li>
 *   <li>1 – Ölüm Hükmü: kanca fırlatır; yakaladığını sersemletip kendine çeker. Tekrar basınca hedefe atılır.</li>
 *   <li>2 – Karanlık Geçit: yere fener atar. Kendine ve fener yanındaki dostlara kalkan; fenerin yanında eğilen dost sana çekilir.</li>
 *   <li>3 – Savuruş: zincirini arkadan öne savurur; yoldaki düşmanları yavaşlatır ve arkana doğru savurur.</li>
 *   <li>4 – Ruh Kafesi: etrafında 5 duvarlı bir kafes. Bir duvardan geçen ilk düşman ağır hasar alıp neredeyse durur, duvar kırılır.</li>
 * </ul>
 */
@KayitSirasi(8)
@StilAraligi(800)
public class ZincirBekcisi extends Champion {
	// Görsel stiller (800-899; çizimleri istemcide client/efekt/stil/ZincirBekcisiEfektleri)
	// Zincir Bekçisi (yeşil hayalet ışık, zincir)
	public static final int STIL_ZB_KANCA = 801;        // orak uçlu kanca + atana uzanan zincir
	public static final int STIL_ZB_ZINCIR = 802;       // iki varlık arası gergin zincir (bağ)
	public static final int STIL_ZB_FENER = 803;        // yerde süzülen yeşil fener (yer)
	public static final int STIL_ZB_IP = 804;           // fenerden çekilen dosta ince ışık ipi (bağ)
	public static final int STIL_ZB_SAVURUS = 805;      // arkadan öne yeşil zincir savuruşu (ışın)
	public static final int STIL_ZB_DUVAR = 806;        // ruh kafesi duvarı (ışın: a→b zemin, genişlik = yükseklik)
	public static final int STIL_ZB_KIRIK = 807;        // kırılan duvarın yeşil patlaması
	public static final int STIL_ZB_RUH = 808;          // toplanan ruh (küçük yeşil alev patlaması)

	private static final int KANCA = 0, FENER = 1, SAVURUS = 2, KAFES = 3;

	private static final Identifier RUH_ZIRH = Sampiyonlar.id("ruh_zirhi");
	// Sayılar LoL verisinden (data/sampiyonlar/lol_degerleri.json)

	public ZincirBekcisi() {
		super("zincir_bekcisi", "Zincir Bekçisi");
	}

	static final class Kafes {
		Vec3 merkez;
		/** Köşe yarıçapı (blok): LoL 400 birim. */
		double yaricap;
		double hasar, yavaslatma;
		int ilkSure, sonrakiSure, kirmaBekleme;
		float kafesYonu;
		int kalan;
		final boolean[] kirik = new boolean[5];
		final int[] gorselId = new int[5];
		final Map<UUID, Boolean> icerde = new HashMap<>();
		/** Duvar kıran düşman → kırdığı oyun zamanı (LoL: ilk kırışı hasar + uzun yavaşlatma; kısa süre yeniden kıramaz). */
		final Map<UUID, Long> kiran = new HashMap<>();
	}

	static final class Veri {
		int ruh;
		LivingEntity kancali;
		int kancaSure;
		int kancaBagId;
		Vec3 fener;
		int fenerSure;
		int fenerId;
		double fenerYaricap;
		Kafes kafes;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Pranga Kancası", "Sığınak Feneri", "Ters Zincir Savuruşu", "Hayalet Hücre"};
	}

	@Override
	public String rol() {
		return "Destek · Tutucu";
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Kanca: 100-300 (+%90 YG) büyü hasarı, 1,5 sn sersemletir ve çeker; bağlıyken vuruş yapamaz, 1 sn %20 yavaşlarsın. "
						+ "Tekrar basınca ona atılırsın. (19-9 sn)",
				"Fener: sana ve yanındaki dostlara 50-130 (+ruh başına 2) kalkan. Yanında eğilen (Shift) dost sana çekilir. (21-17 sn)",
				"Zincir savuruşu: 65-245 (+%60 YG), %20-40 yavaşlatma; düşmanlar arkana savrulur. (13-10 sn)",
				"5 duvarlı ruh kafesi: duvar kıran düşman ilk kırışında 200-500 (+%100 YG) alır ve 2 sn %99 yavaşlar; sonraki duvarlar 1 sn yavaşlatır. (120-80 sn)",
		};
	}

	@Override
	public String[] pasif() {
		return new String[] {"Ruh Defteri", "Yakınında ölen her düşmanın ruhunu toplarsın. Her ruh +1 zırh ve +1 yetenek gücü (sınırsız)."};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		if (slot == KANCA && aktifSureler != null && aktifSureler[KANCA] > 0) return Nisan.YOK; // tekrar basış: atıl
		return switch (slot) {
			case KANCA -> Nisan.cizgi(lolBlok(0, "menzil"), lolBlok(0, "genislik"));
			case FENER -> Nisan.alan(lolBlok(1, "menzil"), lolBlok(1, "yaricap"));
			case SAVURUS -> Nisan.cizgi(lolBlok(2, "menzil"), lolBlok(2, "genislik"));
			case KAFES -> Nisan.cevre(lolBlok(3, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case KANCA -> 16 * 20;
			case FENER -> 20 * 20;
			case SAVURUS -> 9 * 20;
			case KAFES -> 60 * 20;
			default -> 0;
		};
	}

	/** LoL: kancalı hedef bağlıyken (Shackled, 1,5 sn) Bekçi normal vuruş yapamaz. */
	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		return !(v.kancali != null && v.kancaSure > 0);
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		return slot == KANCA && v.kancali != null && v.kancaSure > 0;
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). Q'nun ikinci basışı (zincir boyunca atılma); ilk basış kanca atar. */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == KANCA && tekrarKullanilabilir(oyuncu, durum, slot);
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case KANCA -> olumHukmu(oyuncu, durum, v);
			case FENER -> karanlikGecit(oyuncu, durum, v);
			case SAVURUS -> savurus(oyuncu, durum);
			case KAFES -> ruhKafesi(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- 1: Ölüm Hükmü -------------------------------------------------------------------------

	private static double hasar(PlayerState durum, int slot) {
		return durum.d(slot, "hasar") + durum.ap() * durum.d(slot, "apOrani");
	}

	private boolean olumHukmu(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		if (v.kancali != null && v.kancaSure > 0) {
			// İkinci basış: zincir boyunca hedefe atıl
			LivingEntity h = v.kancali;
			v.kancali = null;
			v.kancaSure = 0;
			GorselEfekt.bitir(level, v.kancaBagId, h.position());
			if (h.isAlive()) {
				Hareket.atil(oyuncu, h, durum.d(KANCA, "mcAtilmaHizi"), durum.tick(KANCA, "mcAtilmaSure"), varan -> level.playSound(null, h.getX(), h.getY(), h.getZ(),
						SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.2F, 0.7F), null);
				level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.0F, 0.6F);
			}
			return false;
		}
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0).add(oyuncu.getLookAngle().scale(0.6));
		double hasar = hasar(durum, KANCA);
		int sersem = durum.tick(KANCA, "sersem");
		int pencere = durum.tick(KANCA, "pencere"), iade = durum.tick(KANCA, "beklemeIadesi");
		double hiz = com.kuzencraft.sampiyonlar.stat.LolVeri.blok(durum.d(KANCA, "hiz")) / 20;
		Mermi.firlat(new Mermi(oyuncu, bas, oyuncu.getLookAngle(), hiz, durum.blok(KANCA, "menzil"))
				.maksIsabet(1)
				.genislik(durum.blok(KANCA, "genislik") / 2)
				.gorsel(STIL_ZB_KANCA, 0.8F)
				.isabet((h, m) -> {
					AbilityManager.ekHasar(oyuncu, h, hasar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
					KitleKontrol.sersemlet(h, sersem);
					// LoL: zincir bağlıyken (1,5 sn) Bekçi normal vuruş yapamaz ve 1 sn %20 yavaşlar
					KitleKontrol.yavaslat(oyuncu, durum.tick(KANCA, "kendiYavasSure"), durum.d(KANCA, "kendiYavas"));
					// LoL: isabette kalan bekleme 2 sn kısalır
					durum.sayaclar[KANCA] = Math.max(0, durum.sayaclar[KANCA] - iade);
					// Kendine doğru çek (tamamen değil: aradaki mesafenin yarısı kadar); sersemken de çekilir.
					// LoL iki çekiş için mesafe vermez; çekiş hızı/süresi Minecraft hareket ayarı.
					Vec3 orta = oyuncu.position().add(h.position()).scale(0.5);
					Hareket.surukle(h, orta, durum.d(KANCA, "mcCekisHizi"), durum.tick(KANCA, "mcCekisSure"), null, null);
					v.kancali = h;
					v.kancaSure = pencere;
					v.kancaBagId = GorselEfekt.bag(level, STIL_ZB_ZINCIR, oyuncu, h, 0.25, pencere);
					level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 1.5F, 0.6F);
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CHAIN_FALL, SoundSource.PLAYERS, 1.2F, 0.6F);
		return true;
	}

	// --- 2: Karanlık Geçit ---------------------------------------------------------------------

	private boolean karanlikGecit(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Vec3 m = Hedefleme.yereNisan(oyuncu, durum.blok(FENER, "menzil"));
		if (m == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yere_nisan", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, 1)));
			return false;
		}
		ServerLevel level = oyuncu.level();
		if (v.fenerSure > 0) GorselEfekt.bitir(level, v.fenerId, v.fener);
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0);
		GorselEfekt.mermi(level, STIL_ZB_KANCA, bas, m.add(0, 1, 0).subtract(bas), 1.4, m.add(0, 1, 0).distanceTo(bas), 0.4, null);
		v.fener = m;
		v.fenerSure = durum.tick(FENER, "sure");
		double r = durum.blok(FENER, "yaricap");
		v.fenerYaricap = r;
		v.fenerId = GorselEfekt.yer(level, STIL_ZB_FENER, m, r, v.fenerSure);
		float kalkan = (float) (durum.d(FENER, "kalkan") + v.ruh * durum.d(FENER, "ruhBasiKalkan"));
		int kalkanSure = durum.tick(FENER, "kalkanSure");
		Destek.kalkan(oyuncu, kalkan, kalkanSure);
		for (LivingEntity d : KitleKontrol.alandakiDostlar(oyuncu, m, r, 2.5)) {
			if (d != oyuncu) Destek.kalkan(d, kalkan, kalkanSure);
		}
		level.playSound(null, m.x, m.y, m.z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 2.0F, 0.8F);
		return true;
	}

	private void fenerTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.fenerSure <= 0) return;
		ServerLevel level = oyuncu.level();
		if (--v.fenerSure == 0) return;
		for (LivingEntity d : KitleKontrol.alandakiDostlar(oyuncu, v.fener, v.fenerYaricap, 2.5)) {
			if (d == oyuncu || !d.isShiftKeyDown()) continue;
			// Dost fenere tıkladı (eğildi): Bekçi'ye çekilir, fener tükenir
			GorselEfekt.bag(level, STIL_ZB_IP, d, oyuncu, 0.1, 15);
			Hareket.atil(d, oyuncu, durum.d(FENER, "mcCekisHizi"), durum.tick(FENER, "mcCekisSure"), null, null);
			GorselEfekt.bitir(level, v.fenerId, v.fener);
			v.fenerSure = 0;
			level.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 2.0F, 1.4F);
			return;
		}
	}

	// --- 3: Savuruş -----------------------------------------------------------------------------

	private boolean savurus(ServerPlayer oyuncu, PlayerState durum) {
		ServerLevel level = oyuncu.level();
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 duz = new Vec3(bakis.x, 0, bakis.z).normalize();
		Vec3 merkez = oyuncu.position().add(0, 0.9, 0);
		double boy = durum.blok(SAVURUS, "menzil");
		Vec3 arka = merkez.subtract(duz.scale(boy)), on = merkez.add(duz.scale(boy));
		GorselEfekt.isin(level, STIL_ZB_SAVURUS, arka, on, 3.0, 8);
		// LoL: 200 birim savurma; düşmanlar Bekçi'nin arkasına düşer
		Vec3 savrulma = oyuncu.position().subtract(duz.scale(durum.blok(SAVURUS, "savurma")));
		double hasar = hasar(durum, SAVURUS), yavas = durum.d(SAVURUS, "yavaslatma");
		int yavasSure = durum.tick(SAVURUS, "yavasSure");
		for (LivingEntity h : Hedefleme.cizgidekiDusmanlar(oyuncu, arka, duz, boy * 2, durum.blok(SAVURUS, "genislik") / 2)) {
			AbilityManager.ekHasar(oyuncu, h, hasar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
			KitleKontrol.yavaslat(h, yavasSure, yavas);
			Hareket.cek(h, savrulma, durum.d(SAVURUS, "mcSavurmaGucu"));
		}
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CHAIN_FALL, SoundSource.PLAYERS, 1.5F, 1.2F);
		return true;
	}

	// --- 4: Ruh Kafesi -------------------------------------------------------------------------

	private boolean ruhKafesi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Kafes k = new Kafes();
		k.hasar = hasar(durum, KAFES);
		k.yaricap = durum.blok(KAFES, "yaricap");
		k.yavaslatma = durum.d(KAFES, "yavaslatma");
		k.ilkSure = durum.tick(KAFES, "ilkSure");
		k.sonrakiSure = durum.tick(KAFES, "sonrakiSure");
		k.kirmaBekleme = durum.tick(KAFES, "kirmaBekleme");
		k.merkez = oyuncu.position();
		k.kalan = durum.tick(KAFES, "sure"); // LoL 26.22: duvarlar 4 sn
		float yon = (float) Math.toRadians(oyuncu.getYRot());
		for (int i = 0; i < 5; i++) {
			Vec3[] uc = duvarUclari(k.merkez, k.yaricap, i, yon);
			k.gorselId[i] = GorselEfekt.isin(level, STIL_ZB_DUVAR, uc[0], uc[1], 2.6, k.kalan);
		}
		for (LivingEntity h : KitleKontrol.alandakiDusmanlar(oyuncu, k.merkez, k.yaricap + 3, 3)) {
			k.icerde.put(h.getUUID(), yatayMesafe(h.position(), k.merkez) < k.yaricap);
		}
		k.kafesYonu = yon;
		v.kafes = k;
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 2.5F, 0.5F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 2.0F, 0.5F);
		return true;
	}

	/** Beşgenin i. kenarının iki ucu (zemin). */
	static Vec3[] duvarUclari(Vec3 m, double r, int i, float donme) {
		double a0 = donme + i * Math.PI * 2 / 5, a1 = donme + (i + 1) * Math.PI * 2 / 5;
		return new Vec3[] {
				m.add(Math.cos(a0) * r, 0, Math.sin(a0) * r),
				m.add(Math.cos(a1) * r, 0, Math.sin(a1) * r)};
	}

	private static double yatayMesafe(Vec3 a, Vec3 b) {
		double dx = a.x - b.x, dz = a.z - b.z;
		return Math.sqrt(dx * dx + dz * dz);
	}

	private void kafesTick(ServerPlayer oyuncu, Veri v) {
		Kafes k = v.kafes;
		if (k == null) return;
		if (--k.kalan <= 0) {
			v.kafes = null;
			return;
		}
		ServerLevel level = oyuncu.level();
		// Beşgenin iç yarıçapı (kenar ortası) ile dış yarıçapı arasında kesin bir sınır yerine çember kullanılır
		double sinir = k.yaricap * Math.cos(Math.PI / 5);
		long zaman = level.getGameTime();
		for (LivingEntity h : KitleKontrol.alandakiDusmanlar(oyuncu, k.merkez, k.yaricap + 3, 3)) {
			boolean icerde = yatayMesafe(h.position(), k.merkez) < sinir;
			Boolean once = k.icerde.put(h.getUUID(), icerde);
			if (once == null || once == icerde) continue;
			// Hangi kenardan geçti?
			double aci = Math.atan2(h.getZ() - k.merkez.z, h.getX() - k.merkez.x) - k.kafesYonu;
			int i = (int) Math.floor(((aci % (Math.PI * 2)) + Math.PI * 2) % (Math.PI * 2) / (Math.PI * 2 / 5));
			i = Math.max(0, Math.min(4, i));
			if (k.kirik[i]) continue;
			Long onceki = k.kiran.get(h.getUUID());
			if (onceki != null && zaman - onceki < k.kirmaBekleme) continue; // LoL: kırdıktan sonra 1 sn yeni duvar kıramaz
			k.kirik[i] = true;
			k.kiran.put(h.getUUID(), zaman);
			// LoL: ilk kırış hasar + 2 sn yavaşlatma; sonraki duvarlar hasarsız, 1 sn yavaşlatır
			if (onceki == null) AbilityManager.ekHasar(oyuncu, h, k.hasar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
			KitleKontrol.yavaslat(h, onceki == null ? k.ilkSure : k.sonrakiSure, k.yavaslatma);
			Vec3[] uc = duvarUclari(k.merkez, k.yaricap, i, k.kafesYonu);
			GorselEfekt.bitir(level, k.gorselId[i], uc[0]);
			GorselEfekt.patlama(level, STIL_ZB_KIRIK, uc[0].add(uc[1]).scale(0.5).add(0, 1, 0), 2.0, 10);
			level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 2.0F, 0.5F);
		}
	}

	// --- Pasif ve tick ------------------------------------------------------------------------------

	@Override
	public void oldu(LivingEntity hedef, DamageSource kaynak) {
		if (!(hedef.level() instanceof ServerLevel level)) return;
		for (ServerPlayer p : level.players()) {
			PlayerState s = AbilityManager.durumVarsa(p, this);
			// dusmanMi canlılık da ister; ölen hedef için sadece takım kontrolü
			if (s == null || hedef == p || p.isSpectator() || p.isAlliedTo(hedef) || p.distanceTo(hedef) > ruhMesafe()) continue; // maçta ölü = izleyici
			Veri v = s.veri();
			v.ruh++;
			GorselEfekt.patlama(level, STIL_ZB_RUH, hedef.position().add(0, hedef.getBbHeight() * 0.6, 0), 0.8, 14);
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0F, 1.6F);
			ruhBonusu(s, v.ruh);
		}
	}

	/** Ruh toplama menzili (blok); LoL'deki tıklayıp toplama yerine bu menzilde kendiliğinden toplanır. */
	private double ruhMesafe() {
		var lol = lol();
		return lol == null ? 0 : com.kuzencraft.sampiyonlar.stat.LolVeri.blok(lol.pasif.d("menzil"));
	}

	/** LoL: ruh başına +1 zırh ve +1 yetenek gücü. */
	private static void ruhBonusu(PlayerState s, int ruh) {
		if (s.statlar == null) return;
		var pasif = s.statlar.veri.pasif;
		s.statlar.kaliciAyarla("zirh", "ruh", ruh * pasif.d("ruhBasiZirh"));
		s.statlar.kaliciAyarla("ap", "ruh", ruh * pasif.d("ruhBasiAp"));
	}

	private static void zirhAyarla(ServerPlayer p, int ruh) {
		AttributeInstance inst = p.getAttribute(Attributes.ARMOR);
		if (inst == null) return;
		inst.removeModifier(RUH_ZIRH);
		if (ruh >= 2) inst.addTransientModifier(new AttributeModifier(RUH_ZIRH, ruh / 2, AttributeModifier.Operation.ADD_VALUE));
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		zirhAyarla(oyuncu, 0);
	}

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (v.kancaSure > 0 && --v.kancaSure == 0) v.kancali = null;
		fenerTick(oyuncu, durum, v);
		kafesTick(oyuncu, v);
		if (oyuncu.tickCount % 40 == 0) ruhBonusu(durum, v.ruh);
		if (v.fenerSure > 0 && oyuncu.tickCount % 4 == 0) {
			oyuncu.level().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, v.fener.x, v.fener.y + 1.1, v.fener.z, 1, 0.1, 0.1, 0.1, 0.01);
		}
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		return ((Veri) durum.veri()).ruh;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.zincir_bekcisi", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {v.kancaSure, v.fenerSure, 0, v.kafes == null ? 0 : v.kafes.kalan};
	}
}
