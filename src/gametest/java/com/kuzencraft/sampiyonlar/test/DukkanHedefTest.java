package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.client.DukkanEkrani;
import com.kuzencraft.sampiyonlar.client.EsyaHud;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.DukkanKurali;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.Karisimlar;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Dükkân G4 (21 Kasım geri bildirimi): hedef eşya (sağ çift tık seçer, sıradaki parça tarif sırasıyla ve parası yetene göre,
 * düğme ve H tuşu alır, tamamlanınca kalkar, HUD simgesi), tarif ağacında parçaya sağ tık görünümü değiştirmez (Haşmetli
 * Hydra → Tiamat), tarif tikleri eldeki parça sayısı kadar (Çelikyürek: iki Dev Kemeri), karışımlar (Elixir: 9. seviye, 5 sn
 * alım kilidi, tek karışım, statlar, Büyücülük'ün gerçek hasarı, Hiddet'in iyileşmesi).
 */
public class DukkanHedefTest extends TestTabani {
	private static final int SOL = InputConstants.MOUSE_BUTTON_LEFT, SAG = InputConstants.MOUSE_BUTTON_RIGHT;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -45);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 135);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kilic_ustasi"));
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			s.runCommand("tp @p 0.5 -60 0.5 0 10"); // fıskiye: alışveriş
			c.waitTicks(3);
			c.runOnClient(mc -> DukkanEkrani.varsayilan());

			kurallar();
			tarifTikleri();
			panelSagTik();
			hedefEkranda();
			karisimlar();

			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			String hedef = s.computeOnServer(sv -> Dukkan.hedef(oyuncu(sv)));
			kontrol("mac sonu: hedef kalkti", hedef, hedef.isEmpty());
			temizle();
			Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Dükkân hedef/karışım testleri başarısız: " + hatalar);
	}

	private static Mac.Istatistik ist(MinecraftServer sv) {
		return Mac.istatistik(oyuncu(sv));
	}

	private void kur(int altin, String... ids) {
		s.runOnServer(sv -> {
			Mac.Istatistik x = ist(sv);
			for (int i = 0; i < 6; i++) {
				x.esyalar.set(i, i < ids.length ? ids[i] : "");
				x.adetler[i] = i < ids.length && !ids[i].isEmpty() ? 1 : 0;
			}
			x.altin = altin;
			Dukkan.statlariUygula(oyuncu(sv));
			Dukkan.gecmisiSil(oyuncu(sv));
			Dukkan.gonder(oyuncu(sv));
		});
		c.waitTicks(4);
	}

	private int altin() {
		return s.computeOnServer(sv -> ist(sv).altin);
	}

	private List<String> esyalar() {
		return s.computeOnServer(sv -> new ArrayList<>(ist(sv).esyalar.subList(0, 6)));
	}

	private void dukkaniAc() {
		c.runOnClient(mc -> mc.gui.setScreen(null));
		c.waitTicks(2);
		c.getInput().pressKey(o -> SampiyonlarClient.DUKKAN_TUSU);
		c.waitTicks(4);
	}

	private void tikla(int[] k, int tus) {
		c.getInput().setCursorPos(k[0], k[1]);
		c.waitTicks(1);
		c.getInput().pressMouse(tus);
	}

	/** Saf kurallar: sıradaki parça (tarif sırası, para, iç içe), tarif düğümleri. */
	private void kurallar() {
		List<String> bos = Arrays.asList("", "", "", "", "", "");
		String[] r = s.computeOnServer(sv -> new String[] {
				DukkanKurali.siradakiParca("titan_baltasi", bos, 5000, x -> true), // parası yetiyor: kendisi
				DukkanKurali.siradakiParca("titan_baltasi", bos, 1300, x -> true), // ilk parça: Tiamat (1200)
				DukkanKurali.siradakiParca("titan_baltasi", Arrays.asList("hilal_baltasi", "", "", "", "", ""), 1000, x -> true), // Tiamat var: sıradaki
				DukkanKurali.siradakiParca("titan_baltasi", bos, 100, x -> true),
				DukkanKurali.siradakiParca("dev_kalbi", Arrays.asList("dev_kemer", "kristal_bileklik", "", "", "", ""), 900, x -> true), // ikinci Dev Kemeri
		});
		String tiamatAlt = s.computeOnServer(sv -> DukkanKurali.parcalari("hilal_baltasi").get(0));
		String r2b = s.computeOnServer(sv -> DukkanKurali.siradakiParca("titan_baltasi", bos, 1100, x -> true));
		satir("siradaki: " + Arrays.toString(r) + " 1100 altin: " + r2b);
		kontrol("siradaki: parasi yetiyorsa hedefin kendisi", r[0], "titan_baltasi".equals(r[0]));
		kontrol("siradaki: ilk eksik parca (Tiamat)", r[1], "hilal_baltasi".equals(r[1]));
		kontrol("siradaki: Tiamat yetmiyorsa onun ilk parcasi", r2b, tiamatAlt.equals(r2b) || DukkanKurali.parcalari("hilal_baltasi").contains(r2b));
		kontrol("siradaki: Tiamat eldeyse sonraki parca (Tunelci/Dev Kemeri)", r[2], r[2] != null && !"hilal_baltasi".equals(r[2]));
		kontrol("siradaki: hicbirine para yetmiyor = null", String.valueOf(r[3]), r[3] == null);
		kontrol("siradaki: Celikyurek'te Dev Kemeri + Kristal Bileklik varken ikinci Dev Kemeri", r[4], "dev_kemer".equals(r[4]));
		Set<String> d1 = s.computeOnServer(sv -> DukkanKurali.sahipDugumler("dev_kalbi", Arrays.asList("dev_kemer", "", "", "", "", "")));
		Set<String> d2 = s.computeOnServer(sv -> DukkanKurali.sahipDugumler("dev_kalbi", Arrays.asList("dev_kemer", "dev_kemer", "", "", "", "")));
		kontrol("tarif dugumleri: bir Dev Kemeri = yalniz ilk parca " + d1, d1.size(), d1.equals(Set.of("0")));
		kontrol("tarif dugumleri: iki Dev Kemeri = iki parca " + d2, d2.size(), d2.equals(Set.of("0", "2")));
	}

	/** Madde 13: panelde tik eldeki parça sayısı kadar. */
	private void tarifTikleri() {
		kur(100, "dev_kemer");
		dukkaniAc();
		c.runOnClient(mc -> DukkanEkrani.sekmeSec(mc, DukkanEkrani.TUM));
		c.waitTicks(2);
		tikla(c.computeOnClient(mc -> DukkanEkrani.konum(mc, "dev_kalbi")), SOL);
		c.waitTicks(6);
		List<String> tikli = c.computeOnClient(mc -> {
			List<String> l = new ArrayList<>();
			int[] k = new int[2];
			for (int i : DukkanEkrani.panelTikleri(mc)) l.add(DukkanEkrani.panelSimgesi(mc, i, k));
			return l;
		});
		long kemer = tikli.stream().filter("dev_kemer"::equals).count();
		kontrol("Celikyurek: elde bir Dev Kemeri, agacta tek tik " + tikli, kemer, kemer == 1);
		c.takeScreenshot("dukkan-celikyurek-tik");
	}

	/** Madde 10: Haşmetli Hydra seçiliyken ağaçtaki Tiamat'a sağ tık alır, görünüm Hydra'da kalır. */
	private void panelSagTik() {
		kur(5000);
		dukkaniAc();
		tikla(c.computeOnClient(mc -> DukkanEkrani.konum(mc, "titan_baltasi")), SOL);
		c.waitTicks(6);
		int[] tiamat = c.computeOnClient(mc -> {
			int[] k = new int[2];
			for (int i = 0; i < DukkanEkrani.panelSimgeSayisi(mc); i++) {
				if ("hilal_baltasi".equals(DukkanEkrani.panelSimgesi(mc, i, k)) && i > 0) return k.clone();
			}
			return new int[] {-1, -1};
		});
		int a0 = altin();
		tikla(tiamat, SAG);
		c.waitTicks(14); // sağ tık satın alması çift tık süresi kadar bekler
		String sec = c.computeOnClient(DukkanEkrani::secili);
		kontrol("agacta Tiamat'a sag tik: alindi (1200)", a0 - altin(), a0 - altin() == 1200 && esyalar().contains("hilal_baltasi"));
		kontrol("agacta Tiamat'a sag tik: gorunum Hasmetli Hydra'da kaldi", sec, "titan_baltasi".equals(sec));
	}

	/** Madde 11: sağ çift tık hedef, düğme, H tuşu, tamamlanınca kalkar, HUD simgesi. */
	private void hedefEkranda() {
		kur(1300);
		dukkaniAc();
		int[] k = c.computeOnClient(mc -> DukkanEkrani.konum(mc, "titan_baltasi"));
		c.getInput().setCursorPos(k[0], k[1]);
		c.waitTicks(1);
		int a0 = altin();
		c.getInput().pressMouse(SAG);
		c.getInput().pressMouse(SAG);
		c.waitTicks(14);
		String hedef = s.computeOnServer(sv -> Dukkan.hedef(oyuncu(sv)));
		String istemci = c.computeOnClient(mc -> EsyaHud.durum.hedef());
		kontrol("sag cift tik: hedef secildi, satin alinmadi", hedef + "/" + istemci, "titan_baltasi".equals(hedef) && hedef.equals(istemci) && altin() == a0);
		int[] dugme = c.computeOnClient(DukkanEkrani::hedefDugmesi);
		String sira = c.computeOnClient(DukkanEkrani::siradakiParca);
		kontrol("hedef dugmesi var, sira Tiamat", sira, dugme[0] > 0 && "hilal_baltasi".equals(sira));
		c.getInput().setCursorPos(dugme[0], dugme[1]);
		c.waitTicks(3);
		c.takeScreenshot("dukkan-hedef");
		c.getInput().pressMouse(SOL);
		c.waitTicks(8);
		kontrol("hedef dugmesi: Tiamat alindi", a0 - altin(), a0 - altin() == 1200 && esyalar().contains("hilal_baltasi"));
		// Dükkân kapalı, üste: H tuşu sıradakini alır
		s.runOnServer(sv -> {
			ist(sv).altin = 5000;
			Dukkan.gonder(oyuncu(sv));
		});
		c.runOnClient(mc -> mc.gui.setScreen(null));
		c.waitTicks(4);
		c.takeScreenshot("hud-hedef");
		int a1 = altin();
		int beklenen = s.computeOnServer(sv -> Dukkan.fiyat("titan_baltasi", ist(sv).esyalar.subList(0, 6)));
		c.getInput().pressKey(o -> SampiyonlarClient.HEDEF_TUSU);
		c.waitTicks(8);
		String kalan = s.computeOnServer(sv -> Dukkan.hedef(oyuncu(sv)));
		kontrol("H tusu: parasi yeten hedefin kendisi alindi (" + beklenen + ")", a1 - altin(), a1 - altin() == beklenen && esyalar().contains("titan_baltasi"));
		kontrol("hedef tamamlaninca kalkti", kalan, kalan.isEmpty() && c.computeOnClient(mc -> EsyaHud.durum.hedef()).isEmpty());
		// Fıskiye dışında H almaz
		s.runOnServer(sv -> Dukkan.hedefSec(oyuncu(sv), "dev_kalbi"));
		s.runCommand("tp @p 25.5 -60 25.5 0 10");
		c.waitTicks(15);
		int a2 = altin();
		c.getInput().pressKey(o -> SampiyonlarClient.HEDEF_TUSU);
		c.waitTicks(8);
		kontrol("fiskiye disinda H almaz", a2 - altin(), a2 == altin());
		s.runCommand("tp @p 0.5 -60 0.5 0 10");
		c.waitTicks(15);
		// Hedef olamayan: dönüşüm eşyası
		String hata = s.computeOnServer(sv -> Dukkan.hedefSec(oyuncu(sv), "uyanmis_mana_kilici"));
		kontrol("donusum esyasi hedef olamaz", String.valueOf(hata), hata != null);
		// Aynı eşyaya yeniden: kaldırır
		s.runOnServer(sv -> Dukkan.hedefSec(oyuncu(sv), "dev_kalbi"));
		kontrol("ayni hedef yeniden: kalkar", s.computeOnServer(sv -> Dukkan.hedef(oyuncu(sv))), s.computeOnServer(sv -> Dukkan.hedef(oyuncu(sv))).isEmpty());
		s.runOnServer(sv -> Dukkan.hedefSec(oyuncu(sv), "dev_kalbi")); // maç sonunda silinmeli
	}

	/** Madde 12: karışımlar. */
	private void karisimlar() {
		kur(3000);
		s.runOnServer(sv -> st(sv).seviye = 1);
		String erken = s.computeOnServer(sv -> Dukkan.satinAl(oyuncu(sv), "buyu_karisimi"));
		kontrol("karisim: 9. seviyeden once alinmaz", String.valueOf(erken), erken != null && altin() == 3000);
		s.runOnServer(sv -> st(sv).seviye = 9);
		String[] h = s.computeOnServer(sv -> new String[] {Dukkan.satinAl(oyuncu(sv), "saglamlik_karisimi"), Dukkan.satinAl(oyuncu(sv), "hiddet_karisimi")});
		kontrol("karisim: 9. seviyede alinir (500), hemen ikincisi 5 sn kilitli", h[0] + "/" + h[1], h[0] == null && h[1] != null && altin() == 2500);
		s.runOnServer(sv -> Karisimlar.alimKilidiniSil(oyuncu(sv)));
		String h3 = s.computeOnServer(sv -> Dukkan.satinAl(oyuncu(sv), "hiddet_karisimi"));
		kontrol("karisim: kilit gecince ikincisi alinir", String.valueOf(h3), h3 == null && altin() == 2000);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			double boy0 = p.getAttributeValue(Attributes.SCALE);
			Dukkan.kullan(p, ist(sv).esyalar.indexOf("saglamlik_karisimi"));
			double can = st(sv).kalici("can", "karisim"), boy = p.getAttributeValue(Attributes.SCALE);
			Dukkan.kullan(p, ist(sv).esyalar.indexOf("hiddet_karisimi"));
			return new double[] {can, boy / boy0, st(sv).kalici("can", "karisim"), st(sv).kalici("ad", "karisim"), Karisimlar.kalan(p),
					ist(sv).esyalar.contains("saglamlik_karisimi") ? 1 : 0};
		});
		satir("karisim: " + Arrays.toString(r));
		kontrol("Saglamlik: +300 can, %15 buyume, esya tuketildi", r[0], r[0] == 300 && Math.abs(r[1] - 1.15) < 0.01 && r[5] == 0);
		kontrol("Hiddet yerini aldi: can bonusu kalkti, +30 SG, 180 sn", r[3], r[2] == 0 && r[3] == 30 && Math.abs(r[4] - 3600) < 5);
		// Hiddet: şampiyona fiziksel hasarın %12'si kadar iyileşme
		int kukla = kukla(0, 3);
		float[] iy = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			p.setHealth(p.getMaxHealth() / 2);
			float once = p.getHealth();
			Karisimlar.hasarVerildi(p, kuklaVarlik(sv, kukla), 10F, Hasar.Tur.FIZIKSEL, false);
			float fark1 = p.getHealth() - once;
			once = p.getHealth();
			Karisimlar.hasarVerildi(p, kuklaVarlik(sv, kukla), 10F, Hasar.Tur.BUYU, false);
			return new float[] {fark1, p.getHealth() - once};
		});
		kontrol("Hiddet: fiziksel hasarda iyilesir, buyu hasarinda degil", iy[0], iy[0] > 0 && iy[1] == 0);
		// Büyücülük: 25 gerçek hasar, aynı şampiyona 5 sn'de bir
		String b = s.computeOnServer(sv -> {
			Karisimlar.alimKilidiniSil(oyuncu(sv));
			return Dukkan.satinAl(oyuncu(sv), "buyu_karisimi");
		});
		float[] bh = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Dukkan.kullan(p, ist(sv).esyalar.indexOf("buyu_karisimi"));
			float k0 = kayip(sv, kukla);
			Karisimlar.hasarVerildi(p, kuklaVarlik(sv, kukla), 10F, Hasar.Tur.BUYU, false);
			float k1 = kayip(sv, kukla);
			Karisimlar.hasarVerildi(p, kuklaVarlik(sv, kukla), 10F, Hasar.Tur.BUYU, false);
			return new float[] {k1 - k0, kayip(sv, kukla) - k1, (float) st(sv).kalici("ap", "karisim"), (float) st(sv).kalici("ad", "karisim")};
		});
		satir("buyuculuk: " + Arrays.toString(bh) + " alim=" + b);
		kontrol("Buyuculuk: +50 YG (Hiddet'in SG'si kalkti), ilk vurusta gercek hasar, 5 sn icinde ikincisi yok", bh[0],
				b == null && bh[2] == 50 && bh[3] == 0 && bh[0] > 0 && bh[1] == 0);
		temizle();
		s.runOnServer(sv -> st(sv).seviye = 1);
	}
}
