package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Güneş Muhafızı E (Zirve Kılıcı), kullanıcı: "şampiyona atınca arada minyon varsa minyona takılıyor". LoL (wiki Güneş Muhafızı,
 * Zenith Blade): kılıç yoldaki bütün düşmanlara hasar verir; en az bir şampiyona isabet ederse vurulan SON şampiyona atılır
 * ve yalnız onu kökler; yalnız minyon vurursa atılmaz.
 * <ol>
 *   <li>Muhafız → minyon → şampiyon kuklası: kuklaya atılır, minyon da hasar alır.</li>
 *   <li>İki şampiyon kuklası arka arkaya: arkadakine atılır, ikisi de hasar alır, yalnız arkadaki köklenir.</li>
 *   <li>Yalnız minyon: atılmaz, minyon hasar alır.</li>
 * </ol>
 */
public class GunesMuhafiziTest extends TestTabani {
	public GunesMuhafiziTest() {
		super("GUNES");
	}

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
			s.runCommand("effect give @a minecraft:resistance infinite 255 true");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));

			minyonArkasindakiSampiyon(0, "duz");
			// Oyundaki hata: minyona nişan alan (aşağı bakan) kılıç minyonun dibinde toprağa girip duruyordu
			minyonArkasindakiSampiyon(20, "minyona nisan");
			ikiSampiyon();
			yalnizMinyon();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Güneş Muhafızı E testleri başarısız: " + hatalar);
	}

	/** Muhafız (0.5, 0.5) güneye bakar; minyon 4, kukla 9 blok önde. @param egim bakışın aşağı eğimi (derece) */
	private void minyonArkasindakiSampiyon(float egim, String ad) {
		hazirla(egim);
		int[] id = s.computeOnServer(sv -> new int[] {
				minyon(sv, new Vec3(0.5, -60, 4.5)).getId(),
				Kukla.koy(sv.overworld(), new Vec3(0.5, -60, 9.5), 180, Takimlar.KIRMIZI, false).getId()});
		e();
		c.waitTicks(4);
		c.takeScreenshot("gunes-e-minyon-arkasi-" + (int) egim);
		c.waitTicks(30);
		double[] r = s.computeOnServer(sv -> {
			LivingEntity m = (LivingEntity) sv.overworld().getEntity(id[0]);
			LivingEntity k = (LivingEntity) sv.overworld().getEntity(id[1]);
			return new double[] {kayip(m), kayip(k), oyuncu(sv).position().distanceTo(k.position())};
		});
		System.out.println("[GUNES] minyon arkasi: minyon kayip " + r[0] + ", kukla kayip " + r[1] + ", kuklaya uzaklik " + r[2]);
		kontrol("minyon arkasindaki sampiyon (" + ad + "): minyon hasar aldi", r[0], r[0] > 1);
		kontrol("minyon arkasindaki sampiyon (" + ad + "): kukla hasar aldi", r[1], r[1] > 1);
		kontrol("minyon arkasindaki sampiyon (" + ad + "): kuklaya atildi (uzaklik)", r[2], r[2] < 2.5);
		temizle();
	}

	/** İki şampiyon kuklası arka arkaya (4 ve 10 blok): arkadakine atılır, yalnız o köklenir. */
	private void ikiSampiyon() {
		hazirla();
		int[] id = s.computeOnServer(sv -> new int[] {
				Kukla.koy(sv.overworld(), new Vec3(0.5, -60, 4.5), 180, Takimlar.KIRMIZI, false).getId(),
				Kukla.koy(sv.overworld(), new Vec3(0.5, -60, 10.5), 180, Takimlar.KIRMIZI, false).getId()});
		e();
		c.waitTicks(14); // kılıç menzil sonuna (16 blok) uçar, sonra kök (atılma + 0,5 sn)
		boolean[] kok = s.computeOnServer(sv -> new boolean[] {
				KitleKontrol.kokluMu((LivingEntity) sv.overworld().getEntity(id[0])),
				KitleKontrol.kokluMu((LivingEntity) sv.overworld().getEntity(id[1]))});
		c.waitTicks(20);
		double[] r = s.computeOnServer(sv -> {
			LivingEntity on = (LivingEntity) sv.overworld().getEntity(id[0]);
			LivingEntity arka = (LivingEntity) sv.overworld().getEntity(id[1]);
			Vec3 p = oyuncu(sv).position();
			return new double[] {kayip(on), kayip(arka), p.distanceTo(on.position()), p.distanceTo(arka.position())};
		});
		System.out.println("[GUNES] iki sampiyon: on kayip " + r[0] + ", arka kayip " + r[1] + ", ona " + r[2] + ", arkaya " + r[3]
				+ ", kok on/arka " + kok[0] + "/" + kok[1]);
		kontrol("iki sampiyon: ondeki hasar aldi", r[0], r[0] > 1);
		kontrol("iki sampiyon: arkadaki hasar aldi", r[1], r[1] > 1);
		kontrol("iki sampiyon: arkadakine atildi (uzaklik)", r[3], r[3] < 2.5);
		kontrol("iki sampiyon: yalniz arkadaki koklendi", kok[1] && !kok[0] ? 1 : 0, kok[1] && !kok[0]);
		temizle();
	}

	/** Yalnız minyon: LoL'de atılma ve kök yok, hasar var. */
	private void yalnizMinyon() {
		hazirla();
		int id = s.computeOnServer(sv -> minyon(sv, new Vec3(0.5, -60, 5.5)).getId());
		e();
		c.waitTicks(34);
		double[] r = s.computeOnServer(sv -> {
			LivingEntity m = (LivingEntity) sv.overworld().getEntity(id);
			return new double[] {kayip(m), oyuncu(sv).position().distanceTo(new Vec3(0.5, -60, 0.5))};
		});
		System.out.println("[GUNES] yalniz minyon: kayip " + r[0] + ", oyuncu yer degistirdi " + r[1]);
		kontrol("yalniz minyon: minyon hasar aldi", r[0], r[0] > 1);
		kontrol("yalniz minyon: atilmadi", r[1], r[1] < 0.5);
		temizle();
	}

	// --- yardımcılar ---------------------------------------------------------------------------------

	private void hazirla() {
		hazirla(0);
	}

	private void hazirla(float egim) {
		s.runCommand("tp @p 0.5 -60 0.5 0 " + egim);
		c.waitTicks(2);
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), "gunes_muhafizi");
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			Kukla.temizle(sv);
			var durum = AbilityManager.durum(oyuncu(sv));
			if (durum != null && durum.statlar != null) durum.statlar.mana = 10000;
		});
		c.waitTicks(3);
	}

	private void e() {
		s.runOnServer(sv -> AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(2, 0, 0)));
	}

	protected void temizle() {
		s.runOnServer(sv -> {
			Kukla.temizle(sv);
			for (var e : sv.overworld().getAllEntities()) if (e instanceof Minyon m) m.discard();
		});
		c.waitTicks(2);
	}

	/** Yerinde duran (yapay zekâsız) kırmızı yakın dövüş minyonu. */
	private static Minyon minyon(MinecraftServer sv, Vec3 yer) {
		var level = sv.overworld();
		Minyon m = Sampiyonlar.MINYON.create(level, EntitySpawnReason.EVENT);
		m.snapTo(yer.x, yer.y, yer.z, 180, 0);
		m.kur(Minyon.Tur.YAKIN, Takimlar.KIRMIZI, new ArrayList<>(List.of(yer, yer.add(0, 0, 0.01))), 0, 0);
		m.setNoAi(true);
		level.addFreshEntity(m);
		sv.getScoreboard().addPlayerToTeam(m.getScoreboardName(), Takimlar.takim(sv.getScoreboard(), Takimlar.KIRMIZI));
		return m;
	}

	private static double kayip(LivingEntity e) {
		return e == null ? -1 : e.getMaxHealth() - e.getHealth();
	}
}
