package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.GeciciDuvar;
import com.kuzencraft.sampiyonlar.champion.GizliTuzak;
import com.kuzencraft.sampiyonlar.champion.Gorunmezlik;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Korluk;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.OlumEsigi;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.BuzTrolu;
import com.kuzencraft.sampiyonlar.champion.champions.OlmezSavasci;
import com.kuzencraft.sampiyonlar.champion.champions.ZehirliIzci;
import com.kuzencraft.sampiyonlar.mac.Totem;
import com.kuzencraft.sampiyonlar.mac.Totemler;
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
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * 10. parti: Zehirli İzci (Zehirli İzci), Ölmez Savaşçı (Ölmez Savaşçı), Buz Trolü (Buz Trolü). Hedefler antrenman kuklası (1000 can,
 * 0 zırh / büyü direnci, şampiyon sayılır). Oyuncu mavi takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu
 * (dereceler en üstte, eşya yok: YG 0, bonus SG 0, kritik 0). 1 blok = 56 LoL birimi.
 * SG (18): Zehirli İzci 54 + 3×17 = 105; Ölmez Savaşçı 66 + 4,5×17 = 142,5; Buz Trolü 68 + 4,5×17 = 144,5.
 */
public class Parti10Test extends TestTabani {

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

			zehirliIzci();
			olmezSavasci();
			buzTrolu();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> GizliTuzak.hepsiniTemizle());
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti10-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("10. parti testleri başarısız: " + hatalar);
	}

	// --- Zehirli İzci ------------------------------------------------------------------------------------------------

	private void zehirliIzci() {
		// Q: 8 bloktaki kuklaya dart: 260 büyü, 3 sn körlük (şampiyon)
		hazirla("zehirli_izci");
		int q = kukla(0, 8);
		yetenek(0);
		c.waitTicks(8);
		float q1 = kayip(q);
		int kor = s.computeOnServer(sv -> Korluk.kalan(kuklaVarlik(sv, q)));
		kontrol("ZI Q: dart 260 buyu", q1, Math.abs(q1 - 260) < 1);
		kontrol("ZI Q: kukla ~3 sn kor (sampiyon)", kor, kor > 45 && kor <= 60);
		f5Ekran("zi-q-kor");
		temizle();

		// Körlük: kör iken normal vuruş ıskalar; açılınca 105 + E isabeti 65 = 170, sonra 4 sn zehir 4 × 30 = 120
		hazirla("zehirli_izci");
		int k = kukla(0, 6);
		s.runOnServer(sv -> Korluk.ver(oyuncu(sv), 60));
		saldir(k);
		c.waitTicks(12);
		float iska = kayip(k);
		s.runOnServer(sv -> Korluk.kaldir(oyuncu(sv)));
		saldir(k);
		c.waitTicks(12);
		float isabet = kayip(k);
		c.waitTicks(82);
		float zehir = kayip(k) - isabet;
		kontrol("ZI korluk: kor oyuncunun vurusu iskaladi", iska, iska < 0.5);
		kontrol("ZI E: vurus 105 + zehirli atis 65", isabet, Math.abs(isabet - 170) < 1);
		kontrol("ZI E: 4 sn zehir 4 x 30 = 120", zehir, Math.abs(zehir - 120) < 1);
		temizle();

		// Pasif: 1,5 sn kıpırdamayınca görünmez; kıpırdayınca açılır ve 5 sn %80 saldırı hızı (seviye 18)
		hazirla("zehirli_izci");
		c.waitTicks(36);
		boolean[] g = s.computeOnServer(sv -> new boolean[] {ZehirliIzci.gizli(durum(sv)), Gorunmezlik.aktif(oyuncu(sv))});
		s.runCommand("tp @p 2.5 -60 0.5 0 0");
		c.waitTicks(3);
		double[] g2 = s.computeOnServer(sv -> new double[] {ZehirliIzci.gizli(durum(sv)) ? 1 : 0, Gorunmezlik.aktif(oyuncu(sv)) ? 1 : 0,
				st(sv).bonus("saldiriHizi")});
		kontrol("ZI pasif: 1,5 sn durunca gorunmez", g[0] && g[1] ? 1 : 0, g[0] && g[1]);
		kontrol("ZI pasif: kipirdayinca gorunur", g2[0] + g2[1], g2[0] == 0 && g2[1] == 0);
		kontrol("ZI pasif: surpriz %80 saldiri hizi", g2[2], Math.abs(g2[2] - 0.8) < 0.001);

		// W: pasif %28; kuklanın vuruşu pasifi düşürür; aktif %56 (vurulsa da sürer); bitince 5 sn dolmadan 0
		hazirla("zehirli_izci");
		int w = kukla(0, 3);
		c.waitTicks(2);
		double wPasif = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		s.runOnServer(sv -> Hasar.birimden((Mob) kuklaVarlik(sv, w), oyuncu(sv), 10, Hasar.Tur.FIZIKSEL));
		c.waitTicks(1);
		double wVuruldu = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		yetenek(1);
		c.waitTicks(1);
		s.runOnServer(sv -> Hasar.birimden((Mob) kuklaVarlik(sv, w), oyuncu(sv), 10, Hasar.Tur.FIZIKSEL));
		c.waitTicks(1);
		double wAktif = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		c.waitTicks(62);
		double wSon = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		kontrol("ZI W: pasif %28 hareket hizi", wPasif, Math.abs(wPasif - 0.28) < 0.001);
		kontrol("ZI W: sampiyon hasari pasifi dusurdu", wVuruldu, wVuruldu == 0);
		kontrol("ZI W: aktif %56, vurulsa da suruyor", wAktif, Math.abs(wAktif - 0.56) < 0.001);
		kontrol("ZI W: aktif bitti, 5 sn dolmadan pasif yok", wSon, wSon == 0);
		temizle();

		// R: 5 şarj; 15° aşağı bakınca ~6 blokta mantar; kurulurken rakibe görünür, kurulunca görünmez; kontrol totemi açar
		hazirla("zehirli_izci");
		s.runCommand("tp @p 0.5 -60 0.5 0 15");
		c.waitTicks(2);
		int sarj0 = s.computeOnServer(sv -> ZehirliIzci.sarj(durum(sv)));
		yetenek(3);
		c.waitTicks(2);
		double[] r1 = s.computeOnServer(sv -> {
			List<GizliTuzak> l = ZehirliIzci.mantarlar(oyuncu(sv));
			GizliTuzak t = l.isEmpty() ? null : l.getFirst();
			return new double[] {l.size(), ZehirliIzci.sarj(durum(sv)), t == null ? -1 : t.getZ(),
					t != null && t.aciga(Takimlar.KIRMIZI) ? 1 : 0};
		});
		c.waitTicks(22);
		double[] r2 = s.computeOnServer(sv -> {
			GizliTuzak t = ZehirliIzci.mantarlar(oyuncu(sv)).getFirst();
			boolean rakip = t.aciga(Takimlar.KIRMIZI), kendi = t.aciga(Takimlar.MAVI);
			Totem kt = Totemler.olustur(sv.overworld(), t.position().add(2, 0, 0), Takimlar.KIRMIZI, true, null, -1);
			boolean totemle = t.aciga(Takimlar.KIRMIZI);
			sv.getScoreboard().removePlayerFromTeam(kt.getScoreboardName());
			kt.discard();
			return new double[] {rakip ? 1 : 0, kendi ? 1 : 0, totemle ? 1 : 0};
		});
		kontrol("ZI R: 5 sarjdan 4'e, bir mantar", r1[0] * 10 + r1[1], sarj0 == 5 && r1[0] == 1 && r1[1] == 4);
		kontrol("ZI R: mantar ~6 blokta", r1[2], r1[2] > 4.5 && r1[2] < 8);
		kontrol("ZI R: kurulurken rakibe gorunur", r1[3], r1[3] == 1);
		kontrol("ZI R: kurulunca rakibe gorunmez, kendi takimina gorunur", r2[0] * 10 + r2[1], r2[0] == 0 && r2[1] == 1);
		kontrol("ZI R: rakip kontrol totemi mantari aciga cikarir", r2[2], r2[2] == 1);
		f5Ekran("zi-r-mantar");
		// Aynı yere ikinci mantar: ilkinin üstüne düşer, 550 birim (9,8 blok) ileri seker
		yetenek(3);
		c.waitTicks(2);
		double sekme = s.computeOnServer(sv -> {
			List<GizliTuzak> l = ZehirliIzci.mantarlar(oyuncu(sv));
			return l.size() < 2 ? -1 : l.get(1).getZ() - l.get(0).getZ();
		});
		kontrol("ZI R: mantarin ustune atilan mantar ~9,8 blok seker", sekme, sekme > 8 && sekme < 11.5);
		// İlk mantara kukla basar: patlar; 450 birim (8 blok) içindekiler %50 yavaş, 4 sn'de 450 büyü zehri
		c.waitTicks(22);
		Vec3 m = s.computeOnServer(sv -> ZehirliIzci.mantarlar(oyuncu(sv)).getFirst().position());
		int basan = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), m, 180, Takimlar.KIRMIZI, false).getId());
		int yakin = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), m.add(4, 0, -1), 180, Takimlar.KIRMIZI, false).getId());
		c.waitTicks(3);
		double[] patlama = s.computeOnServer(sv -> new double[] {ZehirliIzci.mantarlar(oyuncu(sv)).size(),
				KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, basan)), KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, yakin))});
		f5Ekran("zi-r-patlama");
		c.waitTicks(82);
		float z1 = kayip(basan), z2 = kayip(yakin);
		kontrol("ZI R: basilan mantar patladi, digeri duruyor", patlama[0], patlama[0] == 1);
		kontrol("ZI R: iki kukla %50 yavas", patlama[1] + patlama[2], Math.abs(patlama[1] - 0.5) < 0.001 && Math.abs(patlama[2] - 0.5) < 0.001);
		kontrol("ZI R: 4 sn'de 450 buyu zehri (ikisine)", z1 + z2, Math.abs(z1 - 450) < 1 && Math.abs(z2 - 450) < 1);
		// Kalan mantar: vanilya yaratık (gerçek dünyadaki Vadi) basınca patlamaz; rakip minyon basınca patlar
		// (LoL wiki Zehirli İzci: "will explode upon enemy contact"; eskiden minyonlar tetiklemiyordu)
		Vec3 m2 = s.computeOnServer(sv -> {
			List<GizliTuzak> l = ZehirliIzci.mantarlar(oyuncu(sv));
			return l.isEmpty() ? null : l.getFirst().position();
		});
		if (m2 == null) {
			kontrol("ZI R: ikinci mantar duruyor", 0, false);
		} else {
			int zombi = s.computeOnServer(sv -> {
				var z = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(sv.overworld(), net.minecraft.world.entity.EntitySpawnReason.EVENT);
				z.snapTo(m2.x, m2.y, m2.z, 0, 0);
				z.setNoAi(true);
				sv.overworld().addFreshEntity(z);
				return z.getId();
			});
			c.waitTicks(3);
			int zombiSonra = s.computeOnServer(sv -> ZehirliIzci.mantarlar(oyuncu(sv)).size());
			s.runOnServer(sv -> {
				var z = sv.overworld().getEntity(zombi);
				if (z != null) z.discard();
				var level = sv.overworld();
				com.kuzencraft.sampiyonlar.mac.Minyon mn = com.kuzencraft.sampiyonlar.Sampiyonlar.MINYON.create(level,
						net.minecraft.world.entity.EntitySpawnReason.EVENT);
				mn.snapTo(m2.x, m2.y, m2.z, 180, 0);
				mn.kur(com.kuzencraft.sampiyonlar.mac.Minyon.Tur.YAKIN, Takimlar.KIRMIZI, new ArrayList<>(List.of(m2, m2.add(0, 0, 0.01))), 0, 0);
				mn.setNoAi(true);
				level.addFreshEntity(mn);
				sv.getScoreboard().addPlayerToTeam(mn.getScoreboardName(), Takimlar.takim(sv.getScoreboard(), Takimlar.KIRMIZI));
			});
			c.waitTicks(3);
			int minyonSonra = s.computeOnServer(sv -> ZehirliIzci.mantarlar(oyuncu(sv)).size());
			f5Ekran("zi-r-minyon");
			s.runOnServer(sv -> {
				for (var e : sv.overworld().getAllEntities()) if (e instanceof com.kuzencraft.sampiyonlar.mac.Minyon mn) mn.discard();
			});
			kontrol("ZI R: vanilya yaratik mantari tetiklemez", zombiSonra, zombiSonra == 1);
			kontrol("ZI R: rakip minyon mantari tetikler", minyonSonra, minyonSonra == 0);
		}
		s.runOnServer(sv -> GizliTuzak.hepsiniTemizle());
		temizle();
	}

	// --- Ölmez Savaşçı ---------------------------------------------------------------------------------------------------

	private void olmezSavasci() {
		// Pasif: vuruş 5 Öfke; 100 Öfke = %50 kritik
		hazirla("olmez_savasci");
		int k = kukla(0, 1.8);
		saldir(k);
		c.waitTicks(3);
		double o1 = s.computeOnServer(sv -> OlmezSavasci.ofke(durum(sv)));
		s.runOnServer(sv -> OlmezSavasci.ofkeAyarla(durum(sv), 100));
		c.waitTicks(2);
		double kritik = s.computeOnServer(sv -> st(sv).kritik());
		kontrol("OS pasif: vurus 5 Ofke", o1, Math.abs(o1 - 5) < 0.01);
		kontrol("OS pasif: 100 Ofke = %50 kritik", kritik, Math.abs(kritik - 0.5) < 0.001);
		// Q pasifi: %90 eksik canda 80 SG, %50 eksikte 0,89 × 50 = 44,5
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.1F));
		c.waitTicks(2);
		double ad90 = s.computeOnServer(sv -> st(sv).bonus("ad"));
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.5F));
		c.waitTicks(2);
		double ad50 = s.computeOnServer(sv -> st(sv).bonus("ad"));
		kontrol("OS Q pasif: %90 eksik canda +80 SG", ad90, Math.abs(ad90 - 80) < 0.5);
		kontrol("OS Q pasif: %50 eksik canda +44,5 SG", ad50, Math.abs(ad50 - 44.5) < 0.5);
		// Q: 100 Öfke → 70 + 100 × 2,3 = 300 iyileşme, Öfke 0
		s.runOnServer(sv -> {
			OlmezSavasci.ofkeAyarla(durum(sv), 100);
			oyuncu(sv).setHealth(1000);
		});
		yetenek(0);
		double[] q = s.computeOnServer(sv -> new double[] {oyuncu(sv).getHealth() - 1000, OlmezSavasci.sonIyilesme(), OlmezSavasci.ofke(durum(sv))});
		kontrol("OS Q: 300 iyilesme", q[0], Math.abs(q[0] - 300) < 2 && Math.abs(q[1] - 300) < 0.01);
		kontrol("OS Q: Ofke harcandi", q[2], q[2] == 0);
		temizle();

		// W: 850 birimde sırtı dönük kukla %50 yavaşlar, yüzü dönük yavaşlamaz; ikisi de lanetli
		hazirla("olmez_savasci");
		int sirt = kuklaYonlu(0, 5, 0), yuz = kuklaYonlu(3, 3, 180);
		yetenek(1);
		c.waitTicks(3);
		double[] w = s.computeOnServer(sv -> new double[] {KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, sirt)),
				KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, yuz)),
				OlmezSavasci.lanetliMi(durum(sv), kuklaVarlik(sv, sirt)) && OlmezSavasci.lanetliMi(durum(sv), kuklaVarlik(sv, yuz)) ? 1 : 0});
		kontrol("OS W: ikisi de lanetli", w[2], w[2] == 1);
		kontrol("OS W: sirti donuk %50 yavas, yuzu donuk yavas degil", w[0] * 10 + w[1], Math.abs(w[0] - 0.5) < 0.001 && w[1] == 0);
		f5Ekran("os-w-kukreme");
		temizle();

		// E: 660 birim (11,8 blok) atılır; yoldaki iki kukla 240 fiziksel; 2 × 5 Öfke
		hazirla("olmez_savasci");
		s.runOnServer(sv -> OlmezSavasci.ofkeAyarla(durum(sv), 0));
		int e1 = kukla(0, 4), e2 = kukla(0.5, 8);
		s.runCommand("tp @p 0.5 -60 0.5 0 -15"); // nişan kuklaların üstünden: menzil sınırına atılır
		c.waitTicks(2);
		yetenek(2);
		c.waitTicks(20);
		float h1 = kayip(e1), h2 = kayip(e2);
		double[] e = s.computeOnServer(sv -> new double[] {oyuncu(sv).getZ(), OlmezSavasci.ofke(durum(sv))});
		kontrol("OS E: yoldaki iki kukla 240", h1 + h2, Math.abs(h1 - 240) < 1 && Math.abs(h2 - 240) < 1);
		kontrol("OS E: ~11,8 blok atildi (+ ortak atilma kaymasi)", e[0], e[0] > 11 && e[0] < 14.5);
		kontrol("OS E: 2 sampiyon x 5 Ofke", e[1], Math.abs(e[1] - 10) < 0.01);
		// Kritik vuruş Dönen Kesik beklemesini şampiyona karşı 1,5 sn kısaltır
		int yakin = kukla(0, 1.8);
		s.runOnServer(sv -> {
			OlmezSavasci.ofkeAyarla(durum(sv), 100);
			EsyaPasifleri.kritikZar = () -> 0.0;
		});
		c.waitTicks(2);
		int once = s.computeOnServer(sv -> durum(sv).sayaclar[2]);
		saldir(yakin);
		int sonra = s.computeOnServer(sv -> durum(sv).sayaclar[2]);
		s.runOnServer(sv -> EsyaPasifleri.kritikZar = () -> 1.0);
		kontrol("OS E: kritik vurus beklemeyi 1,5 sn (30 tick) kisaltti", once - sonra, once - sonra == 30);
		temizle();

		// R: 100 Öfke; ölümcül hasarda can 70'te kalır; 5 sn sonra eşik yok
		hazirla("olmez_savasci");
		int r = kukla(0, 3);
		s.runOnServer(sv -> OlmezSavasci.ofkeAyarla(durum(sv), 0));
		yetenek(3);
		c.waitTicks(2);
		double[] rr = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			double ofke = OlmezSavasci.ofke(durum(sv));
			Hasar.birimden((Mob) kuklaVarlik(sv, r), p, 100000, Hasar.Tur.GERCEK);
			return new double[] {ofke, p.isAlive() ? 1 : 0, p.getHealth(), OlumEsigi.aktif(p) ? 1 : 0};
		});
		kontrol("OS R: 100 Ofke", rr[0], Math.abs(rr[0] - 100) < 0.01);
		kontrol("OS R: olumcul hasarda hayatta, can 70", rr[2], rr[1] == 1 && Math.abs(rr[2] - 70) < 0.5 && rr[3] == 1);
		f5Ekran("os-r-ofke");
		c.waitTicks(100);
		boolean bitti = s.computeOnServer(sv -> !OlumEsigi.aktif(oyuncu(sv)));
		kontrol("OS R: 5 sn sonra esik kalkti", bitti ? 1 : 0, bitti);
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
		temizle();
	}

	// --- Buz Trolü -------------------------------------------------------------------------------------------------------

	private void buzTrolu() {
		// Q: sonraki vuruş 144,5 + 90 + %55 × 144,5 = 313,975; +40 SG, hedef %75 yavaş; +25 birim menzil
		hazirla("buz_trolu");
		int k = kukla(0, 1.8);
		yetenek(0);
		double[] q = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			boolean aktif = BuzTrolu.isirikAktif(p, durum(sv));
			double menzil = durum(sv).sampiyon.surekliEkSaldiriMenzili(p, durum(sv));
			st(sv).sonrakiSaldiri = 0;
			OtomatikSaldiri.dene(p, kuklaVarlik(sv, k));
			return new double[] {aktif ? 1 : 0, menzil, KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, k)), st(sv).bonus("ad"),
					BuzTrolu.isirikAktif(p, durum(sv)) ? 1 : 0};
		});
		float q1 = kayip(k);
		kontrol("BT Q: isirik hazir, +25 birim menzil", q[1], q[0] == 1 && Math.abs(q[1] - 25 / 56.0) < 0.001);
		kontrol("BT Q: vurus 313,975", q1, Math.abs(q1 - 313.975) < 1);
		kontrol("BT Q: hedef %75 yavas, +40 SG, isirik harcandi", q[2] * 100 + q[3], Math.abs(q[2] - 0.75) < 0.001
				&& Math.abs(q[3] - 40) < 0.001 && q[4] == 0);
		temizle();

		// W: önüne buz alanı: içindeyken %110 SH, %52 hareket, %25 iyileşme; alandan çıkınca biter
		hazirla("buz_trolu");
		s.runCommand("tp @p 0.5 -60 0.5 0 25");
		c.waitTicks(2);
		yetenek(1);
		c.waitTicks(3);
		double[] w = s.computeOnServer(sv -> new double[] {st(sv).bonus("saldiriHizi"), st(sv).bonus("hareket"), st(sv).bonus("iyilesmeGucu")});
		f5Ekran("bt-w-diyar");
		s.runCommand("tp @p 0.5 -60 40.5 0 0");
		c.waitTicks(8);
		double wDisari = s.computeOnServer(sv -> st(sv).bonus("saldiriHizi") + st(sv).bonus("hareket") + st(sv).bonus("iyilesmeGucu"));
		kontrol("BT W: alanda %110 SH, %52 hareket, %25 iyilesme", w[0] + w[1] + w[2], Math.abs(w[0] - 1.1) < 0.001
				&& Math.abs(w[1] - 0.52) < 0.001 && Math.abs(w[2] - 0.25) < 0.001);
		kontrol("BT W: alandan cikinca bitti", wDisari, wDisari == 0);
		temizle();

		// E: nişangahtaki kuklanın ayağına çeyrek saniye sonra buz sütunu; kukla dışarı itilir, %50 yavaş
		hazirla("buz_trolu");
		int e = kukla(0, 6);
		yetenek(2);
		c.waitTicks(2);
		int erken = s.computeOnServer(sv -> GeciciDuvar.aktifSayisi());
		c.waitTicks(12);
		double[] eSon = s.computeOnServer(sv -> {
			LivingEntity x = kuklaVarlik(sv, e);
			Vec3 m = BuzTrolu.sutunYeri(durum(sv));
			double uz = m == null ? -1 : Math.hypot(x.getX() - m.x, x.getZ() - m.z);
			boolean buz = m != null && sv.overworld().getBlockState(BlockPos.containing(m.x, m.y + 0.5, m.z)).is(Blocks.PACKED_ICE);
			return new double[] {GeciciDuvar.aktifSayisi(), buz ? 1 : 0, uz, KitleKontrol.yavaslamaOrani(x), m == null ? -1 : m.z};
		});
		kontrol("BT E: gecikmede sutun yok", erken, erken == 0);
		kontrol("BT E: kuklanin yerinde buz sutunu", eSon[4], eSon[0] == 1 && eSon[1] == 1 && eSon[4] > 5.5 && eSon[4] < 7.5);
		kontrol("BT E: kukla disari itildi (>= 3,5 blok)", eSon[2], eSon[2] >= 3.5);
		kontrol("BT E: kukla %50 yavas", eSon[3], Math.abs(eSon[3] - 0.5) < 0.001);
		f5Ekran("bt-e-sutun");
		temizle();

		// R: anında %15 × 1000 = 150, 4 sn'de toplam %30 = 300 büyü; o kadar iyileşme
		hazirla("buz_trolu");
		int r = kukla(0, 5);
		s.runOnServer(sv -> oyuncu(sv).setHealth(1000));
		yetenek(3);
		c.waitTicks(1);
		float r1 = kayip(r);
		double can1 = s.computeOnServer(sv -> (double) oyuncu(sv).getHealth());
		f5Ekran("bt-r-boyunduruk");
		c.waitTicks(84);
		float r2 = kayip(r);
		double[] rs = s.computeOnServer(sv -> new double[] {oyuncu(sv).getHealth(), BuzTrolu.emiyor(durum(sv)) ? 1 : 0});
		kontrol("BT R: aninda 150 buyu", r1, Math.abs(r1 - 150) < 1);
		kontrol("BT R: aninda 150 iyilesme", can1 - 1000, can1 - 1000 > 149 && can1 - 1000 < 152);
		kontrol("BT R: 4 sn'de toplam 300", r2, Math.abs(r2 - 300) < 1);
		kontrol("BT R: toplam ~300 iyilesme (+ yenilenme), emme bitti", rs[0] - 1000, rs[0] - 1000 > 299 && rs[0] - 1000 < 330 && rs[1] == 0);
		temizle();

		// Pasif: yakında ölen kukla (1000 can) %5,94 = 59,4 iyileştirir
		hazirla("buz_trolu");
		int p = kukla(0, 3);
		double fark = s.computeOnServer(sv -> {
			ServerPlayer o = oyuncu(sv);
			o.setHealth(1000);
			Hasar.yetenek(o, kuklaVarlik(sv, p), 100000, Hasar.Tur.GERCEK);
			return o.getHealth() - 1000.0;
		});
		kontrol("BT pasif: olen kukla 59,4 iyilestirdi", fark, Math.abs(fark - 59.4) < 0.5);
		temizle();
	}

	

	/** Oyuncuya göre (dx, dz) noktasına düşman kukla (oyuncuya bakar). @return varlık kimliği */
	protected int kukla(double dx, double dz) {
		return kuklaYonlu(dx, dz, 180);
	}

	private int kuklaYonlu(double dx, double dz, float yaw) {
		return s.computeOnServer(sv -> Kukla.koy(sv.overworld(), oyuncu(sv).position().add(dx, 0, dz), yaw, Takimlar.KIRMIZI, false).getId());
	}

	protected void temizle() {
		s.runOnServer(Kukla::temizle);
		s.runOnServer(GeciciDuvar::hepsiniTemizle);
		c.waitTicks(2);
	}
}
