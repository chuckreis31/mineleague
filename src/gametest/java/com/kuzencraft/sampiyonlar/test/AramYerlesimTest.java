package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.mac.HaritaTanimi;
import com.kuzencraft.sampiyonlar.mac.HaritaSecimi;
import com.kuzencraft.sampiyonlar.mac.yerlesim.Insaci;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiPaketi;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import com.kuzencraft.sampiyonlar.mac.yerlesim.Yerlesim;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * ARAM (köprü haritası, {@code cerceve.kopru}) gerçek dünyaya yerleşir (Ar-Ge 26 §8): {@code /vadi harita aram} +
 * {@code /vadi yerlestir x y z onay} köprüyü zeminin 20 blok üstüne kurar. Köprü ve üsler paketteki hâliyle yerinde (nexus,
 * köprü zemini, ortadaki boşluğun görünmez duvarı), köprünün altı (ayak olmayan sütun) hiç değişmedi, ayak sütunları
 * aşağıdaki zemine kadar paketteki ayak deseniyle uzadı; alan ana dünyada Vadi sayılır, yerleşim kaydı haritasını bilir. Kaldırınca bütün
 * örnek sütunlar eskisiyle bire bir aynı. Kare: {@code aram-yerlesim-yandan}.
 */
@Katman(Katman.ORTA)
public class AramYerlesimTest extends TestTabani {
	private static final String ARAM = "aram";
	/** Köprü zemininin doğal zeminden yüksekliği (ayak uzasın). */
	private static final int HAVADA = 20;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		TumTestler.haritaGerekli();
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().setUseConsistentSettings(false)
				.adjustSettings(st -> st.setSeed("mineleague-aram-yerlesim")).create()) {
			dunyaHazirla(dunya);
			try {
				yerlesim(dunya);
			} finally {
				s.runOnServer(sv -> HaritaSecimi.sec(sv, HaritaTanimi.varsayilan().kimlik()));
			}
		}
		bitir("ARAM yerleşimi");
	}

	private void yerlesim(TestSingleplayerContext dunya) {
		s.runCommand("gamerule random_tick_speed 0");
		s.runCommand("gamerule spawn_mobs false");
		s.runCommand("vadi harita " + ARAM);
		kontrol("ARAM seçili", HaritaTanimi.hazir().kimlik(), ARAM.equals(HaritaTanimi.hazir().kimlik()));
		s.runOnServer(VadiPaketi::hazirla);
		kontrol("paket hazır", "", bekle(20 * 60, sv -> VadiPaketi.hazir()) >= 0);
		String gercek = gercekAd(s);
		s.runCommand("gamemode spectator " + gercek);

		BlockPos merkez = s.computeOnServer(sv -> {
			ServerLevel l = sv.overworld();
			var p = oyuncu(sv);
			int x = p.getBlockX(), z = p.getBlockZ();
			l.getChunk(x >> 4, z >> 4);
			return new BlockPos(x, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + HAVADA, z);
		});
		VadiYerlesimi yer = s.computeOnServer(sv -> Yerlesim.merkezden(sv.overworld(), merkez));
		satir("merkez " + merkez.toShortString() + ", köken " + yer.kx() + " " + yer.ky() + " " + yer.kz() + ", harita " + yer.harita());
		kontrol("yerleşim haritasını bilir", yer.harita(), ARAM.equals(yer.harita()) && yer.kopru());

		// Örnek sütunlar (yerel): köprünün ortası (ayak değil), ortadaki boşluk, ilk birkaç ayak sütunu
		int[] orta = {1280, 0};
		List<int[]> ayaklar = s.computeOnServer(sv -> {
			List<int[]> l = new ArrayList<>();
			for (int lx = 1234; lx <= 1326 && l.size() < 6; lx++) {
				for (int lz = -173; lz <= 172 && l.size() < 6; lz += 1) {
					if (Insaci.ayakSutunu(yer, lx, lz) && yer.maskedeYerel(lx, lz)) {
						l.add(new int[] {lx, lz});
						lz += 40; // farklı ayaklardan örnek
					}
				}
			}
			return l;
		});
		kontrol("pakette ayak sütunu var", ayaklar.size(), ayaklar.size() >= 2);
		List<int[]> ornek = new ArrayList<>(ayaklar);
		ornek.add(orta);
		ornek.add(new int[] {1290, 0});
		int alt = yer.ky() + 20, ust = yer.ky() + 112;
		List<String> once = s.computeOnServer(sv -> dokum(sv.overworld(), yer, ornek, alt, ust));
		int[] yuzey = s.computeOnServer(sv -> {
			int[] y = new int[ornek.size()];
			for (int i = 0; i < y.length; i++) {
				int wx = yer.kx() + ornek.get(i)[0], wz = yer.kz() + ornek.get(i)[1];
				sv.overworld().getChunk(wx >> 4, wz >> 4);
				y[i] = sv.overworld().getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz) - 1; // en üst dolu blok
			}
			return y;
		});

		String dogru = s.computeOnServer(sv -> String.valueOf(Yerlesim.dogrula(sv, sv.overworld(), yer, oyuncu(sv))));
		kontrol("doğrulama: yer uygun", dogru, "null".equals(dogru));
		s.runCommand(String.format(Locale.ROOT, "execute as %s run vadi yerlestir %d %d %d onay", gercek, merkez.getX(), merkez.getY(), merkez.getZ()));
		int t = bekle(20 * 60 * 10, sv -> !Insaci.calisiyor());
		Insaci.Olcum o = s.computeOnServer(sv -> Insaci.sonOlcum);
		kontrol("inşa bitti (" + t + " tick)", t, t >= 0 && o != null && o.tur() == Insaci.Tur.KUR);
		if (o != null) satir(String.format(Locale.ROOT, "OLCUM kur: %d parca, %d blok, sure %d ms, en uzun tick %.1f ms",
				o.parca(), o.blok(), o.sureMs(), o.enUzunTickMs()));
		String etkin = s.computeOnServer(sv -> String.valueOf(Yerlesim.etkin(sv)));
		kontrol("yerleşim etkin, haritası ARAM", etkin, yer.toString().equals(etkin));

		int kx = yer.kx(), ky = yer.ky(), kz = yer.kz();
		String bloklar = s.computeOnServer(sv -> {
			ServerLevel l = sv.overworld();
			boolean bariyer = false;
			for (int y = 78; y <= 87; y++) bariyer |= l.getBlockState(new BlockPos(kx + 1290, ky + y, kz)).is(Blocks.BARRIER);
			return ad(l, kx + 1280, ky + 81, kz - 113) + " " + ad(l, kx + 1280, ky + 81, kz + 112) + " | "
					+ (ad(l, kx + 1280, ky + 80, kz).equals("air") ? "bos" : "zemin") + " " + ad(l, kx + 1280, ky + 82, kz) + " | "
					+ (bariyer ? "bariyer" : "acik");
		});
		kontrol("nexus işaretleri, köprü zemini, ortadaki boşlukta görünmez duvar", bloklar, bloklar.equals("beacon beacon | zemin air | bariyer"));
		boolean vadide = s.computeOnServer(sv -> VadiAlani.icinde(sv.overworld(), kx + 1280.5, ky + 81, kz + 0.5)
				&& !VadiAlani.icinde(sv.overworld(), kx + 1280.5, ky + 81, kz + 400.5));
		kontrol("köprü ana dünyada Vadi alanı", "", vadide);

		List<String> kurulu = s.computeOnServer(sv -> dokum(sv.overworld(), yer, ornek, alt, ust));
		// Köprünün altı: ortadaki sütunda yüzeyden köprünün tabanına (yerel 75) kadar hiçbir şey değişmedi
		int iOrta = ayaklar.size();
		String altFark = fark(once.get(iOrta), kurulu.get(iOrta), 0, ky + 75 - alt);
		kontrol("köprünün altı (ayak olmayan sütun) değişmedi", altFark, altFark.isEmpty());
		// Ayaklar: doğal yüzeyin üstünden tabana kadar paketteki ayak (altında son 8 bloğun tekrarı) bire bir
		String ayakFark = s.computeOnServer(sv -> {
			StringBuilder f = new StringBuilder();
			int uzayan = 0;
			for (int i = 0; i < ayaklar.size(); i++) {
				int lx = ayaklar.get(i)[0], lz = ayaklar.get(i)[1], n = 0, dolu = 0;
				for (int y = yuzey[i] + 1; y < ky + 75; y++) {
					var dunyada = sv.overworld().getBlockState(new BlockPos(kx + lx, y, kz + lz));
					if (!dunyada.isAir()) dolu++;
					if (!dunyada.equals(Insaci.ayakBlogu(yer, lx, y - ky, lz)) && n++ == 0) f.append(lx).append(',').append(lz).append(" y ").append(y)
							.append(' ').append(dunyada).append("; ");
				}
				if (dolu > 0) uzayan++;
			}
			return (f.isEmpty() ? "" : f.toString()) + "|" + uzayan;
		});
		satir("ayaklar: " + ayakFark);
		String bosluk = ayakFark.substring(0, ayakFark.indexOf('|'));
		int uzayan = Integer.parseInt(ayakFark.substring(ayakFark.indexOf('|') + 1));
		kontrol("ayaklar uzayan sütun var (" + uzayan + ")", uzayan, uzayan > 0);
		kontrol("ayaklar zemine kadar uzadı", bosluk, bosluk.isEmpty());

		// Kare: köprü yandan (ayaklar ve altındaki arazi)
		s.runCommand(String.format(Locale.ROOT, "tp %s %d %d %d 90 20", gercek, kx + 1360, ky + 95, kz));
		c.waitTicks(60);
		dunya.getConnection().waitForChunksRender();
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot("aram-yerlesim-yandan");
		s.runCommand(String.format(Locale.ROOT, "tp %s %d %d %d 0 25", gercek, kx + 1280, ky + 105, kz - 195));
		c.waitTicks(60);
		dunya.getConnection().waitForChunksRender();
		c.takeScreenshot("aram-yerlesim-us");

		// Kaldırma: örnek sütunlar bire bir eski hâli
		s.runCommand(String.format(Locale.ROOT, "tp %s %d %d %d", gercek, kx + 1280, ky + 140, kz + 400));
		s.runCommand("vadi yerlesim kaldir onay");
		int tk = bekle(20 * 60 * 10, sv -> !Insaci.calisiyor());
		kontrol("kaldırma bitti (" + tk + " tick)", tk, tk >= 0);
		List<String> sonra = s.computeOnServer(sv -> dokum(sv.overworld(), yer, ornek, alt, ust));
		StringBuilder geri = new StringBuilder();
		for (int i = 0; i < ornek.size(); i++) {
			String f = fark(once.get(i), sonra.get(i), 0, ust - alt);
			if (!f.isEmpty()) geri.append(ornek.get(i)[0]).append(',').append(ornek.get(i)[1]).append(": ").append(f).append("; ");
		}
		kontrol("kaldırınca örnek sütunlar eskisi gibi", geri, geri.isEmpty());
		String kayit = s.computeOnServer(sv -> String.valueOf(Yerlesim.kayit(sv)));
		kontrol("yerleşim kaydı silindi", kayit, "null".equals(kayit));
	}

	/** Sütun dökümü: her y için '.' (hava) ya da bloğun kısa kimliği; satır başına bir sütun ("|" ayraçlı, adlar sekmeyle). */
	private static List<String> dokum(ServerLevel l, VadiYerlesimi yer, List<int[]> sutunlar, int alt, int ust) {
		List<String> r = new ArrayList<>();
		for (int[] s : sutunlar) {
			int wx = yer.kx() + s[0], wz = yer.kz() + s[1];
			l.getChunk(wx >> 4, wz >> 4);
			StringBuilder b = new StringBuilder();
			List<String> adlar = new ArrayList<>();
			for (int y = alt; y <= ust; y++) {
				var st = l.getBlockState(new BlockPos(wx, y, wz));
				b.append(st.isAir() ? '.' : '#');
				adlar.add(st.toString());
			}
			r.add(b + "|" + String.join("\t", adlar));
		}
		return r;
	}

	/** İki dökümün [a, b) aralığındaki farkı (ilk birkaç y), yoksa boş. */
	private static String fark(String once, String sonra, int a, int b) {
		String[] o = once.substring(once.indexOf('|') + 1).split("\t"), s = sonra.substring(sonra.indexOf('|') + 1).split("\t");
		StringBuilder f = new StringBuilder();
		int n = 0;
		for (int i = a; i < b && i < o.length; i++) {
			if (!o[i].equals(s[i]) && n++ < 3) f.append("+").append(i).append(' ').append(o[i]).append("→").append(s[i]).append(' ');
		}
		return n == 0 ? "" : n + " fark: " + f;
	}

	private static String ad(ServerLevel l, int x, int y, int z) {
		return BuiltInRegistries.BLOCK.getKey(l.getBlockState(new BlockPos(x, y, z)).getBlock()).getPath();
	}
}
