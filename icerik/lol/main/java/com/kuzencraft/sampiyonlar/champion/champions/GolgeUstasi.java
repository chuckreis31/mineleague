package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Dokunulmazlik;
import com.kuzencraft.sampiyonlar.champion.Golgeler;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KanKokusu;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.OlumIsareti;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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
 * Gölge Ustası (Gölge Ustası esinli): enerji kullanan, gölge kopyalarıyla yeteneklerini çoğaltan suikastçı.
 * <ul>
 *   <li>Z – Keskin Yıldız: bakış yönüne delen yıldız bıçak; gölgeler aynı noktaya birer tane daha atar.</li>
 *   <li>X – Yaşayan Gölge: bakış yönüne gölge gönderir (5,25 sn); tekrar basınca gölgeyle yer değiştirirsin.
 *       Sen ve gölge aynı yetenekle aynı hedefi vurursanız enerji geri gelir.</li>
 *   <li>C – Gölge Kesiği: sen ve gölgelerin çevrenizi keser; gölgenin kesiği yavaşlatır. Vurduğun her şampiyon
 *       Yaşayan Gölge'nin beklemesini 3 sn azaltır.</li>
 *   <li>V – Ölüm İşareti: hedef alınamaz olup hedefin arkasına geçersin, yerinde gölge kalır. 3 sn sonra işaret patlar:
 *       %100 SG + bu sürede verdiğin hasarın %25-55'i. Tekrar basınca gölgeyle yer değiştirirsin.</li>
 *   <li>Pasif – Zayıfa Hor Bakış: canı %50'nin altındaki hedefe normal vuruş en yüksek canının %5-10'u büyü hasarı
 *       (aynı hedefe 10 sn'de bir).</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → golge_ustasi}). Kaynak: enerji (200, 5 sn'de 50).
 */
@KayitSirasi(16)
@StilAraligi(1600)
public class GolgeUstasi extends Champion {
	// Görsel stiller (1600-1699; çizimleri istemcide client/efekt/stil/GolgeUstasiEfektleri)
	// Gölge Ustası (Gölge Ustası esinli; kara gölge ve kan kızılı)
	public static final int STIL_GU_SURIKEN = 1601;     // dönen kara-kızıl yıldız bıçak (mermi)
	public static final int STIL_GU_GOLGE = 1602;       // duran gölge kopya: kameraya dönük kara silüet + mor taban halkası (yer)
	public static final int STIL_GU_KAYMA = 1603;       // kayan gölge: silüet + duman izi (mermi)
	public static final int STIL_GU_KESIK = 1604;       // Gölge Kesiği: dönen kara-kızıl hilaller (patlama)
	public static final int STIL_GU_ISARET = 1605;      // Ölüm İşareti: hedefin üstünde dönen kızıl simge, daralan halka (varlık)
	public static final int STIL_GU_PATLAMA = 1606;     // işaret patlaması: kızıl-siyah büyük patlama (patlama)
	public static final int STIL_GU_DUMAN = 1607;       // yer değiştirme / atılma: mor-siyah duman flaşı (patlama)

	private static final int YILDIZ = 0, GOLGE = 1, KESIK = 2, ISARET = 3;

	public GolgeUstasi() {
		super("golge_ustasi", "Gölge Ustası");
	}

	static final class Veri {
		/** Pasif: hedef → bir daha tetiklenebileceği oyun tiki. */
		final Map<UUID, Long> pasifBekleme = new HashMap<>();
		/** Ölüm İşareti: atılmaya kalan süre ve hedef. */
		int rBekle;
		LivingEntity rHedef;
		/** Ölüm İşareti gölgesiyle yer değiştirme penceresi. */
		int rTekrar;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Gölge Yıldızı", "Siluet Salma", "Kasvet Girdabı", "Ertelenmiş Hüküm"};
	}

	@Override
	public String rol() {
		return "Suikastçı · Enerji";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Zayıfı Ayıkla",
				"Canı %50'nin altındaki hedefe normal vuruşun, hedefin en yüksek canının %5 / 7,5 / 10'u (seviyeye göre) kadar ek büyü "
						+ "hasarı verir. Aynı hedefe 10 sn'de bir."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Delen yıldız bıçak: ilk hedefe 80-240 (+%100 bonus SG), sonrakilere %60 fiziksel. Gölgelerin de aynı noktaya atar. "
						+ "75-55 enerji. (6 sn)",
				"Gölgeni bakış yönüne gönderirsin (5,25 sn); gölge Gölge Yıldızı ve Kasvet Girdabı'nı taklit eder. Tekrar bas: yer değiştir. "
						+ "Sen ve gölge aynı hedefi vurursanız 30-50 enerji geri gelir. (20-16 sn)",
				"Sen ve gölgelerin çevreyi keser: 70-160 (+%70 bonus SG) fiziksel (hedef başına bir kez). Gölge kesiği %20-40 yavaşlatır, "
						+ "iki kesik %30-60. Vurduğun her şampiyon Siluet Salma'yı 3 sn kısaltır. 40 enerji. (5-3 sn)",
				"Hedef alınamaz olup hedefin arkasına geçersin, eski yerinde gölge kalır. 3 sn sonra işaret patlar: %100 SG + bu sürede "
						+ "verdiğin hasarın %25-55'i fiziksel. Tekrar bas: gölgeyle yer değiştir. (120-100 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case YILDIZ -> Nisan.cizgi(lolBlok(YILDIZ, "menzil"), lolBlok(YILDIZ, "genislik"));
			case GOLGE -> Nisan.yon(lolBlok(GOLGE, "menzil"));
			case KESIK -> Nisan.cevre(lolBlok(KESIK, "yaricap"));
			case ISARET -> Nisan.hedef(lolBlok(ISARET, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case YILDIZ -> 6 * 20;
			case GOLGE -> 16 * 20;
			case KESIK -> 3 * 20;
			case ISARET -> 100 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		if (slot == GOLGE) return Golgeler.bul(oyuncu, "w") != null;
		if (slot == ISARET) return v.rTekrar > 0 && Golgeler.bul(oyuncu, "r") != null;
		return false;
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). R atılma ve yer değiştirme; W yalnız ikinci basışta (wiki Gölge Ustası: "Living Shadow cannot be recast while grounded or rooted"). */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == ISARET || (slot == GOLGE && Golgeler.bul(oyuncu, "w") != null);
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		if (v.rBekle > 0) return false; // Ölüm İşareti atılması sürerken
		return switch (slot) {
			case YILDIZ -> yildiz(oyuncu, durum);
			case GOLGE -> golge(oyuncu, durum);
			case KESIK -> kesik(oyuncu, durum);
			case ISARET -> isaret(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Ortak: gölgelerle taklit ---------------------------------------------------------------------------------

	/** Bir yeteneğin bir kullanımı: kimin (Gölge Ustası / gölge) hangi hedefleri vurduğu, enerji iadesi bir kez. */
	private static final class Kullanim {
		final Set<UUID> kendi = new HashSet<>(), golge = new HashSet<>();
		boolean iade;

		void kaydet(ServerPlayer oyuncu, PlayerState durum, LivingEntity h, boolean golgeden) {
			(golgeden ? golge : kendi).add(h.getUUID());
			if (!iade && kendi.contains(h.getUUID()) && golge.contains(h.getUUID())) {
				iade = true;
				enerjiVer(durum, durum.d(GOLGE, "enerjiIadesi"));
				oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.6F);
			}
		}
	}

	private static void enerjiVer(PlayerState durum, double miktar) {
		if (durum.statlar != null) durum.statlar.mana = Math.min(durum.statlar.maxMana(), durum.statlar.mana + miktar);
	}

	// --- Z: Keskin Yıldız ------------------------------------------------------------------------------------------

	private boolean yildiz(ServerPlayer oyuncu, PlayerState durum) {
		double menzil = durum.blok(YILDIZ, "menzil");
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0);
		Vec3 hedefNokta = bas.add(oyuncu.getLookAngle().scale(menzil));
		Kullanim k = new Kullanim();
		yildizAt(oyuncu, durum, k, bas.add(oyuncu.getLookAngle().scale(0.6)), oyuncu.getLookAngle(), false);
		for (Golgeler.Golge g : Golgeler.golgeler(oyuncu)) {
			Vec3 gb = g.goz().add(0, -0.3, 0);
			Vec3 y = hedefNokta.subtract(gb);
			if (y.lengthSqr() < 0.5) y = oyuncu.getLookAngle();
			yildizAt(oyuncu, durum, k, gb, y, true);
		}
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, 1.7F);
		return true;
	}

	private void yildizAt(ServerPlayer oyuncu, PlayerState durum, Kullanim k, Vec3 bas, Vec3 yon, boolean golgeden) {
		double hiz = LolVeri.blok(durum.d(YILDIZ, "hiz")) / 20;
		Mermi.firlat(new Mermi(oyuncu, bas, yon, hiz, durum.blok(YILDIZ, "menzil"))
				.genislik(durum.blok(YILDIZ, "genislik") / 2)
				.maksIsabet(Integer.MAX_VALUE)
				.gorsel(STIL_GU_SURIKEN, 0.8F)
				.isabet((h, m) -> {
					boolean ilk = m.isabetSayisi() == 1;
					double hasar = ilk ? durum.d(YILDIZ, "hasar") + durum.bonusAd() * durum.d(YILDIZ, "bonusAdOrani")
							: durum.d(YILDIZ, "ikincilHasar") + durum.bonusAd() * durum.d(YILDIZ, "ikincilBonusAdOrani");
					AbilityManager.ekHasar(oyuncu, h, hasar, Hasar.Tur.FIZIKSEL);
					k.kaydet(oyuncu, durum, h, golgeden);
					h.level().playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.7F, 1.6F);
				}));
	}

	// --- X: Yaşayan Gölge ------------------------------------------------------------------------------------------

	private boolean golge(ServerPlayer oyuncu, PlayerState durum) {
		Golgeler.Golge var = Golgeler.bul(oyuncu, "w");
		if (var != null) {
			// İkinci basış: yer değiştir (bekleme ve bedel yok)
			Vec3 once = oyuncu.position();
			if (Golgeler.yerDegistir(oyuncu, var)) {
				GorselEfekt.patlama(oyuncu.level(), STIL_GU_DUMAN, once.add(0, 1, 0), 1.2, 8);
				GorselEfekt.patlama(oyuncu.level(), STIL_GU_DUMAN, oyuncu.position().add(0, 1, 0), 1.2, 8);
				// LoL: tek yer değiştirme hakkı; gölge kalır ve taklide devam eder ("w_" türüyle yeniden kurulur)
				Golgeler.Golge yeni = Golgeler.bul(oyuncu, "w");
				if (yeni != null) {
					Golgeler.kaldir(yeni);
					Golgeler.olustur(oyuncu, "w_", yeni.konum(), yeni.konum(), 1, yeni.kalan(), STIL_GU_GOLGE, 0);
				}
			}
			return false;
		}
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 duz = new Vec3(bakis.x, 0, bakis.z);
		if (duz.lengthSqr() < 1.0E-4) duz = new Vec3(0, 0, 1);
		duz = duz.normalize();
		Vec3 bas = oyuncu.position();
		Vec3 son = Hedefleme.isinSonu(oyuncu, bas.add(0, 0.6, 0), duz, durum.blok(GOLGE, "menzil"));
		Vec3 varis = new Vec3(son.x, bas.y, son.z).subtract(duz.scale(son.distanceTo(bas.add(0, 0.6, 0)) < durum.blok(GOLGE, "menzil") - 0.1 ? 0.5 : 0));
		double hiz = LolVeri.blok(durum.d(GOLGE, "hiz")) / 20;
		Golgeler.olustur(oyuncu, "w", bas, varis, hiz, durum.tick(GOLGE, "sure"), STIL_GU_GOLGE, STIL_GU_KAYMA);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.0F, 0.8F);
		return true;
	}

	// --- C: Gölge Kesiği -------------------------------------------------------------------------------------------

	private boolean kesik(ServerPlayer oyuncu, PlayerState durum) {
		ServerLevel level = oyuncu.level();
		double r = durum.blok(KESIK, "yaricap"); // Zed'in kendi kesiği
		double gr = durum.blok(KESIK, "golgeYaricap"); // gölgelerin kesiği
		List<Vec3> golgeMerkez = new ArrayList<>();
		for (Golgeler.Golge g : Golgeler.golgeler(oyuncu)) golgeMerkez.add(g.konum());
		Map<LivingEntity, int[]> vurulan = new HashMap<>(); // [kendi, gölge sayısı]; 2.5 = dikey arama (MC toleransı)
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 2.5)) vurulan.computeIfAbsent(e, x -> new int[2])[0] = 1;
		for (Vec3 m : golgeMerkez) {
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, m, gr, 2.5)) vurulan.computeIfAbsent(e, x -> new int[2])[1]++;
		}
		double hasar = durum.d(KESIK, "hasar") + durum.bonusAd() * durum.d(KESIK, "bonusAdOrani");
		Kullanim k = new Kullanim();
		int sampiyon = 0;
		for (Map.Entry<LivingEntity, int[]> en : vurulan.entrySet()) {
			LivingEntity h = en.getKey();
			int[] say = en.getValue();
			AbilityManager.ekHasar(oyuncu, h, hasar, Hasar.Tur.FIZIKSEL); // hedef başına bir kez
			if (say[1] > 0 && h.isAlive()) {
				double oran = say[0] + say[1] >= 2 ? durum.d(KESIK, "yavasCift") : durum.d(KESIK, "yavas");
				KitleKontrol.yavaslat(h, durum.tick(KESIK, "yavasSure"), oran);
			}
			if (say[0] > 0) k.kaydet(oyuncu, durum, h, false);
			if (say[1] > 0) k.kaydet(oyuncu, durum, h, true);
			if (say[0] > 0 && Katilim.sampiyonMu(h)) sampiyon++;
		}
		if (sampiyon > 0) {
			int azalt = durum.tick(KESIK, "wAzaltma") * sampiyon;
			durum.sayaclar[GOLGE] = Math.max(0, durum.sayaclar[GOLGE] - azalt);
		}
		GorselEfekt.patlama(level, STIL_GU_KESIK, oyuncu.position().add(0, 1, 0), r, 7);
		for (Vec3 m : golgeMerkez) GorselEfekt.patlama(level, STIL_GU_KESIK, m.add(0, 1, 0), gr, 7);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.8F);
		return true;
	}

	// --- V: Ölüm İşareti -------------------------------------------------------------------------------------------

	private boolean isaret(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Golgeler.Golge rg = Golgeler.bul(oyuncu, "r");
		if (v.rTekrar > 0 && rg != null) {
			Vec3 once = oyuncu.position();
			if (Golgeler.yerDegistir(oyuncu, rg)) {
				GorselEfekt.patlama(oyuncu.level(), STIL_GU_DUMAN, once.add(0, 1, 0), 1.2, 8);
				GorselEfekt.patlama(oyuncu.level(), STIL_GU_DUMAN, oyuncu.position().add(0, 1, 0), 1.2, 8);
				v.rTekrar = 0;
			}
			return false;
		}
		LivingEntity hedef = Hedefleme.nisanAlinan(oyuncu, durum.blok(ISARET, "menzil"));
		if (hedef == null || !Katilim.sampiyonMu(hedef)) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.sampiyon_yok", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, 3)));
			return false;
		}
		int bekle = durum.tick(ISARET, "gecikme") + durum.tick(ISARET, "atilmaSure");
		v.rBekle = bekle;
		v.rHedef = hedef;
		Dokunulmazlik.ver(oyuncu, bekle + 1);
		Golgeler.olustur(oyuncu, "r", oyuncu.position(), oyuncu.position(), 1, durum.tick(ISARET, "golgeSure"), STIL_GU_GOLGE, 0);
		GorselEfekt.patlama(oyuncu.level(), STIL_GU_DUMAN, oyuncu.position().add(0, 1, 0), 1.6, 12);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.6F, 1.6F);
		return true;
	}

	/** Atılma bitti: hedefin arkasına geç, işaretle. */
	private void isaretVaris(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = v.rHedef;
		v.rHedef = null;
		if (hedef == null || !hedef.isAlive() || hedef.level() != oyuncu.level()) return;
		ServerLevel level = oyuncu.level();
		Vec3 fark = hedef.position().subtract(oyuncu.position());
		Vec3 duz = new Vec3(fark.x, 0, fark.z);
		duz = duz.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : duz.normalize();
		Vec3 varis = hedef.position().add(duz.scale(hedef.getBbWidth() / 2 + LolVeri.blok(durum.d(ISARET, "arkaMesafe"))));
		if (!level.noCollision(oyuncu, oyuncu.getBoundingBox().move(varis.subtract(oyuncu.position())))) varis = hedef.position();
		Vec3 eski = oyuncu.position();
		Hareket.isinlanNoktaya(oyuncu, varis); // yere bağlıysa yerinde kalır
		// Hedefe dön
		Vec3 b = hedef.getEyePosition().subtract(oyuncu.getEyePosition());
		float yaw = (float) Math.toDegrees(Math.atan2(-b.x, b.z));
		oyuncu.setYRot(yaw);
		oyuncu.setYHeadRot(yaw);
		GorselEfekt.isin(level, STIL_GU_KAYMA, eski.add(0, 1, 0), varis.add(0, 1, 0), 0.6, 6); // atılma izi
		GorselEfekt.patlama(level, STIL_GU_DUMAN, varis.add(0, 1, 0), 1.4, 10);
		v.rTekrar = durum.tick(ISARET, "tekrarSure");
		OlumIsareti.isaretle(oyuncu, hedef, durum.tick(ISARET, "isaretSure"), STIL_GU_ISARET, (h, birikim) -> {
			double hasar = durum.ad() * durum.d(ISARET, "adOrani") + birikim * durum.d(ISARET, "birikimOrani");
			AbilityManager.ekHasar(oyuncu, h, hasar, Hasar.Tur.FIZIKSEL);
			GorselEfekt.patlama(h.level() instanceof ServerLevel l ? l : level, STIL_GU_PATLAMA, h.position().add(0, 1, 0), 2.2, 14);
			h.level().playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6F, 1.4F);
		});
		level.playSound(null, varis.x, varis.y, varis.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 0.7F);
	}

	// --- Pasif ------------------------------------------------------------------------------------------------------

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (!hedef.isAlive() || durum.statlar == null) return;
		var p = durum.statlar.veri.pasif;
		if (KanKokusu.canOrani(hedef) >= p.d("canEsigi")) return;
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		Long izin = v.pasifBekleme.get(hedef.getUUID());
		if (izin != null && simdi < izin) return;
		int seviye = durum.statlar.seviye, dilim = 0;
		for (var e : p.dizi("esikler")) if (seviye >= e.getAsInt()) dilim++;
		double yuzde = p.d("yuzde", Math.max(1, dilim));
		double enYuksek = Hasar.lolOlcekli(hedef) ? hedef.getMaxHealth() : hedef.getMaxHealth() * Hasar.VANILLA_OLCEK;
		Hasar.procHasar(oyuncu, hedef, enYuksek * yuzde, Hasar.Tur.BUYU);
		v.pasifBekleme.put(hedef.getUUID(), simdi + Math.round(p.d("hedefBekleme") * 20));
		GorselEfekt.patlama(oyuncu.level(), STIL_GU_KESIK, hedef.position().add(0, 1, 0), 0.8, 5);
	}

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (v.rBekle > 0 && --v.rBekle == 0) isaretVaris(oyuncu, durum, v);
		if (v.rTekrar > 0) v.rTekrar--;
		if (oyuncu.tickCount % 200 == 0) {
			long simdi = oyuncu.level().getGameTime();
			v.pasifBekleme.values().removeIf(t -> t < simdi);
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		Golgeler.hepsiniKaldir(oyuncu);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, 0, 0, v.rTekrar};
	}

	/** Testler için: gölgenin konumu (yoksa null). */
	public static Vec3 golgeKonumu(ServerPlayer oyuncu, String tur) {
		Golgeler.Golge g = Golgeler.bul(oyuncu, tur);
		return g == null ? null : g.konum();
	}
}
