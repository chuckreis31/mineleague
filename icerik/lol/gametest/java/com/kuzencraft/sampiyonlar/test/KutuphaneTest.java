package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Alan;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Golgeler;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.KanKokusu;
import com.kuzencraft.sampiyonlar.champion.OlumIsareti;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.GolgeUstasi;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.phys.Vec3;

/**
 * Ortak yetenek kütüphanesinin (Faz 1) her parçasını gerçek oyunda ölçerek doğrular:
 * takımlar, kalkan, iyileştirme, havaya kaldırma, ışınlanma, çekme, alan, ışın, susturma, büyüleme, yanma,
 * geri dönen mermi. Her satır "[KUTUPHANE] ad: ölçüm -> TAMAM/HATA" yazar; hata varsa test sonunda düşer.
 */
public class KutuphaneTest extends TestTabani {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			TestServerContext s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set midnight"); // zombiler güneşte yanmasın
			s.runCommand("gamerule advance_time false");
			s.runCommand("tp @p 0 -60 0 0 0");
			context.waitTicks(10);

			// --- Takımlar: takım arkadaşı yetenekten etkilenmemeli ---
			int[] dost = new int[1];
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				ModNetworking.sec(p, "kara_buyucu");
				Takimlar.katil(p, Takimlar.MAVI);
				Zombie z = zombi(p, 0, 6);
				sv.getScoreboard().addPlayerToTeam(z.getScoreboardName(), Takimlar.takim(sv.getScoreboard(), Takimlar.MAVI));
				dost[0] = z.getId();
				AbilityManager.useAbility(p, new YetenekKullanPayload(0, 0, 0)); // Kötücül Darbe
			});
			context.waitTicks(15);
			float dostCan = s.computeOnServer(sv -> zombiCan(sv, dost[0]));
			kontrol("takim: dost zombi cani", dostCan, dostCan >= 20);
			s.runOnServer(sv -> {
				Takimlar.katil(oyuncu(sv), null);
				oyuncu(sv).level().getEntity(dost[0]).discard();
			});

			// --- Kalkan ---
			float kalkan = s.computeOnServer(sv -> {
				Destek.kalkan(oyuncu(sv), 6, 30);
				return oyuncu(sv).getAbsorptionAmount();
			});
			kontrol("kalkan: verilen emilim", kalkan, kalkan >= 5.9);
			context.waitTicks(35);
			float kalkanSonra = s.computeOnServer(sv -> oyuncu(sv).getAbsorptionAmount());
			kontrol("kalkan: sure bitince", kalkanSonra, kalkanSonra < 0.1);

			// --- İyileştirme ---
			float can = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.setHealth(10);
				Destek.iyilestir(p, 4);
				return p.getHealth();
			});
			kontrol("iyilestirme: 10 + 4", can, Math.abs(can - 14) < 0.01);
			s.runOnServer(sv -> oyuncu(sv).setHealth(20));

			// --- Havaya kaldırma ---
			int[] z1 = new int[1];
			double[] y0 = new double[1];
			s.runOnServer(sv -> {
				z1[0] = domuz(oyuncu(sv), 3, 4).getId();
			});
			context.waitTicks(5);
			s.runOnServer(sv -> {
				var z = (LivingEntity) oyuncu(sv).level().getEntity(z1[0]);
				y0[0] = z.getY();
				KitleKontrol.havayaKaldir(z, 25, 1.5);
			});
			context.waitTicks(5);
			double yukselme = s.computeOnServer(sv -> oyuncu(sv).level().getEntity(z1[0]).getY() - y0[0]);
			boolean havada = s.computeOnServer(sv -> KitleKontrol.havadaMi((LivingEntity) oyuncu(sv).level().getEntity(z1[0])));
			kontrol("havaya kaldirma: yukselme (blok)", yukselme, yukselme > 0.8 && havada);

			// --- Çekme ---
			double[] mesafe = new double[2];
			s.runOnServer(sv -> {
				var z = (LivingEntity) oyuncu(sv).level().getEntity(z1[0]);
				z.teleportTo(0, -60, 9);
				mesafe[0] = 9;
			});
			context.waitTicks(30);
			s.runOnServer(sv -> Hareket.cek((LivingEntity) oyuncu(sv).level().getEntity(z1[0]), oyuncu(sv).position(), 1.0));
			context.waitTicks(15);
			double cekSonra = s.computeOnServer(sv -> oyuncu(sv).level().getEntity(z1[0]).distanceTo(oyuncu(sv)));
			kontrol("cekme: 9 bloktan sonra mesafe", cekSonra, cekSonra < 6.5);

			// --- Işınlanma ---
			double isinlanma = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Vec3 once = p.position();
				Vec3 sonra = Hareket.isinlan(p, new Vec3(-1, 0, 0), 6);
				return sonra.distanceTo(once);
			});
			kontrol("isinlanma: 6 blok", isinlanma, isinlanma > 5.4 && isinlanma < 6.1);
			s.runCommand("tp @p 0 -60 0 0 0");

			// --- Atılmada "çok hızlı hareket" denetimi payı (gecikmeli paket yığını geri ışınlamasın) ---
			s.runOnServer(sv -> Hareket.atil(oyuncu(sv), oyuncu(sv).position().add(0, 0, 6), 1.0, 12, null, null));
			context.waitTicks(2);
			boolean atilirken = s.computeOnServer(sv -> Hareket.hizDenetimiAtla(oyuncu(sv)));
			context.waitTicks(30);
			boolean sonrasinda = s.computeOnServer(sv -> !Hareket.atiliyorMu(oyuncu(sv)) && Hareket.hizDenetimiAtla(oyuncu(sv)));
			context.waitTicks(60);
			boolean denetimAcik = s.computeOnServer(sv -> !Hareket.hizDenetimiAtla(oyuncu(sv)));
			kontrol("atilma: hiz denetimi atilirken ve ~1.5 sn sonra kapali, 3 sn sonra acik",
					(atilirken ? 1 : 0) + (sonrasinda ? 1 : 0) + (denetimAcik ? 1 : 0), atilirken && sonrasinda && denetimAcik);
			s.runCommand("tp @p 0 -60 0 0 0");
			s.runCommand("kill @e[type=minecraft:pig]");
			context.waitTicks(5);

			// --- Işın (çizgideki düşmanlar) ---
			int isinSayisi = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				zombi(p, 0, 4);
				zombi(p, 0, 8);
				zombi(p, 5, 6); // çizginin dışında
				return Hedefleme.cizgidekiDusmanlar(p, p.position().add(0, 1, 0), new Vec3(0, 0, 1), 12, 0.6).size();
			});
			kontrol("isin: cizgideki zombi sayisi (2 bekleniyor)", isinSayisi, isinSayisi == 2);
			s.runCommand("kill @e[type=minecraft:zombie]");
			context.waitTicks(5);

			// --- Alan (her 10 tick 2 hasar, 40 tick) ---
			int[] z2 = new int[1];
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Zombie z = zombi(p, 0, 5);
				z2[0] = z.getId();
				Alan.koy(new Alan(p, z.position(), 2.0, 40).aralik(10).dusmanlara(h -> AbilityManager.ekHasar(p, h, 60)));  // LoL 60 → zombiye 2
			});
			context.waitTicks(45);
			float alanCan = s.computeOnServer(sv -> zombiCan(sv, z2[0]));
			kontrol("alan: zombi cani (20 - 4x2 = 12)", alanCan, alanCan <= 12.5);

			// --- Yanma (saniyede 3, 3 sn) ---
			s.runOnServer(sv -> {
				var z = (Zombie) oyuncu(sv).level().getEntity(z2[0]);
				z.setHealth(20);
				KitleKontrol.yak(z, oyuncu(sv), 60, 90); // LoL 90/sn → zombiye 3/sn
			});
			context.waitTicks(65);
			float yanmaCan = s.computeOnServer(sv -> zombiCan(sv, z2[0]));
			kontrol("yanma: zombi cani (20 - 3x3 = 11)", yanmaCan, yanmaCan <= 11.5 && yanmaCan >= 10);

			// --- Büyüleme: zombi oyuncuya yürümeli ---
			int[] d1 = new int[1];
			double buyuOnce = s.computeOnServer(sv -> {
				d1[0] = domuz(oyuncu(sv), 0, 8).getId();
				return 8.0;
			});
			context.waitTicks(5);
			s.runOnServer(sv -> KitleKontrol.buyule((LivingEntity) oyuncu(sv).level().getEntity(d1[0]), oyuncu(sv), 40));
			context.waitTicks(40);
			double buyuSonra = s.computeOnServer(sv -> oyuncu(sv).level().getEntity(d1[0]).distanceTo(oyuncu(sv)));
			s.runCommand("kill @e[type=minecraft:pig]");
			kontrol("buyuleme: 8 bloktan sonra mesafe", buyuSonra, buyuSonra < buyuOnce - 2);

			// --- Geri dönen mermi: aynı zombiye gidişte ve dönüşte çarpmalı ---
			int[] isabet = new int[1];
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				var z = (Zombie) p.level().getEntity(z2[0]);
				z.teleportTo(0, -60, 5);
				z.setHealth(20);
			});
			context.waitTicks(5);
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Mermi.firlat(new Mermi(p, p.position().add(0, 1, 0), new Vec3(0, 0, 1), 1.0, 10)
						.geriDonen()
						.maksIsabet(Integer.MAX_VALUE)
						.isabet((h, m) -> isabet[0]++));
			});
			context.waitTicks(40);
			kontrol("geri donen mermi: isabet sayisi (2 bekleniyor)", isabet[0], isabet[0] == 2);

			// --- Susturma: yetenek kullanılamamalı (bekleme başlamaz) ---
			int sayac = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				AbilityManager.sayaclariSifirla(p);
				KitleKontrol.sustur(p, 40);
				AbilityManager.useAbility(p, new YetenekKullanPayload(0, 0, 0));
				return AbilityManager.durum(p).sayaclar[0];
			});
			kontrol("susturma: Q bekleme sayaci (0 bekleniyor)", sayac, sayac == 0);

			// --- Bastırma: kilitler, arınma kaldırmaz; bastırılan yetenek kullanamaz ---
			int[] bd = new int[1];
			s.runOnServer(sv -> bd[0] = domuz(oyuncu(sv), 3, 3).getId());
			context.waitTicks(3);
			double[] bastir = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				LivingEntity d = (LivingEntity) p.level().getEntity(bd[0]);
				KitleKontrol.bastir(d, 40);
				KitleKontrol.arindir(d);
				double hiz = d.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
				boolean hala = KitleKontrol.bastirildiMi(d) && KitleKontrol.sersemMi(d);
				// Oyuncu bastırılınca yetenek kullanamaz
				AbilityManager.sayaclariSifirla(p);
				KitleKontrol.arindir(p);
				KitleKontrol.bastir(p, 40);
				AbilityManager.useAbility(p, new YetenekKullanPayload(0, 0, 0));
				int say = AbilityManager.durum(p).sayaclar[0];
				KitleKontrol.bastirmaKaldir(p);
				AbilityManager.useAbility(p, new YetenekKullanPayload(0, 0, 0));
				int say2 = AbilityManager.durum(p).sayaclar[0];
				return new double[] {hala ? 1 : 0, hiz, say, say2};
			});
			kontrol("bastirma: arinmadan sonra hala bastirili", bastir[0], bastir[0] == 1);
			kontrol("bastirma: hareket hizi 0", bastir[1], bastir[1] < 1.0E-4);
			kontrol("bastirma: bastirilan oyuncu Q kullanamadi (sayac 0)", bastir[2], bastir[2] == 0);
			kontrol("bastirma: kaldirinca Q kullanildi (sayac > 0)", bastir[3], bastir[3] > 0);
			context.waitTicks(42);
			boolean bitti = s.computeOnServer(sv -> !KitleKontrol.bastirildiMi((LivingEntity) oyuncu(sv).level().getEntity(bd[0])));
			kontrol("bastirma: 40 tick sonra bitti", bitti ? 1 : 0, bitti);

			// --- Korku: domuz kaynaktan uzaklaşmalı ve yetenek kullanamaz sayılmalı ---
			s.runOnServer(sv -> ((LivingEntity) oyuncu(sv).level().getEntity(bd[0])).teleportTo(0, -60, 3));
			context.waitTicks(3);
			double korkuOnce = s.computeOnServer(sv -> (double) oyuncu(sv).level().getEntity(bd[0]).distanceTo(oyuncu(sv)));
			boolean korkuSustu = s.computeOnServer(sv -> {
				LivingEntity d = (LivingEntity) oyuncu(sv).level().getEntity(bd[0]);
				KitleKontrol.korkut(d, oyuncu(sv), 30);
				return KitleKontrol.susturulduMu(d) && KitleKontrol.korkuMu(d);
			});
			context.waitTicks(30);
			double korkuSonra = s.computeOnServer(sv -> (double) oyuncu(sv).level().getEntity(bd[0]).distanceTo(oyuncu(sv)));
			kontrol("korku: 1,5 sn'de 2 bloktan fazla uzaklasti", korkuSonra - korkuOnce, korkuSonra > korkuOnce + 2 && korkuSustu);
			s.runCommand("kill @e[type=minecraft:pig]");

			// --- Enerji: 200 sabit, eşyadan artmaz, saniyede 10 yenilenir; yetersizse yetenek yok ---
			double[] enerji = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				ModNetworking.sec(p, "golge_ustasi");
				var st = AbilityManager.durum(p).statlar;
				st.kaliciAyarla("mana", "test", 500);
				double max = st.maxMana();
				st.kaliciAyarla("mana", "test", 0);
				st.mana = 10;
				AbilityManager.sayaclariSifirla(p);
				AbilityManager.useAbility(p, new YetenekKullanPayload(0, 0, 0)); // 55 enerji ister
				st.mana = 0;
				return new double[] {max, AbilityManager.durum(p).sayaclar[0]};
			});
			kontrol("enerji: en fazla 200 (esya +500 mana etkilemez)", enerji[0], Math.abs(enerji[0] - 200) < 0.01);
			kontrol("enerji: yetersiz enerjiyle Q kullanilmadi", enerji[1], enerji[1] == 0);
			context.waitTicks(40);
			double enerji2 = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).statlar.mana);
			kontrol("enerji: 2 sn'de ~20 yenilendi", enerji2, enerji2 >= 17 && enerji2 <= 23);

			// --- Gölge kopyası: kayar, yer değiştirir, süresi bitince kaybolur ---
			s.runCommand("tp @p 0.5 -60 0.5 0 0");
			context.waitTicks(3);
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Golgeler.olustur(p, "test", p.position(), p.position().add(0, 0, 6), 1.0, 40, GolgeUstasi.STIL_GU_GOLGE, GolgeUstasi.STIL_GU_KAYMA);
			});
			context.waitTicks(3);
			double kayarken = s.computeOnServer(sv -> Golgeler.bul(oyuncu(sv), "test").konum().z);
			context.waitTicks(7);
			double[] yer = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				var g = Golgeler.bul(p, "test");
				double gz = g.konum().z;
				Golgeler.yerDegistir(p, g);
				return new double[] {gz, p.getZ(), g.konum().z};
			});
			kontrol("golge: kayarken arada (z 1-5,5)", kayarken, kayarken > 1 && kayarken < 5.5);
			kontrol("golge: 6 blok ileride durdu", yer[0], Math.abs(yer[0] - 6.5) < 0.2);
			kontrol("golge: yer degistirince oyuncu golgede, golge eski yerde", yer[1] - yer[2], Math.abs(yer[1] - 6.5) < 0.6 && Math.abs(yer[2] - 0.5) < 0.6);
			context.takeScreenshot("kutuphane-golge");
			context.waitTicks(32);
			boolean golgeYok = s.computeOnServer(sv -> Golgeler.bul(oyuncu(sv), "test") == null);
			kontrol("golge: suresi bitince kayboldu", golgeYok ? 1 : 0, golgeYok);

			// --- Ölüm işareti: süre içindeki hasar birikir, süre sonunda birikimle patlar ---
			int[] od = new int[1];
			double[] patlama = {-1};
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Pig d = domuz(p, 0, 4);
				od[0] = d.getId();
				OlumIsareti.isaretle(p, d, 20, 0, (h, b) -> patlama[0] = b);
				AbilityManager.ekHasar(p, d, 60, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU); // domuza 2 can = LoL 60
			});
			context.waitTicks(5);
			double birikim = s.computeOnServer(sv -> OlumIsareti.birikim(oyuncu(sv), (LivingEntity) oyuncu(sv).level().getEntity(od[0])));
			context.waitTicks(20);
			kontrol("olum isareti: birikim LoL 60", birikim, Math.abs(birikim - 60) < 1);
			kontrol("olum isareti: 1 sn sonra birikimle patladi", patlama[0], Math.abs(patlama[0] - 60) < 1);

			// --- Kan kokusu: canı %50'nin altındaki düşman bulunur; yönelme ---
			double[] koku = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				LivingEntity d = (LivingEntity) p.level().getEntity(od[0]);
				d.setHealth(d.getMaxHealth() * 0.4F);
				int dusuk = KanKokusu.dusukCanlilar(p, 20, 0.5).size();
				d.setHealth(d.getMaxHealth() * 0.8F);
				int yuksek = KanKokusu.dusukCanlilar(p, 20, 0.5).size();
				Vec3 o = new Vec3(0, 0, 0), h = new Vec3(0, 0, 10);
				boolean ileri = KanKokusu.yoneliyor(o, new Vec3(0.2, 0, 1), h, 0.25);
				boolean geri = KanKokusu.yoneliyor(o, new Vec3(0, 0, -1), h, 0.25);
				boolean duran = KanKokusu.yoneliyor(o, new Vec3(0, 0, 0.1), h, 0.25);
				return new double[] {dusuk, yuksek, ileri ? 1 : 0, geri ? 1 : 0, duran ? 1 : 0};
			});
			kontrol("kan kokusu: %40 canli bulundu, %80 canli bulunmadi", koku[0] * 10 + koku[1], koku[0] == 1 && koku[1] == 0);
			kontrol("kan kokusu: ileri yoneliyor, geri/durgun degil", koku[2] * 100 + koku[3] * 10 + koku[4], koku[2] == 1 && koku[3] == 0 && koku[4] == 0);
			s.runCommand("kill @e[type=minecraft:pig]");

			// --- Parti 6: kanama yığınları, dönüşüm, azalan yavaşlatma, geçici azami can (antrenman kuklası, LoL ölçekli) ---
			int[] kk = new int[1];
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				kk[0] = com.kuzencraft.sampiyonlar.champion.Kukla.koy(sv.overworld(), p.position().add(0, 0, 5), 180, Takimlar.KIRMIZI, false).getId();
				LivingEntity k = (LivingEntity) p.level().getEntity(kk[0]);
				// 2 + 2 yığın (en çok 3), 10 tick'te bir yığın başı 10, süre 40 tick
				com.kuzencraft.sampiyonlar.champion.Kanama.uygula(p, k, "test", 2, 3, 40, 10, 10, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.GERCEK, 0);
				com.kuzencraft.sampiyonlar.champion.Kanama.uygula(p, k, "test", 2, 3, 40, 10, 10, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.GERCEK, 0);
			});
			int yigin = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.champion.Kanama.yigin((LivingEntity) oyuncu(sv).level().getEntity(kk[0]), oyuncu(sv), "test"));
			context.waitTicks(45);
			float kanama = s.computeOnServer(sv -> {
				LivingEntity k = (LivingEntity) oyuncu(sv).level().getEntity(kk[0]);
				return k.getMaxHealth() - k.getHealth();
			});
			int yiginSonra = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.champion.Kanama.yigin((LivingEntity) oyuncu(sv).level().getEntity(kk[0]), oyuncu(sv), "test"));
			kontrol("kanama: yigin en cok 3", yigin, yigin == 3);
			kontrol("kanama: 4 aralik x 3 yigin x 10 = 120", kanama, Math.abs(kanama - 120) < 1);
			kontrol("kanama: sure bitince yigin yok", yiginSonra, yiginSonra == 0);

			double[] donusum = s.computeOnServer(sv -> {
				LivingEntity k = (LivingEntity) oyuncu(sv).level().getEntity(kk[0]);
				KitleKontrol.donustur(k, 40, 60);
				double boy = k.getScale();
				boolean sus = KitleKontrol.susturulduMu(k) && KitleKontrol.silahsizMi(k);
				KitleKontrol.arindir(k);
				return new double[] {boy, sus ? 1 : 0, KitleKontrol.donustuMu(k) ? 1 : 0, k.getScale()};
			});
			kontrol("donusum: boyut 0,55", donusum[0], Math.abs(donusum[0] - 0.55) < 0.02);
			kontrol("donusum: susturulmus ve silahsiz", donusum[1], donusum[1] == 1);
			kontrol("donusum: arinma kaldirdi, boyut 1", donusum[3], donusum[2] == 0 && Math.abs(donusum[3] - 1) < 0.02);

			s.runOnServer(sv -> KitleKontrol.yavaslatAzalan((LivingEntity) oyuncu(sv).level().getEntity(kk[0]), 40, 0.8));
			double yavas0 = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani((LivingEntity) oyuncu(sv).level().getEntity(kk[0])));
			context.waitTicks(20);
			double yavas1 = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani((LivingEntity) oyuncu(sv).level().getEntity(kk[0])));
			kontrol("azalan yavaslatma: baslangic 0,8", yavas0, Math.abs(yavas0 - 0.8) < 0.03);
			kontrol("azalan yavaslatma: yarida ~0,4", yavas1, yavas1 > 0.3 && yavas1 < 0.5);

			double[] azCan = s.computeOnServer(sv -> {
				LivingEntity k = (LivingEntity) oyuncu(sv).level().getEntity(kk[0]);
				k.setHealth(k.getMaxHealth());
				Destek.azamiCanEkle(k, 500, 20, "test");
				return new double[] {k.getMaxHealth(), k.getHealth()};
			});
			context.waitTicks(25);
			double[] canSonra = s.computeOnServer(sv -> {
				LivingEntity k = (LivingEntity) oyuncu(sv).level().getEntity(kk[0]);
				return new double[] {k.getMaxHealth(), k.getHealth()};
			});
			kontrol("azami can: 1000 -> 1500, can da doldu", azCan[0] * 10000 + azCan[1], Math.abs(azCan[0] - 1500) < 1 && Math.abs(azCan[1] - 1500) < 1);
			kontrol("azami can: sure bitince 1000, can tasmadi", canSonra[0] * 10000 + canSonra[1], Math.abs(canSonra[0] - 1000) < 1 && canSonra[1] <= 1000);
			s.runOnServer(com.kuzencraft.sampiyonlar.champion.Kukla::temizle);

			// --- Engebeli zemin: yer hedefli nişan, alan, mermi, atılma (yarım blok, patika, halı, basamak, duvar) ---
			// Eskiden nişan yarım bloğun/patikanın/halının içine ya da basamağın yan yüzünde bloğun içine gömülüyordu
			// (Işık Kıvılcımı yerin altında); yere çarpan mermi sönüyor, gömülü noktaya atılma hiç "varmıyordu".
			s.runCommand("fill 28 -60 0 48 -56 26 minecraft:air");
			s.runCommand("setblock 34 -60 2 minecraft:smooth_stone_slab");
			s.runCommand("setblock 36 -60 4 minecraft:dirt_path");
			s.runCommand("setblock 38 -60 6 minecraft:gray_carpet");
			s.runCommand("fill 40 -60 8 41 -60 10 minecraft:stone");      // 1 blok basamak
			s.runCommand("setblock 33 -60 20 minecraft:smooth_stone_slab"); // mermi yolu: yarım blok + basamak
			s.runCommand("fill 35 -60 20 39 -60 20 minecraft:stone");
			s.runCommand("fill 34 -60 24 34 -59 24 minecraft:stone");      // 2 blok duvar: mermiyi durdurur
			context.waitTicks(3);
			double[] nisan = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Vec3 dilim = bakNisan(p, new Vec3(30.5, -60, 2.5), new Vec3(34.5, -59.55, 2.5));
				Vec3 patika = bakNisan(p, new Vec3(30.5, -60, 4.5), new Vec3(36.5, -59.1, 4.5));
				Vec3 hali = bakNisan(p, new Vec3(30.5, -60, 6.5), new Vec3(38.5, -59.98, 6.5));
				Vec3 yan = bakNisan(p, new Vec3(30.5, -60, 9.5), new Vec3(40.0, -59.3, 9.5)); // basamağın yan yüzü
				boolean yanGomulu = Hedefleme.icinde(p.level(), yan.add(0, 0.01, 0));
				var k = com.kuzencraft.sampiyonlar.champion.Kukla.koy(sv.overworld(), new Vec3(37.5, -60, 12.5), 270, Takimlar.KIRMIZI, false);
				Vec3 birim = bakNisan(p, new Vec3(30.5, -60, 12.5), new Vec3(37.5, -59.0, 12.5)); // kuklanın gövdesine
				double birimUzak = Math.hypot(birim.x - k.getX(), birim.z - k.getZ()) + Math.abs(birim.y - k.getY());
				k.discard();
				return new double[] {dilim.y, patika.y, hali.y, yan.y, yanGomulu ? 1 : 0, birimUzak};
			});
			kontrol("zemin: yarim blok ustu (-59,5)", nisan[0], Math.abs(nisan[0] + 59.5) < 0.01);
			kontrol("zemin: patika ustu (-59,06)", nisan[1], Math.abs(nisan[1] + 59.0625) < 0.01);
			kontrol("zemin: hali ustu (-59,94)", nisan[2], Math.abs(nisan[2] + 59.9375) < 0.01);
			kontrol("zemin: basamak yan yuzu gomulmez (-60 ya da -59)", nisan[3],
					nisan[4] == 0 && (Math.abs(nisan[3] + 60) < 0.01 || Math.abs(nisan[3] + 59) < 0.01));
			kontrol("zemin: birime nisan = birimin ayagi (sapma)", nisan[5], nisan[5] < 0.3);

			// Alan merkezi gömülü verilse de zemine oturur, basamaktaki kukla etkilenir
			double[] alanZemin = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Takimlar.katil(p, Takimlar.MAVI);
				var k = com.kuzencraft.sampiyonlar.champion.Kukla.koy(sv.overworld(), new Vec3(40.7, -59, 9.5), 270, Takimlar.KIRMIZI, false);
				Alan a = new Alan(p, new Vec3(40.3, -60, 9.5), 1.5, 10).aralik(5).dusmanlara(h -> AbilityManager.ekHasar(p, h, 50));
				Alan.koy(a);
				return new double[] {a.merkez.y, k.getId()};
			});
			context.waitTicks(15);
			double alanHasar = s.computeOnServer(sv -> {
				LivingEntity k = (LivingEntity) oyuncu(sv).level().getEntity((int) alanZemin[1]);
				return k == null ? 0 : k.getMaxHealth() - k.getHealth();
			});
			kontrol("zemin: gomulu alan merkezi basamak ustune (-59)", alanZemin[0], Math.abs(alanZemin[0] + 59) < 0.01);
			kontrol("zemin: basamaktaki kukla alandan hasar aldi", alanHasar, alanHasar > 0);
			s.runOnServer(com.kuzencraft.sampiyonlar.champion.Kukla::temizle);

			// Mermi: aşağı bakarak atılan yere çarpınca söner miydi; yarım blok + basamak tırmanır; 2 blok duvar durdurur
			int[] mermiIsabet = new int[3];
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				com.kuzencraft.sampiyonlar.champion.Kukla.koy(sv.overworld(), new Vec3(40.5, -60, 16.5), 270, Takimlar.KIRMIZI, false);
				com.kuzencraft.sampiyonlar.champion.Kukla.koy(sv.overworld(), new Vec3(38.5, -59, 20.5), 270, Takimlar.KIRMIZI, false);
				com.kuzencraft.sampiyonlar.champion.Kukla.koy(sv.overworld(), new Vec3(37.5, -60, 24.5), 270, Takimlar.KIRMIZI, false);
				double aci = Math.toRadians(12);
				Mermi.firlat(new Mermi(p, new Vec3(30.5, -58.7, 16.5), new Vec3(Math.cos(aci), -Math.sin(aci), 0), 1.0, 13)
						.isabet((h, m) -> mermiIsabet[0]++));
				Mermi.firlat(new Mermi(p, new Vec3(30.5, -59.6, 20.5), new Vec3(1, 0, 0), 1.0, 12).isabet((h, m) -> mermiIsabet[1]++));
				Mermi.firlat(new Mermi(p, new Vec3(30.5, -59.6, 24.5), new Vec3(1, 0, 0), 1.0, 12).isabet((h, m) -> mermiIsabet[2]++));
			});
			context.waitTicks(20);
			kontrol("zemin: asagi atilan mermi yerde kayip 10 bloktaki kuklayi vurdu", mermiIsabet[0], mermiIsabet[0] == 1);
			kontrol("zemin: alcak mermi yarim blok + basamagi tirmanip vurdu", mermiIsabet[1], mermiIsabet[1] == 1);
			kontrol("zemin: 2 blok duvar mermiyi durdurdu", mermiIsabet[2], mermiIsabet[2] == 0);
			s.runOnServer(com.kuzencraft.sampiyonlar.champion.Kukla::temizle);

			// Atılma: basamağın içine (gömülü) verilen varış noktasına varır, varinca çağrılır
			int[] vardi = new int[1];
			s.runCommand("tp @p 36.5 -60 9.5 270 0");
			context.waitTicks(5);
			s.runOnServer(sv -> Hareket.atil(oyuncu(sv), new Vec3(40.8, -60, 9.5), 0.6, 30, k -> vardi[0]++, null));
			context.waitTicks(35);
			kontrol("zemin: gomulu noktaya atilma vardi", vardi[0], vardi[0] == 1);

			// Işık Büyücüsü E (Işık Kıvılcımı): patikadaki kuklaya nişan → alan patikanın üstünde, patlayınca hasar
			s.runCommand("tp @p 30.5 -60 4.5 270 0");
			context.waitTicks(5);
			double[] isik = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				ModNetworking.sec(p, "isik_buyucusu");
				Takimlar.katil(p, Takimlar.MAVI);
				var durum = AbilityManager.durum(p);
				if (durum != null && durum.statlar != null) durum.statlar.mana = 10000;
				var k = com.kuzencraft.sampiyonlar.champion.Kukla.koy(sv.overworld(), new Vec3(36.5, -59.0625, 4.5), 270, Takimlar.KIRMIZI, false);
				bakNisan(p, new Vec3(30.5, -60, 4.5), new Vec3(36.5, -58.6, 4.5));
				AbilityManager.useAbility(p, new YetenekKullanPayload(2, 0, 0));
				List<Alan> alanlar = Alan.aktifler();
				double y = alanlar.isEmpty() ? Double.NaN : alanlar.get(alanlar.size() - 1).merkez.y;
				return new double[] {y, k.getId()};
			});
			s.runOnServer(sv -> AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(2, 0, 0))); // tekrar: patlat
			context.waitTicks(5);
			double isikHasar = s.computeOnServer(sv -> {
				LivingEntity k = (LivingEntity) oyuncu(sv).level().getEntity((int) isik[1]);
				return k == null ? 0 : k.getMaxHealth() - k.getHealth();
			});
			kontrol("zemin: Isik Kivilcimi alani patikanin ustunde (-59,06)", isik[0], Math.abs(isik[0] + 59.0625) < 0.01);
			kontrol("zemin: Isik Kivilcimi patlamasi kuklaya hasar verdi", isikHasar, isikHasar > 0);
			s.runOnServer(com.kuzencraft.sampiyonlar.champion.Kukla::temizle);
			s.runCommand("tp @p 0 -60 0 0 0");

			// GeciciDuvar: halka konur, içindeki domuz halkanın içine itilir, dolu blok değişmez, kir/süre eski hâline döndürür
			s.runCommand("setblock -4 -60 -10 minecraft:stone");
			context.waitTicks(2);
			double[] duvar = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Pig d = domuz(p, 0, 0);
				d.snapTo(4.2, -60, -9.5, 0, 0); // (4, -10) bloğu: halka çizgisinin üstünde
				var dv = com.kuzencraft.sampiyonlar.champion.GeciciDuvar.halka(sv.overworld(), new Vec3(0.5, -60, -9.5), 4, 2,
						net.minecraft.world.level.block.Blocks.CALCITE.defaultBlockState(), 40);
				double icerde = Math.hypot(d.getX() - 0.5, d.getZ() + 9.5);
				boolean tasDegismedi = sv.overworld().getBlockState(new net.minecraft.core.BlockPos(-4, -60, -10)).is(net.minecraft.world.level.block.Blocks.STONE);
				boolean kalsit = sv.overworld().getBlockState(new net.minecraft.core.BlockPos(0, -60, -6)).is(net.minecraft.world.level.block.Blocks.CALCITE);
				d.discard();
				return new double[] {dv.blokSayisi(), icerde, tasDegismedi ? 1 : 0, kalsit ? 1 : 0};
			});
			kontrol("gecici duvar: halka konuldu (blok)", duvar[0], duvar[0] > 30);
			kontrol("gecici duvar: halkadaki domuz ice itildi", duvar[1], duvar[1] < 3.6);
			kontrol("gecici duvar: dolu blok (tas) degismedi, bos yere kalsit", duvar[2] + duvar[3], duvar[2] == 1 && duvar[3] == 1);
			context.waitTicks(42);
			boolean dondu = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.champion.GeciciDuvar.aktifSayisi() == 0
					&& sv.overworld().getBlockState(new net.minecraft.core.BlockPos(0, -60, -6)).isAir()
					&& sv.overworld().getBlockState(new net.minecraft.core.BlockPos(-4, -60, -10)).is(net.minecraft.world.level.block.Blocks.STONE));
			kontrol("gecici duvar: sure dolunca bloklar eski haline dondu", dondu ? 1 : 0, dondu);
			s.runCommand("setblock -4 -60 -10 minecraft:air");

			// YonluKalkan: önden gelen hasar %40 azalır (ilk örnek sönmesi kapalı), arkadan tam
			double[] yk = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Pig d = domuz(p, 0, 5);
				com.kuzencraft.sampiyonlar.champion.YonluKalkan.ver(d, new Vec3(0, 0, -1), 0.4, 2, 100, false);
				double on = com.kuzencraft.sampiyonlar.champion.YonluKalkan.uygula(d, p, 100);
				d.snapTo(p.getX(), p.getY(), p.getZ() - 5, 0, 0);
				double arka = com.kuzencraft.sampiyonlar.champion.YonluKalkan.uygula(d, p, 100);
				com.kuzencraft.sampiyonlar.champion.YonluKalkan.kaldir(d);
				d.discard();
				return new double[] {on, arka};
			});
			kontrol("yonlu kalkan: onden %40 azaldi", yk[0], Math.abs(yk[0] - 60) < 0.01);
			kontrol("yonlu kalkan: arkadan tam (kalkan ters yonde)", yk[1], Math.abs(yk[1] - 100) < 0.01);

			// Parti 14 — Olumsuzluk: hasar almaz ama hedef alınabilir kalır; bitince hasar işler
			double[] ol = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				LivingEntity k = com.kuzencraft.sampiyonlar.champion.Kukla.koy(sv.overworld(), p.position().add(0, 0, 4), 180, Takimlar.KIRMIZI, false);
				com.kuzencraft.sampiyonlar.champion.Olumsuzluk.ver(k, 40);
				float once = k.getHealth();
				com.kuzencraft.sampiyonlar.stat.Hasar.yetenek(p, k, 100, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.GERCEK);
				k.hurtServer(sv.overworld(), sv.overworld().damageSources().generic(), 5);
				float olumsuz = once - k.getHealth();
				boolean hedef = com.kuzencraft.sampiyonlar.champion.KitleKontrol.dusmanMi(p, k);
				com.kuzencraft.sampiyonlar.champion.Olumsuzluk.kaldir(k);
				k.damageCooldownTime = 0;
				com.kuzencraft.sampiyonlar.stat.Hasar.yetenek(p, k, 100, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.GERCEK);
				float sonra = once - k.getHealth();
				k.discard();
				return new double[] {olumsuz, hedef ? 1 : 0, sonra};
			});
			kontrol("olumsuzluk: hasar islemedi (yetenek + vanilla)", ol[0], ol[0] < 0.01);
			kontrol("olumsuzluk: hedef alinabilir kaldi", ol[1], ol[1] == 1);
			kontrol("olumsuzluk: kalkinca 100 gercek hasar", ol[2], Math.abs(ol[2] - 100) < 0.01);

			// UzakBagisiklik (Parti 13, Hilal Muhafız): dairenin dışındaki şampiyonun hasarı engellenir, içindekinin işler
			double[] ub = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Pig d = domuz(p, 0, 5);
				com.kuzencraft.sampiyonlar.champion.UzakBagisiklik.ver(d, 3, 40);
				float disaridan = com.kuzencraft.sampiyonlar.stat.Hasar.yetenek(p, d, 30, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.GERCEK);
				com.kuzencraft.sampiyonlar.champion.UzakBagisiklik.ver(d, 8, 40);
				float iceriden = com.kuzencraft.sampiyonlar.stat.Hasar.yetenek(p, d, 30, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.GERCEK);
				boolean domuzdan = com.kuzencraft.sampiyonlar.champion.UzakBagisiklik.engeller(d, d);
				com.kuzencraft.sampiyonlar.champion.UzakBagisiklik.kaldir(d);
				d.discard();
				return new double[] {disaridan, iceriden, domuzdan ? 1 : 0};
			});
			kontrol("uzak bagisiklik: 3 blokluk dairenin disindan (5 blok) hasar yok", ub[0], ub[0] == 0);
			kontrol("uzak bagisiklik: 8 blokluk dairenin icinden hasar isler", ub[1], ub[1] > 0);
			kontrol("uzak bagisiklik: sampiyon olmayan kaynak engellenmez", ub[2], ub[2] == 0);

			// Parti 11 ortak parçaları: Alay (yaratık alay edeni hedef alır, arınma kaldırır), Durdurulamaz (KK işlemez),
			// AtilmaEngeli (yere bağlı birimin atılması ilk tick'te durur), VurusEngeli (engel true → birim vuruşu 0)
			double[] p11 = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Pig d = domuz(p, 0, 4);
				var z = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(sv.overworld(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				z.setPos(p.position().add(3, 0, 3));
				sv.overworld().addFreshEntity(z);
				com.kuzencraft.sampiyonlar.champion.Alay.alayEt(z, d, 40);
				boolean alay = com.kuzencraft.sampiyonlar.champion.Alay.aktif(z) && z.getTarget() == d
						&& com.kuzencraft.sampiyonlar.champion.KitleKontrol.susturulduMu(z);
				com.kuzencraft.sampiyonlar.champion.KitleKontrol.arindir(z);
				boolean arindi = !com.kuzencraft.sampiyonlar.champion.Alay.aktif(z);
				com.kuzencraft.sampiyonlar.champion.Durdurulamaz.ver(d, 40);
				com.kuzencraft.sampiyonlar.champion.KitleKontrol.sersemlet(d, 40);
				boolean durdurulamaz = !com.kuzencraft.sampiyonlar.champion.KitleKontrol.sersemMi(d);
				com.kuzencraft.sampiyonlar.champion.Durdurulamaz.kaldir(d);
				com.kuzencraft.sampiyonlar.champion.AtilmaEngeli.yereBagla(d, 40);
				com.kuzencraft.sampiyonlar.champion.Hareket.atil(d, d.position().add(5, 0, 0), 0.8, 20, null, null);
				com.kuzencraft.sampiyonlar.champion.VurusEngeli.Engel engel = (a, h) -> h == d;
				com.kuzencraft.sampiyonlar.champion.VurusEngeli.ENGELLER.add(engel);
				float vurus = com.kuzencraft.sampiyonlar.stat.Hasar.birimden(z, d, 5, false);
				com.kuzencraft.sampiyonlar.champion.VurusEngeli.ENGELLER.remove(engel);
				z.discard();
				return new double[] {alay ? 1 : 0, arindi ? 1 : 0, durdurulamaz ? 1 : 0, vurus, d.getId()};
			});
			context.waitTicks(3);
			boolean atilmaSurdu = s.computeOnServer(sv -> {
				var d = (net.minecraft.world.entity.LivingEntity) sv.overworld().getEntity((int) p11[4]);
				boolean sonuc = d != null && com.kuzencraft.sampiyonlar.champion.Hareket.atiliyorMu(d);
				if (d != null) d.discard();
				return sonuc;
			});
			kontrol("alay: zombi alay edeni hedef aldi, susturuldu", p11[0], p11[0] == 1);
			kontrol("alay: arinma kaldirdi", p11[1], p11[1] == 1);
			kontrol("durdurulamaz: sersemletme islemedi", p11[2], p11[2] == 1);
			// Wiki Ground: "does not innately knockdown a target that is already performing a dash"; yetenek tuşu dışında
			// başlayan atılma (isabette atılma gibi) kapıya takılmaz
			kontrol("atilma engeli: yere bagliyken yetenek tusu disinda baslayan atilma suruyor (LoL)", atilmaSurdu ? 1 : 0, atilmaSurdu);
			atilmaBildirimi(s, context);
			kontrol("vurus engeli: birim vurusu bosa (0)", p11[3], p11[3] < 0.01);

			// Parti 12: KaliciYuk (ekle/sil/temizle), KkSavma (savuşturucu sersemletme/kökleme/havaya kaldırmayı engeller, yavaşlatmayı değil)
			double[] p12 = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				com.kuzencraft.sampiyonlar.champion.KaliciYuk.ekle(p, "test.a", 3);
				com.kuzencraft.sampiyonlar.champion.KaliciYuk.ekle(p, "test.a", 4);
				com.kuzencraft.sampiyonlar.champion.KaliciYuk.ayarla(p, "baska.b", 2);
				double a = com.kuzencraft.sampiyonlar.champion.KaliciYuk.al(p, "test.a");
				com.kuzencraft.sampiyonlar.champion.KaliciYuk.sil(p, "test.");
				double aSil = com.kuzencraft.sampiyonlar.champion.KaliciYuk.al(p, "test.a"), b = com.kuzencraft.sampiyonlar.champion.KaliciYuk.al(p, "baska.b");
				com.kuzencraft.sampiyonlar.champion.KaliciYuk.hepsiniTemizle(List.of(p));
				double bSil = com.kuzencraft.sampiyonlar.champion.KaliciYuk.al(p, "baska.b");
				Pig d = domuz(p, 0, 4);
				boolean[] acik = {true};
				com.kuzencraft.sampiyonlar.champion.KkSavma.ekle((h, k) -> acik[0] && h == d);
				KitleKontrol.sersemlet(d, 40);
				KitleKontrol.kokle(d, 40);
				KitleKontrol.havayaKaldir(d, 20, 1);
				KitleKontrol.yavaslat(d, 40, 0.5);
				double savuldu = (KitleKontrol.sersemMi(d) ? 1 : 0) + (KitleKontrol.kokluMu(d) ? 1 : 0) + (KitleKontrol.havadaMi(d) ? 1 : 0);
				double yavas = KitleKontrol.yavaslamaOrani(d);
				acik[0] = false;
				KitleKontrol.sersemlet(d, 40);
				double sonra = KitleKontrol.sersemMi(d) ? 1 : 0;
				d.discard();
				return new double[] {a, aSil, b, bSil, savuldu, yavas, sonra};
			});
			kontrol("kalici yuk: ekle 3 + 4 = 7", p12[0], p12[0] == 7);
			kontrol("kalici yuk: on ekle sil yalniz kendi anahtarlarini siler", p12[1] * 10 + p12[2], p12[1] == 0 && p12[2] == 2);
			kontrol("kalici yuk: hepsiniTemizle", p12[3], p12[3] == 0);
			kontrol("kk savma: sersemletme/kokleme/havaya kaldirma savusturuldu", p12[4], p12[4] == 0);
			kontrol("kk savma: yavaslatma etkilenmez", p12[5], Math.abs(p12[5] - 0.5) < 0.001);
			kontrol("kk savma: savusturucu kapaninca sersemletme tutar", p12[6], p12[6] == 1);
			// HedefliAtis (Parti 15): hedefe kilitli mermi uzaklık / hız kadar sonra varır; rüzgar duvarı yolu keserse varmaz
			int[] varan = new int[1];
			int[] hedefDomuz = new int[1];
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.snapTo(0.5, -60, 0.5, 0, 0);
				Takimlar.katil(p, Takimlar.MAVI);
				Pig d = domuz(p, 0, 6);
				hedefDomuz[0] = d.getId();
				com.kuzencraft.sampiyonlar.champion.HedefliAtis.at(p, d, p.getEyePosition(), 0.5, 0, 0, e -> varan[0]++);
			});
			context.waitTicks(5);
			int erken = s.computeOnServer(sv -> varan[0]);
			context.waitTicks(12);
			int sonra = s.computeOnServer(sv -> varan[0]);
			kontrol("hedefli atis: yolda henuz varmadi", erken, erken == 0);
			kontrol("hedefli atis: ~12 tick sonra varip isabet etti", sonra, sonra == 1);
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				ServerPlayer rakip = net.fabricmc.fabric.api.entity.FakePlayer.get(sv.overworld());
				sv.getScoreboard().addPlayerToTeam(rakip.getScoreboardName(), Takimlar.takim(sv.getScoreboard(), Takimlar.KIRMIZI));
				com.kuzencraft.sampiyonlar.champion.champions.RuzgarKilici.testDuvari(rakip, p.position().add(0, 0, 3), new Vec3(0, 0, 1), 60);
				var d = (LivingEntity) p.level().getEntity(hedefDomuz[0]);
				com.kuzencraft.sampiyonlar.champion.HedefliAtis.at(p, d, p.getEyePosition(), 0.5, 0, 0, e -> varan[0]++);
			});
			context.waitTicks(20);
			int duvarli = s.computeOnServer(sv -> varan[0]) - sonra;
			kontrol("hedefli atis: ruzgar duvarina takildi", duvarli, duvarli == 0);
			s.runOnServer(sv -> {
				com.kuzencraft.sampiyonlar.champion.champions.RuzgarKilici.testDuvarlariTemizle();
				Takimlar.katil(oyuncu(sv), null);
				var d = oyuncu(sv).level().getEntity(hedefDomuz[0]);
				if (d != null) d.discard();
			});

			// Parti 16 ortak parçaları: KalkanKirma, CanEsigi, Kamuflaj, Yutma
			double[] p16 = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Pig d = domuz(p, 0, 4);
				com.kuzencraft.sampiyonlar.champion.Destek.kalkan(d, 300, 100);
				double onceKalkan = d.getAbsorptionAmount();
				boolean kirildi = com.kuzencraft.sampiyonlar.champion.KalkanKirma.kir(d) && d.getAbsorptionAmount() == 0;
				// CanEsigi: kanca hasar uygulanmadan önce çağrılır; eşik hesabı kalkanı da sayar
				double[] gelen = {0};
				com.kuzencraft.sampiyonlar.champion.CanEsigi.Kanca k = (h, son) -> { if (h == d) gelen[0] = son; };
				com.kuzencraft.sampiyonlar.champion.CanEsigi.KANCALAR.add(k);
				com.kuzencraft.sampiyonlar.stat.Hasar.yetenek(p, d, 30, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.GERCEK);
				com.kuzencraft.sampiyonlar.champion.CanEsigi.KANCALAR.remove(k);
				d.setHealth(d.getMaxHealth());
				boolean esik = com.kuzencraft.sampiyonlar.champion.CanEsigi.esikAltina(d, d.getMaxHealth() * 0.75, 0.3)
						&& !com.kuzencraft.sampiyonlar.champion.CanEsigi.esikAltina(d, d.getMaxHealth() * 0.65, 0.3);
				// Kamuflaj: yakında rakip yoksa gizli; kaldırınca görünür
				com.kuzencraft.sampiyonlar.champion.Kamuflaj.ver(d, 100, 3);
				boolean gizli = com.kuzencraft.sampiyonlar.champion.Kamuflaj.gizliMi(d);
				com.kuzencraft.sampiyonlar.champion.Kamuflaj.kaldir(d);
				boolean acik = !com.kuzencraft.sampiyonlar.champion.Gorunmezlik.aktif(d) && !com.kuzencraft.sampiyonlar.champion.Kamuflaj.aktif(d);
				// Yutma: yutulan dokunulmaz, hasar almaz, yutanın yerinde; çıkarınca normale döner
				Pig yutulan = domuz(p, 3, 4);
				com.kuzencraft.sampiyonlar.champion.Yutma.yut(d, yutulan, 100, true);
				float yCan = yutulan.getHealth();
				com.kuzencraft.sampiyonlar.stat.Hasar.yetenek(p, yutulan, 300, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.GERCEK);
				boolean yutuldu = com.kuzencraft.sampiyonlar.champion.Yutma.yutulduMu(yutulan) && yutulan.getHealth() == yCan
						&& !com.kuzencraft.sampiyonlar.champion.KitleKontrol.dusmanMi(p, yutulan) && yutulan.distanceTo(d) < 0.1
						&& com.kuzencraft.sampiyonlar.champion.Yutma.icindeki(d) == yutulan;
				com.kuzencraft.sampiyonlar.champion.Yutma.cikar(yutulan, d.position().add(2, 0, 0));
				boolean cikti = !com.kuzencraft.sampiyonlar.champion.Yutma.yutulduMu(yutulan)
						&& com.kuzencraft.sampiyonlar.champion.KitleKontrol.dusmanMi(p, yutulan) && yutulan.distanceTo(d) > 1.5;
				d.discard();
				yutulan.discard();
				return new double[] {onceKalkan, kirildi ? 1 : 0, gelen[0], esik ? 1 : 0, gizli ? 1 : 0, acik ? 1 : 0, yutuldu ? 1 : 0, cikti ? 1 : 0};
			});
			kontrol("kalkan kirma: domuzun kalkani kirildi", p16[0], p16[0] > 0 && p16[1] == 1);
			kontrol("can esigi: kanca hasardan once 1 (30 / 30 olcek) gordu", p16[2], Math.abs(p16[2] - 1) < 0.01);
			kontrol("can esigi: esik hesabi", p16[3], p16[3] == 1);
			kontrol("kamuflaj: rakipsiz gizli, kaldirinca gorunur", p16[4] * 10 + p16[5], p16[4] == 1 && p16[5] == 1);
			kontrol("yutma: yutulan hasar almaz, hedef alinamaz, tasinir; cikinca normale doner", p16[6] * 10 + p16[7], p16[6] == 1 && p16[7] == 1);

			context.takeScreenshot("kutuphane-sonu");
		}
		if (!hatalar.isEmpty()) {
			throw new AssertionError("Kütüphane testleri başarısız: " + hatalar);
		}
	}

	/** Oyuncuyu {@code ayak}'a koyup gözünü {@code hedef}'e çevirir; yere nişan noktası. */
	private static Vec3 bakNisan(ServerPlayer p, Vec3 ayak, Vec3 hedef) {
		Vec3 bak = hedef.subtract(ayak.add(0, p.getEyeHeight(), 0));
		double yatay = Math.sqrt(bak.x * bak.x + bak.z * bak.z);
		p.snapTo(ayak.x, ayak.y, ayak.z, (float) Math.toDegrees(Math.atan2(-bak.x, bak.z)), (float) -Math.toDegrees(Math.atan2(bak.y, yatay)));
		return Hedefleme.yereNisan(p, 20);
	}

	private static float zombiCan(MinecraftServer s, int id) {
		var e = oyuncu(s).level().getEntity(id);
		return e instanceof Zombie z && z.isAlive() ? z.getHealth() : 0F;
	}

	/**
	 * F18: kesilen atılma çağırana bildirilir ({@link Hareket#kesilince}: durdurma, yeni atılma; varan atılmada bildirim yok).
	 * F3 emniyeti: yetenek tuşu bağlamında köklü oyuncunun atılması başlamaz, {@code kokeRagmen} ve bağlam dışı başlar;
	 * süren atılma kökle kesilmez (wiki Root).
	 */
	private void atilmaBildirimi(TestServerContext s, ClientGameTestContext c) {
		List<Hareket.Kesilme> sebepler = new ArrayList<>();
		boolean[] vardi = {false};
		int[] domuzId = new int[1];
		Object[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Pig d = domuz(p, 0, 4);
			domuzId[0] = d.getId();
			Hareket.atil(d, d.position().add(8, 0, 0), 0.5, 40, x -> vardi[0] = true, null);
			Hareket.kesilince(d, sebepler::add);
			Hareket.durdur(d);
			Hareket.atil(d, d.position().add(8, 0, 0), 0.5, 40, null, null);
			Hareket.kesilince(d, sebepler::add);
			Hareket.atil(d, d.position().add(-8, 0, 0), 0.5, 40, null, null);
			boolean yeniSuruyor = Hareket.atiliyorMu(d);
			Hareket.durdur(d); // yenisinin bildirimi yok: liste değişmez
			// Kısa atılma varır: kesilince çağrılmaz, varinca çağrılır
			Hareket.atil(d, d.position().add(1.5, 0, 0), 0.5, 20, x -> vardi[0] = true, null);
			Hareket.kesilince(d, sebepler::add);

			KitleKontrol.kokle(p, 40);
			int e0 = com.kuzencraft.sampiyonlar.champion.AtilmaEngeli.emniyetEngeli;
			boolean[] b = new boolean[3];
			com.kuzencraft.sampiyonlar.champion.AtilmaEngeli.kullanimda(p, () -> b[0] = Hareket.atil(p, p.position().add(0, 0, 3), 0.5, 10, null, null));
			com.kuzencraft.sampiyonlar.champion.AtilmaEngeli.kullanimda(p, () -> com.kuzencraft.sampiyonlar.champion.AtilmaEngeli.kokeRagmen(
					() -> b[1] = Hareket.atil(p, p.position().add(0, 0, 3), 0.5, 10, null, null)));
			Hareket.durdur(p);
			KitleKontrol.arindir(p);
			b[2] = Hareket.atil(p, p.position().add(0, 0, 6), 0.4, 30, null, null); // bağlam dışı; sonra köklenir
			KitleKontrol.kokle(p, 40);
			return new Object[] {List.copyOf(sebepler), yeniSuruyor, b[0], b[1], b[2], com.kuzencraft.sampiyonlar.champion.AtilmaEngeli.emniyetEngeli - e0};
		});
		c.waitTicks(4);
		boolean kokteSuruyor = s.computeOnServer(sv -> Hareket.atiliyorMu(oyuncu(sv)));
		c.waitTicks(10);
		Object[] son = s.computeOnServer(sv -> {
			Hareket.durdur(oyuncu(sv));
			KitleKontrol.arindir(oyuncu(sv));
			var d = sv.overworld().getEntity(domuzId[0]);
			if (d != null) d.discard();
			return new Object[] {List.copyOf(sebepler), vardi[0]};
		});
		kontrol("atilma kesilince: durdur ve yeni atilma bildirildi", r[0],
				List.of(Hareket.Kesilme.DURDURMA, Hareket.Kesilme.YENI_ATILMA).equals(r[0]) && (Boolean) r[1]);
		kontrol("atilma kesilince: varan atilmada bildirim yok, varinca calisti", son[0] + " vardi=" + son[1],
				r[0].equals(son[0]) && (Boolean) son[1]);
		kontrol("koklu oyuncu yetenek tusu baglaminda atilamaz, kokeRagmen ve baglam disi atilir", r[2] + "/" + r[3] + "/" + r[4] + " emniyet=" + r[5],
				!(Boolean) r[2] && (Boolean) r[3] && (Boolean) r[4] && (Integer) r[5] == 1);
		kontrol("suren atilma kokle kesilmez (wiki Root)", kokteSuruyor ? 1 : 0, kokteSuruyor);
	}

	/** Yapay zekası açık, saldırmayan bir hedef: hareket testleri için (yapay zekasız yaratıklar hız almaz). */
	private static Pig domuz(ServerPlayer p, double dx, double dz) {
		Pig d = EntityTypes.PIG.create(p.level(), EntitySpawnReason.COMMAND);
		d.snapTo(p.getX() + dx, p.getY(), p.getZ() + dz, 180, 0);
		d.setPersistenceRequired();
		p.level().addFreshEntity(d);
		return d;
	}

	private static Zombie zombi(ServerPlayer p, double dx, double dz) {
		Zombie z = EntityTypes.ZOMBIE.create(p.level(), EntitySpawnReason.COMMAND);
		z.snapTo(p.getX() + dx, p.getY(), p.getZ() + dz, 180, 0);
		z.setNoAi(true);
		z.setPersistenceRequired();
		p.level().addFreshEntity(z);
		return z;
	}
}
