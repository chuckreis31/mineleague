package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.GeceAvcisi;
import com.kuzencraft.sampiyonlar.champion.champions.HancerDansci;
import com.kuzencraft.sampiyonlar.champion.champions.KralMuhafizi;
import com.kuzencraft.sampiyonlar.champion.champions.RuzgarKilici;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Yol haritasındaki "uygulanmamış LoL ayrıntıları" (wiki, Kasım 2026): Gece Avcısı pasif hızı ve R uzaması, Kral Muhafızı E
 * dönüş sayısı/zırh kırma ve W yığınları, Güneş Muhafızı W sabit azaltma, Kurt Avcı Q tut, Kılıç Ustası Q dönüş yeri, Zincir
 * Bekçisi Q sonrası kendine yavaşlatma, Taş Dev W menzil, Hançer Dansçısı Lotus kesilmesi, Peri Cadısı W mermisi.
 * Hedefler antrenman kuklası; oyuncu güneye (+Z) bakar.
 */
public class YetenekAyrintiTest extends TestTabani {
	public YetenekAyrintiTest() {
		super("AYRINTI");
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runCommand("effect give @a minecraft:resistance infinite 255 true");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));

			geceAvcisi();
			kralMuhafizi();
			gunesMuhafizi();
			kurtAvci();
			kilicUstasi();
			zincirBekcisi();
			tasDev();
			hancerDansci();
			periCadisi();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Yetenek ayrıntı testleri başarısız: " + hatalar);
	}

	private void geceAvcisi() {
		hazirla("gece_avcisi");
		kukla(0, 10);
		c.waitTicks(8);
		double hiz = s.computeOnServer(sv -> GeceAvcisi.pasifHizi(durum(sv)));
		kontrol("GA pasif: one bakan dusman sampiyona +30 hareket", hiz, Math.abs(hiz - 30) < 0.01);
		yetenek(3);
		c.waitTicks(8);
		double hizR = s.computeOnServer(sv -> GeceAvcisi.pasifHizi(durum(sv)));
		kontrol("GA pasif: Son Saat'te 3 kati (+90)", hizR, Math.abs(hizR - 90) < 0.01);
		// R 12 sn (240 tick); 40 tick sonra katılım → +80, en çok 240
		c.waitTicks(40);
		int[] r = s.computeOnServer(sv -> {
			PlayerState d = durum(sv);
			int once = d.sampiyon.hudAktifSureler(d)[3];
			LivingEntity k = kuklalar(sv).getFirst();
			d.sampiyon.katilim(oyuncu(sv), d, k, 20);
			int sonra = d.sampiyon.hudAktifSureler(d)[3];
			d.sampiyon.katilim(oyuncu(sv), d, k, 80); // 4 sn önce vurulmuş: uzatmaz
			return new int[] {once, sonra, d.sampiyon.hudAktifSureler(d)[3]};
		});
		kontrol("GA R: katilimda 4 sn uzar, ilk suresini (240) asmaz", r[1], r[1] == 240 && r[0] < 205);
		kontrol("GA R: 3 sn'den eski hasar uzatmaz", r[2], r[2] == r[1]);
		temizle();

		// W Gümüş Oklar (pasif yuva) dereceyle güçlenir: 3. isabet derece 1'de %4 / en az 40, derece 5'te %10 / en az 100 → 2,5 kat
		double w0 = gumusOk(0), w1 = gumusOk(1), w5 = gumusOk(5);
		kontrol("GA W: derece 0'da (ogrenilmemis) hasar yok", w0, w0 < 1e-6);
		kontrol("GA W: derece 1'de hasar var", w1, w1 > 0);
		kontrol("GA W: derece 5 hasari derece 1'in 2,5 kati", w5 / Math.max(w1, 1e-9), Math.abs(w5 / Math.max(w1, 1e-9) - 2.5) < 0.05);
	}

	/** Taze kuklaya 3 Gümüş Ok isabeti (W derecesi verilen) → kuklanın kaybettiği can. */
	private double gumusOk(int derece) {
		hazirla("gece_avcisi");
		int k = kukla(0, 3);
		c.waitTicks(2);
		double kayip = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			PlayerState d = durum(sv);
			d.statlar.derece[1] = derece;
			LivingEntity kk = (LivingEntity) sv.overworld().getEntity(k);
			float once = kk.getHealth();
			for (int i = 0; i < 3; i++) d.sampiyon.vurdu(p, d, kk, p.damageSources().playerAttack(p), 0);
			return (double) (once - kk.getHealth());
		});
		s.runOnServer(sv -> st(sv).derece[1] = st(sv).enFazlaDerece(1));
		temizle();
		return kayip;
	}

	private void kralMuhafizi() {
		hazirla("kral_muhafizi");
		int k = kukla(0, 1.6);
		int donus = s.computeOnServer(sv -> {
			st(sv).geciciEkle("saldiriHizi", "test_as", 0.5, 20 * 60, sv.overworld().getGameTime());
			return KralMuhafizi.donusSayisi(durum(sv));
		});
		// Sv18 büyüme %62,05 + %50 = %112 bonus → 7 + 4 = 11 dönüş
		kontrol("KM E: %112 bonus saldiri hizinda 11 donus", donus, donus == 11);
		yetenek(2);
		c.waitTicks(64);
		int isabet = s.computeOnServer(sv -> KralMuhafizi.yargiIsabeti(durum(sv), (LivingEntity) sv.overworld().getEntity(k)));
		kontrol("KM E: kukla 11 kez vuruldu (6.'dan sonra zirh kirma)", isabet, isabet == 11);
		double[] w = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Champion km = durum(sv).sampiyon;
			double z0 = st(sv).bonus("zirh"), b0 = st(sv).bonus("buyuDirenci");
			int y0 = KralMuhafizi.cesaretYigini(durum(sv)); // Yargı kuklayı öldürdüyse o da sayıldı
			LivingEntity kk = (LivingEntity) sv.overworld().getEntity(k);
			for (int i = 0; i < 3; i++) km.oldu(kk, p.damageSources().playerAttack(p));
			return new double[] {KralMuhafizi.cesaretYigini(durum(sv)) - y0, st(sv).bonus("zirh") - z0, st(sv).bonus("buyuDirenci") - b0};
		});
		kontrol("KM W: 3 oldurme = 3 Cesaret yigini, +0,6 zirh ve buyu direnci", w[0],
				w[0] == 3 && Math.abs(w[1] - 0.6) < 1e-6 && Math.abs(w[2] - 0.6) < 1e-6);
		temizle();
	}

	private void gunesMuhafizi() {
		hazirla("gunes_muhafizi");
		yetenek(1);
		c.waitTicks(2);
		double[] a = s.computeOnServer(sv -> new double[] {Hasar.tumSabitAzalt(100, st(sv)), Hasar.tumSabitAzalt(30, st(sv))});
		kontrol("GM W: 100 hasar 24 azalir (76)", a[0], Math.abs(a[0] - 76) < 1e-6);
		kontrol("GM W: 30 hasar en cok yarisi azalir (15)", a[1], Math.abs(a[1] - 15) < 1e-6);
		c.waitTicks(70);
		double b = s.computeOnServer(sv -> Hasar.tumSabitAzalt(100, st(sv)));
		kontrol("GM W: sure bitince azaltma yok", b, Math.abs(b - 100) < 1e-6);
		temizle();
	}

	private void kurtAvci() {
		// Dokun (hemen bırak): hedefin önünde kalır
		hazirla("kurt_avci");
		int k = kukla(0, 5);
		s.runOnServer(sv -> {
			AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(0, 0, 0));
			AbilityManager.tusBirakildi(oyuncu(sv), 0);
		});
		c.waitTicks(30);
		double[] dokun = s.computeOnServer(sv -> new double[] {oyuncu(sv).getZ(), sv.overworld().getEntity(k).getZ()});
		kontrol("KA Q dokun: hedefin yaninda kalir (arkasina atlamaz)", dokun[0] - dokun[1], dokun[0] - dokun[1] < 1.2);
		temizle();
		// Basılı tut: 0,5 sn yapışır, sonra arkasına atlar
		hazirla("kurt_avci");
		int k2 = kukla(0, 5);
		yetenek(0);
		c.waitTicks(40);
		double[] tut = s.computeOnServer(sv -> new double[] {oyuncu(sv).getZ(), sv.overworld().getEntity(k2).getZ()});
		kontrol("KA Q tut: hedefin arkasina atladi (z > kukla + 2)", tut[0] - tut[1], tut[0] > tut[1] + 2);
		temizle();
	}

	private void kilicUstasi() {
		hazirla("kilic_ustasi");
		int k = kukla(0, 4);
		Vec3 bas = s.computeOnServer(sv -> {
			((LivingEntity) sv.overworld().getEntity(k)).setHealth(1);
			return oyuncu(sv).position();
		});
		yetenek(0);
		c.waitTicks(30);
		double uzak = s.computeOnServer(sv -> oyuncu(sv).position().distanceTo(bas));
		kontrol("KU Q: ilk hedef olunce basladigin yerde belirirsin", uzak, uzak < 0.6);
		temizle();
		hazirla("kilic_ustasi");
		int k2 = kukla(0, 4);
		yetenek(0);
		c.waitTicks(30);
		double onunde = s.computeOnServer(sv -> oyuncu(sv).distanceTo(sv.overworld().getEntity(k2)));
		kontrol("KU Q: ilk hedef sagken onun onunde belirirsin", onunde, onunde < 2.5);
		temizle();
	}

	private void zincirBekcisi() {
		hazirla("zincir_bekcisi");
		int k = kukla(0, 6);
		double hiz0 = s.computeOnServer(sv -> oyuncu(sv).getAttributeValue(Attributes.MOVEMENT_SPEED));
		yetenek(0);
		c.waitTicks(8);
		boolean[] r = s.computeOnServer(sv -> {
			PlayerState d = durum(sv);
			LivingEntity kk = (LivingEntity) sv.overworld().getEntity(k);
			return new boolean[] {KitleKontrol.sersemMi(kk), d.sampiyon.saldiriyaIzin(oyuncu(sv), d, kk),
					oyuncu(sv).getAttributeValue(Attributes.MOVEMENT_SPEED) < hiz0 * 0.85};
		});
		kontrol("ZB Q: isabet (kukla sersem)", r[0] ? 1 : 0, r[0]);
		kontrol("ZB Q: bagliyken normal vurus yok", r[1] ? 1 : 0, !r[1]);
		kontrol("ZB Q: Bekci %20 yavasladi", r[2] ? 1 : 0, r[2]);
		c.waitTicks(40);
		boolean izin = s.computeOnServer(sv -> {
			PlayerState d = durum(sv);
			return d.sampiyon.saldiriyaIzin(oyuncu(sv), d, (LivingEntity) sv.overworld().getEntity(k));
		});
		kontrol("ZB Q: bag bitince vurus serbest", izin ? 1 : 0, izin);
		temizle();
	}

	private void tasDev() {
		hazirla("tas_dev");
		int k = kukla(0, 2);
		yetenek(1);
		c.waitTicks(2);
		double[] m = s.computeOnServer(sv -> {
			PlayerState d = durum(sv);
			double once = d.sampiyon.azamiEkSaldiriMenzili(oyuncu(sv), d);
			OtomatikSaldiri.dene(oyuncu(sv), (LivingEntity) sv.overworld().getEntity(k));
			return new double[] {once, LolVeri.blok(50), d.sampiyon.azamiEkSaldiriMenzili(oyuncu(sv), d)};
		});
		kontrol("TD W: guclu vurus +50 menzil", m[0], Math.abs(m[0] - m[1]) < 1e-6);
		kontrol("TD W: vurustan sonra ek menzil yok", m[2], m[2] == 0);
		temizle();
	}

	private void hancerDansci() {
		hazirla("hancer_dansci");
		int k = kukla(0, 3);
		yetenek(3);
		c.waitTicks(2);
		boolean[] bas = s.computeOnServer(sv -> {
			PlayerState d = durum(sv);
			return new boolean[] {HancerDansci.lotusta(d), d.sampiyon.saldiriyaIzin(oyuncu(sv), d, (LivingEntity) sv.overworld().getEntity(k))};
		});
		kontrol("HD R: ilk 0,25 sn saldiri yapilamaz, kanal surer", bas[0] ? 1 : 0, bas[0] && !bas[1]);
		c.waitTicks(10);
		boolean[] orta = s.computeOnServer(sv -> {
			PlayerState d = durum(sv);
			boolean izin = d.sampiyon.saldiriyaIzin(oyuncu(sv), d, (LivingEntity) sv.overworld().getEntity(k));
			return new boolean[] {izin, HancerDansci.lotusta(d)};
		});
		kontrol("HD R: arada saldiri kanali keser", orta[0] ? 1 : 0, orta[0] && !orta[1]);
		// Yetenek de keser (Hazırlık)
		s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
		yetenek(3);
		c.waitTicks(8);
		yetenek(1);
		c.waitTicks(1);
		boolean kesti = s.computeOnServer(sv -> !HancerDansci.lotusta(durum(sv)));
		kontrol("HD R: baska yetenek kanali keser", kesti ? 1 : 0, kesti);
		temizle();
	}

	private void periCadisi() {
		for (boolean duvar : new boolean[] {false, true}) {
			s.runCommand("tp @p 0 -60 0 0 0");
			c.waitTicks(2);
			int k = s.computeOnServer(sv -> {
				ModNetworking.sec(oyuncu(sv), "peri_cadisi");
				AbilityManager.sayaclariSifirla(oyuncu(sv));
				RuzgarKilici.testDuvarlariTemizle();
				Kukla.temizle(sv);
				Kukla kk = Kukla.koy(sv.overworld(), new Vec3(0.5, -60, 8.5), 180, Takimlar.KIRMIZI, false);
				if (duvar) {
					ServerPlayer rakip = net.fabricmc.fabric.api.entity.FakePlayer.get(sv.overworld());
					sv.getScoreboard().addPlayerToTeam(rakip.getScoreboardName(), Takimlar.takim(sv.getScoreboard(), Takimlar.KIRMIZI));
					RuzgarKilici.testDuvari(rakip, new Vec3(0.5, -60, 4.5), new Vec3(0, 0, 1), 200);
				}
				return kk.getId();
			});
			c.waitTicks(3);
			boolean hemen = s.computeOnServer(sv -> {
				AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(1, 0, 0));
				return KitleKontrol.donustuMu((LivingEntity) sv.overworld().getEntity(k));
			});
			c.waitTicks(15);
			boolean sonra = s.computeOnServer(sv -> KitleKontrol.donustuMu((LivingEntity) sv.overworld().getEntity(k)));
			if (!duvar) {
				kontrol("PC W: mermi yolda (hemen donusmez), sonra donusur", sonra ? 1 : 0, !hemen && sonra);
			} else {
				kontrol("PC W: ruzgar duvarina takilir (donusmez)", sonra ? 1 : 0, !sonra);
			}
		}
		s.runOnServer(sv -> RuzgarKilici.testDuvarlariTemizle());
		temizle();
	}

	// --- Yardımcılar ---------------------------------------------------------------------------------------------

	protected void hazirla(String sampiyon) {
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), sampiyon);
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth());
			oyuncu(sv).removeAllEffects();
			Statlar st = st(sv);
			if (st != null) {
				st.mana = st.maxMana();
				st.sonrakiSaldiri = 0;
			}
		});
		s.runCommand("effect give @a minecraft:resistance infinite 255 true");
		c.waitTicks(3);
	}

	private static List<Kukla> kuklalar(MinecraftServer sv) {
		List<Kukla> l = new ArrayList<>();
		for (var e : sv.overworld().getAllEntities()) if (e instanceof Kukla k) l.add(k);
		return l;
	}
}
