package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.client.DukkanEkrani;
import com.kuzencraft.sampiyonlar.client.EsyaSetiEkrani;
import com.kuzencraft.sampiyonlar.client.EsyaSetleri;
import com.kuzencraft.sampiyonlar.client.EsyaSetleri.Blok;
import com.kuzencraft.sampiyonlar.client.EsyaSetleri.SetKaydi;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * B13 (Özel eşya setleri — şampiyona göre kaydedilen dizilim):
 * <ul>
 *   <li>{@link EsyaSetleri} CRUD, ad doğrulama, geçersiz eşya süzme ve Gson kalıcılığı.</li>
 *   <li>{@link DukkanEkrani} 3. sekmesi (Setler) dar pencerede de yerleşim sorunu üretmez.</li>
 *   <li>{@link EsyaSetiEkrani} ile yeni set oluşturma, eşya ekleme, kaydetme ve dükkânda gösterme.</li>
 * </ul>
 */
@Katman(Katman.HIZLI)
public class EsyaSetiTest extends TestTabani {
	public EsyaSetiTest() {
		bicim = "%.0f";
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		Path dosya = EsyaSetleri.dosya();
		byte[] yedek = null;
		boolean vardi = Files.exists(dosya);
		try {
			if (vardi) yedek = Files.readAllBytes(dosya);
		} catch (Exception ignored) {}

		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			EsyaSetleri.temizleTest(true);

			// --- 1. EsyaSetleri CRUD, doğrulama, geçersiz eşya süzme, kalıcılık ---
			SetKaydi bosAd = EsyaSetleri.ekle("   ", "kasif", List.of());
			kontrol("bos set adi reddedildi", bosAd == null ? 1 : 0, bosAd == null);

			SetKaydi kasifSet = EsyaSetleri.ekle("Kaşif Dizilimi", "kasif",
					List.of(new Blok("Çekirdek", List.of("uzun_kilic", "olmayan_esya", "yakut"))));
			SetKaydi ortakSet = EsyaSetleri.ekle("Ortak Eşyalar", EsyaSetleri.TUM_SAMPIYONLAR,
					List.of(new Blok("Başlangıç", List.of("can_iksiri"))));
			EsyaSetleri.ekle("Melek Seti", "ak_melek", List.of(new Blok("Tek", List.of("uzun_kilic"))));

			EsyaSetleri.yukle();
			List<SetKaydi> kasifIcin = EsyaSetleri.sampiyonIcin("kasif");
			boolean suzuldu = kasifSet != null && kasifIcin.size() == 2
					&& kasifIcin.get(0).bloklar().get(0).esyalar().equals(List.of("uzun_kilic", "yakut"));
			kontrol("disk kaliciligi + gecersiz esya suzme + sampiyon suzgeci", suzuldu ? 1 : 0, suzuldu);

			// --- 2. Maçta Dükkân Setler sekmesi + EsyaSetiEkrani ---
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 180);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);

			c.getInput().pressKey(SampiyonlarClient.DUKKAN_TUSU);
			c.waitFor(mc -> mc.gui.screen() instanceof DukkanEkrani, 20);
			c.waitTicks(2);
			tikla(c.computeOnClient(mc -> DukkanEkrani.dugmeKonumu(mc, "setler")));
			c.waitTicks(2);
			kontrol("Dukkan Setler sekmesine gecti", c.computeOnClient(mc -> DukkanEkrani.sekme()),
					c.computeOnClient(mc -> DukkanEkrani.sekme()) == DukkanEkrani.SETLER);
			List<String> liste = c.computeOnClient(DukkanEkrani::listeIdleri);
			kontrol("Setler sekmesi esyalari gosterdi", liste.size(), liste.contains("uzun_kilic") && liste.contains("yakut"));
			List<String> dukkanSorun = c.computeOnClient(DukkanEkrani::yerlesimSorunlari);
			kontrol("Dukkan Setler yerlesim sorunsuz (" + dukkanSorun + ")", dukkanSorun.size(), dukkanSorun.isEmpty());
			c.takeScreenshot("esyaseti-dukkan");

			// "+ Yeni Set" ile EsyaSetiEkrani aç
			tikla(c.computeOnClient(mc -> DukkanEkrani.dugmeKonumu(mc, "yeni_set")));
			c.waitTicks(3);
			boolean editorAcik = c.computeOnClient(mc -> mc.gui.screen() instanceof EsyaSetiEkrani);
			kontrol("EsyaSetiEkrani acildi", editorAcik ? 1 : 0, editorAcik);
			List<String> editorSorun = c.computeOnClient(EsyaSetiEkrani::yerlesimSorunlari);
			kontrol("EsyaSetiEkrani yerlesim sorunsuz (" + editorSorun + ")", editorSorun.size(), editorSorun.isEmpty());

			int[] katalogKilic = c.computeOnClient(mc -> EsyaSetiEkrani.katalogKonumu(mc, "uzun_kilic"));
			if (katalogKilic[0] >= 0) tikla(katalogKilic);
			tikla(c.computeOnClient(mc -> EsyaSetiEkrani.dugmeKonumu(mc, "kaydet")));
			c.waitTicks(2);
			c.takeScreenshot("esyaseti-duzenle");

			int toplamSet = EsyaSetleri.tumu().size();
			kontrol("yeni set kaydedildi (4 set)", toplamSet, toplamSet == 4);

			// Geri -> Dükkân, dar pencere yerleşimi kontrolü
			tikla(c.computeOnClient(mc -> EsyaSetiEkrani.dugmeKonumu(mc, "geri")));
			c.waitTicks(2);
			boolean dukkanaDondu = c.computeOnClient(mc -> mc.gui.screen() instanceof DukkanEkrani);
			kontrol("EsyaSetiEkrani'ndan Dukkana donuldu", dukkanaDondu ? 1 : 0, dukkanaDondu);
			int eskiOlcek = c.computeOnClient(mc -> mc.options.guiScale().get());
			c.getInput().resizeWindow(854, 480);
			c.runOnClient(mc -> {
				mc.options.guiScale().set(0);
				mc.resizeGui();
				DukkanEkrani.sekmeSec(mc, DukkanEkrani.SETLER);
			});
			c.waitTicks(2);
			List<String> darSorun = c.computeOnClient(DukkanEkrani::yerlesimSorunlari);
			kontrol("dar pencerede Setler yerlesim sorunsuz (" + darSorun + ")", darSorun.size(), darSorun.isEmpty());
			c.runOnClient(mc -> {
				mc.options.guiScale().set(eskiOlcek);
				mc.resizeGui();
				mc.gui.setScreen(null);
			});
			s.runOnServer(Mac::iptal);
		} finally {
			EsyaSetleri.temizleTest(true);
			try {
				if (vardi && yedek != null) {
					Files.createDirectories(dosya.getParent());
					Files.write(dosya, yedek);
					EsyaSetleri.yukle();
				}
			} catch (Exception ignored) {}
		}
		bitir("Esya seti");
	}

	private void tikla(int[] k) {
		c.getInput().setCursorPos(k[0], k[1]);
		c.waitTicks(1);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(1);
	}
}
