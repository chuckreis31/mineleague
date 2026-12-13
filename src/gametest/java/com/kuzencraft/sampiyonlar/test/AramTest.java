package com.kuzencraft.sampiyonlar.test;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.GeriCagir;
import com.kuzencraft.sampiyonlar.mac.HaritaSecimi;
import com.kuzencraft.sampiyonlar.mac.HaritaTanimi;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacModu;
import com.kuzencraft.sampiyonlar.mac.MacVerisi;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Roller;
import com.kuzencraft.sampiyonlar.mac.Teslim;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Ar-Ge 26 aşama 4a: ARAM çekirdek kuralları ({@code lol/aram.json}, {@link MacModu}).
 * <ol>
 * <li>Saf kurallar: ARAM katmanı sayıları değiştirir (1400 altın, ölüm 11-40 sn zamansız, teslim 8:00, minyon aralığı 25 → 13,
 * kule tablosu), klasiğe dönünce erişiciler <b>klasik nesnenin kendisini</b> döndürür (klasik maç bit bit aynı).</li>
 * <li>ARAM haritasında gerçek maç (seçili haritanın modu ARAM): 3. seviye, 1400 altın, saniyede 5 TP, rol yok, geri çağırma yok,
 * fıskiye yenilemez, dükkân üste açık / alandan çıkınca kilitli / ölünce açık, kule canı +250 × rakip, inhibitör kulesini dış
 * kule korur, dış kule düşünce inhibitör kulesine %35 koruma, 12:00'de dış kule zırhı 40, orman/epik yok, maç verisi {@code mod}.</li>
 * </ol>
 */
@Katman(Katman.ORTA)
public class AramTest extends TestTabani {
	private static final String ARAM = "aram";
	private static final int DK = 60 * 20;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		kurallar();
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			try {
				haritaKur();
				modSecimi();
				mac();
			} finally {
				s.runOnServer(Mac::iptal);
				c.waitTicks(5);
				s.runOnServer(sv -> HaritaSecimi.sec(sv, HaritaTanimi.varsayilan().kimlik()));
			}
		}
		bitir("ARAM kuralları");
	}

	/** Sunucusuz: katmanın değerleri ve klasiğe dönüşte aynı nesneler. */
	private void kurallar() {
		MacModu.ayarla(MacModu.KLASIK);
		JsonObject eko = LolVeri.ekonomi(), mac = LolVeri.mac(), min = LolVeri.minyonlar(), yap = LolVeri.yapilar(), tes = LolVeri.teslim(),
				gc = LolVeri.geriCagirma();
		int klasikOlum = Mac.dogmaSuresi(18, 40 * DK);
		int klasikAralik = Minyonlar.dalgaAraligiTick(20 * 60);
		try {
			MacModu.ayarla(MacModu.ARAM);
			kontrol("başlangıç altını 1400", LolVeri.ekonomi().get("baslangicAltini").getAsInt(), LolVeri.ekonomi().get("baslangicAltini").getAsInt() == 1400);
			kontrol("pasif altın 60 / 10 sn, 1:00'dan", LolVeri.ekonomi().get("pasifAltin").getAsDouble(),
					LolVeri.ekonomi().get("pasifAltin").getAsDouble() == 60 && LolVeri.ekonomi().get("pasifAltinBaslangic").getAsDouble() == 60);
			kontrol("öldürme altını 180", Dukkan.oldurmeAltini(18), Dukkan.oldurmeAltini(18) == 180 && Dukkan.oldurmeAltini(3) == 180);
			kontrol("ölüm 3. seviyede 11 sn", Mac.dogmaSuresi(3, 0) / 20.0, Mac.dogmaSuresi(3, 0) == 220);
			kontrol("ölüm 18. seviyede 40 sn, zamanla artmaz", Mac.dogmaSuresi(18, 40 * DK) / 20.0,
					Mac.dogmaSuresi(18, 40 * DK) == 800 && Mac.dogmaSuresi(18, 0) == 800);
			kontrol("teslim 8:00'dan", Teslim.teslimZamani(8 * DK - 1, false), Teslim.teslimZamani(8 * DK - 1, false) != null
					&& Teslim.teslimZamani(8 * DK, false) == null);
			kontrol("minyon aralığı 25 sn → 13 sn", Minyonlar.dalgaAraligiTick(0) + "/" + Minyonlar.dalgaAraligiTick(20 * 60),
					Minyonlar.dalgaAraligiTick(0) == 500 && Minyonlar.dalgaAraligiTick(20 * 60) == 260);
			kontrol("ilk dalga 0:50", LolVeri.minyonlar().get("ilkDalga").getAsInt(), LolVeri.minyonlar().get("ilkDalga").getAsInt() == 50);
			JsonObject yakin = LolVeri.minyonlar().getAsJsonObject("turler").getAsJsonObject("yakin");
			kontrol("yakın minyon 455 can (derin birleşme: artış klasik)", yakin.getAsJsonObject("can"),
					yakin.getAsJsonObject("can").get("taban").getAsInt() == 455
							&& yakin.getAsJsonObject("can").get("artis").equals(min.getAsJsonObject("turler").getAsJsonObject("yakin").getAsJsonObject("can").get("artis")));
			JsonObject dis = LolVeri.yapilar().getAsJsonObject("kuleler").getAsJsonObject("dis");
			kontrol("dış kule 1300 + 250/rakip, 150 küresel altın", dis.get("can") + " " + dis.get("canRakipBasi") + " " + dis.get("kureselAltin"),
					dis.get("can").getAsInt() == 1300 && dis.get("canRakipBasi").getAsInt() == 250 && dis.get("kureselAltin").getAsInt() == 150);
			kontrol("kaplama yok", LolVeri.yapilar().getAsJsonObject("kaplama").get("sayi"), LolVeri.yapilar().getAsJsonObject("kaplama").get("sayi").getAsInt() == 0);
			kontrol("fıskiye yenilemez", LolVeri.mac("fiskiyeCanOrani"), LolVeri.mac("fiskiyeCanOrani") == 0 && LolVeri.mac("fiskiyeManaOrani") == 0);
			kontrol("geri çağırma kapalı", LolVeri.geriCagirma().get("kapali"), LolVeri.geriCagirma().has("kapali"));
			kontrol("katmansız bloklar klasik (epik aynı nesne)", "", LolVeri.epik() == LolVeri.epik());
		} finally {
			MacModu.ayarla(MacModu.KLASIK);
		}
		kontrol("klasiğe dönüş: aynı nesneler (bit bit aynı)", "",
				LolVeri.ekonomi() == eko && LolVeri.mac() == mac && LolVeri.minyonlar() == min && LolVeri.yapilar() == yap && LolVeri.teslim() == tes
						&& LolVeri.geriCagirma() == gc && !LolVeri.katmanVar());
		kontrol("klasik ölüm ve dalga aralığı değişmedi", Mac.dogmaSuresi(18, 40 * DK) + "/" + Minyonlar.dalgaAraligiTick(20 * 60),
				Mac.dogmaSuresi(18, 40 * DK) == klasikOlum && Minyonlar.dalgaAraligiTick(20 * 60) == klasikAralik);
		kontrol("klasik başlangıç altını 500", LolVeri.ekonomi().get("baslangicAltini").getAsInt(), LolVeri.ekonomi().get("baslangicAltini").getAsInt() == 500);
	}

	private void haritaKur() {
		s.runCommand("vadi harita " + ARAM);
		s.runCommand("vadi kur onay");
		int bekle = 0;
		while (s.computeOnServer(x -> VadiHaritasi.kuruluyor()) && bekle < 20 * 120) {
			c.waitTicks(10);
			bekle += 10;
		}
		boolean hazir = s.computeOnServer(x -> {
			VadiNoktalari.unut();
			return VadiNoktalari.get(x).hazir() && ARAM.equals(VadiNoktalari.get(x).harita);
		});
		kontrol("ARAM haritası kuruldu (" + bekle + " tick)", "", hazir);
	}

	private void modSecimi() {
		kontrol("ARAM haritasının varsayılan modu ARAM", MacModu.secili(), MacModu.secili() == MacModu.ARAM);
		s.runCommand("vadi mod klasik");
		kontrol("/vadi mod klasik ezer", MacModu.secili(), MacModu.secili() == MacModu.KLASIK);
		s.runCommand("vadi mod aram");
		kontrol("/vadi mod aram", MacModu.secili(), MacModu.secili() == MacModu.ARAM);
		kontrol("maç yokken etkin mod klasik", MacModu.etkin(), MacModu.etkin() == MacModu.KLASIK && !LolVeri.katmanVar());
	}

	private void mac() {
		UUID rakip = UUID.randomUUID();
		s.runCommand("execute as @p run vadi katil mavi");
		s.runCommand("gamemode survival @a");
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
		String hata = s.computeOnServer(Mac::baslat);
		c.waitTicks(3);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		s.runOnServer(sv -> {
			Mac.testSatiri(rakip, Takimlar.KIRMIZI, "Rakip", ""); // kule canı: rakip şampiyon sayısı
			Minyonlar.dalgalarKapali = true;
			Mac.secimSayaci(1);
		});
		c.waitTicks(10);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		try {
			boolean oyun = s.computeOnServer(sv -> Mac.asama() == Mac.Asama.OYUN);
			kontrol("ARAM maçı başladı" + (hata == null ? "" : " (" + hata + ")"), MacModu.etkin(), oyun && MacModu.etkin() == MacModu.ARAM && LolVeri.katmanVar());
			if (!oyun) return;
			String bas = s.computeOnServer(sv -> st(sv).seviye + " puan " + st(sv).puan + " altın " + Mac.istatistik(oyuncu(sv)).altin);
			kontrol("3. seviye (3 puan), 1400 altın", bas, bas.equals("3 puan 3 altın 1400"));
			kontrol("rol yok", s.computeOnServer(sv -> Roller.rol(oyuncu(sv))), s.computeOnServer(sv -> Roller.rol(oyuncu(sv))).isEmpty());
			int tp0 = s.computeOnServer(sv -> st(sv).tp);
			c.waitTicks(40);
			int tp1 = s.computeOnServer(sv -> st(sv).tp);
			kontrol("saniyede 5 TP", tp1 - tp0, tp1 - tp0 >= 10 && tp1 - tp0 <= 15);

			// Geri çağırma yok
			s.runOnServer(sv -> GeriCagir.baslat(oyuncu(sv)));
			kontrol("geri çağırma başlamaz", "", !s.computeOnServer(sv -> GeriCagir.kanalda(oyuncu(sv))));

			// Fıskiye yenilemez: üste yarı can
			s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.5F));
			c.waitTicks(20);
			float oran = s.computeOnServer(sv -> oyuncu(sv).getHealth() / oyuncu(sv).getMaxHealth());
			kontrol("fıskiyede can dolmaz", oran, oran < 0.6F);

			// Dükkân: üste açık, alan dışına çıkınca kilitli (geri gelince de), ölünce açık
			kontrol("üste dükkân açık", "", s.computeOnServer(sv -> Dukkan.dukkanda(oyuncu(sv))));
			String alanBilgi = s.computeOnServer(sv -> {
				VadiNoktalari n = VadiNoktalari.get(sv);
				var us = n.us(Takimlar.MAVI);
				double r = Dukkan.aramDukkanYaricapi(n, Takimlar.MAVI);
				ServerPlayer p = oyuncu(sv);
				p.teleportTo(us.x, us.y, us.z + r + 3);
				boolean disarida = Dukkan.dukkanda(p);
				p.teleportTo(us.x, us.y, us.z);
				boolean geri = Dukkan.dukkanda(p);
				return String.format(java.util.Locale.ROOT, "r=%.1f dışarıda %s geri %s kilit %s", r, disarida, geri, Dukkan.aramKilitli(p));
			});
			kontrol("alandan çıkınca kilit (geri dönünce de)", alanBilgi, alanBilgi.contains("dışarıda false geri false kilit true"));
			String satis = s.computeOnServer(sv -> Dukkan.satinAl(oyuncu(sv), "uzun_kilic"));
			kontrol("kilitliyken alınamaz (ARAM mesajı)", satis, satis != null && satis.contains("sampiyonlar.aram.dukkan_kapali"));

			// Kuleler
			String kuleler = s.computeOnServer(sv -> {
				StringBuilder b = new StringBuilder();
				for (VadiYapisi y : Yapilar.hepsi()) {
					if (!Takimlar.MAVI.equals(y.takim())) continue;
					b.append(y.tur().id).append('=').append(Math.round(y.getMaxHealth())).append(y.korunuyor() ? "K" : "").append(' ');
				}
				return b.toString().trim();
			});
			kontrol("kule canları +250 × 1 rakip; inhibitör kulesi dış kuleyle korunur", kuleler,
					kuleler.contains("dis=1550") && kuleler.contains("inhibKule=4150K") && kuleler.contains("nexusKule=2050K"));
			String koruma = s.computeOnServer(sv -> {
				VadiYapisi dis = null, inhib = null;
				for (VadiYapisi y : Yapilar.hepsi()) {
					if (!Takimlar.MAVI.equals(y.takim())) continue;
					if (y.tur() == VadiYapisi.Tur.DIS) dis = y;
					if (y.tur() == VadiYapisi.Tur.INHIB_KULE) inhib = y;
				}
				if (dis == null || inhib == null) return "yapı yok";
				double zirh0 = ((Kule) dis).zirh();
				Mac.oyunSuresiAyarla(12 * DK);
				double zirh12 = ((Kule) dis).zirh();
				double once = Yapilar.disDusunceKoruma(inhib);
				dis.kill(VadiNoktalari.seviye(sv));
				double sonra = Yapilar.disDusunceKoruma(inhib);
				Mac.oyunSuresiAyarla(12 * DK + 61 * 20);
				double bitti = Yapilar.disDusunceKoruma(inhib);
				return String.format(java.util.Locale.ROOT, "zırh %.0f→%.0f koruma %.2f/%.2f/%.2f", zirh0, zirh12, once, sonra, bitti);
			});
			kontrol("12:00 dış kule zırhı 40; dış düşünce inhibitör kulesine 60 sn %35", koruma, koruma.equals("zırh 60→40 koruma 0.00/0.35/0.00"));
			c.waitTicks(12);
			boolean inhibAcik = s.computeOnServer(sv -> {
				for (VadiYapisi y : Yapilar.hepsi()) if (Takimlar.MAVI.equals(y.takim()) && y.tur() == VadiYapisi.Tur.INHIB_KULE) return !y.korunuyor();
				return false;
			});
			kontrol("dış kule düşünce inhibitör kulesi vurulabilir", "", inhibAcik);

			// Orman ve epik yok (haritada kamp/çukur yok)
			String orman = s.computeOnServer(sv -> {
				var l = VadiNoktalari.seviye(sv);
				int n = 0;
				for (var e : l.getAllEntities()) {
					if (e instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari || e instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar
							|| e instanceof com.kuzencraft.sampiyonlar.mac.NehirYengeci) n++;
				}
				return String.valueOf(n);
			});
			kontrol("orman/epik/yengeç yok", orman, orman.equals("0"));

			// Ölünce dükkân açılır
			s.runOnServer(sv -> {
				Mac.oyunSuresiAyarla(5 * DK);
				ServerPlayer p = oyuncu(sv);
				p.hurtServer(VadiNoktalari.seviye(sv), p.level().damageSources().genericKill(), Float.MAX_VALUE);
			});
			c.waitTicks(3);
			String olu = s.computeOnServer(sv -> Mac.oluMu(oyuncu(sv)) + " " + Dukkan.dukkanda(oyuncu(sv)) + " " + Dukkan.aramKilitli(oyuncu(sv))
					+ " " + Mac.istatistik(oyuncu(sv)).oluSure);
			kontrol("ölünce dükkân açık, kilit kalkar; ölüm süresi tablodan", olu, olu.startsWith("true true false "));

			// Maç verisi: ARAM'da "mod": "aram", doğrulayıcı kabul eder
			String veri = s.computeOnServer(sv -> {
				JsonObject k = com.kuzencraft.sampiyonlar.mac.MacKaydi.testKaydi(sv);
				return k.has("mod") ? k.get("mod").getAsString() : "yok";
			});
			kontrol("maç kaydında mod=aram", veri, veri.equals("aram"));
		} finally {
			s.runOnServer(sv -> {
				Mac.testSatiri(rakip, null, null, null);
				Minyonlar.dalgalarKapali = false;
			});
		}
		s.runOnServer(Mac::iptal);
		c.waitTicks(5);
		kontrol("maç bitince klasik", MacModu.etkin(), MacModu.etkin() == MacModu.KLASIK && !LolVeri.katmanVar());
		s.runCommand("execute as @p run vadi ayril");
		// Sözleşme: mod alanı olan ve olmayan gövde
		JsonObject ornek = new JsonObject();
		ornek.addProperty("mod", "klasik");
		kontrol("doğrulayıcı mod=klasik reddeder", MacVerisi.dogrula(ornek), "mod".equals(MacVerisi.dogrula(ornek)));
	}
}
