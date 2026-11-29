package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.AABB;

/**
 * Doğma yüksekliği (21 Kasım geri bildirimi G3-8, "spawn olduğumuzda yerin içine girdik spawnbase de"):
 * {@link VadiNoktalari#oyuncuY} oyuncunun bütün kutusuna bakar. Üs noktası iki blok kalın platformun içinde; üs çevresindeki
 * dağılım noktalarından dördü blok sınırında (kutu iki sütuna taşar) ve guvenliY'nin bakmadığı komşu sütunda duvar var.
 * Sekiz noktanın hepsinde kutu boş ve altı dolu (eski tek sütunlu yükseklik en az birinde duvara giriyordu); gerçek doğma
 * ({@code Mac.usseIsinla}) oyuncuyu çakışmasız koyar; bedenin içinden geçtiği basamak (geri gelen oyuncunun konduğu yer) da
 * basamağın üstüne çıkar. Ekran: {@code dogmayeri-us}.
 */
@Katman(Katman.HIZLI)
public class DogmaYeriTest extends TestTabani {
	private static final double UX = 20.5, UY = -60, UZ = 20.5;

	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			// Üs platformu: iki blok kalın (üstü -58), üs noktası (y -60) içinde
			s.runCommand("fill 16 -60 16 25 -59 25 minecraft:stone_bricks");
			// Dağılımın blok sınırındaki noktaları (x/z = .0): guvenliY'nin bakmadığı komşu sütunda duvar
			s.runCommand("setblock 21 -58 20 minecraft:cobblestone_wall");
			s.runCommand("setblock 20 -58 21 minecraft:cobblestone_wall");
			s.runCommand("setblock 18 -58 20 minecraft:cobblestone_wall");
			s.runCommand("setblock 20 -58 18 minecraft:cobblestone_wall");
			// Bedenin içinden geçtiği iki bloklu basamak
			s.runCommand("fill 30 -60 20 32 -59 22 minecraft:stone");
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(UX, UY, UZ, 0);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 180);
				VadiNoktalari.kaydet(sv, n);
			});
			String adim = gercekAd(s);
			s.runCommand("execute as " + adim + " run vadi katil mavi");
			c.waitTicks(3);

			String noktalar = s.computeOnServer(sv -> {
				ServerLevel l = sv.overworld();
				int iyi = 0, eskiCakisan = 0;
				StringBuilder sb = new StringBuilder();
				for (int i = 0; i < 8; i++) {
					double a = i * Math.PI / 4, x = UX + Math.cos(a) * 1.5, z = UZ + Math.sin(a) * 1.5;
					double y = VadiNoktalari.oyuncuY(l, x, UY, z), eski = VadiNoktalari.guvenliY(l, x, UY, z);
					boolean bos = bos(l, x, y, z), destek = !bos(l, x, y - 1, z);
					if (bos && destek && y >= -58) iyi++;
					if (!bos(l, x, eski, z)) eskiCakisan++;
					sb.append(String.format(Locale.ROOT, "(%.1f,%.1f)->%.1f/eski %.1f ", x, z, y, eski));
				}
				return iyi + " iyi, eski " + eskiCakisan + " cakisan: " + sb;
			});
			satir("noktalar: " + noktalar);
			kontrol("8 dagilim noktasinin hepsinde oyuncu kutusu bos ve basacak yer var (eski tek sutunlu yukseklik duvara giriyordu)", noktalar,
					noktalar.startsWith("8 iyi") && !noktalar.contains("eski 0 cakisan"));

			String dogma = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.teleportTo(40.5, -60, 40.5);
				Mac.usseIsinla(p);
				return String.format(Locale.ROOT, "bos=%s y=%.2f uzaklik=%.2f", bos(p.level(), p.getX(), p.getY(), p.getZ()), p.getY(),
						Math.hypot(p.getX() - UX, p.getZ() - UZ));
			});
			double dogmaY = Double.parseDouble(dogma.split("y=")[1].split(" ")[0]);
			kontrol("usse isinlanma: oyuncu platformun ustunde, cakismasiz", dogma, dogma.startsWith("bos=true") && dogmaY >= -58 && dogmaY <= -56);

			String basamak = s.computeOnServer(sv -> {
				ServerLevel l = sv.overworld();
				double y = VadiNoktalari.oyuncuY(l, 31.5, -60, 21.5);
				return String.format(Locale.ROOT, "y=%.1f bos=%s", y, bos(l, 31.5, y, 21.5));
			});
			kontrol("bedenin icinden gectigi basamak: geri gelen oyuncu basamagin ustune konur", basamak, basamak.equals("y=-58.0 bos=true"));

			s.runCommand("tp " + adim + " 20.5 -56 13.5 0 35");
			c.waitTicks(20);
			c.takeScreenshot("dogmayeri-us");
		}
		bitir("Dogma yeri");
	}

	private static AABB kutu(double x, double y, double z) {
		return EntityTypes.PLAYER.getDimensions().makeBoundingBox(x, y, z).deflate(1.0E-4);
	}

	private static boolean bos(ServerLevel l, double x, double y, double z) {
		return l.noBlockCollision(null, kutu(x, y, z));
	}
}
