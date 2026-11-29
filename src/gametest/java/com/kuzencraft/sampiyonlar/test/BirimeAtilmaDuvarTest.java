package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import java.util.Locale;
import net.minecraft.world.phys.Vec3;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Birime atılan atılmalar duvar aşar (yol haritası K4; LoL: hedefli atılmalar araziyi yok sayar). Düz dünya, oyuncu
 * (0.5, 0.5) +Z'ye bakar, z 3-4 arası 2 blok kalın duvar.
 * <ul>
 *   <li>{@link Hareket#atil(net.minecraft.world.entity.LivingEntity, net.minecraft.world.entity.Entity, double, int,
 *   java.util.function.Consumer, java.util.function.Consumer)}: duvarın ardındaki kuklaya atılma duvarı aşar ve varır
 *   (fener çekişi, ikinci basış atılmaları); bariyer duvarı aşılmaz.</li>
 *   <li>Rüzgar Kılıcı E (hedefin 2,5 blok arkasına): hedef duvarın önünde, iniş duvarın içinde → duvarın ardına iner;
 *   bariyerde duvarın önünde kalır.</li>
 * </ul>
 */
public class BirimeAtilmaDuvarTest extends TestTabani {
	private volatile boolean vardi;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("effect give @a minecraft:resistance infinite 255 true");

			// Varlığa atılma: taş duvarın ardındaki kukla
			double z = varligaAtil("stone");
			kontrol("varliga atilma tas duvari asti ve vardi", f(z) + " vardi=" + vardi, z > 5.3 && vardi);
			z = varligaAtil("barrier");
			kontrol("varliga atilma bariyeri asmaz", f(z), z < 3.0);
			hedefYanaKacti();

			// Rüzgar Kılıcı E: hedef duvarın önünde (z 2.0), iniş (z 4.5) duvarın içinde → öte yüze
			z = ruzgarE("air");
			satir("duvarsiz E: z = " + f(z));
			// Atılma hızla ~1 blok öteye kayar (yol haritası K5); sınırlar bu payı içerir
			kontrol("duvarsiz E hedefin arkasina indi", f(z), z > 3.5 && z < 6.5);
			z = ruzgarE("stone");
			kontrol("Ruzgar Kilici E tas duvarin ardina indi", f(z), z > 5.2 && z < 7.5);
			z = ruzgarE("barrier");
			kontrol("Ruzgar Kilici E bariyeri asmaz", f(z), z < 3.0);
			duvar("air");

			yukseltidenIn();
			atilirkenSicrama();
		}
		bitir("Birime atılma duvar");
	}

	/** Duvarın ardındaki (z 7.5) kuklaya {@code Hareket.atil}; 30 tick sonra oyuncunun z'si. */
	private double varligaAtil(String blok) {
		s.runCommand("sampiyon kukla temizle");
		duvar(blok);
		hazirla("gunes_muhafizi");
		int k = kukla(0, 7);
		c.waitTicks(3);
		vardi = false;
		s.runOnServer(sv -> Hareket.atil(oyuncu(sv), kuklaVarlik(sv, k), 1.0, 30, x -> vardi = true, null));
		c.waitTicks(40);
		return konumZ();
	}

	/**
	 * F21: duvarın ardındaki kuklaya atılma başlar, kukla hemen duvarın önüne ve yana (x 8.5, z 0.5) kaçar. Yol eğilir, duvar
	 * artık yolda değil: süre biterken oyuncu başlangıçta hesaplanan duvarın ardına ışınlanmamalı (eskiden "kalan <= 3"
	 * dalı birim nerede olursa olsun ışınlıyordu). Süre kısa: kuklaya varmadan biter.
	 */
	private void hedefYanaKacti() {
		s.runCommand("sampiyon kukla temizle");
		duvar("stone");
		hazirla("gunes_muhafizi");
		int k = kukla(0, 7);
		c.waitTicks(3);
		s.runOnServer(sv -> {
			Hareket.atil(oyuncu(sv), kuklaVarlik(sv, k), 0.4, 8, null, null);
			kuklaVarlik(sv, k).teleportTo(8.5, -60, 0.5);
		});
		c.waitTicks(25);
		double[] p = s.computeOnServer(sv -> new double[] {oyuncu(sv).getX(), oyuncu(sv).getZ()});
		kontrol("hedef yana kacinca atilma eski duvarin ardina isinlanmadi (F21)", "x " + f(p[0]) + " z " + f(p[1]), p[1] < 3.0);
	}

	/**
	 * Duvarın önündeki (z 2.0) kuklaya Rüzgar Kılıcı E; atılma bittiği an (sunucu) oyuncunun z'si. Eskiden sabit 25 tick
	 * sonra ölçülüyordu: atılma hızı sunucudan her tick gönderilir, oyuncuyu istemci yürütür; paralel testte yerel bağlantı
	 * gecikince istemci varıştan sonra da birkaç tick eski hızla kayıyor, z 8,56'ya çıkıyordu (F36; gecikmeli bağlantıdaki
	 * oyuncuda da aynı kayma: yol haritası K5). Bu test atılmanın nereye indiğini ölçer; 25 tick sonraki z log'a yazılır.
	 */
	private double ruzgarE(String blok) {
		s.runCommand("sampiyon kukla temizle");
		duvar(blok);
		hazirla("ruzgar_kilici");
		kukla(0, 1.5);
		c.waitTicks(3);
		yetenek(2);
		int t = bekle(40, sv -> !Hareket.atiliyorMu(oyuncu(sv)));
		double z = konumZ();
		c.waitTicks(Math.max(0, 25 - Math.max(t, 0)));
		satir("Ruzgar Kilici E (" + blok + "): atilma " + t + " tick, bitince z " + f(z) + ", 25 tick sonra z " + f(konumZ()));
		return z;
	}

	/**
	 * Yükseltilmiş üsten (3 blok) aşağıdaki noktaya atılma: iner, varır ({@code varinca} çağrılır; eskiden atılma inmeye
	 * izin vermiyor, birim süre bitene dek havada kalıyor, varış etkisi kayboluyordu). Işınlanma (blink) yükseltinin
	 * kenarından ötesine: havada kalmaz, zemine iner.
	 */
	private void yukseltidenIn() {
		s.runCommand("sampiyon kukla temizle");
		duvar("air");
		hazirla("gunes_muhafizi");
		s.runCommand("tp @p 0.5 -57 0.5 0 0");
		s.runCommand("fill -4 -60 -3 4 -58 3 stone"); // üstü y = -57
		c.waitTicks(5);
		vardi = false;
		s.runOnServer(sv -> Hareket.atil(oyuncu(sv), new Vec3(0.5, -60, 8.5), 1.0, 30, x -> vardi = true, null));
		int t = bekle(40, sv -> vardi);
		c.waitTicks(5);
		double[] p = s.computeOnServer(sv -> new double[] {oyuncu(sv).getY(), oyuncu(sv).getZ()});
		kontrol("3 blok yukseltiden asagi atilma: indi ve vardi", "y " + f(p[0]) + " z " + f(p[1]) + " tick " + t,
				vardi && t >= 0 && t < 25 && Math.abs(p[0] + 60) < 0.6 && Math.abs(p[1] - 8.5) < 2.5);

		s.runCommand("tp @p 0.5 -57 0.5 0 0");
		c.waitTicks(5);
		Vec3 son = s.computeOnServer(sv -> Hareket.isinlan(oyuncu(sv), new Vec3(0, 0, 1), 7));
		kontrol("yukseltinin kenarindan isinlanma zemine indi", son == null ? "null" : f(son.y) + " z " + f(son.z),
				son != null && Math.abs(son.y + 60) < 0.01 && son.z > 6);
		s.runCommand("fill -4 -60 -3 4 -58 3 air");
		c.waitTicks(2);
	}

	/**
	 * Roket Zıplayışı sürerken Sıçrama (LoL: "Minik Topçu can still use her abilities, summoner spells, and item actives during
	 * Rocket Jump"; "Dashes are interrupted by ... blinks"): ışınlanma atılmayı bitirir, oyuncu eski hedefe geri çekilmez.
	 */
	private void atilirkenSicrama() {
		s.runCommand("sampiyon kukla temizle");
		duvar("air");
		hazirla("minik_topcu");
		s.runOnServer(sv -> {
			SihirdarBuyuleri.sec(oyuncu(sv), 0, "sicrama");
			SihirdarBuyuleri.beklemeSifirla(oyuncu(sv));
		});
		s.runCommand("tp @p 0.5 -60 0.5 0 11");
		c.waitTicks(3);
		yetenek(1); // hedef ~8 blok ileride (+Z)
		s.runCommand("tp @p 0.5 -60 0.5 90 0"); // hazırlık sırasında batıya (-X) dön: Sıçrama -X'e
		int t = bekle(15, sv -> Hareket.atiliyorMu(oyuncu(sv)));
		c.waitTicks(2);
		double[] once = s.computeOnServer(sv -> {
			SihirdarBuyuleri.kullan(oyuncu(sv), 0);
			return new double[] {oyuncu(sv).getX(), oyuncu(sv).getZ(), Hareket.atiliyorMu(oyuncu(sv)) ? 1 : 0};
		});
		c.waitTicks(25);
		double[] sonra = s.computeOnServer(sv -> new double[] {oyuncu(sv).getX(), oyuncu(sv).getZ()});
		kontrol("W sirasinda Sicrama: atilma bitti, eski hedefe geri cekilmedi",
				"atiliyordu=" + t + " flash sonrasi x " + f(once[0]) + " z " + f(once[1]) + " atilma=" + once[2] + " -> x " + f(sonra[0]) + " z " + f(sonra[1]),
				t >= 0 && once[2] == 0 && once[0] < -4 && Math.abs(sonra[0] - once[0]) < 1.5 && Math.abs(sonra[1] - once[1]) < 1.5);
	}

	private void duvar(String blok) {
		s.runCommand("fill -6 -60 1 6 -50 20 air");
		if (!blok.equals("air")) s.runCommand("fill -4 -60 3 4 -55 4 " + blok);
		c.waitTicks(3);
	}

	private double konumZ() {
		return s.computeOnServer(sv -> oyuncu(sv).getZ());
	}

	private static String f(double v) {
		return String.format(Locale.ROOT, "%.2f", v);
	}
}
