package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Alay;
import com.kuzencraft.sampiyonlar.champion.AtilmaEngeli;
import com.kuzencraft.sampiyonlar.champion.Durdurulamaz;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.DengeBekcisi;
import com.kuzencraft.sampiyonlar.champion.champions.KucukCekic;
import com.kuzencraft.sampiyonlar.champion.champions.OlumsuzKomutan;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 11. parti: Denge Bekçisi (Denge Bekçisi), Ölümsüz Komutan (Ölümsüz Komutan), Küçük Çekiç (Küçük Çekiç). Hedefler antrenman kuklası (1000 can, 0 zırh /
 * büyü direnci, şampiyon sayılır). Oyuncu mavi takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu (dereceler
 * en üstte, eşya yok: YG 0, bonus SG 0, bonus can 0, kritik 0). 1 blok = 56 LoL birimi.
 * SG (18): Denge Bekçisi 64 + 3×17 = 115; Ölümsüz Komutan 68 + 4×17 = 136; Küçük Çekiç 56 + 4×17 = 124.
 * Can (18): Denge Bekçisi 610 + 99×17 = 2293; Ölümsüz Komutan 655 + 95×17 = 2270; Küçük Çekiç 610 + 110×17 = 2480.
 */
public class Parti11Test extends TestTabani {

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
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = () -> 1.0); // kritik yok

			dengeBekcisi();
			olumsuzKomutan();
			kucukCekic();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti11-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("11. parti testleri başarısız: " + hatalar);
	}

	// --- Denge Bekçisi -------------------------------------------------------------------------------------------------

	private void dengeBekcisi() {
		hazirla("denge_bekcisi");
		double ad = s.computeOnServer(sv -> st(sv).ad());
		kontrol("DB: 18. seviye SG 115", ad, Math.abs(ad - 115) < 0.01);

		// Pasif + W: yetenek kullanınca Ki Bariyeri 128,59 (bonus can 0); Bekçi kılıcın yanında → sığınak hemen hazır
		yetenek(1);
		c.waitTicks(3);
		double[] w = s.computeOnServer(sv -> new double[] {oyuncu(sv).getAbsorptionAmount(),
				DengeBekcisi.siginakHazir(durum(sv), sv.overworld().getGameTime()) ? 1 : 0});
		kontrol("DB pasif: Ki Bariyeri 128,59", w[0], Math.abs(w[0] - 128.59) < 0.5);
		kontrol("DB W: Bekci icerde, siginak hemen hazir", w[1], w[1] == 1);
		// Sığınaktaki Bekçi'ye düşman yaratığın vuruşu boşa gider
		float boşa = s.computeOnServer(sv -> {
			var z = EntityTypes.ZOMBIE.create(sv.overworld(), EntitySpawnReason.COMMAND);
			z.setPos(oyuncu(sv).position().add(0, 0, 3));
			sv.overworld().addFreshEntity(z);
			float k = Hasar.birimden(z, oyuncu(sv), 100, false);
			z.discard();
			return k;
		});
		kontrol("DB W: siginakta normal vurus bosa (0)", boşa, boşa < 0.01);
		c.waitTicks(40);
		float sonra = s.computeOnServer(sv -> {
			var z = EntityTypes.ZOMBIE.create(sv.overworld(), EntitySpawnReason.COMMAND);
			z.setPos(oyuncu(sv).position().add(0, 0, 3));
			sv.overworld().addFreshEntity(z);
			oyuncu(sv).setAbsorptionAmount(0);
			float k = Hasar.birimden(z, oyuncu(sv), 100, false);
			z.discard();
			return k;
		});
		kontrol("DB W: 1,75 sn sonra vurus isliyor", sonra, sonra > 1);
		temizle();

		// Q: kılıç (0,0)'da, Bekçi 10 blok güneyde; aradaki kukla kılıca çarpar: güçlü vuruşlar + %45 yavaşlatma
		hazirla("denge_bekcisi");
		c.waitTicks(2);
		int q = kukla(0, 5);
		s.runCommand("tp @p 0.5 -60 10.5 180 0");
		c.waitTicks(3);
		yetenek(0);
		c.waitTicks(4);
		double yavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, q)));
		c.waitTicks(10);
		boolean[] qd = s.computeOnServer(sv -> new boolean[] {DengeBekcisi.kilicUcuyor(durum(sv)), DengeBekcisi.qGuclu(durum(sv))});
		kontrol("DB Q: kilic Bekci'ye vardi", qd[0] ? 1 : 0, !qd[0]);
		kontrol("DB Q: kilic sampiyona carpti (guclu)", qd[1] ? 1 : 0, qd[1]);
		kontrol("DB Q: carptigi kukla %45 yavas", yavas, Math.abs(yavas - 0.45) < 0.001);
		// Güçlü vuruş: 115 fiziksel + (40 + %7 × 1000) büyü = 225; 3 vuruştan biri harcanır
		s.runCommand("tp @p 0.5 -60 7 180 0");
		c.waitTicks(2);
		float once = kayip(q);
		saldir(q);
		c.waitTicks(3);
		float v1 = kayip(q) - once;
		int kalan = s.computeOnServer(sv -> DengeBekcisi.qVurus(durum(sv)));
		kontrol("DB Q: guclu vurus 115 + 110 = 225", v1, Math.abs(v1 - 225) < 1);
		kontrol("DB Q: 2 vurus kaldi", kalan, kalan == 2);
		temizle();

		// E: 4 bloktaki kukla 160 fiziksel alır ve alay eder; enerji 400 - 150 + 50 (+ yenilenme)
		hazirla("denge_bekcisi");
		int e = kukla(0, 4);
		yetenek(2);
		c.waitTicks(12);
		float e1 = kayip(e);
		boolean alay = s.computeOnServer(sv -> Alay.aktif(kuklaVarlik(sv, e)));
		double enerji = s.computeOnServer(sv -> st(sv).mana);
		kontrol("DB E: yoldaki kukla 160", e1, Math.abs(e1 - 160) < 1);
		kontrol("DB E: kukla alay ediyor", alay ? 1 : 0, alay);
		kontrol("DB E: enerji iadesi (~300)", enerji, enerji > 296 && enerji < 315);
		temizle();

		// R: 20 blok ötedeki dost kukla (canı 400/1000 → eksik %60): en çok kalkan 512; 3 sn sonra yanına ışınlanır
		hazirla("denge_bekcisi");
		int dost = s.computeOnServer(sv -> {
			Kukla k = Kukla.koy(sv.overworld(), oyuncu(sv).position().add(0, 0, 20), 180, Takimlar.MAVI, false);
			k.setHealth(400);
			return k.getId();
		});
		c.waitTicks(2);
		yetenek(3);
		c.waitTicks(3);
		double rk = s.computeOnServer(sv -> DengeBekcisi.sonRKalkani());
		kontrol("DB R: eksik %60 → kalkan 512", rk, Math.abs(rk - 512) < 0.5);
		c.waitTicks(64);
		double mesafe = s.computeOnServer(sv -> oyuncu(sv).position().distanceTo(kuklaVarlik(sv, dost).position()));
		kontrol("DB R: 3 sn sonra dostun yaninda", mesafe, mesafe < 5);
		temizle();
	}

	// --- Ölümsüz Komutan -----------------------------------------------------------------------------------------------

	private void olumsuzKomutan() {
		hazirla("olumsuz_komutan");
		double ad = s.computeOnServer(sv -> st(sv).ad());
		kontrol("OK: 18. seviye SG 136", ad, Math.abs(ad - 136) < 0.01);

		// Q tam yük (2 sn): 350 + %240 × 136 = 676,4; 2,25 sn sersem
		int q = kukla(0, 6);
		yetenek(0);
		c.waitTicks(43);
		float q1 = kayip(q);
		double[] k = s.computeOnServer(sv -> OlumsuzKomutan.sonKiyim());
		boolean sersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, q)));
		kontrol("OK Q: tam yuk 676,4", q1, Math.abs(q1 - 676.4) < 1);
		kontrol("OK Q: tam yukte 2,25 sn sersem (45 tick)", k[2], k[2] == 45 && sersem);
		temizle();
		// Kısa yük (yarım sn): 198,8 + (676,4 - 198,8) × yük/2; sersem yok
		hazirla("olumsuz_komutan");
		int q2 = kukla(0, 6);
		yetenek(0);
		c.waitTicks(10);
		yetenek(0);
		c.waitTicks(3);
		float qk = kayip(q2);
		double[] kk = s.computeOnServer(sv -> OlumsuzKomutan.sonKiyim());
		double bek = 198.8 + (676.4 - 198.8) * kk[0] / 2;
		kontrol("OK Q: kisa yuk (" + String.format("%.2f", kk[0]) + " sn) hasari", qk, Math.abs(qk - bek) < 1 && kk[0] < 0.7);
		kontrol("OK Q: kisa yukte sersem yok", kk[2], kk[2] == 0);
		temizle();

		// W: kalkan 120 + %16 × 2270 = 483,2; 3 sn sonra tekrar basınca 140 + %14 × 1000 = 280 büyü
		hazirla("olumsuz_komutan");
		int w = kukla(0, 3);
		yetenek(1);
		c.waitTicks(2);
		double kalkan = s.computeOnServer(sv -> (double) oyuncu(sv).getAbsorptionAmount());
		kontrol("OK W: kalkan 483,2", kalkan, Math.abs(kalkan - 483.2) < 0.5);
		yetenek(1);
		c.waitTicks(2);
		float wErken = kayip(w);
		c.waitTicks(60);
		yetenek(1);
		c.waitTicks(2);
		float w1 = kayip(w);
		kontrol("OK W: 3 sn dolmadan patlamaz", wErken, wErken < 0.5);
		kontrol("OK W: patlama 280", w1, Math.abs(w1 - 280) < 1);
		temizle();

		// E: 0,25 sn sonra kükreme: 205 büyü + %60 yavaşlatma
		hazirla("olumsuz_komutan");
		int e = kukla(0, 6);
		yetenek(2);
		c.waitTicks(12);
		float e1 = kayip(e);
		double ey = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, e)));
		kontrol("OK E: 205 buyu", e1, Math.abs(e1 - 205) < 1);
		kontrol("OK E: %60 yavas", ey, Math.abs(ey - 0.6) < 0.001);
		temizle();

		// R: 14 blok ötedeki kuklaya hücum; durdurulamaz; çarpınca yere vurur (yük süresine göre hasar) ve sersemletir
		hazirla("olumsuz_komutan");
		int r = kukla(0, 14);
		yetenek(3);
		c.waitTicks(6);
		boolean durdurulamaz = s.computeOnServer(sv -> Durdurulamaz.aktif(oyuncu(sv)));
		boolean bitti = false;
		for (int i = 0; i < 80 && !bitti; i++) {
			c.waitTicks(2);
			bitti = !s.computeOnServer(sv -> OlumsuzKomutan.hucumda(durum(sv)));
		}
		c.waitTicks(2);
		float r1 = kayip(r);
		double[] y = s.computeOnServer(sv -> OlumsuzKomutan.sonYereVurus());
		double rb = 450 + (1350 - 450) * Math.min(1, y[0] / 3);
		boolean rSersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, r)));
		kontrol("OK R: hucum sirasinda durdurulamaz", durdurulamaz ? 1 : 0, durdurulamaz);
		kontrol("OK R: kuklaya carpip bitti", bitti ? 1 : 0, bitti);
		kontrol("OK R: yere vurus (" + String.format("%.2f", y[0]) + " sn) hasari", r1, Math.abs(r1 - rb) < 1.5);
		kontrol("OK R: yakindaki kukla sersem", rSersem ? 1 : 0, rSersem);
		temizle();

		// W pasifi: vanilla yaratık modda şampiyon sayılır (Katilim.sampiyonMu) → katılım kalıcı +15 can
		hazirla("olumsuz_komutan");
		double[] kc = s.computeOnServer(sv -> {
			double once = oyuncu(sv).getMaxHealth();
			var z = EntityTypes.ZOMBIE.create(sv.overworld(), EntitySpawnReason.COMMAND);
			z.setPos(oyuncu(sv).position().add(0, 0, 3));
			sv.overworld().addFreshEntity(z);
			Hasar.yetenek(oyuncu(sv), z, 100000, Hasar.Tur.GERCEK);
			return new double[] {once, OlumsuzKomutan.kaliciCan(durum(sv))};
		});
		c.waitTicks(3);
		double sonraCan = s.computeOnServer(sv -> (double) oyuncu(sv).getMaxHealth());
		kontrol("OK W pasif: sampiyon katilimi +15 kalici", kc[1], Math.abs(kc[1] - 15) < 0.001);
		kontrol("OK W pasif: azami can +15", sonraCan - kc[0], Math.abs(sonraCan - kc[0] - 15) < 0.01);

		// Pasif: ölümcül hasar → 1,5 sn durgun, sonra azami canla zombi; can erir
		s.runOnServer(sv -> oyuncu(sv).hurtServer(sv.overworld(), oyuncu(sv).damageSources().generic(), 100000));
		c.waitTicks(2);
		double[] z = s.computeOnServer(sv -> new double[] {OlumsuzKomutan.zombiMi(durum(sv)) ? 1 : 0, oyuncu(sv).isAlive() ? 1 : 0,
				oyuncu(sv).getHealth() / oyuncu(sv).getMaxHealth(), KitleKontrol.sersemMi(oyuncu(sv)) ? 1 : 0});
		kontrol("OK pasif: olmedi, zombi oldu", z[0], z[0] == 1 && z[1] == 1);
		kontrol("OK pasif: tam canla, durgun", z[2], z[2] > 0.99 && z[3] == 1);
		c.waitTicks(60);
		double[] z2 = s.computeOnServer(sv -> new double[] {oyuncu(sv).getHealth() / oyuncu(sv).getMaxHealth(), st(sv).saldiriHizi()});
		kontrol("OK pasif: can eriyor", z2[0], z2[0] < 0.97 && z2[0] > 0.3);
		kontrol("OK pasif: saldiri hizi 1,75", z2[1], Math.abs(z2[1] - 1.75) < 0.01);
		// Zombiyken vuruş: 136 + %10 × 1000 = 236
		int zv = kukla(0, 2);
		c.waitTicks(2);
		saldir(zv);
		c.waitTicks(3);
		float zk = kayip(zv);
		kontrol("OK pasif: zombi vurusu 136 + 100", zk, Math.abs(zk - 236) < 1);
		// Şampiyon değiştirmek zombiliği bitirir (gerçek ölüm test dünyasını bozmasın)
		hazirla("kucuk_cekic");
		temizle();
	}

	// --- Küçük Çekiç ---------------------------------------------------------------------------------------------------

	private void kucukCekic() {
		hazirla("kucuk_cekic");
		c.waitTicks(2);
		double[] st0 = s.computeOnServer(sv -> new double[] {st(sv).ad(), st(sv).zirh()});
		kontrol("KC: 18. seviye SG 124", st0[0], Math.abs(st0[0] - 124) < 0.01);
		kontrol("KC W pasif: zirh 120 × 1,16 = 139,2", st0[1], Math.abs(st0[1] - 139.2) < 0.01);

		// Pasif: 5 bloktan kalkan fırlatma: 124 + 198,82 = 322,82; kalkan yere düşer, alınca %21,06 × 2480 = 522,3 kalkan
		int p = kukla(0, 5);
		saldir(p);
		c.waitTicks(4);
		float p1 = kayip(p);
		kontrol("KC pasif: uzaktan vurus 322,82", p1, Math.abs(p1 - 322.82) < 1);
		Vec3 yer = s.computeOnServer(sv -> KucukCekic.kalkanYeri(durum(sv)));
		kontrol("KC pasif: kalkan yere dustu", yer == null ? 0 : 1, yer != null);
		if (yer != null) {
			c.waitTicks(22);
			s.runCommand("tp @p " + yer.x + " " + yer.y + " " + yer.z);
			c.waitTicks(3);
			double ab = s.computeOnServer(sv -> (double) oyuncu(sv).getAbsorptionAmount());
			kontrol("KC pasif: kalkani alinca 522,3", ab, Math.abs(ab - 522.29) < 0.5);
		}
		temizle();

		// Q: 0,33 sn sonra 130 + %9 × 1000 = 220, 1 sn sonra tekrar (440); çatlak %32 yavaşlatır
		hazirla("kucuk_cekic");
		int q = kukla(0, 4);
		yetenek(0);
		c.waitTicks(10);
		float q1 = kayip(q);
		double qy = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, q)));
		c.waitTicks(22);
		float q2 = kayip(q);
		kontrol("KC Q: ilk vurus 220", q1, Math.abs(q1 - 220) < 1);
		kontrol("KC Q: catlak %32 yavas", qy, Math.abs(qy - 0.32) < 0.001);
		kontrol("KC Q: patlama ile toplam 440", q2, Math.abs(q2 - 440) < 1);
		temizle();

		// W: auradaki kukla atılmaya kalkınca durur, havaya kalkar, 230 büyü alır, yere bağlanır
		hazirla("kucuk_cekic");
		int w = kukla(0, 4);
		yetenek(1);
		c.waitTicks(2);
		s.runOnServer(sv -> Hareket.atil(kuklaVarlik(sv, w), kuklaVarlik(sv, w).position().add(6, 0, 0), 1.0, 20, null, null));
		c.waitTicks(3);
		float w1 = kayip(w);
		boolean[] wd = s.computeOnServer(sv -> {
			LivingEntity e = kuklaVarlik(sv, w);
			return new boolean[] {KucukCekic.sonDurdurma() == w, AtilmaEngeli.yereBagliMi(e), Hareket.atiliyorMu(e)};
		});
		kontrol("KC W: atilma durdu", wd[0] && !wd[2] ? 1 : 0, wd[0] && !wd[2]);
		kontrol("KC W: 230 buyu", w1, Math.abs(w1 - 230) < 1);
		kontrol("KC W: yere bagli", wd[1] ? 1 : 0, wd[1]);
		temizle();

		// E: kukla 3 blokta, arkasında (z = 8) duvar: 120 + 120 = 240, sersem; duvarsız 120
		hazirla("kucuk_cekic");
		s.runCommand("fill -2 -60 8 3 -57 8 minecraft:stone");
		int e = kukla(0, 3);
		c.waitTicks(2);
		yetenek(2);
		c.waitTicks(20);
		float e1 = kayip(e);
		boolean[] ed = s.computeOnServer(sv -> new boolean[] {KitleKontrol.sersemMi(kuklaVarlik(sv, e)), KucukCekic.sonCivileme() == e});
		kontrol("KC E: duvara civilendi (240)", e1, Math.abs(e1 - 240) < 1 && ed[1]);
		kontrol("KC E: duvarda sersem", ed[0] ? 1 : 0, ed[0]);
		s.runCommand("fill -2 -60 8 3 -57 8 minecraft:air");
		temizle();
		hazirla("kucuk_cekic");
		int e2 = kukla(0, 3);
		c.waitTicks(2);
		yetenek(2);
		c.waitTicks(20);
		float e3 = kayip(e2);
		kontrol("KC E: duvarsiz yalniz 120", e3, Math.abs(e3 - 120) < 1);
		temizle();

		// R kısa basış: 200 fiziksel + 1 sn havaya kaldırma
		hazirla("kucuk_cekic");
		int r = kukla(0, 6);
		yetenek(3);
		c.waitTicks(3);
		yetenek(3);
		c.waitTicks(6);
		float r1 = kayip(r);
		boolean havada = s.computeOnServer(sv -> KitleKontrol.havadaMi(kuklaVarlik(sv, r)));
		kontrol("KC R kisa: 200", r1, Math.abs(r1 - 200) < 1);
		kontrol("KC R kisa: havada", havada ? 1 : 0, havada);
		temizle();
		// R yüklü (1,5 sn): 400 fiziksel; kukla çok uzağa savrulur
		hazirla("kucuk_cekic");
		int r2 = kukla(0, 10);
		yetenek(3);
		c.waitTicks(30);
		yetenek(3);
		c.waitTicks(12);
		float r3 = kayip(r2);
		c.waitTicks(30);
		double rz = s.computeOnServer(sv -> kuklaVarlik(sv, r2).getZ());
		kontrol("KC R yuklu: 400", r3, Math.abs(r3 - 400) < 1);
		kontrol("KC R yuklu: kukla 30+ blok savruldu", rz, rz > 30);
		temizle();
	}

	// --- Yardımcılar ---------------------------------------------------------------------------------------------

	protected void hazirla(String sampiyon) {
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), sampiyon);
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			oyuncu(sv).removeAllEffects();
			oyuncu(sv).setAbsorptionAmount(0);
			Statlar st = st(sv);
			if (st != null) {
				st.mana = st.maxMana();
				st.sonrakiSaldiri = 0;
			}
		});
		c.waitTicks(3);
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
	}

	@SuppressWarnings("unused")
	protected void f5Ekran(String ad) {
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		c.waitTicks(2);
		c.takeScreenshot("parti11-" + ad);
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
	}
}
