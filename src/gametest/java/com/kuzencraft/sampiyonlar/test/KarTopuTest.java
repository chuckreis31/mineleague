package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.AramBuyuleri;
import com.kuzencraft.sampiyonlar.mac.EkGorus;
import com.kuzencraft.sampiyonlar.mac.MacModu;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.Locale;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Ar-Ge 26 aşama 4b: ARAM büyüleri ({@code sihirdarBuyuleri.json → kar_topu, berrak_zihin}; {@link AramBuyuleri}).
 * <ol>
 * <li>Klasikte Tuttur ve Berrak Zihin seçilemez, Işınlanma/Çarpma seçilir; ARAM'da tersi.</li>
 * <li>ARAM maçında seçili Işınlanma kendiliğinden Tuttur olur (Sıçrama + Tuttur).</li>
 * <li>Tuttur: kar topu ilk düşmana 10 + 5 × seviye gerçek hasar, işaret ve görüş; ikinci basış işaretliye atılır (aynı hasar),
 * kalan bekleme toplamın %25'i kadar kısalır.</li>
 * <li>Berrak Zihin: en yüksek mananın %50'si.</li>
 * </ol>
 */
@Katman(Katman.ORTA)
public class KarTopuTest extends AramTabani {
	public KarTopuTest() {
		buyuler = "sicrama,isinlanma";
	}

	@Override
	protected void kurallar() {
		kontrol("klasikte Tuttur/Berrak Zihin seçilemez, Işınlanma/Çarpma seçilir", MacModu.secili(),
				!SihirdarBuyuleri.secilebilir("kar_topu") && !SihirdarBuyuleri.secilebilir("berrak_zihin")
						&& SihirdarBuyuleri.secilebilir("isinlanma") && SihirdarBuyuleri.secilebilir("carpma"));
	}

	@Override
	protected void oyun() {
		String secim = s.computeOnServer(sv -> String.join(",", SihirdarBuyuleri.secili(oyuncu(sv))) + " "
				+ SihirdarBuyuleri.secilebilir("kar_topu") + SihirdarBuyuleri.secilebilir("berrak_zihin")
				+ SihirdarBuyuleri.secilebilir("isinlanma") + SihirdarBuyuleri.secilebilir("carpma"));
		kontrol("ARAM: Işınlanma yerine Tuttur; Tuttur/Berrak Zihin seçilir, Işınlanma/Çarpma seçilmez", secim, secim.equals("sicrama,kar_topu truetruefalsefalse"));

		// Haritanın ortası (iki üssün ortası): kulelerin menzili dışında
		Kukla[] k = new Kukla[1];
		s.runOnServer(sv -> {
			VadiNoktalari n = VadiNoktalari.get(sv);
			ServerLevel l = VadiNoktalari.seviye(sv);
			var a = n.us(Takimlar.MAVI);
			var b = n.us(Takimlar.KIRMIZI);
			double x = (a.x + b.x) / 2, z = (a.z + b.z) / 2;
			Vec3 yon = new Vec3(b.x - a.x, 0, b.z - a.z).normalize();
			double y = VadiNoktalari.yukseklik(l, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
			Vec3 ben = new Vec3(x, y, z).subtract(yon.scale(4));
			Vec3 o = new Vec3(x, y, z).add(yon.scale(4));
			float yaw = (float) Math.toDegrees(Math.atan2(-yon.x, yon.z));
			ServerPlayer p = oyuncu(sv);
			p.teleportTo(l, ben.x, y, ben.z, java.util.Set.of(), yaw, 0, true);
			k[0] = Kukla.koy(l, new Vec3(o.x, y, o.z), 0, Takimlar.KIRMIZI, false);
		});
		c.waitTicks(5);
		float can0 = s.computeOnServer(sv -> k[0].getHealth());
		s.runOnServer(sv -> SihirdarBuyuleri.kullan(oyuncu(sv), 1));
		c.waitTicks(20);
		String isabet = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Statlar st = st(sv);
			double beklenen = 10 + 5 * st.seviye;
			return String.format(Locale.ROOT, "%.1f/%.1f %s %s", can0 - k[0].getHealth(), beklenen, AramBuyuleri.isaretli(p),
					EkGorus.acigaMi(Takimlar.MAVI, k[0]));
		});
		String[] p1 = isabet.split("[/ ]");
		kontrol("kar topu: 10 + 5 × seviye gerçek hasar, işaret, görüş", isabet,
				Math.abs(Double.parseDouble(p1[0]) - Double.parseDouble(p1[1])) < 1.5 && isabet.endsWith("true true"));

		float can1 = s.computeOnServer(sv -> k[0].getHealth());
		String iade = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			long once = SihirdarBuyuleri.kalanTick(p, 1);
			SihirdarBuyuleri.kullan(p, 1);
			long sonra = SihirdarBuyuleri.kalanTick(p, 1);
			long beklenen = Math.round(SihirdarBuyuleri.bekleme(p, "kar_topu") * 20 * 0.25);
			return (once - sonra) + "/" + beklenen;
		});
		String[] p2 = iade.split("/");
		kontrol("ikinci basış: bekleme toplamın %25'i kadar kısalır", iade, Math.abs(Long.parseLong(p2[0]) - Long.parseLong(p2[1])) <= 1);
		c.waitTicks(20);
		String atilma = s.computeOnServer(sv -> String.format(Locale.ROOT, "%.1f %.1f %s", oyuncu(sv).distanceTo(k[0]), can1 - k[0].getHealth(),
				AramBuyuleri.isaretli(oyuncu(sv))));
		String[] p3 = atilma.split(" ");
		kontrol("atılma işaretliye varır (8 bloktan), aynı hasar, işaret biter", atilma,
				Double.parseDouble(p3[0]) < 3.5 && Double.parseDouble(p3[1]) > 10 && p3[2].equals("false"));

		// Berrak Zihin: en yüksek mananın %50'si
		String mana = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Statlar st = st(sv);
			st.mana = 0;
			AramBuyuleri.berrakZihin(p, SihirdarBuyuleri.buyu("berrak_zihin"));
			return String.format(Locale.ROOT, "%.3f", st.mana / st.maxMana());
		});
		kontrol("Berrak Zihin: en yüksek mananın %50'si", mana, mana.equals("0.500"));
		s.runOnServer(sv -> k[0].discard());
	}
}
