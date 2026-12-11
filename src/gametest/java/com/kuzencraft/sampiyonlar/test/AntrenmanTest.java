package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.AntrenmanEkrani;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.mac.Antrenman;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.network.AntrenmanPayload;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/**
 * B14 (Antrenman aracı paneli):
 * <ul>
 *   <li>Tuşla ({@link SampiyonlarClient#ANTRENMAN_TUSU}) {@link AntrenmanEkrani} açılır, yerleşim sorunsuzdur.</li>
 *   <li>Beklemeleri sıfırla (yetenek + büyü + eşya etkini), can/mana doldur, altın ver, seviye ayarla (harcanamayan
 *       puan yok), kukla koy/temizle, minyon/kule aç-kapa ve oyun saatini ileri alma düğmeleri çalışır.</li>
 *   <li>Gerçek maçta (2+ insan) sunucu kapısı C2S paketlerini reddeder; komutlar iki dilde çalışır; maç sonunda sıfırlanır.</li>
 * </ul>
 */
@Katman(Katman.HIZLI)
public class AntrenmanTest extends TestTabani {
	public AntrenmanTest() {
		bicim = "%.0f";
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Dukkan.pasifAltinKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(80.5, -60, 80.5, 180);
				n.yapilar = new ArrayList<>(List.of(new VadiNoktalari.YapiNoktasi("kirmizi", "orta", "dis", 30.5, 0.5)));
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> {
				ModNetworking.sec(oyuncu(sv), "kasif");
				AbilityManager.durum(oyuncu(sv)).statlar.macBasi();
			});
			c.waitTicks(70);

			// 1. Panel tuşu ile aç + yerleşim + ekran görüntüsü
			c.getInput().pressKey(SampiyonlarClient.ANTRENMAN_TUSU);
			c.waitTicks(4);
			boolean acildi = c.computeOnClient(mc -> mc.gui.screen() instanceof AntrenmanEkrani);
			kontrol("M tusu AntrenmanEkrani acti", acildi ? 1 : 0, acildi);
			List<String> sorunlar = c.computeOnClient(AntrenmanEkrani::yerlesimSorunlari);
			kontrol("AntrenmanEkrani yerlesim sorunsuz (" + sorunlar + ")", sorunlar.size(), sorunlar.isEmpty());
			boolean yetkili = c.computeOnClient(mc -> AntrenmanEkrani.durum.yetkili());
			kontrol("tek oyunculuda yetkili durum alindi", yetkili ? 1 : 0, yetkili);

			// 2. Minyon + kule kapat + altın + seviye (1 → 2 → 18 → 2'ye adım değil doğrudan düğmeler)
			int altin0 = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin);
			tikla("altin_ver");
			c.waitTicks(3);
			int altin1 = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin);
			kontrol("altin_ver +" + Antrenman.altinAdimi() + " altin verdi", altin1 - altin0, altin1 - altin0 == Antrenman.altinAdimi());

			tikla("seviye_arti");
			c.waitTicks(3);
			int sv2 = s.computeOnServer(sv -> st(sv).seviye);
			kontrol("seviye_arti 1 -> 2", sv2, sv2 == 2);

			tikla("seviye_azami");
			c.waitTicks(3);
			int[] svMax = s.computeOnServer(sv -> {
				Statlar st = st(sv);
				return new int[] {st.seviye, st.puan, st.kalanDerece()};
			});
			kontrol("seviye_azami tavan ve harcanamayan puan yok", svMax[0],
					svMax[0] == LolVeri.seviyeTavani() && svMax[1] <= svMax[2]);

			tikla("seviye_eksi");
			c.waitTicks(3);
			int svEksi = s.computeOnServer(sv -> st(sv).seviye);
			kontrol("seviye_eksi bir dusurdu", svEksi, svEksi == LolVeri.seviyeTavani() - 1);

			// 3. Minyon ve kule aç/kapa + süre ileri + ekran görüntüsü
			tikla("minyon_degistir");
			tikla("kule_degistir");
			int sure0 = s.computeOnServer(sv -> Mac.oyunSuresi());
			tikla("sure_kisa");
			c.waitTicks(3);
			int sure1 = s.computeOnServer(sv -> Mac.oyunSuresi());
			boolean bayraklar = s.computeOnServer(sv -> Minyonlar.dalgalarKapali && Kule.kulelerKapali);
			kontrol("minyon ve kule kapatildi", bayraklar ? 1 : 0, bayraklar);
			boolean antEtki = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.stat.EtkiListesi.topla(oyuncu(sv)).stream().anyMatch(e -> e.id().equals("antrenman")));
			kontrol("antrenman modu etki cubugunda", antEtki ? 1 : 0, antEtki);
			kontrol("sure_kisa +" + Antrenman.sureAdimiSn() + " sn ileri aldi", sure1 - sure0,
					sure1 - sure0 >= Antrenman.sureAdimiSn() * 20);
			c.takeScreenshot("antrenman-paneli");

			// 4. Kukla koy ve temizle
			tikla("kukla_dusman");
			tikla("kukla_dost");
			c.waitTicks(3);
			int kuklaSayi = s.computeOnServer(sv -> sv.overworld().getEntitiesOfClass(Kukla.class,
					oyuncu(sv).getBoundingBox().inflate(20)).size());
			kontrol("dusman ve dost kukla kondu", kuklaSayi, kuklaSayi == 2);
			tikla("kukla_temizle");
			c.waitTicks(3);
			int kuklaKalan = s.computeOnServer(sv -> sv.overworld().getEntitiesOfClass(Kukla.class,
					oyuncu(sv).getBoundingBox().inflate(20)).size());
			kontrol("kukla_temizle hepsini kaldirdi", kuklaKalan, kuklaKalan == 0);

			// 5. Beklemeleri sıfırla (yetenek + büyü + etkin eşya) ve can/mana doldur
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				AbilityManager.durum(p).sayaclar[0] = 200;
				SihirdarBuyuleri.sec(p, 0, "sicrama");
				SihirdarBuyuleri.kullan(p, 0);
				Mac.istatistik(p).esyalar.set(0, "demir_madalyon");
				Dukkan.statlariUygula(p);
				EsyaPasifleri.kullan(p, "demir_madalyon");
				p.setHealth(p.getMaxHealth() * 0.4F);
				st(sv).mana = 10;
			});
			c.waitTicks(2);
			tikla("bekleme_sifirla");
			tikla("can_mana_doldur");
			c.waitTicks(3);
			boolean sifirDolu = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				return AbilityManager.durum(p).sayaclar[0] == 0
						&& SihirdarBuyuleri.durumKalanTick(p, 0) == 0
						&& EsyaPasifleri.aktifBekleme(p, "demir_madalyon") == 0
						&& p.getHealth() >= p.getMaxHealth() - 0.1F
						&& st(sv).mana >= st(sv).maxMana() - 0.1;
			});
			kontrol("bekleme_sifirla ve can_mana_doldur tamam", sifirDolu ? 1 : 0, sifirDolu);

			// Paneli kapat
			c.getInput().pressKey(SampiyonlarClient.ANTRENMAN_TUSU);
			c.waitTicks(3);

			// 6. Kule kapalıyken rakip kule menzilde hasar vermez; açınca hedef alır
			s.runCommand("tp @p 25.5 -60 0.5 0 0");
			c.waitTicks(12);
			boolean kuleHedefKapali = s.computeOnServer(sv -> {
				for (var y : Yapilar.hepsi()) if (y instanceof Kule k && Takimlar.KIRMIZI.equals(k.takim())) return k.hedef() == null;
				return false;
			});
			kontrol("kule kapaliyken hedef almaz", kuleHedefKapali ? 1 : 0, kuleHedefKapali);
			s.runOnServer(sv -> Antrenman.uygula(oyuncu(sv), AntrenmanPayload.KULE_DEGISTIR, 1));
			int kuleKilit = bekle(30, sv -> {
				for (var y : Yapilar.hepsi()) if (y instanceof Kule k && Takimlar.KIRMIZI.equals(k.takim())) return k.hedef() == oyuncu(sv);
				return false;
			});
			kontrol("kule acilinca hedef aldi", kuleKilit >= 0 ? 1 : 0, kuleKilit >= 0);

			// 7. Yetki kapısı: 2. insan katılımcı varken gerçek maçta C2S paket hiçbir şey yapmaz
			UUID ikinci = UUID.randomUUID();
			s.runOnServer(sv -> Mac.testSatiri(ikinci, Takimlar.KIRMIZI, "IkinciInsan", "orta"));
			int altinGercekOnce = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin);
			int sureGercekOnce = s.computeOnServer(sv -> Mac.oyunSuresi());
			c.runOnClient(mc -> {
				ClientPlayNetworking.send(new AntrenmanPayload(AntrenmanPayload.ALTIN_VER, 5000));
				ClientPlayNetworking.send(new AntrenmanPayload(AntrenmanPayload.KULE_DEGISTIR, 2));
				ClientPlayNetworking.send(new AntrenmanPayload(AntrenmanPayload.SURE_ILERI, 120));
			});
			c.waitTicks(4);
			boolean engellendi = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin == altinGercekOnce
					&& !Kule.kulelerKapali && Mac.oyunSuresi() - sureGercekOnce < 40);
			kontrol("gercek macta (2 insan) antrenman paketi engellendi", engellendi ? 1 : 0, engellendi);
			s.runOnServer(sv -> Mac.testSatiri(ikinci, null, "", ""));

			// 8. Çok dilli komut: Türkçe ve İngilizce
			s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.5F));
			s.runCommand("execute as @p run sampiyon antrenman tazele");
			int sureKomut0 = s.computeOnServer(sv -> Mac.oyunSuresi());
			s.runCommand("execute as @p run champion practice time 15");
			c.waitTicks(2);
			boolean komutTamam = s.computeOnServer(sv -> oyuncu(sv).getHealth() >= oyuncu(sv).getMaxHealth() - 0.1F
					&& Mac.oyunSuresi() - sureKomut0 >= 300);
			kontrol("TR ve EN antrenman komutlari calisti", komutTamam ? 1 : 0, komutTamam);

			// 9. Maç sonu sıfırlaması
			s.runOnServer(sv -> Antrenman.uygula(oyuncu(sv), AntrenmanPayload.KULE_DEGISTIR, 2));
			s.runOnServer(Mac::iptal);
			c.waitTicks(3);
			boolean sifirlandi = s.computeOnServer(sv -> !Kule.kulelerKapali && !Minyonlar.dalgalarKapali
					&& MacDurumu.kayitlar().contains("Antrenman") && MacDurumu.kayitlar().contains("Kule.antrenman"));
			kontrol("mac sonunda antrenman bayraklari sifirlandi", sifirlandi ? 1 : 0, sifirlandi);
			boolean antEtkiSonra = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.stat.EtkiListesi.topla(oyuncu(sv)).stream().anyMatch(e -> e.id().equals("antrenman")));
			kontrol("mac sonunda antrenman etkisi kalkti", antEtkiSonra ? 1 : 0, !antEtkiSonra);
		}
		bitir("Antrenman aracı (B14)");
	}

	private void tikla(String kimlik) {
		int[] k = c.computeOnClient(mc -> AntrenmanEkrani.dugmeKonumu(mc, kimlik));
		c.getInput().setCursorPos(k[0], k[1]);
		c.waitTicks(1);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(2);
	}
}
