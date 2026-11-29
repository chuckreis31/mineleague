package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.BotTakim;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Nexus;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;

/**
 * Botlar maçı bitirebiliyor mu (hazır Vadi haritası): rakip nexus korunurken botun hedefi değil; orta koridorun kuleleri,
 * inhibitörü ve iki nexus kulesi yıkılınca nexus açılır → takımın grup kuşatma hedefi ({@link BotTakim}) rakip nexus olur,
 * yakındaki yakın dövüşçü bot bariyer halkasının dibine yürüyüp nexusa vurur (can düşer), nexus yıkılınca maç botun
 * takımının galibiyetiyle biter. Minyon dalgaları kapalı, rakip bot üssünde elle (kıpırdamaz): ölçülen yalnız botun kararı.
 */
@Katman(Katman.ORTA)
public class BotNexusTest extends TestTabani {
	private static Bot bot(String takim) {
		for (Bot b : Botlar.hepsi()) if (takim.equals(Takimlar.takimi(b))) return b;
		return null;
	}

	private static String f(double d) {
		return String.format(Locale.ROOT, "%.1f", d);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		TumTestler.haritaGerekli();
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("vadi kur onay");
			int bekle = 0;
			while (s.computeOnServer(x -> VadiHaritasi.kuruluyor()) && bekle < 20 * 90) {
				c.waitTicks(10);
				bekle += 10;
			}
			s.runOnServer(x -> VadiNoktalari.unut());
			s.runCommand("gamerule advance_time false");
			s.runCommand("time set noon");
			s.runCommand("gamemode spectator @p");
			// Orta rolünde (grup üyesi) yakın dövüşçü mavi bot; rakip takımda bir bot (maç iki takım ister)
			s.runCommand("vadi bot ekle mavi kanli_balta orta");
			s.runCommand("vadi bot ekle kirmizi tas_dev orta");
			String hata = s.computeOnServer(Mac::baslat);
			kontrol("maç iki botla başladı", hata, hata == null);
			int t = 0;
			while (Mac.asama() != Mac.Asama.OYUN && t < 20 * 60) {
				c.waitTicks(20);
				t += 20;
			}
			kontrol("oyun başladı (" + t / 20 + " sn)", Mac.asama(), Mac.asama() == Mac.Asama.OYUN);
			s.runOnServer(x -> {
				Minyonlar.dalgalarKapali = true;
				bot(Takimlar.KIRMIZI).zeka().elle = true; // üssünde kalır, karışmaz
			});
			c.waitTicks(30); // takım beyni en az bir kez değerlendirsin

			// --- Korunan nexus hedef değil ---
			String korunan = s.computeOnServer(x -> {
				Bot b = bot(Takimlar.MAVI);
				Nexus n = Mac.nexus(Takimlar.KIRMIZI);
				return Yapilar.nexusAcik(Takimlar.KIRMIZI) + "/" + OtomatikSaldiri.hedefOlabilir(b, n) + "/" + (BotTakim.get(Takimlar.MAVI).grupHedef() == n);
			});
			kontrol("kuleler ayaktayken rakip nexus kapalı, bot hedef alamaz, grup hedefi değil", korunan, korunan.equals("false/false/false"));

			// --- Orta koridoru ve nexus kulelerini yık: nexus açılır ---
			String acik = s.computeOnServer(x -> {
				ServerLevel l = VadiBoyutu.seviye(x);
				int yikilan = 0;
				for (VadiYapisi y : new ArrayList<>(Yapilar.hepsi())) {
					if (!Takimlar.KIRMIZI.equals(y.takim())) continue;
					if ("orta".equals(y.koridor) || y.tur() == VadiYapisi.Tur.NEXUS_KULE) {
						y.kill(l);
						yikilan++;
					}
				}
				return yikilan + "/" + Yapilar.nexusAcik(Takimlar.KIRMIZI) + "/" + Yapilar.nexusAcik(Takimlar.MAVI);
			});
			kontrol("kırmızının orta kuleleri + inhibitörü + iki nexus kulesi yıkıldı: kırmızı nexus açık, mavi kapalı", acik, acik.equals("6/true/false"));

			// --- Bot nexusun 20 blok ötesinde (orta koridorun ucu): yürüyüp vurmalı ---
			float ilkCan = s.computeOnServer(x -> {
				Bot b = bot(Takimlar.MAVI);
				ServerLevel l = VadiBoyutu.seviye(x);
				Nexus n = Mac.nexus(Takimlar.KIRMIZI);
				double bx = n.getX() - 14, bz = n.getZ() - 14;
				b.teleportTo(l, bx, VadiNoktalari.guvenliY(l, bx, 12, bz), bz, Set.of(), -45, 0, true);
				b.setHealth(b.getMaxHealth());
				return n.getHealth();
			});
			s.runCommand("execute in sampiyonlar:vadi run tp " + gercekAd(s) + " 176.5 30 158.5 -45 45");
			boolean hedefNexus = false, grupNexus = false, yapiDurumu = false;
			String gorev = "";
			float can = ilkCan;
			t = 0;
			while (t < 20 * 40 && !(ilkCan - can > 100 && grupNexus)) {
				c.waitTicks(10);
				t += 10;
				Object[] o = s.computeOnServer(x -> {
					Bot b = bot(Takimlar.MAVI);
					Nexus n = Mac.nexus(Takimlar.KIRMIZI);
					return new Object[] {n.getHealth(), b.zeka().saldiriHedefi() == n, BotTakim.get(Takimlar.MAVI).grupHedef() == n, b.zeka().durum,
							BotTakim.get(Takimlar.MAVI).evre() + "/" + f(b.distanceTo(n))};
				});
				can = (float) o[0];
				hedefNexus |= (boolean) o[1];
				grupNexus |= (boolean) o[2];
				yapiDurumu |= "yapi".equals(o[3]);
				gorev = o[3] + "/" + o[4];
			}
			satir("son durum/evre/uzaklık: " + gorev + ", " + t / 20.0 + " sn");
			c.takeScreenshot("botnexus-saldiri");
			kontrol("takımın grup kuşatma hedefi rakip nexus", grupNexus, grupNexus);
			kontrol("bot nexusu hedef aldı (karar \"yapi\")", hedefNexus + "/" + yapiDurumu, hedefNexus && yapiDurumu);
			kontrol("bot nexusa hasar verdi (can " + f(ilkCan) + " → " + f(can) + ")", f(ilkCan - can), ilkCan - can > 100);

			// --- Nexus yıkılır: maç botun takımına biter ---
			s.runOnServer(x -> Mac.nexus(Takimlar.KIRMIZI).setHealth(120));
			t = 0;
			while (Mac.asama() == Mac.Asama.OYUN && t < 20 * 20) {
				c.waitTicks(10);
				t += 10;
			}
			String son = Mac.asama() + "/" + Mac.kazanan(); // BITTI penceresi 10 sn sürer
			kontrol("bot nexusu yıktı: maç mavinin galibiyetiyle bitti (" + t / 20.0 + " sn)", son, son.equals("BITTI/" + Takimlar.MAVI));
			s.runOnServer(x -> {
				Mac.iptal(x);
				Botlar.temizle(x);
			});
			c.waitTicks(10);
		}
		bitir("BotNexusTest");
	}
}
