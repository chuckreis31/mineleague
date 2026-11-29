package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacYapisi;
import com.kuzencraft.sampiyonlar.mac.Nexus;
import com.kuzencraft.sampiyonlar.mac.NexusEngeli;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.mac.yerlesim.Insaci;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import com.kuzencraft.sampiyonlar.mac.yerlesim.Yerlesim;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Maç başında botlar üsten koridora çıkabiliyor mu (kullanıcı, 20 Kasım 2026: yerleştirilmiş Vadi'de mavi Koca Yürek botu
 * kendi Nexus'unun camına girdi, sonra tepesine çıktı, koridoruna zor gitti). Bütün şampiyonlar 10'arlı gruplarla botlara
 * verilir (her grup bir 5v5 maç); oyunun ilk 30 sn'sinde hiçbir bot bir nexus yapısının içinde / üstünde
 * ({@link NexusEngeli}: halkanın içi, zeminden yukarıda), bir kule/inhibitörün gövdesinde ya da bloğun içinde olmamalı, nexus
 * engeli hiçbir botu itmemeli; 30. sn'de koridor botları kendi koridorunda (ilerleme &gt; 20, koridordan &lt; 12 blok),
 * ormancılar üsten çıkmış. Önce ayrı Vadi boyutunda ({@code /vadi kur onay}) bütün şampiyonlar, sonra gerçek dünyaya
 * yerleştirilmiş Vadi'de ({@code /vadi yerlestir ... onay}, YerlesimTest'in tohumu) Koca Yürek'li bir grup.
 * <p>Ekran görüntüleri: botcikis-boyut-nexus, botcikis-yerlesim-nexus. Ölçümler log'da {@code [BOTCIKIS]}. Yalnız ilk n grup
 * (hızlı deneme): {@code $env:JAVA_TOOL_OPTIONS="-Dsampiyonlar.botCikisGrup=1"}.
 */
@Katman(Katman.GECE)
public class BotCikisTest extends TestTabani {
	private static final String TOHUM = "mineleague-yerlesim";
	/** Gözlenen oyun süresi (tick). */
	private static final int SURE = 20 * 30;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		TumTestler.haritaGerekli();
		c = context;
		List<String> sampiyonlar = new ArrayList<>();
		for (Champion ch : ChampionRegistry.all()) sampiyonlar.add(ch.id());
		// Koca Yürek ilk grupta mavi destek (rol sırası orta, üst, alt, destek, orman → 4.)
		sampiyonlar.remove("koca_yurek");
		sampiyonlar.add(3, "koca_yurek");
		String sadece = System.getProperty("sampiyonlar.botCikisGrup"); // elle: yalnız ilk n grup
		int grupSiniri = sadece == null ? Integer.MAX_VALUE : Integer.parseInt(sadece);

		// --- Ayrı Vadi boyutu ---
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
			for (int g = 0; g * 10 < sampiyonlar.size() && g < grupSiniri; g++) {
				List<String> grup = new ArrayList<>(sampiyonlar.subList(g * 10, Math.min(sampiyonlar.size(), g * 10 + 10)));
				// Son grup eksikse baştakilerle tamamla (iki takım da 5 kişi olsun)
				for (int i = 0; grup.size() < 10; i++) grup.add(sampiyonlar.get(10 + i));
				mac("boyut" + (g + 1), grup, g == 0 ? "boyut" : null);
			}
		}

		// --- Gerçek dünyaya yerleştirilmiş Vadi ---
		try (TestSingleplayerContext dunya = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(st -> st.setSeed(TOHUM)).create()) {
			dunyaHazirla(dunya);
			s.runCommand("gamerule random_tick_speed 0");
			s.runCommand("gamerule spawn_mobs false");
			s.runCommand("gamemode creative @a");
			String gercek = gercekAd(s);
			BlockPos merkez = s.computeOnServer(sv -> {
				ServerLevel l = sv.overworld();
				var p = oyuncu(sv);
				int x = p.getBlockX(), z = p.getBlockZ();
				l.getChunk(x >> 4, z >> 4);
				return new BlockPos(x, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
			});
			VadiYerlesimi yer = s.computeOnServer(sv -> Yerlesim.merkezden(sv.overworld(), merkez));
			satir("yerleşim kökeni " + yer.kx() + " " + yer.ky() + " " + yer.kz());
			s.runCommand(String.format(Locale.ROOT, "execute as %s run vadi yerlestir %d %d %d onay", gercek, merkez.getX(), merkez.getY(), merkez.getZ()));
			int t = bekle(20 * 60 * 15, sv -> !Insaci.calisiyor());
			kontrol("yerleşim kuruldu", t, t >= 0 && s.computeOnServer(sv -> yer.equals(Yerlesim.etkin(sv))));
			s.runCommand("gamemode spectator " + gercek);
			mac("yerlesim", sampiyonlar.subList(0, 10), "yerlesim");
		}
		bitir("BotCikisTest");
	}

	/** Bir bot grubu (ilk 5 mavi, son 5 kırmızı) ile maç başlatır, ilk 30 sn'yi izler, maçı iptal eder. */
	private void mac(String ad, List<String> grup, String ekran) {
		for (int i = 0; i < 10; i++) s.runCommand("vadi bot ekle " + (i < 5 ? "mavi " : "kirmizi ") + grup.get(i));
		int adet = s.computeOnServer(x -> Botlar.hepsi().size());
		kontrol(ad + ": 10 bot eklendi " + grup, adet, adet == 10);
		String hata = s.computeOnServer(Mac::baslat);
		kontrol(ad + ": maç başladı", String.valueOf(hata), hata == null);
		int t = 0;
		// Botlar düşünüp kilitleyince (yasakta boş yasak, seçimde istenen şampiyon) aşama atlanır
		while (Mac.asama() != Mac.Asama.OYUN && t < 20 * 120) {
			s.runOnServer(x -> {
				boolean hazir = true;
				for (Bot b : Botlar.hepsi()) {
					Mac.Istatistik st = Mac.istatistik(b);
					hazir &= st != null && (Mac.yasakAsamasinda() ? st.yasakKilitli : st.kilitli);
				}
				if (hazir) Mac.secimSayaci(1);
			});
			c.waitTicks(5);
			t += 5;
		}
		String secilen = s.computeOnServer(x -> {
			StringBuilder sb = new StringBuilder();
			for (Bot b : Botlar.hepsi()) sb.append(b.getAttached(Sampiyonlar.SECILI_SAMPIYON)).append(',');
			return sb.toString();
		});
		kontrol(ad + ": botlar istenen şampiyonlarla (" + secilen + ")", secilen, secilen.equals(String.join(",", grup) + ","));
		kontrol(ad + ": oyun aşaması", Mac.asama(), Mac.asama() == Mac.Asama.OYUN);
		int itme0 = s.computeOnServer(x -> NexusEngeli.itmeSayisi);
		Map<String, String> ihlal = new LinkedHashMap<>();
		boolean cekildi = false;
		int bas = s.computeOnServer(x -> Mac.oyunSuresi());
		while (true) {
			c.waitTicks(5);
			int sure = s.computeOnServer(x -> Mac.oyunSuresi()) - bas;
			s.runOnServer(x -> ihlalleriTopla(x, ihlal));
			if (ekran != null && !cekildi && sure >= 20 * 10) {
				cekildi = true;
				VadiNoktalari.Us n = s.computeOnServer(x -> VadiNoktalari.get(x).nexus(Takimlar.MAVI));
				Vec3 kamera = new Vec3(n.x - 14, n.y + 14, n.z - 22);
				s.runCommand(String.format(Locale.ROOT, "tp %s %.1f %.1f %.1f %.1f %.1f", gercekAd(s), kamera.x, kamera.y, kamera.z, -32.5f, 30.0f)); // nexusa bakış
				c.waitTicks(15);
				c.takeScreenshot("botcikis-" + ekran + "-nexus");
			}
			if (sure >= SURE || Mac.asama() != Mac.Asama.OYUN) break;
		}
		int itme = s.computeOnServer(x -> NexusEngeli.itmeSayisi) - itme0;
		String sonItme = s.computeOnServer(x -> NexusEngeli.sonItme);
		kontrol(ad + ": hiçbir bot nexus/yapı içinde ya da üstünde değil " + ihlal, ihlal.size(), ihlal.isEmpty());
		kontrol(ad + ": nexus engeli hiçbir botu itmedi (son: " + sonItme + ")", itme, itme == 0);
		String koridor = s.computeOnServer(BotCikisTest::koridorDenetimi);
		kontrol(ad + ": 30. sn'de her bot koridorunda / ormanında", koridor.isEmpty() ? "hepsi" : koridor, koridor.isEmpty());
		s.runOnServer(x -> {
			Mac.iptal(x);
			Botlar.temizle(x);
		});
		c.waitTicks(10);
	}

	/** Botların konumunu denetler: ihlal edenler {@code ihlal}'e (ilk görülüş) yazılır. */
	private static void ihlalleriTopla(MinecraftServer sv, Map<String, String> ihlal) {
		for (Bot b : Botlar.hepsi()) {
			if (!b.isAlive() || b.isSpectator()) continue;
			String ad = b.getScoreboardName() + "/" + b.getAttached(Sampiyonlar.SECILI_SAMPIYON);
			if (ihlal.containsKey(ad)) continue;
			ServerLevel l = (ServerLevel) b.level();
			String neden = null;
			for (NexusEngeli.Yapi y : NexusEngeli.dunyadaki(l)) {
				double d = Math.hypot(b.getX() - y.x(), b.getZ() - y.z());
				if (d >= NexusEngeli.DUVAR_YARICAP || b.getY() > y.tepe() + 20 || b.getY() < y.zemin() - 20) continue;
				if (d < NexusEngeli.YAPI_YARICAP || b.getY() > y.zemin() + 0.6) neden = String.format(Locale.ROOT, "nexus d=%.1f dy=%.1f", d, b.getY() - y.zemin());
			}
			for (MacYapisi y : Yapilar.macYapilari()) {
				if (y instanceof Nexus || neden != null) continue;
				// Gövde kutusu katı değil (içinden yürünür; taşı haritanın blokları): yapının üstüne çıkmış mı
				var v = y.varlik();
				if (v.isAlive() && b.getY() > v.getY() + 2.5 && Math.abs(b.getX() - v.getX()) < v.getBbWidth() / 2 && Math.abs(b.getZ() - v.getZ()) < v.getBbWidth() / 2) {
					neden = String.format(Locale.ROOT, "yapı üstü %s dy=%.1f", y.getClass().getSimpleName(), b.getY() - v.getY());
				}
			}
			if (neden == null && b.isInWall()) neden = "blok içinde";
			// Kök neden (20 Kasım 2026): yürüme hedefi kendi nexus yapısının içinde (koridorun ilk noktası nexusun ortası)
			Vec3 h = b.zeka().yuruyusHedefi();
			if (neden == null && h != null) {
				for (NexusEngeli.Yapi y : NexusEngeli.dunyadaki(l)) {
					if (Math.hypot(h.x - y.x(), h.z - y.z()) < NexusEngeli.DUVAR_YARICAP + 0.5) neden = String.format(Locale.ROOT, "hedef nexusta (%.1f %.1f)", h.x, h.z);
				}
			}
			if (neden != null) {
				ihlal.put(ad, String.format(Locale.ROOT, "%s @%.0fsn (%.1f %.1f %.1f) %s", neden, Mac.oyunSuresi() / 20.0, b.getX(), b.getY(), b.getZ(), b.zeka().durum));
			}
		}
	}

	/** 30. sn: koridor botları kendi koridorunda, ormancılar üsten çıkmış. @return sorunlular (boşsa hepsi tamam) */
	private static String koridorDenetimi(MinecraftServer sv) {
		StringBuilder hata = new StringBuilder(), hepsi = new StringBuilder();
		VadiNoktalari n = VadiNoktalari.get(sv);
		for (Bot b : Botlar.hepsi()) {
			String rol = b.zeka().rol();
			String ad = b.getScoreboardName() + "/" + b.getAttached(Sampiyonlar.SECILI_SAMPIYON) + "/" + rol;
			VadiNoktalari.Us us = n.us(Takimlar.takimi(b));
			double usten = Math.hypot(b.getX() - us.x, b.getZ() - us.z);
			boolean tamam;
			String yer;
			if (rol.equals("orman")) {
				tamam = usten > 25;
				yer = String.format(Locale.ROOT, "üsten %.0f", usten);
			} else {
				String k = switch (rol) {
					case "ust" -> "ust";
					case "alt", "destek" -> "alt";
					default -> "orta";
				};
				double d = koridordan(n.koridor(k), b.position());
				double il = b.zeka().koridorIlerlemesi();
				tamam = il > 20 && d < 12;
				yer = String.format(Locale.ROOT, "%s ilerleme %.0f uzaklık %.1f", k, il, d);
			}
			String satir = ad + "→" + yer + "/" + b.zeka().durum + "; ";
			hepsi.append(satir);
			if (!tamam) hata.append(satir);
		}
		System.out.println("[BOTCIKIS] 30. sn konumlar: " + hepsi);
		return hata.toString().trim();
	}

	private static double koridordan(List<Vec3> yol, Vec3 p) {
		double en = Double.MAX_VALUE;
		for (int i = 0; i + 1 < yol.size(); i++) {
			Vec3 a = yol.get(i), b = yol.get(i + 1);
			double dx = b.x - a.x, dz = b.z - a.z, uz = dx * dx + dz * dz;
			double u = uz < 1.0E-6 ? 0 : Math.max(0, Math.min(1, ((p.x - a.x) * dx + (p.z - a.z) * dz) / uz));
			en = Math.min(en, Math.hypot(p.x - (a.x + dx * u), p.z - (a.z + dz * u)));
		}
		return en;
	}
}
