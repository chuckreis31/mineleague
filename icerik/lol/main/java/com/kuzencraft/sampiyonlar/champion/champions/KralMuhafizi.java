package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Gorsel;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Kral Muhafızı: basit ama sağlam bir ön saf savaşçısı. Mana yok, yetenekleri kısa ve net.
 * <ul>
 *   <li>Pasif – Azim: 8 sn hasar almazsa saniyede yarım kalp yenilenir.</li>
 *   <li>1 – Kesin Zafer: yavaşlatmaları temizler, kısa süre hızlanır; sonraki vuruş ek hasar verir ve susturur.</li>
 *   <li>2 – Cesaret: kısa süre hasar direnci ve küçük bir kalkan.</li>
 *   <li>3 – Yargı: 3 sn boyunca kılıcıyla döner, etrafındakilere sürekli hasar verir.</li>
 *   <li>4 – Kralın Adaleti: nişan aldığı düşmana gökten dev bir kılıç iner; hedefin kaybettiği can arttıkça daha çok vurur.</li>
 * </ul>
 */
@KayitSirasi(4)
@StilAraligi(500)
public class KralMuhafizi extends Champion {
	// Görsel stiller (500-599; çizimleri istemcide client/efekt/stil/KralMuhafiziEfektleri)
	// Kral Muhafızı (altın / mavi)
	public static final int STIL_KM_ZAFER = 501;        // kesin zafer hazır
	public static final int STIL_KM_VURUS = 502;        // altın vuruş
	public static final int STIL_KM_CESARET = 503;      // mavi-altın koruma halkası
	public static final int STIL_KM_YARGI = 504;        // dönen altın hilal
	public static final int STIL_KM_KILIC = 505;        // gökten inen dev kılıç
	public static final int STIL_KM_CATLAK = 506;       // yerde altın çatlaklar

	private static final int ZAFER = 0, CESARET = 1, YARGI = 2, ADALET = 3;
	/** 3B model: Kesin Zafer'in güçlenen vuruşunun klibi ({@code ModelAnimasyon.OZEL + n}; istemcide KralMuhafiziModeli). */
	public static final int ANIM_AGIR_VURUS = 0;

	private static final DustParticleOptions ALTIN = new DustParticleOptions(0xF2C94C, 1.2F);
	private static final DustParticleOptions MAVI = new DustParticleOptions(0x3A6FD8, 1.2F);

	// Sayılar LoL verisinden (data/sampiyonlar/lol_degerleri.json)
	/** Azim yenilenmesinin uygulanma aralığı (tick): LoL 0,5 sn'de bir verir (periyodun 1/10'u). */

	public KralMuhafizi() {
		super("kral_muhafizi", "Garen");
	}

	static final class Veri {
		int zaferSure;
		int yargiSure;
		/** Yargı'nın toplam süresi, dönüş sayısı ve yapılan dönüş (dönüş sayısı bonus saldırı hızıyla artar). */
		int yargiToplam, yargiDonus, yargiYapilan;
		/** Bu Yargı'da şampiyon başına isabet sayısı (6. isabette zırh kırma). */
		final java.util.Map<java.util.UUID, Integer> yargiIsabet = new java.util.HashMap<>();
		/** Cesaret yığınları (öldürülen birim başına; kalıcı zırh/büyü direnci). */
		int cesaretYigin;
		int sonHasarTick = -1000;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Kesin Zafer", "Cesaret", "Yargı", "Kralın Adaleti"};
	}

	@Override
	public String rol() {
		return "Dövüşçü · Tank";
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Yavaşlatmalardan kurtulup %35 hızlanırsın. Sonraki saldırın +30-150 (+%50 SG) fiziksel hasar verir ve 1,5 sn susturur. (8 sn)",
				"Pasif: öldürdüğün her birim +0,2 zırh ve büyü direnci (en çok 150 yığın). Etkin: 4 sn boyunca %25-41 daha az hasar "
						+ "alırsın; 0,75 sn 65-145 (+%18 bonus can) kalkan. (22-12 sn)",
				"3 sn dönersin: 7 dönüş (her %25 bonus saldırı hızına +1), her biri 4-16 (+%40-52 SG) fiziksel hasar. Aynı şampiyona "
						+ "6. isabet 6 sn %25 zırh kırar. (9-6 sn)",
				"Dev kılıç: 125-275 + eksik canın %25-35'i kadar gerçek hasar. (120-80 sn)",
		};
	}

	@Override
	public String[] pasif() {
		return new String[] {"Azim", "8 saniye şampiyon, epik canavar ya da kule hasarı almazsan her 5 saniyede en yüksek canının %1,5-10,1'i (seviyeye göre) yenilenir."};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case 2 -> Nisan.cevre(lolBlok(2, "yaricap"));
			case 3 -> Nisan.hedef(lolBlok(3, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case ZAFER -> 8 * 20;
			case CESARET -> 18 * 20;
			case YARGI -> 9 * 20;
			case ADALET -> 60 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		switch (slot) {
			case ZAFER -> {
				oyuncu.removeEffect(MobEffects.SLOWNESS);
				KitleKontrol.arindir(oyuncu);
				if (durum.statlar != null) {
					durum.statlar.geciciEkle("hareket", "kesin_zafer", durum.d(ZAFER, "hiz"), durum.tick(ZAFER, "hizSure"), level.getGameTime());
				}
				v.zaferSure = durum.tick(ZAFER, "sure");
				level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 1.0F, 1.2F);
				GorselEfekt.varlik(level, STIL_KM_ZAFER, oyuncu, 0.9, v.zaferSure);
				return true;
			}
			case CESARET -> {
				int sure = durum.tick(CESARET, "sure");
				if (durum.statlar != null) {
					durum.statlar.geciciEkle("hasarAzaltma", "cesaret", durum.d(CESARET, "azaltma"), sure, level.getGameTime());
				}
				double bonusCan = durum.statlar == null ? 0 : durum.statlar.bonusCan();
				Destek.kalkan(oyuncu, (float) (durum.d(CESARET, "kalkan") + bonusCan * durum.d(CESARET, "bonusCanOrani")),
						durum.tick(CESARET, "kalkanSure"));
				level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.6F, 1.6F);
				GorselEfekt.varlik(level, STIL_KM_CESARET, oyuncu, 0.9, sure);
				return true;
			}
			case YARGI -> {
				v.yargiSure = durum.tick(YARGI, "sure");
				v.yargiToplam = v.yargiSure;
				v.yargiYapilan = 0;
				v.yargiIsabet.clear();
				// LoL: 3 sn'de 7 dönüş, her %25 bonus saldırı hızına +1 (eşya ve seviye artışı)
				v.yargiDonus = donusSayisi(durum);
				GorselEfekt.varlik(oyuncu.level(), STIL_KM_YARGI, oyuncu, durum.blok(YARGI, "yaricap") - 0.8, v.yargiSure);
				return true;
			}
			case ADALET -> {
				return kralinAdaleti(oyuncu, durum);
			}
			default -> {
				return false;
			}
		}
	}

	@Override
	public void vurdu(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, DamageSource kaynak, float hasar) {
		Veri v = durum.veri();
		if (v.zaferSure <= 0 || kaynak.getDirectEntity() != oyuncu) return;
		v.zaferSure = 0;
		// 3B model: düz vuruşun klibi yerine ağır yukarıdan indirme (aynı tıkta yayınlanan düz vuruş klibinin yerine geçer)
		com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.yayinla(oyuncu, com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.OZEL + ANIM_AGIR_VURUS, 0);
		AbilityManager.ekHasar(oyuncu, hedef, durum.d(ZAFER, "hasar") + durum.ad() * durum.d(ZAFER, "adOrani"),
				com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL);
		KitleKontrol.sustur(hedef, durum.tick(ZAFER, "sustur"));
		ServerLevel level = oyuncu.level();
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5F, 1.4F);
		GorselEfekt.patlama(level, STIL_KM_VURUS, hedef.getBoundingBox().getCenter(), 1.6, 8);
	}

	private boolean kralinAdaleti(ServerPlayer oyuncu, PlayerState durum) {
		LivingEntity h = Hedefleme.nisanAlinan(oyuncu, durum.blok(ADALET, "menzil"));
		if (h == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_dusman_yok", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, 3)));
			return false;
		}
		// Eksik can LoL ölçeğinde (Minecraft yaratıklarında ×30)
		double eksik = (h.getMaxHealth() - h.getHealth()) * (com.kuzencraft.sampiyonlar.stat.Hasar.lolOlcekli(h) ? 1 : com.kuzencraft.sampiyonlar.stat.Hasar.VANILLA_OLCEK);
		double hasar = durum.d(ADALET, "hasar") + eksik * durum.d(ADALET, "eksikCanOrani");
		ServerLevel level = oyuncu.level();
		Vec3 m = h.position();
		// Gökten inen kılıç: altın sütun + çarpma
		// Gökten inen dev kılıç + yerde yayılan altın çatlaklar
		GorselEfekt.sutun(level, STIL_KM_KILIC, m, 0.7, 14, 22);
		GorselEfekt.yer(level, STIL_KM_CATLAK, m, 3.2, 40);
		GorselEfekt.patlama(level, STIL_KM_VURUS, m.add(0, 0.6, 0), 2.6, 8);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.2F, 0.6F);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.4F, 1.6F);
		AbilityManager.ekHasar(oyuncu, h, hasar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.GERCEK);
		if (!h.isAlive() && h instanceof Player p) {
			level.getServer().getPlayerList().broadcastSystemMessage(
					Component.translatable("sampiyonlar.mesaj.kral_muhafizi.adalet", oyuncu.getName(), p.getName()), false);
		}
		return true;
	}

	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		// LoL: Azim yalnızca şampiyon, epik canavar ve kule hasarıyla kesilir (minyon/küçük canavar ve çevre hasarı kesmez)
		var vuran = kaynak.getEntity();
		if (!(vuran instanceof LivingEntity v) || hasar <= 0) return;
		boolean keser = com.kuzencraft.sampiyonlar.champion.Katilim.sampiyonMu(v)
				|| v instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar
				|| v instanceof com.kuzencraft.sampiyonlar.champion.Yapi;
		if (!keser) return;
		if (hedef instanceof ServerPlayer p) {
			PlayerState s = AbilityManager.durumVarsa(p, this);
			if (s != null) ((Veri) s.veri()).sonHasarTick = p.tickCount;
		}
	}

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		if (v.zaferSure > 0) {
			v.zaferSure--;
		}
		if (v.yargiSure > 0) {
			v.yargiSure--;
			// Dönüşler süreye eşit dağılır (dönen kılıç görseli istemcide, altın hilaller)
			int hedefDonus = (int) ((long) (v.yargiToplam - v.yargiSure) * v.yargiDonus / Math.max(1, v.yargiToplam));
			while (v.yargiYapilan < hedefDonus) {
				v.yargiYapilan++;
				yargiDonusu(oyuncu, durum, v);
			}
			if (v.yargiSure == 0) com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.dur(oyuncu, YARGI); // 3B model: dönme klibi biter
		}
		// Azim: 8 sn hasar almazsan her 5 sn'de en yüksek canın %1,5-10,1'i (0,5 sn'de bir parça parça)
		var ps = com.kuzencraft.sampiyonlar.stat.LolVeri.get(id()).pasif;
		int azimAralik = (int) Math.round(ps.d("mcAralik") * 20); // MC: canı parça parça verme aralığı
		if (oyuncu.tickCount - v.sonHasarTick > Math.round(ps.d("gecikme") * 20) && oyuncu.tickCount % azimAralik == 0
				&& oyuncu.getHealth() < oyuncu.getMaxHealth()) {
			int sv = durum.statlar == null ? 18 : durum.statlar.seviye;
			// LoL 26.22: %1.5, 2-6. seviye +0.2, 7-13 +0.8, 14-18 +0.4 puan (18'de %10.1)
			double yuzde = com.kuzencraft.sampiyonlar.stat.LolVeri.kirilmali(ps.d("yuzdeSv1"), ps.dizi("yuzdeArtislari"), sv);
			com.kuzencraft.sampiyonlar.champion.Destek.kendiniIyilestir(oyuncu, (float) (oyuncu.getMaxHealth() * yuzde * azimAralik / (ps.d("periyot") * 20))); // ARAM denge çarpanı
		}
	}

	/** Yargı'nın dönüş sayısı: 7 + her %25 bonus saldırı hızına 1. */
	public static int donusSayisi(PlayerState durum) {
		double bonusAs = durum.statlar == null ? 0 : durum.statlar.bonusSaldiriHizi();
		// 1e-9: %25'in tam katlarında kayan nokta payı
		return (int) durum.d(YARGI, "donus") + (int) Math.floor(Math.max(0, bonusAs) / durum.d(YARGI, "donusSaldiriHizi") + 1e-9);
	}

	private void yargiDonusu(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.7F, 1.1F);
		double hasar = durum.d(YARGI, "hasar") + durum.ad() * durum.d(YARGI, "adOrani");
		for (LivingEntity h : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), durum.blok(YARGI, "yaricap"), 2.0)) { // 2.0: dikey pay (MC)
			AbilityManager.ekHasar(oyuncu, h, hasar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL);
			if (!com.kuzencraft.sampiyonlar.champion.Katilim.sampiyonMu(h)) continue;
			// LoL: aynı şampiyona 6. isabet 6 sn %25 zırh kırar; sonraki isabetler süreyi yeniler
			int n = v.yargiIsabet.merge(h.getUUID(), 1, Integer::sum);
			var hs = com.kuzencraft.sampiyonlar.stat.Hasar.statlar(h);
			if (n >= durum.d(YARGI, "zirhKirmaVurus") && hs != null && h.isAlive()) {
				hs.geciciEkle("zirhAzaltma", "km_yargi", durum.d(YARGI, "zirhKirma"), durum.tick(YARGI, "zirhKirmaSure"), level.getGameTime());
			}
		}
	}

	/** Bu Yargı'da hedefe kaç isabet oldu (test için). */
	public static int yargiIsabeti(PlayerState durum, LivingEntity h) {
		return ((Veri) durum.veri()).yargiIsabet.getOrDefault(h.getUUID(), 0);
	}

	/** Cesaret yığını (test için). */
	public static int cesaretYigini(PlayerState durum) {
		return ((Veri) durum.veri()).cesaretYigin;
	}

	/**
	 * Cesaret pasifi: öldürdüğün her düşman birim (şampiyon, minyon, canavar; totem ve yapılar değil; asist sayılmaz) +0,2 zırh ve
	 * büyü direnci, en çok 150 yığın. Cesaret öğrenilmiş olmalı.
	 */
	@Override
	public void oldu(LivingEntity olen, DamageSource kaynak) {
		if (!(kaynak.getEntity() instanceof ServerPlayer p) || p == olen || olen instanceof com.kuzencraft.sampiyonlar.champion.Yapi
				|| olen instanceof com.kuzencraft.sampiyonlar.mac.Totem || p.isAlliedTo(olen)) return;
		PlayerState s = AbilityManager.durumVarsa(p, this);
		if (s == null || s.statlar == null || s.statlar.derece[CESARET] == 0) return;
		Veri v = s.veri();
		if (v.cesaretYigin >= s.d(CESARET, "yiginEnFazla")) return;
		v.cesaretYigin++;
		s.statlar.kaliciAyarla("zirh", "km_cesaret", v.cesaretYigin * s.d(CESARET, "yiginZirh"));
		s.statlar.kaliciAyarla("buyuDirenci", "km_cesaret", v.cesaretYigin * s.d(CESARET, "yiginBuyuDirenci"));
	}

	/** Ölünce Yargı biter (dirilince kaldığı yerden dönmesin); 3B modelin dönme klibi de kesilir. */
	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (v.yargiSure > 0) {
			v.yargiSure = 0;
			com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.dur(oyuncu, YARGI);
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState s = AbilityManager.durum(oyuncu);
		if (s != null && s.statlar != null) {
			s.statlar.kaliciAyarla("zirh", "km_cesaret", 0);
			s.statlar.kaliciAyarla("buyuDirenci", "km_cesaret", 0);
		}
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {v.zaferSure, 0, v.yargiSure, 0};
	}
}
