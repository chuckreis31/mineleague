package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Nexus;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

/**
 * Minyon dalgaları (Faz 3C): LoL değerleri (yükseltme, can, dalga bileşimi, kuşatma sıklığı), koridorda yürüme ve hız,
 * şampiyona/minyona hasar, LoL hedef önceliği, son vuruş altını + TP, rakip nexusa saldırı, tam dalga doğumu, maç sonu temizlik.
 * Düz dünyada: mavi üs (0.5, 0.5), kırmızı üs (60.5, 60.5); koridorlar genel düzen (orta çapraz, üst/alt L).
 */
public class MinyonTest extends TestTabani {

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
			Minyonlar.dalgalarKapali = true;
			com.kuzencraft.sampiyonlar.mac.Dukkan.pasifAltinKapali = true;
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
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			uzaklastir();

			// --- LoL değerleri (saf hesap) ---
			int[] yuk = s.computeOnServer(sv -> new int[] {Minyonlar.yukseltme(29), Minyonlar.yukseltme(30), Minyonlar.yukseltme(119),
					Minyonlar.yukseltme(120), Minyonlar.yukseltme(600)});
			kontrol("yukseltme: 0:29=0, 0:30=1, 1:59=1, 2:00=2, 10:00=7", yuk[4],
					yuk[0] == 0 && yuk[1] == 1 && yuk[2] == 1 && yuk[3] == 2 && yuk[4] == 7);
			String b1 = s.computeOnServer(sv -> Minyonlar.bilesim(1, 30, false).toString());
			kontrol("dalga 1: 3 yakin + 3 buyucu", b1.length(), b1.equals("[YAKIN, YAKIN, YAKIN, BUYUCU, BUYUCU, BUYUCU]"));
			String b2 = s.computeOnServer(sv -> Minyonlar.bilesim(40, 900, true).toString());
			kontrol("15. dk kusatmali dalga: 1 yakin eksik", b2.length(), b2.equals("[YAKIN, YAKIN, KUSATMA, BUYUCU, BUYUCU, BUYUCU]"));
			String b3 = s.computeOnServer(sv -> Minyonlar.bilesim(80, 1900, true).toString());
			kontrol("31. dk: 1 yakin + 1 buyucu eksik", b3.length(), b3.equals("[YAKIN, YAKIN, KUSATMA, BUYUCU, BUYUCU]"));
			String kusatma = s.computeOnServer(sv -> {
				Minyonlar.sifirla();
				StringBuilder sb = new StringBuilder();
				for (int d = 1; d <= 10; d++) if (Minyonlar.kusatmaVarMi(d, 60 + d * 30)) sb.append(d).append(' ');
				Minyonlar.sifirla();
				return sb.toString().trim();
			});
			kontrol("kusatma: 3., 6., 9. dalga (14 dk once)", kusatma.length(), kusatma.equals("3 6 9"));

			// --- Can (yükseltmeye göre) ---
			float[] canlar = s.computeOnServer(sv -> {
				Minyon y1 = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, 600);      // 0:30 → 1. yükseltme
				Minyon y7 = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, 600 * 20);  // 10:00 → 7.
				Minyon b = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.BUYUCU, 600);
				Minyon k = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.KUSATMA, 600);
				float[] r = {y1.getMaxHealth(), y7.getMaxHealth(), b.getMaxHealth(), k.getMaxHealth()};
				Minyonlar.sifirla();
				return r;
			});
			kontrol("yakin can 0:30 = 465", canlar[0], Math.abs(canlar[0] - 465) < 0.5);
			kontrol("yakin can 10:00 = 430 + 35x7 = 675", canlar[1], Math.abs(canlar[1] - 675) < 0.5);
			kontrol("buyucu can 284", canlar[2], Math.abs(canlar[2] - 284) < 0.5);
			kontrol("kusatma can 835", canlar[3], Math.abs(canlar[3] - 835) < 0.5);
			// Yükseltme formülleri (LoL wiki): yakın SG 1-5'te 11 sonra +3; büyücü can 275 + 9x (en fazla 600); yakın zırh karesel;
			// kuşatma/süper sınırlarına 60. yükseltmede ulaşır; süper SG en fazla 480
			double[] formul = s.computeOnServer(sv -> {
				var t = com.kuzencraft.sampiyonlar.stat.LolVeri.minyonlar().getAsJsonObject("turler");
				java.util.function.BiFunction<String, String, com.google.gson.JsonObject> f = (tur, st) -> t.getAsJsonObject(tur).getAsJsonObject(st);
				return new double[] {Minyon.formul(f.apply("yakin", "sg"), 5), Minyon.formul(f.apply("yakin", "sg"), 7), Minyon.formul(f.apply("yakin", "sg"), 40),
						Minyon.formul(f.apply("buyucu", "can"), 7), Minyon.formul(f.apply("buyucu", "can"), 40), Minyon.formul(f.apply("buyucu", "sg"), 6),
						Minyon.formul(f.apply("yakin", "zirh"), 7), Minyon.formul(f.apply("yakin", "zirh"), 40),
						Minyon.formul(f.apply("kusatma", "can"), 32), Minyon.formul(f.apply("super", "sg"), 60)};
			});
			kontrol("yakin SG: 5. yukseltmede 11, 7.'de 17, en fazla 80", formul[1], formul[0] == 11 && formul[1] == 17 && formul[2] == 80);
			kontrol("buyucu can 7. yukseltmede 338, en fazla 600; SG 6.'da 31", formul[3], formul[3] == 338 && formul[4] == 600 && formul[5] == 31);
			kontrol("yakin zirh karesel: 7.'de 0.085, en fazla 20", formul[6], Math.abs(formul[6] - 0.085) < 1e-9 && formul[7] == 20);
			kontrol("kusatma can 32.'de 3470 (60'ta 5850), super SG 60.'da 480", formul[8], formul[8] == 3470 && formul[9] == 480);
			// Kuşatma SG (wiki V26.01): 5. yükseltmeye kadar +1.5, sonra +4 (15. dalgadan itibaren), en fazla 126
			double[] kusSg = s.computeOnServer(sv -> {
				var f = com.kuzencraft.sampiyonlar.stat.LolVeri.minyonlar().getAsJsonObject("turler").getAsJsonObject("kusatma").getAsJsonObject("sg");
				return new double[] {Minyon.formul(f, 1), Minyon.formul(f, 5), Minyon.formul(f, 6), Minyon.formul(f, 10), Minyon.formul(f, 30)};
			});
			kontrol("kusatma SG: 1.'de 37.5, 5.'te 43.5, 6.'da 47.5, 10.'da 63.5, en fazla 126", kusSg[3],
					kusSg[0] == 37.5 && kusSg[1] == 43.5 && kusSg[2] == 47.5 && kusSg[3] == 63.5 && kusSg[4] == 126);

			// --- Minyon TP telafisi (wiki Experience: Comeback Bonus) ---
			double[] telafi = s.computeOnServer(sv -> new double[] {
					com.kuzencraft.sampiyonlar.stat.Deneyim.telafiCarpani(5, 1),      // minyon sv<6: yok
					com.kuzencraft.sampiyonlar.stat.Deneyim.telafiCarpani(8, 7),      // 1 fark: yok
					com.kuzencraft.sampiyonlar.stat.Deneyim.telafiCarpani(8, 6.75),   // 1.25 fark: %25
					com.kuzencraft.sampiyonlar.stat.Deneyim.telafiCarpani(8, 6.01),   // 1.99 fark: %39.8
					com.kuzencraft.sampiyonlar.stat.Deneyim.telafiCarpani(8, 6),      // 2 fark: %80 (sıçrama)
					com.kuzencraft.sampiyonlar.stat.Deneyim.telafiCarpani(10, 7),     // 3 fark: %120
					com.kuzencraft.sampiyonlar.stat.Deneyim.telafiCarpani(14, 2)});   // 12 fark: en fazla %240
			kontrol("telafi: minyon seviye 6'dan once ve 1 farkta yok", telafi[0] + telafi[1], telafi[0] == 0 && telafi[1] == 0);
			kontrol("telafi: 1.25 fark %25, 1.99 fark %39.8", telafi[2], Math.abs(telafi[2] - 0.25) < 1e-9 && Math.abs(telafi[3] - 0.398) < 1e-9);
			kontrol("telafi: 2 fark %80, 3 fark %120, en fazla %240", telafi[5], Math.abs(telafi[4] - 0.8) < 1e-9
					&& Math.abs(telafi[5] - 1.2) < 1e-9 && Math.abs(telafi[6] - 2.4) < 1e-9);
			// Gerçek akış: seviye 9 oyuncu → doğan mavi minyon seviye 9; seviye 6'ya inen oyuncu seviye 10 kırmızı minyondan
			// 62 × (1 + 4 × 0.4) = 161.2 TP alır
			int[] seviyeTp = s.computeOnServer(sv -> {
				var st = com.kuzencraft.sampiyonlar.champion.AbilityManager.durum(oyuncu(sv)).statlar;
				int eskiSv = st.seviye, eskiTp = st.tp;
				st.seviye = 9;
				st.tp = 0;
				Minyon m = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, 600);
				int mSv = m.seviye();
				Minyonlar.sifirla();
				st.seviye = 6;
				st.tp = 0;
				com.kuzencraft.sampiyonlar.stat.Deneyim.minyonOldu(oyuncu(sv).position(), "yakin", 10, null, java.util.List.of(oyuncu(sv)));
				int alinan = st.tp;
				st.seviye = eskiSv;
				st.tp = eskiTp;
				return new int[] {mSv, alinan};
			});
			kontrol("minyon seviyesi = takimin ortalama seviyesi (9)", seviyeTp[0], seviyeTp[0] == 9);
			kontrol("telafi: sv6 oyuncu sv10 minyondan 161 TP (62 x 2.6)", seviyeTp[1], seviyeTp[1] == 161);

			// --- Koridorda yürüme ve hız (350 birim/sn = 6.25 blok/sn) ---
			s.runOnServer(sv -> Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, 600));
			c.waitTicks(20);
			double[] once = s.computeOnServer(sv -> xz(Minyonlar.canli().getFirst()));
			c.waitTicks(40);
			double[] sonra = s.computeOnServer(sv -> xz(Minyonlar.canli().getFirst()));
			double hiz = Math.hypot(sonra[0] - once[0], sonra[1] - once[1]) / 2.0;
			System.out.println("[MINYON] olculen hiz: " + hiz + " blok/sn");
			kontrol("yurume: kirmiziya dogru ilerliyor", sonra[0] + sonra[1] - once[0] - once[1], sonra[0] > once[0] && sonra[1] > once[1]);
			kontrol("hiz ~6.25 blok/sn (%12 icinde)", hiz, Math.abs(hiz - 6.25) < 0.75);
			c.takeScreenshot("minyon-yuruyor");
			s.runOnServer(sv -> Minyonlar.sifirla());

			// --- Yan koridor hız bonusu (wiki: 2. dalga +111, her dalga -4.5, 14:00'e kadar; 25 sn'de 4 aşamada -15) ---
			double[] yan = s.computeOnServer(sv -> {
				Minyon m = Minyonlar.dogur(sv, "mavi", "ust", Minyon.Tur.YAKIN, 600);
				m.yanHizTesti(111);
				double ilk = m.lolHiz();
				m.tickCount = 7 * 20;
				double asama1 = m.lolHiz();
				m.tickCount = 25 * 20;
				double bitti = m.lolHiz();
				m.discard();
				return new double[] {Minyonlar.yanKoridorHizi("ust", 2, 60), Minyonlar.yanKoridorHizi("alt", 4, 120),
						Minyonlar.yanKoridorHizi("orta", 4, 120), Minyonlar.yanKoridorHizi("ust", 1, 30), Minyonlar.yanKoridorHizi("alt", 20, 840),
						ilk, asama1, bitti};
			});
			kontrol("yan koridor: 2. dalga +111, 4. dalga +102; orta/ilk dalga/14:00 sonrasi 0", yan[1],
					yan[0] == 111 && yan[1] == 102 && yan[2] == 0 && yan[3] == 0 && yan[4] == 0);
			kontrol("yan koridor: 461 -> 7 sn 446 -> 25 sn 350", yan[6], yan[5] == 461 && yan[6] == 446 && yan[7] == 350);
			s.runOnServer(sv -> Minyonlar.sifirla());

			// --- Kovalama sonu (kullanıcı: "koridordan ayrılınca sonsuza kadar kovalıyorlar") ---
			// a) Şampiyon edinme menzilinden (500) kaçınca minyon hedefi bırakır
			s.runCommand("tp @p 31.5 -60 29.5");
			s.runOnServer(sv -> {
				Minyon m = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.YAKIN, 600);
				m.snapTo(30.5, -60, 30.5, 0, 0);
				oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth());
			});
			c.waitTicks(15);
			boolean hedefAldi = s.computeOnServer(sv -> Minyonlar.canli().getFirst().hedef() == oyuncu(sv));
			s.runCommand("tp @p 45.5 -60 15.5");
			c.waitTicks(15);
			boolean birakti = s.computeOnServer(sv -> Minyonlar.canli().getFirst().hedef() == null);
			kontrol("kovalama: sampiyonu hedefledi, 500 menzilden kacinca birakti", birakti ? 1 : 0, hedefAldi && birakti);
			// b) Tasma: koridordan 800'den fazla uzaklaşan minyon hedefi bırakır ve koridora döner
			double[] tasma = s.computeOnServer(sv -> {
				Minyon m = Minyonlar.canli().getFirst();
				m.snapTo(44.5, -60, 16.5, 0, 0);
				return new double[] {m.koridordanUzaklik()};
			});
			c.waitTicks(3);
			boolean donuyor = s.computeOnServer(sv -> Minyonlar.canli().getFirst().donuyor() && Minyonlar.canli().getFirst().hedef() == null);
			c.waitTicks(60);
			double sonraUzak = s.computeOnServer(sv -> Minyonlar.canli().getFirst().koridordanUzaklik());
			kontrol("tasma: koridordan uzak minyon hedefi birakip koridora dondu", sonraUzak, tasma[0] > 14.3 && donuyor && sonraUzak < tasma[0] - 5);
			s.runOnServer(sv -> Minyonlar.sifirla());
			s.runCommand("tp @p 0.5 -60 0.5"); // sonraki ölçümler oyuncuyu üste (koridor başında) bekliyor
			c.waitTicks(3);

			// --- Şampiyona hasar: büyücü SG 21 × %60 = 12.6, Kaşif zırhı 24 → 12.6 × 100/124 = 10.16 ---
			// Fıskiye kapalı: 5 tick'te bir vuruştan fazlasını iyileştirir; vuruş o tick'e denk gelince kayıp 0 ölçülüyordu
			double fiskiye = s.computeOnServer(sv -> {
				double eski = com.kuzencraft.sampiyonlar.Ayarlar.get().macFiskiyeYaricap;
				com.kuzencraft.sampiyonlar.Ayarlar.get().macFiskiyeYaricap = 0;
				return eski;
			});
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.setHealth(p.getMaxHealth());
				Minyon b = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.BUYUCU, 600);
				b.snapTo(p.getX() + 6, p.getY(), p.getZ(), 90, 0);
			});
			float kayip = 0;
			for (int i = 0; i < 60 && kayip <= 0; i++) {
				c.waitTicks(1);
				kayip = s.computeOnServer(sv -> oyuncu(sv).getMaxHealth() - oyuncu(sv).getHealth());
			}
			// Aynı tick'e Kaşif'in yarım saniyelik yenilenmesi (0.4) denk gelebilir
			kontrol("buyucu -> sampiyon ilk vurus 10.16", kayip, Math.abs(kayip - 10.16) < 0.45);
			// --- Rüzgar duvarı (kullanıcı: "Yasuo'nun W'si menzilli minyonların vuruşlarını engellemiyordu") ---
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.setHealth(p.getMaxHealth());
				com.kuzencraft.sampiyonlar.champion.champions.RuzgarKilici.testDuvari(p, p.position().add(3, 0, 0), new net.minecraft.world.phys.Vec3(1, 0, 0), 80);
			});
			c.waitTicks(60);
			float[] duvar = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				boolean hedefte = false;
				for (Minyon m : Minyonlar.canli()) if (m.tur() == Minyon.Tur.BUYUCU && m.hedef() == p) hedefte = true;
				return new float[] {p.getMaxHealth() - p.getHealth(), hedefte ? 1 : 0};
			});
			kontrol("ruzgar duvari: buyucu minyon sampiyona atti, atislar duvarda yok oldu", duvar[0], duvar[0] < 0.01 && duvar[1] == 1);
			s.runOnServer(sv -> com.kuzencraft.sampiyonlar.Ayarlar.get().macFiskiyeYaricap = fiskiye);

			// --- LoL önceliği: şampiyona saldıran minyon (2) en yakın minyondan (5) önce gelir ---
			boolean oncelik = false;
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Minyon y = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, 600);
				y.snapTo(p.getX() + 1, p.getY(), p.getZ() + 1, 0, 0);
				Minyon r1 = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.YAKIN, 600);
				r1.snapTo(p.getX() + 1, p.getY(), p.getZ() + 3, 0, 0);
			});
			for (int i = 0; i < 40 && !oncelik; i++) {
				c.waitTicks(2);
				oncelik = s.computeOnServer(sv -> {
					Minyon mavi = null, buyucu = null;
					for (Minyon m : Minyonlar.canli()) {
						if (m.mavi()) mavi = m;
						else if (m.tur() == Minyon.Tur.BUYUCU) buyucu = m;
					}
					return mavi != null && buyucu != null && mavi.hedef() == buyucu;
				});
			}
			kontrol("oncelik: sampiyona saldiran buyucu, yakindaki minyona tercih edildi", oncelik ? 1 : 0, oncelik);
			c.takeScreenshot("minyon-savas");
			s.runOnServer(sv -> Minyonlar.sifirla());

			// --- Yardım çağrısı biter (kullanıcı: "rakip şampiyona vurunca hepsi beni kovalıyor, bırakmıyorlar") ---
			// Yardım çağrısıyla oyuncuyu hedefleyen minyon, oyuncu vurmayı bırakınca yakındaki düşman minyona döner
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.setHealth(p.getMaxHealth());
				Minyon k = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.YAKIN, 600);
				k.snapTo(p.getX() + 2, p.getY(), p.getZ(), 0, 0);
				Minyon m = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, 600);
				m.snapTo(p.getX() + 2, p.getY(), p.getZ() + 2, 0, 0);
				m.setHealth(m.getMaxHealth());
				k.yardimCagrisiTesti(p);
			});
			boolean dondu = false;
			for (int i = 0; i < 20 && !dondu; i++) {
				c.waitTicks(2);
				dondu = s.computeOnServer(sv -> {
					for (Minyon m : Minyonlar.canli()) if (!m.mavi()) return m.hedef() instanceof Minyon;
					return false;
				});
			}
			kontrol("yardim cagrisi bitince minyon sampiyonu birakip minyona dondu", dondu ? 1 : 0, dondu);
			s.runOnServer(sv -> Minyonlar.sifirla());

			// --- Son vuruş: altın + minyon sayısı + TP (tek başına 62) ---
			Mac.oyunSuresiAyarla(600 * 20 + 1); // 10:00 → 7. yükseltme; yakın altın sabit 20
			int[] once0 = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Statlar st = AbilityManager.durum(p).statlar;
				Mac.Istatistik ist = Mac.istatistik(p);
				int[] r = {ist.altin, ist.minyon, st.tp + toplamTp(st), (int) Math.round(p.getX() + 2), (int) Math.round(p.getZ())};
				Minyon m = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.YAKIN, Mac.oyunSuresi());
				m.snapTo(p.getX() + 2, p.getY(), p.getZ(), 0, 0);
				m.setHealth(1);
				st.sonrakiSaldiri = 0;
				OtomatikSaldiri.dene(p, m);
				return r;
			});
			// Altın yazısı (LoL): yetenek barının üstünde değil, ölen minyonun başında "+20" yükselir
			java.util.List<String> yazilar = java.util.List.of();
			for (int i = 0; i < 15 && yazilar.isEmpty(); i++) {
				c.waitTick();
				yazilar = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru.altinYazilari());
			}
			System.out.println("[MINYON] altin yazilari: " + yazilar);
			String beklenen = "+20@" + once0[3] + ",";
			boolean basinda = yazilar.size() == 1 && yazilar.get(0).startsWith(beklenen) && yazilar.get(0).endsWith("," + once0[4]);
			kontrol("son vurus: altin yazisi olen minyonun basinda (+20, minyonun x/z'si)", yazilar.size(), basinda);
			s.runCommand("execute as @p at @s run tp @s ~ ~ ~ 270 15");
			c.waitTicks(3);
			c.takeScreenshot("minyon-altin-yazisi");
			c.waitTicks(8); // Kaşif uzak saldırısı mermiyle gider
			int[] son = s.computeOnServer(sv -> {
				Mac.Istatistik ist = Mac.istatistik(oyuncu(sv));
				Statlar st = AbilityManager.durum(oyuncu(sv)).statlar;
				return new int[] {ist.altin - once0[0], ist.minyon - once0[1], st.tp + toplamTp(st) - once0[2]};
			});
			System.out.println("[MINYON] son vurus farki: " + java.util.Arrays.toString(son));
			kontrol("son vurus: +20 altin", son[0], son[0] == 20);
			kontrol("son vurus: minyon sayisi +1", son[1], son[1] == 1);
			kontrol("son vurus: +62 TP (tek basina)", son[2], son[2] == 62);
			s.runOnServer(sv -> Minyonlar.sifirla());

			// --- İtme güçlendirmesi (wiki Minion pushing buff): seviye üstünlüğü 2 → +%10 vuruş, -1 alınan; 3'te sınır ---
			double[] itme = s.computeOnServer(sv -> {
				Minyon y = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, 600);
				Minyon r = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.YAKIN, 600);
				Minyonlar.testSeviyeFarki(0);
				double h0 = y.saldiriHasari(r), k0 = r.saldiriHasari(y);
				Minyonlar.testSeviyeFarki(2);
				double h2 = y.saldiriHasari(r), k2 = r.saldiriHasari(y);
				Minyonlar.testSeviyeFarki(5);
				double h5 = y.saldiriHasari(r);
				Minyonlar.testSeviyeFarki(-2);
				double hk = r.saldiriHasari(y);
				Minyonlar.testSeviyeFarki(0);
				Minyonlar.sifirla();
				return new double[] {h0, h2, h5, k0, k2, hk};
			});
			System.out.println("[MINYON] itme: " + java.util.Arrays.toString(itme));
			kontrol("itme: seviye ustunlugu 2 -> minyona +%10 hasar", itme[1], Math.abs(itme[1] - itme[0] * 1.10) < 1e-6);
			kontrol("itme: ustunluk 3'te sinirli (+%15)", itme[2], Math.abs(itme[2] - itme[0] * 1.15) < 1e-6);
			kontrol("itme: ustun takimin minyonu rakip minyondan 1 az hasar alir", itme[4], Math.abs(itme[4] - (itme[3] - 1)) < 1e-6);
			kontrol("itme: kirmizi ustunken kirmizi minyon +%10", itme[5], Math.abs(itme[5] - itme[3] * 1.10) < 1e-6);
			// Ar-Ge 5: rakip takımda hiç katılımcı yokken (tek başına deneme) güçlendirme yok; eskiden boş takım seviye 1 sayılıyordu
			double[] bosTakim = s.computeOnServer(sv -> {
				Statlar st = AbilityManager.durum(oyuncu(sv)).statlar;
				int eski = st.seviye;
				st.seviye = 12;
				Minyonlar.testItmeGuncelle(sv, 20 * 60 * 10);
				double u = Minyonlar.seviyeUstunlugu("mavi");
				st.seviye = eski;
				Minyonlar.testSeviyeFarki(0);
				return new double[] {u, Mac.katilimcilar(sv).size()};
			});
			kontrol("itme: rakip takim bossa (tek oyuncu sv12) ustunluk 0", bosTakim[0], bosTakim[0] == 0 && bosTakim[1] == 1);

			// --- Orman eşyası: koridor minyonu TP'si 0. dk %70 → 10. dk %35 → 20. dk 0 azalır ---
			double[] ormanTp = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Mac.Istatistik ist = Mac.istatistik(p);
				String eski = ist.esyalar.get(0);
				ist.esyalar.set(0, "ruzgar_yavrusu");
				int sureOnce = Mac.oyunSuresi();
				Mac.oyunSuresiAyarla(30 * 20);
				double a0 = com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.minyonTpAzaltmasi(p);
				Mac.oyunSuresiAyarla(10 * 1200 + 20);
				double a10 = com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.minyonTpAzaltmasi(p);
				Mac.oyunSuresiAyarla(20 * 1200 + 20);
				double a20 = com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.minyonTpAzaltmasi(p);
				double c20 = com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.minyonTpCarpani(p);
				ist.esyalar.set(0, eski);
				double yok = com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.minyonTpAzaltmasi(p);
				Mac.oyunSuresiAyarla(sureOnce);
				return new double[] {a0, a10, a20, c20, yok};
			});
			System.out.println("[MINYON] orman TP azaltmasi: " + java.util.Arrays.toString(ormanTp));
			kontrol("orman esyasi minyon TP: 0. dk %70, 10. dk %35, 20. dk 0", ormanTp[1], Math.abs(ormanTp[0] - 0.7) < 1e-9
					&& Math.abs(ormanTp[1] - 0.35) < 1e-9 && ormanTp[2] == 0 && ormanTp[3] == 1 && ormanTp[4] == 0);

			// --- Rakip nexusa saldırı: yakın SG 11 (+yükseltme) × %60, nexusun 20 zırhıyla (yenilenme ölçümü bozmasın) ---
			Nexus.yenilenmeKapali = true;
			float[] nexusCan = s.computeOnServer(sv -> {
				Nexus kirmizi = nexus(sv, "kirmizi");
				Minyon m = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, 600);
				m.snapTo(kirmizi.getX() - 2.5, kirmizi.getY(), kirmizi.getZ() - 2.5, 0, 0);
				return new float[] {kirmizi.getHealth(), (float) m.saldiriHasari(kirmizi)};
			});
			c.waitTicks(60);
			float nexusSonra = s.computeOnServer(sv -> nexus(sv, "kirmizi").getHealth());
			System.out.println("[MINYON] nexus: " + nexusCan[0] + " -> " + nexusSonra + " (vurus " + nexusCan[1] + ")");
			kontrol("nexus: vurus basi 11 x %60 = 6.6", nexusCan[1], Math.abs(nexusCan[1] - 6.6) < 0.01);
			kontrol("nexus: minyon rakip nexusa vurdu", nexusCan[0] - nexusSonra, nexusSonra < nexusCan[0] - 6);
			Nexus.yenilenmeKapali = false;
			s.runOnServer(sv -> {
				Minyonlar.sifirla();
				Nexus x = nexus(sv, "kirmizi");
				x.setHealth(x.getMaxHealth());
			});

			// --- Tam dalga: 0:30'da 3 koridor × 2 takım × 6 minyon = 36 ---
			s.runOnServer(sv -> {
				Minyonlar.sifirla();
				Mac.oyunSuresiAyarla(595);
				Minyonlar.dalgalarKapali = false;
			});
			// Kamera: oyuncuyu takımdan çıkar (izleyici modunda maç onu üsse doğurmasın)
			s.runOnServer(sv -> com.kuzencraft.sampiyonlar.champion.Takimlar.katil(oyuncu(sv), null));
			s.runCommand("gamemode spectator @p");
			s.runCommand("tp @p 2 -54 2 -45 30");
			c.waitTicks(45);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot("minyon-dalga");
			c.waitTicks(6 * 16 + 20 - 45);
			int sayi = s.computeOnServer(sv -> Minyonlar.canli().size());
			int dalga = Minyonlar.dalgaNo();
			kontrol("dalga 1: 36 minyon dogdu", sayi, sayi == 36 && dalga == 1);
			// Orta koridorun ortası (30.5, 30.5): iki dalga burada karşılaşır
			s.runCommand("tp @p 30.5 -55 21 0 28");
			c.waitTicks(15);
			c.takeScreenshot("minyon-karsilasma");
			int olen = 0;
			for (int i = 0; i < 12 && olen == 0; i++) {
				c.waitTicks(10);
				olen = s.computeOnServer(sv -> 36 - Minyonlar.canli().size());
			}
			kontrol("karsilasma: minyonlar birbirini oldurdu", olen, olen > 0);
			c.takeScreenshot("minyon-karsilasma-2");

			// Yakın çekim: 2 takım × 4 tür, yapay zekâsı kapalı (sadece görüntü için)
			s.runOnServer(sv -> {
				Minyonlar.dalgalarKapali = true;
				Minyonlar.sifirla();
				int i = 0;
				for (String takim : new String[] {"mavi", "kirmizi"}) {
					for (Minyon.Tur tur : Minyon.Tur.values()) {
						Minyon m = Minyonlar.dogur(sv, takim, "orta", tur, 600);
						m.setNoAi(true);
						m.snapTo(-40 + i * 1.6, -60, -30, 180, 0);
						m.setYHeadRot(180);
						m.setYBodyRot(180);
						if (i % 2 == 1) m.setHealth(m.getMaxHealth() * 0.45F);
						i++;
					}
				}
			});
			s.runCommand("tp @p -34.4 -58.4 -36 0 12");
			c.waitTicks(20);
			c.takeScreenshot("minyon-turler");
			// --- Savaş sisi: mavi görüş kaynaklarından (şampiyon 1350, minyon 1100 birim) uzaktaki kırmızı minyon gizli ---
			// Kamera çekimi için takımdan çıkarılan oyuncu mavi takıma döner (sis takım başına gönderilir)
			s.runOnServer(sv -> com.kuzencraft.sampiyonlar.champion.Takimlar.katil(oyuncu(sv), "mavi"));
			int[] sisli = new int[2];
			s.runOnServer(sv -> {
				double rS = com.kuzencraft.sampiyonlar.stat.LolVeri.blok(1350);
				Minyon uzak = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.YAKIN, 600);
				uzak.setNoAi(true);
				uzak.snapTo(-28.8 + rS + 4, -60, -30, 180, 0);
				sisli[0] = uzak.getId();
				for (Minyon m : Minyonlar.canli()) if (!m.mavi() && m != uzak) { sisli[1] = m.getId(); break; }
			});
			c.waitTicks(15);
			boolean[] sis = s.computeOnServer(sv -> {
				Minyon uzak = (Minyon) sv.overworld().getEntity(sisli[0]), yakin = (Minyon) sv.overworld().getEntity(sisli[1]);
				return new boolean[] {com.kuzencraft.sampiyonlar.mac.Sis.goruyor(sv, "mavi", uzak), com.kuzencraft.sampiyonlar.mac.Sis.goruyor(sv, "mavi", yakin)};
			});
			boolean[] istemci = c.computeOnClient(mc -> new boolean[] {
					mc.level.getEntity(sisli[0]) == null, // hilesiz sis: sisteki minyon istemciye hiç gelmez
					mc.level.getEntity(sisli[1]) == null || com.kuzencraft.sampiyonlar.client.Gorus.sisde(mc.level.getEntity(sisli[1]))});
			kontrol("sis: uzaktaki kirmizi minyon gizli, yakindaki gorunur (sunucu + istemci)", istemci[0] ? 1 : 0,
					!sis[0] && sis[1] && istemci[0] && !istemci[1]);
			// Uzaktaki minyonun yanına mavi bir minyon gelince görünür olur
			s.runOnServer(sv -> {
				Minyon goz = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, 600);
				goz.setNoAi(true);
				var u = sv.overworld().getEntity(sisli[0]);
				goz.snapTo(u.getX() - 2, -60, u.getZ(), 0, 0);
			});
			c.waitTicks(12);
			boolean acildi = c.computeOnClient(mc -> mc.level.getEntity(sisli[0]) != null
					&& !com.kuzencraft.sampiyonlar.client.Gorus.sisde(mc.level.getEntity(sisli[0])));
			kontrol("sis: yanina mavi minyon gelince kirmizi minyon gorundu", acildi ? 1 : 0, acildi);

			// LoL renkleri (kullanıcı: "kırmızı taraftayken kendi minyonlarımı düşman sandım"): kırmızı taraftaki oyuncu
			// kendi minyonlarını mavi, mavi tarafınkileri kırmızı görür
			s.runCommand("team join kirmizi @p");
			// Maçta taraf, kadro kaydındaki takımdan gelir (MacPayload; eski takımı kalmış kadro dışı oyuncu yanılmasın): onu da çevir
			s.runOnServer(sv -> Mac.istatistik(sv.getPlayerList().getPlayers().get(0)).takim = "kirmizi");
			c.waitTicks(25);
			boolean[] goreli = c.computeOnClient(mc -> new boolean[] {com.kuzencraft.sampiyonlar.client.TakimRengi.dost(false),
					com.kuzencraft.sampiyonlar.client.TakimRengi.dost(true)});
			kontrol("kirmizi taraftan: kirmizi minyon dost (mavi), mavi minyon rakip (kirmizi)", goreli[0] ? 1 : 0, goreli[0] && !goreli[1]);
			c.takeScreenshot("minyon-turler-kirmizi-taraftan");
			s.runCommand("team join mavi @p");
			s.runOnServer(sv -> Mac.istatistik(sv.getPlayerList().getPlayers().get(0)).takim = "mavi");
			c.waitTicks(3);

			// --- Maç sonu: hepsi kalkar ---
			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			int kalan = s.computeOnServer(sv -> sv.overworld().getEntitiesOfClass(Minyon.class, new AABB(-200, -100, -200, 200, 100, 200), e -> true).size());
			kontrol("mac sonu: minyonlar kaldirildi", kalan, kalan == 0);
			Minyonlar.dalgalarKapali = false;
			com.kuzencraft.sampiyonlar.mac.Dukkan.pasifAltinKapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Minyon testleri başarısız: " + hatalar);
	}

	/** Oyuncuyu koridorlardan uzağa koy (genel düzen: orta çapraz, üst x=9, alt z=9). */
	private void uzaklastir() {
		s.runCommand("tp @p -25 -60 30");
		c.waitTicks(5);
	}

	private static int toplamTp(Statlar st) {
		int t = 0;
		for (int sv = 1; sv < st.seviye; sv++) t += com.kuzencraft.sampiyonlar.stat.LolVeri.sonrakiTp(sv);
		return t;
	}

	private static double[] xz(Entity e) {
		return new double[] {e.getX(), e.getZ()};
	}

	private static Nexus nexus(MinecraftServer sv, String takim) {
		for (Nexus x : sv.overworld().getEntitiesOfClass(Nexus.class, new AABB(-200, -100, -200, 200, 100, 200), e -> true)) {
			if (x.getTeam() != null && x.getTeam().getName().equals(takim)) return x;
		}
		return null;
	}
}
