package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Dokunulmazlik;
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
import com.kuzencraft.sampiyonlar.champion.ZamanKaydi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.OrmanYavrusu;
import com.kuzencraft.sampiyonlar.network.GorselPayload;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Ekko (Parti 23): zamanı geri saran genç mucit; sırtında camgöbeği zaman çekirdeği, elinde dişli sopa.
 * <ul>
 *   <li>Pasif – Z-Kapsülü Rezonansı: vuruş ve yetenekler hedefe 4 sn'lik yük koyar; 3. yük patlar (ek büyü hasarı, canavara
 *       ×2,7); patlayan hedef 4 sn yeniden yüklenemez. Şampiyonda patlarsa Ekko hızlanır.</li>
 *   <li>1 – Kurmalı Kapan (Q): ileri giden zaman cihazı; ilk şampiyonda ya da menzil sonunda yavaşlatan alana açılır, sonra
 *       Ekko'ya döner (gidiş ve dönüş ayrı hasar).</li>
 *   <li>2 – Paralel Yakınsama (W): pasif: canı %30 altındaki hedefe vuruş kayıp can yüzdesi büyü hasarı. Etkin: seçilen noktada
 *       3 sn sonra yavaşlatan küre; Ekko içine girerse patlar: sersemletme + Ekko'ya kalkan.</li>
 *   <li>3 – Zaman Sıçraması (E): kısa atılma; 3 sn içindeki sonraki vuruş uzaktan, hedefin yanına ışınlanarak vurur (ek büyü).</li>
 *   <li>4 – Kronokırılma (R): 4 sn önceki yerine döner (görüntüsü yalnız Ekko'ya görünür; kayıt ortak {@link ZamanKaydi}),
 *       varınca çevresine büyü hasarı ve son 4 sn'de kaybettiği canla büyüyen iyileşme.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → zaman_bukucu}).
 */
@KayitSirasi(71)
@StilAraligi(23100)
public class ZamanBukucu extends Champion {
	// Görsel stiller (23100-23199; çizimleri istemcide client/efekt/stil/ZamanBukucuEfektleri)
	public static final int STIL_ZB_Q = 23101;         // giden zaman cihazı (mermi)
	public static final int STIL_ZB_Q_ALAN = 23102;    // Q'nun yavaşlatma alanı (yer)
	public static final int STIL_ZB_Q_DONUS = 23103;   // dönen cihaz (mermi)
	public static final int STIL_ZB_REZONANS = 23104;  // pasifin 3. yük patlaması (patlama)
	public static final int STIL_ZB_W_HEDEF = 23105;   // W: kürenin oluşacağı yer, oluşmadan önce (yer)
	public static final int STIL_ZB_W_ALAN = 23106;    // W: kronoküre (yer)
	public static final int STIL_ZB_W_PATLAMA = 23107; // W patlaması: sersemletme (patlama)
	public static final int STIL_ZB_E_IZ = 23108;      // E atılma / ışınlanma izi (ışın)
	public static final int STIL_ZB_E_GUCLU = 23109;   // E: güçlü vuruş hazır (varlık)
	public static final int STIL_ZB_E_DARBE = 23110;   // E vuruşu (patlama)
	public static final int STIL_ZB_GOLGE = 23111;     // 4 sn geriden gelen görüntü (varlık; yalnız Ekko'ya gider)
	public static final int STIL_ZB_R_IZ = 23112;      // R: geri sarma yolu (ışın)
	public static final int STIL_ZB_R_PATLAMA = 23113; // R varış patlaması (patlama)

	private static final int KAPAN = 0, YAKINSAMA = 1, SICRAMA = 2, KRONO = 3;
	/** Zaman kaydının tuttuğu süre: geri sarma (4 sn) + pay. */
	private static final int KAYIT_TICK = 20 * 5;
	/** Sonradan görüntü efektinin tazelenme aralığı (tick). */
	private static final int GOLGE_YENILE = 20 * 30;

	public ZamanBukucu() {
		super("zaman_bukucu", "Ekko");
	}

	static final class Veri {
		final ZamanKaydi kayit = new ZamanKaydi(KAYIT_TICK);
		/** Rezonans: hedef kimliği → {yük, bitiş}; kilit: hedef kimliği → kilit bitişi. */
		final Map<Integer, long[]> rezonans = new HashMap<>();
		final Map<Integer, Long> kilit = new HashMap<>();
		// W kronoküre
		Vec3 wMerkez;
		long wBas;
		boolean wPatladi;
		// E güçlü vuruş
		boolean eGuclu;
		long eBitis;
		int eGorsel = -1;
		// R
		boolean rDonuyor;
		int golgeId = -1;
		long golgeZaman;
		final int[] hud = new int[4];
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Kurmalı Kapan", "Paralel Yakınsama", "Zaman Sıçraması", "Kronokırılma"};
	}

	@Override
	public String rol() {
		return "Suikastçı · Büyücü";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Z-Kapsülü Rezonansı",
				"Vuruşların ve yeteneklerin hedefe 4 sn'lik yük koyar. 3. yük patlar: 30-140 (+%80 YG) büyü (canavara ×2,7); aynı hedef "
						+ "4 sn yeniden yüklenemez. Şampiyonda patlarsa 2-3 sn %50-80 hareket hızı kazanırsın."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Bakış yönüne zaman cihazı atarsın (19 blok): yoldakilere 80-140 (+%30 YG) büyü. İlk şampiyonda ya da menzil sonunda "
						+ "1,75 sn'lik alana açılır (içindekiler %40-60 yavaşlar), sonra sana döner: 40-140 (+%70 YG) büyü. (9-7 sn)",
				"Pasif: canı %30 altındaki hedefe vuruşun kayıp canının %3'ü (+100 YG başına %3) büyü (minyon/canavara 15-150). "
						+ "Etkin: nişanladığın noktada (28 blok) 3 sn sonra 1,5 sn'lik küre oluşur (%40 yavaşlatma); içine girersen patlar: "
						+ "2,25 sn sersemletme ve 2 sn 100-180 (+%150 YG) kalkan. (22-14 sn)",
				"Baktığın yöne 6 blok atılırsın; 3 sn içindeki sonraki vuruşun 5 blok daha uzağa yeter, hedefin yanına ışınlanıp "
						+ "50-150 (+%40 YG) ek büyü vurur. (9-7 sn)",
				"4 sn önceki yerine dönersin (0,5 sn hedef alınamazsın; o yeri yalnız sen görürsün). Varınca çevrene (6,7 blok) "
						+ "200-500 (+%175 YG) büyü ve 100-200 (+%60 YG) iyileşme; son 4 sn'de kaybettiğin canın her %1'i iyileşmeyi %3 "
						+ "artırır (en çok %300). (110-50 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case KAPAN -> Nisan.cizgi(lolBlok(KAPAN, "menzil"), lolBlok(KAPAN, "genislik"));
			case YAKINSAMA -> Nisan.alan(lolBlok(YAKINSAMA, "menzil"), lolBlok(YAKINSAMA, "yaricap"));
			case SICRAMA -> Nisan.yon(lolBlok(SICRAMA, "atilma"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case KAPAN -> 9 * 20;
			case YAKINSAMA -> 22 * 20;
			case SICRAMA -> 9 * 20;
			case KRONO -> 110 * 20;
			default -> 0;
		};
	}

	/** LoL: Zaman Sıçraması ve Kronokırılma köklüyken kullanılamaz (CDragon cantCastWhileRooted). */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == SICRAMA || slot == KRONO;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case KAPAN -> kapan(oyuncu, durum, v);
			case YAKINSAMA -> yakinsama(oyuncu, durum, v);
			case SICRAMA -> sicrama(oyuncu, durum, v);
			case KRONO -> krono(oyuncu, durum, v);
			default -> false;
		};
	}

	private static int seviye(PlayerState durum) {
		return durum.statlar == null ? 18 : durum.statlar.seviye;
	}

	private static Vec3 orta(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() * 0.5, 0);
	}

	// --- Pasif: Z-Kapsülü Rezonansı ------------------------------------------------------------------------------------------

	/** Pasifin 3. yük hasarı (seviyeye göre, YG dahil; canavar çarpanı hariç). */
	public double rezonansHasari(PlayerState durum) {
		var p = LolVeri.get(id()).pasif;
		return LolVeri.kirilmali(p.d("hasar1"), p.dizi("hasarArtislari"), seviye(durum)) + p.d("apOrani") * durum.ap();
	}

	/** Hedefe bir Rezonans yükü koyar; 3. yükte patlar. @return patladı mı */
	private boolean rezonans(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity e) {
		if (e instanceof Yapi || !e.isAlive()) return false;
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		var p = LolVeri.get(id()).pasif;
		Long kilit = v.kilit.get(e.getId());
		if (kilit != null && simdi < kilit) return false;
		long[] y = v.rezonans.get(e.getId());
		if (y == null || simdi > y[1]) y = new long[] {0, 0};
		y[0]++;
		y[1] = simdi + Math.round(p.d("yukSure") * 20);
		if (y[0] < (long) p.d("yukSayisi")) {
			v.rezonans.put(e.getId(), y);
			return false;
		}
		v.rezonans.remove(e.getId());
		v.kilit.put(e.getId(), simdi + Math.round(p.d("kilit") * 20));
		double h = rezonansHasari(durum);
		if (OrmanYavrusu.canavarMi(e)) h *= p.d("canavarCarpani");
		Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU);
		sonRezonans = h;
		GorselEfekt.patlama(level, STIL_ZB_REZONANS, orta(e), 1.4, 10);
		level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2F, 1.4F);
		if (Katilim.sampiyonMu(e) && durum.statlar != null) {
			int sv = seviye(durum);
			double hiz = LolVeri.zamanTablosu(p.dizi("hiz"), sv);
			int sure = (int) Math.round(LolVeri.zamanTablosu(p.dizi("hizSure"), sv) * 20);
			durum.statlar.geciciEkle("hareket", "zb_pasif", hiz, sure, simdi);
		}
		return true;
	}

	/** Testler için: son Rezonans patlamasının ham hasarı. */
	public static double sonRezonans;

	/** Testler için: hedefteki Rezonans yükü. */
	public static int rezonansYuku(PlayerState durum, LivingEntity e) {
		Veri v = durum.veri();
		long[] y = v.rezonans.get(e.getId());
		return y == null || e.level().getGameTime() > y[1] ? 0 : (int) y[0];
	}

	// --- 1: Kurmalı Kapan ---------------------------------------------------------------------------------------------------

	private boolean kapan(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 yon = Hedefleme.duzBakis(oyuncu);
		Vec3 bas = Hedefleme.namlu(oyuncu, 0.6, 0.3, 0.2);
		double gidis = durum.d(KAPAN, "hasar") + durum.d(KAPAN, "apOrani") * durum.ap();
		sonQ = new double[] {gidis, durum.d(KAPAN, "donusHasar") + durum.d(KAPAN, "donusApOrani") * durum.ap(), 0, 0};
		Mermi.firlat(new Mermi(oyuncu, bas, yon, durum.blok(KAPAN, "hiz") / 20, durum.blok(KAPAN, "menzil"))
				.genislik(durum.blok(KAPAN, "genislik") / 2 + 0.3)
				.maksIsabet(Integer.MAX_VALUE)
				.gorsel(STIL_ZB_Q, 0.6F)
				.isabet((e, m) -> {
					if (e instanceof Yapi) return;
					Hasar.yetenek(oyuncu, e, gidis, Hasar.Tur.BUYU);
					rezonans(oyuncu, durum, v, e);
					sonQ[2]++;
					if (Katilim.sampiyonMu(e)) m.dur(); // ilk şampiyonda alana açılır
				})
				.bitince(son -> kapanAlani(oyuncu, durum, v, son)));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1.0F, 1.5F);
		return true;
	}

	/** Cihaz durdu: yavaşlatma alanı, süresi bitince Ekko'ya döner. */
	private void kapanAlani(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 merkez) {
		ServerLevel level = oyuncu.level();
		Vec3 yer = Hedefleme.zemineOturt(level, merkez, 2.0);
		int sure = durum.tick(KAPAN, "alanSure");
		double r = durum.blok(KAPAN, "alanYaricap");
		double yavas = durum.d(KAPAN, "yavas");
		GorselEfekt.yer(level, STIL_ZB_Q_ALAN, yer, r, sure);
		level.playSound(null, yer.x, yer.y, yer.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.8F);
		for (int i = 0; i < sure; i += 2) {
			Zamanlayici.sonra(oyuncu, i, () -> {
				for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, yer, r, 2.5)) {
					if (!(e instanceof Yapi)) KitleKontrol.yavaslat(e, 4, yavas);
				}
			});
		}
		Zamanlayici.sonra(oyuncu, sure, () -> kapanDonus(oyuncu, durum, v, merkez));
	}

	private void kapanDonus(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 bas) {
		if (!oyuncu.isAlive()) return;
		ServerLevel level = oyuncu.level();
		double donus = durum.d(KAPAN, "donusHasar") + durum.d(KAPAN, "donusApOrani") * durum.ap();
		Vec3 yon = oyuncu.getEyePosition().subtract(bas);
		if (yon.lengthSqr() < 1.0E-4) yon = new Vec3(0, 0, 1);
		Mermi.firlat(new Mermi(oyuncu, bas, yon, durum.blok(KAPAN, "donusHiz") / 20, 0.01)
				.geriDonen()
				.genislik(durum.blok(KAPAN, "donusGenislik") / 2)
				.maksIsabet(Integer.MAX_VALUE)
				.gorsel(STIL_ZB_Q_DONUS, 0.6F)
				.isabet((e, m) -> {
					if (e instanceof Yapi) return;
					Hasar.yetenek(oyuncu, e, donus, Hasar.Tur.BUYU);
					rezonans(oyuncu, durum, v, e);
					if (sonQ != null) sonQ[3]++;
				}));
	}

	/** Testler için: son Kurmalı Kapan {gidiş hasarı, dönüş hasarı, gidişte vurulan, dönüşte vurulan}. */
	public static double[] sonQ;

	// --- 2: Paralel Yakınsama -----------------------------------------------------------------------------------------------

	private boolean yakinsama(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Vec3 hedef = Hedefleme.yereNisan(oyuncu, durum.blok(YAKINSAMA, "menzil"));
		if (hedef == null) return false;
		ServerLevel level = oyuncu.level();
		v.wMerkez = hedef;
		v.wBas = level.getGameTime();
		v.wPatladi = false;
		int gecikme = durum.tick(YAKINSAMA, "gecikme");
		double r = durum.blok(YAKINSAMA, "yaricap");
		GorselEfekt.yer(level, STIL_ZB_W_HEDEF, hedef, r, gecikme);
		Zamanlayici.sonra(oyuncu, gecikme, () -> {
			if (v.wMerkez != null && !v.wPatladi) {
				GorselEfekt.yer(oyuncu.level(), STIL_ZB_W_ALAN, hedef, r, durum.tick(YAKINSAMA, "alanSure"));
				oyuncu.level().playSound(null, hedef.x, hedef.y, hedef.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 1.6F);
			}
		});
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.8F, 1.3F);
		return true;
	}

	/** Küre sürerken: içindekileri yavaşlat; Ekko içindeyse patlat. */
	private void kureTick(ServerPlayer oyuncu, PlayerState durum, Veri v, long simdi) {
		if (v.wMerkez == null) return;
		long gecen = simdi - v.wBas;
		int gecikme = durum.tick(YAKINSAMA, "gecikme");
		int sure = durum.tick(YAKINSAMA, "alanSure");
		if (gecen < gecikme) return;
		if (gecen > gecikme + sure || v.wPatladi) {
			v.wMerkez = null;
			return;
		}
		double r = durum.blok(YAKINSAMA, "yaricap");
		Vec3 m = v.wMerkez;
		if (Math.hypot(oyuncu.getX() - m.x, oyuncu.getZ() - m.z) <= r && Math.abs(oyuncu.getY() - m.y) < 3) {
			kurePatlat(oyuncu, durum, v);
			return;
		}
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, m, r, 2.5)) {
			if (!(e instanceof Yapi)) KitleKontrol.yavaslat(e, 3, durum.d(YAKINSAMA, "yavas"));
		}
	}

	private void kurePatlat(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 m = v.wMerkez;
		v.wPatladi = true;
		v.wMerkez = null;
		double r = durum.blok(YAKINSAMA, "yaricap");
		int vurulan = 0;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, m, r, 2.5)) {
			if (e instanceof Yapi) continue;
			KitleKontrol.sersemlet(e, durum.tick(YAKINSAMA, "sersem"));
			vurulan++;
		}
		double kalkan = durum.d(YAKINSAMA, "kalkan") + durum.d(YAKINSAMA, "kalkanApOrani") * durum.ap();
		Destek.kalkan(oyuncu, (float) kalkan, durum.tick(YAKINSAMA, "kalkanSure"), "zb_w");
		sonW = new double[] {kalkan, vurulan};
		GorselEfekt.patlama(level, STIL_ZB_W_PATLAMA, m.add(0, 0.6, 0), r, 14);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.4F, 0.7F);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.2F, 0.6F);
	}

	/** Testler için: son patlama {kalkan (LoL), sersemletilen}. */
	public static double[] sonW;

	/** Paralel Yakınsama pasifi: canı eşiğin altındaki hedefe kayıp can yüzdesi büyü hasarı (0 = uygulanmaz). */
	public double yakinsamaPasifi(PlayerState durum, LivingEntity e) {
		if (durum.statlar != null && durum.statlar.derece[YAKINSAMA] <= 0) return 0;
		if (e instanceof Yapi || e.getMaxHealth() <= 0 || e.getHealth() / e.getMaxHealth() >= durum.d(YAKINSAMA, "canEsigi")) return 0;
		double kayip = Hasar.lolCan(e) - Hasar.lolCan(e, e.getHealth());
		double h = kayip * (durum.d(YAKINSAMA, "kayipCanOrani") + durum.d(YAKINSAMA, "kayipCanApOrani") * durum.ap());
		if (!Katilim.sampiyonMu(e) && (e instanceof Minyon || OrmanYavrusu.canavarMi(e)))
			h = Math.max(durum.d(YAKINSAMA, "birimEnAz"), Math.min(durum.d(YAKINSAMA, "birimEnCok"), h));
		return h;
	}

	// --- 3: Zaman Sıçraması -------------------------------------------------------------------------------------------------

	private boolean sicrama(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 yon = Hedefleme.duzBakis(oyuncu);
		Vec3 bas = oyuncu.position();
		double mesafe = durum.blok(SICRAMA, "atilma");
		double hiz = durum.blok(SICRAMA, "atilmaHiz") / 20;
		Vec3 nokta = bas.add(yon.scale(mesafe));
		Hareket.atil(oyuncu, nokta, hiz, (int) Math.ceil(mesafe / hiz) + 4, k -> {}, konum -> {});
		GorselEfekt.isin(level, STIL_ZB_E_IZ, bas.add(0, 1.0, 0), nokta.add(0, 1.0, 0), 0.6, 8);
		v.eGuclu = true;
		v.eBitis = level.getGameTime() + durum.tick(SICRAMA, "sure");
		if (v.eGorsel >= 0) GorselEfekt.bitir(level, v.eGorsel, oyuncu.position());
		v.eGorsel = GorselEfekt.varlik(level, STIL_ZB_E_GUCLU, oyuncu, 1, durum.tick(SICRAMA, "sure"));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7F, 1.6F);
		return true;
	}

	private void eBitir(ServerPlayer oyuncu, Veri v) {
		v.eGuclu = false;
		if (v.eGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.eGorsel, oyuncu.position());
		v.eGorsel = -1;
	}

	@Override
	public double ekSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		return azamiEkSaldiriMenzili(oyuncu, durum);
	}

	@Override
	public double azamiEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.eGuclu ? durum.blok(SICRAMA, "ekMenzil") : 0;
	}

	@Override
	public double surekliEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return azamiEkSaldiriMenzili(oyuncu, durum);
	}

	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		return !v.rDonuyor;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		if (v.eGuclu) {
			eBitir(oyuncu, v);
			// Hedefin yanına ışınlan (uzaktaysa), ek büyü hasarı
			Vec3 bas = oyuncu.position();
			double yanina = durum.blok(SICRAMA, "yanina");
			if (bas.distanceTo(hedef.position()) > yanina + 0.6) {
				Vec3 fark = bas.subtract(hedef.position());
				Vec3 yon = new Vec3(fark.x, 0, fark.z);
				yon = yon.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : yon.normalize();
				Hareket.isinlanNoktaya(oyuncu, hedef.position().add(yon.scale(yanina + hedef.getBbWidth() * 0.5)));
				GorselEfekt.isin(level, STIL_ZB_E_IZ, bas.add(0, 1.0, 0), oyuncu.position().add(0, 1.0, 0), 0.5, 6);
			}
			double h = durum.d(SICRAMA, "hasar") + durum.d(SICRAMA, "apOrani") * durum.ap();
			if (!(hedef instanceof Yapi)) Hasar.yetenek(oyuncu, hedef, h, Hasar.Tur.BUYU);
			sonE = h;
			GorselEfekt.patlama(level, STIL_ZB_E_DARBE, orta(hedef), 1.4, 8);
			level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 1.2F, 0.8F);
		}
		double wp = yakinsamaPasifi(durum, hedef);
		if (wp > 0) Hasar.yetenek(oyuncu, hedef, wp, Hasar.Tur.BUYU);
		rezonans(oyuncu, durum, v, hedef);
	}

	/** Testler için: son güçlü vuruşun ek hasarı. */
	public static double sonE;

	/** Testler için: güçlü vuruş hazır mı. */
	public static boolean sicramaHazir(PlayerState durum) {
		Veri v = durum.veri();
		return v.eGuclu;
	}

	// --- 4: Kronokırılma ----------------------------------------------------------------------------------------------------

	private boolean krono(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.rDonuyor) return false;
		int geri = durum.tick(KRONO, "geriSure");
		ZamanKaydi.Kayit k = v.kayit.once(oyuncu, geri);
		if (k == null) return false;
		ServerLevel level = oyuncu.level();
		int donus = Math.max(1, durum.tick(KRONO, "donusSure"));
		v.rDonuyor = true;
		Dokunulmazlik.ver(oyuncu, donus + 1);
		// Can kaybı dönüş başında ölçülür (son 4 sn)
		double kayip = v.kayit.kayip(oyuncu, geri);
		Vec3 hedef = k.konum();
		GorselEfekt.isin(level, STIL_ZB_R_IZ, oyuncu.position().add(0, 1.0, 0), hedef.add(0, 1.0, 0), 0.8, donus + 6);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.2F, 1.8F);
		Zamanlayici.sonra(oyuncu, donus, () -> kronoVaris(oyuncu, durum, v, hedef, kayip));
		return true;
	}

	private void kronoVaris(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 hedef, double kayip) {
		v.rDonuyor = false;
		Dokunulmazlik.kaldir(oyuncu);
		if (!oyuncu.isAlive()) return;
		ServerLevel level = oyuncu.level();
		Hareket.isinlanNoktaya(oyuncu, hedef);
		double h = durum.d(KRONO, "hasar") + durum.d(KRONO, "apOrani") * durum.ap();
		double r = durum.blok(KRONO, "yaricap");
		int vurulan = 0;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 3)) {
			if (e instanceof Yapi) continue;
			Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU);
			vurulan++;
		}
		double iyilesme = kronoIyilesmesi(durum, Hasar.lolCan(oyuncu), kayip);
		Destek.iyilestir(oyuncu, (float) iyilesme);
		sonR = new double[] {h, vurulan, iyilesme, kayip};
		GorselEfekt.patlama(level, STIL_ZB_R_PATLAMA, oyuncu.position().add(0, 1.0, 0), r, 16);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2F, 1.5F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5F, 0.6F);
	}

	/** Kronokırılma iyileşmesi (LoL): taban × (1 + kayıp yüzdesi × artış), artış en çok {@code azamiArtis}. */
	public double kronoIyilesmesi(PlayerState durum, double azamiCanLol, double kayipLol) {
		double taban = durum.d(KRONO, "iyilesme") + durum.d(KRONO, "iyilesmeApOrani") * durum.ap();
		double yuzde = azamiCanLol <= 0 ? 0 : 100 * kayipLol / azamiCanLol;
		double artis = Math.min(durum.d(KRONO, "azamiArtis"), yuzde * durum.d(KRONO, "kayipYuzdeBasinaArtis"));
		return taban * (1 + artis);
	}

	/** Testler için: son Kronokırılma {hasar, vurulan, iyileşme (LoL), son 4 sn kayıp (LoL)}. */
	public static double[] sonR;

	/** Testler için: geri sarmanın döneceği yer (yoksa null). */
	public static Vec3 donusNoktasi(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		ZamanKaydi.Kayit k = v.kayit.once(oyuncu, durum.tick(KRONO, "geriSure"));
		return k == null ? null : k.konum();
	}

	/** Testler için: zaman kaydını sil (seçimden önceki konumlar karışmasın). */
	public static void kaydiSifirla(PlayerState durum) {
		Veri v = durum.veri();
		v.kayit.sifirla();
	}

	/** Sonradan görüntü: yalnız Ekko'nun istemcisine giden, onu izleyen süresiz efekt (istemci 4 sn önceki yerinde çizer). */
	private void golgeGonder(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (!ServerPlayNetworking.canSend(oyuncu, GorselPayload.TYPE)) return;
		v.golgeId = GorselEfekt.yeniId();
		v.golgeZaman = oyuncu.level().getGameTime();
		ServerPlayNetworking.send(oyuncu, new GorselPayload(GorselEfekt.TUR_VARLIK, STIL_ZB_GOLGE, v.golgeId, oyuncu.getId(),
				List.of(1F, (float) (GOLGE_YENILE + 40))));
	}

	private void golgeBitir(ServerPlayer oyuncu, Veri v) {
		if (v.golgeId < 0) return;
		if (ServerPlayNetworking.canSend(oyuncu, GorselPayload.TYPE)) {
			Vec3 p = oyuncu.position();
			ServerPlayNetworking.send(oyuncu, new GorselPayload(GorselEfekt.TUR_BITIR, 0, v.golgeId, -1, List.of((float) p.x, (float) p.y, (float) p.z)));
		}
		v.golgeId = -1;
	}

	// --- Tick / HUD ----------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		if (!v.rDonuyor) v.kayit.kaydet(oyuncu);
		kureTick(oyuncu, durum, v, simdi);
		if (v.eGuclu && simdi > v.eBitis) eBitir(oyuncu, v);
		if (simdi % 40 == 0) {
			v.rezonans.values().removeIf(y -> simdi > y[1]);
			v.kilit.values().removeIf(k -> simdi > k);
		}
		boolean rVar = durum.statlar == null || durum.statlar.derece[KRONO] > 0;
		// Süreli gönderilir ve tazelenir: maç başı temizliği (TUR_TEMIZLE) istemcideki görüntüyü silse de geri gelir
		if (rVar && (v.golgeId < 0 || simdi - v.golgeZaman >= GOLGE_YENILE)) {
			golgeBitir(oyuncu, v);
			golgeGonder(oyuncu, durum, v);
		}
		v.hud[KAPAN] = 0;
		v.hud[YAKINSAMA] = v.wMerkez == null ? 0
				: (int) Math.max(1, durum.tick(YAKINSAMA, "gecikme") + durum.tick(YAKINSAMA, "alanSure") - (simdi - v.wBas));
		v.hud[SICRAMA] = v.eGuclu ? (int) Math.max(1, v.eBitis - simdi) : 0;
		v.hud[KRONO] = v.rDonuyor ? 1 : 0;
	}

	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		eBitir(oyuncu, v);
		v.wMerkez = null;
		v.rDonuyor = false;
		v.kayit.sifirla();
		v.rezonans.clear();
		v.kilit.clear();
		golgeBitir(oyuncu, v);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		eBitir(oyuncu, v);
		v.wMerkez = null;
		if (v.rDonuyor) Dokunulmazlik.kaldir(oyuncu);
		v.rDonuyor = false;
		v.kayit.sifirla();
		golgeBitir(oyuncu, v);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return v.hud.clone();
	}
}
