package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Gorunmezlik;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.client.Gorus;
import com.kuzencraft.sampiyonlar.client.MinimapHud;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.KahinMercegi;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.mac.Totem;
import com.kuzencraft.sampiyonlar.mac.Totemler;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.MinimapPayload;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Savaş sisi aşama 3: totemler (dikme, görüş, görünmezlik, kontrol totemi, kırılma ve altın), çalılar (dışarıdan görünmezlik,
 * içeriden görüş, çalıdaki totem, saldırınca açığa çıkma) ve duvarların görüşü kesmesi (cam kesmez).
 * Hilesiz sis: sisteki rakip varlık istemci dünyasında hiç yoktur (istemcide {@code level.getEntity} null), görünür olunca
 * birkaç tick içinde gelir; maç bitince geri gelir. Çalı arkası görülmez; totemler minimapte.
 * Sisteki sesler, parçacıklar ve yetenek efektleri ({@code GorselEfekt}) görmeyen takıma gitmez; sisten atılan mermi görüşe
 * girdiği yerden, oraya varınca gelir.
 * Hedefler antrenman kuklaları ve minyonlar. Düz dünya: mavi üs (0.5, 0.5), kırmızı üs (60.5, 60.5); deneme alanları üslerden
 * (nexus görüşünden) uzakta. Oyuncu mavi takımda, Kaşif.
 */
@Katman(Katman.GECE)
public class GorusTest extends TestTabani {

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
			Dukkan.pasifAltinKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 180);
				// Uzak orman kampı (kampSaldirisi): diğer ölçümlerin hiçbirinin görüşüne girmez
				n.kamplar = new ArrayList<>(List.of(new VadiNoktalari.KampNoktasi("kurbaga", -100.5, -150.5)));
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);

			totemler();
			mercek();
			calilar();
			duvarlar();
			yapraklar();
			sesVeEfekt();
			gecGorus();
			kuleSesi();
			kamuflaj(); // Parti 16
			int uzakKukla = hilesiz();
			kampSaldirisi();
			// Nokta görüşü her tick güncel kaynaklarla: kaynak toplamanın maliyeti (ışınsız; tick başına takım başına en çok bir kez)
			double[] maliyet = s.computeOnServer(sv -> new double[] {Sis.kaynakYenileNs / 1000.0 / Math.max(1, Sis.kaynakYenileSayisi),
					Sis.kaynakYenileSayisi});
			kontrol("nokta gorusu: guncel kaynak toplama ortalamasi (mikrosaniye, " + (int) maliyet[1] + " kez)", maliyet[0],
					maliyet[1] > 0 && maliyet[0] < 500);

			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			boolean geldi = false;
			for (int i = 0; i < 20 && !geldi; i++) {
				c.waitTicks(1);
				geldi = istemcideVar(uzakKukla);
			}
			kontrol("mac bitince sisteki kukla istemciye geri gelir (mac disi degismez)", geldi ? 1 : 0, geldi);
			int kalan = s.computeOnServer(sv -> Totemler.canli().size());
			kontrol("mac sonu: totemler kaldirildi", kalan, kalan == 0);
			s.runCommand("sampiyon kukla temizle");
			Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Görüş testleri başarısız: " + hatalar);
	}

	// --- Totemler -----------------------------------------------------------------------------------

	private void totemler() {
		// Değerler (LoL wiki, V26.03): gizli totem 3 can, 900 görüş, 90-120 sn; kontrol 4 can; dolum 210 -> 90 sn
		double[] d = s.computeOnServer(sv -> new double[] {Totemler.gizliSureTick(sv) / 20.0, Totemler.dolumTick(sv) / 20.0,
				LolVeri.gorus("gizliCan"), LolVeri.gorus("kontrolCan"), LolVeri.gorus("gizliGorus")});
		kontrol("seviye 1: totem 90 sn, dolum 210 sn; can 3 / 4; gorus 900", d[0], d[0] == 90 && d[1] == 210 && d[2] == 3 && d[3] == 4 && d[4] == 900);

		// Kırmızı kukla (-40, 40); oyuncu 8 blok kuzeyde ona bakıyor
		int kukla = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), new Vec3(-40.5, -60, 40.5), 0, "kirmizi", false).getId());
		s.runCommand("tp @p -40.5 -60 48.5 180 12");
		c.waitTicks(10);
		int sarj0 = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).adetler[Totemler.YUVA]);
		kontrol("mac basi: totem yuvasinda gizli totem, 1 sarj", sarj0,
				sarj0 == 1 && s.computeOnServer(sv -> Totemler.GIZLI.equals(Mac.istatistik(oyuncu(sv)).esyalar.get(Totemler.YUVA))));
		c.takeScreenshot("gorus-totem-hud");
		// " tuşu: totem dikilir (baktığı yere, 625 birim = 11 blok menzilde)
		c.getInput().pressKey(o -> SampiyonlarClient.TOTEM_TUSU);
		c.waitTicks(5);
		double[] t1 = s.computeOnServer(sv -> {
			List<Totem> l = Totemler.canli();
			if (l.isEmpty()) return new double[] {0, 0, 0, 0};
			Totem t = l.getFirst();
			return new double[] {l.size(), t.distanceTo(oyuncu(sv)), Mac.istatistik(oyuncu(sv)).adetler[Totemler.YUVA], t.getMaxHealth()};
		});
		kontrol("totem tusu: gizli totem dikildi, menzilde, sarj 0", t1[1], t1[0] == 1 && t1[1] > 2 && t1[1] <= LolVeri.blok(625) + 1.5 && t1[2] == 0 && t1[3] == 3);
		c.getInput().pressKey(o -> SampiyonlarClient.TOTEM_TUSU);
		c.waitTicks(45);
		int sayi = s.computeOnServer(sv -> Totemler.canli().size());
		kontrol("sarj yokken ikinci totem dikilmez", sayi, sayi == 1);
		boolean mmDost = c.computeOnClient(mc -> minimapTotem(0, "gizli"));
		kontrol("minimap: dost gizli totem gorunur", mmDost ? 1 : 0, mmDost);
		c.takeScreenshot("gorus-totem-dikildi");

		// Oyuncu uzaklaşınca kuklayı totem gösterir
		s.runCommand("tp @p -40.5 -60 95.5 180 0");
		c.waitTicks(15);
		boolean[] g = s.computeOnServer(sv -> new boolean[] {Sis.goruyor(sv, "mavi", kukla(sv, kukla)), Sis.gizliMi("mavi", kukla(sv, kukla))});
		kontrol("uzaktayken kuklayi totem gosteriyor", g[0] ? 1 : 0, g[0] && !g[1]);
		// Totem kaldırılınca kukla sise girer (sunucu + istemci)
		int totemId = s.computeOnServer(sv -> Totemler.canli().getFirst().getId());
		s.runOnServer(sv -> Totemler.canli().getFirst().kill(sv.overworld()));
		c.waitTicks(12);
		boolean sisde = !istemcideVar(kukla);
		boolean sunucu = s.computeOnServer(sv -> Sis.goruyor(sv, "mavi", kukla(sv, kukla)));
		kontrol("totem yokken kukla siste (sunucu; istemcide hic yok)", sisde ? 1 : 0, sisde && !sunucu);

		// Gizli totem rakibe görünmez (ilk 3 sn hariç); kırmızı kontrol totemi açığa çıkarır ve kapatır (oyuncu uzakta)
		s.runCommand("tp @p -40.5 -60 95.5 180 0");
		int gizli = s.computeOnServer(sv -> {
			Totem t = Totemler.olustur(sv.overworld(), new Vec3(-40.5, -60, 36.5), "mavi", false, oyuncu(sv).getUUID(), 20 * 90);
			Minyon m = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.YAKIN, 600);
			m.setNoAi(true);
			m.snapTo(-38.5, -60, 34.5, 0, 0);
			return t.getId();
		});
		c.waitTicks(10);
		boolean ilk = s.computeOnServer(sv -> !Sis.gizliMi("kirmizi", (Totem) sv.overworld().getEntity(gizli)));
		c.waitTicks(60);
		boolean sonra = s.computeOnServer(sv -> Sis.gizliMi("kirmizi", (Totem) sv.overworld().getEntity(gizli)));
		boolean mavi = s.computeOnServer(sv -> Sis.goruyor(sv, "mavi", kukla(sv, kukla)));
		kontrol("gizli totem: ilk 3 sn rakip gorur, sonra gormez; kuklayi mavi gorur", sonra ? 1 : 0, ilk && sonra && mavi);
		s.runOnServer(sv -> Totemler.olustur(sv.overworld(), new Vec3(-36.5, -60, 30.5), "kirmizi", true, null, -1));
		c.waitTicks(10);
		boolean[] k = s.computeOnServer(sv -> {
			Totem t = (Totem) sv.overworld().getEntity(gizli);
			return new boolean[] {Sis.gizliMi("kirmizi", t), Totemler.kapali(t), Sis.goruyor(sv, "mavi", kukla(sv, kukla))};
		});
		kontrol("kontrol totemi: gizli totemi acar ve kapatir (kukla gorunmez olur)", k[0] ? 1 : 0, !k[0] && k[1] && !k[2]);
		c.takeScreenshot("gorus-kontrol-totemi");
		s.runOnServer(sv -> {
			for (Totem t : new ArrayList<>(Totemler.canli())) t.kill(sv.overworld());
			Minyonlar.sifirla();
		});

		// Rakip totemini kırma: görünmezken vurulamaz; mavi kontrol totemi açınca 3 vuruşta kırılır, +10 altın
		int rakip = s.computeOnServer(sv -> Totemler.olustur(sv.overworld(), new Vec3(-40.5, -60, 57.5), "kirmizi", false, null, 20 * 90).getId());
		s.runCommand("tp @p -40.5 -60 60.5 180 20");
		c.waitTicks(80);
		float can0 = s.computeOnServer(sv -> {
			Totem t = (Totem) sv.overworld().getEntity(rakip);
			OtomatikSaldiri.dene(oyuncu(sv), t);
			return t.getHealth();
		});
		c.waitTicks(30);
		float can1 = s.computeOnServer(sv -> ((Totem) sv.overworld().getEntity(rakip)).getHealth());
		kontrol("gorunmez rakip totemi vurulamaz", can1, can0 == 3 && can1 == 3);
		boolean[] rt = c.computeOnClient(mc -> new boolean[] {mc.level.getEntity(rakip) == null, minimapTotem(1, null)});
		kontrol("gorunmez rakip totemi: istemcide yok, minimapte yok", rt[0] ? 1 : 0, rt[0] && !rt[1]);
		s.runOnServer(sv -> Totemler.olustur(sv.overworld(), new Vec3(-42.5, -60, 62.5), "mavi", true, oyuncu(sv).getUUID(), -1));
		int altin0 = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin);
		c.waitTicks(20);
		c.takeScreenshot("gorus-rakip-totem");
		boolean[] rt2 = c.computeOnClient(mc -> new boolean[] {mc.level.getEntity(rakip) != null, minimapTotem(1, "gizli"), minimapTotem(0, "kontrol")});
		kontrol("acilan rakip totemi istemcide ve minimapte; dost kontrol totemi minimapte", rt2[0] ? 1 : 0, rt2[0] && rt2[1] && rt2[2]);
		int vurus = 0;
		for (int i = 0; i < 12; i++) {
			boolean canli = s.computeOnServer(sv -> {
				var t = sv.overworld().getEntity(rakip);
				if (t == null || !t.isAlive()) return false;
				OtomatikSaldiri.dene(oyuncu(sv), (Totem) t);
				return true;
			});
			if (!canli) break;
			vurus++;
			c.waitTicks(40);
		}
		int altin1 = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin);
		boolean kirildi = s.computeOnServer(sv -> sv.overworld().getEntity(rakip) == null);
		kontrol("acik rakip totemi 3 vurusta kirildi, +10 altin", altin1 - altin0, kirildi && vurus == 3 && altin1 - altin0 == 10);

		// Kontrol totemi: dükkânda 75 altın, en fazla 2 taşınır, sahada oyuncu başı 1
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		c.waitTicks(5);
		String[] al = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Mac.istatistik(p).altin = 300;
			return new String[] {String.valueOf(Dukkan.satinAl(p, Totemler.KONTROL)), String.valueOf(Dukkan.satinAl(p, Totemler.KONTROL)),
					String.valueOf(Dukkan.satinAl(p, Totemler.KONTROL)), String.valueOf(Mac.istatistik(p).altin)};
		});
		kontrol("kontrol totemi: 2 alinir (150 altin), ucuncu reddedilir", Integer.parseInt(al[3]),
				al[0].equals("null") && al[1].equals("null") && !al[2].equals("null") && al[3].equals("150"));
		s.runCommand("tp @p -40.5 -60 60.5 180 30");
		c.waitTicks(5);
		int[] kt = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			int yuva = Mac.istatistik(p).esyalar.indexOf(Totemler.KONTROL);
			Dukkan.kullan(p, yuva);
			return new int[] {yuva, Mac.istatistik(p).adetler[yuva]};
		});
		c.waitTicks(45);
		int[] kt2 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Dukkan.kullan(p, kt[0]);
			int benim = 0;
			for (Totem t : Totemler.canli()) if (t.kontrol() && p.getUUID().equals(t.sahip())) benim++;
			return new int[] {benim, Mac.istatistik(p).esyalar.get(kt[0]).isEmpty() ? 0 : 1};
		});
		kontrol("kontrol totemi dikildi; ikincisi eskisini kirar (sahada 1), yuva bosaldi", kt2[0], kt[1] == 1 && kt2[0] == 1 && kt2[1] == 0);
		c.waitTicks(5);
		c.takeScreenshot("gorus-kontrol-dikildi");
		s.runOnServer(sv -> {
			for (Totem t : new ArrayList<>(Totemler.canli())) t.kill(sv.overworld());
			kukla(sv, kukla).discard();
		});
	}

	// --- Kâhin Merceği (LoL Oracle Lens) ve görünmezlik -----------------------------------------------

	private void mercek() {
		// Değerler (wiki Oracle Lens V26.01): 8 sn, 5 sn bekleme, 2 şarj, dolum 160 sn (seviye 1), yarıçap 600 (seviye 1)
		double[] d = s.computeOnServer(sv -> new double[] {KahinMercegi.sureTick() / 20.0, KahinMercegi.beklemeTick() / 20.0, KahinMercegi.sarjMaks(),
				KahinMercegi.dolumTick(sv) / 20.0, KahinMercegi.yaricap(oyuncu(sv)) * LolVeri.birimBlok()});
		kontrol("mercek degerleri: 8 sn, 5 sn bekleme, 2 sarj, dolum 160 sn, yaricap 600", d[4],
				d[0] == 8 && d[1] == 5 && d[2] == 2 && d[3] == 160 && Math.abs(d[4] - 600) < 0.01);
		// Dükkânda tuş eşyasını merceğe çevir, iki şarj ver
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		c.waitTicks(3);
		String sec = s.computeOnServer(sv -> {
			String h = Dukkan.satinAl(oyuncu(sv), KahinMercegi.ID);
			Mac.istatistik(oyuncu(sv)).adetler[Totemler.YUVA] = 2;
			return String.valueOf(h);
		});
		kontrol("dukkanda tus esyasi kahin mercegi secildi", 0, sec.equals("null"));
		// Rakip gizli totemler: A ve B yarıçapta, C dışında; görünmez kırmızı kukla yarıçapta (oyuncunun görüşünde ama görünmez)
		int[] id = s.computeOnServer(sv -> {
			var l = sv.overworld();
			int a = Totemler.olustur(l, new Vec3(-80.5, -60, 62.5), "kirmizi", false, null, 20 * 90).getId();
			int b = Totemler.olustur(l, new Vec3(-84.5, -60, 65.5), "kirmizi", false, null, 20 * 90).getId();
			int cc = Totemler.olustur(l, new Vec3(-80.5, -60, 45.5), "kirmizi", false, null, 20 * 90).getId();
			Kukla k = Kukla.koy(l, new Vec3(-77.5, -60, 66.5), 0, "kirmizi", false);
			Gorunmezlik.ver(k, 20 * 60);
			return new int[] {a, b, cc, k.getId()};
		});
		s.runCommand("tp @p -80.5 -60 70.5 180 20");
		c.waitTicks(80); // gizli totemlerin ilk 3 saniyelik görünürlüğü geçsin
		boolean[] once = s.computeOnServer(sv -> new boolean[] {Sis.gizliMi("mavi", totem(sv, id[0])), Totemler.hedeflenebilir(oyuncu(sv), totem(sv, id[0])),
				Sis.gizliMi("mavi", kukla(sv, id[3])), Sis.goruyor(sv, "mavi", kukla(sv, id[3]))});
		boolean kuklaYok = !istemcideVar(id[3]);
		kontrol("once: rakip gizli totem gorunmez, hedef alinmaz; gorunmez kukla gorus menzilinde ama gizli (istemcide yok)", 0,
				once[0] && !once[1] && once[2] && !once[3] && kuklaYok);

		// " tuşu: dron
		c.getInput().pressKey(o -> SampiyonlarClient.TOTEM_TUSU);
		c.waitTicks(12);
		double[] m = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Totem a = totem(sv, id[0]), b = totem(sv, id[1]), cc = totem(sv, id[2]);
			return new double[] {KahinMercegi.aktif(p) ? 1 : 0, Mac.istatistik(p).adetler[Totemler.YUVA], KahinMercegi.acik(a) ? 1 : 0, KahinMercegi.acik(b) ? 1 : 0,
					KahinMercegi.acik(cc) ? 1 : 0, Totemler.kapali(a) ? 1 : 0, Sis.gizliMi("mavi", a) ? 1 : 0, Totemler.hedeflenebilir(p, a) ? 1 : 0,
					KahinMercegi.sezilenSayisi(p), Sis.gizliMi("mavi", kukla(sv, id[3])) ? 1 : 0, KahinMercegi.kalanTick(p)};
		});
		System.out.println("[GORUS] mercek ayrinti: " + java.util.Arrays.toString(m));
		kontrol("mercek: dron aktif, sarj 2 -> 1", m[1], m[0] == 1 && m[1] == 1);
		kontrol("mercek: yaricaptaki gizli totemler acik ve kapali, hedef alinir; disaridaki acik degil", m[2],
				m[2] == 1 && m[3] == 1 && m[4] == 0 && m[5] == 1 && m[6] == 0 && m[7] == 1);
		kontrol("mercek: gorunmez kukla sezilir (siluet) ama acilmaz", m[8], m[8] >= 1 && m[9] == 1);
		kontrol("mercek: 8 sn surer (kalan ~148 tick)", m[10], Math.abs(m[10] - (160 - 12)) <= 3);
		boolean acikIstemci = istemcideVar(id[0]);
		kontrol("mercekle acilan rakip totemi istemcide", acikIstemci ? 1 : 0, acikIstemci);
		c.takeScreenshot("gorus-mercek");
		// Bekleme: 5 sn dolmadan ikinci basış şarj harcamaz
		c.getInput().pressKey(o -> SampiyonlarClient.TOTEM_TUSU);
		c.waitTicks(3);
		int sarj = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).adetler[Totemler.YUVA]);
		kontrol("mercek: 5 sn beklemede ikinci basis sarj harcamaz", sarj, sarj == 1);
		// Açılan totem kırılır: 3 vuruş, +10 altın
		int altin0 = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin);
		int vurus = 0;
		for (int i = 0; i < 6; i++) {
			boolean canli = s.computeOnServer(sv -> {
				var t = sv.overworld().getEntity(id[0]);
				if (t == null || !t.isAlive()) return false;
				OtomatikSaldiri.dene(oyuncu(sv), (Totem) t);
				return true;
			});
			if (!canli) break;
			vurus++;
			c.waitTicks(35);
		}
		int altin1 = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin);
		boolean kirildi = s.computeOnServer(sv -> sv.overworld().getEntity(id[0]) == null);
		kontrol("mercekle acilan rakip totemi 3 vurusta kirildi, +10 altin", altin1 - altin0, kirildi && vurus == 3 && altin1 - altin0 == 10);
		// Dron bitince açıklık 2 sn daha sürer, sonra totem yine gizli
		for (int i = 0; i < 220 && s.computeOnServer(sv -> KahinMercegi.aktif(oyuncu(sv))); i++) c.waitTicks(1);
		boolean[] son = s.computeOnServer(sv -> new boolean[] {KahinMercegi.aktif(oyuncu(sv)), KahinMercegi.acik(totem(sv, id[1]))});
		c.waitTicks(50);
		boolean[] son2 = s.computeOnServer(sv -> new boolean[] {KahinMercegi.acik(totem(sv, id[1])), Sis.gizliMi("mavi", totem(sv, id[1]))});
		kontrol("dron bitti: acik totem 2 sn daha acik, sonra yine gizli", 0, !son[0] && son[1] && !son2[0] && son2[1]);

		// Gerçek görüş (LoL: kule alanı): mavi kule görünmez kuklayı açar, istemciye gelir
		s.runOnServer(sv -> {
			VadiNoktalari n = VadiNoktalari.get(sv);
			n.yapilar = new ArrayList<>(List.of(new VadiNoktalari.YapiNoktasi("mavi", "orta", "dis", -72.5, 66.5)));
			VadiNoktalari.kaydet(sv, n);
			com.kuzencraft.sampiyonlar.mac.Yapilar.kur(sv);
		});
		c.waitTicks(15);
		boolean kuleGorur = s.computeOnServer(sv -> Sis.goruyor(sv, "mavi", kukla(sv, id[3])) && !Sis.gizliMi("mavi", kukla(sv, id[3])));
		boolean geldi = istemcideVar(id[3]);
		kontrol("kule gercek gorusu: gorunmez kukla acilir (istemcide)", geldi ? 1 : 0, kuleGorur && geldi);
		c.takeScreenshot("gorus-gercek-gorus");
		s.runOnServer(sv -> {
			com.kuzencraft.sampiyonlar.mac.Yapilar.sifirla();
			VadiNoktalari n = VadiNoktalari.get(sv);
			n.yapilar = new ArrayList<>();
			VadiNoktalari.kaydet(sv, n);
			for (Totem t : new ArrayList<>(Totemler.canli())) t.kill(sv.overworld());
			Gorunmezlik.kaldir(kukla(sv, id[3]));
			kukla(sv, id[3]).discard();
			Mac.istatistik(oyuncu(sv)).esyalar.set(Totemler.YUVA, Totemler.GIZLI);
		});
	}

	// --- Kamuflaj ve yutma (Parti 16: Sis Nişancısı, Nehir Oburu) -------------------------------------------------------------

	private void kamuflaj() {
		// Harita sınırı içinde (Sis kuklaları yalnız orada işler). Kamufle kırmızı kukla: 12 blokta (açığa çıkarma 400 birim = 7,1 blok dışında) gizli ve istemcide yok; 4 bloğa gelince
		// açığa çıkar; uzaklaşınca yeniden gizlenir. Yutulan kukla görünmez, yutan görünür.
		int[] id = s.computeOnServer(sv -> {
			var l = sv.overworld();
			Kukla k = Kukla.koy(l, new Vec3(-60.5, -60, -100.5), 0, "kirmizi", false);
			com.kuzencraft.sampiyonlar.champion.Kamuflaj.ver(k, 20 * 60, LolVeri.blok(400));
			Kukla yutan = Kukla.koy(l, new Vec3(-56.5, -60, -100.5), 0, "kirmizi", false);
			Kukla yutulan = Kukla.koy(l, new Vec3(-54.5, -60, -100.5), 0, "kirmizi", false);
			com.kuzencraft.sampiyonlar.champion.Yutma.yut(yutan, yutulan, 20 * 60, false);
			return new int[] {k.getId(), yutan.getId(), yutulan.getId()};
		});
		s.runCommand("tp @p -60.5 -60 -88.5 180 10");
		c.waitTicks(30);
		boolean[] uzak = s.computeOnServer(sv -> new boolean[] {Sis.gizliMi("mavi", kukla(sv, id[0])), Sis.gizliMi("mavi", kukla(sv, id[1])),
				Sis.gizliMi("mavi", kukla(sv, id[2]))});
		boolean uzakIstemci = istemcideVar(id[0]), yutanIstemci = istemcideVar(id[1]), yutulanIstemci = istemcideVar(id[2]);
		kontrol("kamuflaj: 12 bloktaki kamufle rakip gizli (istemcide yok)", uzak[0] ? 1 : 0, uzak[0] && !uzakIstemci);
		kontrol("yutma: yutan gorunur, yutulan gizli (istemcide yok)", uzak[2] ? 1 : 0, !uzak[1] && yutanIstemci && uzak[2] && !yutulanIstemci);
		c.takeScreenshot("gorus-kamuflaj-uzak");
		s.runCommand("tp @p -60.5 -60 -96.5 180 10");
		boolean yakin = false;
		for (int i = 0; i < 30 && !yakin; i++) {
			c.waitTicks(1);
			yakin = istemcideVar(id[0]);
		}
		boolean yakinSunucu = s.computeOnServer(sv -> !Sis.gizliMi("mavi", kukla(sv, id[0])));
		kontrol("kamuflaj: 4 bloga gelen rakip aciga cikarir (istemcide)", yakin ? 1 : 0, yakin && yakinSunucu);
		c.takeScreenshot("gorus-kamuflaj-yakin");
		s.runCommand("tp @p -60.5 -60 -88.5 180 10");
		c.waitTicks(30);
		boolean yeniden = s.computeOnServer(sv -> Sis.gizliMi("mavi", kukla(sv, id[0])));
		kontrol("kamuflaj: uzaklasinca yeniden gizli", yeniden ? 1 : 0, yeniden);
		s.runOnServer(sv -> {
			com.kuzencraft.sampiyonlar.champion.Kamuflaj.kaldir(kukla(sv, id[0]));
			com.kuzencraft.sampiyonlar.champion.Yutma.cikar(kukla(sv, id[2]), kukla(sv, id[1]).position());
			for (int x : id) kukla(sv, x).discard();
		});
	}

	private static Totem totem(MinecraftServer sv, int id) {
		return (Totem) sv.overworld().getEntity(id);
	}

	// --- Çalılar --------------------------------------------------------------------------------------

	private void calilar() {
		// 7×7 uzun çimen (çalı) (-43..-37, 7..13); ortasında kırmızı kukla
		s.runCommand("fill -43 -60 7 -37 -60 13 minecraft:tall_grass[half=lower]");
		s.runCommand("fill -43 -59 7 -37 -59 13 minecraft:tall_grass[half=upper]");
		int kukla = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), new Vec3(-39.5, -60, 10.5), 0, "kirmizi", false).getId());
		// Çalının arkasında (dışında) ikinci kırmızı kukla: oyuncu-çalı-kukla aynı hizada
		int arka = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), new Vec3(-39.5, -60, 3.5), 0, "kirmizi", false).getId());
		s.runCommand("tp @p -39.5 -60 20.5 180 10");
		c.waitTicks(15);
		boolean[] d = s.computeOnServer(sv -> new boolean[] {Sis.goruyor(sv, "mavi", kukla(sv, kukla)),
				com.kuzencraft.sampiyonlar.mac.Cali.icinde(kukla(sv, kukla))});
		boolean istemci = !istemcideVar(kukla);
		kontrol("calidaki kukla disaridan gorunmez (menzilde, duvar yok; istemcide hic yok)", d[0] ? 1 : 0, !d[0] && d[1] && istemci);
		boolean[] a = s.computeOnServer(sv -> new boolean[] {Sis.goruyor(sv, "mavi", kukla(sv, arka)),
				com.kuzencraft.sampiyonlar.mac.Cali.icinde(kukla(sv, arka))});
		boolean arkaYok = !istemcideVar(arka);
		kontrol("calinin arkasindaki kukla gorunmez (kapali cali gorusu keser)", a[0] ? 1 : 0, !a[0] && !a[1] && arkaYok);
		c.takeScreenshot("gorus-cali-disaridan");
		// Çalıya giren oyuncu içeridekini görür
		s.runCommand("tp @p -41.5 -60 12.5 225 15");
		c.waitTicks(12);
		boolean ic = s.computeOnServer(sv -> Sis.goruyor(sv, "mavi", kukla(sv, kukla)));
		boolean icIstemci = istemcideGorunur(kukla);
		boolean arkaIc = s.computeOnServer(sv -> Sis.goruyor(sv, "mavi", kukla(sv, arka)));
		kontrol("caliya girince kukla gorunur (sunucu + istemci); calinin otesi de", ic ? 1 : 0, ic && icIstemci && arkaIc);
		c.takeScreenshot("gorus-cali-iceriden");
		// Çalıdaki oyuncuyu dışarıdaki kırmızı minyon göremez; oyuncu minyonu görür (içeriden dışarısı görülür)
		int minyon = s.computeOnServer(sv -> {
			Minyon m = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.YAKIN, 600);
			m.setNoAi(true);
			m.snapTo(-39.5, -60, 19.5, 180, 0);
			return m.getId();
		});
		c.waitTicks(12);
		boolean[] k = s.computeOnServer(sv -> new boolean[] {Sis.goruyor(sv, "kirmizi", oyuncu(sv)),
				Sis.goruyor(sv, "mavi", (Minyon) sv.overworld().getEntity(minyon))});
		kontrol("calidaki oyuncu disaridan gorunmez, o disariyi gorur", k[0] ? 1 : 0, !k[0] && k[1]);
		// Çalıdan saldırınca 2 sn açığa çıkar
		s.runOnServer(sv -> OtomatikSaldiri.dene(oyuncu(sv), kukla(sv, kukla)));
		c.waitTicks(12);
		boolean acik = s.computeOnServer(sv -> Sis.goruyor(sv, "kirmizi", oyuncu(sv)));
		c.waitTicks(50);
		boolean kapandi = !s.computeOnServer(sv -> Sis.goruyor(sv, "kirmizi", oyuncu(sv)));
		kontrol("calidan saldirinca 2 sn acikta, sonra yine gizli", acik ? 1 : 0, acik && kapandi);
		// Çalıdaki totem çalıyı açar: oyuncu dışarıdayken kukla görünür
		s.runCommand("tp @p -39.5 -60 20.5 180 10");
		s.runOnServer(sv -> Totemler.olustur(sv.overworld(), new Vec3(-42.5, -60, 8.5), "mavi", false, oyuncu(sv).getUUID(), 20 * 90));
		c.waitTicks(12);
		boolean totemle = s.computeOnServer(sv -> Sis.goruyor(sv, "mavi", kukla(sv, kukla)));
		boolean arkaTotem = s.computeOnServer(sv -> Sis.goruyor(sv, "mavi", kukla(sv, arka)));
		kontrol("calidaki totem: kukla ve calinin arkasi disaridan gorunur", totemle ? 1 : 0, totemle && arkaTotem);
		// Totemle görülen çalıdaki rakibin modeli de çizilir (önceden can çubuğu vardı, 2 blokluk çimen modeli örtüyordu):
		// istemcide var, sisde değil (çubuk + model) ve model çimenin önüne yaklaştırılır (çalı kenarı z=14, kukla z=10.5)
		float yaklas = c.computeOnClient(mc -> {
			var e = mc.level.getEntity(kukla);
			return e == null || Gorus.sisde(e) ? -1f : com.kuzencraft.sampiyonlar.client.CaliOnu.yaklasma(e, 1);
		});
		kontrol("totemle gorulen calidaki rakip cizilir: model cimenin onunde (yaklasma blok, >= 3.5)", Math.round(yaklas * 10),
				yaklas >= 3.5f);
		c.takeScreenshot("gorus-cali-totem");
		// Totemsiz: aynı kukla siste, istemciye gelmez → ne model ne çubuk
		s.runOnServer(sv -> {
			for (Totem t : new ArrayList<>(Totemler.canli())) t.kill(sv.overworld());
		});
		c.waitTicks(12);
		boolean totemsizYok = !istemcideVar(kukla) && !s.computeOnServer(sv -> Sis.goruyor(sv, "mavi", kukla(sv, kukla)));
		kontrol("totem kalkinca calidaki rakip hic cizilmez (model + cubuk; istemcide yok)", totemsizYok ? 1 : 0, totemsizYok);
		c.takeScreenshot("gorus-cali-totemsiz");
		s.runOnServer(sv -> {
			for (Totem t : new ArrayList<>(Totemler.canli())) t.kill(sv.overworld());
			Minyonlar.sifirla();
			kukla(sv, kukla).discard();
		});
		s.runCommand("fill -43 -60 7 -37 -59 13 minecraft:air");
		c.waitTicks(12);
		boolean calisiz = s.computeOnServer(sv -> Sis.goruyor(sv, "mavi", kukla(sv, arka)));
		boolean calisizIstemci = istemcideGorunur(arka);
		kontrol("cali kalkinca ayni kukla gorunur (engel calinin kendisiydi)", calisiz ? 1 : 0, calisiz && calisizIstemci);
		s.runOnServer(sv -> kukla(sv, arka).discard());
	}

	// --- Duvarlar -------------------------------------------------------------------------------------

	private void duvarlar() {
		int kukla = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), new Vec3(-39.5, -60, -36.5), 0, "kirmizi", false).getId());
		s.runCommand("tp @p -39.5 -60 -24.5 180 5");
		c.waitTicks(12);
		boolean once = s.computeOnServer(sv -> Sis.goruyor(sv, "mavi", kukla(sv, kukla)));
		s.runCommand("fill -45 -60 -30 -34 -56 -30 minecraft:stone");
		c.waitTicks(12);
		boolean duvar = s.computeOnServer(sv -> Sis.goruyor(sv, "mavi", kukla(sv, kukla)));
		boolean istemci = !istemcideVar(kukla);
		kontrol("tas duvar gorusu keser (menzilde; istemcide hic yok)", duvar ? 1 : 0, once && !duvar && istemci);
		c.takeScreenshot("gorus-duvar");
		s.runCommand("fill -45 -60 -30 -34 -56 -30 minecraft:glass");
		c.waitTicks(12);
		boolean cam = s.computeOnServer(sv -> Sis.goruyor(sv, "mavi", kukla(sv, kukla)));
		boolean camIstemci = istemcideGorunur(kukla);
		kontrol("cam gorusu kesmez", cam ? 1 : 0, cam && camIstemci);
		c.takeScreenshot("gorus-cam");
		// Alçak duvar (1 blok) göz hizasının altında kalır, kukla görünür
		s.runCommand("fill -45 -60 -30 -34 -56 -30 minecraft:air");
		s.runCommand("fill -45 -60 -30 -34 -60 -30 minecraft:stone");
		c.waitTicks(12);
		boolean alcak = s.computeOnServer(sv -> Sis.goruyor(sv, "mavi", kukla(sv, kukla)));
		kontrol("alcak duvarin ustunden gorulur", alcak ? 1 : 0, alcak);
		s.runCommand("fill -45 -60 -30 -34 -56 -30 minecraft:air");
		s.runOnServer(sv -> kukla(sv, kukla).discard());
	}

	// --- Yapraklar (LoL: ağaç ve süs bitkileri görüşü kesmez; arazi duvarı keser) ---------------------------------

	/**
	 * Totem (12 blok, menzilde) ile kırmızı kukla arasına sırayla: yapraklı ağaç (taç yerden 1 blok yukarıda), 2 blokluk süs
	 * çalısı, 4 blokluk yaprak çiti (bu haritada orman duvarı), taş duvar. Oyuncu uzakta (görüş yalnız totemden).
	 */
	private void yapraklar() {
		s.runCommand("tp @p -40.5 -60 -24.5 180 5");
		int[] id = s.computeOnServer(sv -> new int[] {
				Kukla.koy(sv.overworld(), new Vec3(-75.5, -60, -45.5), 0, "kirmizi", false).getId(),
				Totemler.olustur(sv.overworld(), new Vec3(-75.5, -60, -33.5), "mavi", false, oyuncu(sv).getUUID(), 20 * 90).getId()});
		c.waitTicks(12);
		boolean acik = s.computeOnServer(sv -> Sis.goruyor(sv, "mavi", kukla(sv, id[0])));
		// Ağaç: gövde ışının yanında, taç (y -59..-56) ışının üstüne/içine sarkıyor, altı boş
		s.runCommand("fill -81 -59 -41 -70 -56 -37 minecraft:oak_leaves[persistent=true]");
		s.runCommand("fill -80 -59 -39 -80 -55 -39 minecraft:oak_log");
		c.waitTicks(12);
		boolean agac = s.computeOnServer(sv -> Sis.goruyor(sv, "mavi", kukla(sv, id[0])));
		boolean agacMm = s.computeOnServer(sv -> !Sis.gizliMi("mavi", kukla(sv, id[0])));
		boolean agacIstemci = istemcideGorunur(id[0]);
		kontrol("totem yaprakli agacin arkasindaki kuklayi gorur (sunucu, minimap, istemci)", agac ? 1 : 0, acik && agac && agacMm && agacIstemci);
		c.takeScreenshot("gorus-yaprak-agac");
		s.runCommand("fill -81 -60 -41 -70 -55 -37 minecraft:air");
		// Alçak süs çalısı (2 blok): üstünden bakılır
		s.runCommand("fill -78 -60 -39 -73 -59 -39 minecraft:oak_leaves[persistent=true]");
		c.waitTicks(12);
		boolean calilik = s.computeOnServer(sv -> Sis.goruyor(sv, "mavi", kukla(sv, id[0])));
		kontrol("2 blokluk yaprak susu gorusu kesmez", calilik ? 1 : 0, calilik);
		// Yaprak çiti (4 blok, yerden yükselen): duvar sayılır
		s.runCommand("fill -78 -60 -39 -73 -57 -39 minecraft:oak_leaves[persistent=true]");
		c.waitTicks(12);
		boolean cit = s.computeOnServer(sv -> Sis.goruyor(sv, "mavi", kukla(sv, id[0])));
		kontrol("4 blokluk yaprak citi (orman duvari) gorusu keser", cit ? 1 : 0, !cit);
		// Taş duvar: keser
		s.runCommand("fill -78 -60 -39 -73 -57 -39 minecraft:stone");
		c.waitTicks(12);
		boolean tas = s.computeOnServer(sv -> Sis.goruyor(sv, "mavi", kukla(sv, id[0])));
		boolean tasIstemci = !istemcideVar(id[0]);
		kontrol("totem tas duvarin arkasini gormez (istemcide hic yok)", tas ? 1 : 0, !tas && tasIstemci);
		s.runCommand("fill -78 -60 -39 -73 -57 -39 minecraft:air");
		s.runOnServer(sv -> {
			kukla(sv, id[0]).discard();
			for (Totem t : new ArrayList<>(Totemler.canli())) t.kill(sv.overworld());
		});
	}

	// --- Sesler, parçacıklar, yetenek efektleri ----------------------------------------------------

	private void sesVeEfekt() {
		// Oyuncu (-100, 0), kuzeye bakıyor; sis noktası 50 blok kuzeyde (menzil 1350 ≈ 24.5 blok), görünen nokta 10 blok
		s.runCommand("tp @p -100.5 -60 0.5 180 0");
		c.waitTicks(12);
		Vec3 sis = new Vec3(-100.5, -60, -49.5), acik = new Vec3(-100.5, -60, -9.5);
		boolean[] n = s.computeOnServer(sv -> new boolean[] {Sis.izleyenAlir(oyuncu(sv), sis), Sis.izleyenAlir(oyuncu(sv), acik)});
		kontrol("nokta gorusu: 50 blok uzak sisli, 10 blok gorunur", n[0] ? 1 : 0, !n[0] && n[1]);

		// Konumlu ses (çan, 64 blok; Sesler.sinirsiz: mesafe sınırı dışı, yalnız sis ölçülür): sis noktasındaki gitmez, görünen noktadaki gider (PlayerList.broadcast yolu)
		int[] ses = s.computeOnServer(sv -> {
			var l = sv.overworld();
			int e0 = Sis.engellenenSes;
			com.kuzencraft.sampiyonlar.mac.Sesler.sinirsiz(() -> l.playSound(null, sis.x, sis.y, sis.z, net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(), net.minecraft.sounds.SoundSource.BLOCKS, 4F, 1F));
			int e1 = Sis.engellenenSes;
			com.kuzencraft.sampiyonlar.mac.Sesler.sinirsiz(() -> l.playSound(null, acik.x, acik.y, acik.z, net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(), net.minecraft.sounds.SoundSource.BLOCKS, 4F, 1F));
			return new int[] {e1 - e0, Sis.engellenenSes - e1};
		});
		kontrol("ses: sisteki gonderilmedi (1), gorunen gonderildi (0 engel)", ses[0], ses[0] == 1 && ses[1] == 0);

		// Parçacık (512 blok sınırıyla): sendParticles kaç oyuncuya gönderdiğini döndürür
		int[] par = s.computeOnServer(sv -> {
			var l = sv.overworld();
			var f = net.minecraft.core.particles.ParticleTypes.FLAME;
			return new int[] {l.sendParticles(f, true, true, sis.x, sis.y + 1, sis.z, 1, 0, 0, 0, 0),
					l.sendParticles(f, true, true, acik.x, acik.y + 1, acik.z, 1, 0, 0, 0, 0)};
		});
		kontrol("parcacik: sisteki 0 oyuncuya, gorunen 1 oyuncuya", par[0], par[0] == 0 && par[1] == 1);

		// Takım tozu (İ12: tick sonunda toplu TozPayload): 27 blok kuzeydeki (vanilla 32 menzilinde ama sisli) nokta gitmez
		Vec3 sisYakin = new Vec3(-100.5, -59, -26.5);
		int[] toz0 = s.computeOnServer(sv -> {
			var l = sv.overworld();
			com.kuzencraft.sampiyonlar.champion.Takimlar.tozGoreli(l, "kirmizi", 0x5AA0FF, 0xFF5A5A, 1.2F, sisYakin.x, sisYakin.y, sisYakin.z, 1, 0, 0, 0);
			com.kuzencraft.sampiyonlar.champion.Takimlar.tozGoreli(l, "kirmizi", 0x5AA0FF, 0xFF5A5A, 1.2F, acik.x, acik.y + 1, acik.z, 1, 0, 0, 0);
			return new int[] {com.kuzencraft.sampiyonlar.champion.TozTamponu.yollananNokta, Sis.izleyenAlir(oyuncu(sv), sisYakin) ? 1 : 0};
		});
		c.waitTicks(2);
		int toz = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.champion.TozTamponu.yollananNokta) - toz0[0];
		kontrol("takim tozu: sisteki (32 blok icinde) gitmez, gorunen gider (1 nokta)", toz, toz0[1] == 0 && toz == 1);

		// Yer efekti: sisteki istemciye gelmez, görünen gelir; sisten görüşe uzanan ışın gelir, tamamen sisteki gelmez
		int[] yer = s.computeOnServer(sv -> new int[] {
				com.kuzencraft.sampiyonlar.champion.GorselEfekt.yer(sv.overworld(), com.kuzencraft.sampiyonlar.champion.champions.KaraBuyucu.STIL_KB_YANIK, sis, 2, 100),
				com.kuzencraft.sampiyonlar.champion.GorselEfekt.yer(sv.overworld(), com.kuzencraft.sampiyonlar.champion.champions.KaraBuyucu.STIL_KB_YANIK, acik, 2, 100),
				com.kuzencraft.sampiyonlar.champion.GorselEfekt.isin(sv.overworld(), com.kuzencraft.sampiyonlar.champion.champions.IsikBuyucusu.STIL_IB_UYARI_CIZGI,
						sis.add(-5, 1, 0), sis.add(5, 1, 0), 0.3, 100),
				com.kuzencraft.sampiyonlar.champion.GorselEfekt.isin(sv.overworld(), com.kuzencraft.sampiyonlar.champion.champions.IsikBuyucusu.STIL_IB_UYARI_CIZGI,
						sis.add(0, 1, 0), acik.add(0, 1, 0), 0.3, 100)});
		c.waitTicks(5);
		boolean[] ye = c.computeOnClient(mc -> new boolean[] {com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru.kimlikVar(yer[0]),
				com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru.kimlikVar(yer[1]),
				com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru.kimlikVar(yer[2]),
				com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru.kimlikVar(yer[3])});
		kontrol("efekt: sisteki yer/isin istemcide yok; gorunen yer ve gorus alanina uzanan isin var", ye[0] || ye[2] ? 1 : 0,
				!ye[0] && ye[1] && !ye[2] && ye[3]);

		// Sisten atılan mermi (0.5 blok/tick, oyuncuya doğru): ilk görünen noktaya varınca istemciye gelir
		double[] m = s.computeOnServer(sv -> {
			Vec3 bas = sis.add(0, 1, 0);
			int id = com.kuzencraft.sampiyonlar.champion.GorselEfekt.mermi(sv.overworld(), com.kuzencraft.sampiyonlar.champion.champions.KaraBuyucu.STIL_KB_DARBE,
					bas, new Vec3(0, 0, 1), 0.5, 50, 0.5, null);
			double d = -1;
			for (double k = 1; k <= 50 && d < 0; k++) if (Sis.noktaGoruyor("mavi", sv.overworld(), bas.add(0, 0, k))) d = k;
			return new double[] {id, d, com.kuzencraft.sampiyonlar.champion.GorselEfekt.bekleyenSayisi()};
		});
		int mid = (int) m[0], beklenen = (int) Math.floor(m[1] / 0.5);
		int geldi = -1;
		for (int i = 1; i <= beklenen + 20; i++) {
			c.waitTicks(1);
			if (c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru.kimlikVar(mid))) {
				geldi = i;
				break;
			}
		}
		kontrol("mermi: sisten atilan, gorus sinirina (" + (int) m[1] + " blok) varinca gelir; gelis tick'i (beklenen " + beklenen + ")",
				geldi, m[2] >= 1 && m[1] > 20 && geldi >= beklenen - 2 && geldi <= beklenen + 4);
		c.takeScreenshot("gorus-sisten-mermi");
		// Görüşe girmeden biten mermi hiç gelmez
		int[] bitenB = s.computeOnServer(sv -> {
			int id = com.kuzencraft.sampiyonlar.champion.GorselEfekt.mermi(sv.overworld(), com.kuzencraft.sampiyonlar.champion.champions.KaraBuyucu.STIL_KB_DARBE,
					sis.add(0, 1, 0), new Vec3(0, 0, 1), 0.5, 50, 0.5, null);
			int alici = com.kuzencraft.sampiyonlar.champion.GorselEfekt.aliciSayisi(id);
			com.kuzencraft.sampiyonlar.champion.GorselEfekt.bitir(sv.overworld(), id, sis.add(0, 1, 3));
			return new int[] {id, alici};
		});
		int bitenId = bitenB[0];
		kontrol("mermi: sisteki merminin alicisi yok (bitis konumu da kimseye gitmez)", bitenB[1], bitenB[1] == 0);
		c.waitTicks(beklenen + 10);
		boolean biten = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru.kimlikVar(bitenId));
		kontrol("mermi: siste biten (carpip duran) mermi hic gelmez", biten ? 1 : 0, !biten);
	}

	// --- Sonradan görüşe giren süren efektler, güncel nokta görüşü --------------------------------------

	private void gecGorus() {
		s.runCommand("tp @p -100.5 -60 0.5 180 0");
		c.waitTicks(12);
		Vec3 sis = new Vec3(-100.5, -60, -49.5);
		// Güncel nokta görüşü: ışınlanmadan sonraki ilk tick'te, araya birim görüşü hesabı (5 tick'te bir) girmeden yeni yerden
		// görülür (eski kod son hesabın kaynaklarını kullanır, görmezdi). Nokta görüşü tick başına önbellekli: aynı tick içindeki
		// sorgu o tick'in kaynaklarını kullanır, bu yüzden ölçüm tick sınırında. Hesap araya girerse ölçüm kanıt değil: yeniden.
		int anlik = -1, deneme = 0;
		while (anlik < 0 && deneme++ < 6) {
			s.runCommand("tp @p -100.5 -60 0.5 180 0");
			c.waitTicks(7);
			int[] h0 = s.computeOnServer(sv -> {
				oyuncu(sv).teleportTo(-100.5, -60, -40.5);
				return new int[] {Sis.sonHesapTick(), sv.getTickCount()};
			});
			c.waitTicks(1);
			int[] r = s.computeOnServer(sv -> new int[] {Sis.izleyenAlir(oyuncu(sv), sis) ? 1 : 0, Sis.sonHesapTick(), sv.getTickCount()});
			// Geçerli ölçüm: sunucu en az bir tick ilerledi (önbellek yenilendi) ve arada birim görüşü hesabı yok
			if (r[1] == h0[0] && r[2] > h0[1]) anlik = r[0];
		}
		kontrol("gec gorus: isinlanmadan sonraki tick'te, sis hesabindan once nokta gorusu guncel (" + deneme + " deneme)", anlik,
				anlik == 1);
		s.runCommand("tp @p -100.5 -60 0.5 180 0");
		c.waitTicks(12);
		// Sisteki uzun alan (10 sn) ve sisteki rakip kuklaya bağlı varlık efekti: başta gelmez
		int[] ilk = s.computeOnServer(sv -> {
			var l = sv.overworld();
			Kukla k = Kukla.koy(l, sis.add(3, 0, 0), 0, "kirmizi", false);
			return new int[] {k.getId(), sv.getTickCount()};
		});
		c.waitTicks(8);
		int[] ef = s.computeOnServer(sv -> new int[] {
				com.kuzencraft.sampiyonlar.champion.GorselEfekt.yer(sv.overworld(), com.kuzencraft.sampiyonlar.champion.champions.KaraMelek.STIL_KR_HAVUZ, sis, 2.5, 200),
				com.kuzencraft.sampiyonlar.champion.GorselEfekt.varlik(sv.overworld(), com.kuzencraft.sampiyonlar.champion.champions.KaraMelek.STIL_KR_KOK,
						sv.overworld().getEntity(ilk[0]), 1, 200),
				sv.getTickCount(), com.kuzencraft.sampiyonlar.champion.GorselEfekt.surenSayisi()});
		c.waitTicks(6);
		boolean[] once = c.computeOnClient(mc -> new boolean[] {com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru.kimlikVar(ef[0]),
				com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru.kimlikVar(ef[1])});
		kontrol("gec gorus: sisteki alan ve sisteki kuklanin efekti baslangicta gelmez (izlenen suren efekt sayisi)", ef[3],
				!once[0] && !once[1] && ef[3] >= 2);
		s.runCommand("tp @p -100.5 -60 -40.5 180 0");
		int g0 = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.champion.GorselEfekt.gecGonderilen);
		int alanGeldi = -1, varlikGeldi = -1;
		for (int i = 1; i <= 25 && (alanGeldi < 0 || varlikGeldi < 0); i++) {
			c.waitTicks(1);
			boolean[] v = c.computeOnClient(mc -> new boolean[] {com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru.kimlikVar(ef[0]),
					com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru.kimlikVar(ef[1])});
			if (v[0] && alanGeldi < 0) alanGeldi = i;
			if (v[1] && varlikGeldi < 0) varlikGeldi = i;
		}
		kontrol("gec gorus: sisten gorus alanina giren alan efekti gelir (tick, <= 8)", alanGeldi, alanGeldi > 0 && alanGeldi <= 8);
		kontrol("gec gorus: gorunur olan kuklanin varlik efekti gelir (tick, <= 12)", varlikGeldi, varlikGeldi > 0 && varlikGeldi <= 12);
		int gecen = s.computeOnServer(sv -> sv.getTickCount() - ef[2]);
		int yas = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru.yas(ef[0]));
		kontrol("gec gorus: alan kalan suresiyle gelir (istemci yasi ~ gecen " + gecen + " tick)", yas, Math.abs(yas - gecen) <= 4);
		c.takeScreenshot("gorus-gec-alan");
		int g1 = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.champion.GorselEfekt.gecGonderilen);
		c.waitTicks(20);
		int[] son = s.computeOnServer(sv -> new int[] {com.kuzencraft.sampiyonlar.champion.GorselEfekt.gecGonderilen - g1,
				com.kuzencraft.sampiyonlar.champion.GorselEfekt.aliciSayisi(ef[0])});
		kontrol("gec gorus: bir kez gonderilir (" + (g1 - g0) + " gec gonderim, sonra tekrar yok; alici sayisi)", son[0],
				g1 - g0 >= 2 && son[0] == 0 && son[1] == 1);
		s.runOnServer(sv -> {
			com.kuzencraft.sampiyonlar.champion.GorselEfekt.bitir(sv.overworld(), ef[0], sis);
			com.kuzencraft.sampiyonlar.champion.GorselEfekt.bitir(sv.overworld(), ef[1], sis);
			var k = sv.overworld().getEntity(ilk[0]);
			if (k != null) k.discard();
		});
		c.waitTicks(3);
		boolean yok = !c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru.kimlikVar(ef[0]));
		kontrol("gec gorus: gec gelen alan bitirilince istemciden kalkar", yok ? 1 : 0, yok);
	}

	/** Rakip kule her zaman görünür: çevresi sisteyken de kendi atış sesi gelir; aynı noktadaki başka kaynaklı ses gelmez. */
	private void kuleSesi() {
		s.runCommand("tp @p -100.5 -60 0.5 180 0");
		c.waitTicks(12);
		int kule = s.computeOnServer(sv -> {
			VadiNoktalari n = VadiNoktalari.get(sv);
			n.yapilar = new ArrayList<>(List.of(new VadiNoktalari.YapiNoktasi("kirmizi", "orta", "dis", -100.5, -40.5)));
			VadiNoktalari.kaydet(sv, n);
			com.kuzencraft.sampiyonlar.mac.Yapilar.kur(sv);
			return com.kuzencraft.sampiyonlar.mac.Yapilar.hepsi().getFirst().getId();
		});
		c.waitTicks(12);
		boolean gorunur = istemcideVar(kule);
		int[] ses = s.computeOnServer(sv -> {
			var l = sv.overworld();
			var k = l.getEntity(kule);
			boolean sisli = !Sis.noktaGoruyor("mavi", l, k.position().add(k.getBbWidth() / 2 + 3, 1, 0));
			int e0 = Sis.engellenenSes;
			// Kule.at ile aynı: tepesinde, yapı kaynaklı (Sis.yapidan); ses 64 blok duyulsun diye yüksek
			// Sesler.sinirsiz: 40 blok ötedeki kule; mesafe sınırı (24 blok) değil, sis kuralı ölçülüyor
			com.kuzencraft.sampiyonlar.mac.Sesler.sinirsiz(() -> Sis.yapidan(() -> l.playSound(null, k.getX(), k.getY() + k.getBbHeight(), k.getZ(), net.minecraft.sounds.SoundEvents.BLAZE_SHOOT,
					net.minecraft.sounds.SoundSource.HOSTILE, 4F, 0.6F)));
			int e1 = Sis.engellenenSes;
			// Aynı noktada yapı kaynaklı olmayan ses (kulenin dibindeki sisteki rakip): muafiyet konuma göre değil, gelmez
			com.kuzencraft.sampiyonlar.mac.Sesler.sinirsiz(() -> l.playSound(null, k.getX(), k.getY() + k.getBbHeight(), k.getZ(), net.minecraft.sounds.SoundEvents.BLAZE_SHOOT,
					net.minecraft.sounds.SoundSource.HOSTILE, 4F, 0.6F));
			return new int[] {e1 - e0, Sis.engellenenSes - e1, sisli ? 1 : 0, (int) Math.round(oyuncu(sv).distanceTo(k)),
					(int) Math.round(k.getBbWidth() * 10)};
		});
		System.out.println("[GORUS] kule sesi ayrinti: gorunur=" + gorunur + " tepe engel=" + ses[0] + " yapi-disi engel=" + ses[1]
				+ " yan sisli=" + ses[2] + " genislik=" + ses[4]);
		kontrol("kule sesi: " + ses[3] + " blok uzaktaki rakip kule istemcide var, cevresi sisli; atis sesi gelir (0 engel), "
				+ "ayni noktadaki yapi kaynakli olmayan ses gelmez (1)", ses[0], gorunur && ses[2] == 1 && ses[0] == 0 && ses[1] == 1);
		s.runOnServer(sv -> {
			com.kuzencraft.sampiyonlar.mac.Yapilar.sifirla();
			VadiNoktalari n = VadiNoktalari.get(sv);
			n.yapilar = new ArrayList<>();
			VadiNoktalari.kaydet(sv, n);
		});
	}

	// --- Hilesiz sis ----------------------------------------------------------------------------------

	/** @return maç bitince istemciye geri gelmesi gereken, sisteki bir kırmızı kukla */
	private int hilesiz() {
		// Üslerden uzak: oyuncu (-40, -80); rakip minyon 40 blok kuzeyde (takip menzili 160 blok: vanilla gönderirdi)
		s.runCommand("tp @p -40.5 -60 -80.5 180 0");
		c.waitTicks(5);
		int[] id = s.computeOnServer(sv -> {
			Minyon r = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.YAKIN, 600);
			r.setNoAi(true);
			r.snapTo(-40.5, -60, -120.5, 0, 0);
			Minyon d = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, 600);
			d.setNoAi(true);
			d.snapTo(-80.5, -60, -80.5, 0, 0);
			Kukla k = Kukla.koy(sv.overworld(), new Vec3(-100.5, -60, -110.5), 0, "kirmizi", false);
			return new int[] {r.getId(), d.getId(), k.getId()};
		});
		c.waitTicks(12);
		boolean[] ilk = c.computeOnClient(mc -> new boolean[] {mc.level.getEntity(id[0]) == null, mc.level.getEntity(id[1]) != null,
				mc.level.getEntity(id[2]) == null});
		double uzak = s.computeOnServer(sv -> (double) oyuncu(sv).distanceTo(sv.overworld().getEntity(id[0])));
		kontrol("hilesiz: sisteki rakip minyon ve kukla istemcide hic yok, uzak dost minyon var (blok)", uzak,
				ilk[0] && ilk[1] && ilk[2] && uzak > 35);
		// Oyuncu yaklaşınca (15 blok, görüşte) minyon hemen gelir
		s.runCommand("tp @p -40.5 -60 -105.5 180 0");
		int tick = -1;
		for (int i = 1; i <= 20; i++) {
			c.waitTicks(1);
			if (istemcideVar(id[0])) {
				tick = i;
				break;
			}
		}
		kontrol("hilesiz: gorunur olunca istemciye gelme suresi (tick, <= 10)", tick, tick > 0 && tick <= 10);
		c.takeScreenshot("gorus-hilesiz-geldi");
		// Uzaklaşınca yine silinir
		s.runCommand("tp @p -40.5 -60 -80.5 180 0");
		int gitti = -1;
		for (int i = 1; i <= 20; i++) {
			c.waitTicks(1);
			if (!istemcideVar(id[0])) {
				gitti = i;
				break;
			}
		}
		kontrol("hilesiz: sise girince istemciden silinme suresi (tick, <= 10)", gitti, gitti > 0 && gitti <= 10);
		// Rakip gizli totem yanı başında bile (ilk 3 sn'den sonra) istemciye gelmez
		int totem = s.computeOnServer(sv -> Totemler.olustur(sv.overworld(), new Vec3(-40.5, -60, -84.5), "kirmizi", false, null, 20 * 90).getId());
		c.waitTicks(10);
		boolean once = istemcideVar(totem);
		c.waitTicks(70);
		boolean sonra = istemcideVar(totem);
		boolean mm = c.computeOnClient(mc -> minimapTotem(1, null));
		kontrol("hilesiz: rakip gizli totem ilk 3 sn gelir, sonra istemciden ve minimapten silinir", sonra ? 1 : 0, once && !sonra && !mm);
		c.takeScreenshot("gorus-hilesiz-totem");
		s.runOnServer(sv -> {
			for (Totem t : new ArrayList<>(Totemler.canli())) t.kill(sv.overworld());
			Minyonlar.sifirla();
		});
		return id[2];
	}

	// --- Uzakta kampa vuran rakip (minimap sızıntısı) ------------------------------------------------

	/**
	 * Sisteki rakip şampiyon (oyuncu listesinde FakePlayer: minimap/sis gerçek oyuncu gibi işler) uzaktaki bir orman canavarına
	 * temel saldırı yapar: mavinin sisinde kalır (sunucu gizli listesi, minimap paketi, istemci dünyası). Eskiden her temel
	 * saldırı saldıranı 2 sn bütün rakip takıma açıyordu. Görüş alanına girince görünür.
	 */
	private void kampSaldirisi() {
		s.runCommand("tp @p -100.5 -60 -105.5 180 0");
		c.waitTicks(20);
		Mac.oyunSuresiAyarla(68 * 20);
		int canavar = -1;
		for (int i = 0; i < 20 && canavar < 0; i++) {
			c.waitTicks(1);
			canavar = s.computeOnServer(sv -> {
				for (var k : com.kuzencraft.sampiyonlar.mac.Orman.kamplar()) for (var u : k.uyeler()) if (u.isAlive()) return u.getId();
				return -1;
			});
		}
		kontrol("kamp: kurbaga dogdu", canavar, canavar >= 0);
		if (canavar < 0) return;
		int cid = canavar;
		// Oyuncu 45 blok uzakta (şampiyon görüşü 1350 birim ≈ 24 blok), arada duvar yok
		int rakip = s.computeOnServer(sv -> {
			var l = sv.overworld();
			var k = l.getEntity(cid);
			// Bot gibi: Fabric FakePlayer takımını (getTeam) döndürmez; yoksa katılımcı sayılmaz (sis/minimap dışı kalır)
			FakePlayer f = new FakePlayer(l, new GameProfile(UUID.fromString("00000000-0000-0000-0000-0000000ca3b1"), "KampSahte")) {
				@Override
				public net.minecraft.world.scores.PlayerTeam getTeam() {
					return level().getScoreboard().getPlayersTeam(getScoreboardName());
				}
			};
			f.snapTo(k.getX() + 1.2, k.getY(), k.getZ(), 90, 0);
			var liste = sv.getPlayerList();
			liste.broadcastAll(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(f)));
			liste.getPlayers().add(f);
			liste.getPlayersByUUID().put(f.getUUID(), f);
			l.addNewPlayer(f);
			com.kuzencraft.sampiyonlar.champion.Takimlar.katil(f, "kirmizi");
			Mac.testSatiri(f.getUUID(), "kirmizi", "KampSahte", ""); // maç kadrosuna da (takım yetmez, M1): sis/minimap katılımcı saysın
			com.kuzencraft.sampiyonlar.champion.AbilityManager.sampiyonSec(f, com.kuzencraft.sampiyonlar.champion.ChampionRegistry.get("tas_dev"));
			return f.getId();
		});
		c.waitTicks(25);
		boolean onceGizli = s.computeOnServer(sv -> Sis.gizliMi("mavi", (ServerPlayer) sv.overworld().getEntity(rakip)));
		float[] can = s.computeOnServer(sv -> {
			var k = (net.minecraft.world.entity.LivingEntity) sv.overworld().getEntity(cid);
			float c0 = k.getHealth();
			OtomatikSaldiri.dene((ServerPlayer) sv.overworld().getEntity(rakip), k);
			return new float[] {c0, k.getHealth(), oyuncu(sv).distanceTo(k)};
		});
		kontrol("kamp: sisteki rakip " + Math.round(can[2]) + " blok uzaktaki canavara vurdu (can " + Math.round(can[0]) + " -> "
				+ Math.round(can[1]) + "), once gizli", can[1], can[1] < can[0] && onceGizli);
		// Açığa çıkma 2 sn sürerdi: hesap (5 tick) ve minimap (10 tick) en az iki kez yenilensin
		boolean gizli = true, mmYok = true, istemciYok = true;
		for (int i = 0; i < 4; i++) {
			c.waitTicks(10);
			gizli &= s.computeOnServer(sv -> Sis.gizliMi("mavi", (ServerPlayer) sv.overworld().getEntity(rakip)));
			mmYok &= !c.computeOnClient(mc -> minimapte(rakip));
			istemciYok &= !istemcideVar(rakip);
		}
		kontrol("kamp: kampa vuran sisteki rakip aciga cikmaz (sunucu gizli / minimapte yok / istemcide yok)", gizli ? 1 : 0,
				gizli && mmYok && istemciYok);
		c.takeScreenshot("gorus-kamp-saldirisi");
		// Görüş alanına girince (10 blok) görünür: sunucu, minimap, istemci
		s.runCommand("tp @p -100.5 -60 -140.5 180 0");
		boolean mm = false, ist = false;
		for (int i = 0; i < 40 && !(mm && ist); i++) {
			c.waitTicks(1);
			mm = c.computeOnClient(mc -> minimapte(rakip));
			ist = istemcideVar(rakip);
		}
		boolean gor = !s.computeOnServer(sv -> Sis.gizliMi("mavi", (ServerPlayer) sv.overworld().getEntity(rakip)));
		kontrol("kamp: gorus alanina girince rakip gorunur (sunucu / minimap / istemci)", gor ? 1 : 0, gor && mm && ist);
		s.runOnServer(sv -> {
			ServerPlayer f = (ServerPlayer) sv.overworld().getEntity(rakip);
			com.kuzencraft.sampiyonlar.champion.AbilityManager.sampiyonSec(f, null);
			com.kuzencraft.sampiyonlar.champion.Takimlar.katil(f, null);
			Mac.testSatiri(f.getUUID(), null, null, null);
			f.level().removePlayerImmediately(f, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
			var liste = sv.getPlayerList();
			liste.getPlayers().remove(f);
			liste.getPlayersByUUID().remove(f.getUUID());
			liste.broadcastAll(new net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket(List.of(f.getUUID())));
			com.kuzencraft.sampiyonlar.champion.AbilityManager.durumuAt(f.getUUID());
			com.kuzencraft.sampiyonlar.mac.Orman.sifirla(sv);
		});
	}

	/** Minimapte bu kimlikte birim var mı? */
	private static boolean minimapte(int id) {
		for (MinimapPayload.Birim b : MinimapHud.durum().birimler()) if (b.id() == id) return true;
		return false;
	}

	private boolean istemcideVar(int id) {
		return c.computeOnClient(mc -> mc.level.getEntity(id) != null);
	}

	/** İstemci dünyasında var ve sis yüzünden çizimi kesilmemiş. */
	private boolean istemcideGorunur(int id) {
		return c.computeOnClient(mc -> mc.level.getEntity(id) != null && !Gorus.sisde(mc.level.getEntity(id)));
	}

	/** Minimapte bu takımın (0 mavi, 1 kırmızı) totemi var mı? @param tur "gizli" / "kontrol"; null = herhangi */
	private static boolean minimapTotem(int takim, String tur) {
		for (MinimapPayload.Birim b : MinimapHud.durum().birimler()) {
			if (b.tur() == MinimapPayload.TOTEM && b.takim() == takim && (tur == null || tur.equals(b.sampiyon()))) return true;
		}
		return false;
	}

	private static Kukla kukla(MinecraftServer sv, int id) {
		return (Kukla) sv.overworld().getEntity(id);
	}
}
