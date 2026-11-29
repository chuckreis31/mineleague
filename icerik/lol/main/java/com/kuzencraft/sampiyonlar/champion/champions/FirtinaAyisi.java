package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GeciciOznitelik;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.KuleKapatma;
import com.kuzencraft.sampiyonlar.champion.ModelAnimasyon;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.mac.EkGorus;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Fırtına Ayısı (Fırtına Ayısı esinli): sırtında yıldırım taşıyan, kar beyazı dev ayı ruhu.
 * <ul>
 *   <li>Pasif – Dinmeyen Fırtına: hasar verdikçe saldırı hızı yığını (en çok 5); 5 yığında vuruşlar zincirlenen yıldırım atar.</li>
 *   <li>1 – Gök Gürültüsü Darbesi: hızlanır (düşman şampiyona koşarken iki kat); sonraki vuruş sersemletir.</li>
 *   <li>2 – Çılgın Pençe: hedefi ısırıp Yaralar; Yaralı hedefe daha çok vurur ve kendini iyileştirir.</li>
 *   <li>3 – Gök Yaran: 2 sn sonra nişangahtaki yere yıldırım düşer (azami cana göre hasar, yavaşlatma); içindeysen kalkan.</li>
 *   <li>4 – Fırtına Getiren: bir yere sıçrar, iniş hasarı; çevresindeki kuleleri devre dışı bırakır ({@link KuleKapatma}) ve
 *       12 sn büyür (can, menzil).</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → firtina_ayisi}).
 */
@KayitSirasi(38)
@StilAraligi(6100)
public class FirtinaAyisi extends Champion {
	// Görsel stiller (6100-6199; çizimleri istemcide client/efekt/stil/FirtinaAyisiEfektleri)
	public static final int STIL_FA_SIMSEK = 6101;      // Dinmeyen Fırtına zincir yıldırımı (ışın a→b)
	public static final int STIL_FA_PENCE = 6102;       // Çılgın Pençe: mor-mavi pençe kesikleri (patlama)
	public static final int STIL_FA_YARA = 6103;        // Yaralı işareti: hedefte mavi pençe izi (varlık)
	public static final int STIL_FA_UYARI = 6104;       // Gök Yaran uyarısı: dolan fırtına halkası (yer; r = yarıçap)
	public static final int STIL_FA_YILDIRIM = 6105;    // Gök Yaran: gökten düşen kalın yıldırım + şok (patlama; boyut = yarıçap)
	public static final int STIL_FA_INIS = 6106;        // Fırtına Getiren inişi: geniş mavi şok halkası + yıldırımlar (patlama; boyut = yarıçap)
	public static final int STIL_FA_DONUSUM = 6108;     // Fırtına Getiren dönüşümü: gövdede çakan yıldırım halkası (varlık)
	public static final int STIL_FA_HUCUM = 6109;       // Gök Gürültüsü Darbesi koşusu: ayakta mavi şimşek izi (varlık)

	private static final int GURULTU = 0, PENCE = 1, GOK = 2, FIRTINA = 3;
	/** 3B model özel klibi ({@code ModelAnimasyon.OZEL + n}; istemcide FirtinaAyisiModeli): Q'nun güçlenen vuruşu. */
	private static final int ANIM_CARPMA = 0;
	private static final Identifier BOY = Sampiyonlar.id("fa_r_boy");
	private static final String KALKAN_ANAHTAR = "fa_e";

	public FirtinaAyisi() {
		super("firtina_ayisi", "Fırtına Ayısı");
	}

	static final class Veri {
		long sonTick;
		int yigin;
		long yiginBitis;
		long qBitis;
		int qGorsel;
		final Map<LivingEntity, Long> yarali = new HashMap<>();
		int wKalan = -1;
		LivingEntity wHedef;
		int eKalan = -1;
		Vec3 eNokta;
		boolean sicriyor;
		long inis;
		long rBitis;
		int rGorsel;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Fırtına Atılışı", "Yırtan Pençeler", "Çağrılan Şimşek", "Fırtına Çöküşü"};
	}

	@Override
	public String rol() {
		return "Orman · Dövüşçü · Tank";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Yüklü Post",
				"Hasar verdikçe 6 sn yığın kazanırsın (en çok 5): yığın başı %5 (+100 YG başına %4) saldırı hızı. 5 yığında vuruşların "
						+ "11-68 (+%20 bonus SG) (+%45 YG) büyü hasarlı yıldırım atar; yıldırım yakındaki 4 düşmana daha sıçrar."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"4 sn %12-26 hızlanırsın (düşman şampiyona koşarken iki katı). Sonraki vuruşun +10-50 (+%160 bonus SG) fiziksel "
						+ "hasar verir ve hedefi 1 sn sersemletir. (12-10 sn)",
				"Nişangahtaki düşmanı ısırırsın: 5-105 (+%110 SG) (+bonus canının %6'sı) fiziksel, hedef 8 sn Yaralı. Yaralı hedefe "
						+ "%50 daha fazla vurur ve 20-80 (+eksik canının %8-20'si) iyileşirsin. (5 sn)",
				"2 sn sonra nişangahtaki yere yıldırım düşer: 80-200 (+%70 YG) + azami canlarının %11-15'i büyü, 2 sn %40 yavaşlatma. "
						+ "İçindeysen 3 sn azami canının %14'ü (+%75 YG) kalkan. (16 sn)",
				"Nişangahtaki yere 1 sn'de sıçrarsın: 300-700 (+%250 bonus SG) (+%125 YG) fiziksel ve yavaşlatma; yakındaki düşman "
						+ "kuleleri 2-4 sn çalışmaz ve aynı hasarı alır. 12 sn büyürsün: +175-525 can, +50 menzil. (160-110 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case PENCE -> Nisan.hedef(lolBlok(PENCE, aktifSureler != null && aktifSureler[FIRTINA] > 0 ? "rMenzil" : "menzil"));
			case GOK -> Nisan.alan(lolBlok(GOK, "menzil"), lolBlok(GOK, "yaricap"));
			case FIRTINA -> Nisan.alan(lolBlok(FIRTINA, "menzil"), lolBlok(FIRTINA, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case GURULTU -> 12 * 20;
			case PENCE -> 5 * 20;
			case GOK -> 16 * 20;
			case FIRTINA -> 160 * 20;
			default -> 0;
		};
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). R sıçrama. */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == FIRTINA;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case GURULTU -> gurultu(oyuncu, durum, v);
			case PENCE -> pence(oyuncu, durum, v);
			case GOK -> gok(oyuncu, durum, v);
			case FIRTINA -> firtina(oyuncu, durum, v);
			default -> false;
		};
	}

	private static boolean sampiyon(LivingEntity e) {
		return e instanceof ServerPlayer || e instanceof Kukla;
	}

	// --- Pasif: Dinmeyen Fırtına ----------------------------------------------------------------------------------------

	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (hasar <= 0 || !(kaynak.getEntity() instanceof ServerPlayer p) || hedef == p || hedef instanceof Yapi) return;
		PlayerState durum = AbilityManager.durumVarsa(p, this);
		if (durum == null || durum.statlar == null) return;
		Veri v = durum.veri();
		var ps = durum.statlar.veri.pasif;
		v.yigin = Math.min((int) ps.d("yiginEnCok"), v.yigin + 1);
		v.yiginBitis = p.level().getGameTime() + Math.round(ps.d("yiginSure") * 20);
		pasifUygula(p, durum, v);
	}

	private void pasifUygula(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		var ps = durum.statlar.veri.pasif;
		long simdi = oyuncu.level().getGameTime();
		if (v.yigin <= 0) {
			durum.statlar.geciciKaldir("fa_pasif");
			return;
		}
		double sh = v.yigin * (ps.d("saldiriHizi") + ps.d("saldiriHiziAp") * durum.ap());
		durum.statlar.geciciEkle("saldiriHizi", "fa_pasif", sh, (int) Math.max(1, v.yiginBitis - simdi), simdi);
	}

	/** 5 yığında vuruş: hedefe ve zincirle 4 düşmana daha yıldırım. */
	private void yildirimZinciri(ServerPlayer oyuncu, PlayerState durum, LivingEntity ilk) {
		var ps = durum.statlar.veri.pasif;
		ServerLevel level = oyuncu.level();
		double h = LolVeri.seviyeArasi(ps.dizi("hasar").get(0).getAsDouble(), ps.dizi("hasar").get(1).getAsDouble(), durum.statlar.seviye)
				+ durum.bonusAd() * ps.d("bonusAdOrani") + durum.ap() * ps.d("apOrani");
		double r = LolVeri.blok(ps.d("zincirMenzil"));
		Set<LivingEntity> vurulan = new HashSet<>();
		LivingEntity simdiki = ilk;
		Vec3 onceki = oyuncu.position().add(0, 2.5, 0);
		for (int i = 0; i <= (int) ps.d("zincirSayi") && simdiki != null; i++) {
			vurulan.add(simdiki);
			Vec3 nokta = simdiki.position().add(0, simdiki.getBbHeight() * 0.6, 0);
			GorselEfekt.isin(level, STIL_FA_SIMSEK, onceki, nokta, 0.35, 6);
			Hasar.procHasar(oyuncu, simdiki, h, Hasar.Tur.BUYU);
			onceki = nokta;
			LivingEntity sonraki = null;
			double en = Double.MAX_VALUE;
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, simdiki.position(), r, 3)) {
				if (vurulan.contains(e)) continue;
				double d = e.distanceToSqr(simdiki);
				if (d < en) {
					en = d;
					sonraki = e;
				}
			}
			simdiki = sonraki;
		}
		level.playSound(null, ilk.getX(), ilk.getY(), ilk.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.4F, 1.6F);
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		if (qHazir(oyuncu, v)) {
			qBitir(oyuncu, durum, v);
			// 3B model: güçlenen vuruşun klibi aynı tick'teki pençenin yerine geçer (süre veriden)
			ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_CARPMA, 0);
			if (!(hedef instanceof Yapi) && hedef.isAlive()) {
				Hasar.procHasar(oyuncu, hedef, durum.d(GURULTU, "hasar") + durum.bonusAd() * durum.d(GURULTU, "bonusAdOrani"), Hasar.Tur.FIZIKSEL);
				KitleKontrol.sersemlet(hedef, durum.tick(GURULTU, "sersem"));
			}
			GorselEfekt.patlama(level, STIL_FA_YILDIRIM, hedef.position(), 1.2, 8);
			level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.8F, 1.2F);
		}
		if (v.yigin >= (int) durum.statlar.veri.pasif.d("yiginEnCok") && !(hedef instanceof Yapi) && hedef.isAlive()) {
			yildirimZinciri(oyuncu, durum, hedef);
		}
	}

	// --- 1: Gök Gürültüsü Darbesi ---------------------------------------------------------------------------------------

	private boolean gurultu(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		int sure = durum.tick(GURULTU, "sure");
		if (qHazir(oyuncu, v)) GorselEfekt.bitir(level, v.qGorsel, oyuncu.position());
		v.qBitis = level.getGameTime() + sure;
		v.qGorsel = GorselEfekt.varlik(level, STIL_FA_HUCUM, oyuncu, 1, sure);
		if (durum.statlar != null) durum.statlar.sonrakiSaldiri = 0;
		hizGuncelle(oyuncu, durum, v);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.POLAR_BEAR_WARNING, SoundSource.PLAYERS, 1.2F, 0.8F);
		return true;
	}

	private static boolean qHazir(ServerPlayer oyuncu, Veri v) {
		return v.qBitis > oyuncu.level().getGameTime();
	}

	private static void qBitir(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.qBitis > oyuncu.level().getGameTime()) GorselEfekt.bitir(oyuncu.level(), v.qGorsel, oyuncu.position());
		v.qBitis = 0;
		if (durum.statlar != null) durum.statlar.geciciKaldir("fa_q");
	}

	/** Hareket hızı: düşman şampiyona doğru giderken iki kat. */
	private void hizGuncelle(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (durum.statlar == null) return;
		long simdi = oyuncu.level().getGameTime();
		double oran = durum.d(GURULTU, "hareket");
		if (dusmanaYoneliyor(oyuncu, durum.blok(GURULTU, "yonelmeMenzil"))) oran *= 2;
		durum.statlar.geciciEkle("hareket", "fa_q", oran, (int) Math.max(1, v.qBitis - simdi), simdi);
	}

	private static boolean dusmanaYoneliyor(ServerPlayer oyuncu, double menzil) {
		Vec3 h = oyuncu.getDeltaMovement();
		Vec3 yon = new Vec3(h.x, 0, h.z);
		if (yon.lengthSqr() < 1.0E-4) {
			Vec3 b = oyuncu.getLookAngle();
			yon = new Vec3(b.x, 0, b.z);
		}
		if (yon.lengthSqr() < 1.0E-6) return false;
		yon = yon.normalize();
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), menzil, 4)) {
			if (!sampiyon(e) || !Hedefleme.gorunur(oyuncu, e)) continue;
			Vec3 f = new Vec3(e.getX() - oyuncu.getX(), 0, e.getZ() - oyuncu.getZ());
			if (f.lengthSqr() > 1.0E-4 && f.normalize().dot(yon) > 0.7) return true;
		}
		return false;
	}

	@Override
	public double ekSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		double ek = qHazir(oyuncu, v) ? durum.blok(GURULTU, "ekMenzil") : 0;
		return ek;
	}

	@Override
	public double azamiEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return ekSaldiriMenzili(oyuncu, durum, null);
	}

	// --- 2: Çılgın Pençe ------------------------------------------------------------------------------------------------

	private double penceMenzili(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		return durum.blok(PENCE, v.rBitis > oyuncu.level().getGameTime() ? "rMenzil" : "menzil");
	}

	private boolean pence(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.wKalan >= 0) return false;
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, penceMenzili(oyuncu, durum, v) + 1.2,
				e -> KitleKontrol.dusmanMi(oyuncu, e) && !(e instanceof Yapi));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_dusman_yok_genel"));
			return false;
		}
		v.wHedef = hedef;
		v.wKalan = Math.max(0, durum.tick(PENCE, "gecikme"));
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_ATTACK, SoundSource.PLAYERS, 1.0F, 1.1F);
		return true;
	}

	private void penceVur(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = v.wHedef;
		v.wHedef = null;
		ServerLevel level = oyuncu.level();
		// Hedef kaybolduysa (öldü, uzaklaştı) yetenek iptal: bekleme geri verilir (LoL; mana iadesi uygulanmadı)
		if (hedef == null || !hedef.isAlive() || hedef.distanceTo(oyuncu) > penceMenzili(oyuncu, durum, v) + 2.5) {
			durum.sayaclar[PENCE] = 0;
			return;
		}
		long simdi = level.getGameTime();
		double h = durum.d(PENCE, "hasar") + durum.ad() * durum.d(PENCE, "adOrani")
				+ (durum.statlar == null ? 0 : durum.statlar.bonusCan()) * durum.d(PENCE, "bonusCanOrani");
		Long yara = v.yarali.get(hedef);
		boolean yarali = yara != null && yara > simdi;
		if (yarali) h *= 1 + durum.d(PENCE, "yaraEk") + durum.d(PENCE, "yaraEkBonusAd") * durum.bonusAd();
		Hasar.yetenek(oyuncu, hedef, h, Hasar.Tur.FIZIKSEL);
		OtomatikSaldiri.yetenekIsabeti(oyuncu, hedef, 1.0, null);
		if (yarali && durum.statlar != null) {
			double eksik = Math.max(0, durum.statlar.maxCan() - Hasar.lolCan(oyuncu, oyuncu.getHealth()));
			double iyilesme = durum.d(PENCE, "iyilesme") + durum.d(PENCE, "eksikCanOrani") * eksik;
			if (!sampiyon(hedef) && !com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.canavarMi(hedef)) iyilesme *= durum.d(PENCE, "minyonIyilesme");
			Destek.iyilestir(oyuncu, (float) iyilesme);
		}
		int yaraSure = durum.tick(PENCE, "yaraSure");
		v.yarali.put(hedef, simdi + yaraSure);
		GorselEfekt.patlama(level, STIL_FA_PENCE, hedef.position().add(0, hedef.getBbHeight() * 0.6, 0), yarali ? 1.5 : 1.1, 8);
		if (hedef.isAlive()) GorselEfekt.varlik(level, STIL_FA_YARA, hedef, 1, yaraSure);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 0.7F);
	}

	// --- 3: Gök Yaran ---------------------------------------------------------------------------------------------------

	private boolean gok(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.eKalan >= 0) return false;
		Vec3 nokta = Hedefleme.yereNisan(oyuncu, durum.blok(GOK, "menzil"));
		if (nokta == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_yer_yok"));
			return false;
		}
		ServerLevel level = oyuncu.level();
		v.eNokta = nokta;
		v.eKalan = Math.max(0, durum.tick(GOK, "gecikme"));
		GorselEfekt.yer(level, STIL_FA_UYARI, nokta, durum.blok(GOK, "yaricap"), v.eKalan);
		level.playSound(null, nokta.x, nokta.y, nokta.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 0.6F);
		return true;
	}

	private void gokDustu(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 m = v.eNokta;
		double r = durum.blok(GOK, "yaricap");
		double temel = durum.d(GOK, "hasar") + durum.ap() * durum.d(GOK, "apOrani");
		double sinir = durum.d(GOK, "sinir") + durum.ap() * durum.d(GOK, "sinirApOrani");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, m, r, 4)) {
			double h = temel + durum.d(GOK, "canOrani") * Hasar.lolCan(e);
			if (!sampiyon(e)) h = Math.min(h, sinir);
			Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU);
			KitleKontrol.yavaslat(e, durum.tick(GOK, "yavasSure"), durum.d(GOK, "yavas"));
		}
		double dx = oyuncu.getX() - m.x, dz = oyuncu.getZ() - m.z;
		if (Math.sqrt(dx * dx + dz * dz) <= r && Math.abs(oyuncu.getY() - m.y) < 4 && durum.statlar != null) {
			double kalkan = durum.d(GOK, "kalkanCanOrani") * durum.statlar.maxCan() + durum.d(GOK, "kalkanApOrani") * durum.ap();
			Destek.kalkan(oyuncu, (float) kalkan, durum.tick(GOK, "kalkanSure"), KALKAN_ANAHTAR);
		}
		GorselEfekt.patlama(level, STIL_FA_YILDIRIM, m, r, 14);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.2F, 1.2F);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.5F, 0.9F);
	}

	// --- 4: Fırtına Getiren ---------------------------------------------------------------------------------------------

	private boolean firtina(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.sicriyor) return false;
		Vec3 nokta = Hedefleme.yereNisan(oyuncu, durum.blok(FIRTINA, "menzil"));
		if (nokta == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_yer_yok"));
			return false;
		}
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		// Dönüşüm: can, menzil, boy
		int sure = durum.tick(FIRTINA, "sure");
		Destek.azamiCanEkle(oyuncu, durum.d(FIRTINA, "bonusCan"), sure, "fa_r_can");
		if (durum.statlar != null) durum.statlar.geciciEkle("menzil", "fa_r", durum.d(FIRTINA, "ekMenzil"), sure, simdi);
		GeciciOznitelik.ekle(oyuncu, Attributes.SCALE, BOY, durum.d(FIRTINA, "boyut"), AttributeModifier.Operation.ADD_MULTIPLIED_BASE, sure);
		if (v.rBitis > simdi) GorselEfekt.bitir(level, v.rGorsel, oyuncu.position());
		v.rBitis = simdi + sure;
		v.rGorsel = GorselEfekt.varlik(level, STIL_FA_DONUSUM, oyuncu, 1, sure);
		// Sıçrama: mesafeden bağımsız 1 sn
		int sicrama = Math.max(2, durum.tick(FIRTINA, "sicramaSure"));
		double hiz = Math.max(0.2, oyuncu.position().distanceTo(nokta) / sicrama);
		v.sicriyor = true;
		v.inis = simdi + sicrama + 2;
		Hareket.atil(oyuncu, nokta, hiz, sicrama + 14, x -> indi(oyuncu, durum, v), null);
		Hareket.hizVer(oyuncu, oyuncu.getDeltaMovement().add(0, 0.9, 0));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.POLAR_BEAR_WARNING, SoundSource.PLAYERS, 2.0F, 0.5F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.8F, 1.4F);
		return true;
	}

	private void indi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.sicriyor = false;
		if (!oyuncu.isAlive()) return;
		ServerLevel level = oyuncu.level();
		Vec3 m = oyuncu.position();
		double h = durum.d(FIRTINA, "hasar") + durum.bonusAd() * durum.d(FIRTINA, "bonusAdOrani") + durum.ap() * durum.d(FIRTINA, "apOrani");
		double r = durum.blok(FIRTINA, "yaricap");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, m, r, 4)) {
			Hasar.yetenek(oyuncu, e, h, Hasar.Tur.FIZIKSEL);
			KitleKontrol.yavaslatAzalan(e, durum.tick(FIRTINA, "yavasSure"), durum.d(FIRTINA, "yavas"));
		}
		for (Kule k : KuleKapatma.alanda(oyuncu, m, durum.blok(FIRTINA, "kuleYaricap"), durum.tick(FIRTINA, "kuleSure"))) {
			KuleKapatma.hasarVer(oyuncu, k, h, Hasar.Tur.FIZIKSEL);
		}
		GorselEfekt.patlama(level, STIL_FA_INIS, m, r, 14);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 2.0F, 0.7F);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8F, 0.8F);
	}

	// --- Tick -----------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		v.sonTick = simdi;
		if (v.yigin > 0 && simdi >= v.yiginBitis) {
			v.yigin = 0;
			pasifUygula(oyuncu, durum, v);
		}
		if (qHazir(oyuncu, v)) {
			// Köklenen ya da dönüştürülen için etki biter (LoL; beklemenin sıfırlanması uygulanmadı)
			if (KitleKontrol.kokluMu(oyuncu) || KitleKontrol.donustuMu(oyuncu)) qBitir(oyuncu, durum, v);
			else if (simdi % 5 == 0) hizGuncelle(oyuncu, durum, v);
		}
		v.yarali.values().removeIf(t -> t <= simdi);
		v.yarali.keySet().removeIf(e -> !e.isAlive());
		if (v.wKalan >= 0 && v.wKalan-- == 0) penceVur(oyuncu, durum, v);
		if (v.eKalan >= 0) {
			if (v.eKalan == durum.tick(GOK, "gecikme") - 20) {
				EkGorus.alan(Takimlar.takimi(oyuncu), v.eNokta.add(0, 1.6, 0), durum.blok(GOK, "yaricap"), Mac.oyunSuresi() + durum.tick(GOK, "gorusSure"), false);
			}
			if (v.eKalan-- == 0) gokDustu(oyuncu, durum, v);
		}
		// Sıçrama 1 sn sürer: varışta (ya da engele takılırsa süre dolunca) iner
		if (v.sicriyor && (!Hareket.atiliyorMu(oyuncu) || simdi >= v.inis)) {
			Hareket.durdur(oyuncu);
			indi(oyuncu, durum, v);
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		ServerLevel level = oyuncu.level();
		qBitir(oyuncu, durum, v);
		if (v.rBitis > level.getGameTime()) GorselEfekt.bitir(level, v.rGorsel, oyuncu.position());
		v.rBitis = 0;
		v.wKalan = -1;
		v.eKalan = -1;
		v.sicriyor = false;
		GeciciOznitelik.kaldir(oyuncu, Attributes.SCALE, BOY);
		if (durum.statlar != null) {
			for (String k : new String[] {"fa_pasif", "fa_q", "fa_r", "fa_r_can"}) durum.statlar.geciciKaldir(k);
		}
	}

	/** Ölünce yarıda kalan sıçrama ve bekleyen gecikmeli vuruşlar biter (yoksa dirilince üste inip vururdu). */
	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		v.sicriyor = false;
		v.wKalan = -1;
		v.eKalan = -1;
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.yigin;
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		int[] s = new int[4];
		s[GURULTU] = (int) Math.max(0, v.qBitis - v.sonTick);
		s[FIRTINA] = (int) Math.max(0, v.rBitis - v.sonTick);
		return s;
	}

	// --- Testler için ---------------------------------------------------------------------------------------------------

	public static int yigin(PlayerState durum) {
		Veri v = durum.veri();
		return v.yigin;
	}

	public static boolean yaraliMi(PlayerState durum, LivingEntity e) {
		Veri v = durum.veri();
		Long t = v.yarali.get(e);
		return t != null && t > v.sonTick;
	}

	public static boolean sicriyor(PlayerState durum) {
		Veri v = durum.veri();
		return v.sicriyor;
	}
}
