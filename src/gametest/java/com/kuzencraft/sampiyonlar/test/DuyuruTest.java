package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.DuyuruHud;
import com.kuzencraft.sampiyonlar.mac.Duyurular;
import com.kuzencraft.sampiyonlar.network.DuyuruPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Maç duyuruları (LoL duyurucusu): kuklalarla öldürme sayımı (ilk kan, çifte → penta, 10/30 sn pencereleri, seriler,
 * seri kapatma, Ace) ve istemcide üst orta başlık (renk göreli, sıra, ekran görüntüleri).
 */
public class DuyuruTest extends TestTabani {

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
			s.runCommand("effect give @a minecraft:resistance infinite 255 true");
			s.runCommand("execute as @p run sampiyon kukla dusman 5");
			s.runCommand("execute as @p run sampiyon kukla dost 5");
			c.waitTicks(5);

			sayim();
			ekran();

			s.runOnServer(Kukla::temizle);
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Duyuru testleri başarısız: " + hatalar);
	}

	/** Kuklaların kimlikleriyle saf sayım: dost kuklalar (mavi) düşman kuklaları (kırmızı) öldürür. */
	private void sayim() {
		List<UUID> mavi = new ArrayList<>(), kirmizi = new ArrayList<>();
		s.runOnServer(sv -> {
			for (var e : sv.overworld().getAllEntities()) {
				if (e instanceof Kukla k && k.isAlive()) (k.getTeam() != null && Takimlar.MAVI.equals(k.getTeam().getName()) ? mavi : kirmizi).add(k.getUUID());
			}
		});
		kontrol("5 dost + 5 dusman kukla", mavi.size() * 10 + kirmizi.size(), mavi.size() == 5 && kirmizi.size() == 5);
		if (mavi.size() < 5 || kirmizi.size() < 5) return;
		int pencere = s.computeOnServer(sv -> Duyurular.pencere()), penta = s.computeOnServer(sv -> Duyurular.pentaPencere());
		kontrol("coklu pencere 10 sn (200 tick)", pencere, pencere == 200);
		kontrol("penta pencere 30 sn (600 tick)", penta, penta == 600);

		Duyurular.Sayac say = new Duyurular.Sayac();
		UUID a = mavi.get(0);
		// İlk kan + çifte → dörtlü (her biri 10 sn içinde), penta dörtlüden 29.95 sn sonra
		Duyurular.Sonuc r1 = say.oldurme(a, kirmizi.get(0), 0, pencere, penta);
		kontrol("ilk oldurme: ilk kan", r1.coklu(), r1.ilkKan() && r1.coklu() == 1 && r1.seri() == 1);
		kontrol("ilk kan basligi", 0, tur(r1, true).equals(List.of("ilk_kan")));
		Duyurular.Sonuc r2 = say.oldurme(a, kirmizi.get(1), 200, pencere, penta);
		kontrol("10. sn: cifte", r2.coklu(), !r2.ilkKan() && r2.coklu() == 2 && tur(r2, true).equals(List.of("coklu")));
		Duyurular.Sonuc r3 = say.oldurme(a, kirmizi.get(2), 400, pencere, penta);
		kontrol("uclu (seri 3 ama coklu oncelikli)", r3.coklu(), r3.coklu() == 3 && r3.seri() == 3 && tur(r3, true).equals(List.of("coklu")));
		Duyurular.Sonuc r4 = say.oldurme(a, kirmizi.get(3), 600, pencere, penta);
		kontrol("dortlu", r4.coklu(), r4.coklu() == 4);
		Duyurular.Sonuc r5 = say.oldurme(a, kirmizi.get(4), 600 + 599, pencere, penta);
		kontrol("dortluden 29.95 sn sonra penta", r5.coklu(), r5.coklu() == 5 && r5.seri() == 5);
		// Pentadan sonra yeniden 1'den
		Duyurular.Sonuc r6 = say.oldurme(a, kirmizi.get(0), 1200, pencere, penta);
		kontrol("pentadan sonra coklu 1, seri 6 basligi", r6.coklu(), r6.coklu() == 1 && r6.seri() == 6 && tur(r6, true).equals(List.of("seri")));

		// Pencere sınırları: 10 sn + 1 tick sonra çifte yok; dörtlüden 30 sn + 1 tick sonra penta yok
		Duyurular.Sayac s2 = new Duyurular.Sayac();
		UUID b = mavi.get(1);
		s2.oldurme(b, kirmizi.get(0), 0, pencere, penta);
		Duyurular.Sonuc p1 = s2.oldurme(b, kirmizi.get(1), 201, pencere, penta);
		kontrol("10 sn + 1 tick: cifte yok", p1.coklu(), p1.coklu() == 1 && tur(p1, true).equals(List.of("oldurme")));
		s2.oldurme(b, kirmizi.get(2), 300, pencere, penta);
		s2.oldurme(b, kirmizi.get(3), 400, pencere, penta);
		Duyurular.Sonuc p4 = s2.oldurme(b, kirmizi.get(4), 500, pencere, penta);
		kontrol("kopan pencereden sonra yeni dortlu", p4.coklu(), p4.coklu() == 4);
		Duyurular.Sonuc p5 = s2.oldurme(b, kirmizi.get(0), 500 + 601, pencere, penta);
		kontrol("dortluden 30 sn + 1 tick: penta yok", p5.coklu(), p5.coklu() == 1);
		// Dörtlü olmadan 10 sn'yi aşan 3. öldürme pentanın 30 sn'sinden yararlanmaz
		Duyurular.Sayac s3 = new Duyurular.Sayac();
		s3.oldurme(b, kirmizi.get(0), 0, pencere, penta);
		s3.oldurme(b, kirmizi.get(1), 100, pencere, penta);
		Duyurular.Sonuc u = s3.oldurme(b, kirmizi.get(2), 100 + 300, pencere, penta);
		kontrol("ciftenin 15 sn sonrasi: uclu yok", u.coklu(), u.coklu() == 1);

		// Seriler: 3 Seriye başladı → 8+ Destan yazdı (yavaş öldürmeler, çoklu yok); her eşikte seri başlığı
		Duyurular.Sayac s4 = new Duyurular.Sayac();
		UUID d = mavi.get(2);
		List<String> seriBasliklari = new ArrayList<>();
		for (int i = 0; i < 9; i++) {
			Duyurular.Sonuc r = s4.oldurme(d, kirmizi.get(i % 5), i * 1000, pencere, penta);
			seriBasliklari.add(String.join("+", tur(r, true)) + (r.seri() >= 3 ? r.seri() : ""));
		}
		System.out.println("[DUYURU] seri basliklari: " + seriBasliklari);
		kontrol("seri basliklari 3..9", 0, seriBasliklari.equals(List.of("ilk_kan", "oldurme", "seri3", "seri4", "seri5", "seri6", "seri7", "seri8", "seri9")));

		// Seri kapatma: 9 serili kukla düşman tarafından öldürülür → "kapatma"; serisi sıfırlanır
		Duyurular.Sonuc k = s4.oldurme(kirmizi.get(0), d, 20000, pencere, penta);
		kontrol("seri kapatma: kapatilan 9", k.kapatilanSeri(), k.kapatilanSeri() == 9 && tur(k, true).equals(List.of("kapatma")));
		kontrol("kapatilan serisi sifirlandi", s4.seri(d), s4.seri(d) == 0);
		// Seriyi minyon/kule bitirirse (öldüren yok): idam, kapatma yok
		for (int i = 0; i < 3; i++) s4.oldurme(d, kirmizi.get(1), 21000 + i * 1000, pencere, penta);
		Duyurular.Sonuc idam = s4.oldurme(null, d, 30000, pencere, penta);
		kontrol("sampiyon disi olum: idam, kapatma yok", idam.kapatilanSeri(), idam.kapatilanSeri() == 3 && tur(idam, false).equals(List.of("idam")));
		// 2 serili oyuncuyu öldürmek kapatma değil
		s4.oldurme(d, kirmizi.get(2), 31000, pencere, penta);
		s4.oldurme(d, kirmizi.get(3), 32000, pencere, penta);
		Duyurular.Sonuc iki = s4.oldurme(kirmizi.get(4), d, 33000, pencere, penta);
		kontrol("2 serili kurban: kapatma yok", iki.kapatilanSeri(), iki.kapatilanSeri() == 2 && tur(iki, true).equals(List.of("oldurme")));
		// Seri + kapatma birlikte: 3. öldürmesi 3 serili kurbanı
		Duyurular.Sayac s5 = new Duyurular.Sayac();
		UUID e = mavi.get(3), f = kirmizi.get(4);
		for (int i = 0; i < 3; i++) s5.oldurme(f, mavi.get(4), i * 1000, pencere, penta);
		s5.oldurme(e, kirmizi.get(0), 5000, pencere, penta);
		s5.oldurme(e, kirmizi.get(1), 6000, pencere, penta);
		Duyurular.Sonuc sk = s5.oldurme(e, f, 7000, pencere, penta);
		kontrol("seri 3 + kapatma iki baslik", sk.seri(), tur(sk, true).equals(List.of("seri", "kapatma")));

		// Ace: takımın hepsi ölü (en az 2 kişi)
		boolean[] ace = s.computeOnServer(sv -> new boolean[] {Duyurular.ace(5, 5), Duyurular.ace(5, 4), Duyurular.ace(1, 1), Duyurular.ace(2, 2)});
		kontrol("ace 5/5 var, 4/5 yok, 1/1 yok, 2/2 var", 0, ace[0] && !ace[1] && !ace[2] && ace[3]);
	}

	private List<String> tur(Duyurular.Sonuc r, boolean sampiyon) {
		return s.computeOnServer(sv -> Duyurular.turler(r, sampiyon));
	}

	/** İstemci: başlıklar sırayla görünür, renk göreli, ekran görüntüleri. */
	private void ekran() {
		c.runOnClient(mc -> DuyuruHud.sifirla());
		int once = c.computeOnClient(mc -> DuyuruHud.gosterilen);
		s.runOnServer(sv -> Duyurular.sifirla());
		// Mavi takım penta (takımsız bakan için mavi taraf dost)
		s.runOnServer(sv -> Duyurular.gonder(sv, new DuyuruPayload("coklu", Takimlar.MAVI, "Dost", "kasif", "Rakip", "tas_dev", 5, "", 60)));
		c.waitTicks(8);
		String b1 = c.computeOnClient(mc -> DuyuruHud.sonBaslik);
		boolean d1 = c.computeOnClient(mc -> DuyuruHud.sonDost);
		System.out.println("[DUYURU] penta: " + b1 + " / " + c.computeOnClient(mc -> DuyuruHud.sonAlt));
		kontrol("penta basligi gorundu (dost)", 0, b1.contains("PENTA") && d1);
		c.takeScreenshot("duyuru-penta");
		// Sıra: kırmızı kapatma + ace, ardından yapı ve epik; ilki bitmeden diğeri gösterilmez
		s.runOnServer(sv -> {
			Duyurular.gonder(sv, new DuyuruPayload("kapatma", Takimlar.KIRMIZI, "Rakip", "tas_dev", "Dost", "kasif", 5, "", 40));
			Duyurular.gonder(sv, new DuyuruPayload("ace", Takimlar.KIRMIZI, "Rakip", "tas_dev", "", "", 5, "", 40));
			Duyurular.gonder(sv, new DuyuruPayload("yapi", Takimlar.MAVI, "Dost", "kasif", "", "", 0, "inhibitor", 40));
			Duyurular.gonder(sv, new DuyuruPayload("epik", Takimlar.MAVI, "Dost", "kasif", "", "", 0, "baron", 40));
		});
		c.waitTicks(5);
		int bekleyen = c.computeOnClient(mc -> DuyuruHud.bekleyen());
		kontrol("sirada 5 duyuru (penta gosterimde)", bekleyen, bekleyen == 5);
		c.waitTicks(60);
		String b2 = c.computeOnClient(mc -> DuyuruHud.sonBaslik);
		boolean d2 = c.computeOnClient(mc -> DuyuruHud.sonDost);
		kontrol("kapatma (rakip, kirmizi)", 0, !d2 && !b2.isEmpty() && b2.equals(c.computeOnClient(mc -> net.minecraft.client.resources.language.I18n.get("sampiyonlar.duyuru.kapatma"))));
		c.takeScreenshot("duyuru-kapatma");
		c.waitTicks(40);
		kontrol("ace (rakip)", 0, c.computeOnClient(mc -> DuyuruHud.sonBaslik).equals(c.computeOnClient(mc -> net.minecraft.client.resources.language.I18n.get("sampiyonlar.duyuru.ace.rakip"))) && !c.computeOnClient(mc -> DuyuruHud.sonDost));
		c.takeScreenshot("duyuru-ace");
		c.waitTicks(40);
		System.out.println("[DUYURU] yapi: " + c.computeOnClient(mc -> DuyuruHud.sonBaslik));
		kontrol("yapi (inhibitor, dost)", 0, c.computeOnClient(mc -> DuyuruHud.sonBaslik).equals(c.computeOnClient(mc -> net.minecraft.client.resources.language.I18n.get("sampiyonlar.duyuru.yapi.inhib.dost"))));
		c.takeScreenshot("duyuru-yapi");
		c.waitTicks(40);
		System.out.println("[DUYURU] epik: " + c.computeOnClient(mc -> DuyuruHud.sonBaslik));
		// Spiker (Ar-Ge 25 P1): son başlığın satırı oyunun dilinde çaldı; başlıksız spiker anonsu kuyruğa girmez
		String dil = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.Spiker.dil(mc));
		kontrol("spiker satiri (baron, dost)", 0, c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.Spiker.sonSatir).equals(dil + "/baron_dost"));
		s.runOnServer(sv -> Duyurular.spiker(sv, Takimlar.KIRMIZI, "mac_sonu"));
		c.waitTicks(5);
		kontrol("spiker mac sonu (rakip kazandi -> bozgun, baslik yok)", 0,
				c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.Spiker.sonSatir).equals(dil + "/bozgun") && c.computeOnClient(mc -> DuyuruHud.sonBaslik).equals(
						c.computeOnClient(mc -> net.minecraft.client.resources.language.I18n.get("sampiyonlar.duyuru.epik.baron.dost"))));
		// Her spiker satırının sounds.json olayı ve .ogg dosyası (iki dil, 41'er satır)
		List<String> eksik = c.computeOnClient(mc -> {
			List<String> l = new ArrayList<>();
			var dosyalar = mc.getResourceManager().listResources("sounds/spiker", r -> r.getPath().endsWith(".ogg")).keySet();
			if (dosyalar.size() != 82) l.add("dosya sayisi " + dosyalar.size());
			for (var r : dosyalar) {
				String yol = r.getPath().substring("sounds/".length(), r.getPath().length() - 4).replace('/', '.');
				if (mc.getSoundManager().getSoundEvent(net.minecraft.resources.Identifier.fromNamespaceAndPath(r.getNamespace(), yol)) == null) l.add(yol);
			}
			return l;
		});
		kontrol("spiker 82 ses dosyasi + sounds.json (eksik " + eksik + ")", eksik.size(), eksik.isEmpty());
		c.takeScreenshot("duyuru-epik");
		c.waitTicks(45);
		int sonra = c.computeOnClient(mc -> DuyuruHud.gosterilen);
		kontrol("5 duyuru gosterildi, kuyruk bos", sonra - once, sonra - once == 5 && c.computeOnClient(mc -> DuyuruHud.bekleyen()) == 0);

		// Sunucu kancası: maç dışında oyuncu kendiliğinden ölürse → idam başlığı (ace yok: takımı yok)
		s.runOnServer(sv -> Duyurular.olum(sv, oyuncu(sv), null));
		c.waitTicks(5);
		List<String> son = s.computeOnServer(sv -> new ArrayList<>(Duyurular.SON));
		kontrol("olum kancasi: idam", son.size(), son.getLast().equals("idam") && !son.contains("ace"));
		kontrol("istemci idam basligi", 0, c.computeOnClient(mc -> DuyuruHud.sonBaslik).equals(
				c.computeOnClient(mc -> net.minecraft.client.resources.language.I18n.get("sampiyonlar.duyuru.idam.ben"))));
		c.takeScreenshot("duyuru-idam");
		c.runOnClient(mc -> DuyuruHud.sifirla());
	}
}
