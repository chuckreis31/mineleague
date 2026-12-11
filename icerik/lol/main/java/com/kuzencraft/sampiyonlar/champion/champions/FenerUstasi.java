package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GeciciOznitelik;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.VurusEngeli;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Fener Ustası (Jax esinli): elinde demir bir sokak feneriyle dövüşen usta silahşor.
 * <ul>
 *   <li>Pasif – Durmak Yok: her normal vuruş saldırı hızı yükü (en çok 8).</li>
 *   <li>1 – Fener Sıçrayışı: nişangahtaki düşmana sıçrar, varınca fiziksel hasar.</li>
 *   <li>2 – Parlayan Fener: sonraki vuruş ya da sıçrayış ek büyü hasarı; saldırı zamanlayıcısı sıfırlanır.</li>
 *   <li>3 – Karşı Duruş: 2 sn normal vuruşlardan kaçınır; sonunda (ya da tekrar basınca) çevreyi sersemletir.</li>
 *   <li>4 – Usta Fenerci: pasif her 3. vuruş ek büyü; etkin: çevreye fener darbesi, 8 sn zırh ve büyü direnci.</li>
 * </ul>
 * Sayılar {@code lol_degerleri.json → fener_ustasi}. Kaçınma ortak {@link VurusEngeli} kancasıdır.
 */
@KayitSirasi(60)
@StilAraligi(19300)
public class FenerUstasi extends Champion {
	public static final int STIL_FU_PARILTI = 19301;   // Parlayan Fener: fenerde dönen sarı ışık (varlık)
	public static final int STIL_FU_KACINMA = 19302;   // Karşı Duruş: çevrede dönen fener halkası (varlık)
	public static final int STIL_FU_SARSINTI = 19303;  // Karşı Duruş patlaması: yerde yayılan ışık halkası (patlama)
	public static final int STIL_FU_DARBE = 19304;     // Usta Fenerci darbesi: yere çakılan büyük fener ışığı (patlama)
	public static final int STIL_FU_ISABET = 19305;    // güçlü vuruş / sıçrayış isabeti: kıvılcım (patlama)
	public static final int STIL_FU_IZ = 19306;        // sıçrayış izi (yer, küçük)

	private static final int SICRA = 0, FENER = 1, KARSI = 2, USTA = 3;

	public FenerUstasi() {
		super("fener_ustasi", "Jax");
	}

	@Override
	public com.kuzencraft.sampiyonlar.mac.BotKurali botKurali() {
		return new FenerUstasiBotu();
	}

	static final class Veri {
		int yuk;
		long yukBitis, sonDusme;
		boolean wHazir;
		long wBitis;
		int wGorsel;
		boolean eAktif;
		long eBas, eBitis;
		int kacinilan, eGorsel;
		int rYuk;
		long rYukBitis, rBitis;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Sıçrama Saldırısı", "Güçlendir", "Karşı Saldırı", "Silah Ustası"};
	}

	@Override
	public String rol() {
		return "Dövüşçü · Çatışmacı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Amansız Saldırı",
				"Her normal vuruş 2,5 sn süren bir yük verir (en çok 8): yük başına %5-12,5 saldırı hızı (seviyeye göre). "
						+ "Süre bitince yükler teker teker düşer."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Nişangahtaki düşmana sıçrarsın; varınca 65-225 (+%100 bonus SG) fiziksel hasar. (8-6 sn)",
				"Sonraki normal vuruşun ya da Fener Sıçrayışı'n (10 sn içinde) +50-190 (+%60 YG) büyü hasarı verir (yapıya yarısı); "
						+ "saldırı zamanlayıcın sıfırlanır, vuruşun menzili 50 artar. (7-3 sn)",
				"2 sn kule dışındaki bütün normal vuruşlardan kaçınırsın, şampiyon yeteneklerinden %25 az hasar alırsın. 1 sn sonra "
						+ "tekrar basabilirsin; sonunda çevrendeki düşmanlar 1 sn sersemler ve 40-160 (+%70 YG) (+en yüksek canlarının %4'ü) "
						+ "büyü hasarı alır; kaçındığın her vuruş hasarı %20 artırır (en çok iki katı). (17-9 sn)",
				"Pasif: her 3. normal vuruşun 75-185 (+%60 YG) ek büyü hasarı verir. Etkin: 0,25 sn sonra feneri yere vurursun: çevreye "
						+ "100-250 (+%100 YG) büyü; 8 sn +45-75 (+%40 bonus SG) zırh, +27-45 (+%24 bonus SG) büyü direnci (vurduğun her ek "
						+ "şampiyon için daha fazla) ve her 2. vuruş güçlenir. (110-90 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case SICRA -> Nisan.hedef(lolBlok(SICRA, "menzil"));
			case KARSI, USTA -> Nisan.cevre(lolBlok(slot, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case SICRA -> 8 * 20;
			case FENER -> 7 * 20;
			case KARSI -> 17 * 20;
			case USTA -> 110 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == SICRA;
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		return slot == KARSI && v.eAktif && oyuncu.level().getGameTime() >= v.eBas + durum.tick(KARSI, "tekrarGecikme");
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case SICRA -> sicra(oyuncu, durum, v);
			case FENER -> fener(oyuncu, durum, v);
			case KARSI -> karsi(oyuncu, durum, v);
			case USTA -> usta(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- 1: Fener Sıçrayışı -----------------------------------------------------------------------------------------------

	private boolean sicra(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		double menzil = durum.blok(SICRA, "menzil");
		LivingEntity hedef = Hedefleme.nisanAlinan(oyuncu, menzil + 1);
		if (hedef == null || hedef instanceof Yapi) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_dusman_yok_genel"));
			return false;
		}
		ServerLevel level = oyuncu.level();
		double hiz = durum.blok(SICRA, "hiz") / 20;
		int maks = (int) Math.ceil(oyuncu.distanceTo(hedef) / hiz) + 10;
		boolean basladi = Hareket.atil(oyuncu, hedef, hiz, maks, kim -> {
			if (!hedef.isAlive() || !KitleKontrol.dusmanMi(oyuncu, hedef) || oyuncu.distanceTo(hedef) > 3.5) return;
			double h = durum.d(SICRA, "hasar") + durum.bonusAd() * durum.d(SICRA, "bonusAdOrani");
			Hasar.yetenek(oyuncu, hedef, h, Hasar.Tur.FIZIKSEL);
			if (v.wHazir) fenerVurusu(oyuncu, durum, v, hedef, false);
			GorselEfekt.patlama(level, STIL_FU_ISABET, hedef.getBoundingBox().getCenter(), 1.2, 8);
			level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5F, 1.6F);
		}, p -> GorselEfekt.yer(level, STIL_FU_IZ, p, 0.5, 6));
		if (!basladi) return false;
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8F, 0.7F);
		return true;
	}

	// --- 2: Parlayan Fener --------------------------------------------------------------------------------------------------

	private boolean fener(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		if (v.wHazir) GorselEfekt.bitir(level, v.wGorsel, oyuncu.position());
		v.wHazir = true;
		v.wBitis = level.getGameTime() + durum.tick(FENER, "sure");
		if (durum.statlar != null) durum.statlar.sonrakiSaldiri = 0; // saldırı zamanlayıcısı sıfırlanır
		v.wGorsel = GorselEfekt.varlik(level, STIL_FU_PARILTI, oyuncu, 1, durum.tick(FENER, "sure"));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6F, 1.8F);
		return true;
	}

	/** Parlayan Fener'in ek büyü hasarı (vuruşta otomatik: yapıya da işler, yarısı). */
	private void fenerVurusu(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef, boolean otomatik) {
		v.wHazir = false;
		GorselEfekt.bitir(oyuncu.level(), v.wGorsel, oyuncu.position());
		double h = durum.d(FENER, "hasar") + durum.ap() * durum.d(FENER, "apOrani");
		if (hedef instanceof Yapi) h *= durum.d(FENER, "yapiOrani");
		Hasar.ver(oyuncu, hedef, h, Hasar.Tur.BUYU, otomatik);
		GorselEfekt.patlama(oyuncu.level(), STIL_FU_ISABET, hedef.getBoundingBox().getCenter(), 1.0, 8);
	}

	@Override
	public double ekSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		return v.wHazir ? durum.blok(FENER, "ekMenzil") : 0;
	}

	@Override
	public double azamiEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.wHazir ? durum.blok(FENER, "ekMenzil") : 0;
	}

	// --- 3: Karşı Duruş -------------------------------------------------------------------------------------------------------

	static {
		// Kaçınma: kule dışındaki normal vuruşlar boşa gider ve sayılır
		VurusEngeli.ENGELLER.add((saldiran, hedef) -> {
			if (!(hedef instanceof ServerPlayer p) || saldiran instanceof Yapi) return false;
			PlayerState d = AbilityManager.durum(p);
			if (d == null || !(d.sampiyon instanceof FenerUstasi) || !(d.veri instanceof Veri v) || !v.eAktif) return false;
			if (saldiran instanceof LivingEntity le && le.isAlliedTo(p)) return false;
			v.kacinilan++;
			GorselEfekt.patlama(p.level(), STIL_FU_ISABET, p.position().add(0, p.getBbHeight() * 0.6, 0), 0.6, 5);
			return true;
		});
	}

	private boolean karsi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		if (v.eAktif) {
			sarsinti(oyuncu, durum, v);
			return false; // tekrar basış: bekleme ilk basışta başladı
		}
		long simdi = level.getGameTime();
		v.eAktif = true;
		v.eBas = simdi;
		v.eBitis = simdi + durum.tick(KARSI, "sure");
		v.kacinilan = 0;
		if (durum.statlar != null) durum.statlar.geciciEkle("hasarAzaltma", "fu_e", durum.d(KARSI, "alanAzaltma"), durum.tick(KARSI, "sure"), simdi);
		v.eGorsel = GorselEfekt.varlik(level, STIL_FU_KACINMA, oyuncu, durum.blok(KARSI, "yaricap"), durum.tick(KARSI, "sure"));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
		return true;
	}

	/** Karşı Duruş'un sonu: çevreye sersemletme ve kaçınılan vuruşla artan büyü hasarı. */
	private void sarsinti(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		v.eAktif = false;
		if (durum.statlar != null) durum.statlar.geciciKaldir("fu_e");
		GorselEfekt.bitir(level, v.eGorsel, oyuncu.position());
		double carpan = 1 + Math.min(durum.d(KARSI, "enCokArtis"), v.kacinilan * durum.d(KARSI, "kacinmaArtisi"));
		double r = durum.blok(KARSI, "yaricap");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 3)) {
			if (e instanceof Yapi) continue;
			double canPayi = durum.d(KARSI, "canOrani") * carpan * Hasar.lolCan(e);
			if (e instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari || e instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar) {
				canPayi = Math.min(canPayi, durum.d(KARSI, "canavarSiniri"));
			}
			double h = (durum.d(KARSI, "hasar") + durum.ap() * durum.d(KARSI, "apOrani")) * carpan + canPayi;
			Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU);
			if (e.isAlive()) KitleKontrol.sersemlet(e, durum.tick(KARSI, "sersem"));
		}
		GorselEfekt.patlama(level, STIL_FU_SARSINTI, oyuncu.position().add(0, 0.2, 0), r, 12);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.7F, 0.8F);
	}

	// --- 4: Usta Fenerci ---------------------------------------------------------------------------------------------------------

	private boolean usta(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		int gecikme = Math.max(1, durum.tick(USTA, "gecikme"));
		Zamanlayici.sonra(oyuncu, gecikme, () -> ustaDarbe(oyuncu, durum, v));
		return true;
	}

	private void ustaDarbe(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		double r = durum.blok(USTA, "yaricap");
		double h = durum.d(USTA, "hasar") + durum.ap() * durum.d(USTA, "apOrani");
		int sampiyon = 0;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 3)) {
			if (e instanceof Yapi) continue;
			Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU);
			if (e instanceof ServerPlayer) sampiyon++;
		}
		int sure = durum.tick(USTA, "sure");
		int ek = Math.max(0, sampiyon - 1);
		double bonusAd = durum.bonusAd();
		double zirh = durum.d(USTA, "zirh") + bonusAd * durum.d(USTA, "zirhBonusAdOrani")
				+ ek * (durum.d(USTA, "ekZirh") + bonusAd * durum.d(USTA, "ekZirhBonusAdOrani"));
		double bd = durum.d(USTA, "buyuDirenci") + bonusAd * durum.d(USTA, "bdBonusAdOrani")
				+ ek * (durum.d(USTA, "ekBuyuDirenci") + bonusAd * durum.d(USTA, "ekBdBonusAdOrani"));
		if (durum.statlar != null) {
			durum.statlar.geciciEkle("zirh", "fu_r_zirh", zirh, sure, simdi);
			durum.statlar.geciciEkle("buyuDirenci", "fu_r_bd", bd, sure, simdi);
		}
		v.rBitis = simdi + sure;
		GeciciOznitelik.ekle(oyuncu, Attributes.SCALE, com.kuzencraft.sampiyonlar.Sampiyonlar.id("fu_r_boy"), durum.d(USTA, "boy"),
				AttributeModifier.Operation.ADD_MULTIPLIED_BASE, sure);
		GorselEfekt.patlama(level, STIL_FU_DARBE, oyuncu.position().add(0, 0.1, 0), r, 14);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
	}

	// --- Vuruşlar ------------------------------------------------------------------------------------------------------------------

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		// Pasif: saldırı hızı yükü
		v.yuk = Math.min((int) durum.statlar.veri.pasif.d("enCokYuk"), v.yuk + 1);
		v.yukBitis = simdi + Math.round(durum.statlar.veri.pasif.d("yukSure") * 20);
		pasifUygula(durum, v);
		if (v.wHazir) fenerVurusu(oyuncu, durum, v, hedef, true);
		// Usta Fenerci pasifi: yeterli yükte bu vuruş güçlü, yoksa yük
		if (durum.derece(USTA) > 0) {
			int esik = (int) Math.round(simdi < v.rBitis ? durum.d(USTA, "pasifYukEtkin") : durum.d(USTA, "pasifYuk"));
			if (v.rYuk >= esik) {
				v.rYuk = 0;
				double h = durum.d(USTA, "pasifHasar") + durum.ap() * durum.d(USTA, "pasifApOrani");
				if (hedef instanceof Yapi) h *= durum.d(USTA, "yapiOrani");
				Hasar.ver(oyuncu, hedef, h, Hasar.Tur.BUYU, true);
				GorselEfekt.patlama(oyuncu.level(), STIL_FU_ISABET, hedef.getBoundingBox().getCenter(), 1.3, 8);
			} else {
				v.rYuk++;
				v.rYukBitis = simdi + durum.tick(USTA, "pasifYukSure");
			}
		}
	}

	private static void pasifUygula(PlayerState durum, Veri v) {
		var p = durum.statlar.veri.pasif;
		double yukBasi = LolVeri.seviyeArasi(p.d("yukSaldiriHizi", 1), p.d("yukSaldiriHizi", 2), durum.statlar.seviye);
		durum.statlar.kaliciAyarla("saldiriHizi", "fu_pasif", v.yuk * yukBasi);
	}

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		// Pasif yükleri süre bitince 0,25 sn'de bir düşer
		if (v.yuk > 0 && simdi >= v.yukBitis && simdi - v.sonDusme >= Math.round(durum.statlar.veri.pasif.d("dusmeAralik") * 20)) {
			v.yuk--;
			v.sonDusme = simdi;
			pasifUygula(durum, v);
		}
		if (v.rYuk > 0 && simdi >= v.rYukBitis) v.rYuk = 0;
		if (v.wHazir && simdi >= v.wBitis) {
			v.wHazir = false;
			GorselEfekt.bitir(oyuncu.level(), v.wGorsel, oyuncu.position());
		}
		if (v.eAktif && simdi >= v.eBitis) sarsinti(oyuncu, durum, v);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		v.eAktif = false;
		if (durum.statlar != null) {
			durum.statlar.kaliciAyarla("saldiriHizi", "fu_pasif", 0);
			durum.statlar.geciciKaldir("fu_e");
		}
		GeciciOznitelik.kaldir(oyuncu, Attributes.SCALE, com.kuzencraft.sampiyonlar.Sampiyonlar.id("fu_r_boy"));
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.yuk;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.fener_ustasi", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, 0, v.eAktif ? 1 : 0, 0};
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------------

	public static int yuk(PlayerState durum) {
		Veri v = durum.veri();
		return v.yuk;
	}

	public static int kacinilan(PlayerState durum) {
		Veri v = durum.veri();
		return v.kacinilan;
	}

	public static boolean kacinmada(PlayerState durum) {
		Veri v = durum.veri();
		return v.eAktif;
	}

	public static boolean fenerHazir(PlayerState durum) {
		Veri v = durum.veri();
		return v.wHazir;
	}

	public static int ustaYuku(PlayerState durum) {
		Veri v = durum.veri();
		return v.rYuk;
	}
}
