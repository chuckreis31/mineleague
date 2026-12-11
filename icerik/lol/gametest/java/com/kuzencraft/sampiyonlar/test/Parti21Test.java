package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Donusum;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.ModelBayraklari;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Dokunulmazlik;
import com.kuzencraft.sampiyonlar.champion.GizliTuzak;
import com.kuzencraft.sampiyonlar.champion.champions.CekicMucit;
import com.kuzencraft.sampiyonlar.champion.champions.OrumcekKralice;
import com.kuzencraft.sampiyonlar.champion.champions.VahsiCadi;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Input;

/**
 * 21. parti (dönüşüm): Çekiç Mucit (Jayce), Vahşi Cadı (Nidalee), Örümcek Kraliçe (Elise); ortak {@link Donusum}'un kendi
 * ölçümü KutuphaneTest'te. Hedefler antrenman kuklası (1000 can, 0 zırh / büyü direnci, şampiyon sayılır). Oyuncu mavi
 * takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu (dereceler en üstte, YG 0, eşya yok, kritik yok).
 * 1 blok = 56 LoL birimi.
 * <ul>
 *   <li>Çekiç Mucit SG 59 + 4,25×17 = 131,25 (bonus SG 0); temel yetenekler 6. derecede, dönüşüm 4. derecede.</li>
 *   <li>Vahşi Cadı SG 58 + 3,5×17 = 117,5; pumanın yetenekleri dönüşümün 4. derecesinde.</li>
 *   <li>Örümcek Kraliçe SG 55 + 3×17 = 106; dönüşüm 4. derecede (5 yavru, vuruşa +44 büyü).</li>
 * </ul>
 * Ekran görüntüleri: her şampiyonun iki formu (F5) ve iki formun HUD'u (öbür formun beklemesi yuvaların üstünde).
 */
public class Parti21Test extends TestTabani {
	private static final double CM_SG = 131.25, VC_SG = 117.5, OK_SG = 106;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		this.ekranOnEki = "parti21-";
		botFormKarari();
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = () -> 1.0); // kritik yok

			cekicMucit();
			vahsiCadi();
			orumcekKralice();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> oyuncu(sv).setLastClientInput(Input.EMPTY));
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti21-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("21. parti testleri başarısız: " + hatalar);
	}

	/**
	 * Botların ortak form seçimi ({@code DonusumBotu.istenen}; saf fonksiyon, yakın form 0 = çekiç, 8,6 blok sıçrayış menzili).
	 * Kuralın maç içinde R'ye basması (karar kancası) burada değil: bot maçı haritalı test ister.
	 */
	private void botFormKarari() {
		int yakin = com.kuzencraft.sampiyonlar.champion.champions.DonusumBotu.istenen(1, 5, 0, 8.6, true, false);
		int uzak = com.kuzencraft.sampiyonlar.champion.champions.DonusumBotu.istenen(0, 15, 0, 8.6, true, true);
		int bitti = com.kuzencraft.sampiyonlar.champion.champions.DonusumBotu.istenen(0, 4, 0, 8.6, false, true);
		int kal = com.kuzencraft.sampiyonlar.champion.champions.DonusumBotu.istenen(1, 20, 0, 8.6, true, true);
		int once = com.kuzencraft.sampiyonlar.champion.champions.DonusumBotu.istenen(1, 7, 0, 8.6, true, true);
		kontrol("bot formu: uzak formda rakip yakın + yakın yetenek hazır → yakın form", yakin, yakin == 0);
		kontrol("bot formu: yakın formda rakip uzak + uzak form hazır → uzak form", uzak, uzak == 1);
		kontrol("bot formu: yakın formun yetenekleri bitti → uzak form", bitti, bitti == 1);
		kontrol("bot formu: rakip çok uzak → uzak formda kalır", kal, kal == 1);
		kontrol("bot formu: uzak açılış hazır, rakip yarı menzilin ötesinde → önce uzak form", once, once == 1);
	}

	// --- Ortak ---------------------------------------------------------------------------------------------------------------

	private int form(MinecraftServer sv) {
		Donusum d = Donusum.of(durum(sv));
		return d == null ? -1 : d.form();
	}

	/** R'yi (beklemesini sıfırlayıp) bas: form değişir. */
	private void donus() {
		s.runOnServer(sv -> durum(sv).sayaclar[3] = 0);
		yetenek(3);
		c.waitTicks(3);
	}

	/** Birinci şahısta HUD'lu ekran (alt panel: yetenekler + öbür formun küçük ikonları). */
	private void hudEkran(String ad) {
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			mc.gui.hud.getChat().clearMessages(false);
		});
		c.waitTicks(4);
		c.takeScreenshot(ekranOnEki + ad);
	}

	// --- Çekiç Mucit ---------------------------------------------------------------------------------------------------------

	private void cekicMucit() {
		hazirla("cekic_mucit");
		int f0 = s.computeOnServer(this::form);
		kontrol("CM: ilk form çekiç (0)", f0, f0 == 0);

		// Çekiç Q: hedefe sıçrar, inişte 310 fiziksel + %60 yavaşlatma
		int q = kukla(0, 5);
		yetenek(0);
		c.waitTicks(14);
		float qK = kayip(q);
		double yv = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, q)));
		double qM = s.computeOnServer(sv -> kuklaVarlik(sv, q).distanceTo(oyuncu(sv)));
		kontrol("CM çekiç Q: 310 fiziksel", qK, Math.abs(qK - 310) < 1.5);
		kontrol("CM çekiç Q: %60 yavaşlatma", yv, Math.abs(yv - 0.6) < 0.01);
		kontrol("CM çekiç Q: hedefin yanına sıçradı", qM, qM < 2.5);
		temizle();

		// Çekiç W: 4 sn × 110 büyü = 440; HUD aktif süre
		hazirla("cekic_mucit");
		int w = kukla(0, 2);
		yetenek(1);
		c.waitTicks(5);
		int aktif = s.computeOnServer(sv -> durum(sv).sampiyon.hudAktifSureler(durum(sv))[1]);
		f5Ekran("cm-cekic-hale");
		c.waitTicks(80);
		float wK = kayip(w);
		kontrol("CM çekiç W: 4 × 110 büyü", wK, Math.abs(wK - 440) < 2);
		kontrol("CM çekiç W: HUD aktif süre", aktif, aktif > 60);
		temizle();

		// Çekiç E: azami canın %22'si = 220 büyü + geri savurma
		hazirla("cekic_mucit");
		int e = kukla(0, 2.5);
		yetenek(2);
		c.waitTicks(25);
		float eK = kayip(e);
		double eM = s.computeOnServer(sv -> kuklaVarlik(sv, e).distanceTo(oyuncu(sv)));
		kontrol("CM çekiç E: 220 büyü (%22 azami can)", eK, Math.abs(eK - 220) < 1.5);
		kontrol("CM çekiç E: geri savurdu (≥ 9 blok)", eM, eM > 9);
		temizle();

		// Çekiçte zırh (dönüşüm 4. derece: 26); R → topa, menzil uzak, bayrak açık
		hazirla("cekic_mucit");
		c.waitTicks(2);
		double z0 = s.computeOnServer(sv -> st(sv).bonusZirh());
		donus();
		Object[] t = s.computeOnServer(sv -> new Object[] {form(sv), st(sv).bonusZirh(), st(sv).yakin(),
				ModelBayraklari.acik(oyuncu(sv), CekicMucit.BAYRAK_TOP)});
		kontrol("CM: çekiçte +26 zırh", z0, Math.abs(z0 - 26) < 0.01);
		kontrol("CM R: topa geçti, zırh gitti, uzak, bayrak açık", t[0] + " " + t[1] + " " + t[2] + " " + t[3],
				(Integer) t[0] == 1 && (Double) t[1] == 0 && !(Boolean) t[2] && (Boolean) t[3]);
		f5Ekran("cm-top-formu");

		// Top Q: 285 fiziksel (kemersiz)
		int g = kukla(0, 10);
		yetenek(0);
		c.waitTicks(20);
		float gK = kayip(g);
		kontrol("CM top Q: 285 fiziksel", gK, Math.abs(gK - 285) < 1.5);
		temizle();

		// Top E + Q: kemerden geçen gülle %40 fazla = 399
		hazirla("cekic_mucit");
		donus();
		int g2 = kukla(0, 16);
		yetenek(2);
		c.waitTicks(2);
		s.runOnServer(sv -> durum(sv).sayaclar[0] = 0);
		yetenek(0);
		c.waitTicks(4);
		f5Ekran("cm-kemer-gulle");
		c.waitTicks(16);
		float g2K = kayip(g2);
		kontrol("CM top E+Q: kemerden geçen gülle 399", g2K, Math.abs(g2K - 399) < 2);
		// HUD: topta, çekicin beklemeleri yuvaların üstünde
		s.runOnServer(sv -> Donusum.of(durum(sv)).digerBeklemeAyarla(0, 90));
		hudEkran("cm-hud-top");
		temizle();

		// Top W: 3 vuruş %110 SG; ilk vuruş zırh kırma (topa geçişin ilk vuruşu) tüketilir
		hazirla("cekic_mucit");
		donus();
		int a = kukla(0, 4);
		yetenek(1);
		c.waitTicks(2);
		double sh = s.computeOnServer(sv -> st(sv).saldiriHizi());
		for (int i = 0; i < 3; i++) {
			saldir(a);
			c.waitTicks(8);
		}
		float aK = kayip(a);
		kontrol("CM top W: 3 × 131,25 × 1,1 = 433", aK, Math.abs(aK - 3 * CM_SG * 1.1) < 3);
		kontrol("CM top W: saldırı hızı arttı", sh, sh > 1.5);
		temizle();

		// R → çekice: ilk vuruş +130 büyü
		hazirla("cekic_mucit");
		donus();
		donus();
		int h = kukla(0, 2);
		saldir(h);
		c.waitTicks(6);
		float hK = kayip(h);
		hudEkran("cm-hud-cekic");
		kontrol("CM R: çekice dönüşün ilk vuruşu 131,25 + 130", hK, Math.abs(hK - (CM_SG + 130)) < 1.5);
		temizle();
	}

	// --- Vahşi Cadı ----------------------------------------------------------------------------------------------------------

	private void vahsiCadi() {
		hazirla("vahsi_cadi");
		Object[] f = s.computeOnServer(sv -> new Object[] {form(sv), st(sv).menzil()});
		kontrol("VC: insanla başlar, menzil 525", f[0] + " " + f[1], (Integer) f[0] == 0 && (Double) f[1] == 525);

		// Q yakından: 150 büyü (uzaklık artışı yok); işaretler, R beklemesi sıfırlanır
		int q = kukla(0, 6);
		s.runOnServer(sv -> durum(sv).sayaclar[3] = 50);
		yetenek(0);
		c.waitTicks(15);
		float qK = kayip(q);
		Object[] av = s.computeOnServer(sv -> new Object[] {VahsiCadi.avlananMi(oyuncu(sv), durum(sv), kuklaVarlik(sv, q)), durum(sv).sayaclar[3]});
		kontrol("VC Q: yakından 150 büyü", qK, Math.abs(qK - 150) < 1.5);
		kontrol("VC Q: hedef Avlanan, Puma Biçimi beklemesi sıfırlandı", av[0] + " " + av[1], (Boolean) av[0] && (Integer) av[1] == 0);
		temizle();
		// Q uzaktan (≥ 1300 birim): 150 × 3,25 = 487,5
		hazirla("vahsi_cadi");
		int q2 = kukla(0, 25);
		yetenek(0);
		c.waitTicks(30);
		float q2K = kayip(q2);
		kontrol("VC Q: uzaktan 487,5 büyü", q2K, Math.abs(q2K - 487.5) < 3);
		temizle();

		// W: kapan kurulur; basan kukla 4 sn'de 200 büyü alır ve Avlanan olur
		hazirla("vahsi_cadi");
		s.runCommand("tp @p 0.5 -60 0.5 0 35");
		c.waitTicks(2);
		yetenek(1);
		c.waitTicks(40);
		net.minecraft.world.phys.Vec3 kapan = s.computeOnServer(sv -> {
			var l = GizliTuzak.sahibinkiler(oyuncu(sv).getUUID(), VahsiCadi.KAPAN_TURU);
			return l.isEmpty() ? null : l.get(0).position();
		});
		kontrol("VC W: kapan kuruldu", kapan, kapan != null);
		if (kapan != null) {
			int w = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), kapan, 180, Takimlar.KIRMIZI, false).getId());
			c.waitTicks(10);
			boolean wAv = s.computeOnServer(sv -> VahsiCadi.avlananMi(oyuncu(sv), durum(sv), kuklaVarlik(sv, w)));
			c.waitTicks(85);
			float wK = kayip(w);
			kontrol("VC W: kapan 4 × 50 = 200 büyü", wK, Math.abs(wK - 200) < 1.5);
			kontrol("VC W: kapana basan Avlanan", wAv ? 1 : 0, wAv);
		}
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		temizle();

		// E: kendini iyileştirir (eksik cana göre artar) + %60 saldırı hızı
		hazirla("vahsi_cadi");
		double sh0 = s.computeOnServer(sv -> st(sv).saldiriHizi());
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.5F));
		float can0 = s.computeOnServer(sv -> oyuncu(sv).getHealth());
		yetenek(2);
		c.waitTicks(3);
		float can1 = s.computeOnServer(sv -> oyuncu(sv).getHealth());
		double sh1 = s.computeOnServer(sv -> st(sv).saldiriHizi());
		kontrol("VC E: iyileşti", can1 - can0, can1 > can0);
		kontrol("VC E: saldırı hızı arttı", sh0 + " > " + sh1, sh1 > sh0 + 0.2);

		// R → puma
		hazirla("vahsi_cadi");
		donus();
		Object[] p = s.computeOnServer(sv -> new Object[] {form(sv), st(sv).menzil(), ModelBayraklari.acik(oyuncu(sv), VahsiCadi.BAYRAK_PUMA)});
		kontrol("VC R: pumaya geçti, menzil 125, bayrak açık", p[0] + " " + p[1] + " " + p[2],
				(Integer) p[0] == 1 && (Double) p[1] == 125 && (Boolean) p[2]);
		f5Ekran("vc-puma");

		// Puma Q: sonraki vuruş +168,1 (eksik cana göre artar); vuruşun kendisi 117,5
		int pq = kukla(0, 2);
		yetenek(0);
		c.waitTicks(2);
		saldir(pq);
		c.waitTicks(6);
		float pqK = kayip(pq);
		double bek = VC_SG + (80 + 0.75 * VC_SG) * (1 + VC_SG / 1000 * 100 * 1.75 / 100);
		kontrol("VC puma Q: vuruş + pençe (eksik cana göre, " + Math.round(bek) + ")", pqK, Math.abs(pqK - bek) < 4);
		temizle();

		// Puma W: 6,7 blok ileri sıçrar, inişte 170 büyü
		hazirla("vahsi_cadi");
		donus();
		int pw = kukla(0, 7);
		double z0 = s.computeOnServer(sv -> oyuncu(sv).getZ());
		yetenek(1);
		c.waitTicks(15);
		float pwK = kayip(pw);
		double z1 = s.computeOnServer(sv -> oyuncu(sv).getZ());
		kontrol("VC puma W: ~6,7 blok sıçradı (atılma sonu kayma payı)", z1 - z0, z1 - z0 > 5.5 && z1 - z0 < 9);
		kontrol("VC puma W: 170 büyü", pwK, Math.abs(pwK - 170) < 1.5);
		temizle();

		// Puma E: önündeki yarım daire 250, arkadaki 0
		hazirla("vahsi_cadi");
		donus();
		int on = kukla(0, 2.5), arka = kukla(0, -2.5);
		yetenek(2);
		c.waitTicks(10);
		float onK = kayip(on), arkaK = kayip(arka);
		kontrol("VC puma E: önde 250, arkada 0", onK + " / " + arkaK, Math.abs(onK - 250) < 1.5 && arkaK < 0.5);
		s.runOnServer(sv -> Donusum.of(durum(sv)).digerBeklemeAyarla(0, 70));
		hudEkran("vc-hud-puma");
		temizle();
	}

	// --- Örümcek Kraliçe -----------------------------------------------------------------------------------------------------

	private void orumcekKralice() {
		hazirla("orumcek_kralice");
		Object[] f = s.computeOnServer(sv -> new Object[] {form(sv), st(sv).menzil(), OrumcekKralice.depoSayisi(durum(sv))});
		kontrol("OK: insanla başlar, menzil 550, 5 yavru saklı", f[0] + " " + f[1] + " " + f[2],
				(Integer) f[0] == 0 && (Double) f[1] == 550 && (Integer) f[2] == 5);

		// Q: 160 + şimdiki canın %4'ü (1000) = 200
		int q = kukla(0, 5);
		yetenek(0);
		c.waitTicks(12);
		float qK = kayip(q);
		kontrol("OK Q: 160 + 40 = 200 büyü", qK, Math.abs(qK - 200) < 1.5);
		temizle();

		// E: koza ilk rakibi sersemletir
		hazirla("orumcek_kralice");
		int e = kukla(0, 8);
		yetenek(2);
		c.waitTicks(10);
		boolean sersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, e)));
		f5Ekran("ok-koza");
		kontrol("OK E: koza sersemletti", sersem ? 1 : 0, sersem);
		temizle();

		// W: patlayan yavru 220 büyü
		hazirla("orumcek_kralice");
		int w = kukla(0, 6);
		yetenek(1);
		c.waitTicks(40);
		float wK = kayip(w);
		kontrol("OK W: yavru patladı, 220 büyü", wK, Math.abs(wK - 220) < 1.5);
		temizle();

		// R → örümcek: 5 yavru çağrılır, menzil 125, +25 hareket hızı
		hazirla("orumcek_kralice");
		donus();
		c.waitTicks(5);
		Object[] o = s.computeOnServer(sv -> new Object[] {form(sv), OrumcekKralice.yavruSayisi(durum(sv)), st(sv).menzil(), st(sv).hareketHizi(),
				ModelBayraklari.acik(oyuncu(sv), OrumcekKralice.BAYRAK_ORUMCEK)});
		kontrol("OK R: örümcek, 5 yavru, menzil 125, hız 355, bayrak", o[0] + " " + o[1] + " " + o[2] + " " + o[3] + " " + o[4],
				(Integer) o[0] == 1 && (Integer) o[1] == 5 && (Double) o[2] == 125 && Math.abs((Double) o[3] - 355) < 0.01 && (Boolean) o[4]);
		f5Ekran("ok-orumcek");
		// İnsana dön: yaşayan yavrular saklanır
		donus();
		Object[] ins = s.computeOnServer(sv -> new Object[] {OrumcekKralice.yavruSayisi(durum(sv)), OrumcekKralice.depoSayisi(durum(sv))});
		kontrol("OK R: insana dönünce 5 yavru saklandı", ins[0] + " " + ins[1], (Integer) ins[0] == 0 && (Integer) ins[1] == 5);

		// Örümcek pasifi: vuruş 106 + 44 büyü (yavrular kaldırılır ki ölçüme karışmasın)
		hazirla("orumcek_kralice");
		donus();
		s.runOnServer(sv -> OrumcekKralice.testYavrulariKaldir(durum(sv)));
		int a = kukla(0, 2);
		saldir(a);
		c.waitTicks(6);
		float aK = kayip(a);
		kontrol("OK örümcek pasifi: 106 + 44", aK, Math.abs(aK - (OK_SG + 44)) < 1.5);
		temizle();

		// Örümcek Q: 5 bloktaki rakibe atılıp 170 + eksik canın %8'i (0) ısırır
		hazirla("orumcek_kralice");
		donus();
		s.runOnServer(sv -> OrumcekKralice.testYavrulariKaldir(durum(sv)));
		int iq = kukla(0, 5);
		yetenek(0);
		c.waitTicks(15);
		float iqK = kayip(iq);
		double iqM = s.computeOnServer(sv -> kuklaVarlik(sv, iq).distanceTo(oyuncu(sv)));
		kontrol("OK örümcek Q: 170 büyü", iqK, Math.abs(iqK - 170) < 1.5);
		kontrol("OK örümcek Q: rakibe atıldı", iqM, iqM < 2.5);
		temizle();

		// Örümcek E: ipe çıkar (hedef alınamaz), tekrar basınca iner
		hazirla("orumcek_kralice");
		donus();
		yetenek(2);
		c.waitTicks(5);
		boolean[] ip = s.computeOnServer(sv -> new boolean[] {OrumcekKralice.ipte(durum(sv)), Dokunulmazlik.aktif(oyuncu(sv))});
		yetenek(2);
		c.waitTicks(3);
		boolean[] in = s.computeOnServer(sv -> new boolean[] {OrumcekKralice.ipte(durum(sv)), Dokunulmazlik.aktif(oyuncu(sv))});
		kontrol("OK örümcek E: ipte hedef alınamaz", ip[0] + " " + ip[1], ip[0] && ip[1]);
		kontrol("OK örümcek E: ikinci basışta indi", in[0] + " " + in[1], !in[0] && !in[1]);
		s.runOnServer(sv -> Donusum.of(durum(sv)).digerBeklemeAyarla(2, 150));
		hudEkran("ok-hud-orumcek");
		s.runOnServer(sv -> OrumcekKralice.testYavrulariKaldir(durum(sv)));
		temizle();
	}
}
