package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Alan;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Yıldız Şifacısı: kendi canından vererek takımını ayakta tutan bir şifacı.
 * <ul>
 *   <li>Pasif – Kurtuluş: yakındaki bir dostun canı azsa (%40 altı) ona koşarken hızlanırsın.</li>
 *   <li>1 – Yıldız Düşüşü: gökten yıldız düşürür; düşmanlara hasar ve yavaşlatma. Bir düşmana isabet ederse 5 sn yenilenirsin.</li>
 *   <li>2 – Astral Bağış: nişan aldığın dostu 3 kalp iyileştirir; sana 1 kalbe mal olur.</li>
 *   <li>3 – Eşitleme: yıldız alanı. İçindeki düşmanlar susturulur; alan bittiğinde hâlâ içinde olanlar köklenir.</li>
 *   <li>4 – Dilek: nerede olurlarsa olsunlar tüm takımı iyileştirir; canı az olanları daha çok.</li>
 * </ul>
 */
@KayitSirasi(10)
@StilAraligi(1000)
public class YildizSifacisi extends Champion {
	// Görsel stiller (1000-1099; çizimleri istemcide client/efekt/stil/YildizSifacisiEfektleri)
	// Yıldız Şifacısı (altın-yeşil yıldız ışığı)
	public static final int STIL_YS_YILDIZ = 1001;      // gökten düşen yıldız (düşen)
	public static final int STIL_YS_UYARI = 1002;       // yıldız düşecek yer (yer)
	public static final int STIL_YS_CARPMA = 1003;      // yıldız çarpması (patlama)
	public static final int STIL_YS_BAGIS = 1004;       // şifacıdan dosta yeşil-altın ışık (bağ)
	public static final int STIL_YS_SIFA = 1005;        // iyileşen üzerinde yükselen yıldızlar (patlama)
	public static final int STIL_YS_ESITLEME = 1006;    // susturma alanı: yeşil halka + yıldız deseni (yer)
	public static final int STIL_YS_KOK = 1007;         // kök: yerden çıkan yeşil ışık halkaları (varlık)
	public static final int STIL_YS_DILEK = 1008;       // gökten inen ince yıldız sütunu (sütun)
	public static final int STIL_YS_SUSTUR = 1009;      // susturulan hedefin başında kesik halka (varlık)

	private static final int YILDIZ = 0, BAGIS = 1, ESITLEME = 2, DILEK = 3;

	// Sayılar LoL verisinden (data/sampiyonlar/lol_degerleri.json)

	static final class Veri {
		int yenilenme;
		double yenilenmeTick;
		/** Yenilenmenin azalan hareket hızı bonusu. */
		int hizKalan, hizSure;
		double hizOran;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	private static double hasar(PlayerState durum, int slot) {
		return durum.d(slot, "hasar") + durum.ap() * durum.d(slot, "apOrani");
	}

	public YildizSifacisi() {
		super("yildiz_sifacisi", "Soraka");
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Yıldız Düşüşü", "Astral Bağış", "Eşitleme", "Dilek"};
	}

	@Override
	public String rol() {
		return "Destek · Şifacı";
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Yıldız düşürürsün: 85-225 (+%35 YG), %30 yavaşlatma. Şampiyona isabet: 2,5 sn'de 60-120 (+%30 YG) iyileşir, azalan %20-30 hızlanırsın. (8-4 sn)",
				"Dostunu 90-170 (+%50 YG) iyileştirirsin; en yüksek canının %10'una mal olur (yenilenme varken %80-100 daha az). (6-2 sn)",
				"Yıldız alanı: 70-170 (+%40 YG), içindekiler susturulur; 1,5 sn sonra içinde kalanlar hasar alır ve 1-2 sn köklenir. (20-16 sn)",
				"Tüm takım 150-350 (+%50 YG) iyileşir; canı %40'ın altındakiler %50 fazla. (150-120 sn)",
		};
	}

	@Override
	public String[] pasif() {
		return new String[] {"Kurtuluş", "Yakınındaki bir dostun canı %40'ın altına düşünce hızlanırsın."};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case YILDIZ -> Nisan.alan(lolBlok(0, "menzil"), lolBlok(0, "yaricap"));
			case BAGIS -> Nisan.dost(lolBlok(1, "menzil"));
			case ESITLEME -> Nisan.alan(lolBlok(2, "menzil"), lolBlok(2, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case YILDIZ -> 6 * 20;
			case BAGIS -> 6 * 20;
			case ESITLEME -> 16 * 20;
			case DILEK -> 90 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		return switch (slot) {
			case YILDIZ -> yildizDusus(oyuncu, durum);
			case BAGIS -> astralBagis(oyuncu, durum);
			case ESITLEME -> esitleme(oyuncu, durum);
			case DILEK -> dilek(oyuncu, durum);
			default -> false;
		};
	}

	// --- 1: Yıldız Düşüşü ----------------------------------------------------------------------

	private boolean yildizDusus(ServerPlayer oyuncu, PlayerState durum) {
		Vec3 m = Hedefleme.yereNisan(oyuncu, durum.blok(YILDIZ, "menzil"));
		double r = durum.blok(YILDIZ, "yaricap");
		double hasar = hasar(durum, YILDIZ);
		int yavasSure = durum.tick(YILDIZ, "yavasSure");
		double yavas = durum.d(YILDIZ, "yavaslatma");
		if (m == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yere_nisan", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, 0)));
			return false;
		}
		ServerLevel level = oyuncu.level();
		// LoL: yıldız uzaklığa göre 0,25-1 sn'de düşer
		double oran = Math.min(1, oyuncu.position().distanceTo(m) / Math.max(1e-3, durum.blok(YILDIZ, "menzil")));
		int gecikme = Math.max(1, (int) Math.round(20 * (durum.d(YILDIZ, "dususEnAz") + (durum.d(YILDIZ, "dususEnFazla") - durum.d(YILDIZ, "dususEnAz")) * oran)));
		GorselEfekt.yer(level, STIL_YS_UYARI, m, r, gecikme);
		GorselEfekt.dusen(level, STIL_YS_YILDIZ, m, gecikme, 0.8);
		Alan.koy(new Alan(oyuncu, m, r, 1)
				.gecikme(gecikme)
				.bitince(a -> {
					GorselEfekt.patlama(level, STIL_YS_CARPMA, a.merkez, r, 12);
					level.playSound(null, a.merkez.x, a.merkez.y, a.merkez.z, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 2.0F, 0.8F);
					List<LivingEntity> vurulan = KitleKontrol.alandakiDusmanlar(oyuncu, a.merkez, r, 2.5);
					for (LivingEntity h : vurulan) {
						AbilityManager.ekHasar(oyuncu, h, hasar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
						KitleKontrol.yavaslat(h, yavasSure, yavas);
					}
					// LoL: Yenilenme yalnızca düşman şampiyona isabette
					if (vurulan.stream().anyMatch(com.kuzencraft.sampiyonlar.champion.Katilim::sampiyonMu)) {
						// Yenilenme: 2,5 sn boyunca toplam 60-120 (+%30 YG) ve azalan %20-30 hareket hızı
						Veri v = durum.veri();
						v.yenilenme = durum.tick(YILDIZ, "iyilesmeSure");
						v.yenilenmeTick = (durum.d(YILDIZ, "iyilesme") + durum.ap() * durum.d(YILDIZ, "iyilesmeApOrani")) / v.yenilenme;
						v.hizSure = v.hizKalan = durum.tick(YILDIZ, "hizSure");
						v.hizOran = durum.d(YILDIZ, "hiz");
					}
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2F, 1.6F);
		return true;
	}

	// --- 2: Astral Bağış -----------------------------------------------------------------------

	private boolean astralBagis(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		// LoL: Yenilenme varken can bedeli %80-100 azalır
		double indirim = v.yenilenme > 0 ? durum.d(BAGIS, "bedelIndirimi") : 0;
		float bedel = (float) (oyuncu.getMaxHealth() * durum.d(BAGIS, "canBedeli") * (1 - indirim));
		if (oyuncu.getHealth() < oyuncu.getMaxHealth() * durum.d(BAGIS, "enAzCan") || (bedel > 0 && oyuncu.getHealth() <= bedel)) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yildiz_sifacisi.can_az"));
			return false;
		}
		LivingEntity d = Hedefleme.nisanAlinanDost(oyuncu, durum.blok(BAGIS, "menzil"));
		if (d == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yildiz_sifacisi.dost_nisan"));
			return false;
		}
		ServerLevel level = oyuncu.level();
		oyuncu.setHealth(oyuncu.getHealth() - bedel);
		Destek.iyilestir(d, (float) (durum.d(BAGIS, "iyilesme") + durum.ap() * durum.d(BAGIS, "apOrani")));
		GorselEfekt.bag(level, STIL_YS_BAGIS, oyuncu, d, 0.3, 12);
		GorselEfekt.patlama(level, STIL_YS_SIFA, d.position(), Math.max(1.0, d.getBbWidth() * 1.5), 20);
		level.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5F, 1.4F);
		return true;
	}

	// --- 3: Eşitleme ---------------------------------------------------------------------------

	private boolean esitleme(ServerPlayer oyuncu, PlayerState durum) {
		Vec3 m = Hedefleme.yereNisan(oyuncu, durum.blok(ESITLEME, "menzil"));
		double r = durum.blok(ESITLEME, "yaricap");
		double hasar = hasar(durum, ESITLEME);
		int sure = durum.tick(ESITLEME, "sure"), kok = durum.tick(ESITLEME, "kok");
		if (m == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yere_nisan", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, 2)));
			return false;
		}
		ServerLevel level = oyuncu.level();
		GorselEfekt.yer(level, STIL_YS_ESITLEME, m, r, sure);
		for (LivingEntity h : KitleKontrol.alandakiDusmanlar(oyuncu, m, r, 2.5)) {
			AbilityManager.ekHasar(oyuncu, h, hasar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
		}
		Alan.koy(new Alan(oyuncu, m, r, sure)
				.aralik(2)
				.dusmanlara(h -> {
					if (!KitleKontrol.susturulduMu(h)) GorselEfekt.varlik(level, STIL_YS_SUSTUR, h, 0.5, sure);
					// LoL: alanda kaldıkça susturulur; 2 tick'te bir yenilenen kısa susturma (Minecraft ayarı)
					KitleKontrol.sustur(h, 6);
				})
				.bitince(a -> {
					// LoL: alan sonunda (patlama) yine hasar + kök
					for (LivingEntity h : KitleKontrol.alandakiDusmanlar(oyuncu, a.merkez, r, 2.5)) {
						AbilityManager.ekHasar(oyuncu, h, hasar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
						KitleKontrol.kokle(h, kok);
						GorselEfekt.varlik(level, STIL_YS_KOK, h, Math.max(0.8, h.getBbWidth() * 1.3), kok);
					}
					level.playSound(null, a.merkez.x, a.merkez.y, a.merkez.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.5F, 0.7F);
				}));
		level.playSound(null, m.x, m.y, m.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.8F);
		return true;
	}

	// --- 4: Dilek ------------------------------------------------------------------------------

	private boolean dilek(ServerPlayer oyuncu, PlayerState durum) {
		double iyilesme = durum.d(DILEK, "iyilesme") + durum.ap() * durum.d(DILEK, "apOrani");
		for (ServerPlayer d : KitleKontrol.takimArkadaslari(oyuncu)) {
			ServerLevel level = d.level();
			boolean dusuk = d.getHealth() < d.getMaxHealth() * durum.d(DILEK, "canEsigi");
			Destek.iyilestir(d, (float) (dusuk ? iyilesme * durum.d(DILEK, "dusukCarpan") : iyilesme));
			GorselEfekt.sutun(level, STIL_YS_DILEK, d.position(), 0.9, 14, 25);
			GorselEfekt.patlama(level, STIL_YS_SIFA, d.position(), 1.4, 25);
			level.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.5F, 1.6F);
			if (d != oyuncu) d.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yildiz_sifacisi.dilek"));
		}
		return true;
	}

	// --- Pasif ---------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (v.yenilenme > 0) {
			v.yenilenme--;
			com.kuzencraft.sampiyonlar.champion.Destek.kendiniIyilestir(oyuncu, (float) v.yenilenmeTick); // ARAM denge çarpanı
		}
		if (v.hizKalan > 0 && durum.statlar != null) {
			v.hizKalan--;
			durum.statlar.kaliciAyarla("hareket", "ys_yenilenme", v.hizOran * v.hizKalan / Math.max(1, v.hizSure));
		}
		if (oyuncu.tickCount % 10 != 0 || durum.statlar == null) return;
		// Kurtuluş: 2500 birim içinde canı %40'ın altında dost varsa %90 hareket hızı
		var pasif = durum.statlar.veri.pasif;
		double menzil = com.kuzencraft.sampiyonlar.stat.LolVeri.blok(pasif.d("menzil"));
		for (LivingEntity d : KitleKontrol.alandakiDostlar(oyuncu, oyuncu.position(), menzil, 8)) {
			if (d != oyuncu && d.getHealth() < d.getMaxHealth() * pasif.d("canEsigi")) {
				durum.statlar.geciciEkle("hareket", "kurtulus", pasif.d("hiz"), 15, oyuncu.level().getGameTime());
				return;
			}
		}
	}
}
