package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.MinimapHud;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.EkGorus;
import com.kuzencraft.sampiyonlar.mac.Gozetleme;
import com.kuzencraft.sampiyonlar.mac.HizYolu;
import com.kuzencraft.sampiyonlar.mac.KampBilgisi;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.KampPayload;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.phys.Vec3;

/**
 * Haritanın imza mekanikleri (Ar-Ge 21 §14), düz dünyada elle tanımlı bir gözetleme noktası ve orta koridor şeridiyle.
 * Gözetleme: açılıştan önce alınamaz, 4 sn'de alınır, görüş ve minimap bilgisi yalnız sahip takıma gider, rakip dairedeyken
 * ilerleme durur, rakip alınca eski sahip öğrenir, savaştaki şampiyon ilerletemez, süre dolunca tarafsız. Hız yolu: kendi
 * şeridinde hız, rakibin şeridinde yok, şeritten çıkınca kalan etki, savaşta anında düşer. Maç sonu ve yeni maç sıfırlar.
 * Sayıları olmayan sette (LoL kopyası) ikisi de kapalı kalır.
 */
public class ImzaTest extends TestTabani {
	private static final double GX = 30.5, GZ = 60.5;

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
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(0.5, -60, 120.5, 180);
				n.gozetleme = new ArrayList<>(List.of(new VadiNoktalari.Us(GX, -60, GZ, 0)));
				// Orta koridor nexustan nexusa düz (z 12.5 → 108.5): mavi şerit z 22.5..42.5, kırmızı şerit z 78.5..98.5
				n.hizYolu = new ArrayList<>(List.of(new VadiNoktalari.Serit("orta", 10, 30, 5)));
				VadiNoktalari.kaydet(sv, n);
			});
			macBaslat();
			boolean veriVar = LolVeri.imza("gozetleme") != null && LolVeri.imza("hizYolu") != null;
			if (!veriVar) {
				// LoL kopyası: sette sayı yok → yuva tanımlı olsa da iki mekanik kapalı
				Mac.oyunSuresiAyarla(100 * 20);
				s.runCommand("tp @p " + GX + " -60 " + GZ);
				c.waitTicks(100);
				boolean kapali = s.computeOnServer(sv -> !Gozetleme.acik() && !HizYolu.acik() && EkGorus.kaynaklar(sv, Takimlar.MAVI).isEmpty());
				kontrol("sayisi olmayan sette gozetleme ve hiz yolu kapali", kapali ? 1 : 0, kapali);
				bitirMac();
				bitir("Imza testi");
				return;
			}
			var gv = LolVeri.imza("gozetleme");
			int acilis = (int) (gv.get("acilis").getAsDouble() * 20), gereken = (int) (gv.get("eleGecirme").getAsDouble() * 20);
			double gorus = gv.get("gorusBlok").getAsDouble();
			var hv = LolVeri.imza("hizYolu");
			double hiz = hv.get("hiz").getAsDouble();
			int kalan = (int) (hv.get("kalan").getAsDouble() * 20), savasYok = (int) (hv.get("savasYok").getAsDouble() * 20);

			int[] kur = s.computeOnServer(sv -> new int[] {Gozetleme.noktalar().size(), HizYolu.parcalar().size()});
			kontrol("1 gozetleme noktasi, 2 hiz seridi (takim basina bir)", kur[0] + "/" + kur[1], kur[0] == 1 && kur[1] == 2);

			// --- Açılıştan önce alınamaz ---
			s.runCommand("tp @p " + GX + " -60 " + GZ + " 180 20");
			c.waitTicks(gereken + 20);
			String erken = s.computeOnServer(sv -> String.valueOf(nokta().sahip()) + "/" + nokta().ilerleme());
			kontrol("acilistan once alinmaz", erken, erken.equals("null/0"));
			c.takeScreenshot("imza-fener-kapali");

			// --- Ele geçirme: 4 sn ---
			Mac.oyunSuresiAyarla(acilis);
			c.waitTicks(gereken / 2);
			c.takeScreenshot("imza-fener-ilerleme");
			int sure = bekle(gereken, sv -> Takimlar.MAVI.equals(nokta().sahip()));
			kontrol("tek basina " + gereken + " tick'te alinir", sure + gereken / 2, sure >= 0 && sure + gereken / 2 >= gereken - 6);
			c.waitTicks(25);
			c.takeScreenshot("imza-fener-alindi");

			// --- Görüş ve bilgi yalnız sahip takıma ---
			double[] g = s.computeOnServer(sv -> {
				double r = 0;
				for (var k : EkGorus.kaynaklar(sv, Takimlar.MAVI)) r = Math.max(r, k.yaricap());
				return new double[] {r, EkGorus.kaynaklar(sv, Takimlar.KIRMIZI).size()};
			});
			kontrol("sahibe " + gorus + " blok gorus kaynagi, rakibe yok", g[0], g[0] == gorus && g[1] == 0);
			s.runCommand("tp @p 0.5 -60 0.5");
			c.waitTicks(15);
			int[] kuklalar = s.computeOnServer(sv -> new int[] {
					Kukla.koy(sv.overworld(), new Vec3(GX + 12, -60, GZ), 180, Takimlar.KIRMIZI, false).getId(),
					Kukla.koy(sv.overworld(), new Vec3(GX - 12, -60, GZ), 180, Takimlar.MAVI, true).getId()});
			c.waitTicks(15);
			boolean[] gor = s.computeOnServer(sv -> new boolean[] {
					Sis.goruyor(sv, Takimlar.MAVI, kuklaVarlik(sv, kuklalar[0])), Sis.goruyor(sv, Takimlar.KIRMIZI, kuklaVarlik(sv, kuklalar[1]))});
			kontrol("sahip takim fenerin yanindaki rakibi gorur (oyuncu uste)", gor[0] ? 1 : 0, gor[0]);
			kontrol("rakip takim fenerden gormez", gor[1] ? 1 : 0, !gor[1]);
			String bilgi = s.computeOnServer(sv -> son(KampBilgisi.liste(Takimlar.MAVI)) + "/" + son(KampBilgisi.liste(Takimlar.KIRMIZI))
					+ "/" + nokta().bilinen(Takimlar.KIRMIZI));
			kontrol("minimap: sahibe dost, gormeyen rakibe tarafsiz", bilgi,
					bilgi.equals(KampPayload.GOZETLEME_DOST + "/" + KampPayload.GOZETLEME + "/null"));
			c.waitTicks(15);
			int istemci = c.computeOnClient(mc -> son(MinimapHud.kamplar().kamplar()));
			kontrol("istemcide fener dost isaretli", istemci, istemci == KampPayload.GOZETLEME_DOST);
			temizle();

			// --- Rakip alır: eski sahip öğrenir, görüş el değiştirir ---
			int rakip = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), new Vec3(GX, -60, GZ), 180, Takimlar.KIRMIZI, false).getId());
			int rs = bekle(gereken + 20, sv -> Takimlar.KIRMIZI.equals(nokta().sahip()));
			double[] el = s.computeOnServer(sv -> new double[] {EkGorus.kaynaklar(sv, Takimlar.MAVI).size(), EkGorus.kaynaklar(sv, Takimlar.KIRMIZI).size(),
					Takimlar.KIRMIZI.equals(nokta().bilinen(Takimlar.MAVI)) ? 1 : 0});
			kontrol("rakip sampiyon (kukla) feneri alir", rs, rs >= gereken - 10);
			kontrol("gorus rakibe gecer, eski sahip kaybi bilir", el[0] + "/" + el[1] + "/" + el[2], el[0] == 0 && el[1] == 1 && el[2] == 1);

			// --- Çekişme: rakip dairedeyken ilerleme durur ---
			s.runCommand("tp @p " + (GX + 1.5) + " -60 " + GZ + " 90 20");
			c.waitTicks(gereken + 20);
			String cek = s.computeOnServer(sv -> nokta().cekisme() + "/" + nokta().ilerleme() + "/" + nokta().sahip());
			kontrol("rakip dairedeyken ilerleme yok", cek, cek.equals("true/0/" + Takimlar.KIRMIZI));
			c.takeScreenshot("imza-fener-cekisme");

			// --- Savaş keser: rakibe vuran 2 sn ilerletemez; sonra geri alır ---
			s.runOnServer(sv -> {
				Hasar.ver(oyuncu(sv), kuklaVarlik(sv, rakip), 20, Hasar.Tur.FIZIKSEL, true);
				kuklaVarlik(sv, rakip).teleportTo(GX + 8, -60, GZ); // daire boşaldı, ama oyuncu savaşta
			});
			c.waitTicks(20);
			int savasta = s.computeOnServer(sv -> nokta().ilerleme());
			kontrol("savastaki sampiyon ilerletemez", savasta, savasta == 0);
			int geri = bekle(gereken + 60, sv -> Takimlar.MAVI.equals(nokta().sahip()));
			kontrol("savas bitince geri alir", geri, geri >= gereken - 10);
			temizle();

			// --- Süre dolunca tarafsız ---
			s.runCommand("tp @p 0.5 -60 0.5");
			c.waitTicks(5);
			s.runOnServer(sv -> Mac.oyunSuresiAyarla(nokta().bitis() - 6));
			c.waitTicks(15);
			String sondu = s.computeOnServer(sv -> nokta().sahip() + "/" + EkGorus.kaynaklar(sv, Takimlar.MAVI).size() + "/" + son(KampBilgisi.liste(Takimlar.MAVI)));
			kontrol("sure dolunca tarafsiz, gorus biter", sondu, sondu.equals("null/0/" + KampPayload.GOZETLEME));

			// --- Hız yolu: kendi şeridinde hız ---
			double taban = s.computeOnServer(sv -> st(sv).bonus("hareket"));
			double tabanHiz = s.computeOnServer(sv -> st(sv).hareketHizi());
			s.runCommand("tp @p 0.5 -60 30.5 0 10");
			c.waitTicks(12);
			double[] yol = s.computeOnServer(sv -> new double[] {st(sv).bonus("hareket") - taban, st(sv).hareketHizi() / tabanHiz});
			kontrol("kendi seridinde +" + hiz + " hareket", yol[0], Math.abs(yol[0] - hiz) < 1.0E-6 && Math.abs(yol[1] - (1 + hiz + taban) / (1 + taban)) < 0.01);
			c.takeScreenshot("imza-yol");
			// Şeritten çıkınca etki "kalan" kadar sürer
			s.runCommand("tp @p 20.5 -60 30.5");
			c.waitTicks(kalan - 15);
			double surer = s.computeOnServer(sv -> st(sv).bonus("hareket") - taban);
			c.waitTicks(30);
			double biter = s.computeOnServer(sv -> st(sv).bonus("hareket") - taban);
			kontrol("seritten cikinca etki " + kalan + " tick surer, sonra biter", surer + "/" + biter, Math.abs(surer - hiz) < 1.0E-6 && Math.abs(biter) < 1.0E-6);
			// Rakibin şeridi hızlandırmaz
			s.runCommand("tp @p 0.5 -60 88.5");
			c.waitTicks(12);
			double[] rakipSerit = s.computeOnServer(sv -> new double[] {st(sv).bonus("hareket") - taban,
					HizYolu.ustunde(Takimlar.KIRMIZI, 0.5, 88.5) ? 1 : 0, HizYolu.ustunde(Takimlar.MAVI, 0.5, 88.5) ? 1 : 0,
					HizYolu.ustunde(Takimlar.MAVI, 3.5, 30.5) ? 1 : 0, HizYolu.ustunde(Takimlar.MAVI, 0.5, 44.5) ? 1 : 0});
			kontrol("rakibin seridi hizlandirmaz", rakipSerit[0], Math.abs(rakipSerit[0]) < 1.0E-6 && rakipSerit[1] == 1 && rakipSerit[2] == 0);
			kontrol("serit siniri: 2.5 blok yari genislik, uclar", rakipSerit[3] + "/" + rakipSerit[4], rakipSerit[3] == 0 && rakipSerit[4] == 1);
			// Savaşta anında düşer, savaş bitince geri gelir
			s.runCommand("tp @p 0.5 -60 30.5 0 10");
			c.waitTicks(12);
			int hedef = kukla(0, 4);
			c.waitTicks(3);
			s.runOnServer(sv -> Hasar.ver(oyuncu(sv), kuklaVarlik(sv, hedef), 20, Hasar.Tur.FIZIKSEL, true));
			c.waitTicks(8);
			double savasHiz = s.computeOnServer(sv -> st(sv).bonus("hareket") - taban);
			kontrol("savasa girince hiz aninda duser", savasHiz, Math.abs(savasHiz) < 1.0E-6);
			temizle();
			c.waitTicks(savasYok + 10);
			double donus = s.computeOnServer(sv -> st(sv).bonus("hareket") - taban);
			kontrol("savas bitince (" + savasYok + " tick) yeniden hizlanir", donus, Math.abs(donus - hiz) < 1.0E-6);

			// --- Maç sonu ve yeni maç sıfırlar ---
			s.runCommand("tp @p " + GX + " -60 " + GZ);
			int al = bekle(gereken + 20, sv -> Takimlar.MAVI.equals(nokta().sahip()));
			kontrol("mac sonu oncesi fener mavide", al, al >= 0);
			s.runOnServer(Mac::iptal);
			c.waitTicks(10);
			boolean bos = s.computeOnServer(sv -> !Gozetleme.acik() && !HizYolu.acik() && EkGorus.kaynaklar(sv, Takimlar.MAVI).isEmpty());
			int istemciKamp = c.computeOnClient(mc -> MinimapHud.kamplar().kamplar().size());
			kontrol("mac sonu: noktalar, seritler, gorus ve istemci isareti kalkti", bos + "/" + istemciKamp, bos && istemciKamp == 0);
			s.runCommand("tp @p 0.5 -60 0.5");
			macBaslat();
			String yeni = s.computeOnServer(sv -> Gozetleme.noktalar().size() + "/" + nokta().sahip() + "/" + nokta().ilerleme() + "/" + HizYolu.parcalar().size());
			kontrol("yeni mac: fener tarafsiz, seritler yeniden kurulu", yeni, yeni.equals("1/null/0/2"));
			bitirMac();
		}
		bitir("Imza testi");
	}

	private void macBaslat() {
		s.runCommand("execute as @p run vadi katil mavi");
		s.computeOnServer(Mac::baslat);
		c.waitTicks(5);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
		int t = bekle(200, sv -> Mac.asama() == Mac.Asama.OYUN);
		kontrol("mac basladi", t, t >= 0);
		c.waitTicks(5);
	}

	private void bitirMac() {
		s.runOnServer(Mac::iptal);
		c.waitTicks(5);
		Minyonlar.dalgalarKapali = false;
		Dukkan.pasifAltinKapali = false;
		s.runCommand("execute as @p run vadi ayril");
		s.runCommand("gamemode creative @p");
	}

	private static Gozetleme.Nokta nokta() {
		return Gozetleme.noktalar().get(0);
	}

	/** Listenin son kaydının türü (gözetleme noktaları listenin sonunda); boşsa -1. */
	private static int son(List<KampPayload.Kamp> l) {
		return l.isEmpty() ? -1 : l.getLast().tur();
	}
}
