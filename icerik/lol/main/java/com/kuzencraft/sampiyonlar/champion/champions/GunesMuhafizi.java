package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.Gorsel;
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
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Güneş Muhafızı: öne atılıp düşmanı kilitleyen, takımına alan açan zırhlı savaşçı.
 * <ul>
 *   <li>Pasif – Güneş Işığı: yetenekleri düşmanı 2,5 sn işaretler. BAŞKA biri (takım arkadaşı, evcil hayvan) işaretli
 *       hedefe vurursa işaret patlar ve ek hasar verir.</li>
 *   <li>1 – Şafak Kalkanı: sonraki yakın dövüş vuruşu ek hasar verir ve 1 sn sersemletir.</li>
 *   <li>2 – Tutulma: 3 sn hasar direnci; sonunda patlar. Birine çarparsa direnç 3 sn daha sürer.</li>
 *   <li>3 – Zirve Kılıcı: önüne bir güneş kılıcı fırlatır; çarptığı son düşmana atılır ve onu kökler.</li>
 *   <li>4 – Güneş Patlaması: baktığın yere kısa bir gecikmeyle güneş ışını düşer. Merkezdekiler sersemler,
 *       çevredekiler %80 yavaşlar.</li>
 * </ul>
 */
@KayitSirasi(2)
@StilAraligi(300)
public class GunesMuhafizi extends Champion {
	// Görsel stiller (300-399; çizimleri istemcide client/efekt/stil/GunesMuhafiziEfektleri)
	// Güneş Muhafızı (altın / turuncu / mavi)
	public static final int STIL_GM_KALKAN = 301;       // güçlü vuruş hazır: ayakta dönen güneş
	public static final int STIL_GM_ALTIN_PATLAMA = 302;
	public static final int STIL_GM_TUTULMA = 303;      // etrafında altın güneş tacı
	public static final int STIL_GM_TUTULMA_PATLAMA = 304;
	public static final int STIL_GM_KILIC = 305;        // uçan ince altın kılıç
	public static final int STIL_GM_UYARI = 306;        // güneş patlaması uyarı halkaları
	public static final int STIL_GM_SUTUN = 307;        // gökten inen altın-beyaz sütun
	public static final int STIL_GM_SOK = 308;          // mavi-mor şok halkası
	public static final int STIL_GM_YAVAS = 309;        // soluk mavi yavaşlatma alanı

	private static final int KALKAN = 0, TUTULMA = 1, ZIRVE = 2, PATLAMA = 3;
	/** 3B model: Şafak Kalkanı'nın güçlenen vuruşunun klibi (kalkan darbesi; {@code ModelAnimasyon.OZEL + n}, istemcide GunesMuhafiziModeli). */
	public static final int ANIM_KALKAN_DARBESI = 0;

	private static final DustParticleOptions ALTIN = new DustParticleOptions(0xFFD54A, 1.4F);
	private static final DustParticleOptions ALTIN_KUCUK = new DustParticleOptions(0xFFE9A0, 0.8F);
	private static final ColorParticleOption PARILTI = ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFF2C0);

	// Sayılar LoL verisinden (data/sampiyonlar/lol_degerleri.json)
	/** Zirve Kılıcı atılma hızı (blok/tick) ve en uzun süresi (tick): LoL'de yayımlanmış değer yok. */

	/** Zirve Kılıcı mermi hızı, blok/tick (json "hiz": LoL birim/sn). */
	private static double zirveHiz(PlayerState durum) {
		return com.kuzencraft.sampiyonlar.stat.LolVeri.blok(durum.d(ZIRVE, "hiz")) / 20;
	}

	private static double hasar(PlayerState durum, int slot) {
		return durum.d(slot, "hasar") + durum.ap() * durum.d(slot, "apOrani");
	}

	/** Pasif işaretleri: hedef → (işaretleyen, kalan süre). Tüm Güneş Muhafızları için ortak. */
	private static final Map<LivingEntity, Isaret> ISARETLER = new HashMap<>();

	private record Isaret(UUID sahip, int[] kalan) {}

	@Override
	public void macTemizligi(List<ServerPlayer> oyuncular) {
		ISARETLER.clear();
	}

	public GunesMuhafizi() {
		super("gunes_muhafizi", "Güneş Muhafızı");
		ServerTickEvents.END_SERVER_TICK.register(server -> isaretTick());
	}

	static final class Veri {
		int kalkanSure;
		int tutulmaSure;
		boolean tutulmaUzadi;
		// Bekleyen güneş patlamaları
		final List<Patlama> patlamalar = new ArrayList<>();
	}

	record Patlama(Vec3 merkez, int[] kalan) {}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Gün Doğumu Darbesi", "Güneş Siperi", "Güneş Yolu Hamlesi", "Düşen Güneş"};
	}

	@Override
	public String rol() {
		return "Tank · Öncü";
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Sonraki saldırın +10-110 (+%30 YG) büyü hasarı verir ve 1 sn sersemletir. (5 sn)",
				"3 sn +20-50 (+%20 bonus) zırh ve büyü direnci; her hasar 8-24 azalır (en çok yarısı). Sonunda patlar: 55-175 (+%40 YG); isabet ederse koruma 3 sn uzar. (14-10 sn)",
				"Güneş kılıcı: 50-210 (+%40 YG); vurduğu son şampiyona atılıp 0,5 sn köklersin. (12-6 sn)",
				"Güneş ışını: 150-300 (+%80 YG); merkez 1,75 sn sersemler, çevre %80 yavaşlar. (90-60 sn)",
		};
	}

	@Override
	public String[] pasif() {
		return new String[] {"Güneş Damgası",
				"Yeteneklerin düşmanı 2,5 sn işaretler. Bir takım arkadaşın işaretli hedefe vurursa işaret patlar: 32-151 (seviyene göre) büyü hasarı."};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case 1 -> Nisan.cevre(lolBlok(1, "yaricap"));
			case 2 -> Nisan.cizgi(lolBlok(2, "menzil"), lolBlok(2, "genislik"));
			case 3 -> Nisan.alan(lolBlok(3, "menzil"), lolBlok(3, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case KALKAN -> 5 * 20;
			case TUTULMA -> 12 * 20;
			case ZIRVE -> 9 * 20;
			case PATLAMA -> 60 * 20;
			default -> 0;
		};
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). E isabette atılma (wiki Güneş Muhafızı: Grounded Disabled). */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == ZIRVE;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case KALKAN -> safakKalkani(oyuncu, durum, v);
			case TUTULMA -> tutulma(oyuncu, durum, v);
			case ZIRVE -> zirveKilici(oyuncu, durum, v);
			case PATLAMA -> gunesPatlamasi(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Pasif: Güneş Işığı ---------------------------------------------------------

	private static void isaretle(ServerPlayer oyuncu, LivingEntity hedef) {
		if (!hedef.isAlive()) return;
		int sure = (int) Math.round(com.kuzencraft.sampiyonlar.stat.LolVeri.get("gunes_muhafizi").pasif.d("sure") * 20);
		ISARETLER.put(hedef, new Isaret(oyuncu.getUUID(), new int[] {sure}));
	}

	private static void isaretTick() {
		Iterator<Map.Entry<LivingEntity, Isaret>> it = ISARETLER.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<LivingEntity, Isaret> en = it.next();
			LivingEntity h = en.getKey();
			if (!h.isAlive() || h.isRemoved() || --en.getValue().kalan()[0] <= 0) {
				it.remove();
				continue;
			}
			if (h.tickCount % 3 == 0 && h.level() instanceof ServerLevel level) {
				level.sendParticles(ALTIN_KUCUK, h.getX(), h.getY() + h.getBbHeight() + 0.4, h.getZ(), 2, 0.25, 0.05, 0.25, 0);
			}
		}
	}

	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		Isaret i = ISARETLER.get(hedef);
		if (i == null) return;
		Entity vuran = kaynak.getEntity();
		if (vuran == null || vuran.getUUID().equals(i.sahip())) return; // işaretleyenin kendisi patlatamaz
		if (!(hedef.level() instanceof ServerLevel level)) return;
		ServerPlayer isaretleyen = level.getServer().getPlayerList().getPlayer(i.sahip());
		// Takım varsa sadece takım arkadaşları (ve onların evcil hayvanları) patlatabilir
		if (isaretleyen != null && isaretleyen.getTeam() != null && !isaretleyen.isAlliedTo(vuran)) return;

		ISARETLER.remove(hedef);
		if (isaretleyen != null) {
			// LoL: 32-151 (Güneş Muhafızı'nın seviyesine göre) büyü hasarı (json pasif)
			PlayerState s = AbilityManager.durumVarsa(isaretleyen, this);
			int sv = s == null || s.statlar == null ? 18 : s.statlar.seviye;
			var p = com.kuzencraft.sampiyonlar.stat.LolVeri.get(id()).pasif;
			AbilityManager.ekHasar(isaretleyen, hedef, com.kuzencraft.sampiyonlar.stat.LolVeri.seviyeArasi(p.d("hasarSv1"), p.d("hasarSv18"), sv),
					com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
		}
		level.sendParticles(ParticleTypes.END_ROD, hedef.getX(), hedef.getY(0.5), hedef.getZ(), 20, 0.3, 0.5, 0.3, 0.12);
		level.sendParticles(ALTIN, hedef.getX(), hedef.getY(0.5), hedef.getZ(), 15, 0.4, 0.5, 0.4, 0);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5F, 0.7F);
	}

	// --- 1: Şafak Kalkanı ---------------------------------------------------------------

	private boolean safakKalkani(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.kalkanSure = durum.tick(KALKAN, "sure");
		ServerLevel level = oyuncu.level();
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8F, 1.6F);
		GorselEfekt.varlik(level, STIL_GM_KALKAN, oyuncu, 0.9, 60);
		return true;
	}

	@Override
	public void vurdu(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, DamageSource kaynak, float hasar) {
		Veri v = durum.veri();
		// Sadece yakın dövüş (doğrudan vuran oyuncunun kendisi) güçlendirilmiş vuruşu tetikler
		if (v.kalkanSure <= 0 || kaynak.getDirectEntity() != oyuncu) return;
		v.kalkanSure = 0;
		com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.yayinla(oyuncu, com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.OZEL + ANIM_KALKAN_DARBESI, 0);
		AbilityManager.ekHasar(oyuncu, hedef, hasar(durum, KALKAN), com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
		KitleKontrol.sersemlet(hedef, durum.tick(KALKAN, "sersem"));
		isaretle(oyuncu, hedef);
		ServerLevel level = oyuncu.level();
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 1.2F, 0.8F);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.5F, 1.8F);
		GorselEfekt.patlama(level, STIL_GM_ALTIN_PATLAMA, hedef.getBoundingBox().getCenter(), 1.6, 8);
	}

	// --- 2: Tutulma -----------------------------------------------------------------------

	/** Tutulma: +20-50 zırh ve büyü direnci (+ bonus zırhın / bonus büyü direncinin %20'si). */
	private static void tutulmaDirenci(ServerPlayer oyuncu, PlayerState durum, int sure) {
		if (durum.statlar == null) return;
		long simdi = oyuncu.level().getGameTime();
		// Kendi önceki Tutulma bonusu "bonus" sayılmasın (uzama anında)
		durum.statlar.geciciKaldir("tutulma");
		durum.statlar.geciciKaldir("tutulma_bd");
		double oran = durum.d(TUTULMA, "bonusDirencOrani");
		double bonusZirh = durum.statlar.bonusZirh(), bonusBd = durum.statlar.bonus("buyuDirenci");
		durum.statlar.geciciEkle("zirh", "tutulma", durum.d(TUTULMA, "zirh") + bonusZirh * oran, sure, simdi);
		durum.statlar.geciciEkle("buyuDirenci", "tutulma_bd", durum.d(TUTULMA, "buyuDirenci") + bonusBd * oran, sure, simdi);
		// LoL: her kaynaktan direnç öncesi 8-24 az hasar, bir hasarın en çok %50'si (Hasar.tumSabitAzalt)
		durum.statlar.geciciEkle("tumSabitAzaltma", "tutulma_az", durum.d(TUTULMA, "azaltma"), sure, simdi);
		durum.statlar.geciciEkle("tumSabitAzaltmaSinir", "tutulma_azs", durum.d(TUTULMA, "azaltmaEnFazla"), sure, simdi);
	}

	private boolean tutulma(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.tutulmaSure = durum.tick(TUTULMA, "sure");
		v.tutulmaUzadi = false;
		tutulmaDirenci(oyuncu, durum, v.tutulmaSure);
		GorselEfekt.varlik(oyuncu.level(), STIL_GM_TUTULMA, oyuncu, 1.3, v.tutulmaSure);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.4F);
		return true;
	}

	private void tutulmaPatla(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double r = durum.blok(TUTULMA, "yaricap");
		List<LivingEntity> hedefler = KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 2.5); // 2.5: dikey pay (MC)
		for (LivingEntity h : hedefler) {
			AbilityManager.ekHasar(oyuncu, h, hasar(durum, TUTULMA), com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
			isaretle(oyuncu, h);
		}
		GorselEfekt.patlama(level, STIL_GM_TUTULMA_PATLAMA, oyuncu.position(), r, 10);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6F, 1.6F);

		if (!hedefler.isEmpty() && !v.tutulmaUzadi) {
			v.tutulmaUzadi = true;
			v.tutulmaSure = durum.tick(TUTULMA, "sure");
			tutulmaDirenci(oyuncu, durum, v.tutulmaSure);
			GorselEfekt.varlik(level, STIL_GM_TUTULMA, oyuncu, 1.3, v.tutulmaSure);
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.gunes_muhafizi.tutulma"));
		}
	}

	// --- 3: Zirve Kılıcı --------------------------------------------------------------------

	/**
	 * LoL (wiki Güneş Muhafızı, Zenith Blade): kılıç yoldaki bütün düşmanlara hasar verir (minyonlardan geçer); en az bir şampiyona
	 * isabet ederse vurulan SON şampiyona atılır ve yalnız onu kökler. Yalnız minyon/canavar vurursa atılmaz.
	 * {@link Mermi} ile uçar: aşağı bakınca ya da basamakta toprağa gömülmez, zeminde kayar (eskiden kendi döngüsü ilk
	 * katı blokta duruyordu; minyona nişan alınca kılıç minyonun dibinde toprağa girip arkadaki şampiyona varmıyordu).
	 */
	private boolean zirveKilici(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Vec3 bakis = oyuncu.getLookAngle();
		double y = Math.max(-0.35, Math.min(0.35, bakis.y)); // aşağı yukarı çok sapmasın
		Vec3 yon = new Vec3(bakis.x, y, bakis.z).normalize();
		Vec3 bas = oyuncu.position().add(0, 1.0, 0);
		LivingEntity[] son = new LivingEntity[1];
		java.util.function.Consumer<Vec3> bitince = p -> zirveAtil(oyuncu, durum, son[0]);
		ServerLevel level = oyuncu.level();
		Mermi.firlat(new Mermi(oyuncu, bas, yon, zirveHiz(durum), durum.blok(ZIRVE, "menzil"))
				.genislik(durum.blok(ZIRVE, "genislik") / 2)
				.maksIsabet(Integer.MAX_VALUE)
				.gorsel(STIL_GM_KILIC, 1.0F)
				.iz(p -> {
					if (level.getRandom().nextInt(4) == 0) level.sendParticles(ALTIN_KUCUK, p.x, p.y, p.z, 1, 0.1, 0.1, 0.1, 0);
				})
				.isabet((h, m) -> {
					AbilityManager.ekHasar(oyuncu, h, hasar(durum, ZIRVE), com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
					isaretle(oyuncu, h);
					// LoL: yalnızca vurduğu son ŞAMPİYONA atılır (minyon, canavar sayılmaz)
					if (com.kuzencraft.sampiyonlar.champion.Katilim.sampiyonMu(h)) son[0] = h;
					level.sendParticles(ParticleTypes.SWEEP_ATTACK, h.getX(), h.getY(0.5), h.getZ(), 1, 0, 0, 0, 0);
				})
				.bitince(bitince)
				.engellenince(bitince)); // rüzgar duvarı kılıcı durdurur; duvardan önce vurduğu şampiyona yine atılır
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.7F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.25F, 2.0F);
		return true;
	}

	private void zirveAtil(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		if (hedef == null || !hedef.isAlive() || oyuncu.isRemoved() || !oyuncu.isAlive()) return;
		ServerLevel level = oyuncu.level();
		int atilmaTick = durum.tick(ZIRVE, "mcAtilmaSure");
		KitleKontrol.kokle(hedef, atilmaTick + durum.tick(ZIRVE, "kok")); // atılma süresince + 0,5 sn
		Hareket.atil(oyuncu, hedef, durum.d(ZIRVE, "mcAtilmaHizi"), atilmaTick, kim -> {
			ServerLevel l = oyuncu.level();
			l.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.PLAYERS, 1.0F, 1.2F);
			l.sendParticles(ALTIN, hedef.getX(), hedef.getY(0.3), hedef.getZ(), 25, 0.5, 0.2, 0.5, 0);
		}, p -> oyuncu.level().sendParticles(ALTIN_KUCUK, p.x, p.y + 0.9, p.z, 3, 0.2, 0.3, 0.2, 0));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 1.0F, 0.8F);
	}

	// --- 4: Güneş Patlaması -------------------------------------------------------------------

	private boolean gunesPatlamasi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Vec3 merkez = Hedefleme.yereNisan(oyuncu, durum.blok(PATLAMA, "menzil"));
		int gecikme = durum.tick(PATLAMA, "gecikme");
		if (merkez == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yere_nisan", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, 3)));
			return false;
		}
		v.patlamalar.add(new Patlama(merkez, new int[] {gecikme}));
		GorselEfekt.yer(oyuncu.level(), STIL_GM_UYARI, merkez, durum.blok(PATLAMA, "yaricap"), gecikme);
		oyuncu.level().playSound(null, merkez.x, merkez.y, merkez.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2.0F, 2.0F);
		return true;
	}

	private void patlamaTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Iterator<Patlama> it = v.patlamalar.iterator();
		while (it.hasNext()) {
			Patlama p = it.next();
			int kalan = --p.kalan()[0];
			Vec3 m = p.merkez();
			if (kalan > 0) {
				// Uyarı görseli istemcide (altın halkalar, içi dolar)
				continue;
			}
			it.remove();
			double r = durum.blok(PATLAMA, "yaricap"), rMerkez = durum.blok(PATLAMA, "merkez");
			int etki = durum.tick(PATLAMA, "sersem");

			// Gökten inen geniş altın-beyaz sütun + mavi-mor şok halkası + soluk mavi yavaşlatma alanı
			GorselEfekt.sutun(level, STIL_GM_SUTUN, m, 1.8, 18, 12);
			GorselEfekt.patlama(level, STIL_GM_SOK, m, r, 12);
			GorselEfekt.yer(level, STIL_GM_YAVAS, m, r, etki);
			level.playSound(null, m.x, m.y, m.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.5F, 1.4F);
			level.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.0F, 1.2F);

			for (LivingEntity h : KitleKontrol.alandakiDusmanlar(oyuncu, m, r, 3.0)) { // 3.0: dikey pay (MC)
				AbilityManager.ekHasar(oyuncu, h, hasar(durum, PATLAMA), com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
				isaretle(oyuncu, h);
				double dx = h.getX() - m.x, dz = h.getZ() - m.z;
				if (dx * dx + dz * dz <= rMerkez * rMerkez) {
					KitleKontrol.sersemlet(h, etki);
				} else {
					KitleKontrol.yavaslat(h, etki, durum.d(PATLAMA, "yavaslatma"));
				}
			}
		}
	}

	// --- tick & HUD -------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();

		if (v.kalkanSure > 0) {
			v.kalkanSure--;
		}

		if (v.tutulmaSure > 0) {
			v.tutulmaSure--;
			if (v.tutulmaSure == 0 && !v.tutulmaUzadi) {
				tutulmaPatla(oyuncu, durum, v);
			}
		}

		if (!v.patlamalar.isEmpty()) patlamaTick(oyuncu, durum, v);
	}

	/** Ölünce süren yetenek durumu biter (dirilince kaldığı yerden sürmesin). */
	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		v.kalkanSure = 0; // Şafak Kalkanı'nın güçlü vuruşu
		// Tutulma: sonundaki patlama olmaz, süreli dirençler de biter
		v.tutulmaSure = 0;
		v.tutulmaUzadi = false;
		if (durum.statlar != null) {
			durum.statlar.geciciKaldir("tutulma");
			durum.statlar.geciciKaldir("tutulma_bd");
			durum.statlar.geciciKaldir("tutulma_az");
			durum.statlar.geciciKaldir("tutulma_azs");
		}
		v.patlamalar.clear(); // bekleyen Güneş Patlamaları düşmez
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {v.kalkanSure, v.tutulmaSure, 0, 0};
	}
}
