package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.network.EfektPayload;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Gece Avcısı: çevik, yay/kılıçla vuruş zinciri kuran bir avcı.
 * <ul>
 *   <li>1 – Takla: WASD yönüne yuvarlanır, sonraki vuruş ek hasar verir.</li>
 *   <li>2 – Gümüş Oklar (pasif): aynı hedefe art arda 3. vuruş, hedefin canına göre ek hasar verir.</li>
 *   <li>3 – Kınama: nişan alınan hedefi geri iter; duvara çarparsa sersemletir.</li>
 *   <li>4 – Son Saat: güçlenir; süre boyunca Takla görünmezlik verir ve daha kısa sürede dolar.</li>
 * </ul>
 */
@KayitSirasi(1)
@StilAraligi(400)
public class GeceAvcisi extends Champion {
	// Görsel stiller (400-499; çizimleri istemcide client/efekt/stil/GeceAvcisiEfektleri)
	// Gece Avcısı (koyu mor / kızıl / gümüş)
	public static final int STIL_GA_DUMAN = 401;        // takla dumanı
	public static final int STIL_GA_VURUS = 402;        // güçlü vuruş flaşı
	public static final int STIL_GA_OK = 403;           // kızıl ok
	public static final int STIL_GA_CIVI = 404;         // duvara çivilenme
	public static final int STIL_GA_SERSEM = 405;       // pembe-mor sersemleme halkası
	public static final int STIL_GA_KANAT = 406;        // son saat: mor kanat + aura
	public static final int STIL_GA_GUMUS = 407;        // gümüş oklar 3. vuruş

	private static final int TAKLA = 0, GUMUS_OK = 1, KINAMA = 2, SON_SAAT = 3;

	// Sayılar LoL verisinden (data/sampiyonlar/lol_degerleri.json)
	/** Kınama itme hızı (blok/tick). LoL'de yayımlanmış bir değer yok; mesafe json'daki "itme" (475 birim). */

	public GeceAvcisi() {
		super("gece_avcisi", "Gece Avcısı");
	}

	static final class Veri {
		int gucluVurusSure;
		UUID sonHedef;
		int sonVurusTick;
		int yuk;
		int ultiSure;
		int ultiGorsel;
		final List<Itilen> itilenler = new ArrayList<>();
	}

	record Itilen(LivingEntity hedef, int[] kalan) {}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Gece Yarısı Taklası", "Üçüncü Yara", "Taşa Çakılı", "Aysız Nöbet"};
	}

	@Override
	public String rol() {
		return "Nişancı · Avcı";
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"WASD yönüne yuvarlanırsın. 3 sn içindeki sonraki saldırın +%75-115 SG (+%50 YG) fiziksel hasar verir. (6-2 sn)",
				"Pasif: aynı hedefe 3. vuruş, en yüksek canının %4-10'u kadar (en az 40-100) gerçek hasar verir.",
				"Hedefi geri itersin: 50-190 (+%50 bonus SG). Duvara çarparsa +75-285 (+%75 bonus SG) ve 1,5 sn sersemler. (20-12 sn)",
				"8-12 sn +35-65 saldırı gücü. Gece Yarısı Taklası seni 1 sn görünmez yapar, %30-50 daha sık dolar. Son 3 sn'de vurduğun şampiyon "
						+ "ölürse süre 4 sn uzar (en çok ilk süresine). (100-70 sn)",
		};
	}

	@Override
	public String[] pasif() {
		return new String[] {"Av Sezgisi", "Yakındaki görünür bir düşman şampiyona doğru giderken +30 hareket hızı (Aysız Nöbet'te 3 katı). "
				+ "Onu gözden kaybedince 2 sn sürer."};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case 0 -> Nisan.yon(lolBlok(0, "menzil"));
			case 2 -> Nisan.hedef(lolBlok(2, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case TAKLA -> 4 * 20;
			case GUMUS_OK -> 0;
			case KINAMA -> 10 * 20;
			case SON_SAAT -> 60 * 20;
			default -> 0;
		};
	}

	@Override
	public int bekleme(int slot, PlayerState durum) {
		Veri v = durum.veri();
		int temel = super.bekleme(slot, durum);
		if (slot == TAKLA && v.ultiSure > 0) {
			return (int) Math.round(temel * (1 - durum.d(SON_SAAT, "qBeklemeAzalma")));
		}
		return temel;
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). Q atılma. */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == TAKLA;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case TAKLA -> takla(oyuncu, durum, v, yon);
			case KINAMA -> kinama(oyuncu, durum, v);
			case SON_SAAT -> sonSaat(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- 1: Takla -----------------------------------------------------------

	private boolean takla(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 yon) {
		if (yon.lengthSqr() < 1.0E-4) {
			Vec3 bakis = oyuncu.getLookAngle();
			yon = new Vec3(bakis.x, 0, bakis.z).normalize();
		}
		// LoL: sabit 300 birim, hız 500 + hareket hızı (birim/sn)
		yon = new Vec3(yon.x, 0, yon.z).normalize();
		double mesafe = durum.blok(TAKLA, "menzil");
		double ms = durum.statlar == null ? 0 : durum.statlar.hareketHizi();
		double hiz = com.kuzencraft.sampiyonlar.stat.LolVeri.blok(durum.d(TAKLA, "hizTaban") + ms) / 20;
		if (hiz <= 0) hiz = 0.75;
		Hareket.atil(oyuncu, oyuncu.position().add(yon.scale(mesafe)), hiz, (int) Math.ceil(mesafe / hiz) + 5, null, null);
		oyuncu.resetFallDistance();

		v.gucluVurusSure = durum.tick(TAKLA, "sure");
		AbilityManager.efektYayinla(oyuncu, new EfektPayload(EfektPayload.TAKLA, oyuncu.getId(), (float) yon.x, (float) yon.z, 0));

		ServerLevel level = oyuncu.level();
		GorselEfekt.patlama(level, STIL_GA_DUMAN, oyuncu.position(), 0.9, 12);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 0.8F, 1.4F);

		if (v.ultiSure > 0) {
			// Vanilla görünmezlik: yaratıklar seni zor fark eder. Zırh/eşya dahil tam gizlilik istemci tarafında (EfektPayload).
			int gizlilik = durum.tick(SON_SAAT, "gorunmezlik");
			com.kuzencraft.sampiyonlar.champion.Gorunmezlik.ver(oyuncu, gizlilik); // sis: rakibe gönderilmez, kule gerçek görüşü açar
			hedeftenCik(oyuncu);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, oyuncu.getX(), oyuncu.getY() + 1, oyuncu.getZ(), 20, 0.4, 0.6, 0.4, 0.01);
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.6F, 1.6F);
		}
		return true;
	}

	/** Görünmez olunca yakındaki yaratıklar hedefi kaybeder. */
	private static void hedeftenCik(ServerPlayer oyuncu) {
		AABB alan = oyuncu.getBoundingBox().inflate(24); // vanilla yaratık takip menzili (LoL karşılığı yok)
		for (Mob mob : oyuncu.level().getEntitiesOfClass(Mob.class, alan, m -> m.getTarget() == oyuncu)) {
			mob.setTarget(null);
		}
	}

	// --- 2: Gümüş Oklar (pasif) ---------------------------------------------

	@Override
	public void vurdu(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, DamageSource kaynak, float hasar) {
		Veri v = durum.veri();
		int simdi = oyuncu.tickCount;

		// Takla sonrası güçlendirilmiş vuruş
		if (v.gucluVurusSure > 0) {
			v.gucluVurusSure = 0;
			AbilityManager.ekHasar(oyuncu, hedef, durum.ad() * durum.d(TAKLA, "adOrani") + durum.ap() * durum.d(TAKLA, "apOrani"), com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL);
			GorselEfekt.patlama(oyuncu.level(), STIL_GA_VURUS, hedef.getBoundingBox().getCenter(), 1.2, 7);
		}

		if (!hedef.isAlive()) {
			v.yuk = 0;
			v.sonHedef = null;
			return;
		}

		// Gümüş Oklar öğrenilmemişse (W derecesi 0) yük birikmez
		if (durum.statlar != null && durum.statlar.derece[GUMUS_OK] == 0) return;
		if (hedef.getUUID().equals(v.sonHedef) && simdi - v.sonVurusTick <= durum.tick(GUMUS_OK, "yukSure")) {
			v.yuk++;
		} else {
			v.yuk = 1;
			v.sonHedef = hedef.getUUID();
		}
		v.sonVurusTick = simdi;

		ServerLevel level = oyuncu.level();
		if (v.yuk >= durum.d(GUMUS_OK, "yukSayisi")) {
			v.yuk = 0;
			// LoL: en yüksek canın %4-10'u, en az 40-100 gerçek hasar; canavarlara (minyonlara değil) en fazla 140-200
			double maxCan = hedef.getMaxHealth() * (com.kuzencraft.sampiyonlar.stat.Hasar.lolOlcekli(hedef) ? 1 : com.kuzencraft.sampiyonlar.stat.Hasar.VANILLA_OLCEK);
			double ek = Math.max(durum.d(GUMUS_OK, "enAz"), maxCan * durum.d(GUMUS_OK, "yuzde"));
			if (com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.canavarMi(hedef)) ek = Math.min(ek, durum.d(GUMUS_OK, "canavarEnFazla"));
			AbilityManager.ekHasar(oyuncu, hedef, ek, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.GERCEK);
			GorselEfekt.patlama(level, STIL_GA_GUMUS, hedef.getBoundingBox().getCenter(), 1.4, 10);
			level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5F, 1.6F);
		} else {
			level.sendParticles(ParticleTypes.ENCHANTED_HIT, hedef.getX(), hedef.getY() + hedef.getBbHeight() + 0.3, hedef.getZ(),
					4 * v.yuk, 0.15, 0.05, 0.15, 0.0);
		}
	}

	// --- 3: Kınama ------------------------------------------------------------

	private boolean kinama(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = Hedefleme.nisanAlinan(oyuncu, durum.blok(KINAMA, "menzil"));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.hedef_yok", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, 2)));
			return false;
		}
		// LoL: Kınama bir mermidir; rüzgar duvarı yolu kesiyorsa ok duvarda kaybolur (bekleme yine harcanır)
		Vec3 okCikis = oyuncu.getEyePosition().add(0, -0.3, 0);
		if (com.kuzencraft.sampiyonlar.champion.Mermi.engellendi(oyuncu.level(), okCikis, hedef.getBoundingBox().getCenter(), oyuncu)) {
			oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.2F, 0.7F);
			return true;
		}

		AbilityManager.ekHasar(oyuncu, hedef, durum.d(KINAMA, "hasar") + durum.bonusAd() * durum.d(KINAMA, "bonusAdOrani"), com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL);
		// Kınama da Gümüş Ok yükü sayılır
		vurdu(oyuncu, durum, hedef, oyuncu.damageSources().indirectMagic(oyuncu, oyuncu), 4.0F);

		Vec3 itis = hedef.position().subtract(oyuncu.position());
		itis = new Vec3(itis.x, 0, itis.z);
		if (itis.lengthSqr() < 1.0E-4) {
			Vec3 bakis = oyuncu.getLookAngle();
			itis = new Vec3(bakis.x, 0, bakis.z);
		}
		itis = itis.normalize();
		// LoL: 475 birim geri itme
		double itme = durum.blok(KINAMA, "itme");
		double itmeHizi = durum.d(KINAMA, "mcItmeHizi");
		int itmeTick = (int) Math.ceil(itme / itmeHizi) + 4;
		if (Hareket.surukle(hedef, hedef.position().add(itis.scale(itme)), itmeHizi, itmeTick, null, null)) {
			v.itilenler.add(new Itilen(hedef, new int[] {itmeTick}));
		}

		ServerLevel level = oyuncu.level();
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.2F, 0.7F);
		Vec3 okBas = oyuncu.getEyePosition().add(0, -0.3, 0).add(oyuncu.getLookAngle().scale(0.8)); GorselEfekt.mermi(level, STIL_GA_OK, okBas, hedef.getBoundingBox().getCenter().subtract(okBas), 3.0, Math.max(1, hedef.getBoundingBox().getCenter().distanceTo(okBas) - 0.3), 1.0, null);
		return true;
	}

	// --- 4: Son Saat ------------------------------------------------------------

	private boolean sonSaat(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.ultiSure = durum.tick(SON_SAAT, "sure");
		ServerLevel level = oyuncu.level();
		if (durum.statlar != null) durum.statlar.geciciEkle("ad", "son_saat", durum.d(SON_SAAT, "bonusAd"), v.ultiSure, level.getGameTime());
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.0F, 0.8F);
		v.ultiGorsel = GorselEfekt.varlik(level, STIL_GA_KANAT, oyuncu, 1.6, v.ultiSure);
		oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.gece_avcisi.son_saat"));
		return true;
	}

	// --- tick ---------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (v.gucluVurusSure > 0) v.gucluVurusSure--;

		if (v.ultiSure > 0) {
			v.ultiSure--;
		}
		geceAvcisi(oyuncu, durum, v);

		if (v.sonHedef != null && oyuncu.tickCount - v.sonVurusTick > durum.tick(GUMUS_OK, "yukSure")) {
			v.sonHedef = null;
			v.yuk = 0;
		}

		// Kınama ile itilenler duvara çarptı mı?
		Iterator<Itilen> it = v.itilenler.iterator();
		while (it.hasNext()) {
			Itilen i = it.next();
			LivingEntity h = i.hedef();
			if (!h.isAlive() || h.isRemoved()) {
				it.remove();
				continue;
			}
			if (h.horizontalCollision) {
				it.remove();
				duvaraCarpti(oyuncu, durum, h);
				continue;
			}
			if (--i.kalan()[0] <= 0) {
				it.remove();
			}
		}
	}

	// --- Pasif: Gece Avcısı ------------------------------------------------------------------------------

	/**
	 * LoL: 2000 birimdeki görünür bir düşman şampiyona yönelmişken +30 hareket hızı (Son Saat'te ×3); gözden kaybedince
	 * 2 sn kalır. "Yönelmiş": bakış yönü düşmanın yarım düzlemi içinde (dot > 0; LoL'deki yüz yönünün MC karşılığı).
	 */
	private void geceAvcisi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (durum.statlar == null || oyuncu.tickCount % 5 != 0) return; // 4 kez/sn yeter
		var ps = com.kuzencraft.sampiyonlar.stat.LolVeri.get(id()).pasif;
		Vec3 bakis = new Vec3(oyuncu.getLookAngle().x, 0, oyuncu.getLookAngle().z);
		if (bakis.lengthSqr() < 1e-4) return;
		bakis = bakis.normalize();
		double menzil = com.kuzencraft.sampiyonlar.stat.LolVeri.blok(ps.d("menzil"));
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), menzil, menzil)) {
			if (!com.kuzencraft.sampiyonlar.champion.Katilim.sampiyonMu(e) || !Hedefleme.gorunur(oyuncu, e)) continue;
			Vec3 f = new Vec3(e.getX() - oyuncu.getX(), 0, e.getZ() - oyuncu.getZ());
			if (f.lengthSqr() > 1e-4 && f.normalize().dot(bakis) <= 0) continue;
			double hiz = ps.d("hiz") * (v.ultiSure > 0 ? ps.d("ultiCarpani") : 1);
			durum.statlar.geciciEkle("hareketDuz", "gece_avcisi", hiz, (int) Math.round(ps.d("kalis") * 20), oyuncu.level().getGameTime());
			return;
		}
	}

	/** Gece Avcısı pasifinin şu anki hareket hızı bonusu (test için). */
	public static double pasifHizi(PlayerState durum) {
		return durum.statlar == null ? 0 : durum.statlar.bonus("hareketDuz");
	}

	/** Son Saat: son 3 sn'de hasar verdiği şampiyon ölünce süre 4 sn uzar (en çok ilk süresine). */
	@Override
	public void katilim(ServerPlayer oyuncu, PlayerState durum, LivingEntity olen, int tickOnce) {
		Veri v = durum.veri();
		if (v.ultiSure <= 0 || !com.kuzencraft.sampiyonlar.champion.Katilim.sampiyonMu(olen)
				|| tickOnce > durum.tick(SON_SAAT, "katilimPencere")) return;
		v.ultiSure = Math.min(v.ultiSure + durum.tick(SON_SAAT, "katilimUzatma"), durum.tick(SON_SAAT, "sure"));
		ServerLevel level = oyuncu.level();
		if (durum.statlar != null) durum.statlar.geciciEkle("ad", "son_saat", durum.d(SON_SAAT, "bonusAd"), v.ultiSure, level.getGameTime());
		if (v.ultiGorsel > 0) GorselEfekt.bitir(level, v.ultiGorsel, oyuncu.position());
		v.ultiGorsel = GorselEfekt.varlik(level, STIL_GA_KANAT, oyuncu, 1.6, v.ultiSure);
	}

	private void duvaraCarpti(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		AbilityManager.ekHasar(oyuncu, hedef, durum.d(KINAMA, "duvarHasar") + durum.bonusAd() * durum.d(KINAMA, "duvarBonusAdOrani"), com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL);
		KitleKontrol.sersemlet(hedef, durum.tick(KINAMA, "sersem"));
		Hareket.durdur(hedef);
		Hareket.hizVer(hedef, Vec3.ZERO);
		ServerLevel level = oyuncu.level();
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.6F, 1.5F);
		GorselEfekt.patlama(level, STIL_GA_CIVI, hedef.getBoundingBox().getCenter(), 1.0, 10); GorselEfekt.yer(level, STIL_GA_SERSEM, hedef.position(), 0.9, 30);
		oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.gece_avcisi.duvar"));
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.yuk;
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {v.gucluVurusSure, 0, 0, v.ultiSure};
	}
}
