package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Durdurulamaz;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.DemirYumruk;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.entity.player.Input;

/**
 * 22. parti: Demir Yumruk (Vi). Hedefler antrenman kuklası (1000 can, 0 zırh, şampiyon sayılır). Oyuncu mavi takımda,
 * (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu (dereceler en üstte, eşya yok, kritik yok). SG 61 + 3,9×17 =
 * 127,3 (bonus SG 0), can 655 + 105×17 = 2440. 1 blok = 56 LoL birimi.
 * <ul>
 *   <li>Q dokunuş 120 (250 birim), tam yük 300 (725 birim); tutma biterse tam bekleme + %50 mana iadesi.</li>
 *   <li>W 3. vuruş: azami canın %8'i = 80, %50 saldırı hızı (%20 zırh azaltma yalnız oyuncu hedefte: kuklada ölçülmez).</li>
 *   <li>E: 2 yük; güçlü vuruş 110 + 1,1 × 127,3 = 250,03 birincil + arkadaki konideki hedef.</li>
 *   <li>R: hedef 350 + havaya kalkar; yoldaki düşman 350 + sersemler; Vi durdurulamaz.</li>
 *   <li>Pasif: Q/E isabetinde azami canın %10'u kalkan.</li>
 * </ul>
 * Ekran görüntüleri: Q yükü, Q izi, E konisi, R hücum/tutuş (F5), skin önden ve HUD.
 */
public class Parti22ViTest extends TestTabani {
	private static final double SG = 127.3;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		this.ekranOnEki = "parti22vi-";
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = () -> 1.0); // kritik yok

			delen();
			ezici();
			yilmaz();
			uyari();
			gorunum();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> oyuncu(sv).setLastClientInput(Input.EMPTY));
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti22vi-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("22. parti (Vi) testleri başarısız: " + hatalar);
	}

	private void birak() {
		s.runOnServer(sv -> AbilityManager.tusBirakildi(oyuncu(sv), 0));
	}

	// --- Q: Duvar Delen -----------------------------------------------------------------------------------------------------

	private void delen() {
		// Dokunuş: en az menzil (250 = 4,5 blok), 120 fiziksel; isabette pasif kalkanı
		hazirla("demir_yumruk");
		int a = kukla(0, 3.5);
		yetenek(0);
		c.waitTicks(1);
		birak();
		c.waitTicks(15);
		float aK = kayip(a);
		float kalkan = s.computeOnServer(sv -> Destek.kalkanKalan(oyuncu(sv), "dy_pasif"));
		int[] pasif = s.computeOnServer(sv -> durum(sv).sampiyon.pasifBeklemesi(oyuncu(sv), durum(sv)));
		// 1 tick tutuldu: yük 1/25 → 120 + 180 × 0,04 = 127,2
		kontrol("Vi Q dokunuş: ~120 fiziksel (1 tick yük)", aK, Math.abs(aK - 127.2) < 1.5);
		kontrol("Vi pasif: Q isabetinde kalkan", kalkan, kalkan > 0);
		kontrol("Vi pasif: beklemeye girdi", pasif == null ? -1 : pasif[0], pasif != null && pasif[0] > 0);
		temizle();

		// Tam yük: 1,5 sn tutulur, 725 birim (12,9 blok), 300 fiziksel; hedef geri itilir
		hazirla("demir_yumruk");
		int b = kukla(0, 11);
		yetenek(0);
		c.waitTicks(12);
		f5Ekran("q-yuk");
		c.waitTicks(18);
		double z0 = s.computeOnServer(sv -> kuklaVarlik(sv, b).getZ());
		birak();
		c.waitTicks(4);
		f5Ekran("q-iz");
		c.waitTicks(20);
		float bK = kayip(b);
		double z1 = s.computeOnServer(sv -> kuklaVarlik(sv, b).getZ());
		double[] q = DemirYumruk.sonQ;
		kontrol("Vi Q tam yük: 300 fiziksel", bK, Math.abs(bK - 300) < 1.5);
		kontrol("Vi Q tam yük: menzil 725 birim (blok)", q == null ? -1 : q[2], q != null && Math.abs(q[2] - 725 / 56.0) < 0.05);
		kontrol("Vi Q: şampiyon geri itildi", z1 - z0, z1 - z0 > 1);
		temizle();

		// Tutma süresi (4 sn) dolar: atılmaz, tam bekleme, manasının yarısı iade
		hazirla("demir_yumruk");
		double mana0 = s.computeOnServer(sv -> st(sv).mana);
		yetenek(0);
		c.waitTicks(90);
		double mana1 = s.computeOnServer(sv -> st(sv).mana);
		int bekleme = s.computeOnServer(sv -> durum(sv).sayaclar[0]);
		// 90 - 45 iade, 4,5 sn'de mana yenilenmesi (8 + 0,65×17)/5 × 4,5 = 17,1 → net 27,9
		kontrol("Vi Q boşa: mana 90 - 45 iade", mana0 - mana1, Math.abs((mana0 - mana1) - 27.9) < 2);
		kontrol("Vi Q boşa: tam bekleme (6 sn)", bekleme, bekleme > 100);
		temizle();
	}

	// --- W: Ezici Darbeler --------------------------------------------------------------------------------------------------

	private void ezici() {
		hazirla("demir_yumruk");
		int k = kukla(0, 1.6);
		for (int i = 0; i < 3; i++) {
			saldir(k);
			c.waitTicks(12);
		}
		float kK = kayip(k);
		double sh = s.computeOnServer(sv -> st(sv).bonus("saldiriHizi"));
		kontrol("Vi W: 3. vuruş azami canın %8'i = 80", DemirYumruk.sonW, Math.abs(DemirYumruk.sonW - 80) < 0.5);
		kontrol("Vi W: 3 vuruş + 80", kK, Math.abs(kK - (3 * SG + 80)) < 3);
		kontrol("Vi W: %50 saldırı hızı", sh, Math.abs(sh - 0.5) < 0.01);
		temizle();
	}

	// --- E: Yılmaz Güç ------------------------------------------------------------------------------------------------------

	private void yilmaz() {
		hazirla("demir_yumruk");
		int y0 = s.computeOnServer(sv -> DemirYumruk.eYuk(durum(sv)));
		int bir = kukla(0, 1.6);
		int arka = kukla(0.5, 4.5);
		int yan = kukla(-5, 1.6);
		yetenek(2);
		c.waitTicks(2);
		int y1 = s.computeOnServer(sv -> DemirYumruk.eYuk(durum(sv)));
		saldir(bir);
		c.waitTicks(2);
		f5Ekran("e-koni");
		c.waitTicks(8);
		float bK = kayip(bir), aK = kayip(arka), yK = kayip(yan);
		double e = 110 + 1.1 * SG;
		kontrol("Vi E: 2 yük", y0, y0 == 2);
		kontrol("Vi E: kullanınca 1 yük", y1, y1 == 1);
		kontrol("Vi E: birincil vuruş + 250,03", bK, Math.abs(bK - (SG + e)) < 2);
		kontrol("Vi E: arkadaki konide 250,03", aK, Math.abs(aK - e) < 2);
		kontrol("Vi E: koni dışındaki etkilenmez", yK, yK == 0);
		temizle();
	}

	// --- R: Son Uyarı -------------------------------------------------------------------------------------------------------

	private void uyari() {
		hazirla("demir_yumruk");
		// R hedefsiz: bekleme başlamaz
		yetenek(3);
		c.waitTicks(2);
		int bos = s.computeOnServer(sv -> durum(sv).sayaclar[3]);
		kontrol("Vi R: nişanda şampiyon yoksa bekleme yok", bos, bos == 0);

		int hedef = kukla(0, 9);
		int yol = kukla(1.0, 4.5);
		yetenek(3);
		c.waitTicks(3);
		boolean durdurulamaz = s.computeOnServer(sv -> Durdurulamaz.aktif(oyuncu(sv)));
		c.waitTicks(6);
		f5Ekran("r-hucum");
		int sinir = bekle(40, sv -> KitleKontrol.havadaMi(kuklaVarlik(sv, hedef)));
		boolean havada = s.computeOnServer(sv -> KitleKontrol.havadaMi(kuklaVarlik(sv, hedef)));
		boolean yolSersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, yol)));
		c.waitTicks(8);
		f5Ekran("r-tutus");
		c.waitTicks(40);
		float hK = kayip(hedef), yK = kayip(yol);
		int bekleme = s.computeOnServer(sv -> durum(sv).sayaclar[3]);
		kontrol("Vi R: atılırken durdurulamaz", durdurulamaz, durdurulamaz);
		kontrol("Vi R: hedef havaya kalktı (tick " + sinir + ")", havada, havada);
		kontrol("Vi R: hedef 350 fiziksel", hK, Math.abs(hK - 350) < 2);
		kontrol("Vi R: yoldaki düşman 350", yK, Math.abs(yK - 350) < 2);
		kontrol("Vi R: yoldaki düşman sersemledi", yolSersem, yolSersem);
		kontrol("Vi R: bekleme başladı", bekleme, bekleme > 0);
		temizle();
	}

	// --- Görünüm: skin önden ve HUD -----------------------------------------------------------------------------------------

	private void gorunum() {
		hazirla("demir_yumruk");
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			mc.gui.hud.getChat().clearMessages(false);
		});
		c.waitTicks(4);
		c.takeScreenshot(ekranOnEki + "skin-on");
		yetenek(2);
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		c.waitTicks(4);
		c.takeScreenshot(ekranOnEki + "hud");
	}
}
