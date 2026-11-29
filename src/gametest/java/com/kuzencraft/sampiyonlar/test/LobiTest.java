package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.LobiEkrani;
import com.kuzencraft.sampiyonlar.client.SecimEkrani;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Lobi;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.LobiIslemPayload;
import com.kuzencraft.sampiyonlar.network.LobiPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.server.MinecraftServer;

/**
 * Takım seçme lobisi ({@code mac/Lobi}, istemcide {@code LobiEkrani}): {@code /vadi baslat} lobiyi açar, ekran gelir;
 * boş yuvaya tıklayan katılır, "İzleyici ol" çıkarır; op olmayanın bot ekle / başlat paketi reddedilir; Bot doldur 5v5
 * yapar; dolu takıma katılma reddedilir; botla yer değiştirme (izleyici botun yerine geçer, takımdan takıma takas);
 * insandan gelen isteği Kabul/Ret düğmesi, cevapsız istek zaman aşımı; yönetici taşıma; Esc + {@code /vadi lobi};
 * İptal ekranı kapatır; Başlat → SECIM (ekran kapanır, seçim ekranı gelir); {@code /vadi baslat hemen} lobisiz başlatır.
 */
public class LobiTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -90);
				n.kirmizi = new VadiNoktalari.Us(100.5, -60, 0.5, 90);
				VadiNoktalari.kaydet(sv, n);
			});
			String adim = s.computeOnServer(sv -> oyuncu(sv).getScoreboardName());

			// --- Sessiz mod: lobi açılmadan istemcide lobi durumu yok ---
			boolean sessiz = c.computeOnClient(mc -> LobiEkrani.durum == LobiPayload.KAPALI && !(mc.gui.screen() instanceof LobiEkrani));
			kontrol("lobi acilmadan istemcide iz yok", sessiz, sessiz);

			// --- /vadi baslat: maç başlamaz, lobi açılır, ekran gelir ---
			s.runCommand("vadi baslat");
			int t = bekleIstemci(40, () -> c.computeOnClient(mc -> mc.gui.screen() instanceof LobiEkrani));
			String acilis = s.computeOnServer(sv -> Mac.asama() + " lobi=" + Lobi.acik());
			kontrol("vadi baslat: BEKLEME'de lobi acilir, ekran gelir", acilis + " t=" + t, t >= 0 && acilis.equals("BEKLEME lobi=true"));
			c.waitTicks(5);
			c.takeScreenshot(ekranOnEki + "bos");

			// --- Boş yuvaya tıkla: katıl (gerçek tıklama) ---
			boolean tik = tikla("bos:mavi");
			bekle(20, sv -> Takimlar.MAVI.equals(Takimlar.takimi(oyuncu(sv))));
			String takim = s.computeOnServer(sv -> String.valueOf(Takimlar.takimi(oyuncu(sv))));
			kontrol("bos yuvaya tiklayan maviye katilir", takim, tik && takim.equals(Takimlar.MAVI));
			int satir = bekleIstemci(20, () -> c.computeOnClient(mc -> LobiEkrani.durum.satirlar().stream().anyMatch(r -> r.ad().equals(adim) && r.bolum() == LobiPayload.MAVI)));
			kontrol("ekrandaki liste aninda guncellenir (mavi)", satir, satir >= 0);

			// --- İzleyici ol (düğme) ---
			tik = tikla("dugme:izleyici_ol");
			bekle(20, sv -> Takimlar.takimi(oyuncu(sv)) == null);
			takim = s.computeOnServer(sv -> String.valueOf(Takimlar.takimi(oyuncu(sv))));
			kontrol("Izleyici ol takimdan cikarir", takim, tik && takim.equals("null"));

			// --- Op olmayan: bot ekle / doldur / başlat paketleri reddedilir ---
			gonder(LobiIslemPayload.BOT_EKLE, "mavi", 1);
			gonder(LobiIslemPayload.BOT_DOLDUR, "", 1);
			gonder(LobiIslemPayload.BASLAT, "", 0);
			c.waitTicks(5);
			String opsuz = s.computeOnServer(sv -> Botlar.hepsi().size() + " " + Mac.asama() + " " + Lobi.acik());
			String mesaj = c.computeOnClient(mc -> LobiEkrani.durum.mesaj() + " yetkili=" + LobiEkrani.durum.yetkili());
			kontrol("op olmayanin bot ekle/doldur/baslat paketi reddedilir", opsuz + " | " + mesaj,
					opsuz.equals("0 BEKLEME true") && mesaj.contains("yetki_yok") && mesaj.endsWith("yetkili=false"));
			// Tek oyunculu dünyada da yönetici düğmeleri görünmez
			boolean gizli = c.computeOnClient(mc -> !LobiEkrani.alanMerkezleri(mc).containsKey("dugme:baslat"));
			kontrol("op olmayana Baslat dugmesi gorunmez", gizli, gizli);

			// --- Op: Bot doldur 5v5 ---
			s.runOnServer(sv -> sv.getPlayerList().op(oyuncu(sv).nameAndId()));
			bekleIstemci(40, () -> c.computeOnClient(mc -> LobiEkrani.durum.yetkili()));
			c.waitTicks(3);
			tik = tikla("dugme:doldur");
			bekle(40, sv -> Botlar.hepsi().size() == 10);
			String doldu = s.computeOnServer(sv -> sayilar(sv));
			kontrol("Bot doldur iki takimi 5'e tamamlar", doldu, tik && doldu.equals("5/5 bot=10"));

			// --- Dolu takıma katılma reddedilir ---
			gonder(LobiIslemPayload.KATIL, "mavi", 0);
			c.waitTicks(5);
			takim = s.computeOnServer(sv -> String.valueOf(Takimlar.takimi(oyuncu(sv))));
			mesaj = c.computeOnClient(mc -> LobiEkrani.durum.mesaj());
			kontrol("dolu takima katilma reddedilir", takim + " " + mesaj, takim.equals("null") && mesaj.contains("takim_dolu"));

			// --- İzleyici, dolu takımdaki botla yer değiştirir: bot çıkar, oyuncu onun yerine geçer (gerçek tıklama) ---
			bekleIstemci(20, () -> c.computeOnClient(mc -> LobiEkrani.durum.satirlar().size() == 11));
			c.waitTicks(3);
			String maviBot = s.computeOnServer(sv -> bot(sv, Takimlar.MAVI).getScoreboardName());
			tik = tikla("degis:" + maviBot);
			bekle(20, sv -> Takimlar.MAVI.equals(Takimlar.takimi(oyuncu(sv))));
			String yer = s.computeOnServer(sv -> String.valueOf(Takimlar.takimi(oyuncu(sv))) + " " + sayilar(sv) + " " + (sv.getPlayerList().getPlayerByName(maviBot) == null));
			kontrol("izleyici dolu takimdaki botun yerine gecer (bot cikar)", yer, tik && yer.equals("mavi 5/5 bot=9 true"));

			// --- Takımdan takıma: karşı takımdaki botla takas (bot hemen kabul) ---
			String kirmiziBot = s.computeOnServer(sv -> bot(sv, Takimlar.KIRMIZI).getScoreboardName());
			gonder(LobiIslemPayload.DEGIS_ISTE, kirmiziBot, 0);
			c.waitTicks(3);
			String sel = c.computeOnClient(mc -> LobiEkrani.durum.mesaj());
			kontrol("istek seli: 2 sn icinde ikinci istek reddedilir", sel, sel.contains("degis_bekle"));
			c.waitTicks(40);
			gonder(LobiIslemPayload.DEGIS_ISTE, kirmiziBot, 0);
			bekle(20, sv -> Takimlar.KIRMIZI.equals(Takimlar.takimi(oyuncu(sv))));
			yer = s.computeOnServer(sv -> String.valueOf(Takimlar.takimi(oyuncu(sv))) + " " + Takimlar.takimi(sv.getPlayerList().getPlayerByName(kirmiziBot)) + " " + sayilar(sv));
			kontrol("dolu takimlar arasi botla takas", yer, yer.equals("kirmizi mavi 5/5 bot=9"));
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.getInput().setCursorPos(2, 2); // ipucu kutusu görüntüyü örtmesin
			c.waitTicks(2);
			c.takeScreenshot(ekranOnEki + "dolu");

			// --- İnsan hedefe istek: (testte isteyen karşı takımdaki bir bot) ekranda Kabul/Ret ---
			String isteyen = s.computeOnServer(sv -> bot(sv, Takimlar.MAVI).getScoreboardName());
			s.runOnServer(sv -> Lobi.islem(sv.getPlayerList().getPlayerByName(isteyen), new LobiIslemPayload(LobiIslemPayload.DEGIS_ISTE, adim, 0)));
			int gel = bekleIstemci(20, () -> c.computeOnClient(mc -> LobiEkrani.durum.gelenIstek().equals(isteyen)));
			kontrol("insana gelen istek ekranda gorunur", gel, gel >= 0);
			c.waitTicks(3);
			c.getInput().setCursorPos(2, 2); // ipucu kutusu görüntüyü örtmesin
			c.waitTicks(2);
			c.takeScreenshot(ekranOnEki + "istek");
			tik = tikla("dugme:ret");
			c.waitTicks(5);
			String ret = s.computeOnServer(sv -> String.valueOf(Takimlar.takimi(oyuncu(sv))));
			boolean istekYok = c.computeOnClient(mc -> LobiEkrani.durum.gelenIstek().isEmpty());
			kontrol("Ret: yer degismez, istek kalkar", ret, tik && ret.equals("kirmizi") && istekYok);

			c.waitTicks(40); // istek seli sınırı (aynı isteyen)
			s.runOnServer(sv -> Lobi.islem(sv.getPlayerList().getPlayerByName(isteyen), new LobiIslemPayload(LobiIslemPayload.DEGIS_ISTE, adim, 0)));
			bekleIstemci(20, () -> c.computeOnClient(mc -> LobiEkrani.durum.gelenIstek().equals(isteyen)));
			c.waitTicks(3);
			tik = tikla("dugme:kabul");
			bekle(20, sv -> Takimlar.MAVI.equals(Takimlar.takimi(oyuncu(sv))));
			yer = s.computeOnServer(sv -> String.valueOf(Takimlar.takimi(oyuncu(sv))) + " " + Takimlar.takimi(sv.getPlayerList().getPlayerByName(isteyen)) + " " + sayilar(sv));
			kontrol("Kabul: insan ile karsi takimdaki yer degistirir", yer, tik && yer.equals("mavi kirmizi 5/5 bot=9"));

			// Cevapsız istek zaman aşımına uğrar (mcLobiIstekSuresi = 10 sn)
			String isteyen2 = s.computeOnServer(sv -> Botlar.hepsi().stream().filter(b -> Takimlar.KIRMIZI.equals(Takimlar.takimi(b))
					&& !b.getScoreboardName().equals(isteyen)).findFirst().orElseThrow().getScoreboardName()); // az önce istemeyen bir bot
			s.runOnServer(sv -> Lobi.islem(sv.getPlayerList().getPlayerByName(isteyen2), new LobiIslemPayload(LobiIslemPayload.DEGIS_ISTE, adim, 0)));
			bekleIstemci(20, () -> c.computeOnClient(mc -> LobiEkrani.durum.gelenIstek().equals(isteyen2)));
			int dustu = bekleIstemci(260, () -> c.computeOnClient(mc -> LobiEkrani.durum.gelenIstek().isEmpty()));
			takim = s.computeOnServer(sv -> String.valueOf(Takimlar.takimi(oyuncu(sv))));
			kontrol("cevapsiz istek zaman asimina ugrar (yer degismez)", dustu, dustu > 150 && takim.equals("mavi"));

			// --- Yönetici taşıma: adına tıkla, sonra İzleyiciler paneline (bot izleyiciye = çıkar); dolu takıma taşınamaz ---
			tik = tikla("ad:" + isteyen2) && tikla("panel:izleyici");
			bekle(20, sv -> sv.getPlayerList().getPlayerByName(isteyen2) == null);
			String tasi = s.computeOnServer(sv -> sayilar(sv));
			kontrol("tasi: bot izleyicilere = oyundan cikar", tasi, tik && tasi.equals("5/4 bot=8"));
			String tasinan = s.computeOnServer(sv -> bot(sv, Takimlar.MAVI).getScoreboardName());
			gonder(LobiIslemPayload.TASI, tasinan, LobiPayload.KIRMIZI);
			bekle(20, sv -> Takimlar.KIRMIZI.equals(Takimlar.takimi(sv.getPlayerList().getPlayerByName(tasinan))));
			tasi = s.computeOnServer(sv -> sayilar(sv) + " " + Takimlar.takimi(sv.getPlayerList().getPlayerByName(tasinan)));
			kontrol("tasi: bot bos yerli takima", tasi, tasi.equals("4/5 bot=8 kirmizi"));
			gonder(LobiIslemPayload.TASI, adim, LobiPayload.KIRMIZI);
			c.waitTicks(5);
			tasi = s.computeOnServer(sv -> sayilar(sv) + " " + Takimlar.takimi(oyuncu(sv)));
			mesaj = c.computeOnClient(mc -> LobiEkrani.durum.mesaj());
			kontrol("tasi: dolu takima tasinamaz", tasi + " " + mesaj, tasi.equals("4/5 bot=8 mavi") && mesaj.contains("takim_dolu"));

			// --- Esc: "yeniden aç" satırı; /vadi lobi ekranı geri getirir ---
			int once = c.computeOnClient(mc -> LobiEkrani.yenidenAcMesajSayisi);
			c.runOnClient(mc -> mc.gui.screen().onClose());
			c.waitTicks(3);
			int sonra = c.computeOnClient(mc -> LobiEkrani.yenidenAcMesajSayisi);
			kontrol("Esc: sohbete yeniden ac satiri", sonra - once, sonra == once + 1 && c.computeOnClient(mc -> mc.gui.screen() == null));
			s.runCommand("execute as " + adim + " run vadi lobi");
			int geri = bekleIstemci(20, () -> c.computeOnClient(mc -> mc.gui.screen() instanceof LobiEkrani));
			kontrol("/vadi lobi ekrani yeniden acar", geri, geri >= 0);

			// --- İptal: lobi kapanır, ekran kapanır ---
			tik = tikla("dugme:iptal");
			int kapandi = bekleIstemci(20, () -> c.computeOnClient(mc -> !(mc.gui.screen() instanceof LobiEkrani) && !LobiEkrani.durum.acik()));
			boolean lobi = s.computeOnServer(sv -> Lobi.acik());
			kontrol("Lobiyi kapat: lobi ve ekran kapanir", kapandi, tik && kapandi >= 0 && !lobi);
			s.runCommand("execute as " + adim + " run vadi lobi");
			c.waitTicks(5);
			boolean acilmaz = c.computeOnClient(mc -> !(mc.gui.screen() instanceof LobiEkrani));
			kontrol("lobi kapaliyken /vadi lobi ekran acmaz", acilmaz, acilmaz);

			// --- Başlat: SECIM, lobi ekranı kapanır, kadroya seçim ekranı gelir ---
			s.runCommand("vadi baslat");
			bekleIstemci(40, () -> c.computeOnClient(mc -> mc.gui.screen() instanceof LobiEkrani));
			c.waitTicks(3);
			tik = tikla("dugme:baslat");
			bekle(20, sv -> Mac.asama() == Mac.Asama.SECIM);
			int secim = bekleIstemci(20, () -> c.computeOnClient(mc -> mc.gui.screen() instanceof SecimEkrani && !LobiEkrani.durum.acik()));
			String basladi = s.computeOnServer(sv -> Mac.asama() + " lobi=" + Lobi.acik() + " kadro=" + Mac.katilimcilar(sv).size());
			kontrol("Baslat: SECIM, lobi kapanir, secim ekrani gelir", basladi + " t=" + secim, tik && secim >= 0 && basladi.equals("SECIM lobi=false kadro=9"));
			s.runOnServer(Mac::iptal);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			c.waitTicks(5);

			// --- /vadi baslat hemen: lobisiz seçim; açık lobi kendiliğinden kapanır ---
			s.runCommand("vadi baslat");
			bekleIstemci(40, () -> c.computeOnClient(mc -> mc.gui.screen() instanceof LobiEkrani));
			s.runCommand("vadi baslat hemen");
			bekle(20, sv -> Mac.asama() == Mac.Asama.SECIM);
			int lobiKapandi = bekleIstemci(20, () -> c.computeOnClient(mc -> !(mc.gui.screen() instanceof LobiEkrani) && !LobiEkrani.durum.acik()));
			basladi = s.computeOnServer(sv -> Mac.asama() + " lobi=" + Lobi.acik());
			kontrol("vadi baslat hemen: lobisiz SECIM, acik lobi kapanir", basladi + " t=" + lobiKapandi, lobiKapandi >= 0 && basladi.equals("SECIM lobi=false"));
			s.runOnServer(Mac::iptal);
			s.runOnServer(Botlar::temizle);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			c.waitTicks(5);
		}
		bitir("Lobi");
	}

	private static String sayilar(MinecraftServer sv) {
		int mavi = 0, kirmizi = 0;
		for (var p : Mac.takimdakiler(sv)) {
			if (Takimlar.MAVI.equals(Takimlar.takimi(p))) mavi++;
			else kirmizi++;
		}
		return mavi + "/" + kirmizi + " bot=" + Botlar.hepsi().size();
	}

	private static Bot bot(MinecraftServer sv, String takim) {
		List<Bot> l = new ArrayList<>();
		for (Bot b : Botlar.hepsi()) if (takim.equals(Takimlar.takimi(b))) l.add(b);
		return l.getFirst();
	}

	/** İstemciden lobi işlemi paketi (gerçek ağ yolu: PaketSiniri, yetki denetimi). */
	private void gonder(int islem, String hedef, int sayi) {
		c.runOnClient(mc -> ClientPlayNetworking.send(new LobiIslemPayload(islem, hedef, sayi)));
		c.waitTicks(2);
	}

	/** Ekrandaki bir alana (ya da "dugme:..." düğmesine) gerçek fare tıklaması. @return alan bulundu mu */
	private boolean tikla(String alan) {
		Map<String, int[]> m = c.computeOnClient(LobiEkrani::alanMerkezleri);
		int[] n = m.get(alan);
		if (n == null) {
			satir("alan yok: " + alan + " (var: " + m.keySet() + ")");
			return false;
		}
		c.getInput().setCursorPos(n[0], n[1]);
		c.waitTicks(2);
		c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(3);
		return true;
	}

	/** İstemci koşulunu tick tick bekler. @return beklenen tick; gelmediyse -1 */
	private int bekleIstemci(int sinir, java.util.function.BooleanSupplier kosul) {
		for (int i = 0; i <= sinir; i++) {
			if (kosul.getAsBoolean()) return i;
			c.waitTick();
		}
		return -1;
	}
}
