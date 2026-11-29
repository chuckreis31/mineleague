package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Hançer Dansçısı (Hançer Dansçısı esinli): yere düşen hançerleri toplayarak dönen, öldürdükçe yetenekleri yenilenen suikastçı.
 * <ul>
 *   <li>Z – Seken Bıçak: hedefe hançer fırlatır, 2 düşmana daha seker; hançer ilk hedefin arkasına düşer.</li>
 *   <li>X – Hazırlık: havaya hançer atar (1,25 sn sonra olduğun yere düşer), hızlanırsın.</li>
 *   <li>C – Şunpo: bir düşmana, dosta ya da yerdeki hançere ışınlanır; düşmana hasar verir.</li>
 *   <li>V – Ölüm Lotusu: 2,5 sn kanallar, yakındaki 3 düşman şampiyona sürekli hançer atar (Ağır Yaralar).</li>
 *   <li>Pasif – Doymazlık: yerdeki hançeri alınca çevrene dönerek büyü hasarı verirsin, Anlık Adım'ın beklemesi kısalır.
 *       Şampiyon katılımı bütün beklemeleri 15 sn azaltır.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → hancer_dansci}). Mermiler rüzgar duvarına takılır.
 */
@KayitSirasi(14)
@StilAraligi(1400)
public class HancerDansci extends Champion {
	// Görsel stiller (1400-1499; çizimleri istemcide client/efekt/stil/HancerDansciEfektleri)
	// Hançer Dansçısı (Hançer Dansçısı esinli; kızıl-çelik)
	public static final int STIL_HD_HANCER = 1401;      // dönerek uçan hançer (mermi)
	public static final int STIL_HD_UYARI = 1402;       // hançerin düşeceği yer: daralan kızıl halka (yer)
	public static final int STIL_HD_YERDE = 1403;       // yerde duran hançer: dikey bıçak + nabız halkası (yer)
	public static final int STIL_HD_DONUS = 1404;       // hançer alınca dönen kesik: yatay kızıl hilaller (patlama)
	public static final int STIL_HD_SUNPO = 1405;       // Şunpo ışınlanma: kızıl flaş + yıldız (patlama)
	public static final int STIL_HD_HAZIRLIK = 1406;    // Hazırlık: ayakta kızıl rüzgar halkası (varlık)
	public static final int STIL_HD_LOTUS = 1407;       // Ölüm Lotusu: çevrede dönen bıçak çemberi (varlık)

	private static final int BICAK = 0, HAZIRLIK = 1, SUNPO = 2, LOTUS = 3;
	/** 3B model: yerdeki hançeri alınca dönerek kesişin klibi ({@code ModelAnimasyon.OZEL + n}; istemcide HancerDansciModeli). */
	public static final int ANIM_DONUS = 0;

	public HancerDansci() {
		super("hancer_dansci", "Hançer Dansçısı");
	}

	/** Yerdeki (ya da havada düşmekte olan) bir hançer. */
	static final class Hancer {
		final Vec3 konum;
		int inis;      // düşmesine kalan tick (0 = yerde, alınabilir)
		int kalan;     // yerde kalma süresi
		int gorsel;

		Hancer(Vec3 konum, int inis, int kalan) {
			this.konum = konum;
			this.inis = inis;
			this.kalan = kalan;
		}
	}

	static final class Veri {
		final List<Hancer> hancerler = new ArrayList<>();
		// Hazırlık
		int hazirlikKalan;
		// Ölüm Lotusu
		int lotusKalan;
		double lotusSayac;
		Vec3 lotusKonum;
		int lotusGorsel;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Fırlayan Çelik", "Hokkabaz Adımı", "Anlık Adım", "Kızıl Kasırga"};
	}

	@Override
	public String rol() {
		return "Suikastçı · Büyücü";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Bıçak Hasadı",
				"Yerdeki hançerinin üstünden geçince alırsın: çevrendeki düşmanlara 68-240 (+%60 bonus SG, +%70-100 YG) büyü hasarı, Anlık Adım'ın "
						+ "beklemesi %78-96 kısalır. Şampiyon katılımı bütün yetenek beklemelerini 15 sn azaltır."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Hedefe hançer: 80-220 (+%40 YG) büyü, 2 düşmana daha seker. Hançer 1 sn sonra ilk hedefin arkasına düşer. (11-7 sn)",
				"Havaya hançer atarsın (1,25 sn sonra olduğun yere düşer); %50-90 hareket hızı, 1,25 sn'de azalarak. (15-11 sn)",
				"Düşmana, dosta ya da yerdeki hançere ışınlanırsın: 20-60 (+%40 SG, +%25 YG) büyü en yakın düşmana. Normal vuruş sıfırlanır. (12-8 sn)",
				"2,5 sn kanallar: yakındaki 3 düşman şampiyona her 0,17 sn hançer: 25-50 (+%19 YG) büyü + %16 bonus SG fiziksel, %40 İrinli Yara. "
						+ "Hareket, saldırı ya da başka yetenek kanalı keser (ilk ve son 0,25 sn hareket/saldırı yapılamaz). (75-45 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case BICAK -> Nisan.hedef(lolBlok(BICAK, "menzil"));
			case SUNPO -> Nisan.hedef(lolBlok(SUNPO, "menzil"));
			case LOTUS -> Nisan.cevre(lolBlok(LOTUS, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case BICAK -> 9 * 20;
			case HAZIRLIK -> 13 * 20;
			case SUNPO -> 10 * 20;
			case LOTUS -> 60 * 20;
			default -> 0;
		};
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). E ışınlanma. */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == SUNPO;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		// LoL: Ölüm Lotusu sırasında atılan yetenek kanalı keser (başarılıysa; Şunpo hedefsizken kesmez, V25.13)
		boolean basarili = switch (slot) {
			case BICAK -> sekenBicak(oyuncu, durum, v);
			case HAZIRLIK -> hazirlik(oyuncu, durum, v);
			case SUNPO -> sunpo(oyuncu, durum, v);
			case LOTUS -> v.lotusKalan <= 0 && olumLotusu(oyuncu, durum, v);
			default -> false;
		};
		if (basarili && slot != LOTUS && v.lotusKalan > 0) lotusBitir(oyuncu, v);
		return basarili;
	}

	/** Lotusun ilk ya da son 0,25 sn'si mi (LoL: bu arada hareket ve saldırı yapılamaz, kanal kesilmez)? */
	private static boolean lotusKorunur(PlayerState durum, Veri v) {
		int kesilmez = durum.tick(LOTUS, "kesilmezSure");
		return v.lotusKalan <= kesilmez || durum.tick(LOTUS, "sure") - v.lotusKalan < kesilmez;
	}

	/** LoL: Lotus sırasında saldırı ilk/son 0,25 sn yapılamaz, arada kanalı keser. */
	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		if (v.lotusKalan <= 0) return true;
		if (lotusKorunur(durum, v)) return false;
		lotusBitir(oyuncu, v);
		return true;
	}

	// --- Pasif: hançerler --------------------------------------------------------------------------------------

	/** Pasif sayıları (LoL verisi yoksa null; o durumda pasif etkisizdir). */
	private static LolVeri.Yetenek pasif(PlayerState durum) {
		return durum.statlar == null ? null : durum.statlar.veri.pasif;
	}

	/** Seviye eşiği (1/6/11/16) dilimi: 1..4. */
	private static int dilim(PlayerState durum) {
		var p = pasif(durum);
		int seviye = durum.statlar == null ? 18 : durum.statlar.seviye;
		if (p == null) return 4;
		int d = 0;
		for (var e : p.dizi("esikler")) if (seviye >= e.getAsInt()) d++;
		return Math.max(1, d);
	}

	private void hancerBirak(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 konum, int inis) {
		var p = pasif(durum);
		int yerde = p == null ? 0 : (int) Math.round(p.d("yerdeSure") * 20);
		Vec3 yer = Hedefleme.zemin(oyuncu.level(), konum, 0.5, 7);
		if (yer == null) yer = konum;
		Hancer h = new Hancer(yer, inis, yerde);
		if (inis > 0) GorselEfekt.yer(oyuncu.level(), STIL_HD_UYARI, yer, 0.9, inis);
		v.hancerler.add(h);
	}

	/** Hançer alındı: çevreye dönerek hasar, Şunpo beklemesi kısalır. */
	private void hancerAl(ServerPlayer oyuncu, PlayerState durum, Veri v, Hancer h) {
		ServerLevel level = oyuncu.level();
		var p = pasif(durum);
		int seviye = durum.statlar == null ? 18 : durum.statlar.seviye;
		int d = dilim(durum);
		double hasar = p == null ? 0 : p.d("hancerHasar", seviye) + durum.bonusAd() * p.d("bonusAdOrani") + durum.ap() * p.d("apOrani", d);
		double r = p == null ? 0 : LolVeri.blok(p.d("yaricap"));
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 2.5)) {
			AbilityManager.ekHasar(oyuncu, e, hasar, Hasar.Tur.BUYU);
			if (e.isAlive()) EsyaPasifleri.isabetEtkileri(oyuncu, e, true); // isabet etkileri uygulanır
		}
		double iade = p == null ? 0 : p.d("eIadesi", d);
		durum.sayaclar[SUNPO] = Math.max(0, durum.sayaclar[SUNPO] - (int) Math.round(durum.maksSayaclar[SUNPO] * iade));
		if (h.gorsel > 0) GorselEfekt.bitir(level, h.gorsel, h.konum);
		GorselEfekt.patlama(level, STIL_HD_DONUS, oyuncu.position().add(0, 0.9, 0), r, 8);
		com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.yayinla(oyuncu, com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.OZEL + ANIM_DONUS, 0);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.1F, 1.5F);
	}

	private void hancerTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.hancerler.isEmpty()) return;
		ServerLevel level = oyuncu.level();
		var p = pasif(durum);
		double al = p == null ? 0 : LolVeri.blok(p.d("almaYaricap"));
		for (Iterator<Hancer> it = v.hancerler.iterator(); it.hasNext();) {
			Hancer h = it.next();
			if (h.inis > 0) {
				if (--h.inis == 0) {
					h.gorsel = GorselEfekt.yer(level, STIL_HD_YERDE, h.konum, 0.8, h.kalan);
					level.playSound(null, h.konum.x, h.konum.y, h.konum.z, SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 0.8F, 1.4F);
				}
				continue;
			}
			double dx = oyuncu.getX() - h.konum.x, dz = oyuncu.getZ() - h.konum.z;
			if (dx * dx + dz * dz <= al * al && Math.abs(oyuncu.getY() - h.konum.y) < 2.5) { // 2.5: dikey tolerans (MC)
				it.remove();
				hancerAl(oyuncu, durum, v, h);
				continue;
			}
			if (--h.kalan <= 0) it.remove();
		}
	}

	// --- Z: Seken Bıçak ----------------------------------------------------------------------------------------

	private boolean sekenBicak(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = Hedefleme.nisanAlinan(oyuncu, durum.blok(BICAK, "menzil"));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.hedef_yok", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, 0)));
			return false;
		}
		Set<UUID> vurulan = new HashSet<>();
		bicakAt(oyuncu, durum, v, oyuncu.getEyePosition().add(0, -0.3, 0), hedef, vurulan, (int) durum.d(BICAK, "sekmeSayisi"), true);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, 1.5F);
		return true;
	}

	private void bicakAt(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 bas, LivingEntity hedef, Set<UUID> vurulan, int kalanSekme, boolean ilk) {
		double hiz = LolVeri.blok(durum.d(BICAK, "hiz")) / 20;
		Mermi.firlat(new Mermi(oyuncu, bas, hedef.getBoundingBox().getCenter().subtract(bas), hiz, durum.blok(BICAK, "menzil") + durum.blok(BICAK, "sekme") + 4) // +4 blok: takip eden merminin pay mesafesi (MC)
				.takip(hedef)
				.filtre(e -> e == hedef)
				.maksIsabet(1)
				.gorsel(STIL_HD_HANCER, 0.7F)
				.isabet((h, m) -> {
					vurulan.add(h.getUUID());
					AbilityManager.ekHasar(oyuncu, h, durum.d(BICAK, "hasar") + durum.ap() * durum.d(BICAK, "apOrani"), Hasar.Tur.BUYU);
					ServerLevel level = oyuncu.level();
					level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.8F, 1.4F);
					if (ilk) {
						// Hançer ilk hedefin arkasına (Katarina'dan uzak yana) düşer
						Vec3 fark = h.position().subtract(oyuncu.position());
						Vec3 yon = new Vec3(fark.x, 0, fark.z);
						yon = yon.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : yon.normalize();
						hancerBirak(oyuncu, durum, v, h.position().add(yon.scale(durum.blok(BICAK, "inisUzaklik"))), durum.tick(BICAK, "inis"));
					}
					if (kalanSekme <= 0) return;
					double r = durum.blok(BICAK, "sekme");
					LivingEntity sonraki = KitleKontrol.alandakiDusmanlar(oyuncu, h.position(), r, 2.5).stream()
							.filter(e -> !vurulan.contains(e.getUUID()) && e != h)
							.min(Comparator.comparingDouble(e -> e.distanceToSqr(h)))
							.orElse(null);
					if (sonraki != null) bicakAt(oyuncu, durum, v, h.getBoundingBox().getCenter(), sonraki, vurulan, kalanSekme - 1, false);
				}));
	}

	// --- X: Hazırlık -------------------------------------------------------------------------------------------

	private boolean hazirlik(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		int sure = durum.tick(HAZIRLIK, "sure");
		v.hazirlikKalan = sure;
		hizAyarla(durum, v);
		hancerBirak(oyuncu, durum, v, oyuncu.position(), sure);
		GorselEfekt.varlik(oyuncu.level(), STIL_HD_HAZIRLIK, oyuncu, 0.9, sure);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, 1.8F);
		return true;
	}

	/** Hareket hızı süre boyunca azalarak biter. */
	private static void hizAyarla(PlayerState durum, Veri v) {
		if (durum.statlar == null) return;
		int sure = Math.max(1, durum.tick(HAZIRLIK, "sure"));
		double oran = v.hazirlikKalan <= 0 ? 0 : durum.d(HAZIRLIK, "hiz") * v.hazirlikKalan / sure;
		durum.statlar.kaliciAyarla("hareket", "hd_hazirlik", oran);
	}

	// --- C: Şunpo ----------------------------------------------------------------------------------------------

	private boolean sunpo(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double menzil = durum.blok(SUNPO, "menzil");
		Vec3 goz = oyuncu.getEyePosition(), bakis = oyuncu.getLookAngle();
		// Aday: nişangaha en yakın hançer, düşman ya da dost; bakış çizgisinde en önde olan seçilir
		Hancer hancer = null;
		double hancerIleri = Double.MAX_VALUE;
		for (Hancer h : v.hancerler) {
			if (h.inis > 0) continue;
			Vec3 fark = h.konum.add(0, 0.5, 0).subtract(goz);
			double ileri = fark.dot(bakis);
			if (ileri <= 0 || fark.length() > menzil + 1) continue;
			if (fark.subtract(bakis.scale(ileri)).length() > 1.6) continue; // nişangah toleransı (MC; LoL'de imleç tıklaması)
			if (ileri < hancerIleri) {
				hancerIleri = ileri;
				hancer = h;
			}
		}
		LivingEntity birim = Hedefleme.nisanAlinan(oyuncu, menzil);
		boolean dost = false;
		if (birim == null) {
			birim = Hedefleme.nisanAlinanDost(oyuncu, menzil);
			if (birim == oyuncu) birim = null;
			dost = birim != null;
		}
		double birimIleri = birim == null ? Double.MAX_VALUE : birim.getBoundingBox().getCenter().subtract(goz).dot(bakis);
		if (hancer == null && birim == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.hancer_dansci.sunpo_hedef_yok"));
			return false;
		}
		if (v.lotusKalan > 0) lotusBitir(oyuncu, v);
		Vec3 bas = oyuncu.position();
		Vec3 varis;
		LivingEntity hasarHedefi;
		if (hancer != null && hancerIleri <= birimIleri) {
			varis = hancer.konum;
			hasarHedefi = enYakinDusman(oyuncu, durum, varis);
		} else {
			// Hedefin arkasına (geldiğin yönün ötesine) geç
			Vec3 fark = birim.position().subtract(bas);
			Vec3 yon = new Vec3(fark.x, 0, fark.z);
			yon = yon.lengthSqr() < 1e-4 ? new Vec3(bakis.x, 0, bakis.z).normalize() : yon.normalize();
			varis = birim.position().add(yon.scale(birim.getBbWidth() / 2 + durum.blok(SUNPO, "varisMesafe")));
			hasarHedefi = dost ? enYakinDusman(oyuncu, durum, birim.position()) : birim;
		}
		isinla(oyuncu, varis, birim != null && !dost && hasarHedefi == birim ? birim : null);
		if (hasarHedefi != null) {
			AbilityManager.ekHasar(oyuncu, hasarHedefi,
					durum.d(SUNPO, "hasar") + durum.ad() * durum.d(SUNPO, "adOrani") + durum.ap() * durum.d(SUNPO, "apOrani"), Hasar.Tur.BUYU);
		}
		if (durum.statlar != null) durum.statlar.sonrakiSaldiri = 0; // normal vuruş sıfırlanır
		GorselEfekt.patlama(level, STIL_HD_SUNPO, bas.add(0, 1, 0), 1.2, 6);
		GorselEfekt.patlama(level, STIL_HD_SUNPO, oyuncu.position().add(0, 1, 0), 1.4, 8);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7F, 1.6F);
		return true;
	}

	/** Hançer / dost hedefli Şunpo: varış noktasının pasif yarıçapındaki en yakın düşman. */
	private LivingEntity enYakinDusman(ServerPlayer oyuncu, PlayerState durum, Vec3 merkez) {
		var p = pasif(durum);
		double r = p == null ? 0 : LolVeri.blok(p.d("yaricap"));
		return KitleKontrol.alandakiDusmanlar(oyuncu, merkez, r, 2.5).stream()
				.min(Comparator.comparingDouble(e -> e.position().distanceToSqr(merkez))).orElse(null);
	}

	/** Noktanın altındaki ilk katı bloğun üstü (en çok 6 blok aşağı); bulamazsa nokta. */
	private static Vec3 zemin(ServerLevel level, Vec3 p) {
		net.minecraft.core.BlockPos.MutableBlockPos bp = net.minecraft.core.BlockPos.containing(p.x, p.y + 0.5, p.z).mutable();
		for (int i = 0; i < 7; i++) {
			net.minecraft.core.BlockPos alt = bp.below();
			if (!level.getBlockState(alt).getCollisionShape(level, alt).isEmpty() && level.getBlockState(bp).getCollisionShape(level, bp).isEmpty()) {
				return new Vec3(p.x, bp.getY(), p.z);
			}
			bp.move(0, -1, 0);
		}
		return p;
	}

	/** Duvarın içine girmeden ışınla; bakışı hedefe çevir. */
	private static void isinla(ServerPlayer oyuncu, Vec3 varis, LivingEntity bak) {
		Vec3 nokta = varis;
		if (!oyuncu.level().noCollision(oyuncu, oyuncu.getBoundingBox().move(nokta.subtract(oyuncu.position())))) {
			nokta = zemin(oyuncu.level(), varis.add(0, 1.5, 0));
			if (!oyuncu.level().noCollision(oyuncu, oyuncu.getBoundingBox().move(nokta.subtract(oyuncu.position())))) nokta = varis.add(0, 1, 0);
		}
		Hareket.isinlanNoktaya(oyuncu, nokta); // yere bağlıysa yerinde kalır
		if (bak != null) {
			Vec3 b = bak.getEyePosition().subtract(oyuncu.getEyePosition());
			float yaw = (float) Math.toDegrees(Math.atan2(-b.x, b.z));
			oyuncu.setYRot(yaw);
			oyuncu.setYHeadRot(yaw);
		}
	}

	// --- V: Ölüm Lotusu ----------------------------------------------------------------------------------------

	private boolean olumLotusu(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		double baslatma = durum.blok(LOTUS, "baslatma");
		boolean var = KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), baslatma, 3).stream().anyMatch(Katilim::sampiyonMu);
		if (!var) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yakinda_dusman_sampiyon_yok", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, 3)));
			return false;
		}
		v.lotusKalan = durum.tick(LOTUS, "sure");
		v.lotusSayac = 0;
		v.lotusKonum = oyuncu.position();
		v.lotusGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_HD_LOTUS, oyuncu, durum.blok(LOTUS, "yaricap") * 0.25, v.lotusKalan);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 1.0F, 1.6F);
		return true;
	}

	private void lotusTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		// Sersemleme, susturma, havaya kalkma kanalı keser; hareket ilk/son 0,25 sn yapılamaz, arada keser
		// (0,35 blok: itilme/titreme payı, MC toleransı)
		if (KitleKontrol.sersemMi(oyuncu) || KitleKontrol.susturulduMu(oyuncu) || KitleKontrol.havadaMi(oyuncu)) {
			lotusBitir(oyuncu, v);
			return;
		}
		if (oyuncu.position().distanceToSqr(v.lotusKonum) > 0.35 * 0.35) {
			if (!lotusKorunur(durum, v)) {
				lotusBitir(oyuncu, v);
				return;
			}
			Hareket.yerlestir(oyuncu, new Vec3(v.lotusKonum.x, oyuncu.getY(), v.lotusKonum.z));
		}
		double aralik = Math.max(1, durum.d(LOTUS, "aralik") * 20);
		v.lotusSayac += 1;
		while (v.lotusSayac >= aralik) {
			v.lotusSayac -= aralik;
			int adet = (int) durum.d(LOTUS, "hedefSayisi");
			Vec3 m = oyuncu.position();
			List<LivingEntity> hedefler = new ArrayList<>(KitleKontrol.alandakiDusmanlar(oyuncu, m, durum.blok(LOTUS, "yaricap"), 3));
			hedefler.removeIf(e -> !Katilim.sampiyonMu(e));
			hedefler.sort(Comparator.comparingDouble(e -> e.distanceToSqr(oyuncu)));
			for (int i = 0; i < Math.min(adet, hedefler.size()); i++) lotusHanceri(oyuncu, durum, hedefler.get(i));
		}
		if (--v.lotusKalan <= 0) lotusBitir(oyuncu, v);
	}

	private void lotusHanceri(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Vec3 bas = oyuncu.position().add(0, 1.1, 0);
		double hiz = LolVeri.blok(durum.d(LOTUS, "hiz")) / 20;
		Mermi.firlat(new Mermi(oyuncu, bas, hedef.getBoundingBox().getCenter().subtract(bas), hiz, durum.blok(LOTUS, "yaricap") + 4)
				.takip(hedef)
				.filtre(e -> e == hedef)
				.maksIsabet(1)
				.gorsel(STIL_HD_HANCER, 0.45F)
				.isabet((h, m) -> {
					AbilityManager.ekHasar(oyuncu, h, durum.d(LOTUS, "buyuHasar") + durum.ap() * durum.d(LOTUS, "apOrani"), Hasar.Tur.BUYU);
					double oran = durum.d(LOTUS, "bonusAdOrani") + durum.d(LOTUS, "saldiriHiziBasinaOran") * bonusSaldiriHizi(durum);
					double fiziksel = durum.bonusAd() * oran;
					if (fiziksel > 0 && h.isAlive()) AbilityManager.ekHasar(oyuncu, h, fiziksel, Hasar.Tur.FIZIKSEL);
					var hs = Hasar.statlar(h);
					if (hs != null) hs.geciciEkle("iyilesmeAzaltma", "hd_lotus", durum.d(LOTUS, "agirYara"), durum.tick(LOTUS, "agirYaraSure"),
							h.level().getGameTime());
					// İsabet etkileri (eşya isabet hasarları, Büyü Kılıcı hariç) %25/30/35 etkinlikle
					if (h.isAlive()) OtomatikSaldiri.yetenekIsabeti(oyuncu, h, durum.d(LOTUS, "isabetCarpan"), null);
				}));
	}

	/** Bonus saldırı hızı (seviye artışı + eşyalar), oran olarak (0,5 = %50). */
	private static double bonusSaldiriHizi(PlayerState durum) {
		return durum.statlar == null ? 0 : durum.statlar.bonusSaldiriHizi();
	}

	private void lotusBitir(ServerPlayer oyuncu, Veri v) {
		if (v.lotusKalan > 0) com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.dur(oyuncu, LOTUS); // 3B model: dönme klibi biter
		v.lotusKalan = 0;
		if (v.lotusGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.lotusGorsel, oyuncu.position());
		v.lotusGorsel = 0;
	}

	// --- Pasif: katılım ------------------------------------------------------------------------------------------

	@Override
	public void katilim(ServerPlayer oyuncu, PlayerState durum, LivingEntity olen, int tickOnce) {
		if (!Katilim.sampiyonMu(olen)) return;
		var p = pasif(durum);
		int iade = p == null ? 0 : (int) Math.round(p.d("katilimIade") * 20);
		for (int i = 0; i < 4; i++) durum.sayaclar[i] = Math.max(0, durum.sayaclar[i] - iade);
		oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.hancer_dansci.doymazlik", iade / 20));
	}

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		hancerTick(oyuncu, durum, v);
		if (v.hazirlikKalan > 0) {
			v.hazirlikKalan--;
			hizAyarla(durum, v);
		}
		if (v.lotusKalan > 0) lotusTick(oyuncu, durum, v);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum != null && durum.statlar != null) durum.statlar.kaliciAyarla("hareket", "hd_hazirlik", 0);
	}

	/** Ölünce süren yetenek durumu biter (dirilince kaldığı yerden sürmesin). */
	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		// Hazırlık: sönen hareket hızı
		v.hazirlikKalan = 0;
		hizAyarla(durum, v);
		lotusBitir(oyuncu, v); // Ölüm Lotusu kanalı ve bıçak çemberi
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return (int) v.hancerler.stream().filter(h -> h.inis == 0).count();
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.hancer_dansci", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, v.hazirlikKalan, 0, v.lotusKalan};
	}

	/** Testler için: yerdeki (inmiş) hançer sayısı. */
	public static int yerdekiHancer(PlayerState durum) {
		Veri v = durum.veri();
		return (int) v.hancerler.stream().filter(h -> h.inis == 0).count();
	}

	/** Testler için: Ölüm Lotusu sürüyor mu. */
	public static boolean lotusta(PlayerState durum) {
		Veri v = durum.veri();
		return v.lotusKalan > 0;
	}
}
