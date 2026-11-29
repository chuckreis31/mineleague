package com.kuzencraft.sampiyonlar.client.efekt;

import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Otomatik saldırı menzili halkası (LoL'deki saldırı menzili gösterimi): maçta kendi şampiyonunun ayaklarının altında ince
 * bir çember. Yarıçap sunucunun hesapladığı {@code OtomatikSaldiri.halkaMenzili} (StatPayload ile gelir): kenarı halkaya
 * değen hedef vurulur. Yalnız yerel oyuncu görür; birinci şahısta daha soluk. K tuşuyla aç/kapa (varsayılan açık; seçim
 * {@code config/sampiyonlar_menzil.txt}'de hatırlanır).
 */
public final class MenzilHalkasi {
	private static final int RENK = 0xE8F0FF;
	private static final int PARCA = 64;
	private static final float KALINLIK = 0.09F;

	public static boolean acik = true;
	private static boolean yuklendi;
	/** Testler için: son çizilen halkanın yarıçapı (blok; çizilmediyse 0). */
	public static double sonYaricap;

	private MenzilHalkasi() {}

	static void ciz(Ciz c) {
		sonYaricap = 0;
		if (!acik()) return;
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || !p.isAlive() || p.isSpectator() || mc.getCameraEntity() != p) return;
		var st = SampiyonlarClient.stat;
		if (st == null || !st.aktif()) return;
		double r = st.halkaBlok();
		if (r <= 0) return;
		Vec3 m = p.getPosition(c.kesir).add(0, 0.04, 0);
		float alfa = Ciz.kendiGozunden(p) ? 0.28F : 0.42F;
		int argb = renk(RENK, alfa, true);
		Vec3 onceki = null;
		for (int i = 0; i <= PARCA; i++) {
			double a = i * Math.PI * 2 / PARCA;
			Vec3 n = new Vec3(m.x + Math.cos(a) * r, m.y, m.z + Math.sin(a) * r);
			if (onceki != null) c.zeminSerit(katki("serit"), onceki, n, KALINLIK, argb, 0, 1);
			onceki = n;
		}
		sonYaricap = r;
	}

	public static boolean acik() {
		if (!yuklendi) {
			yuklendi = true;
			try {
				Path d = dosya();
				if (Files.exists(d)) acik = !"0".equals(Files.readString(d, StandardCharsets.UTF_8).trim());
			} catch (IOException ignored) {
				// okunamazsa varsayılan: açık
			}
		}
		return acik;
	}

	/** K tuşu: aç/kapa ve hatırla. */
	public static void degistir() {
		acik = !acik();
		try {
			Files.writeString(dosya(), acik ? "1" : "0", StandardCharsets.UTF_8);
		} catch (IOException e) {
			Sampiyonlar.LOGGER.warn("sampiyonlar_menzil.txt yazılamadı", e);
		}
	}

	private static Path dosya() {
		return FabricLoader.getInstance().getConfigDir().resolve("sampiyonlar_menzil.txt");
	}
}
