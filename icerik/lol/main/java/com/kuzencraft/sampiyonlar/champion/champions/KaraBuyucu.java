package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.Gorsel;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Kara Büyücü: uzaktan büyü yapan, her isabetle kalıcı olarak güçlenen bir büyücü.
 * <ul>
 *   <li>Pasif – Sınırsız Kötülük: yeteneklerinin vurduğu her düşman +1 Güç verir; yetenekle öldürmek ekstra verir.
 *       Her Güç yetenek hasarını %1 artırır. Güç kalıcıdır: ölünce ve oyundan çıkınca kaybolmaz.</li>
 *   <li>1 – Kötücül Darbe: önündeki ilk iki düşmanı delen karanlık bir büyü topu. Öldürürse +1 Güç daha.</li>
 *   <li>2 – Karanlık Madde: baktığın yere 1,2 sn sonra gökten karanlık madde düşer. Güç arttıkça daha sık dolar.</li>
 *   <li>3 – Olay Ufku: kısa bir gecikmeyle 3 sn süren bir kafes kurar. Kafesin duvarından geçen herkes sersemler.</li>
 *   <li>4 – İlkel Patlama: nişan aldığın düşmana takip eden bir patlama yollar. Hedefin canı ne kadar azsa o kadar çok vurur.</li>
 * </ul>
 */
@KayitSirasi(3)
@StilAraligi(100)
public class KaraBuyucu extends Champion {
	// Görsel stiller (100-199; çizimleri istemcide client/efekt/stil/KaraBuyucuEfektleri)
	public static final int STIL_KB_DARBE = 101;        // siyah çekirdekli mor küre
	public static final int STIL_KB_DARBE_ATIS = 102;   // asada sarı-mor flaş
	public static final int STIL_KB_MOR_PATLAMA = 103;
	public static final int STIL_KB_MADDE_UYARI = 104;  // ince halka + içten dolan koyu daire
	public static final int STIL_KB_MADDE_KURE = 105;   // gökten düşen karanlık küre
	public static final int STIL_KB_MADDE_KUBBE = 106;  // eflatun kubbe + altın kenar
	public static final int STIL_KB_YANIK = 107;        // yerde solan koyu leke
	public static final int STIL_KB_KAFES = 108;        // olay ufku kafesi
	public static final int STIL_KB_PATLAMA_MERMI = 109; // büyük, elektrikli
	public static final int STIL_KB_SOK = 110;          // mavi-mor şok halkası

	private static final int DARBE = 0, MADDE = 1, UFUK = 2, PATLAMA = 3;

	/** Kalıcı Güç sayacı: dünya kaydına yazılır, ölünce korunur. */
	public static final AttachmentType<Integer> GUC = AttachmentRegistry.<Integer>builder()
			.persistent(Codec.INT)
			.copyOnDeath()
			.buildAndRegister(Sampiyonlar.id("kara_buyucu_guc"));

	private static final DustParticleOptions MOR = new DustParticleOptions(0x8A3CFF, 1.3F);
	private static final DustParticleOptions KOYU = new DustParticleOptions(0x2A0A4A, 1.8F);
	private static final DustParticleOptions SARI = new DustParticleOptions(0xFFE040, 0.9F);

	// Sayılar LoL verisinden (data/sampiyonlar/lol_degerleri.json): hasar, oranlar, menzil, yarıçap, süreler, Güç kazancı

	private static com.kuzencraft.sampiyonlar.stat.LolVeri.Yetenek pasifVeri() {
		return com.kuzencraft.sampiyonlar.stat.LolVeri.get("kara_buyucu").pasif;
	}

	/** LoL "büyük" birimler (Kötücül Darbe ile öldürünce fazla Güç): kuşatma/süper minyon, büyük ve epik canavarlar. */
	private static boolean buyukBirim(LivingEntity e) {
		if (e instanceof com.kuzencraft.sampiyonlar.mac.Minyon m) {
			return m.tur() == com.kuzencraft.sampiyonlar.mac.Minyon.Tur.KUSATMA || m.tur() == com.kuzencraft.sampiyonlar.mac.Minyon.Tur.SUPER;
		}
		if (e instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar || e instanceof com.kuzencraft.sampiyonlar.mac.NehirYengeci) return true;
		if (e instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari c) {
			// Kamp yavruları küçük canavardır
			return switch (c.tur()) {
				case "kurt", "yirtici", "kaya", "kucuk_kaya" -> false;
				default -> true;
			};
		}
		return false;
	}

	public KaraBuyucu() {
		super("kara_buyucu", "Kara Büyücü");
	}

	static final class Veri {
		/** Son tick'teki Güç (bekleme hesabı için; PlayerState oyuncuyu tutmaz). */
		int guc;
		final List<Madde> maddeler = new ArrayList<>();
		final List<Kafes> kafesler = new ArrayList<>();
	}

	record Madde(Vec3 merkez, int[] kalan) {}

	static final class Kafes {
		final Vec3 merkez;
		final double r;
		final int sersem;
		int gecikme;
		int sure;
		final Map<UUID, Double> oncekiMesafe = new HashMap<>();
		final Set<UUID> etkilenen = new HashSet<>();

		Kafes(Vec3 merkez, double r, int gecikme, int sure, int sersem) {
			this.merkez = merkez;
			this.r = r;
			this.gecikme = gecikme;
			this.sure = sure;
			this.sersem = sersem;
		}
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Fesat Küresi", "Kara Göktaşı", "Çekim Kafesi", "Bitmeyen Garez"};
	}

	@Override
	public String rol() {
		return "Büyücü · Patlayıcı";
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"İlk iki düşmanı delen karanlık büyü topu: 80-240 (+%50-70 YG) büyü hasarı. Öldürdüğün birim +1, büyük birim +3 Güç. (6-4 sn)",
				"Baktığın yere 1,2 sn sonra karanlık madde düşer: 85-305 (+%70-110 YG). Her 50 Güç beklemeyi %10 kısaltır. (8 sn)",
				"Gecikmeyle 3 sn süren kafes. Duvarından geçen herkes 1,5-2,5 sn sersemler. (20-14 sn)",
				"Takip eden patlama: 175-325 (+%65-75 YG); hedefin eksik canına göre 2 katına kadar. (120-60 sn)",
		};
	}

	@Override
	public String[] pasif() {
		return new String[] {"Biriken Kin",
				"Yeteneklerinin vurduğu her rakip şampiyon +1 Güç, şampiyon öldürmek +5 verir. "
						+ "Her Güç +1 yetenek gücü (YG) ve hiç kaybolmaz."};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case 0 -> Nisan.cizgi(lolBlok(0, "menzil"), lolBlok(0, "genislik"));
			case 1 -> Nisan.alan(lolBlok(1, "menzil"), lolBlok(1, "yaricap"));
			case 2 -> Nisan.alan(lolBlok(2, "menzil"), lolBlok(2, "yaricap"));
			case 3 -> Nisan.hedef(lolBlok(3, "menzil"));
			default -> Nisan.YOK;
		};
	}

	/** LoL: her 50 Güç Karanlık Madde'nin beklemesini %10 kısaltır. */
	@Override
	public int bekleme(int slot, PlayerState durum) {
		int temel = super.bekleme(slot, durum);
		if (slot != MADDE || durum == null) return temel;
		Veri v = durum.veri();
		var ps = pasifVeri();
		double azalma = Math.floor(v.guc / ps.d("maddeBeklemeGuc")) * ps.d("maddeBeklemeAzalma");
		return Math.max(1, (int) Math.round(temel * (1 - Math.min(1, azalma))));
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case DARBE -> 4 * 20;
			case MADDE -> 8 * 20;
			case UFUK -> 16 * 20;
			case PATLAMA -> 60 * 20;
			default -> 0;
		};
	}

	/** Güç sayacı maça taşınmaz: kum havuzunda biriken güç maç başında (ve sonunda) sıfırlanır. */
	@Override
	public void macTemizligi(java.util.List<ServerPlayer> oyuncular) {
		for (ServerPlayer p : oyuncular) p.removeAttached(GUC);
	}

	public static int guc(ServerPlayer p) {
		Integer g = p.getAttached(GUC);
		return g == null ? 0 : g;
	}

	private static void gucEkle(ServerPlayer p, int miktar) {
		p.setAttached(GUC, guc(p) + miktar);
	}

	/** LoL: taban + YG oranı (derecesine göre). */
	private static double hasar(PlayerState durum, int slot) {
		return durum.d(slot, "hasar") + durum.ap() * durum.d(slot, "apOrani");
	}

	/** Yetenek hasarı uygular, Güç kazandırır (LoL: şampiyon isabeti +1, şampiyon öldürme +5). @return hedef öldüyse true */
	private static boolean vur(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double miktar) {
		AbilityManager.ekHasar(oyuncu, hedef, miktar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
		var ps = pasifVeri();
		boolean sampiyon = hedef instanceof Player;
		int kazanc = sampiyon ? (int) ps.d("yetenekIsabeti") : 0;
		boolean oldu = !hedef.isAlive();
		if (oldu) {
			if (sampiyon) kazanc += (int) ps.d("oldurme");
			oyuncu.level().sendParticles(ParticleTypes.SOUL, hedef.getX(), hedef.getY(0.5), hedef.getZ(), 6, 0.2, 0.3, 0.2, 0.03);
		}
		if (kazanc > 0) gucEkle(oyuncu, kazanc);
		return oldu;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case DARBE -> kotucuDarbe(oyuncu, durum);
			case MADDE -> karanlikMadde(oyuncu, durum, v);
			case UFUK -> olayUfku(oyuncu, durum, v);
			case PATLAMA -> ilkelPatlama(oyuncu, durum);
			default -> false;
		};
	}

	// --- 1: Kötücül Darbe -------------------------------------------------------------------

	private boolean kotucuDarbe(ServerPlayer oyuncu, PlayerState durum) {
		ServerLevel level = oyuncu.level();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0).add(oyuncu.getLookAngle().scale(0.6));
		double hiz = com.kuzencraft.sampiyonlar.stat.LolVeri.blok(durum.d(DARBE, "hiz")) / 20;
		Mermi.firlat(new Mermi(oyuncu, bas, oyuncu.getLookAngle(), hiz, durum.blok(DARBE, "menzil"))
				.maksIsabet((int) durum.d(DARBE, "isabetSayisi"))
				.genislik(durum.blok(DARBE, "genislik") / 2)
				.gorsel(STIL_KB_DARBE, 0.8F)
				.iz(p -> {
					if (level.getRandom().nextInt(3) == 0) level.sendParticles(ParticleTypes.WITCH, p.x, p.y, p.z, 1, 0.1, 0.1, 0.1, 0);
				})
				.isabet((h, m) -> {
					if (vur(oyuncu, durum, h, hasar(durum, DARBE))) {
						// LoL: Kötücül Darbe ile öldürülen her birim (şampiyon dahil) +1, büyük minyon/canavar +3 Güç
						gucEkle(oyuncu, (int) pasifVeri().d(buyukBirim(h) ? "qBuyukOldurme" : "qOldurme"));
					}
					GorselEfekt.patlama(level, STIL_KB_MOR_PATLAMA, h.getBoundingBox().getCenter(), 1.6, 8);
					level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.PLAYERS, 0.8F, 1.4F);
				})
				.bitince(p -> GorselEfekt.patlama(level, STIL_KB_MOR_PATLAMA, p, 0.9, 6)));
		GorselEfekt.patlama(level, STIL_KB_DARBE_ATIS, oyuncu.getEyePosition().add(oyuncu.getLookAngle().scale(1.8)).add(0, -0.3, 0), 0.8, 6);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 0.8F, 1.5F);
		return true;
	}

	// --- 2: Karanlık Madde --------------------------------------------------------------------

	private boolean karanlikMadde(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Vec3 m = Hedefleme.yereNisan(oyuncu, durum.blok(MADDE, "menzil"));
		if (m == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yere_nisan", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, 1)));
			return false;
		}
		int gecikme = durum.tick(MADDE, "gecikme");
		double r = durum.blok(MADDE, "yaricap");
		v.maddeler.add(new Madde(m, new int[] {gecikme}));
		GorselEfekt.yer(oyuncu.level(), STIL_KB_MADDE_UYARI, m, r, gecikme);
		GorselEfekt.dusen(oyuncu.level(), STIL_KB_MADDE_KURE, m, gecikme, 1.2);
		oyuncu.level().playSound(null, m.x, m.y, m.z, SoundEvents.EVOKER_PREPARE_ATTACK, SoundSource.PLAYERS, 1.2F, 0.6F);
		return true;
	}

	private void maddeTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Iterator<Madde> it = v.maddeler.iterator();
		while (it.hasNext()) {
			Madde md = it.next();
			int kalan = --md.kalan()[0];
			Vec3 m = md.merkez();
			if (kalan > 0) {
				// Görsel istemcide: içi dolan uyarı halkası + gökten inen karanlık küre
				continue;
			}
			it.remove();
			double r = durum.blok(MADDE, "yaricap");
			GorselEfekt.patlama(level, STIL_KB_MADDE_KUBBE, m, r, 14);
			GorselEfekt.yer(level, STIL_KB_YANIK, m, r, 30);
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, m.x, m.y + 0.5, m.z, 25, 1.0, 0.6, 1.0, 0.1);
			level.playSound(null, m.x, m.y, m.z, SoundEvents.WITHER_BREAK_BLOCK, SoundSource.PLAYERS, 0.7F, 1.3F);
			level.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6F, 0.7F);
			for (LivingEntity h : KitleKontrol.alandakiDusmanlar(oyuncu, m, r, 2.5)) { // 2.5: dikey pay (MC)
				vur(oyuncu, durum, h, hasar(durum, MADDE));
			}
		}
	}

	// --- 3: Olay Ufku ---------------------------------------------------------------------------

	private boolean olayUfku(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Vec3 m = Hedefleme.yereNisan(oyuncu, durum.blok(UFUK, "menzil"));
		if (m == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yere_nisan", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, 2)));
			return false;
		}
		Kafes k = new Kafes(m, durum.blok(UFUK, "yaricap"), durum.tick(UFUK, "gecikme"), durum.tick(UFUK, "sure"), durum.tick(UFUK, "sersem"));
		v.kafesler.add(k);
		GorselEfekt.kafes(oyuncu.level(), STIL_KB_KAFES, m, k.r, k.gecikme, k.sure);
		oyuncu.level().playSound(null, m.x, m.y, m.z, SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 1.2F, 0.7F);
		return true;
	}

	private void kafesTick(ServerPlayer oyuncu, Veri v) {
		ServerLevel level = oyuncu.level();
		Iterator<Kafes> it = v.kafesler.iterator();
		while (it.hasNext()) {
			Kafes k = it.next();
			Vec3 m = k.merkez;
			if (k.gecikme > 0) {
				k.gecikme--;
				if (k.gecikme == 0) {
					level.playSound(null, m.x, m.y, m.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.5F, 0.6F);
				}
				continue;
			}
			if (--k.sure < 0) {
				it.remove();
				continue;
			}
			// Kafes görseli istemcide (bant + 6 diken); burada sadece hafif süzülen parçacık
			if (k.sure % 6 == 0) {
				level.sendParticles(ParticleTypes.REVERSE_PORTAL, m.x, m.y + 1, m.z, 3, k.r * 0.7, 0.6, k.r * 0.7, 0);
			}
			// Duvardan geçen (ya da duvarın üstünde duran) düşmanlar sersemler
			// Arama payı (k.r + 2.5 blok, dikey 3) ve duvar kalınlığı (0.5 blok) MC toleransı
			for (LivingEntity h : KitleKontrol.alandakiDusmanlar(oyuncu, m, k.r + 2.5, 3.0)) {
				UUID id = h.getUUID();
				if (k.etkilenen.contains(id)) continue;
				double dx = h.getX() - m.x, dz = h.getZ() - m.z;
				double d = Math.sqrt(dx * dx + dz * dz);
				Double onceki = k.oncekiMesafe.put(id, d);
				boolean gecti = onceki != null && (onceki - k.r) * (d - k.r) <= 0;
				boolean ustunde = Math.abs(d - k.r) < 0.5;
				if (gecti || ustunde) {
					k.etkilenen.add(id);
					KitleKontrol.sersemlet(h, k.sersem);
					level.sendParticles(ParticleTypes.WITCH, h.getX(), h.getY(0.5), h.getZ(), 15, 0.3, 0.4, 0.3, 0.05);
					level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.PLAYERS, 1.0F, 0.6F);
				}
			}
		}
	}

	// --- 4: İlkel Patlama --------------------------------------------------------------------------

	private boolean ilkelPatlama(ServerPlayer oyuncu, PlayerState durum) {
		double menzil = durum.blok(PATLAMA, "menzil");
		// LoL Kara Büyücü R: yalnız düşman şampiyona (kullanıcı geri bildirimi 21 Kasım, madde 17); minyona/canavara atılmaz, harcanmaz
		LivingEntity hedef = Hedefleme.nisanAlinanSampiyon(oyuncu, menzil);
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_dusman_yok", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, 3)));
			return false;
		}
		ServerLevel level = oyuncu.level();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.2, 0).add(oyuncu.getLookAngle().scale(0.6));
		// LoL: mermi 500 birim/sn'den 4000 birim/sn² ivmeyle en fazla 4000'e hızlanır. Mermi sabit hızlı:
		// hedefe kadarki ortalama hızla gider (650 birimde ~1420 birim/sn).
		double v0 = durum.d(PATLAMA, "hiz"), a = durum.d(PATLAMA, "ivme"), vMaks = durum.d(PATLAMA, "enFazlaHiz");
		double d = Math.max(1, hedef.position().distanceTo(oyuncu.position()) * com.kuzencraft.sampiyonlar.stat.LolVeri.birimBlok());
		double t = a > 0 ? (-v0 + Math.sqrt(v0 * v0 + 2 * a * d)) / a : d / Math.max(1, v0);
		double ort = Math.min(vMaks > 0 ? vMaks : Double.MAX_VALUE, d / t);
		double hiz = com.kuzencraft.sampiyonlar.stat.LolVeri.blok(ort) / 20;
		// menzil * 2 + 6: takip eden mermi kaçan hedefin peşinden gidebilsin (MC payı)
		Mermi.firlat(new Mermi(oyuncu, bas, hedef.getBoundingBox().getCenter().subtract(bas), hiz, menzil * 2 + 6)
				.takip(hedef)
				.genislik(0.9) // isabet payı (MC)
				.gorsel(STIL_KB_PATLAMA_MERMI, 1.0F)
				.iz(p -> {
					if (level.getRandom().nextInt(2) == 0) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0.2, 0.2, 0.2, 0.02);
				})
				.isabet((h, m) -> {
					// LoL: eksik canın her %1'i için %1,5 fazla, en fazla 2 kat (%66,7 eksik canda)
					double eksik = 1.0 - h.getHealth() / h.getMaxHealth();
					double bonus = Math.min(durum.d(PATLAMA, "enFazlaCarpan") - 1, eksik * durum.d(PATLAMA, "eksikCanCarpani"));
					vur(oyuncu, durum, h, hasar(durum, PATLAMA) * (1.0 + bonus));
					GorselEfekt.patlama(level, STIL_KB_SOK, h.position(), 3.0, 12);
					level.sendParticles(ParticleTypes.SQUID_INK, h.getX(), h.getY(0.5), h.getZ(), 10, 0.5, 0.5, 0.5, 0.05);
					level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 1.0F, 1.2F);
					level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8F, 1.5F);
				}));
		GorselEfekt.patlama(level, STIL_KB_MOR_PATLAMA, oyuncu.getEyePosition().add(oyuncu.getLookAngle().scale(2.0)).add(0, -0.3, 0), 1.6, 8);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.PLAYERS, 0.5F, 1.8F);
		return true;
	}

	// --- tick & HUD ---------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (!v.maddeler.isEmpty()) maddeTick(oyuncu, durum, v);
		if (!v.kafesler.isEmpty()) kafesTick(oyuncu, v);

		// Güç → yetenek gücü (LoL: 1 Güç = 1 YG); Karanlık Madde bekleme kısalması bekleme()'de
		int g = guc(oyuncu);
		v.guc = g;
		if (durum.statlar != null) durum.statlar.kaliciAyarla("ap", "guc", g * pasifVeri().d("ygBasina"));
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		return guc(oyuncu);
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.kara_buyucu", yuk);
	}
}
