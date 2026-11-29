package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.HedefliAtis;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Çifte Tabanca (Çifte Tabanca esinli): iki ışık tabancasıyla karanlık yaratıkları avlayan, durmadan koşan tetikçi.
 * <ul>
 *   <li>Pasif – Işık Tetikçisi: yetenekten sonra 3,5 sn içindeki normal vuruşun 0,25 sn sonra ikinci atış yapar (%50-60 SG,
 *       minyonlara %100; ayrı kritik, isabet etkileri). Her bu atış isabeti Amansız Takip'i 1 sn (şampiyonda 2 sn) kısaltır.
 *       Nöbet: yakındaki düşman şampiyon hareketsiz kalınca sonraki 2 atış ek büyü hasarı verir.</li>
 *   <li>1 – Delici Işık: yakındaki hedefe kısa hazırlık, sonra arkasına uzanan ışın; yoldaki herkese fiziksel hasar.</li>
 *   <li>2 – Ateşli Alev: ilk düşmanda ya da menzil sonunda artı biçiminde patlayan alev; büyü hasarı ve işaret: işaretliye
 *       hasar verilince hareket hızı.</li>
 *   <li>3 – Amansız Takip: kısa atılma; saldırı zamanlayıcısını sıfırlar.</li>
 *   <li>4 – Kıyım: 3 sn kanal (yürüyebilir) boyunca kilitli yöne 22+ kurşun; tekrar basınca biter.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → cifte_tabanca}).
 */
@KayitSirasi(47)
@StilAraligi(6700)
public class CifteTabanca extends Champion {
	// Görsel stiller (6700-6799; çizimleri istemcide client/efekt/stil/CifteTabancaEfektleri)
	public static final int STIL_CT_ATIS = 6701;        // normal vuruş / ikinci atış: beyaz-altın ışık mermisi (mermi)
	public static final int STIL_CT_ISIN = 6702;        // Delici Işık: kalın beyaz-altın ışın (ışın)
	public static final int STIL_CT_ALEV = 6703;        // Ateşli Alev: turuncu-altın alev mermisi (mermi)
	public static final int STIL_CT_HAC = 6704;         // Ateşli Alev patlaması: artı biçimli alev kolu (ışın)
	public static final int STIL_CT_ISARET = 6705;      // Ateşli Alev işareti: hedefin üstünde alevli artı (varlık)
	public static final int STIL_CT_KIYIM = 6706;       // Kıyım mermisi: camgöbeği-beyaz kısa ışık (mermi)
	public static final int STIL_CT_FLAS = 6707;        // namlu flaşı (patlama)
	/** 3B model özel klibi ({@code ModelAnimasyon.OZEL + n}; istemcide CifteTabancaModeli): pasifin ikinci atışı. */
	public static final int ANIM_IKINCI = 0;

	private static final int ISIK = 0, ALEV = 1, TAKIP = 2, KIYIM = 3;

	public CifteTabanca() {
		super("cifte_tabanca", "Çifte Tabanca");
	}

	/** Ateşli Alev işareti: işaretleyen ve bitiş zamanı. */
	private record Isaret(ServerPlayer sahip, long bitis, int gorsel) {}

	/** Bütün Çifte Tabanca oyuncularının işaretleri (hedef → işaret). */
	private static final Map<LivingEntity, Isaret> ISARETLER = new HashMap<>();

	static final class Veri {
		long pasifBitis = -1;
		boolean ilkAtisGuclu;
		int nobet;
		long nobetBitis;
		final Set<LivingEntity> hareketsizler = new HashSet<>();
		boolean rAktif;
		Vec3 rYon;
		long rBas;
		int rAtilan, rToplam;
		int pasifGorsel;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Yakıcı Hat", "Yıldız Fişeği", "Çevik Yan Adım", "Kurşun Yağmuru"};
	}

	@Override
	public String rol() {
		return "Nişancı · Dövüşçü";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Yankılı Tetik",
				"Yetenek kullandıktan sonra 3,5 sn içindeki normal vuruşun 0,25 sn sonra ikinci bir atış yapar: %50-60 SG (seviyeye göre; "
						+ "minyonlara %100), ayrıca kritik vurabilir. Bu atışların her isabeti Çevik Yan Adım'ı 1 sn (şampiyonda 2 sn) kısaltır. "
						+ "Nöbet: yakındaki bir düşman şampiyon hareketsiz kalınca sonraki 2 atışın +5 (+%15 SG) büyü hasarı verir."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Nişangahtaki yakın hedefe 0,4-0,25 sn nişan alıp ardına uzanan bir ışın atarsın: yoldaki her düşmana 90-250 (+%100 bonus SG) fiziksel. (9-5 sn)",
				"0,25 sn sonra alev atarsın; ilk düşmanda ya da menzil sonunda artı biçiminde patlar: 75-215 (+%90 YG) büyü ve 6 sn işaret. "
						+ "Sen ya da dostun işaretliye hasar verince 1 sn +60-80 hareket hızı kazanırsın. (14-10 sn)",
				"Yürüdüğün (yoksa baktığın) yöne 425 birim atılırsın; saldırı zamanlayıcın sıfırlanır. Yankılı Tetik isabetleri beklemeyi kısaltır. (16-14 sn)",
				"3 sn boyunca baktığın yöne kurşun yağdırırsın (yürüyebilirsin, normal vuruş ve 1-2 yok): 22 kurşun (+kritik şansı kadar fazla), "
						+ "her biri 15-45 (+%25 SG) (+%15 YG) fiziksel, minyonlara 2 kat. 0,75 sn sonra tekrar basınca biter. (110-90 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case ISIK -> Nisan.cizgi(lolBlok(ISIK, "menzil"), lolBlok(ISIK, "genislik"));
			case ALEV -> Nisan.cizgi(lolBlok(ALEV, "menzil"), lolBlok(ALEV, "genislik"));
			case TAKIP -> Nisan.yon(lolBlok(TAKIP, "menzil")).duvarAsan();
			case KIYIM -> aktifSureler != null && aktifSureler[KIYIM] > 0 ? Nisan.YOK : Nisan.cizgi(lolBlok(KIYIM, "menzil"), lolBlok(KIYIM, "genislik"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case ISIK -> 7 * 20;
			case ALEV -> 12 * 20;
			case TAKIP -> 15 * 20;
			case KIYIM -> 100 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		return slot == KIYIM && v.rAktif;
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). E atılma. */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == TAKIP;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		if (durum.statlar == null) return false;
		if (v.rAktif && (slot == ISIK || slot == ALEV)) return false; // Kıyım sırasında yalnız Amansız Takip
		boolean tamam = switch (slot) {
			case ISIK -> deliciIsik(oyuncu, durum, v);
			case ALEV -> atesliAlev(oyuncu, durum, v);
			case TAKIP -> takip(oyuncu, durum, yon);
			case KIYIM -> kiyim(oyuncu, durum, v);
			default -> false;
		};
		if (tamam) pasifHazirla(oyuncu, durum, v);
		return tamam;
	}

	// --- Pasif: Işık Tetikçisi + Nöbet ----------------------------------------------------------------------------------------

	private void pasifHazirla(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		int sure = (int) Math.round(durum.statlar.veri.pasif.d("sure") * 20);
		v.pasifBitis = level.getGameTime() + sure;
		if (v.pasifGorsel > 0) GorselEfekt.bitir(level, v.pasifGorsel, oyuncu.position());
		v.pasifGorsel = GorselEfekt.varlik(level, SerifNisanci.STIL_SN_KAFA, oyuncu, 0.5, sure);
	}

	private static double pasifOrani(PlayerState durum, LivingEntity hedef) {
		var p = durum.statlar.veri.pasif;
		if (hedef instanceof com.kuzencraft.sampiyonlar.mac.Minyon) return p.d("minyonOrani");
		var esikler = p.dizi("adOraniSeviyeleri");
		int kademe = 1;
		for (int i = 0; i < esikler.size(); i++) if (durum.statlar.seviye >= esikler.get(i).getAsInt()) kademe = i + 1;
		return p.d("adOrani", kademe);
	}

	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		if (v.rAktif) return false; // Kıyım sırasında normal vuruş yok
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		if (durum.statlar != null && simdi <= v.pasifBitis) {
			v.pasifBitis = -1;
			v.ilkAtisGuclu = true;
			if (v.pasifGorsel > 0) GorselEfekt.bitir(level, v.pasifGorsel, oyuncu.position());
			v.pasifGorsel = 0;
			int gecikme = (int) Math.round(durum.statlar.veri.pasif.d("gecikme") * 20);
			Zamanlayici.sonra(oyuncu, gecikme, () -> ikinciAtis(oyuncu, durum, v, hedef));
		}
		return true;
	}

	/** İkinci atış: aynı hedefe (yoksa saldırı menzilinin 50 birim ötesine kadar en yakın hedefe) hedefli mermi. */
	private void ikinciAtis(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity ilk) {
		if (!oyuncu.isAlive() || KitleKontrol.sersemMi(oyuncu) || KitleKontrol.havadaMi(oyuncu)) return;
		LivingEntity hedef = ilk;
		if (!OtomatikSaldiri.hedefOlabilir(oyuncu, hedef)) {
			double r = OtomatikSaldiri.halkaMenzili(oyuncu, durum) + LolVeri.blok(durum.statlar.veri.pasif.d("ekAramaMenzil"));
			hedef = null;
			double en = Double.MAX_VALUE;
			for (LivingEntity e : oyuncu.level().getEntitiesOfClass(LivingEntity.class, oyuncu.getBoundingBox().inflate(r),
					x -> OtomatikSaldiri.hedefOlabilir(oyuncu, x))) {
				double d = e.distanceTo(oyuncu);
				if (d <= r && d < en) {
					en = d;
					hedef = e;
				}
			}
			if (hedef == null) return;
		}
		ServerLevel level = oyuncu.level();
		Vec3 bas = Hedefleme.namlu(oyuncu, 0.6, 0.35, -0.35);
		GorselEfekt.patlama(level, STIL_CT_FLAS, bas, 0.5, 3);
		com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.yayinla(oyuncu, com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.OZEL + ANIM_IKINCI, 0);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.5F, 1.9F);
		HedefliAtis.at(oyuncu, hedef, bas, LolVeri.blok(2800) / 20, STIL_CT_ATIS, 0.5, e -> {
			OtomatikSaldiri.ekVurus(oyuncu, e, pasifOrani(durum, e));
			nobetVurusu(oyuncu, durum, v, e);
			takipKisalt(durum, e);
		});
	}

	/** Işık Tetikçisi isabeti: Amansız Takip beklemesi 1 sn (şampiyonda 2 sn) kısalır. */
	private static void takipKisalt(PlayerState durum, LivingEntity hedef) {
		var p = durum.statlar.veri.pasif;
		double sn = Katilim.sampiyonMu(hedef) && !(hedef instanceof Yapi) ? p.d("eAzalmaSampiyon") : p.d("eAzalma");
		durum.sayaclar[TAKIP] = Math.max(0, durum.sayaclar[TAKIP] - (int) Math.round(sn * 20));
	}

	private static void nobetVurusu(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef) {
		if (v.nobet <= 0 || oyuncu.level().getGameTime() > v.nobetBitis || hedef instanceof Yapi || !hedef.isAlive()) return;
		var p = durum.statlar.veri.pasif;
		v.nobet--;
		Hasar.procHasar(oyuncu, hedef, p.d("nobetHasar") + durum.ad() * p.d("nobetAdOrani"), Hasar.Tur.BUYU);
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		nobetVurusu(oyuncu, durum, v, hedef);
		if (v.ilkAtisGuclu) {
			v.ilkAtisGuclu = false;
			takipKisalt(durum, hedef);
		}
	}

	@Override
	public int saldiriGorseli(ServerPlayer oyuncu, PlayerState durum) {
		return STIL_CT_ATIS;
	}

	@Override
	public double saldiriGorselBoyutu(ServerPlayer oyuncu, PlayerState durum) {
		return 0.3;
	}

	/** Nöbet: menzildeki düşman şampiyon yeni hareketsiz kaldı mı (sersem, kök, havada, bastırma)? */
	private void nobetTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		var p = durum.statlar.veri.pasif;
		double r = LolVeri.blok(p.d("nobetMenzil"));
		long simdi = oyuncu.level().getGameTime();
		Set<LivingEntity> simdiki = new HashSet<>();
		for (LivingEntity e : oyuncu.level().getEntitiesOfClass(LivingEntity.class, oyuncu.getBoundingBox().inflate(r),
				x -> Katilim.sampiyonMu(x) && KitleKontrol.dusmanMi(oyuncu, x) && x.distanceTo(oyuncu) <= r)) {
			if (KitleKontrol.sersemMi(e) || KitleKontrol.kokluMu(e) || KitleKontrol.havadaMi(e) || KitleKontrol.bastirildiMi(e)) simdiki.add(e);
		}
		for (LivingEntity e : simdiki) {
			if (!v.hareketsizler.contains(e)) {
				v.nobet = (int) Math.min(p.d("nobetEnCok"), v.nobet + p.d("nobetVurus"));
				v.nobetBitis = simdi + Math.round(p.d("nobetSure") * 20);
			}
		}
		v.hareketsizler.clear();
		v.hareketsizler.addAll(simdiki);
		if (simdi > v.nobetBitis) v.nobet = 0;
	}

	// --- 1: Delici Işık -------------------------------------------------------------------------------------------------------

	private boolean deliciIsik(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		double hedefMenzil = durum.blok(ISIK, "hedefMenzil") + OtomatikSaldiri.MENZIL_PAYI + 0.6;
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, hedefMenzil, e -> KitleKontrol.dusmanMi(oyuncu, e));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.hedef_yok", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, ISIK)));
			return false;
		}
		ServerLevel level = oyuncu.level();
		var p = durum.statlar.veri.yetenek(ISIK);
		int gecikme = (int) Math.round(LolVeri.seviyeArasi(p.d("gecikmeSv1"), p.d("gecikmeSv18"), durum.statlar.seviye) * 20);
		Vec3 bas0 = oyuncu.getEyePosition().add(0, -0.35, 0);
		Vec3 yon = hedef.getBoundingBox().getCenter().subtract(bas0).normalize(); // hazırlık başında kilitlenir
		KitleKontrol.kokle(oyuncu, gecikme);
		GorselEfekt.varlik(level, SerifNisanci.STIL_SN_NISAN, oyuncu, 0.6, gecikme);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6F, 1.8F);
		Zamanlayici.sonra(oyuncu, gecikme, () -> {
			if (!oyuncu.isAlive() || KitleKontrol.sersemMi(oyuncu) || KitleKontrol.susturulduMu(oyuncu)) return;
			Vec3 bas = oyuncu.getEyePosition().add(0, -0.35, 0);
			double uzunluk = durum.blok(ISIK, "menzil");
			double hasar = durum.d(ISIK, "hasar") + durum.bonusAd() * durum.d(ISIK, "bonusAdOrani");
			for (LivingEntity e : Hedefleme.cizgidekiDusmanlar(oyuncu, bas, yon, uzunluk, durum.blok(ISIK, "genislik") / 2)) {
				Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.FIZIKSEL);
			}
			Vec3 son = Hedefleme.isinSonu(oyuncu, bas, yon, uzunluk);
			GorselEfekt.isin(level, STIL_CT_ISIN, bas.add(yon.scale(0.8)), son, (float) durum.blok(ISIK, "genislik"), 7);
			GorselEfekt.patlama(level, STIL_CT_FLAS, bas.add(yon.scale(0.8)), 1.0, 5);
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.0F, 2.0F);
		});
		return true;
	}

	// --- 2: Ateşli Alev -------------------------------------------------------------------------------------------------------

	private boolean atesliAlev(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 yon = oyuncu.getLookAngle();
		Zamanlayici.sonra(oyuncu, durum.tick(ALEV, "gecikme"), () -> {
			if (!oyuncu.isAlive() || KitleKontrol.sersemMi(oyuncu) || KitleKontrol.susturulduMu(oyuncu)) return;
			Vec3 bas = Hedefleme.namlu(oyuncu, 0.6, 0.35, 0.3);
			boolean[] patladi = {false};
			Mermi.firlat(new Mermi(oyuncu, bas, yon, durum.blok(ALEV, "hiz") / 20, durum.blok(ALEV, "menzil"))
					.genislik(durum.blok(ALEV, "genislik") / 2 + 0.3)
					.gorsel(STIL_CT_ALEV, 0.6F)
					.bitince(p -> {
						if (!patladi[0]) {
							patladi[0] = true;
							alevPatlat(oyuncu, durum, p, yon);
						}
					}));
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.8F, 1.3F);
		});
		return true;
	}

	/** Artı biçimli patlama: yön ve dik yönde ±kol uzunluğu. */
	private void alevPatlat(ServerPlayer oyuncu, PlayerState durum, Vec3 merkez, Vec3 bakis) {
		ServerLevel level = oyuncu.level();
		Vec3 ileri = new Vec3(bakis.x, 0, bakis.z);
		ileri = ileri.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : ileri.normalize();
		Vec3 yan = new Vec3(-ileri.z, 0, ileri.x);
		double kol = durum.blok(ALEV, "capraz"), gen = durum.blok(ALEV, "genislik") / 2;
		double hasar = durum.d(ALEV, "hasar") + durum.ap() * durum.d(ALEV, "apOrani");
		int isaretSure = durum.tick(ALEV, "isaretSure");
		long bitis = level.getGameTime() + isaretSure;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, merkez, kol + 1.5, 3)) {
			Vec3 f = new Vec3(e.getX() - merkez.x, 0, e.getZ() - merkez.z);
			double a = Math.abs(f.dot(ileri)), b = Math.abs(f.dot(yan));
			double pay = gen + e.getBbWidth() / 2;
			boolean icinde = a <= kol + e.getBbWidth() / 2 && b <= pay || b <= kol + e.getBbWidth() / 2 && a <= pay;
			if (!icinde) continue;
			Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
			Isaret eski = ISARETLER.get(e);
			if (eski != null && eski.gorsel() > 0) GorselEfekt.bitir(level, eski.gorsel(), e.position());
			ISARETLER.put(e, new Isaret(oyuncu, bitis, GorselEfekt.varlik(level, STIL_CT_ISARET, e, 1, isaretSure)));
		}
		Vec3 m = merkez.add(0, 0.2, 0);
		GorselEfekt.isin(level, STIL_CT_HAC, m.subtract(ileri.scale(kol)), m.add(ileri.scale(kol)), (float) (gen * 2), 10);
		GorselEfekt.isin(level, STIL_CT_HAC, m.subtract(yan.scale(kol)), m.add(yan.scale(kol)), (float) (gen * 2), 10);
		level.playSound(null, merkez.x, merkez.y, merkez.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
	}

	/** İşaretli hedefe Çifte Tabanca ya da dostu hasar verince Çifte Tabanca hız kazanır. */
	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (hasar <= 0 || ISARETLER.isEmpty()) return;
		Isaret i = ISARETLER.get(hedef);
		if (i == null) return;
		ServerPlayer sahip = i.sahip();
		if (sahip.isRemoved() || sahip.level().getGameTime() > i.bitis()) {
			ISARETLER.remove(hedef);
			return;
		}
		if (!(kaynak.getEntity() instanceof ServerPlayer vuran) || vuran != sahip && !KitleKontrol.dostMu(sahip, vuran)) return;
		PlayerState durum = AbilityManager.durumVarsa(sahip, this);
		if (durum == null || durum.statlar == null) return;
		durum.statlar.geciciEkle("hareketDuz", "ct_alev", durum.d(ALEV, "hareket"), durum.tick(ALEV, "hareketSure"), sahip.level().getGameTime());
	}

	// --- 3: Amansız Takip -------------------------------------------------------------------------------------------------------

	private boolean takip(ServerPlayer oyuncu, PlayerState durum, Vec3 yon) {
		Vec3 d = yon;
		if (d.lengthSqr() < 1.0E-4) {
			Vec3 b = oyuncu.getLookAngle();
			d = new Vec3(b.x, 0, b.z);
		}
		d = d.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : d.normalize();
		double mesafe = durum.blok(TAKIP, "menzil"), hiz = durum.blok(TAKIP, "hiz") / 20;
		ServerLevel level = oyuncu.level();
		int[] sayac = {0};
		Hareket.atilDuvarAsar(oyuncu, oyuncu.position().add(d.scale(mesafe)), hiz, (int) Math.ceil(mesafe / hiz) + 6, null, p -> {
			if (sayac[0]++ % 2 == 0) GorselEfekt.patlama(level, STIL_CT_FLAS, p.add(0, 1.0, 0), 0.6, 4);
		});
		durum.statlar.sonrakiSaldiri = 0; // saldırı zamanlayıcısı sıfırlanır
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 1.0F, 1.2F);
		return true;
	}

	// --- 4: Kıyım ----------------------------------------------------------------------------------------------------------------

	private boolean kiyim(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		if (v.rAktif) {
			// Tekrar basış: 0,75 sn sonra kanalı bitirir (bekleme zaten başladı)
			if (level.getGameTime() - v.rBas >= durum.tick(KIYIM, "tekrarSure")) Kanal.kes(oyuncu);
			return false;
		}
		v.rYon = oyuncu.getLookAngle();
		v.rAktif = true;
		v.rBas = level.getGameTime();
		v.rAtilan = 0;
		v.rToplam = (int) Math.round(durum.d(KIYIM, "atis") * (1 + durum.d(KIYIM, "kritikAtis") * durum.statlar.kritik()));
		// 3B model: seri atış klibi kanal kadar sürer; erken biterse (tekrar basış, kesilme) durur
		Runnable bitti = () -> {
			v.rAktif = false;
			com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.dur(oyuncu, KIYIM);
		};
		Kanal.baslat(oyuncu, durum.tick(KIYIM, "sure"), false, null, bitti, bitti);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 1.6F);
		return true;
	}

	private void kiyimAtis(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double yan = LolVeri.blok(durum.d(KIYIM, "yanKayma")) * (v.rAtilan % 2 == 0 ? 1 : -1);
		Vec3 duz = new Vec3(v.rYon.x, 0, v.rYon.z);
		Vec3 sag = duz.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : new Vec3(-duz.z, 0, duz.x).normalize();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.35, 0).add(v.rYon.scale(0.6)).add(sag.scale(yan));
		double hasar = durum.d(KIYIM, "hasar") + durum.ad() * durum.d(KIYIM, "adOrani") + durum.ap() * durum.d(KIYIM, "apOrani");
		double minyon = durum.d(KIYIM, "minyonCarpani");
		Mermi.firlat(new Mermi(oyuncu, bas, v.rYon, durum.blok(KIYIM, "hiz") / 20, durum.blok(KIYIM, "menzil"))
				.genislik(durum.blok(KIYIM, "genislik") / 2 + 0.3)
				.gorsel(STIL_CT_KIYIM, 0.35F)
				.isabet((e, m) -> Hasar.yetenek(oyuncu, e, e instanceof com.kuzencraft.sampiyonlar.mac.Minyon ? hasar * minyon : hasar, Hasar.Tur.FIZIKSEL)));
		if (v.rAtilan % 2 == 0) {
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.5F, 2.0F);
		}
	}

	// --- Tick / HUD ---------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		nobetTick(oyuncu, durum, v);
		if (v.rAktif && v.rToplam > 0) {
			double aralik = durum.tick(KIYIM, "sure") / (double) v.rToplam;
			long gecen = simdi - v.rBas;
			while (v.rAtilan < v.rToplam && v.rAtilan * aralik <= gecen) {
				kiyimAtis(oyuncu, durum, v);
				v.rAtilan++;
			}
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		Kanal.kes(oyuncu);
		Zamanlayici.temizle(oyuncu);
		if (v.pasifGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.pasifGorsel, oyuncu.position());
		ISARETLER.values().removeIf(i -> i.sahip() == oyuncu);
	}

	@Override
	public void macTemizligi(List<ServerPlayer> oyuncular) {
		ISARETLER.clear();
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return oyuncu.level().getGameTime() <= v.nobetBitis ? v.nobet : 0;
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, 0, 0, v.rAktif ? 1 : 0};
	}

	// --- Testler için -----------------------------------------------------------------------------------------------------------

	public static boolean pasifHazir(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return oyuncu.level().getGameTime() <= v.pasifBitis;
	}

	public static int nobet(PlayerState durum) {
		Veri v = durum.veri();
		return v.nobet;
	}

	public static int kiyimAtilan(PlayerState durum) {
		Veri v = durum.veri();
		return v.rAtilan;
	}

	public static int kiyimToplam(PlayerState durum) {
		Veri v = durum.veri();
		return v.rToplam;
	}

	public static boolean kiyimSuruyor(PlayerState durum) {
		Veri v = durum.veri();
		return v.rAktif;
	}

	public static boolean isaretli(LivingEntity e) {
		return ISARETLER.containsKey(e);
	}
}
