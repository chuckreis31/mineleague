package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GeciciDuvar;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.YonluKalkan;
import com.kuzencraft.sampiyonlar.champion.champions.KocaYurek;
import com.kuzencraft.sampiyonlar.champion.champions.KurmaliBebek;
import com.kuzencraft.sampiyonlar.champion.champions.SancakPrensi;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * 9. parti: Sancak Prensi (Sancak Prensi), Kurmalı Bebek (Kurmalı Bebek), Koca Yürek (Koca Yürek). Hedefler antrenman kuklası (1000 can,
 * 0 zırh / büyü direnci, şampiyon sayılır). Oyuncu mavi takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu
 * (dereceler en üstte, eşya yok: YG 0, bonus SG 0, kritik 0). 1 blok = 56 LoL birimi.
 * SG (18): Sancak Prensi 64 + 3×17 = 115; Kurmalı Bebek 44 + 2,6×17 = 88,2; Koca Yürek 55 + 3,2×17 = 109,4.
 * Can (18): Sancak Prensi 640 + 104×17 = 2408; Koca Yürek 610 + 112×17 = 2514. Koca Yürek zırhı 35 + 5×17 = 120.
 */
public class Parti9Test extends TestTabani {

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

			sancakPrensi();
			kurmaliBebek();
			kocaYurek();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti9-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("9. parti testleri başarısız: " + hatalar);
	}

	// --- Sancak Prensi -----------------------------------------------------------------------------------------------

	private void sancakPrensi() {
		hazirla("sancak_prensi");
		double ad = s.computeOnServer(sv -> st(sv).ad());
		kontrol("SP: 18. seviye SG 115", ad, Math.abs(ad - 115) < 0.01);
		// Pasif: ilk vuruş 115 + mevcut canın %8'i (1000 → 80); hedef başına 3 sn: hemen ikinci vuruş yalnız 115
		int k = kukla(0, 2);
		saldir(k);
		c.waitTicks(3);
		float p1 = kayip(k);
		saldir(k);
		c.waitTicks(3);
		float p2 = kayip(k) - p1;
		kontrol("SP pasif: ilk vurus 115 + %8 mevcut can (80)", p1, Math.abs(p1 - 195) < 1);
		kontrol("SP pasif: hedef beklemesinde yalniz 115", p2, Math.abs(p2 - 115) < 1);
		temizle();

		// Q: 0,4 sn hazırlık, sonra çizgi: 250 fiziksel; çizgi dışındaki kukla 0
		hazirla("sancak_prensi");
		int q = kukla(0, 9), disari = kukla(4, 6);
		yetenek(0);
		c.waitTicks(5);
		float qErken = kayip(q);
		c.waitTicks(6);
		float q1 = kayip(q), qd = kayip(disari);
		kontrol("SP Q: hazirlikta hasar yok (0,4 sn)", qErken, qErken < 0.5);
		kontrol("SP Q: cizgideki kukla 250", q1, Math.abs(q1 - 250) < 1);
		kontrol("SP Q: cizgi disindaki kukla 0", qd, qd < 0.5);
		temizle();

		// E: sancak nişangahtaki kuklaya (8 blok): 240 büyü; pasif %30 + aura %30 = 0,6 bonus SH
		hazirla("sancak_prensi");
		c.waitTicks(6);
		double shPasif = s.computeOnServer(sv -> st(sv).bonus("saldiriHizi"));
		int bayrakKukla = kukla(0, 8);
		s.runCommand("tp @p 0.5 -60 0.5 0 11");
		c.waitTicks(2);
		yetenek(2);
		c.waitTicks(12);
		float e1 = kayip(bayrakKukla);
		double[] e = s.computeOnServer(sv -> {
			Vec3 b = SancakPrensi.bayrak(durum(sv));
			return new double[] {b == null ? -1 : b.z, st(sv).bonus("saldiriHizi")};
		});
		kontrol("SP E pasif: %30 bonus SH", shPasif, Math.abs(shPasif - 0.3) < 0.001);
		kontrol("SP E: sancagin dustugu yerdeki kukla 240", e1, Math.abs(e1 - 240) < 1);
		kontrol("SP E: sancak ~8 blokta dikili", e[0], e[0] > 7 && e[0] < 10);
		kontrol("SP E: pasif + aura = 0,6 bonus SH", e[1], Math.abs(e[1] - 0.6) < 0.001);
		// Q → sancak: yoldaki kukla havaya kalkar, prens sancağa atılır
		s.runOnServer(Kukla::temizle);
		int yol = kukla(0, 4);
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		c.waitTicks(2);
		yetenek(0);
		boolean havada = false;
		for (int i = 0; i < 20 && !havada; i++) {
			c.waitTicks(1);
			havada = s.computeOnServer(sv -> KitleKontrol.havadaMi(kuklaVarlik(sv, yol)));
		}
		c.waitTicks(6);
		double z = s.computeOnServer(sv -> oyuncu(sv).getZ());
		kontrol("SP Q+E: yoldaki kukla havaya kalkti", havada ? 1 : 0, havada);
		kontrol("SP Q+E: sancaga atildi (z > 6)", z, z > 6);
		temizle();

		// W: iki şampiyon kuklası yavaşlar %35; kalkan 140 + 2 × %1,3 × 2408 = 202,6
		hazirla("sancak_prensi");
		int w1 = kukla(2, 0), w2 = kukla(0, -3), uzak = kukla(0, 14);
		yetenek(1);
		c.waitTicks(2);
		double[] w = s.computeOnServer(sv -> new double[] {Destek.kalkanKalan(oyuncu(sv), "sp_w"),
				KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, w1)), KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, w2)),
				KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, uzak))});
		kontrol("SP W: kalkan 202,6 (2 sampiyon)", w[0], Math.abs(w[0] - 202.6) < 0.5);
		kontrol("SP W: yakin kuklalar %35 yavas, uzaktaki degil", w[1] + w[2], Math.abs(w[1] - 0.35) < 0.001
				&& Math.abs(w[2] - 0.35) < 0.001 && w[3] == 0);
		temizle();

		// R: 8 bloktaki kuklaya sıçrar: 450 fiziksel; çevresine kaya halkası; tekrar basınca yıkılır
		hazirla("sancak_prensi");
		int r = kukla(0, 8);
		yetenek(3);
		c.waitTicks(14);
		float r1 = kayip(r);
		int[] halka = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			BlockPos dogu = BlockPos.containing(p.getX() + 6.25, p.getY() + 0.5, p.getZ());
			return new int[] {SancakPrensi.duvarBlokSayisi(durum(sv)), sv.overworld().getBlockState(dogu).is(Blocks.CALCITE) ? 1 : 0,
					(int) Math.round(p.getZ())};
		});
		kontrol("SP R: kuklaya sicradi, 450 fiziksel", r1, Math.abs(r1 - 450) < 1 && halka[2] > 5);
		kontrol("SP R: kaya halkasi dikildi (blok sayisi)", halka[0], halka[0] > 60);
		kontrol("SP R: halkanin dogusunda kalsit", halka[1], halka[1] == 1);
		f5Ekran("sp-r-halka");
		// Halkanın içinden dışarı yürünemez: kukla dışarı itilmeye çalışılsa da halka içinde kalır
		yetenek(3); // 0,75 sn geçmeden: yıkılmaz
		c.waitTicks(1);
		int erken = s.computeOnServer(sv -> SancakPrensi.duvarBlokSayisi(durum(sv)));
		c.waitTicks(15);
		yetenek(3);
		c.waitTicks(2);
		int[] yik = s.computeOnServer(sv -> new int[] {SancakPrensi.duvarBlokSayisi(durum(sv)), GeciciDuvar.aktifSayisi(),
				durum(sv).sayaclar[3]});
		kontrol("SP R: 0,75 sn dolmadan tekrar basis yikmadi", erken, erken > 60);
		kontrol("SP R: tekrar basis halkayi yikti, bekleme suruyor", yik[0] * 10 + yik[1], yik[0] == 0 && yik[1] == 0 && yik[2] > 1000);
		// Süre dolunca kendiliğinden kalkar (3,5 sn)
		sifirla();
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		c.waitTicks(3);
		yetenek(3);
		c.waitTicks(14);
		int once = s.computeOnServer(sv -> GeciciDuvar.aktifSayisi());
		c.waitTicks(72);
		int sonra = s.computeOnServer(sv -> GeciciDuvar.aktifSayisi());
		kontrol("SP R: halka 3,5 sn sonra kalkti", once * 10 + sonra, once == 1 && sonra == 0);
		temizle();
	}

	// --- Kurmalı Bebek ---------------------------------------------------------------------------------------------------

	private void kurmaliBebek() {
		hazirla("kurmali_bebek");
		// Pasif: 88,2 + 54,71; aynı hedefe ikinci vuruş + 8,21
		int k = kukla(0, 6);
		saldir(k);
		c.waitTicks(10);
		float p1 = kayip(k);
		saldir(k);
		c.waitTicks(10);
		float p2 = kayip(k) - p1;
		kontrol("KUR pasif: ilk vurus 88,2 + 54,71", p1, Math.abs(p1 - 142.91) < 1);
		kontrol("KUR pasif: ikinci vurus +8,21 (1 yigin)", p2, Math.abs(p2 - 151.12) < 1);
		temizle();

		// Q: Top nişangahtaki kuklaya uçar; yoldaki kukla 180, hedefteki 126 (%70); Top orada kalır
		hazirla("kurmali_bebek");
		// Yoldaki kukla nişan ışınının yanında (ışın ona değerse nişan noktası o olur), Top'un yolunda (yarıçap 1,4 + yarım gövde)
		int hedef = kukla(0, 8), yol = kukla(0.9, 3.5);
		s.runCommand("tp @p 0.5 -60 0.5 0 11");
		c.waitTicks(2);
		yetenek(0);
		c.waitTicks(3);
		boolean ucuyor = s.computeOnServer(sv -> KurmaliBebek.topUcuyor(durum(sv)));
		c.waitTicks(12);
		float qh = kayip(hedef), qy = kayip(yol);
		double[] top = s.computeOnServer(sv -> {
			Vec3 t = KurmaliBebek.top(oyuncu(sv), durum(sv));
			return new double[] {KurmaliBebek.topYerde(durum(sv)) ? 1 : 0, t.z};
		});
		kontrol("KUR Q: top ucuyor", ucuyor ? 1 : 0, ucuyor);
		kontrol("KUR Q: yoldaki kukla 180", qy, Math.abs(qy - 180) < 1);
		kontrol("KUR Q: hedefteki kukla 126 (%70)", qh, Math.abs(qh - 126) < 1);
		kontrol("KUR Q: top hedefte yerde kaldi", top[1], top[0] == 1 && top[1] > 7.5 && top[1] < 10);
		// W topun yerinde: hedef 230 + yavaş; 5 blok uzaktaki kukla (225 birim = 4 blok) dışarıda
		yetenek(1);
		c.waitTicks(6);
		float wh = kayip(hedef) - qh, wy = kayip(yol) - qy;
		double wYavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, hedef)));
		double hiz = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		kontrol("KUR W: toptaki kukla 230", wh, Math.abs(wh - 230) < 1);
		kontrol("KUR W: alan disindaki kukla 0", wy, wy < 0.5);
		kontrol("KUR W: alandaki dusman yavas (~%40)", wYavas, wYavas > 0.3 && wYavas <= 0.4);
		kontrol("KUR W: alan disindaki sahibine hiz yok", hiz, hiz == 0);
		f5Ekran("kur-w-alan");
		// R topun yerinde (0,5 sn sonra): ikisi de 475 (415 birim = 7,4 blok), sersem, yoldaki topa çekildi
		double yolZ = s.computeOnServer(sv -> kuklaVarlik(sv, yol).getZ());
		yetenek(3);
		c.waitTicks(5);
		float rErken = kayip(hedef) - qh - wh;
		c.waitTicks(8);
		float rh = kayip(hedef) - qh - wh, ry = kayip(yol) - qy;
		boolean[] rs = s.computeOnServer(sv -> new boolean[] {KitleKontrol.sersemMi(kuklaVarlik(sv, hedef)), KitleKontrol.sersemMi(kuklaVarlik(sv, yol))});
		c.waitTicks(10);
		double yolZ2 = s.computeOnServer(sv -> kuklaVarlik(sv, yol).getZ());
		kontrol("KUR R: hazirlikta hasar yok", rErken, rErken < 0.5);
		kontrol("KUR R: ikisi de 475, sersem", rh + ry, Math.abs(rh - 475) < 1 && Math.abs(ry - 475) < 1 && rs[0] && rs[1]);
		kontrol("KUR R: uzaktaki kukla topa cekildi (325 birim = 5,8 blok)", yolZ2 - yolZ, yolZ2 - yolZ > 3);
		temizle();

		// E: Top yerden dosta uçar; yoldaki düşman 180, dosta 195 kalkan; Top ona bağlanır. Sahibi uzaklaşınca Top döner.
		hazirla("kurmali_bebek");
		s.runCommand("tp @p 0.5 -60 0.5 0 11");
		c.waitTicks(2);
		yetenek(0); // topu 8 blok öne bırak
		c.waitTicks(15);
		int dost = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), oyuncu(sv).position().add(3, 0, 0), 90, Takimlar.MAVI, true).getId());
		int araDusman = kukla(1.5, 4);
		s.runCommand("tp @p 0.5 -60 0.5 -90 0");
		c.waitTicks(2);
		yetenek(2);
		c.waitTicks(15);
		Object[] eSon = s.computeOnServer(sv -> new Object[] {KurmaliBebek.topBagli(oyuncu(sv), durum(sv)) == kuklaVarlik(sv, dost),
				(double) Destek.kalkanKalan(kuklaVarlik(sv, dost), "kur_e")});
		float eDusman = kayip(araDusman);
		kontrol("KUR E: top dost kuklaya baglandi", (Boolean) eSon[0] ? 1 : 0, eSon[0] == Boolean.TRUE);
		kontrol("KUR E: dosta 195 kalkan", (Double) eSon[1], Math.abs((Double) eSon[1] - 195) < 0.5);
		kontrol("KUR E: yoldaki dusman 180", eDusman, Math.abs(eDusman - 180) < 1);
		s.runCommand("tp @p 0.5 -60 40.5 0 0");
		c.waitTicks(3);
		boolean dondu = s.computeOnServer(sv -> KurmaliBebek.topBagli(oyuncu(sv), durum(sv)) == oyuncu(sv));
		kontrol("KUR top: sahibi 25+ blok uzaklasinca topa sahibine dondu", dondu ? 1 : 0, dondu);
		// Top sahibindeyken Koruma: zırh/büyü direnci +30
		c.waitTicks(6);
		double zirh = s.computeOnServer(sv -> st(sv).bonus("zirh"));
		kontrol("KUR E pasif: topu tasiyan +30 zirh", zirh, Math.abs(zirh - 30) < 0.001);
		temizle();
	}

	// --- Koca Yürek ------------------------------------------------------------------------------------------------------

	private void kocaYurek() {
		// Q: 255 + %2,5 × 2514 = 317,85 büyü; %70 yavaşlatma; 1 yığın
		hazirla("koca_yurek");
		int q = kukla(0, 8);
		yetenek(0);
		c.waitTicks(8);
		float q1 = kayip(q);
		double[] qd = s.computeOnServer(sv -> new double[] {KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, q)),
				KocaYurek.yigin(oyuncu(sv), kuklaVarlik(sv, q))});
		kontrol("KY Q: 317,85 buyu", q1, Math.abs(q1 - 317.85) < 1);
		kontrol("KY Q: %70'ten azalan yavaslatma", qd[0], qd[0] > 0.45 && qd[0] <= 0.7);
		kontrol("KY Q: 1 Sarsici Darbeler yigini", qd[1], qd[1] == 1);
		temizle();

		// Pasif: 3 vuruş = 3 yığın; 4.'de 196 büyü + 1,75 sn sersem; bağışıkken vuruş + %40 × 196
		hazirla("koca_yurek");
		int k = kukla(0, 1.8);
		for (int i = 0; i < 3; i++) {
			saldir(k);
			c.waitTicks(3);
		}
		double y3 = s.computeOnServer(sv -> KocaYurek.yigin(oyuncu(sv), kuklaVarlik(sv, k)));
		float onceDort = kayip(k);
		saldir(k);
		c.waitTicks(3);
		float dort = kayip(k) - onceDort;
		boolean[] sd = s.computeOnServer(sv -> new boolean[] {KitleKontrol.sersemMi(kuklaVarlik(sv, k)), KocaYurek.bagisikMi(oyuncu(sv), kuklaVarlik(sv, k))});
		saldir(k);
		c.waitTicks(3);
		float bes = kayip(k) - onceDort - dort;
		kontrol("KY pasif: 3 vurus 3 yigin", y3, y3 == 3);
		kontrol("KY pasif: 4. vurus 109,4 + 196 buyu", dort, Math.abs(dort - 305.4) < 1);
		kontrol("KY pasif: sersem ve bagisik", sd[0] && sd[1] ? 1 : 0, sd[0] && sd[1]);
		kontrol("KY pasif: bagisikken vurus 109,4 + 78,4", bes, Math.abs(bes - 187.8) < 1);
		temizle();

		// W: dosta atılır (düşman tarafına iner); ikisine de 40 zırh/BD (kendine + %36 bonus = 0)
		hazirla("koca_yurek");
		int dost = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), oyuncu(sv).position().add(0, 0, 6), 180, Takimlar.MAVI, true).getId());
		kukla(0, 10);
		yetenek(1);
		c.waitTicks(12);
		double[] w = s.computeOnServer(sv -> new double[] {oyuncu(sv).getZ(), st(sv).bonus("zirh"), st(sv).bonus("buyuDirenci")});
		kontrol("KY W: dostla dusman arasina indi (6,5 < z < 10,5)", w[0], w[0] > 6.5 && w[0] < 10.3);
		kontrol("KY W: kendine +40 zirh ve +40 BD", w[1] + w[2], Math.abs(w[1] - 40) < 0.001 && Math.abs(w[2] - 40) < 0.001);
		s.runOnServer(sv -> kuklaVarlik(sv, dost).discard());
		temizle();

		// E: önden ilk hasar yok olur, sonraki %55 azalır; arkadan tam; önden gelen düşman mermisi durur
		hazirla("koca_yurek");
		int on = kukla(0, 4), arka = kukla(0, -4);
		int dostKukla = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), oyuncu(sv).position().add(1, 0, 5), 180, Takimlar.MAVI, true).getId());
		yetenek(2);
		c.waitTicks(2);
		double[] e = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			p.setHealth(p.getMaxHealth());
			float c0 = p.getHealth();
			Hasar.birimden((net.minecraft.world.entity.Mob) kuklaVarlik(sv, on), p, 100, Hasar.Tur.FIZIKSEL);
			float c1 = p.getHealth();
			Hasar.birimden((net.minecraft.world.entity.Mob) kuklaVarlik(sv, on), p, 100, Hasar.Tur.FIZIKSEL);
			float c2 = p.getHealth();
			Hasar.birimden((net.minecraft.world.entity.Mob) kuklaVarlik(sv, arka), p, 100, Hasar.Tur.FIZIKSEL);
			float c3 = p.getHealth();
			Vec3 o = p.position();
			boolean onMermi = Mermi.engellendi(sv.overworld(), o.add(0, 1, 5), o.add(0, 1, 0.5), kuklaVarlik(sv, on));
			boolean arkaMermi = Mermi.engellendi(sv.overworld(), o.add(0, 1, -5), o.add(0, 1, -0.4), kuklaVarlik(sv, arka));
			boolean dostMermi = Mermi.engellendi(sv.overworld(), o.add(0, 1, 5), o.add(0, 1, 0.5), kuklaVarlik(sv, dostKukla));
			return new double[] {c0 - c1, c1 - c2, c2 - c3, onMermi ? 1 : 0, arkaMermi ? 1 : 0, dostMermi ? 1 : 0,
					YonluKalkan.aktif(p) ? 1 : 0, st(sv).bonus("hareket")};
		});
		double tam = 100 * 100.0 / 220; // 120 zırh
		kontrol("KY E: onden ilk hasar yok oldu", e[0], e[0] < 0.01 && e[6] == 1);
		kontrol("KY E: onden ikinci hasar %55 azaldi", e[1], Math.abs(e[1] - tam * 0.45) < 0.2);
		kontrol("KY E: arkadan hasar tam", e[2], Math.abs(e[2] - tam) < 0.2);
		kontrol("KY E: onden dusman mermisi durdu, arkadan/dosttan gecti", e[3] * 100 + e[4] * 10 + e[5], e[3] == 1 && e[4] == 0 && e[5] == 0);
		kontrol("KY E: %10 hareket hizi", e[7], Math.abs(e[7] - 0.1) < 0.001);
		f5Ekran("ky-e-kalkan");
		s.runOnServer(sv -> kuklaVarlik(sv, dostKukla).discard());
		temizle();

		// R: 0,5 sn sonra yarık: iki kukla 350; ilk (6 blok) 0,6 + 1,4 × 6/21,43 ≈ 0,99 sn havada, ikinci 0,6 sn; buz alanı %60
		hazirla("koca_yurek");
		int r1 = kukla(0, 6), r2 = kukla(0.8, 12);
		yetenek(3);
		c.waitTicks(10);
		float rErken = kayip(r1);
		c.waitTicks(10);
		f5Ekran("ky-r-yarik");
		c.waitTicks(4);
		float h1 = kayip(r1), h2 = kayip(r2);
		int hava = s.computeOnServer(sv -> KocaYurek.sonIlkHavaSuresi());
		c.waitTicks(26);
		double[] alan = s.computeOnServer(sv -> new double[] {KocaYurek.buzAlaniVar(durum(sv)) ? 1 : 0,
				KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, r1))});
		kontrol("KY R: hazirlikta hasar yok", rErken, rErken < 0.5);
		kontrol("KY R: iki kukla 350", h1 + h2, Math.abs(h1 - 350) < 1 && Math.abs(h2 - 350) < 1);
		kontrol("KY R: ilk sampiyon ~0,99 sn havada", hava, hava >= 18 && hava <= 22);
		kontrol("KY R: buz alani %60 yavaslatiyor", alan[1], alan[0] == 1 && Math.abs(alan[1] - 0.6) < 0.001);
		temizle();
	}

	
	private void sifirla() {
		s.runOnServer(sv -> {
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			st(sv).mana = st(sv).maxMana();
		});
	}

	protected void temizle() {
		s.runOnServer(Kukla::temizle);
		s.runOnServer(GeciciDuvar::hepsiniTemizle);
		c.waitTicks(2);
	}
}
