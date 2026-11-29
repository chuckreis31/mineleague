package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Alan;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Gorsel;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Işık Büyücüsü: uzaktan bağlayan, takımını kalkanla koruyan, haritayı geçen bir ışın atan büyücü.
 * <ul>
 *   <li>Pasif – Aydınlanma: yetenekleri düşmanı 6 sn işaretler; sonraki normal vuruşun (kılıç/ok) işareti patlatır.</li>
 *   <li>1 – Işık Bağı: iki düşmana kadar delen ışık topu; vurduklarını kökler.</li>
 *   <li>2 – Prizma Kalkanı: ileri fırlatıp geri dönen asa; kendine ve yolundaki takım arkadaşlarına kalkan.</li>
 *   <li>3 – Işık Kıvılcımı: yere yavaşlatan bir ışık alanı koyar; tekrar basınca (ya da 5 sn sonra) patlar.</li>
 *   <li>4 – Son Kıvılcım: 1 sn şarj, sonra baktığı yöne 60 bloklık dev ışın.</li>
 * </ul>
 */
@KayitSirasi(5)
@StilAraligi(200)
public class IsikBuyucusu extends Champion {
	// Görsel stiller (200-299; çizimleri istemcide client/efekt/stil/IsikBuyucusuEfektleri)
	public static final int STIL_IB_YILDIZ = 201;       // küçük beyaz-sarı yıldız + gökkuşağı iz
	public static final int STIL_IB_BAG = 202;          // hedefte iki gökkuşağı halka
	public static final int STIL_IB_ASA = 203;          // dönen asa (iki uçlu yıldız)
	public static final int STIL_IB_BALONCUK = 204;     // kalkan baloncuğu
	public static final int STIL_IB_KIVILCIM_ALAN = 205; // mavi çember + dönen beyaz ışık
	public static final int STIL_IB_KIVILCIM_PATLAMA = 206; // pembe-beyaz yıldız patlaması
	public static final int STIL_IB_UYARI_CIZGI = 207;  // ince altın hedef çizgisi
	public static final int STIL_IB_SON_KIVILCIM = 208; // kalın gökkuşağı kenarlı ışın
	public static final int STIL_IB_SARJ = 209;         // asa ucunda büyüyen ışık

	private static final int BAG = 0, KALKAN = 1, KIVILCIM = 2, SON = 3;

	private static final DustParticleOptions ISIK = new DustParticleOptions(0xFFF6C8, 1.2F);
	private static final DustParticleOptions PEMBE = new DustParticleOptions(0xFF9AD8, 1.0F);
	private static final DustParticleOptions BEYAZ = new DustParticleOptions(0xFFFFFF, 1.8F);
	private static final ColorParticleOption PARILTI = ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFF6C8);

	// Sayılar LoL verisinden (data/sampiyonlar/lol_degerleri.json)

	public IsikBuyucusu() {
		super("isik_buyucusu", "Işık Büyücüsü");
	}

	static final class Veri {
		final Map<LivingEntity, Integer> isaretler = new HashMap<>();
		Alan kivilcim;
		int sarj;
		Vec3 sarjBas;
		Vec3 sarjYon;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Nur Kapanı", "Bumerang Siperi", "Işıltı Havuzu", "Işıma Topu"};
	}

	@Override
	public String rol() {
		return "Büyücü · Destek";
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"İki düşmana kadar delen ışık topu: 80-240 (+%75 YG) büyü hasarı ve 2 sn kökleme. (10 sn)",
				"Asanı ileri fırlatırsın, geri döner. Sana ve yolundaki dostlara 40-100 (+%40 YG) kalkan. (12-10 sn)",
				"Yere %25-45 yavaşlatan ışık alanı. Tekrar basınca ya da 5 sn sonra patlar: 65-265 (+%80 YG). (10-8 sn)",
				"1 sn şarj, sonra 60 bloklık dev ışın: 300-500 (+%120 YG) büyü hasarı. (60-40 sn)",
		};
	}

	@Override
	public String[] pasif() {
		return new String[] {"Parıltı İzi",
				"Yeteneklerin düşmanı 6 sn işaretler. Otomatik saldırın işareti patlatır: 30-200 (seviyeye göre) +%35 YG büyü hasarı."};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case 0 -> Nisan.cizgi(lolBlok(0, "menzil"), lolBlok(0, "genislik"));
			case 1 -> Nisan.cizgi(lolBlok(1, "menzil"), lolBlok(1, "genislik"));
			case 2 -> Nisan.alan(lolBlok(2, "menzil"), lolBlok(2, "yaricap"));
			case 3 -> Nisan.cizgi(lolBlok(3, "menzil"), lolBlok(3, "genislik"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case BAG -> 10 * 20;
			case KALKAN -> 14 * 20;
			case KIVILCIM -> 10 * 20;
			case SON -> 50 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		return slot == KIVILCIM && v.kivilcim != null && !v.kivilcim.bittiMi();
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case BAG -> isikBagi(oyuncu, durum, v);
			case KALKAN -> prizmaKalkani(oyuncu, durum);
			case KIVILCIM -> isikKivilcimi(oyuncu, durum, v);
			case SON -> sonKivilcim(oyuncu, durum, v);
			default -> false;
		};
	}

	/** Aydınlanma işaret süresi (tick; json pasif "sure"). */
	private int isaretSure() {
		return (int) Math.round(com.kuzencraft.sampiyonlar.stat.LolVeri.get(id()).pasif.d("sure") * 20);
	}

	private void isaretle(Veri v, LivingEntity h) {
		if (h.isAlive()) v.isaretler.put(h, isaretSure());
	}

	// --- 1: Işık Bağı ------------------------------------------------------------------------

	private static double hasar(PlayerState durum, int slot) {
		return durum.d(slot, "hasar") + durum.ap() * durum.d(slot, "apOrani");
	}

	private boolean isikBagi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0).add(oyuncu.getLookAngle().scale(0.6));
		double hasar = hasar(durum, BAG);
		int kok = durum.tick(BAG, "kok");
		Mermi.firlat(new Mermi(oyuncu, bas, oyuncu.getLookAngle(), durum.blok(BAG, "hiz") / 20, durum.blok(BAG, "menzil"))
				.maksIsabet((int) durum.d(BAG, "hedefSayisi"))
				.genislik(durum.blok(BAG, "genislik") / 2)
				.gorsel(STIL_IB_YILDIZ, 0.7F)
				.iz(p -> {
					if (level.getRandom().nextInt(3) == 0) level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0);
				})
				.isabet((h, m) -> {
					AbilityManager.ekHasar(oyuncu, h, hasar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
					KitleKontrol.kokle(h, kok);
					isaretle(v, h);
					GorselEfekt.varlik(level, STIL_IB_BAG, h, Math.max(0.8, h.getBbWidth() * 1.4), kok);
					level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2F, 1.4F);
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.0F, 1.6F);
		return true;
	}

	// --- 2: Prizma Kalkanı ---------------------------------------------------------------------

	private boolean prizmaKalkani(ServerPlayer oyuncu, PlayerState durum) {
		ServerLevel level = oyuncu.level();
		float miktar = (float) (durum.d(KALKAN, "kalkan") + durum.ap() * durum.d(KALKAN, "apOrani"));
		int sure = durum.tick(KALKAN, "sure");
		Destek.kalkan(oyuncu, miktar, sure);
		GorselEfekt.varlik(level, STIL_IB_BALONCUK, oyuncu, 2.4, sure);
		Set<UUID> korunan = new HashSet<>();
		korunan.add(oyuncu.getUUID());
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0);
		Vec3 duz = new Vec3(oyuncu.getLookAngle().x, 0, oyuncu.getLookAngle().z);
		double dostYari = durum.blok(KALKAN, "genislik") / 2;
		// LoL: asa menzilin sonuna kadar gider, sonra geri döner
		Mermi.firlat(new Mermi(oyuncu, bas, duz, durum.blok(KALKAN, "hiz") / 20, durum.blok(KALKAN, "menzil"))
				.geriDonen()
				.maksIsabet(Integer.MAX_VALUE)
				.genislik(0.1) // düşmanlara etkisi yok; dostlar aşağıda asanın genişliğiyle aranır
				.gorsel(STIL_IB_ASA, 1.0F)
				.iz(p -> {
					// Yoldaki takım arkadaşlarına kalkan (dönüşte de)
					for (LivingEntity d : KitleKontrol.alandakiDostlar(oyuncu, p, dostYari, 2.0)) { // 2.0: dikey arama (MC)
						if (korunan.add(d.getUUID())) {
							Destek.kalkan(d, miktar, sure);
							GorselEfekt.varlik(level, STIL_IB_BALONCUK, d, Math.max(2.0, d.getBbHeight() * 1.2), sure);
						}
					}
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8F, 1.8F);
		return true;
	}

	// --- 3: Işık Kıvılcımı ------------------------------------------------------------------------

	private boolean isikKivilcimi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.kivilcim != null && !v.kivilcim.bittiMi()) {
			v.kivilcim.iptal(); // ikinci basış: hemen patlat (bekleme süresine dokunma)
			return false;
		}
		Vec3 m = Hedefleme.yereNisan(oyuncu, durum.blok(KIVILCIM, "menzil"));
		double r = durum.blok(KIVILCIM, "yaricap");
		double yavas = durum.d(KIVILCIM, "yavaslatma");
		double hasar = hasar(durum, KIVILCIM);
		int sure = durum.tick(KIVILCIM, "sure");
		int kalma = durum.tick(KIVILCIM, "yavasKalma");
		if (m == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yere_nisan", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, 2)));
			return false;
		}
		ServerLevel level = oyuncu.level();
		// Asadan alana uçan küçük yıldız (sadece görsel) + yerdeki ışık alanı
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0).add(oyuncu.getLookAngle().scale(0.6));
		// LoL: Işık Kıvılcımı alana uçan bir mermidir; rüzgar duvarı keserse alan oluşmaz (bekleme harcanır)
		if (com.kuzencraft.sampiyonlar.champion.Mermi.engellendi(level, bas, m.add(0, 0.5, 0), oyuncu)) {
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 0.6F);
			return true;
		}
		GorselEfekt.mermi(level, STIL_IB_YILDIZ, bas, m.add(0, 0.5, 0).subtract(bas), 1.6,
				m.add(0, 0.5, 0).distanceTo(bas), 0.5, null);
		int alanGorseli = GorselEfekt.yer(level, STIL_IB_KIVILCIM_ALAN, m, r, sure);
		Alan alan = new Alan(oyuncu, m, r, sure)
				.aralik(5) // alan kontrol aralığı (tick; teknik)
				.dusmanlara(h -> KitleKontrol.yavaslat(h, kalma, yavas))
				.bitince(a -> {
					GorselEfekt.bitir(level, alanGorseli, a.merkez);
					GorselEfekt.patlama(level, STIL_IB_KIVILCIM_PATLAMA, a.merkez, r, 10);
					level.playSound(null, a.merkez.x, a.merkez.y, a.merkez.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.2F, 1.2F);
					for (LivingEntity h : KitleKontrol.alandakiDusmanlar(oyuncu, a.merkez, r, 2.5)) {
						AbilityManager.ekHasar(oyuncu, h, hasar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
						KitleKontrol.yavaslat(h, kalma, yavas);
						isaretle(v, h);
					}
				});
		Alan.koy(alan);
		v.kivilcim = alan;
		level.playSound(null, m.x, m.y, m.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2F, 1.0F);
		return true;
	}

	// --- 4: Son Kıvılcım ------------------------------------------------------------------------------

	private boolean sonKivilcim(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.sarj = Math.max(1, durum.tick(SON, "gecikme"));
		v.sarjBas = oyuncu.getEyePosition().add(0, -0.2, 0);
		v.sarjYon = oyuncu.getLookAngle();
		ServerLevel level = oyuncu.level();
		double menzil = durum.blok(SON, "menzil");
		Vec3 son = Hedefleme.isinSonu(oyuncu, v.sarjBas, v.sarjYon, menzil);
		GorselEfekt.patlama(level, STIL_IB_SARJ, v.sarjBas.add(v.sarjYon.scale(1.8)), 0.9, v.sarj);
		GorselEfekt.isin(level, STIL_IB_UYARI_CIZGI, v.sarjBas, son, 0.12, v.sarj);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2F, 2.0F);
		return true;
	}

	private void isinAt(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 bas = v.sarjBas;
		double menzil = durum.blok(SON, "menzil");
		Vec3 son = Hedefleme.isinSonu(oyuncu, bas, v.sarjYon, menzil);
		GorselEfekt.isin(level, STIL_IB_SON_KIVILCIM, bas, son, 2.4, 12);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8F, 1.8F);
		for (LivingEntity h : Hedefleme.cizgidekiDusmanlar(oyuncu, bas, v.sarjYon, menzil, durum.blok(SON, "genislik") / 2)) {
			// Işın işaretleri de patlatır, sonra yeniden işaretler
			if (v.isaretler.remove(h) != null) AbilityManager.ekHasar(oyuncu, h, isaretHasari(oyuncu, durum), com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
			AbilityManager.ekHasar(oyuncu, h, hasar(durum, SON), com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
			isaretle(v, h);
		}
	}

	// --- Pasif ve tick ----------------------------------------------------------------------------------

	/** Aydınlanma: 30-200 (seviyeye göre) + %35 YG. */
	private static double isaretHasari(ServerPlayer oyuncu, PlayerState durum) {
		int sv = durum.statlar == null ? 18 : durum.statlar.seviye;
		var p = com.kuzencraft.sampiyonlar.stat.LolVeri.get(durum.sampiyon.id()).pasif;
		return com.kuzencraft.sampiyonlar.stat.LolVeri.seviyeArasi(p.d("hasarSv1"), p.d("hasarSv18"), sv) + p.d("apOrani") * durum.ap();
	}

	@Override
	public void vurdu(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, DamageSource kaynak, float hasar) {
		Veri v = durum.veri();
		if (v.isaretler.remove(hedef) != null) {
			AbilityManager.ekHasar(oyuncu, hedef, isaretHasari(oyuncu, durum), com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
			ServerLevel level = oyuncu.level();
			level.sendParticles(ISIK, hedef.getX(), hedef.getY(0.5), hedef.getZ(), 20, 0.3, 0.5, 0.3, 0);
			level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2F, 1.8F);
		}
	}

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		if (v.sarj > 0) {
			v.sarj--;
			if (v.sarj == 0) isinAt(oyuncu, durum, v);
		}
		Iterator<Map.Entry<LivingEntity, Integer>> it = v.isaretler.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<LivingEntity, Integer> e = it.next();
			LivingEntity h = e.getKey();
			int kalan = e.getValue() - 1;
			if (kalan <= 0 || !h.isAlive()) {
				it.remove();
				continue;
			}
			e.setValue(kalan);
			if (h.tickCount % 5 == 0) {
				level.sendParticles(ISIK, h.getX(), h.getY() + h.getBbHeight() + 0.3, h.getZ(), 1, 0.15, 0.05, 0.15, 0);
			}
		}
	}

	/** Ölünce süren yetenek durumu biter (dirilince kaldığı yerden sürmesin). */
	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		v.sarj = 0; // Son Kıvılcım şarjı: ışın atılmaz
		v.isaretler.clear(); // Aydınlanma işaretleri tick'te sayılır: ölüyken donup dirilince sürmesin
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, 0, v.kivilcim != null && !v.kivilcim.bittiMi() ? 1 : 0, v.sarj};
	}
}
