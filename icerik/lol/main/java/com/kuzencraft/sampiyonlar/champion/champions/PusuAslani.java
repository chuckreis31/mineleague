package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Kamuflaj;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.SicramaVurusu;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.mac.Cali;
import com.kuzencraft.sampiyonlar.mac.EkGorus;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.OrmanYavrusu;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Rengar (Parti 23): kemik dişli bıçağıyla avlanan aslan başlı yırtıcı; çalıdan ve kamuflajdan avına sıçrar.
 * <ul>
 *   <li>Pasif – Görünmez Yırtıcı: çalıdayken (çıkınca 0,35 sn daha) ya da kamuflajdayken vuruş menzili büyür, vuruş hedefe
 *       sıçrayarak gelir (ortak {@link SicramaVurusu}). Vahşet: temel yetenekler ve sıçrama 1 yük verir (en çok 4); 4 yükte
 *       sonraki temel yetenek hepsini harcayıp güçlenir, beklemedeyken de kullanılır (beklemeye dokunmaz) ve kısa hız verir.</li>
 *   <li>1 – Yabani (Q): sonraki 2 vuruş hızlanır; ilki ek fiziksel hasar, saldırı zamanlayıcısını sıfırlar. Güçlü: daha çok
 *       hasar ve vuruştan sonra büyük saldırı hızı.</li>
 *   <li>2 – Savaş Kükremesi (W): çevreye büyü hasarı, son 1,5 sn'de alınan hasarın bir kısmını iyileştirir (gri can). Güçlü:
 *       daha çok hasar + kitle kontrolünden arınma.</li>
 *   <li>3 – Bola Atışı (E): ilk düşmana fiziksel hasar, yavaşlatma ve açığa çıkarma. Güçlü: kök.</li>
 *   <li>4 – Av Heyecanı (R): hız; 2 sn sonra kamuflaj (ortak {@link Kamuflaj}) ve sıçrama; en yakın rakip şampiyonu tespit edip
 *       süre boyunca açığa çıkarır; sonraki vuruş ek hasar + zırh azaltma. Vuruş ya da Q dışındaki yetenek R'yi bitirir.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → pusu_aslani}).
 */
@KayitSirasi(73)
@StilAraligi(23300)
public class PusuAslani extends Champion {
	// Görsel stiller (23300-23399; çizimleri istemcide client/efekt/stil/PusuAslaniEfektleri)
	public static final int STIL_PA_SICRAMA = 23301;  // sıçrama izi (ışın)
	public static final int STIL_PA_PENCE = 23302;    // sıçrama / Q vuruş darbesi (patlama)
	public static final int STIL_PA_Q = 23303;        // Yabani hazır: bıçakta kızıl parıltı (varlık)
	public static final int STIL_PA_KUKREME = 23304;  // Savaş Kükremesi dalgası (patlama)
	public static final int STIL_PA_BOLA = 23305;     // dönen bola (mermi)
	public static final int STIL_PA_BOLA_SARIM = 23306; // bola dolanması: yavaşlatma / kök (varlık)
	public static final int STIL_PA_R = 23307;        // Av Heyecanı: av izi ve göz parıltısı (varlık)
	public static final int STIL_PA_ISARET = 23308;   // tespit edilen av: başın üstünde göz işareti (varlık)
	public static final int STIL_PA_VAHSET = 23309;   // 4 Vahşet: kızıl yele parıltısı (varlık)
	public static final int STIL_PA_GUCLU = 23310;    // güçlü yetenek patlaması (patlama)

	private static final int YABANI = 0, KUKREME = 1, BOLA = 2, AV = 3;

	public PusuAslani() {
		super("pusu_aslani", "Rengar");
	}

	static final class Veri {
		int vahset;
		long vahsetBitis;
		long savasSon = Long.MIN_VALUE / 2;
		long pusuSon = Long.MIN_VALUE / 2;
		// Q
		int qKalan;
		long qBitis;
		boolean qIlk, qGuclu;
		int qGorsel = -1;
		// W: gri can kaydı {tick, LoL hasarı × oran}
		final ArrayDeque<double[]> gri = new ArrayDeque<>();
		// R
		boolean rAktif, rKamuflaj, rVurus;
		long rBas, rBitis, rVurusBitis;
		int rGorsel = -1;
		int isaretli = -1;
		final Map<Integer, Integer> isaretGorsel = new HashMap<>();
		int vahsetGorsel = -1;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Yabani", "Savaş Kükremesi", "Bola Atışı", "Av Heyecanı"};
	}

	@Override
	public String rol() {
		return "Suikastçı · Dövüşçü";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Görünmez Yırtıcı",
				"Çalıdayken (çıkınca 0,35 sn daha) ya da kamuflajdayken vuruş menzilin 13 blok olur ve hedefe sıçrayarak vurursun. "
						+ "Temel yetenekler ve sıçrama 1 Vahşet verir (en çok 4; 10 sn savaş dışında söner). 4 Vahşette sonraki temel "
						+ "yeteneğin hepsini harcar, güçlenir, beklemedeyken de kullanılır ve 1,5 sn %30-50 hareket hızı verir."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Sonraki 2 vuruşun 3 sn içinde %40 hızlanır; ilki 20-160 (+%5 SG) ek fiziksel vurur, saldırı sırasını sıfırlar. "
						+ "Güçlü: 35-240 (+%20 SG) ek fiziksel ve vuruştan sonra 5 sn %50-101 saldırı hızı. (6-4 sn)",
				"Kükrersin: çevrendeki (8 blok) düşmanlara 50-170 (+%80 YG) büyü (canavara +65-130); son 1,5 sn'de aldığın hasarın "
						+ "%50'si (canavardan %100) kadar iyileşirsin. Güçlü: 50-220 (+%80 YG) büyü ve kitle kontrolünden arınırsın. (16-10 sn)",
				"Bakış yönüne bola atarsın (18 blok): ilk düşmana 55-235 (+%80 bonus SG) fiziksel, 1,75 sn %30-90 yavaşlatma, 2 sn "
						+ "açığa çıkarma. Güçlü: 50-305 (+%80 bonus SG) ve yavaşlatma yerine 1,75 sn kök. (10 sn)",
				"12-20 sn %40-60 hareket hızı; 2 sn sonra kamuflaja girersin (sıçrayabilirsin). 45-62 bloktaki en yakın rakip şampiyonu "
						+ "tespit edip süre boyunca açığa çıkarırsın. Sonraki vuruşun +%100 SG fiziksel ve 4 sn 15-25 zırh azaltma. "
						+ "Vuruş ya da Yabani dışındaki yetenek etkiyi bitirir. (100-80 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case KUKREME -> Nisan.cevre(lolBlok(KUKREME, "yaricap"));
			case BOLA -> Nisan.cizgi(lolBlok(BOLA, "menzil"), lolBlok(BOLA, "genislik"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case YABANI -> 6 * 20;
			case KUKREME -> 16 * 20;
			case BOLA -> 10 * 20;
			case AV -> 100 * 20;
			default -> 0;
		};
	}

	private static int seviye(PlayerState durum) {
		return durum.statlar == null ? 18 : durum.statlar.seviye;
	}

	private static Vec3 orta(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() * 0.5, 0);
	}

	private LolVeri.Yetenek pasifVeri() {
		return LolVeri.get(id()).pasif;
	}

	// --- Vahşet ---------------------------------------------------------------------------------------------------------------

	private int enCok() {
		return (int) pasifVeri().d("enCok");
	}

	/** Bir Vahşet yükü (en çok 4); süresi 1 sn, savaştayken (son 10 sn'de hasar) sönmez. */
	private void vahsetEkle(ServerPlayer oyuncu, Veri v) {
		long simdi = oyuncu.level().getGameTime();
		if (v.vahset < enCok()) v.vahset++;
		v.vahsetBitis = Math.max(v.vahsetBitis, simdi + 20);
	}

	/** 4 Vahşet varsa harcar (güçlü yetenek) ve hız verir. @return güçlendi mi */
	private boolean guclenme(ServerPlayer oyuncu, PlayerState durum, Veri v, int slot) {
		if (v.vahset < enCok() || slot >= AV) return false;
		v.vahset = 0;
		long simdi = oyuncu.level().getGameTime();
		var p = pasifVeri();
		if (durum.statlar != null) {
			durum.statlar.geciciEkle("hareket", "pa_guclu_hiz", LolVeri.zamanTablosu(p.dizi("guclenmeHiz"), seviye(durum)),
					(int) Math.round(p.d("guclenmeHizSure") * 20), simdi);
		}
		// Güçlü yetenek ek kullanımdır: beklemeye dokunmaz (motor kullanımdan sonra beklemeyi kurar, bir tick sonra geri alınır)
		int once = durum.sayaclar[slot], onceMaks = durum.maksSayaclar[slot];
		Zamanlayici.sonra(oyuncu, 1, () -> {
			durum.sayaclar[slot] = Math.max(0, once - 1);
			durum.maksSayaclar[slot] = onceMaks;
		});
		GorselEfekt.patlama(oyuncu.level(), STIL_PA_GUCLU, oyuncu.position().add(0, 1.0, 0), 1.6, 10);
		return true;
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		return slot < AV && v.vahset >= enCok();
	}

	// --- Pasif: Görünmez Yırtıcı ------------------------------------------------------------------------------------------------

	/** Sıçrayabilir mi: çalıda (ya da 0,35 sn önce çalıdaydı) ya da kamuflajda, kök/yere bağlı değil. */
	private boolean pusu(ServerPlayer oyuncu, Veri v) {
		long simdi = oyuncu.level().getGameTime();
		if (Cali.icinde(oyuncu) || Kamuflaj.aktif(oyuncu)) v.pusuSon = simdi;
		return simdi - v.pusuSon <= Math.round(pasifVeri().d("caliKalma") * 20) && SicramaVurusu.sicrayabilir(oyuncu);
	}

	@Override
	public double ekSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		return azamiEkSaldiriMenzili(oyuncu, durum);
	}

	@Override
	public double azamiEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		double ek = v.qIlk && v.qKalan > 0 ? durum.blok(YABANI, "ekMenzil") : 0;
		if (pusu(oyuncu, v)) ek += LolVeri.blok(pasifVeri().d("sicramaMenzil"));
		return ek;
	}

	@Override
	public double surekliEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return azamiEkSaldiriMenzili(oyuncu, durum);
	}

	/** Pusudayken yakın menzilin ötesindeki hedefe vuruş sıçramadır (motorun mermisi yerine {@link #ozelUzakSaldiri}). */
	@Override
	public boolean uzakSaldiri(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		if (durum.statlar == null || !pusu(oyuncu, v)) return false;
		double mesafe = oyuncu.getEyePosition().distanceTo(hedef.getBoundingBox().getCenter()) - hedef.getBbWidth() * 0.5;
		return mesafe > OtomatikSaldiri.temelMenzil(durum.statlar) + OtomatikSaldiri.MENZIL_PAYI + 0.5;
	}

	@Override
	public boolean ozelUzakSaldiri(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		Vec3 bas = oyuncu.position();
		double hiz = LolVeri.blok(pasifVeri().d("sicramaHiz")) / 20;
		Hasar.Tur tur = Hasar.Tur.FIZIKSEL;
		if (SicramaVurusu.baslat(oyuncu, hedef, hiz, hasar, tur, kritik, null)) {
			vahsetEkle(oyuncu, v);
			v.savasSon = level.getGameTime();
			sonSicrama = level.getGameTime();
			GorselEfekt.isin(level, STIL_PA_SICRAMA, bas.add(0, 1.0, 0), orta(hedef), 0.7, 8);
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GOAT_LONG_JUMP, SoundSource.PLAYERS, 1.0F, 0.8F);
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.POLAR_BEAR_WARNING, SoundSource.PLAYERS, 0.9F, 0.6F);
		}
		return true; // sıçrayamadıysa vuruş boşa gider (yakın dövüşçü mermi atmaz)
	}

	/** Testler için: son sıçramanın başladığı oyun zamanı. */
	public static long sonSicrama = -1;

	/** Testler için: pusu (sıçrama) hazır mı. */
	public static boolean pusuHazir(ServerPlayer oyuncu, PlayerState durum) {
		return ((PusuAslani) durum.sampiyon).pusu(oyuncu, durum.veri());
	}

	// --- Normal vuruş kancaları -------------------------------------------------------------------------------------------------

	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		if (v.rAktif) {
			// Av Heyecanı vuruşla biter; ek hasar ve zırh azaltma vuruş değince (sıçramanın sonunda)
			v.rVurus = true;
			v.rVurusBitis = oyuncu.level().getGameTime() + 60;
			rBitir(oyuncu, durum, v);
		}
		return true;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		v.savasSon = simdi;
		// Yabani: ilk vuruş ek hasar
		if (v.qKalan > 0 && simdi <= v.qBitis) {
			if (v.qIlk) {
				v.qIlk = false;
				double ek = yabaniHasari(durum, v.qGuclu);
				if (hedef instanceof Yapi) ek *= durum.d(YABANI, "yapiCarpani");
				Hasar.procHasar(oyuncu, hedef, ek, Hasar.Tur.FIZIKSEL);
				sonQ = ek;
				if (v.qGuclu && durum.statlar != null) {
					durum.statlar.geciciEkle("saldiriHizi", "pa_q_guclu", gucluSaldiriHizi(durum), durum.tick(YABANI, "gucluSHSure"), simdi);
				} else {
					vahsetEkle(oyuncu, v);
				}
				GorselEfekt.patlama(level, STIL_PA_PENCE, orta(hedef), v.qGuclu ? 1.6 : 1.2, 8);
				level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 0.8F);
				qGorselBitir(oyuncu, v);
			}
			if (--v.qKalan <= 0) qBitir(oyuncu, durum, v);
		}
		// Av Heyecanı vuruşu
		if (v.rVurus && simdi <= v.rVurusBitis && !(hedef instanceof Yapi)) {
			v.rVurus = false;
			double ek = (durum.statlar == null ? 0 : durum.statlar.ad()) * durum.d(AV, "adOrani");
			Hasar.procHasar(oyuncu, hedef, ek, Hasar.Tur.FIZIKSEL);
			Statlar hs = Hasar.statlar(hedef);
			if (hs != null) hs.geciciEkle("zirh", "pa_r_zirh", -durum.d(AV, "zirhAzaltma"), durum.tick(AV, "zirhSure"), simdi);
			sonR = ek;
			GorselEfekt.patlama(level, STIL_PA_PENCE, orta(hedef), 1.8, 10);
		}
	}

	/** Yabani'nın ek hasarı (güçlü: seviyeye göre). */
	public double yabaniHasari(PlayerState durum, boolean guclu) {
		double ad = durum.statlar == null ? 0 : durum.statlar.ad();
		if (guclu) {
			return LolVeri.kirilmali(durum.d(YABANI, "gucluHasar1"), LolVeri.get(id()).yetenek(YABANI).dizi("gucluArtislari"),
					seviye(durum)) + ad * durum.d(YABANI, "gucluAdOrani");
		}
		return durum.d(YABANI, "hasar") + ad * durum.d(YABANI, "adOrani");
	}

	private double gucluSaldiriHizi(PlayerState durum) {
		return LolVeri.kirilmali(durum.d(YABANI, "gucluSH1"), LolVeri.get(id()).yetenek(YABANI).dizi("gucluSHArtislari"), seviye(durum));
	}

	/** Testler için: son Yabani ek hasarı, son Av Heyecanı vuruş ek hasarı. */
	public static double sonQ, sonR;

	// --- Yetenekler ----------------------------------------------------------------------------------------------------------

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		if (slot == AV) return av(oyuncu, durum, v);
		if (slot != YABANI && v.rAktif) rBitir(oyuncu, durum, v); // Yabani dışındaki yetenek Av Heyecanı'nı bitirir
		boolean guclu = guclenme(oyuncu, durum, v, slot);
		boolean tamam = switch (slot) {
			case YABANI -> yabani(oyuncu, durum, v, guclu);
			case KUKREME -> kukreme(oyuncu, durum, v, guclu);
			case BOLA -> bola(oyuncu, durum, v, guclu);
			default -> false;
		};
		if (tamam && !guclu && slot != YABANI) vahsetEkle(oyuncu, v); // Yabani'nınki ilk vuruşta
		return tamam;
	}

	// 1: Yabani

	private boolean yabani(ServerPlayer oyuncu, PlayerState durum, Veri v, boolean guclu) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		v.qKalan = (int) durum.d(YABANI, "vurus");
		v.qBitis = simdi + durum.tick(YABANI, "sure");
		v.qIlk = true;
		v.qGuclu = guclu;
		if (durum.statlar != null) {
			durum.statlar.geciciEkle("saldiriHizi", "pa_q", durum.d(YABANI, "saldiriHizi"), durum.tick(YABANI, "sure"), simdi);
			durum.statlar.sonrakiSaldiri = simdi; // saldırı zamanlayıcısı sıfırlanır
		}
		qGorselBitir(oyuncu, v);
		v.qGorsel = GorselEfekt.varlik(level, STIL_PA_Q, oyuncu, guclu ? 1.4 : 1, durum.tick(YABANI, "sure"));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.POLAR_BEAR_WARNING, SoundSource.PLAYERS, 0.8F, guclu ? 0.5F : 0.9F);
		return true;
	}

	private void qGorselBitir(ServerPlayer oyuncu, Veri v) {
		if (v.qGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.qGorsel, oyuncu.position());
		v.qGorsel = -1;
	}

	private void qBitir(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.qKalan = 0;
		v.qIlk = false;
		if (durum.statlar != null) durum.statlar.geciciKaldir("pa_q");
		qGorselBitir(oyuncu, v);
	}

	// 2: Savaş Kükremesi

	private boolean kukreme(ServerPlayer oyuncu, PlayerState durum, Veri v, boolean guclu) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		double r = durum.blok(KUKREME, "yaricap");
		double ap = durum.ap();
		double h = guclu
				? LolVeri.kirilmali(durum.d(KUKREME, "gucluHasar1"), LolVeri.get(id()).yetenek(KUKREME).dizi("gucluArtislari"), seviye(durum))
						+ ap * durum.d(KUKREME, "apOrani")
				: durum.d(KUKREME, "hasar") + ap * durum.d(KUKREME, "apOrani");
		double canavarEk = LolVeri.seviyeArasi(durum.d(KUKREME, "canavarHasar1"), durum.d(KUKREME, "canavarHasar18"), seviye(durum));
		int vurulan = 0;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 3)) {
			if (e instanceof Yapi) continue;
			Hasar.yetenek(oyuncu, e, h + (OrmanYavrusu.canavarMi(e) ? canavarEk : 0), Hasar.Tur.BUYU);
			vurulan++;
		}
		if (vurulan > 0) v.savasSon = simdi;
		double iyilesme = griCan(v, simdi, durum);
		if (iyilesme > 0) Destek.iyilestir(oyuncu, (float) iyilesme);
		v.gri.clear();
		if (guclu) KitleKontrol.arindir(oyuncu);
		sonW = new double[] {h, vurulan, iyilesme};
		GorselEfekt.patlama(level, STIL_PA_KUKREME, oyuncu.position().add(0, 1.0, 0), r, 14);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1.2F, guclu ? 0.8F : 1.1F);
		return true;
	}

	/** Gri can: son {@code griSure} sn'de alınan (oranlanmış) hasarın toplamı (LoL). */
	private double griCan(Veri v, long simdi, PlayerState durum) {
		long sinir = simdi - durum.tick(KUKREME, "griSure");
		v.gri.removeIf(g -> g[0] < sinir);
		double t = 0;
		for (double[] g : v.gri) t += g[1];
		return t;
	}

	/** Testler için: son kükreme {hasar, vurulan, iyileşme (LoL)}. */
	public static double[] sonW;

	/** Testler için: şu anki gri can (LoL). */
	public static double griCanTest(ServerPlayer oyuncu, PlayerState durum) {
		return ((PusuAslani) durum.sampiyon).griCan(durum.veri(), oyuncu.level().getGameTime(), durum);
	}

	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (!(hedef instanceof ServerPlayer p) || hasar <= 0) return;
		PlayerState durum = AbilityManager.durumVarsa(p, this);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		long simdi = p.level().getGameTime();
		v.savasSon = simdi;
		boolean canavar = kaynak.getEntity() instanceof LivingEntity le && OrmanYavrusu.canavarMi(le);
		double oran = durum.d(KUKREME, canavar ? "griCanavarOran" : "griOran");
		v.gri.addLast(new double[] {simdi, Hasar.lolCan(p, hasar) * oran});
		while (v.gri.size() > 64) v.gri.removeFirst();
	}

	@Override
	public void vurdu(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, DamageSource kaynak, float hasar) {
		Veri v = durum.veri();
		v.savasSon = oyuncu.level().getGameTime();
	}

	// 3: Bola Atışı

	private boolean bola(ServerPlayer oyuncu, PlayerState durum, Veri v, boolean guclu) {
		ServerLevel level = oyuncu.level();
		Vec3 yon = Hedefleme.duzBakis(oyuncu);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8F, 1.4F);
		Zamanlayici.sonra(oyuncu, durum.tick(BOLA, "gecikme"), () -> {
			if (!oyuncu.isAlive()) return;
			double bonusAd = durum.statlar == null ? 0 : durum.statlar.bonusAd();
			double h = (guclu
					? LolVeri.kirilmali(durum.d(BOLA, "gucluHasar1"), LolVeri.get(id()).yetenek(BOLA).dizi("gucluArtislari"), seviye(durum))
					: durum.d(BOLA, "hasar")) + bonusAd * durum.d(BOLA, "bonusAdOrani");
			Mermi.firlat(new Mermi(oyuncu, Hedefleme.namlu(oyuncu, 0.6, 0.3, 0.2), yon, durum.blok(BOLA, "hiz") / 20, durum.blok(BOLA, "menzil"))
					.genislik(durum.blok(BOLA, "genislik") / 2 + 0.2)
					.maksIsabet(1)
					.filtre(e -> !(e instanceof Yapi))
					.gorsel(STIL_PA_BOLA, guclu ? 0.7F : 0.55F)
					.isabet((e, m) -> {
						Hasar.yetenek(oyuncu, e, h, Hasar.Tur.FIZIKSEL);
						v.savasSon = oyuncu.level().getGameTime();
						int kk = guclu ? durum.tick(BOLA, "kokSure") : durum.tick(BOLA, "yavasSure");
						if (e.isAlive()) {
							if (guclu) KitleKontrol.kokle(e, kk);
							else KitleKontrol.yavaslat(e, kk, durum.d(BOLA, "yavas"));
						}
						String takim = Takimlar.takimi(oyuncu);
						if (takim != null) EkGorus.aciga(takim, e, Mac.oyunSuresi() + durum.tick(BOLA, "acigaSure"));
						GorselEfekt.varlik(oyuncu.level(), STIL_PA_BOLA_SARIM, e, guclu ? 1.3 : 1, kk);
						sonE = new double[] {h, guclu ? 1 : 0};
						oyuncu.level().playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.WOLF_SHAKE, SoundSource.PLAYERS, 1.2F, 0.7F);
					}));
			oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 1.0F, 0.7F);
		});
		return true;
	}

	/** Testler için: son bola {hasar, güçlü mü (1/0)}. */
	public static double[] sonE;

	// 4: Av Heyecanı

	private boolean av(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.rAktif) return false;
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		int sure = durum.tick(AV, "sure");
		v.rAktif = true;
		v.rKamuflaj = false;
		v.rBas = simdi;
		v.rBitis = simdi + sure;
		v.isaretli = -1;
		if (durum.statlar != null) durum.statlar.geciciEkle("hareket", "pa_r", durum.d(AV, "hiz"), sure, simdi);
		if (v.rGorsel >= 0) GorselEfekt.bitir(level, v.rGorsel, oyuncu.position());
		v.rGorsel = GorselEfekt.varlik(level, STIL_PA_R, oyuncu, 1, sure);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.POLAR_BEAR_WARNING, SoundSource.PLAYERS, 1.2F, 0.6F);
		return true;
	}

	private void avTick(ServerPlayer oyuncu, PlayerState durum, Veri v, long simdi) {
		if (simdi >= v.rBitis) {
			rBitir(oyuncu, durum, v);
			return;
		}
		if (!v.rKamuflaj && simdi - v.rBas >= durum.tick(AV, "gizlenme")) {
			v.rKamuflaj = true;
			Kamuflaj.ver(oyuncu, (int) (v.rBitis - simdi), durum.blok(AV, "acigaMenzil"));
			oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.7F, 0.6F);
		}
		if (simdi % 5 != 0) return;
		// En yakın rakip şampiyon: süre boyunca açığa çıkar, işaretlenir
		double menzil = durum.blok(AV, "tespitMenzil");
		LivingEntity en = null;
		double enIyi = menzil * menzil;
		for (LivingEntity e : oyuncu.level().getEntitiesOfClass(LivingEntity.class, oyuncu.getBoundingBox().inflate(menzil, 16, menzil),
				x -> x != oyuncu && x.isAlive() && Katilim.sampiyonMu(x) && KitleKontrol.dusmanMi(oyuncu, x))) {
			double d = e.distanceToSqr(oyuncu);
			if (d <= enIyi) {
				enIyi = d;
				en = e;
			}
		}
		if (en == null) return;
		int kalan = (int) (v.rBitis - simdi);
		if (en.getId() != v.isaretli) {
			v.isaretli = en.getId();
			String takim = Takimlar.takimi(oyuncu);
			if (takim != null) EkGorus.aciga(takim, en, Mac.oyunSuresi() + kalan);
			if (!v.isaretGorsel.containsKey(en.getId())) v.isaretGorsel.put(en.getId(), GorselEfekt.varlik(oyuncu.level(), STIL_PA_ISARET, en, 1, kalan));
			oyuncu.level().playSound(null, en.getX(), en.getY(), en.getZ(), SoundEvents.FOX_TELEPORT, SoundSource.PLAYERS, 0.6F, 0.6F);
		}
	}

	private void rBitir(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (!v.rAktif) return;
		v.rAktif = false;
		v.rKamuflaj = false;
		Kamuflaj.kaldir(oyuncu);
		if (durum.statlar != null) durum.statlar.geciciKaldir("pa_r");
		ServerLevel level = oyuncu.level();
		if (v.rGorsel >= 0) GorselEfekt.bitir(level, v.rGorsel, oyuncu.position());
		v.rGorsel = -1;
		for (int id : v.isaretGorsel.values()) GorselEfekt.bitir(level, id, oyuncu.position());
		v.isaretGorsel.clear();
	}

	/** Testler için: Av Heyecanı sürüyor mu, kamuflaja girdi mi, işaretli rakip (yoksa -1). */
	public static boolean avAktif(PlayerState durum) {
		Veri v = durum.veri();
		return v.rAktif;
	}

	public static int isaretli(PlayerState durum) {
		Veri v = durum.veri();
		return v.rAktif ? v.isaretli : -1;
	}

	// --- Tick / HUD ----------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		// Vahşet: 1 sn sürer, savaştayken (son 10 sn hasar) sönmez
		if (v.vahset > 0) {
			long bitis = Math.max(v.vahsetBitis, v.savasSon + Math.round(pasifVeri().d("savasSure") * 20));
			if (simdi > bitis) v.vahset = 0;
		}
		if (v.qKalan > 0 && simdi > v.qBitis) qBitir(oyuncu, durum, v);
		if (v.rVurus && simdi > v.rVurusBitis) v.rVurus = false;
		if (v.rAktif) avTick(oyuncu, durum, v, simdi);
		pusu(oyuncu, v); // çalıdan çıkış anını kaydeder
		boolean dolu = v.vahset >= enCok();
		if (dolu && v.vahsetGorsel < 0) v.vahsetGorsel = GorselEfekt.varlik(level, STIL_PA_VAHSET, oyuncu, 1, 20 * 600);
		else if (!dolu && v.vahsetGorsel >= 0) {
			GorselEfekt.bitir(level, v.vahsetGorsel, oyuncu.position());
			v.vahsetGorsel = -1;
		}
	}

	private void sifirla(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		rBitir(oyuncu, durum, v);
		qBitir(oyuncu, durum, v);
		v.vahset = 0;
		v.rVurus = false;
		v.gri.clear();
		if (v.vahsetGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.vahsetGorsel, oyuncu.position());
		v.vahsetGorsel = -1;
	}

	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.veri instanceof Veri v) sifirla(oyuncu, durum, v);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum != null && durum.veri instanceof Veri v) sifirla(oyuncu, durum, v);
	}

	@Override
	public com.kuzencraft.sampiyonlar.stat.KaynakCubugu.Yuk kaynakYuku(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return new com.kuzencraft.sampiyonlar.stat.KaynakCubugu.Yuk(v.vahset, enCok());
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.vahset;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.pusu_aslani", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {v.qKalan > 0 ? 1 : 0, 0, 0, v.rAktif ? 1 : 0};
	}

	/** Testler için: Vahşet yükünü ayarla / oku. */
	public static void vahsetAyarla(PlayerState durum, int yuk) {
		Veri v = durum.veri();
		v.vahset = yuk;
		v.vahsetBitis = Long.MAX_VALUE / 4;
	}

	public static int vahset(PlayerState durum) {
		Veri v = durum.veri();
		return v.vahset;
	}
}
