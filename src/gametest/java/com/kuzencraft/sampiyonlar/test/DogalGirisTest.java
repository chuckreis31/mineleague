package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiMaskesi;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiSiniri;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Sınır halkasının doğal girişi (21 Kasım geri bildirimi G3-9, kullanıcı kararı: kapı değil kalıcı açıklık;
 * {@link VadiSiniri#girisSutunu}, {@code harita.json → dogalGirisler}). Ölçüm: Deneme yerleşimi (köken 1524 62 −2519) ile kullanıcının bildirdiği dünya
 * sütunları (x 1737–1738, z −2379…−2367) halkadaysa giriş sütunu, gösterdiği nokta (1736, 74, −2373) maskenin içi; giriş
 * 15 halka sütunu. Düz dünyada sahte bir yerleşimde onarımın halka adımı ({@code VadiSiniri.parcaDoldur}): giriş sütunlarına
 * eskiden konmuş bariyerleri kaldırır, öbür halka sütunlarını doldurur. Ekran: {@code dogalgiris-acik} (elde bariyer:
 * bariyerler görünür, açıklık ortada).
 */
@Katman(Katman.HIZLI)
public class DogalGirisTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		TumTestler.haritaTanimiGerekli(); // SR maskesine bağlı (ozgun: hazır harita yok, atlanır)
		// Kullanıcının gerçek kurulumundaki SR halkasının ölçülmüş girişi: başka haritada (Iron Vale) anlamı yok
		if (!"sr".equals(com.kuzencraft.sampiyonlar.mac.HaritaTanimi.hazir().kimlik())) throw TestAtlandi.mod("SR haritasının ölçülmüş girişi; bu sette başka harita");
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);

			// --- Kullanıcının ölçümü (dünya, Deneme yerleşimi) → yerel ---
			String olcum = s.computeOnServer(sv -> {
				VadiYerlesimi deneme = new VadiYerlesimi("minecraft:overworld", 1524, 62, -2519);
				int halka = 0, giris = 0;
				for (int x = 1737; x <= 1738; x++) {
					for (int z = -2379; z <= -2367; z++) {
						int lx = x - deneme.kx(), lz = z - deneme.kz();
						if (!VadiMaskesi.halkada(lx, lz)) continue;
						halka++;
						if (VadiSiniri.girisSutunu(lx, lz) && !VadiSiniri.bariyerSutunu(lx, lz)) giris++;
					}
				}
				int toplam = 0;
				int[] h = VadiMaskesi.halkaSutunlari();
				for (int i = 0; i < h.length; i += 2) if (VadiSiniri.girisSutunu(h[i], h[i + 1])) toplam++;
				BlockPos nokta = deneme.yerele(new BlockPos(1736, 74, -2373));
				return String.format(Locale.ROOT, "%d/%d bildirilen halka sutunu giris, toplam giris %d, nokta yerel %d,%d,%d maskede=%s", giris, halka,
						toplam, nokta.getX(), nokta.getY(), nokta.getZ(), deneme.maskedeDunya(1736, -2373));
			});
			satir("olcum: " + olcum);
			kontrol("bildirilen halka sutunlarinin hepsi giris, nokta maskenin ici (yerel 212,12,146)", olcum,
					olcum.equals("15/15 bildirilen halka sutunu giris, toplam giris 15, nokta yerel 212,12,146 maskede=true"));

			// --- Onarım: sahte yerleşimde giriş sütunu boşalır, komşu halka dolar ---
			// Köken: giriş (yerel x 213–214, z 140–152) dünya x 13–14, z −6…6'ya düşer; halka y aralığı ky = -64'ten
			VadiYerlesimi yer = new VadiYerlesimi("minecraft:overworld", -200, -64, -146);
			String onarim = s.computeOnServer(sv -> {
				ServerLevel l = sv.overworld();
				// Eski kurulum gibi: giriş sütunlarında da bariyer
				int[] h = VadiMaskesi.halkaSutunlari();
				int konan = 0;
				for (int i = 0; i < h.length; i += 2) {
					if (!VadiSiniri.girisSutunu(h[i], h[i + 1])) continue;
					int x = h[i] + yer.kx(), z = h[i + 1] + yer.kz();
					konan += VadiSiniri.sutunDoldur(l, l.getChunk(x >> 4, z >> 4), x, z, yer.ky());
				}
				VadiSiniri.girisTemizlenen = 0;
				int dolan = 0;
				for (int cx = 0; cx <= 0; cx++) for (int cz = -1; cz <= 0; cz++) dolan += VadiSiniri.parcaDoldur(l, l.getChunk(cx, cz), yer);
				int girisBariyer = 0, halkaBariyer = 0;
				BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
				for (int i = 0; i < h.length; i += 2) {
					int x = h[i] + yer.kx(), z = h[i + 1] + yer.kz();
					if (x >> 4 != 0 || (z >> 4) < -1 || (z >> 4) > 0) continue;
					LevelChunk ch = l.getChunk(x >> 4, z >> 4);
					boolean bariyer = ch.getBlockState(p.set(x, -40, z)).is(Blocks.BARRIER);
					if (VadiSiniri.girisSutunu(h[i], h[i + 1])) girisBariyer += bariyer ? 1 : 0;
					else halkaBariyer += bariyer ? 0 : 1;
				}
				return konan + " kondu " + VadiSiniri.girisTemizlenen + " kalkti " + girisBariyer + " giris-bariyerli " + halkaBariyer
						+ " halka-bariyersiz " + dolan + " dolan";
			});
			satir("onarim: " + onarim);
			String[] o = onarim.split(" ");
			kontrol("onarim: giris sutunlarindaki eski bariyerler kalkti, ayni parcalardaki halka doldu", onarim,
					Integer.parseInt(o[0]) > 0 && o[0].equals(o[2]) && o[4].equals("0") && o[6].equals("0") && Integer.parseInt(o[8]) > 0);

			// Ekran: elde bariyer (bariyerler görünür), açıklığa doğru bakış
			String ad = gercekAd(s);
			s.runCommand("gamemode creative " + ad);
			s.runCommand("item replace entity " + ad + " weapon.mainhand with minecraft:barrier");
			s.runCommand("tp " + ad + " 4.5 -57 0.5 -90 25");
			c.waitTicks(20);
			dunya.getConnection().waitForChunksRender();
			c.waitTicks(40);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot("dogalgiris-acik");
		}
		bitir("Dogal giris");
	}
}
