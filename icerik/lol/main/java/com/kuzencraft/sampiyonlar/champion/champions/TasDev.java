package com.kuzencraft.sampiyonlar.champion.champions;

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
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Taş Dev: kayadan bir tank. Kalkanı kendiliğinden dolar, ultisiyle bir takımı havaya uçurur.
 * <ul>
 *   <li>Pasif – Granit Kalkan: 10 sn hasar almazsan 1,5 kalplik taş kalkan oluşur.</li>
 *   <li>1 – Sismik Parça: nişan aldığın düşmana kaya fırlatır; hasar verir ve hızını çalar.</li>
 *   <li>2 – Gök Gürültüsü: 5 sn boyunca vuruşların ek hasar verir ve hedefin çevresine yayılır.</li>
 *   <li>3 – Yer Darbesi: yere vurur; çevredeki düşmanlara hasar, yavaşlatma ve saldırı hızı düşüşü.</li>
 *   <li>4 – Durdurulamaz Güç: hedef noktaya atılır; çarptığı yerdeki düşmanlar hasar alıp havaya fırlar.</li>
 * </ul>
 */
@KayitSirasi(11)
@StilAraligi(1100)
public class TasDev extends Champion {
	// Görsel stiller (1100-1199; çizimleri istemcide client/efekt/stil/TasDevEfektleri)
	// Taş Dev (kahverengi kaya, turuncu lav çatlakları)
	public static final int STIL_TD_PARCA = 1101;       // dönen kaya parçası (takip eden)
	public static final int STIL_TD_KALKAN = 1102;      // granit kalkan: gövdeyi saran taş halka (varlık)
	public static final int STIL_TD_GOK = 1103;         // gök gürültüsü: yumrukta turuncu şok (varlık)
	public static final int STIL_TD_SOK = 1104;         // yumruk şok dalgası (patlama)
	public static final int STIL_TD_DARBE = 1105;       // yer darbesi: çatlak + toz halkası (yer)
	public static final int STIL_TD_HUCUM = 1106;       // ulti atılma izi: kaya tozu (patlama)
	public static final int STIL_TD_CARPMA = 1107;      // ulti çarpması: dev kaya halkası + lav (patlama)
	public static final int STIL_TD_HIZ = 1108;         // çalınan hız: ayakta turuncu çizgiler (varlık)

	/**
	 * 3B model görünüş bayrağı ({@link com.kuzencraft.sampiyonlar.champion.ModelBayraklari}): taş kalkan (pasif) varken
	 * göğüste ve ön kollarda kaya kabuk belirir (istemcide TasDevModeli).
	 */
	public static final int BAYRAK_KABUK = 0;

	private static final int PARCA = 0, GOK = 1, DARBE = 2, GUC = 3;

	// Sayılar LoL verisinden (data/sampiyonlar/lol_degerleri.json)
	/** Gök Gürültüsü konisinin yarım açısı: LoL verisinde/wikide açı yok, yalnız menzil (400); şekil ayarı. */
	private static final double KONI_YARIM_ACI = Math.toRadians(45);

	public TasDev() {
		super("tas_dev", "Malphite");
	}

	static final class Veri {
		int sonHasarTick = -10000;
		int gokSure;
		boolean gokIlk;
	}

	private static double hasar(PlayerState durum, int slot) {
		return durum.d(slot, "hasar") + durum.ap() * durum.d(slot, "apOrani") + zirh(durum) * durum.d(slot, "zirhOrani");
	}

	private static double zirh(PlayerState durum) {
		return durum.statlar == null ? 0 : durum.statlar.zirh();
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Sismik Parça", "Gök Gürültüsü", "Yer Darbesi", "Durdurulamaz Güç"};
	}

	@Override
	public String rol() {
		return "Tank · Öncü";
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Kaya fırlatırsın: 70-270 (+%60 YG) büyü hasarı, 3 sn %20-40 yavaşlatma; o kadar hızlanırsın. (8 sn)",
				"Pasif: zırhın %10-30 artar (Ana Kaya Derisi varken 3 katı). Aktif: sonraki vuruş +50 menzilli, +30-70 (+%20 YG +%15 zırh); 5 sn vuruşların önündeki koniye 15-55 yayar. Canavarlara %180. (10-8 sn)",
				"Yer darbesi: 60-200 (+%60 YG +%40 zırh) büyü hasarı ve 3 sn %30-50 saldırı hızı düşüşü. (7 sn)",
				"Durdurulamaz atılış: 200-400 (+%90 YG) büyü hasarı ve 1,5 sn havaya kaldırma. (130-100 sn)",
		};
	}

	@Override
	public String[] pasif() {
		return new String[] {"Granit Kalkan", "8/7/6 sn hasar almazsan en yüksek canının %10'u kadar taş kalkan oluşur."};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case PARCA -> Nisan.hedef(lolBlok(0, "menzil"));
			case DARBE -> Nisan.cevre(lolBlok(2, "yaricap"));
			case GUC -> Nisan.alan(lolBlok(3, "menzil"), lolBlok(3, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case PARCA -> 8 * 20;
			case GOK -> 12 * 20;
			case DARBE -> 7 * 20;
			case GUC -> 70 * 20;
			default -> 0;
		};
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). R atılma (wiki Malphite: Grounded Disabled). */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == GUC;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case PARCA -> sismikParca(oyuncu, durum);
			case GOK -> gokGurultusu(oyuncu, durum, v);
			case DARBE -> yerDarbesi(oyuncu, durum);
			case GUC -> durdurulamazGuc(oyuncu, durum);
			default -> false;
		};
	}

	// --- 1: Sismik Parça -----------------------------------------------------------------------

	private boolean sismikParca(ServerPlayer oyuncu, PlayerState durum) {
		double menzil = durum.blok(PARCA, "menzil");
		LivingEntity h = Hedefleme.nisanAlinan(oyuncu, menzil);
		double hasar = hasar(durum, PARCA), yavas = durum.d(PARCA, "yavaslatma");
		int sure = durum.tick(PARCA, "yavasSure");
		if (h == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.tas_dev.sismik_nisan"));
			return false;
		}
		ServerLevel level = oyuncu.level();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0).add(oyuncu.getLookAngle().scale(0.6));
		double hiz = com.kuzencraft.sampiyonlar.stat.LolVeri.blok(durum.d(PARCA, "hiz")) / 20;
		// menzil + 6: takip eden mermi hedef kaçarken yolda sönmesin (Minecraft payı)
		Mermi.firlat(new Mermi(oyuncu, bas, h.getBoundingBox().getCenter().subtract(bas), hiz, menzil + 6)
				.takip(h)
				.gorsel(STIL_TD_PARCA, 0.6F)
				.isabet((x, m) -> {
					AbilityManager.ekHasar(oyuncu, x, hasar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
					KitleKontrol.yavaslat(x, sure, yavas);
					// Hedefin kaybettiği hız kadar hızlanırsın
					if (durum.statlar != null) durum.statlar.geciciEkle("hareket", "sismik", yavas, sure, level.getGameTime());
					GorselEfekt.varlik(level, STIL_TD_HIZ, oyuncu, 0.8, sure);
					level.playSound(null, x.getX(), x.getY(), x.getZ(), SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 1.5F, 0.6F);
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.DRIPSTONE_BLOCK_BREAK, SoundSource.PLAYERS, 1.2F, 0.6F);
		return true;
	}

	// --- 2: Gök Gürültüsü ----------------------------------------------------------------------

	private boolean gokGurultusu(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.gokSure = durum.tick(GOK, "sure");
		v.gokIlk = true;
		GorselEfekt.varlik(oyuncu.level(), STIL_TD_GOK, oyuncu, 0.9, v.gokSure);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.4F, 1.6F);
		return true;
	}

	@Override
	public void vurdu(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, DamageSource kaynak, float hasar) {
		Veri v = durum.veri();
		if (v.gokSure <= 0) return;
		ServerLevel level = oyuncu.level();
		var fiz = com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL;
		if (v.gokIlk) {
			// Güçlendirilmiş ilk vuruş: 30-70 (+%20 YG) (+%15 zırh) fiziksel
			v.gokIlk = false;
			AbilityManager.ekHasar(oyuncu, hedef, hasar(durum, GOK) * canavarCarpani(durum, hedef), fiz);
		}
		// Koni: 15-55 (+%30 YG) (+%15 zırh) fiziksel; Taş Dev'den hedef yönünde 400 birimlik koni (hedef dahil)
		double koni = durum.d(GOK, "koniHasar") + durum.ap() * durum.d(GOK, "koniApOrani") + zirh(durum) * durum.d(GOK, "koniZirhOrani");
		double koniMenzil = durum.blok(GOK, "koniMenzil");
		Vec3 o = oyuncu.position();
		Vec3 yon = new Vec3(hedef.getX() - o.x, 0, hedef.getZ() - o.z);
		yon = yon.lengthSqr() < 1e-4 ? new Vec3(oyuncu.getLookAngle().x, 0, oyuncu.getLookAngle().z).normalize() : yon.normalize();
		double cosSinir = Math.cos(KONI_YARIM_ACI);
		for (LivingEntity h : KitleKontrol.alandakiDusmanlar(oyuncu, o, koniMenzil, 2)) {
			Vec3 f = new Vec3(h.getX() - o.x, 0, h.getZ() - o.z);
			if (h != hedef && (f.lengthSqr() < 1e-4 || f.normalize().dot(yon) < cosSinir)) continue;
			AbilityManager.ekHasar(oyuncu, h, koni * canavarCarpani(durum, h), fiz);
		}
		GorselEfekt.patlama(level, STIL_TD_SOK, hedef.position().add(0, hedef.getBbHeight() * 0.5, 0), 2.5, 8);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.5F, 1.6F);
	}

	/** LoL: Gök Gürültüsü canavarlara %180 hasar verir. */
	private static double canavarCarpani(PlayerState durum, LivingEntity h) {
		return com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.canavarMi(h) ? durum.d(GOK, "canavarCarpani") : 1;
	}

	/** LoL: güçlendirilmiş ilk vuruş +50 menzilli. */
	@Override
	public double ekSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		return azamiEkSaldiriMenzili(oyuncu, durum);
	}

	@Override
	public double surekliEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return azamiEkSaldiriMenzili(oyuncu, durum);
	}

	@Override
	public double azamiEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.gokSure > 0 && v.gokIlk ? durum.blok(GOK, "ekMenzil") : 0;
	}

	// --- 3: Yer Darbesi ------------------------------------------------------------------------

	private boolean yerDarbesi(ServerPlayer oyuncu, PlayerState durum) {
		ServerLevel level = oyuncu.level();
		Vec3 m = oyuncu.position();
		double r = durum.blok(DARBE, "yaricap");
		double hasar = hasar(durum, DARBE), yavaslik = durum.d(DARBE, "saldiriYavasligi");
		int sure = durum.tick(DARBE, "sure");
		GorselEfekt.yer(level, STIL_TD_DARBE, m, r, 25);
		for (LivingEntity h : KitleKontrol.alandakiDusmanlar(oyuncu, m, r, 2.5)) {
			AbilityManager.ekHasar(oyuncu, h, hasar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
			// Saldırı hızı düşüşü: şampiyonlarda istatistik, yaratıklarda yorgunluk
			var hs = com.kuzencraft.sampiyonlar.stat.Hasar.statlar(h);
			if (hs != null) hs.geciciEkle("saldiriHizi", "yer_darbesi", -yavaslik, sure, level.getGameTime());
			h.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, sure, 1, false, true, true));
		}
		level.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.0F, 0.6F);
		return true;
	}

	// --- 4: Durdurulamaz Güç -------------------------------------------------------------------

	private boolean durdurulamazGuc(ServerPlayer oyuncu, PlayerState durum) {
		Vec3 m = Hedefleme.yereNisan(oyuncu, durum.blok(GUC, "menzil"));
		double r = durum.blok(GUC, "yaricap");
		if (m == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yere_nisan", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, 3)));
			return false;
		}
		ServerLevel level = oyuncu.level();
		KitleKontrol.arindir(oyuncu);
		GorselEfekt.yer(level, STIL_TD_DARBE, m, r, 12);
		// LoL: atılma hızı 1500 + hareket hızının %100'ü (birim/sn)
		double hareket = durum.statlar == null ? 0 : durum.statlar.hareketHizi();
		double hiz = com.kuzencraft.sampiyonlar.stat.LolVeri.blok(durum.d(GUC, "hiz") + hareket) / 20;
		// Wiki Malphite: "The dash cannot be deterred by crowd control" (Counters: Knockdown Not Interrupted): atılma boyunca
		// durdurulamaz, Sarsılmaz Duruş gibi kesiciler durdurmaz (AtilmaEngeli)
		com.kuzencraft.sampiyonlar.champion.Durdurulamaz.ver(oyuncu, 21);
		boolean basladi = Hareket.atil(oyuncu, m, hiz, 20, varan -> {
			com.kuzencraft.sampiyonlar.champion.Durdurulamaz.kaldir(oyuncu);
			carp(oyuncu, durum, oyuncu.position(), r);
		}, p -> GorselEfekt.patlama(level, STIL_TD_HUCUM, p.add(0, 1, 0), 1.3, 10));
		if (basladi) Hareket.kesilince(oyuncu, sebep -> {
			com.kuzencraft.sampiyonlar.champion.Durdurulamaz.kaldir(oyuncu);
			// Wiki: "If Malphite dies during his dash, the ability cancels"; durdurulup kaldığı yerde ise ("he halts and the
			// ability instead affects enemies at the stopped location") etki orada olur. Süre dolup varamamak (duvar) da durmaktır.
			if (sebep == Hareket.Kesilme.SURE || sebep == Hareket.Kesilme.DURDURMA) carp(oyuncu, durum, oyuncu.position(), r);
		});
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1.5F, 0.8F);
		return true;
	}

	private void carp(ServerPlayer oyuncu, PlayerState durum, Vec3 m, double r) {
		ServerLevel level = oyuncu.level();
		GorselEfekt.patlama(level, STIL_TD_CARPMA, m, r, 18);
		GorselEfekt.yer(level, STIL_TD_DARBE, m, r * 1.2, 40);
		double hasar = hasar(durum, GUC);
		int havada = durum.tick(GUC, "havada");
		for (LivingEntity h : KitleKontrol.alandakiDusmanlar(oyuncu, m, r, 3)) {
			AbilityManager.ekHasar(oyuncu, h, hasar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
			KitleKontrol.havayaKaldir(h, havada, 1.5); // 1,5: fırlatma yüksekliği (blok, görsel)
		}
		level.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.0F, 0.5F);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.5F, 0.5F);
	}

	// --- Pasif ve tick --------------------------------------------------------------------------

	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (hedef instanceof ServerPlayer p) {
			PlayerState s = AbilityManager.durumVarsa(p, this);
			if (s != null) ((Veri) s.veri()).sonHasarTick = p.tickCount;
		}
	}

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (v.gokSure > 0) v.gokSure--;
		int sv = durum.statlar == null ? 18 : durum.statlar.seviye;
		var pasif = com.kuzencraft.sampiyonlar.stat.LolVeri.get(id()).pasif;
		int gecikme = granitGecikmesi(durum);
		boolean kalkanVar = oyuncu.getAbsorptionAmount() >= 0.1F;
		com.kuzencraft.sampiyonlar.champion.ModelBayraklari.ayarla(oyuncu, BAYRAK_KABUK, kalkanVar);
		// Gök Gürültüsü pasifi: zırh %10-30 (Granit Kalkan varken 3 katı)
		if (durum.statlar != null) {
			double yuzde = durum.statlar.derece[GOK] > 0 ? durum.d(GOK, "zirhYuzdesi") * (kalkanVar ? durum.d(GOK, "kalkanCarpani") : 1) : 0;
			durum.statlar.kaliciAyarla("zirh", "gok", durum.statlar.veri.stat("zirh", sv) * yuzde);
		}
		if (oyuncu.tickCount - v.sonHasarTick > gecikme && !kalkanVar && oyuncu.tickCount % 10 == 0) {
			// LoL en yüksek canı (öznitelik seçimin ilk tick'inde henüz vanilla 20 olabiliyor → 2 canlık kalkan hatası)
			float enYuksek = durum.statlar != null ? (float) durum.statlar.maxCan() : oyuncu.getMaxHealth();
			// LoL: kalkan kırılana dek sürer; 30 sn sonra düşse de hasar alınmadıysa hemen yeniden oluşur (Minecraft kalkan süresi)
			Destek.kalkan(oyuncu, enYuksek * (float) pasif.d("canYuzdesi"), (int) Math.round(pasif.d("mcKalkanSure") * 20));
			GorselEfekt.varlik(oyuncu.level(), STIL_TD_KALKAN, oyuncu, 0.9, 40);
			oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.STONE_PLACE, SoundSource.PLAYERS, 1.0F, 0.6F);
		}
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, v.gokSure, 0, 0};
	}

	/** Granit Kalkan'ın yeniden oluşma gecikmesi (tick): "beklemeSeviye" eşiklerine göre (1-6: 8 sn, 7-12: 7 sn, 13-18: 6 sn). */
	private int granitGecikmesi(PlayerState durum) {
		int sv = durum.statlar == null ? 18 : durum.statlar.seviye;
		var pasif = com.kuzencraft.sampiyonlar.stat.LolVeri.get(id()).pasif;
		int kademe = 0;
		for (var e : pasif.dizi("beklemeSeviye")) {
			if (sv >= e.getAsInt()) kademe++;
		}
		return (int) Math.round(pasif.d("bekleme", kademe) * 20);
	}

	/** Pasif yuvasının beklemesi (Ar-Ge 23 A17): {kalan, toplam} tick. */
	@Override
	public int[] pasifBeklemesi(ServerPlayer oyuncu, PlayerState durum) {
		// Granit Kalkan: kalkan yokken yeniden oluşmasına kalan (hasar almadan geçmesi gereken süre)
		if (!(durum.veri instanceof Veri v) || oyuncu.getAbsorptionAmount() >= 0.1F) return PASIF_BEKLEMESIZ;
		int gecikme = granitGecikmesi(durum);
		return kalanBekleme(v.sonHasarTick + gecikme, oyuncu.tickCount, gecikme);
	}
}
