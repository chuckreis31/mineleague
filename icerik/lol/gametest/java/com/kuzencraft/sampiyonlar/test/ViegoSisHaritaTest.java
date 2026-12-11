package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.HucreAlani;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.YikikKral;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Viego'nun Ecel Yolu sisi <b>hazır Vadi haritasında</b> (düz dünyadaki köşeli duvar ölçümü Parti24ViegoTest'te).
 * <ul>
 *   <li>Tarama: koridor / orman zemininde (y 11-15) 12 blokta bir nokta, 8 yön; her atışta sis hücre kümesi hesaplanır
 *       ({@link HucreAlani}, oyundaki sayılarla). Kural: kümedeki her hücre üstünde durulabilir yüzeydir (altı dolu, baş
 *       hizası boş), çarpılan duvar sütunu kümede değildir. Hesap süresi (ms) yazılır.</li>
 *   <li>Gerçek atış: taramanın bulduğu duvarlı bir noktada E atılır; hücre sayısı taramayla aynıdır, duvarın dibi siste,
 *       duvarın kendisi değil. Kuşbakışı ekran görüntüsü: {@code viegosis-harita}.</li>
 * </ul>
 */
@Katman(Katman.GECE)
public class ViegoSisHaritaTest extends TestTabani {
	private static final String ID = "yikik_kral";
	private static final int E = 2;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		TumTestler.haritaGerekli();
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			s = dunya.getServer();
			s.runCommand("vadi kur onay");
			int bekle = 0;
			while (s.computeOnServer(x -> VadiHaritasi.kuruluyor()) && bekle < 20 * 60) {
				context.waitTicks(10);
				bekle += 10;
			}
			s.runCommand("gamemode creative @p");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runCommand("execute in sampiyonlar:vadi run tp @p 100 13 100");
			context.waitTicks(20);
			s.runOnServer(sv -> {
				Takimlar.katil(oyuncu(sv), Takimlar.MAVI);
				ModNetworking.sec(oyuncu(sv), ID);
			});
			context.waitTicks(5);

			double[] o = s.computeOnServer(ViegoSisHaritaTest::tara);
			System.out.println(String.format(Locale.ROOT, "[VIEGOSIS] %d atis, duvara carpan %d; hucre ort %.0f / en cok %.0f; hesap ort %.2f ms / en cok %.1f ms; "
					+ "kural disi hucre %d; ornek (%.1f %.1f %.1f yaw %.0f) %d hucre", (int) o[0], (int) o[1], o[2], o[3], o[4], o[5], (int) o[6], o[7], o[8], o[9], o[10], (int) o[11]));
			kontrol("Harita: duvara çarpan E atışları var", (int) o[1], o[1] > 20);
			kontrol("Harita: sis hücrelerinin hepsi durulabilir zemin, duvar sütunu kümede yok", (int) o[6], o[6] == 0);
			kontrol("Harita: en büyük sis kol uzunluklarıyla sınırlı (hücre sayısı)", (int) o[3], o[3] > 200 && o[3] < 12000);
			kontrol("Harita: sis hesabı tek atışta 250 ms'den kısa (en uzun)", String.format(Locale.ROOT, "%.1f ms", o[5]), o[5] < 250);

			if (o[11] > 0) {
				s.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %.2f %.2f %.2f %.1f 10", o[7], o[8], o[9], o[10]));
				context.waitTicks(20);
				dunya.getConnection().waitForChunksRender();
				YikikKral.sonE = null;
				yetenek(E);
				context.waitTicks(40);
				double[] e = YikikKral.sonE;
				kontrol("Harita: gerçek E duvara çarptı, hücre sayısı taramadakiyle aynı (" + (int) o[11] + ")", e == null ? -1 : e[2],
						e != null && e[1] == 1 && Math.abs(e[2] - o[11]) <= o[11] * 0.05 + 3);
				// Çarpma noktasının bir blok gerisi (duvarın dibi) siste; bir blok ilerisi (duvarın içi) değil
				double aci = Math.toRadians(o[10]);
				double dx = -Math.sin(aci), dz = Math.cos(aci), boy = e == null ? 0 : e[0];
				boolean dip = s.computeOnServer(sv -> YikikKral.sisteNokta(oyuncu(sv), durum(sv),
						new Vec3(o[7] + dx * (boy - 1), oyuncu(sv).getY(), o[9] + dz * (boy - 1))));
				boolean ic = s.computeOnServer(sv -> YikikKral.sisteNokta(oyuncu(sv), durum(sv),
						new Vec3(o[7] + dx * (boy + 0.6), oyuncu(sv).getY(), o[9] + dz * (boy + 0.6))));
				kontrol("Harita: duvarın dibi siste, duvarın içi değil", "dip=" + dip + " iç=" + ic, dip && !ic);
				// Kuşbakışı: çarpma noktasının 34 blok üstünden
				s.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %.2f %.2f %.2f 0 90", o[7] + dx * boy, o[8] + 34, o[9] + dz * boy));
				context.runOnClient(mc -> {
					mc.options.setCameraType(CameraType.FIRST_PERSON);
					if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
				});
				context.waitTicks(4);
				context.takeScreenshot("viegosis-harita");
				context.runOnClient(mc -> {
					if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
				});
			}
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Viego sis harita testi başarısız: " + hatalar);
	}

	/**
	 * Haritayı tarar.
	 * @return [atış, duvara çarpan, hücre ort, hücre en çok, ms ort, ms en çok, kural dışı hücre, örnek x, y, z, yaw, örnek hücre sayısı]
	 */
	private static double[] tara(MinecraftServer sv) {
		ServerLevel level = VadiBoyutu.seviye(sv);
		PlayerState d = durum(sv);
		double menzil = d.blok(E, "menzil"), yari = d.blok(E, "genislik") / 2, hiz = d.blok(E, "hiz") / 20, serit = d.blok(E, "duvarGenislik");
		double sol = d.blok(E, "duvarUzunluk"), sag = d.blok(E, "duvarUzunlukTers"), duvarHiz = d.blok(E, "duvarHiz") / 20, basamak = d.d(E, "mcBasamak");
		int sure = d.tick(E, "sure");
		int atis = 0, carpan = 0, bozuk = 0, enCok = 0;
		long hucre = 0;
		double msToplam = 0, msEnCok = 0;
		double[] ornek = new double[5];
		for (int x = -50; x <= 225; x += 12) {
			for (int z = -70; z <= 206; z += 12) {
				int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				if (y < 11 || y > 15) continue;
				Vec3 bas = new Vec3(x + 0.5, y, z + 0.5);
				if (Hedefleme.icinde(level, bas.add(0, 0.5, 0)) || Hedefleme.icinde(level, bas.add(0, 1.5, 0))) continue;
				for (int a = 0; a < 8; a++) {
					double aci = a * Math.PI / 4;
					Vec3 yon = new Vec3(-Math.sin(aci), 0, Math.cos(aci)); // MC yaw = a × 45
					long t = System.nanoTime();
					HucreAlani alan = new HucreAlani(level, basamak);
					HucreAlani.Yol hat = alan.yol(bas, yon, menzil);
					alan.koridor(hat, yari, 0, hiz, sure);
					if (hat.carpti()) alan.sar(hat, serit, sol, sag, 10, duvarHiz, sure);
					double ms = (System.nanoTime() - t) / 1.0E6;
					atis++;
					msToplam += ms;
					msEnCok = Math.max(msEnCok, ms);
					if (!hat.carpti()) continue;
					carpan++;
					hucre += alan.boyut();
					enCok = Math.max(enCok, alan.boyut());
					if (alan.hucreVar(hat.duvar()[0], hat.duvar()[1])) bozuk++;
					for (HucreAlani.Karo k : alan.karolar(1)) {
						Vec3 m = k.merkez();
						// Altı dolu: yüzeyin hemen altı ya da (çit / duvar bloğu: çarpışması 1,5 blok yüksek, üst yarısı üstteki
						// blok hücresinde) yarım blok aşağısı bir çarpışma şeklinin içinde
						boolean altDolu = Hedefleme.icinde(level, m.add(0, -0.05, 0)) || Hedefleme.icinde(level, m.add(0, -0.55, 0));
						if (!altDolu || Hedefleme.icinde(level, m.add(0, 1.0, 0))) {
							if (bozuk++ < 12) {
								net.minecraft.core.BlockPos alt = net.minecraft.core.BlockPos.containing(m.add(0, -0.05, 0)), ust = net.minecraft.core.BlockPos.containing(m.add(0, 1.0, 0));
								System.out.println(String.format(Locale.ROOT, "[VIEGOSIS] kural disi: (%.1f %.3f %.1f) alt %s ust %s; atis (%.1f %.1f %.1f) yon %d", m.x, m.y, m.z,
										level.getBlockState(alt).getBlock(), level.getBlockState(ust).getBlock(), bas.x, bas.y, bas.z, a * 45));
							}
						}
					}
					if (ornek[4] == 0 && alan.boyut() > 300 && alan.boyut() < 900 && hat.boy() > 5) ornek = new double[] {bas.x, bas.y, bas.z, a * 45.0, alan.boyut()};
				}
			}
		}
		return new double[] {atis, carpan, carpan == 0 ? 0 : (double) hucre / carpan, enCok, atis == 0 ? 0 : msToplam / atis, msEnCok, bozuk,
				ornek[0], ornek[1], ornek[2], ornek[3], ornek[4]};
	}
}
