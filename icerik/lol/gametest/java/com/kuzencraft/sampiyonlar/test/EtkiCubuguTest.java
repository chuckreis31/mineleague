package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.AltPanel;
import com.kuzencraft.sampiyonlar.client.EsyaHud;
import com.kuzencraft.sampiyonlar.client.EtkiHud;
import com.kuzencraft.sampiyonlar.client.EtkiIkonu;
import com.kuzencraft.sampiyonlar.client.IstatistikHud;
import com.kuzencraft.sampiyonlar.client.IstemciDurumu;
import com.kuzencraft.sampiyonlar.client.MacHud;
import com.kuzencraft.sampiyonlar.mac.Epikler;
import com.kuzencraft.sampiyonlar.mac.Orman;
import com.kuzencraft.sampiyonlar.network.EnvanterPayload;
import com.kuzencraft.sampiyonlar.network.EtkiPayload;
import com.kuzencraft.sampiyonlar.network.MacPayload;
import com.kuzencraft.sampiyonlar.stat.IstatistikBilgisi;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;

/**
 * Etki çubuğu (Ar-Ge 23 A2): güçlendirmeler yetenek sırasının solunda, zayıflatmalar sağında; dokusu olan etki ikonuyla
 * çizilir (yedek çizim yalnız dokusuzda); çubuk panelin üst sınırına ({@code AltPanel.ust}) sayılır; ipucu adı ve açıklamayı
 * çevirir, kalan süreyi yazar; imleç karenin üstündeyken ipucu kutusu (ekran görüntüsü); incelenen kuklanın etkileri hedef
 * kutusunda; şampiyonsuz ve sıfırlamadan sonra çubuk yok. Görüntüler "etki-*".
 */
@Katman(Katman.HIZLI)
public class EtkiCubuguTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("gamerule spawn_mobs false");
			c.runOnClient(mc -> mc.options.particles().set(net.minecraft.server.level.ParticleStatus.MINIMAL));
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			boolean bos = c.computeOnClient(mc -> EtkiHud.gorunur());
			kontrol("sampiyonsuz: cubuk yok", bos ? 1 : 0, !bos);

			c.getInput().resizeWindow(1920, 1080);
			hazirla("alev_lordu");
			macta();
			s.runOnServer(sv -> {
				var p = oyuncu(sv);
				Orman.guclendir(p, "mavi");
				Orman.guclendir(p, "kirmizi");
				Epikler.ruhVer(Takimlar.MAVI, "cehennem");
				long t = p.level().getGameTime();
				var st = AbilityManager.durum(p).statlar;
				st.geciciEkle("saldiriHizi", "etki_cubugu_sh", 0.4, 300, t);
				st.geciciEkle("zirhAzaltma", "etki_cubugu_zk", 0.2, 200, t);
				st.geciciEkle("iyilesmeAzaltma", "agirYara", 0.4, 160, t);
				KitleKontrol.yavaslat(p, 120, 0.3);
			});
			c.waitTicks(12);
			cubuk();
			ipucu();
			hedef();
			sifirlama();
		}
		bitir("Etki cubugu");
		if (!hatalar.isEmpty()) throw new AssertionError("Etki çubuğu: " + hatalar);
	}

	private void macta() {
		c.runOnClient(mc -> {
			MacHud.durum = new MacPayload(com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN.ordinal(), 0, 600, 0, 0, 0, 0, 0, 0, 0, 0, -1, 100, 100);
			EsyaHud.durum = new EnvanterPayload(true, 500, List.of(), List.of(), false, "", 0, 0, List.of(), List.of(), false,
					EnvanterPayload.Yavru.YOK, "");
		});
	}

	/** Solda güçlendirmeler, sağda zayıflatmalar; ikonlu; panelin üst sınırı çubuğu kapsar. */
	private void cubuk() {
		int[] o = c.computeOnClient(mc -> {
			int gS = EtkiHud.etkiler(false, true).size(), zS = EtkiHud.etkiler(false, false).size();
			int ikonsuz = 0;
			for (EtkiPayload.Etki e : EtkiHud.durum.kendi()) if (!EtkiIkonu.dokusuVar(e)) ikonsuz++;
			int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
			AltPanel.Yer y = AltPanel.yer(w, h);
			return new int[] {gS, zS, ikonsuz, EtkiHud.gorunur() ? 1 : 0, AltPanel.ust(w, h), y.ekranY(EtkiHud.Y)};
		});
		satir("cubuk: guclendirme " + o[0] + ", zayiflatma " + o[1] + ", ikonsuz " + o[2] + ", panel ustu " + o[4] + ", cubuk " + o[5]
				+ "; " + c.computeOnClient(mc -> EtkiHud.durum.kendi()));
		kontrol("cubuk gorunur", o[3], o[3] == 1);
		kontrol("guclendirmeler: mavi, kirmizi, ruh, saldiri hizi (>=4)", o[0], o[0] >= 4);
		kontrol("zayiflatmalar: zirh kirma, Agir Yara, yavaslama (>=3)", o[1], o[1] >= 3);
		kontrol("her etkinin dokusu var (yedek cizim yok)", o[2], o[2] == 0);
		kontrol("panelin ust siniri cubugun ustunde", o[4], o[4] <= o[5]);
		boolean yer = c.computeOnClient(mc -> EtkiHud.kareX(true, 0) + EtkiHud.KARE <= AltPanel.YETENEK_X
				&& EtkiHud.kareX(false, 0) >= AltPanel.YETENEK_X + 4 * AltPanel.YETENEK_ARA);
		kontrol("guclendirme solda, zayiflatma sagda", yer ? 1 : 0, yer);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot("etki-cubugu");
	}

	/** İpucu: ad çevrilmiş, açıklama argümanlı, kalan süre; imleç karenin üstünde (sohbet açık) kutu görünür. */
	private void ipucu() {
		List<String> satirlar = c.computeOnClient(mc -> {
			for (EtkiPayload.Etki e : EtkiHud.durum.kendi()) {
				if (e.id().equals("agir_yara")) return EtkiHud.ipucu(e).stream().map(Component::getString).toList();
			}
			return List.of();
		});
		satir("ipucu Agir Yara: " + satirlar);
		kontrol("Agir Yara ipucu: ad + %40 + kalan sure", satirlar.size(),
				satirlar.size() >= 3 && !satirlar.get(0).startsWith("sampiyonlar.") && satirlar.get(1).contains("40") && satirlar.get(2).matches(".*\\d.*"));
		// İmleç: sohbet açık, ilk güçlendirmenin üstü
		c.runOnClient(mc -> mc.gui.setScreen(new ChatScreen("", false)));
		c.waitTicks(3);
		double[] nokta = c.computeOnClient(mc -> {
			int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
			AltPanel.Yer y = AltPanel.yer(w, h);
			double gx = y.ekranX(EtkiHud.kareX(true, 0) + EtkiHud.KARE / 2F), gy = y.ekranY(EtkiHud.Y + EtkiHud.KARE / 2F);
			double s = mc.getWindow().getGuiScale();
			return new double[] {gx * s, gy * s};
		});
		c.getInput().setCursorPos(nokta[0], nokta[1]);
		c.waitTicks(3);
		c.takeScreenshot("etki-ipucu");
		c.runOnClient(mc -> mc.gui.setScreen(null));
		c.waitTicks(2);
	}

	/** İncelenen kukla: sersemletme hedef kutusunda. */
	private void hedef() {
		int k = kukla(0, 4);
		s.runCommand("tp @p 0.5 -60 0.5 0 12");
		s.runOnServer(sv -> KitleKontrol.sersemlet(kuklaVarlik(sv, k), 200));
		c.waitTicks(15);
		s.runOnServer(sv -> IstatistikBilgisi.incele(oyuncu(sv), k));
		c.waitTicks(12);
		int[] o = c.computeOnClient(mc -> new int[] {IstatistikHud.secili(), EtkiHud.durum.hedef(), EtkiHud.etkiler(true, false).size()});
		satir("hedef: secili " + o[0] + " etki hedefi " + o[1] + " zayiflatma " + o[2]);
		kontrol("incelenen kuklanin sersemletmesi hedef kutusunda", o[2], o[1] == k && o[2] >= 1);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot("etki-hedef");
		temizle();
	}

	/** Bağlantı sıfırlaması çubuğu temizler. */
	private void sifirlama() {
		boolean yok = c.computeOnClient(mc -> {
			IstemciDurumu.sifirla();
			return EtkiHud.durum.kendi().isEmpty() && EtkiHud.durum.hedef() < 0 && !EtkiHud.gorunur();
		});
		kontrol("IstemciDurumu.sifirla etkileri siler", yok ? 1 : 0, yok);
		s.runOnServer(sv -> {
			var p = oyuncu(sv);
			com.kuzencraft.sampiyonlar.mac.MacDurumu.macSonu(sv, List.of(p));
			Takimlar.katil(p, null);
		});
	}
}
