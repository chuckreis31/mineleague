package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Rüzgar Kılıcı: düşmandan düşmana atılan, havaya kaldırdıklarını bitiren kılıç ustası.
 * <ul>
 *   <li>Pasif – Rüzgarın Yolu: hareket ettikçe Akış dolar; doluyken bir düşman vurursa 2,5 kalplik kalkan çıkar.</li>
 *   <li>1 – Çelik Fırtına: öne kısa kılıç darbesi. İki isabetten sonra üçüncüsü havaya kaldıran bir kasırga fırlatır.
 *       Atılırken kullanılırsa etrafına dairesel vurur.</li>
 *   <li>2 – Rüzgar Duvarı: önüne 4 sn duran, düşman oklarını ve büyü mermilerini yok eden bir duvar.</li>
 *   <li>3 – Kılıç Akışı: hedefin içinden geçerek arkasına atılır. Aynı hedefe 6 sn tekrar atılamaz; art arda atılmalar
 *       daha çok vurur. Bekleme süresi çok kısa: düşmandan düşmana zıpla.</li>
 *   <li>4 – Son Nefes: havadaki bir düşmana ışınlanır, onu ve yakınındaki havadakileri biraz daha havada tutup vurur.</li>
 * </ul>
 */
@KayitSirasi(6)
@StilAraligi(600)
public class RuzgarKilici extends Champion {
	// Görsel stiller (600-699; çizimleri istemcide client/efekt/stil/RuzgarKiliciEfektleri)
	// Rüzgar Kılıcı (beyaz / camgöbeği / altın)
	public static final int STIL_RK_SAPLAMA = 601;      // ince beyaz saplama
	public static final int STIL_RK_DAIRE = 602;        // dairesel süpürme
	public static final int STIL_RK_KASIRGA = 603;      // dönen kasırga
	public static final int STIL_RK_DUVAR = 604;        // rüzgar perdesi
	public static final int STIL_RK_BALON = 605;        // havadaki hedefte rüzgar baloncuğu
	public static final int STIL_RK_KESIK = 606;        // çoklu kesikler
	public static final int STIL_RK_AKIS = 607;         // atılma izi

	private static final int FIRTINA = 0, DUVAR = 1, AKIS = 2, NEFES = 3;
	/** 3B model özel klipleri ({@code ModelAnimasyon.OZEL + n}; istemcide RuzgarKiliciModeli): yük dolu Q'nun hortumu, atılırken Q. */
	public static final int ANIM_HORTUM = 0, ANIM_DAIRE = 1;

	/**
	 * 3B model: Q'nun biçimine göre özel klip. Yeteneğin yuva klibi {@code kullan}'dan sonra yayınlandığı için bir tick sonra
	 * yollanır (yuvanınkinin yerine geçer). Yalnız görüntü.
	 */
	private static void animOzel(ServerPlayer oyuncu, int n) {
		com.kuzencraft.sampiyonlar.champion.Zamanlayici.sonra(oyuncu, 1, () -> com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.yayinla(
				oyuncu, com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.OZEL + n, 0));
	}
	/** HUD aktifSureler[AKIS] işareti: EQ penceresi açık (negatif: HUD süre olarak çizmez). */
	private static final int EQ_PENCERESI = -1;

	private static final DustParticleOptions RUZGAR = new DustParticleOptions(0xCFE8FF, 1.2F);
	private static final DustParticleOptions MAVI = new DustParticleOptions(0x6FA8DC, 1.0F);

	// Sayılar LoL verisinden (data/sampiyonlar/lol_degerleri.json)

	/** Akış'ın dolması için gereken yol (blok): LoL 26.22 Akış başına 55/50/45 birim × 100 (seviye 1-6/7-12/13-18). */
	private static double akisDolu(PlayerState s) {
		int sv = s.statlar == null ? 18 : s.statlar.seviye;
		var p = com.kuzencraft.sampiyonlar.stat.LolVeri.get(s.sampiyon.id()).pasif;
		return com.kuzencraft.sampiyonlar.stat.LolVeri.blok(p.d("akisBirim", sv >= 13 ? 3 : sv >= 7 ? 2 : 1) * p.d("akisEnFazla"));
	}

	/** Testler: Akış'ı doluluk oranına (0..1) ayarlar (kaynak çubuğu bir sonraki tick'te okur). */
	public static void akisAyarla(PlayerState durum, double oran) {
		Veri v = durum.veri();
		v.akis = Math.max(0, Math.min(1, oran)) * akisDolu(durum);
	}

	private static double qHasar(PlayerState durum) {
		return durum.d(0, "hasar") + durum.ad() * durum.d(0, "adOrani");
	}

	/** Aktif rüzgar duvarları (tüm oyuncular için ortak). */
	private static final List<Duvar> DUVARLAR = new ArrayList<>();

	/** @param kalinlik duvarın yarı kalınlığı (blok; LoL W "kalinlik") */
	private record Duvar(ServerPlayer sahip, Vec3 merkez, Vec3 ileri, Vec3 yan, double yari, double kalinlik, int[] kalan) {
		boolean icinde(Vec3 p) {
			Vec3 r = p.subtract(merkez);
			// -0.5..3.5: duvarın dikey kapsamı (MC; LoL'de yükseklik yok)
			return Math.abs(r.dot(yan)) <= yari && Math.abs(r.x * ileri.x + r.z * ileri.z) <= kalinlik && r.y >= -0.5 && r.y <= 3.5;
		}
	}

	/** Duvarın yarı kalınlığı (blok). */
	private static double duvarKalinlik() {
		return com.kuzencraft.sampiyonlar.stat.LolVeri.get("ruzgar_kilici").yetenek(DUVAR).blok("kalinlik", 1) / 2;
	}

	/** Kasırga için gereken Fırtına Yükü (LoL Q "yukEnFazla"). */
	private static int kasirgaYuk() {
		return (int) com.kuzencraft.sampiyonlar.stat.LolVeri.get("ruzgar_kilici").yetenek(FIRTINA).d("yukEnFazla", 1);
	}

	public RuzgarKilici() {
		super("ruzgar_kilici", "Rüzgar Kılıcı");
		// Büyü mermilerini (bizim Mermi sistemimiz) duvar durdurur
		Mermi.ENGELLER.add((konum, atan) -> {
			for (Duvar d : DUVARLAR) {
				if (!dost(atan, d.sahip()) && d.icinde(konum)) return true;
			}
			return false;
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> duvarTick());
	}

	/** Duvarı geçebilir mi: sahibi ya da takım arkadaşı (oyuncu veya minyon). */
	private static boolean dost(net.minecraft.world.entity.LivingEntity atan, ServerPlayer sahip) {
		if (atan == sahip) return true;
		if (atan instanceof com.kuzencraft.sampiyonlar.mac.Minyon m) return m.takim().equals(com.kuzencraft.sampiyonlar.champion.Takimlar.takimi(sahip));
		return atan.isAlliedTo(sahip);
	}

	static final class Veri {
		double akis;
		Vec3 sonKonum;
		int firtinaYuk;
		int firtinaYukSure;
		int akisZinciri;
		int akisZincirSure;
		/** E'den sonra bu oyun tick'ine kadar basılan Q dairesel (EQ) olur. */
		long eqSon;
		/** Atılma sürerken Q basıldı: atılma bitince dairesel darbe yapılır (LoL'deki gibi varışta). */
		boolean eqBekliyor;
		/** E atılması sürüyor: bitince EQ penceresi açılır. */
		boolean eqAtilma;
		/** Son E'nin varış noktası: EQ dairesi burada çıkar (LoL; oyuncu atılmadan sonra biraz kaysa da). */
		Vec3 eqMerkez;
		/** EQ penceresi açık (atılma sürüyor ya da tampon içinde): istemcide Q göstergesiz, basınca atılır. */
		boolean eqPencere;
		final Map<UUID, Integer> akisBekleme = new HashMap<>();
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Bora Hamlesi", "Saptıran Hava Akımı", "Süzülen Kesik", "Havada Hesaplaşma"};
	}

	@Override
	public String rol() {
		return "Dövüşçü · Suikastçı";
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Saplama: 20-120 (+%100 SG) fiziksel. 2 isabetten sonra 3. basış havaya kaldıran kasırga. Atılırken: dairesel. (4 sn)",
				"4 sn duran rüzgar duvarı (5,7-10,7 blok): düşman mermilerini, menzilli normal vuruşları ve minyon atışlarını yok eder (kule atışlarını değil). (25-17 sn)",
				"Düşmanın içinden geçersin: 70-130 (+%20 bonus SG, +%60 YG) büyü; art arda her atılma +%25 (en çok 4). Aynı düşmana 10-6 sn tekrar olmaz.",
				"Havadaki düşmana ışınlanırsın: 200-500 (+%150 bonus SG) fiziksel, 1 sn daha havada. (70-30 sn)",
		};
	}

	@Override
	public String[] pasif() {
		return new String[] {"Esinti Kalkanı",
				"Hareket ettikçe Akış dolar (mana barı yerine). Doluyken düşman sana vurursa 1 sn süren 125-600 (seviyeye göre) kalkan kazanırsın."};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		// EQ penceresinde (E sürerken / hemen sonra) Q göstergesiz: basınca atılır. Göstergeli modda bırakmayı beklemek
		// Q'yu pencerenin dışına taşıyıp düz Q yapıyordu (LoL'de E sırasında Q basılır basılmaz EQ olur)
		if (slot == FIRTINA && aktifSureler != null && aktifSureler.length > AKIS && aktifSureler[AKIS] == EQ_PENCERESI) return Nisan.YOK;
		return switch (slot) {
			// Kasırga hazırken (HUD'da 1. yuva aktif) menzil uzar
			case 0 -> aktifSureler != null && aktifSureler[0] > 0 ? Nisan.cizgi(lolBlok(0, "kasirgaMenzil"), 3.2) : Nisan.cizgi(lolBlok(0, "menzil"), 1.4);
			case 1 -> Nisan.duvar(3, lolBlok(1, "genislik"));
			case 2 -> Nisan.hedef(lolBlok(2, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case FIRTINA -> 3 * 20;
			case DUVAR -> 24 * 20;
			case AKIS -> 10;
			case NEFES -> 60 * 20;
			default -> 0;
		};
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). E atılma, R ışınlanma (wiki Rüzgar Kılıcı: Grounded Disabled). */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == AKIS || slot == NEFES;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case FIRTINA -> celikFirtina(oyuncu, durum, v);
			case DUVAR -> ruzgarDuvari(oyuncu, durum);
			case AKIS -> kilicAkisi(oyuncu, durum, v);
			case NEFES -> sonNefes(oyuncu, durum);
			default -> false;
		};
	}

	// --- 1: Çelik Fırtına ---------------------------------------------------------------------

	private boolean celikFirtina(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double hasar = qHasar(durum);
		int havada = durum.tick(FIRTINA, "havada");
		boolean kasirga = v.firtinaYuk >= kasirgaYuk();
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 duz = new Vec3(bakis.x, 0, bakis.z).normalize();

		// EQ: atılırken basılırsa varışta, atılmadan hemen sonra basılırsa hemen dairesel darbe (kasırga fırlatmaz)
		if (Hareket.atiliyorMu(oyuncu)) {
			v.eqBekliyor = true;
			return true;
		}
		// eqAtilma: atılma bu tick bitti ama tick henüz pencereyi açmadı
		if (v.eqAtilma || level.getGameTime() <= v.eqSon) {
			v.eqAtilma = false;
			daireselDarbe(oyuncu, durum, v);
			return true;
		}

		if (kasirga) {
			v.firtinaYuk = 0;
			animOzel(oyuncu, ANIM_HORTUM);
			Vec3 bas = oyuncu.position().add(0, 0.8, 0);
			Mermi.firlat(new Mermi(oyuncu, bas, duz, durum.blok(FIRTINA, "kasirgaHiz") / 20, durum.blok(FIRTINA, "kasirgaMenzil"))
					.maksIsabet(Integer.MAX_VALUE)
					.genislik(durum.blok(FIRTINA, "kasirgaGenislik") / 2)
					.gorsel(STIL_RK_KASIRGA, 1.0F)
					.iz(p -> {
						if (level.getRandom().nextInt(3) == 0) level.sendParticles(ParticleTypes.SMALL_GUST, p.x, p.y, p.z, 1, 0.3, 0.3, 0.3, 0);
					})
					.isabet((h, m) -> {
						AbilityManager.ekHasar(oyuncu, h, hasar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL);
						KitleKontrol.havayaKaldir(h, havada, 1.2);
					}));
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, 1.0F, 0.7F);
			return true;
		}

		// Normal darbe: 450 birimlik çizgi
		Vec3 bas = oyuncu.position().add(0, 1.0, 0);
		double boy = durum.blok(FIRTINA, "menzil");
		List<LivingEntity> hedefler = Hedefleme.cizgidekiDusmanlar(oyuncu, bas, duz, boy, durum.blok(FIRTINA, "genislik") / 2);
		for (LivingEntity h : hedefler) AbilityManager.ekHasar(oyuncu, h, hasar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL);
		if (!hedefler.isEmpty()) yukEkle(durum, v);
		GorselEfekt.isin(level, STIL_RK_SAPLAMA, bas.add(duz.scale(0.8)), Hedefleme.isinSonu(oyuncu, bas, duz, boy), 0.35, 5);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.0F, 1.3F);
		return true;
	}

	private static void yukEkle(PlayerState durum, Veri v) {
		v.firtinaYuk = Math.min(kasirgaYuk(), v.firtinaYuk + 1);
		v.firtinaYukSure = durum.tick(FIRTINA, "yukSure");
	}

	/** EQ: etrafa dairesel darbe; kasırga hazırsa herkesi havaya kaldırır (ve yük sıfırlanır). */
	private static void daireselDarbe(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		v.eqBekliyor = false;
		v.eqSon = 0;
		animOzel(oyuncu, ANIM_DAIRE);
		double hasar = qHasar(durum);
		int havada = durum.tick(FIRTINA, "havada");
		boolean kasirga = v.firtinaYuk >= kasirgaYuk();
		double r = durum.blok(FIRTINA, "eqYaricap");
		// 6 blok: varış noktası oyuncudan çok uzaksa (ışınlanma vb.) oyuncunun yerinde çıkar (teknik pay)
		Vec3 merkez = v.eqMerkez != null && v.eqMerkez.distanceToSqr(oyuncu.position()) < 6 * 6 ? v.eqMerkez : oyuncu.position();
		v.eqMerkez = null;
		List<LivingEntity> hedefler = KitleKontrol.alandakiDusmanlar(oyuncu, merkez, r, 2.0);
		for (LivingEntity h : hedefler) {
			AbilityManager.ekHasar(oyuncu, h, hasar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL);
			if (kasirga) KitleKontrol.havayaKaldir(h, havada, 1.2);
		}
		GorselEfekt.patlama(level, STIL_RK_DAIRE, merkez, r, 8);
		if (kasirga) {
			v.firtinaYuk = 0;
		} else if (!hedefler.isEmpty()) {
			yukEkle(durum, v);
		}
		level.playSound(null, merkez.x, merkez.y, merkez.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.8F);
	}

	// --- 2: Rüzgar Duvarı -------------------------------------------------------------------------

	private boolean ruzgarDuvari(ServerPlayer oyuncu, PlayerState durum) {
		Vec3 b = oyuncu.getLookAngle();
		Vec3 ileri = new Vec3(b.x, 0, b.z).normalize();
		Vec3 yan = new Vec3(-ileri.z, 0, ileri.x);
		// LoL'de duvar 0,6 sn'de ileri kayar; burada 3 blok önde sabit durur (uyarlama)
		Vec3 merkez = oyuncu.position().add(ileri.scale(3));
		double yari = durum.blok(DUVAR, "genislik") / 2;
		int sure = durum.tick(DUVAR, "sure");
		DUVARLAR.add(new Duvar(oyuncu, merkez, ileri, yan, yari, durum.blok(DUVAR, "kalinlik") / 2, new int[] {sure}));
		GorselEfekt.isin(oyuncu.level(), STIL_RK_DUVAR, merkez.add(yan.scale(-yari)), merkez.add(yan.scale(yari)), 3.2, sure);
		oyuncu.level().playSound(null, merkez.x, merkez.y, merkez.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.2F, 0.8F);
		return true;
	}

	@Override
	public void macTemizligi(List<ServerPlayer> oyuncular) {
		DUVARLAR.clear();
	}

	/** Testler için: bütün rüzgar duvarlarını kaldırır. */
	public static void testDuvarlariTemizle() {
		DUVARLAR.clear();
	}

	/** Testler için: {@code sahip} adına {@code merkez}'de, {@code ileri} yönüne bakan 6 blok genişliğinde duvar. */
	public static void testDuvari(ServerPlayer sahip, Vec3 merkez, Vec3 ileri, int sure) {
		Vec3 yan = new Vec3(-ileri.z, 0, ileri.x);
		DUVARLAR.add(new Duvar(sahip, merkez, ileri, yan, 3, duvarKalinlik(), new int[] {sure}));
	}

	private static void duvarTick() {
		Iterator<Duvar> it = DUVARLAR.iterator();
		while (it.hasNext()) {
			Duvar d = it.next();
			if (--d.kalan()[0] <= 0 || d.sahip().isRemoved()) {
				it.remove();
				continue;
			}
			ServerLevel level = d.sahip().level();
			// Görsel istemcide (kıvrık rüzgar perdesi); burada sadece ara sıra bulut
			if (d.kalan()[0] % 8 == 0) {
				level.sendParticles(ParticleTypes.CLOUD, d.merkez().x, d.merkez().y + 1.5, d.merkez().z, 1, 1.2, 0.8, 0.2, 0.01);
			}
			// Vanilla mermiler (ok, ateş topu, mızrak...): sahibi düşmansa yok et
			AABB kutu = new AABB(d.merkez(), d.merkez()).inflate(d.yari() + 0.5, 4.0, d.yari() + 0.5);
			for (Projectile pr : level.getEntitiesOfClass(Projectile.class, kutu, p -> d.icinde(p.position()))) {
				Entity sahip = pr.getOwner();
				if (sahip == d.sahip() || (sahip != null && d.sahip().isAlliedTo(sahip))) continue;
				level.sendParticles(ParticleTypes.CLOUD, pr.getX(), pr.getY(), pr.getZ(), 5, 0.1, 0.1, 0.1, 0.02);
				pr.discard();
			}
		}
	}

	// --- 3: Kılıç Akışı -----------------------------------------------------------------------------

	private boolean kilicAkisi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		double menzil = durum.blok(AKIS, "menzil");
		LivingEntity hedef = Hedefleme.nisanAlinan(oyuncu, menzil);
		if (hedef == null || v.akisBekleme.containsKey(hedef.getUUID())) {
			// Nişangahta yoksa önündeki en yakın uygun düşman
			hedef = null;
			Vec3 bakis = oyuncu.getLookAngle();
			double enIyi = Double.MAX_VALUE;
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), menzil, 3)) {
				if (v.akisBekleme.containsKey(e.getUUID())) continue;
				Vec3 fark = e.position().subtract(oyuncu.position());
				if (fark.normalize().dot(bakis) < 0.3) continue;
				if (fark.lengthSqr() < enIyi) {
					enIyi = fark.lengthSqr();
					hedef = e;
				}
			}
		}
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.ruzgar_kilici.akis_yok"));
			return false;
		}
		ServerLevel level = oyuncu.level();
		Vec3 fark = hedef.position().subtract(oyuncu.position());
		Vec3 yon = new Vec3(fark.x, 0, fark.z).normalize();
		// Uyarlama: hedefin 2,5 blok arkasına atılır (LoL'de hedef yönünde sabit mesafe)
		Vec3 varis = hedef.position().add(yon.scale(2.5));

		// LoL: her yük +%25, en çok 4 yük (%100)
		double carpan = 1.0 + durum.d(AKIS, "yukArtisi") * v.akisZinciri;
		double hasar = durum.d(AKIS, "hasar") + durum.bonusAd() * durum.d(AKIS, "bonusAdOrani") + durum.ap() * durum.d(AKIS, "apOrani");
		AbilityManager.ekHasar(oyuncu, hedef, hasar * carpan, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
		v.akisZinciri = Math.min((int) durum.d(AKIS, "yukEnFazla"), v.akisZinciri + 1);
		v.akisZincirSure = durum.tick(AKIS, "yukSure");
		v.akisBekleme.put(hedef.getUUID(), durum.tick(AKIS, "hedefBekleme"));
		// LoL: atılma hızı 750 + hareket hızının %60'ı (birim/sn)
		double hareketHizi = durum.statlar == null ? 0 : durum.statlar.hareketHizi();
		double hiz = Math.max(0.2, com.kuzencraft.sampiyonlar.stat.LolVeri.blok(durum.d(AKIS, "hiz") + durum.d(AKIS, "hizHareketOrani") * hareketHizi) / 20);
		int atilmaTick = (int) Math.ceil(oyuncu.position().distanceTo(varis) / hiz) + 5; // +5: Hareket.atil hedefe yaklaşırken yavaşlar
		// Birime atılma duvar aşar (LoL): hedefin arkası duvarsa ve ardında yer varsa oraya iner
		varis = Hareket.atilDuvarAsar(oyuncu, varis, hiz, atilmaTick, null, p -> level.sendParticles(RUZGAR, p.x, p.y + 0.8, p.z, 1, 0.15, 0.3, 0.15, 0));
		// Atılma sürerken basılan Q varışta EQ olur; atılma bitince kısa bir süre (eqTampon) Q hâlâ EQ sayılır (tick'te)
		v.eqSon = 0;
		v.eqAtilma = true;
		v.eqMerkez = varis;
		GorselEfekt.isin(level, STIL_RK_SAPLAMA, oyuncu.position().add(0, 1, 0), varis.add(0, 1, 0), 0.5, 6);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8F, 1.6F);
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, hedef.getX(), hedef.getY(0.5), hedef.getZ(), 1, 0, 0, 0, 0);
		return true;
	}

	// --- 4: Son Nefes ---------------------------------------------------------------------------------

	private boolean sonNefes(ServerPlayer oyuncu, PlayerState durum) {
		ServerLevel level = oyuncu.level();
		Vec3 bakis = oyuncu.getLookAngle();
		LivingEntity hedef = null;
		double enIyi = -1;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), durum.blok(NEFES, "menzil"), 12)) {
			if (!KitleKontrol.havadaMi(e)) continue;
			double uyum = e.getEyePosition().subtract(oyuncu.getEyePosition()).normalize().dot(bakis);
			if (uyum > enIyi) {
				enIyi = uyum;
				hedef = e;
			}
		}
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.ruzgar_kilici.son_nefes_yok"));
			return false;
		}
		Vec3 fark = hedef.position().subtract(oyuncu.position());
		Vec3 yon = new Vec3(fark.x, 0, fark.z).normalize();
		Vec3 yer = hedef.position().subtract(yon.scale(1.2));
		Hareket.isinlanNoktaya(oyuncu, yer); // yere bağlıysa yerinde kalır
		Hareket.hizVer(oyuncu, new Vec3(0, 0.25, 0));
		oyuncu.resetFallDistance();
		level.playSound(null, yer.x, yer.y, yer.z, SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.4F);

		double hasar = durum.d(NEFES, "hasar") + durum.bonusAd() * durum.d(NEFES, "bonusAdOrani");
		int havada = durum.tick(NEFES, "havada");
		for (LivingEntity h : KitleKontrol.alandakiDusmanlar(oyuncu, hedef.position(), durum.blok(NEFES, "yaricap"), 6)) {
			if (!KitleKontrol.havadaMi(h)) continue;
			AbilityManager.ekHasar(oyuncu, h, hasar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL);
			KitleKontrol.havayaKaldir(h, havada, 0.4);
			GorselEfekt.varlik(level, STIL_RK_BALON, h, Math.max(1.6, h.getBbHeight() * 1.3), havada);
			GorselEfekt.patlama(level, STIL_RK_KESIK, h.getBoundingBox().getCenter(), 1.4, 10);
		}
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.2F, 0.7F);
		return true;
	}

	// --- Pasif ve tick -----------------------------------------------------------------------------------

	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (!(hedef instanceof ServerPlayer p) || !(kaynak.getEntity() instanceof LivingEntity vuran)) return;
		PlayerState s = AbilityManager.durumVarsa(p, this);
		if (s == null || !KitleKontrol.dusmanMi(p, vuran)) return;
		Veri v = s.veri();
		if (v.akis >= akisDolu(s)) {
			v.akis = 0;
			int sv = s.statlar == null ? 18 : s.statlar.seviye;
			// LoL 26.22: 125-600, stat büyüme eğrisiyle (json pasif)
			var ps = com.kuzencraft.sampiyonlar.stat.LolVeri.get(id()).pasif;
			Destek.kalkan(p, (float) com.kuzencraft.sampiyonlar.stat.LolVeri.buyumeArasi(ps.d("kalkanSv1"), ps.d("kalkanSv18"), sv),
					(int) Math.round(ps.d("kalkanSure") * 20));
			p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.8F, 1.4F);
		}
	}

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		Vec3 simdi = oyuncu.position();
		double dolu = akisDolu(durum);
		if (v.sonKonum != null && v.akis < dolu) {
			double yol = Math.sqrt(simdi.subtract(v.sonKonum).horizontalDistanceSqr());
			if (yol < 3) v.akis = Math.min(dolu, v.akis + yol); // 3 blok/tick üstü: ışınlanma, sayılmaz (teknik)
		}
		v.sonKonum = simdi;
		if (v.eqAtilma && !Hareket.atiliyorMu(oyuncu)) {
			v.eqAtilma = false;
			if (!v.eqBekliyor) v.eqSon = oyuncu.level().getGameTime() + durum.tick(FIRTINA, "eqTampon");
		}
		if (v.eqBekliyor && !Hareket.atiliyorMu(oyuncu)) daireselDarbe(oyuncu, durum, v);
		v.eqPencere = !v.eqBekliyor && (v.eqAtilma || oyuncu.level().getGameTime() <= v.eqSon);
		// Akış barı (mana barının yerinde): 0-100
		if (durum.statlar != null) durum.statlar.mana = 100 * v.akis / dolu;
		if (v.akis >= dolu && oyuncu.tickCount % 6 == 0) {
			oyuncu.level().sendParticles(MAVI, oyuncu.getX(), oyuncu.getY() + 0.1, oyuncu.getZ(), 1, 0.3, 0, 0.3, 0);
		}
		if (v.firtinaYukSure > 0 && --v.firtinaYukSure == 0) v.firtinaYuk = 0;
		if (v.akisZincirSure > 0 && --v.akisZincirSure == 0) v.akisZinciri = 0;
		v.akisBekleme.replaceAll((k, t) -> t - 1);
		v.akisBekleme.values().removeIf(t -> t <= 0);
	}

	/** Ölünce süren yetenek durumu biter (dirilince kaldığı yerden sürmesin). */
	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		// Yarıda kalan atılmanın EQ'su (yoksa dirilince üste dairesel darbe yapardı) ve EQ penceresi
		v.eqBekliyor = false;
		v.eqAtilma = false;
		v.eqPencere = false;
		v.eqSon = 0;
		v.eqMerkez = null;
		// Fırtına yükleri (kasırga) ve Kılıç Akışı zinciri
		v.firtinaYuk = 0;
		v.firtinaYukSure = 0;
		v.akisZinciri = 0;
		v.akisZincirSure = 0;
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return (int) Math.round(v.akis * 100 / akisDolu(durum));
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return yuk >= 100 ? com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.ruzgar_kilici.dolu") : com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.ruzgar_kilici", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		// Kasırga hazırken Çelik Fırtına kutusu parlar
		// E yuvasındaki negatif değer HUD'da çizilmez; istemciye EQ penceresini bildirir (nisan)
		return new int[] {v.firtinaYuk >= kasirgaYuk() ? v.firtinaYukSure : 0, 0, v.eqPencere ? EQ_PENCERESI : 0, 0};
	}
}
