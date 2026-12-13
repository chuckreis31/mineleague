package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.VurusDurumu;
import com.kuzencraft.sampiyonlar.champion.champions.DortKursun;
import com.kuzencraft.sampiyonlar.client.CephaneHud;
import com.kuzencraft.sampiyonlar.client.GorunumAyari;
import com.kuzencraft.sampiyonlar.client.KendiDurumHud;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.network.VurusDurumuPayload;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Mermi göstergesi ({@code client/CephaneHud}, sunucu {@code champion/VurusDurumu}) ve Büyük Final'de sol tık:
 * <ul>
 *   <li>Dört Kurşun: 4 mermi simgesi; 3 vuruştan sonra 1 dolu (özel 4. kurşun) ve ekranın iki yanında hafif kırmızı
 *       ({@code KendiDurumHud.sonKenar[2]}); ayar kapalıyken yok; 4. vuruştan sonra "Yenileniyor" + dolan çubuk, 2,5 sn sonra dolu;</li>
 *   <li>paket yalnız değişince gider (dolu şarjörle beklerken yeniden gelmez);</li>
 *   <li>kanal dışında sol tık düz vuruş (kurşun harcar); Büyük Final kanalında sol tık bir R kurşunu atar, düz vuruş atmaz;</li>
 *   <li>Saçma Haydut: 2 fişek, özel son mermi yok (kenar uyarısı yok), boşalınca yenileme sayacı.</li>
 * </ul>
 * Kareler: {@code build/run/clientGameTest/screenshots/cephanehudtest-*.png}.
 */
@Katman(Katman.HIZLI)
public class CephaneHudTest extends TestTabani {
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
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = () -> 1.0); // kritik yok (4. kurşun yine kritik)
			c.runOnClient(mc -> GorunumAyari.varsayilan());

			dortKursun();
			solTik();
			sacmaHaydut();

			s.runOnServer(com.kuzencraft.sampiyonlar.champion.Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Mermi göstergesi testleri başarısız: " + hatalar);
	}

	private float yanKenar() {
		// Nabız yavaş: birkaç karede en yükseğini al
		float en = 0;
		for (int i = 0; i < 6; i++) {
			c.waitTick();
			en = Math.max(en, c.computeOnClient(mc -> KendiDurumHud.sonKenar[2]));
		}
		return en;
	}

	private void dortKursun() {
		hazirla("dort_kursun");
		c.waitTicks(3);
		VurusDurumuPayload d = c.computeOnClient(mc -> CephaneHud.durum);
		kontrol("DK: istemcide 4 mermi, özel son mermi", d.toString(), d.kapasite() == 4 && d.kalan() == 4 && d.sonOzel() && d.solTikYuva() < 0);
		kontrol("DK: 4 dolu simge çizildi", c.computeOnClient(mc -> CephaneHud.sonDolu), c.computeOnClient(mc -> CephaneHud.sonDolu) == 4);
		c.takeScreenshot(ekranOnEki + "jhin_dolu");

		// Paket yalnız değişince: dolu şarjörle 30 tick beklerken en çok bir tazeleme (DegisinceGonder.TAZELE 40)
		int p0 = c.computeOnClient(mc -> CephaneHud.alinan);
		c.waitTicks(30);
		int p1 = c.computeOnClient(mc -> CephaneHud.alinan);
		kontrol("DK: değişmeyen durum yeniden gönderilmez (30 tickte <= 1 paket)", p1 - p0, p1 - p0 <= 1);

		int a = kukla(0, 6);
		for (int i = 0; i < 3; i++) {
			saldir(a);
			c.waitTicks(8);
		}
		c.waitTicks(2);
		kontrol("DK: 3 vuruştan sonra 1 dolu simge", c.computeOnClient(mc -> CephaneHud.sonDolu), c.computeOnClient(mc -> CephaneHud.sonDolu) == 1);
		kontrol("DK: sıradaki mermi özel son mermi", (Object) c.computeOnClient(mc -> CephaneHud.sonMermiSirada()),
				c.computeOnClient(mc -> CephaneHud.sonMermiSirada()));
		float yan = yanKenar();
		kontrol("DK: 4. kurşunda iki yanda hafif kırmızı (0,14-0,3)", yan, yan > 0.12F && yan <= 0.31F);
		kontrol("DK: dört kenar kırmızısı yok (yalnız yanlar)", c.computeOnClient(mc -> KendiDurumHud.sonKenar[0]),
				c.computeOnClient(mc -> KendiDurumHud.sonKenar[0]) < 0.01F);
		c.takeScreenshot(ekranOnEki + "jhin_son_mermi");
		c.runOnClient(mc -> GorunumAyari.get().sonMermiUyarisi = false);
		float kapali = yanKenar();
		kontrol("DK: ayar kapalıyken yan kırmızı yok", kapali, kapali < 0.004F);
		c.runOnClient(mc -> GorunumAyari.get().sonMermiUyarisi = true);

		// 4. kurşun: şarjör boş, yenileniyor
		saldir(a);
		c.waitTicks(10);
		boolean yenileme = c.computeOnClient(mc -> CephaneHud.sonYenileme);
		int kalanTick = c.computeOnClient(mc -> CephaneHud.dolumKalan());
		VurusDurumuPayload y = c.computeOnClient(mc -> CephaneHud.durum);
		kontrol("DK: boşken yenileme sayacı çizildi", y.toString() + " kalan=" + kalanTick, yenileme && kalanTick > 20 && kalanTick < 50);
		kontrol("DK: dolum toplamı 2,5 sn (50 tick)", y.dolumToplam(), y.dolumToplam() == 50);
		kontrol("DK: yenilemede yan kırmızı yok", yanKenar(), c.computeOnClient(mc -> KendiDurumHud.sonKenar[2]) < 0.004F);
		String sn = c.computeOnClient(mc -> CephaneHud.saniye(37));
		String dil = c.computeOnClient(mc -> mc.getLanguageManager().getSelected());
		kontrol("DK: saniye dilin ondalık ayırıcısıyla (" + dil + ")", sn, sn.equals(dil.startsWith("tr") ? "1,9" : "1.9"));
		c.takeScreenshot(ekranOnEki + "jhin_yenileniyor");
		c.waitTicks(40);
		kontrol("DK: dolunca 4 dolu simge, sayaç kalktı", c.computeOnClient(mc -> CephaneHud.sonDolu) + " yenileme="
				+ c.computeOnClient(mc -> CephaneHud.sonYenileme),
				c.computeOnClient(mc -> CephaneHud.sonDolu) == 4 && !c.computeOnClient(mc -> CephaneHud.sonYenileme));
		temizle();
	}

	private void solTik() {
		// Kanal dışında: sol tık düz vuruş (kurşun harcar, kuklaya hasar)
		hazirla("dort_kursun");
		int k = kukla(0, 4);
		c.waitTicks(5);
		kontrol("sol tık: kanal dışında yuva yok", c.computeOnClient(mc -> CephaneHud.solTikYuvasi()),
				c.computeOnClient(mc -> CephaneHud.solTikYuvasi()) < 0);
		int sy0 = c.computeOnClient(mc -> SampiyonlarClient.solTikYetenek);
		c.getInput().pressKey(o -> o.keyAttack);
		c.waitTicks(10);
		float duz = kayip(k);
		int kursun = s.computeOnServer(sv -> DortKursun.kursun(oyuncu(sv), durum(sv)));
		kontrol("sol tık: kanal dışında düz vuruş (hasar, 3 kurşun kaldı)", duz + " kursun=" + kursun, duz > 100 && kursun == 3);
		kontrol("sol tık: kanal dışında yetenek paketi yok", c.computeOnClient(mc -> SampiyonlarClient.solTikYetenek) - sy0,
				c.computeOnClient(mc -> SampiyonlarClient.solTikYetenek) == sy0);
		temizle();

		// Büyük Final kanalında: sol tık bir R kurşunu atar, düz vuruş atmaz
		hazirla("dort_kursun");
		int r = kukla(0, 12);
		yetenek(3);
		c.waitTicks(8);
		kontrol("sol tık: kanalda yuva R", c.computeOnClient(mc -> CephaneHud.solTikYuvasi()), c.computeOnClient(mc -> CephaneHud.solTikYuvasi()) == 3);
		int kursun0 = s.computeOnServer(sv -> DortKursun.kursun(oyuncu(sv), durum(sv)));
		c.getInput().pressKey(o -> o.keyAttack);
		c.waitTicks(8);
		int atilan = s.computeOnServer(sv -> DortKursun.finalAtilan(durum(sv)));
		float rK = kayip(r);
		int kursun1 = s.computeOnServer(sv -> DortKursun.kursun(oyuncu(sv), durum(sv)));
		kontrol("sol tık: kanalda tek R kurşunu atıldı", atilan, atilan == 1);
		kontrol("sol tık: R kurşunu kuklaya isabet etti", rK, rK > 100);
		kontrol("sol tık: kanalda düz vuruş kurşunu harcanmadı", kursun0 + " -> " + kursun1, kursun0 == kursun1);
		kontrol("sol tık: VurusDurumu sunucuda da R yuvası", s.computeOnServer(sv -> VurusDurumu.hesapla(oyuncu(sv), durum(sv)).solTikYuva()),
				s.computeOnServer(sv -> VurusDurumu.hesapla(oyuncu(sv), durum(sv)).solTikYuva()) == 3);
		f5Ekran("jhin_r_sol_tik");
		// Atış aralığı (1 sn) dolmadan ikinci tık kurşun atmaz; dolunca atar
		c.getInput().pressKey(o -> o.keyAttack);
		c.waitTicks(4);
		int erken = s.computeOnServer(sv -> DortKursun.finalAtilan(durum(sv)));
		c.waitTicks(16);
		c.getInput().pressKey(o -> o.keyAttack);
		c.waitTicks(4);
		int ikinci = s.computeOnServer(sv -> DortKursun.finalAtilan(durum(sv)));
		kontrol("sol tık: atış aralığı korunur, sonra ikinci kurşun", erken + " -> " + ikinci, erken == 1 && ikinci == 2);
		// Kanal bitince sol tık yeniden düz vuruş
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.champion.Kanal.kes(oyuncu(sv)));
		c.waitTicks(5);
		kontrol("sol tık: kanal bitince yuva kalkar", c.computeOnClient(mc -> CephaneHud.solTikYuvasi()),
				c.computeOnClient(mc -> CephaneHud.solTikYuvasi()) < 0);
		temizle();
	}

	private void sacmaHaydut() {
		hazirla("sacma_haydut");
		c.waitTicks(3);
		VurusDurumuPayload d = c.computeOnClient(mc -> CephaneHud.durum);
		kontrol("SH: 2 fişek, özel son mermi yok", d.toString(), d.kapasite() == 2 && d.kalan() == 2 && !d.sonOzel());
		c.takeScreenshot(ekranOnEki + "graves_dolu");
		int a = kukla(0, 4);
		saldir(a);
		c.waitTicks(4);
		kontrol("SH: 1 fişekte yan kırmızı yok (özel değil)", yanKenar(), c.computeOnClient(mc -> KendiDurumHud.sonKenar[2]) < 0.004F);
		c.waitTicks(10);
		saldir(a);
		c.waitTicks(6);
		boolean yenileme = c.computeOnClient(mc -> CephaneHud.sonYenileme);
		kontrol("SH: boşken yenileme sayacı", c.computeOnClient(mc -> CephaneHud.durum).toString(), yenileme);
		c.takeScreenshot(ekranOnEki + "graves_yenileniyor");
		temizle();
	}
}
