package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Alan;
import com.kuzencraft.sampiyonlar.champion.BuyuKalkani;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.mac.EpikCanavar;
import com.kuzencraft.sampiyonlar.mac.OrmanCanavari;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Kara Melek (Morgana esinli): kırık kanatlı, düşmanlarını gölge zincirlerle bağlayan, dostlarını kara bir kalkanla koruyan
 * düşmüş melek.
 * <ul>
 *   <li>Pasif – Ruh Emme: şampiyonlara ve büyük canavarlara verdiği yetenek hasarının %18'i kadar iyileşir; her seferinde
 *       Işkence Gölgesi'nin kalan beklemesi %5 azalır.</li>
 *   <li>1 – Karanlık Bağ: düz bir gölge küresi; ilk düşman büyü hasarı alır ve 2-3 sn köklenir.</li>
 *   <li>2 – Işkence Gölgesi: yere 5 sn gölge havuzu; içindekiler yarım saniyede bir eksik canlarıyla artan hasar alır.</li>
 *   <li>3 – Kara Kalkan: dosta/kendine 5 sn büyü kalkanı ({@link BuyuKalkani}): büyü hasarını emer, kırılana kadar kitle
 *       kontrole bağışıklık.</li>
 *   <li>4 – Ruh Prangaları: çevredeki düşman şampiyonları zincirler (hasar, %20 yavaşlatma), kendisi hızlanır; 3 sn sonra
 *       zinciri kopmamış olanlar yeniden hasar alır ve sersemler.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → kara_melek}).
 */
@KayitSirasi(23)
@StilAraligi(2300)
public class KaraMelek extends Champion {
	// Görsel stiller (2300-2399; çizimleri istemcide client/efekt/stil/KaraMelekEfektleri)
	// Kara Melek (Morgana esinli; gece moru, ruh yeşili)
	public static final int STIL_KR_BAG = 2301;         // Karanlık Bağ: zincirli mor küre (mermi)
	public static final int STIL_KR_KOK = 2302;         // köklenen: ayakta dönen mor zincir halkaları (varlık)
	public static final int STIL_KR_HAVUZ = 2303;       // Işkence Gölgesi: yerde kaynayan mor-siyah havuz (yer)
	public static final int STIL_KR_KALKAN = 2304;      // Kara Kalkan: mor-siyah baloncuk (varlık)
	public static final int STIL_KR_ZINCIR = 2305;      // Ruh Prangası: Kara Melek'ten hedefe yeşil parıltılı mor zincir (bağ)
	public static final int STIL_KR_PATLAMA = 2306;     // mor ruh patlaması (patlama)
	public static final int STIL_KR_KANAT = 2307;       // Ruh Prangaları sürerken: sırtta yeşil ruh parıltısı (varlık; açılan kanatlar 3B modelde)

	private static final int BAG = 0, GOLGE = 1, KALKAN = 2, PRANGA = 3;

	/**
	 * 3B model görünüş bayrağı ({@link com.kuzencraft.sampiyonlar.champion.ModelBayraklari}): R (zincirler) sürerken kırık
	 * kanatlar açılır ve ruh tüyleri görünür (istemcide {@code KaraMelekModeli}).
	 */
	public static final int BAYRAK_KANAT = 0;

	public KaraMelek() {
		super("kara_melek", "Morgana");
	}

	static final class Zincir {
		final LivingEntity hedef;
		final int gorsel;

		Zincir(LivingEntity hedef, int gorsel) {
			this.hedef = hedef;
			this.gorsel = gorsel;
		}
	}

	static final class Veri {
		final List<Zincir> zincirler = new ArrayList<>();
		int rKalan, kanatGorsel;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Karanlık Bağ", "Işkence Gölgesi", "Kara Kalkan", "Ruh Prangaları"};
	}

	@Override
	public String rol() {
		return "Destek · Büyücü";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Ruh Emme",
				"Şampiyonlara ve büyük canavarlara verdiğin yetenek hasarının %18'i kadar iyileşirsin; her seferinde Işkence "
						+ "Gölgesi'nin kalan beklemesi toplamın %5'i kadar azalır."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Düz bir gölge küresi atarsın: ilk düşman 80-300 (+%90 YG) büyü alır ve 2-3 sn köklenir. (10 sn)",
				"Yere 5 sn gölge havuzu: içindeki düşmanlar 0,5 sn'de bir 9-35 (+%10 YG) büyü alır, eksik canlarına göre iki katına "
						+ "kadar. Canavarlara %170. (12 sn)",
				"Dosta/kendine 5 sn büyü kalkanı: 100-320 (+%70 YG) büyü hasarını emer ve kırılana kadar kitle kontrolden korur. "
						+ "(26-16 sn)",
				"Çevrendeki (575) düşman şampiyonları zincirlersin: 200-350 (+%80 YG) büyü, %20 yavaşlatma; sen %20-60 hızlanırsın. "
						+ "3 sn sonra 625 birimden uzaklaşamayanlar aynı hasarı alır ve 1,5-2 sn sersemler. (120-100 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case BAG -> Nisan.cizgi(lolBlok(BAG, "menzil"), lolBlok(BAG, "genislik"));
			case GOLGE -> Nisan.alan(lolBlok(GOLGE, "menzil"), lolBlok(GOLGE, "yaricap"));
			case KALKAN -> Nisan.dost(lolBlok(KALKAN, "menzil"));
			case PRANGA -> Nisan.cevre(lolBlok(PRANGA, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case BAG -> 10 * 20;
			case GOLGE -> 12 * 20;
			case KALKAN -> 26 * 20;
			case PRANGA -> 120 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case BAG -> bag(oyuncu, durum);
			case GOLGE -> golge(oyuncu, durum);
			case KALKAN -> kalkan(oyuncu, durum);
			case PRANGA -> pranga(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Pasif: Ruh Emme ---------------------------------------------------------------------------------------------

	private static boolean emilir(LivingEntity e) {
		return Katilim.sampiyonMu(e) && !(e instanceof Yapi) || e instanceof OrmanCanavari || e instanceof EpikCanavar;
	}

	/** Yetenek hasarı + Ruh Emme. */
	private static void vur(ServerPlayer oyuncu, PlayerState durum, LivingEntity e, double hasar) {
		float kayip = Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
		if (kayip <= 0 || durum.statlar == null || !emilir(e)) return;
		double lol = Hasar.lolOlcekli(e) ? kayip : kayip * Hasar.VANILLA_OLCEK;
		var p = durum.statlar.veri.pasif;
		com.kuzencraft.sampiyonlar.champion.Destek.kendiniIyilestir(oyuncu, (float) (lol * p.d("iyilesme"))); // ARAM denge çarpanı
		if (durum.sayaclar[GOLGE] > 0) {
			durum.sayaclar[GOLGE] = Math.max(0, durum.sayaclar[GOLGE] - (int) Math.round(durum.maksSayaclar[GOLGE] * p.d("wBeklemeAzaltma")));
		}
	}

	// --- 1: Karanlık Bağ ---------------------------------------------------------------------------------------------

	private boolean bag(ServerPlayer oyuncu, PlayerState durum) {
		ServerLevel level = oyuncu.level();
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0).add(bakis.scale(0.6));
		double hasar = durum.d(BAG, "hasar") + durum.ap() * durum.d(BAG, "apOrani");
		int kok = durum.tick(BAG, "kokSure");
		Mermi.firlat(new Mermi(oyuncu, bas, bakis, durum.blok(BAG, "hiz") / 20, durum.blok(BAG, "menzil"))
				.genislik(durum.blok(BAG, "genislik"))
				.gorsel(STIL_KR_BAG, 0.7F)
				.isabet((e, m) -> {
					vur(oyuncu, durum, e, hasar);
					if (!e.isAlive()) return;
					KitleKontrol.kokle(e, kok);
					if (KitleKontrol.kokluMu(e)) GorselEfekt.varlik(level, STIL_KR_KOK, e, 1, kok);
					level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.2F, 0.6F);
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.5F, 0.8F);
		return true;
	}

	// --- 2: Işkence Gölgesi ------------------------------------------------------------------------------------------------

	private boolean golge(ServerPlayer oyuncu, PlayerState durum) {
		Vec3 yer = Hedefleme.yereNisan(oyuncu, durum.blok(GOLGE, "menzil"));
		if (yer == null) return false;
		ServerLevel level = oyuncu.level();
		double r = durum.blok(GOLGE, "yaricap");
		int sure = durum.tick(GOLGE, "sure");
		int gecikme = durum.tick(GOLGE, "gecikme");
		double tik = durum.d(GOLGE, "tikHasari") + durum.ap() * durum.d(GOLGE, "tikApOrani");
		Alan.koy(new Alan(oyuncu, yer, r, sure)
				.gecikme(gecikme)
				.aralik(durum.tick(GOLGE, "aralik"))
				.dusmanlara(e -> {
					if (e instanceof Yapi) return;
					double eksik = 1 - e.getHealth() / Math.max(1, e.getMaxHealth());
					double h = tik * (1 + durum.d(GOLGE, "eksikCanCarpani") * eksik);
					if (e instanceof OrmanCanavari || e instanceof EpikCanavar) h *= durum.d(GOLGE, "canavarCarpani");
					vur(oyuncu, durum, e, h);
				}));
		GorselEfekt.yer(level, STIL_KR_HAVUZ, yer, r, gecikme + sure);
		level.playSound(null, yer.x, yer.y, yer.z, SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.PLAYERS, 1.5F, 0.6F);
		return true;
	}

	// --- 3: Kara Kalkan ---------------------------------------------------------------------------------------------------

	private boolean kalkan(ServerPlayer oyuncu, PlayerState durum) {
		LivingEntity hedef = Hedefleme.nisanAlinanDost(oyuncu, durum.blok(KALKAN, "menzil") + 1);
		if (hedef == null) hedef = oyuncu;
		int sure = durum.tick(KALKAN, "sure");
		BuyuKalkani.ver(hedef, durum.d(KALKAN, "kalkan") + durum.ap() * durum.d(KALKAN, "kalkanApOrani"), sure);
		GorselEfekt.varlik(oyuncu.level(), STIL_KR_KALKAN, hedef, 1, sure);
		oyuncu.level().playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.6F);
		return true;
	}

	// --- 4: Ruh Prangaları --------------------------------------------------------------------------------------------------

	private boolean pranga(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		List<LivingEntity> hedefler = KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), durum.blok(PRANGA, "menzil"), 3).stream()
				.filter(e -> Katilim.sampiyonMu(e) && !(e instanceof Yapi)).toList();
		if (hedefler.isEmpty()) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yakinda_dusman_sampiyon_yok_genel"));
			return false;
		}
		zincirleriBitir(level, v);
		double hasar = durum.d(PRANGA, "hasar") + durum.ap() * durum.d(PRANGA, "apOrani");
		int sure = durum.tick(PRANGA, "sure");
		for (LivingEntity e : hedefler) {
			vur(oyuncu, durum, e, hasar);
			if (!e.isAlive()) continue;
			KitleKontrol.yavaslat(e, sure, durum.d(PRANGA, "yavas"));
			v.zincirler.add(new Zincir(e, GorselEfekt.bag(level, STIL_KR_ZINCIR, oyuncu, e, 0.12, sure + 4)));
		}
		v.rKalan = sure;
		if (durum.statlar != null) durum.statlar.geciciEkle("hareket", "km_r", durum.d(PRANGA, "hareket"), sure, level.getGameTime());
		v.kanatGorsel = GorselEfekt.varlik(level, STIL_KR_KANAT, oyuncu, 1, sure);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.5F, 1.4F);
		return true;
	}

	private void prangaTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double kopma = durum.blok(PRANGA, "kopmaMesafe");
		for (Iterator<Zincir> it = v.zincirler.iterator(); it.hasNext();) {
			Zincir z = it.next();
			if (!z.hedef.isAlive() || z.hedef.level() != level || z.hedef.distanceTo(oyuncu) > kopma + z.hedef.getBbWidth() / 2) {
				GorselEfekt.bitir(level, z.gorsel, z.hedef.position());
				it.remove();
			}
		}
		if (--v.rKalan > 0) return;
		double hasar = durum.d(PRANGA, "hasar") + durum.ap() * durum.d(PRANGA, "apOrani");
		int sersem = durum.tick(PRANGA, "sersemSure");
		for (Zincir z : v.zincirler) {
			vur(oyuncu, durum, z.hedef, hasar);
			if (z.hedef.isAlive()) KitleKontrol.sersemlet(z.hedef, sersem);
			GorselEfekt.patlama(level, STIL_KR_PATLAMA, z.hedef.position().add(0, z.hedef.getBbHeight() * 0.6, 0), 1.6, 10);
			level.playSound(null, z.hedef.getX(), z.hedef.getY(), z.hedef.getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.5F, 0.6F);
		}
		zincirleriBitir(level, v);
	}

	private static void zincirleriBitir(ServerLevel level, Veri v) {
		for (Zincir z : v.zincirler) GorselEfekt.bitir(level, z.gorsel, z.hedef.position());
		v.zincirler.clear();
	}

	// --- Tick / HUD -------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (v.rKalan > 0) prangaTick(oyuncu, durum, v);
		com.kuzencraft.sampiyonlar.champion.ModelBayraklari.ayarla(oyuncu, BAYRAK_KANAT, v.rKalan > 0);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		zincirleriBitir(oyuncu.level(), v);
		v.rKalan = 0;
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, 0, 0, v.rKalan};
	}

	// --- Testler için ----------------------------------------------------------------------------------------------------

	public static int zincirSayisi(PlayerState durum) {
		Veri v = durum.veri();
		return v.zincirler.size();
	}
}
