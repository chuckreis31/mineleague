package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.YerlesikBirim;
import com.kuzencraft.sampiyonlar.champion.Yoldas;
import com.kuzencraft.sampiyonlar.champion.champions.DikenBahcivan;
import com.kuzencraft.sampiyonlar.champion.champions.DisliProfesor;
import com.kuzencraft.sampiyonlar.client.efekt.CanCubugu;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Çağrılmış birimlerin can çubuğu ve sesi (kullanıcı, 10 Aralık 2026: "Tibbers'ın, Elise örümceklerinin, Heimerdinger
 * taretlerinin başında can çubuğu yok", "örümcekler ayı sesi çıkarıyor"). Oyuncu mavi takımda; önünde dost Tibbers, dost
 * örümcek, dost Hiçlik yaratığı, dost taret, dost bitki ve rakip (kırmızı) örümcek, hepsi yarı canda. Denetlenen: her biri
 * için çubuk çizilir ({@link CanCubugu#yoldasCizilen}), renk dostta mavi / rakipte kırmızı, ses türü birime göre.
 * Ekran görüntüsü: {@code yoldascubuk-birimler}.
 */
public class YoldasCubukTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("gamemode creative @a");
			s.runCommand("gamerule spawn_mobs false");
			s.runCommand("tp @p 0.5 -60 0.5 180 15");
			c.waitTicks(3);
			// Çubuklar yalnız maçta çizilir: istemciye maç sürüyor de
			c.runOnClient(mc -> com.kuzencraft.sampiyonlar.client.MacHud.durum = new com.kuzencraft.sampiyonlar.network.MacPayload(
					com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN.ordinal(), 0, 600, 0, 0, 0, 0, 0, 0, 0, 0, -1, 100, 100));

			// {kimlik} sırası: Tibbers, örümcek, Hiçlik, taret, bitki, rakip örümcek
			List<Integer> kimlik = s.computeOnServer(sv -> {
				var p = oyuncu(sv);
				Takimlar.katil(p, Takimlar.MAVI);
				List<Integer> l = new ArrayList<>();
				List<LivingEntity> birimler = new ArrayList<>();
				birimler.add(Yoldas.cagir(p, new Vec3(-2.5, -60, -4.5), 0, 3000, 0, 0, 0, 1, 150, 0, 20 * 600));
				birimler.add(Yoldas.cagir(p, new Vec3(0.5, -60, -3.5), Yoldas.TUR_ORUMCEK, 400, 0, 0, 0, 1, 150, 0, 20 * 600));
				birimler.add(Yoldas.cagir(p, new Vec3(2.5, -60, -3.5), Yoldas.TUR_HICLIK, 400, 0, 0, 0, 1, 150, 0, 20 * 600));
				birimler.add(YerlesikBirim.kur(p, new Vec3(-2.5, -60, -8.5), new YerlesikBirim.Tanim(DisliProfesor.TARET)
						.ses(YerlesikBirim.Ses.MEKANIK).can(500).omur(20 * 600).menzil(1)));
				birimler.add(YerlesikBirim.kur(p, new Vec3(0.5, -60, -8.5), new YerlesikBirim.Tanim(DikenBahcivan.TUKURUCU)
						.ses(YerlesikBirim.Ses.BITKI).can(400).omur(20 * 600).menzil(1)));
				Yoldas rakip = Yoldas.cagir(p, new Vec3(3.5, -60, -7.5), Yoldas.TUR_ORUMCEK, 400, 0, 0, 0, 1, 150, 0, 20 * 600);
				birimler.add(rakip);
				for (LivingEntity e : birimler) {
					if (e == null) {
						l.add(-1);
						continue;
					}
					e.setHealth(e.getMaxHealth() * 0.5F);
					if (e instanceof Yoldas y && !(e instanceof YerlesikBirim)) y.setNoAi(true); // sahibin peşinden yürümesin
					l.add(e.getId());
				}
				if (rakip != null) {
					var sb = sv.getScoreboard();
					sb.addPlayerToTeam(rakip.getScoreboardName(), Takimlar.takim(sb, Takimlar.KIRMIZI));
				}
				return l;
			});
			kontrol("birimler doğdu", kimlik, !kimlik.contains(-1));

			// Sesler (sunucuda): örümcek ayı değil
			String sesler = s.computeOnServer(sv -> {
				StringBuilder sb = new StringBuilder();
				for (int id : kimlik) {
					var e = sv.overworld().getEntity(id);
					sb.append(e instanceof Yoldas y ? y.ses().name() : "?").append(' ');
				}
				return sb.toString().trim();
			});
			kontrol("sesler", sesler, sesler.equals("AYI ORUMCEK HICLIK MEKANIK BITKI ORUMCEK"));
			kontrol("örümcek yaralanma sesi", Yoldas.Ses.ORUMCEK.yara, Yoldas.Ses.ORUMCEK.yara == SoundEvents.SPIDER_HURT);

			c.waitTicks(10);
			int once = CanCubugu.yoldasCizilen;
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot(ekranOnEki + "birimler");
			int kare = CanCubugu.yoldasCizilen - once;
			// 5 tick'te en az birkaç kare; her karede 6 çubuk
			kontrol("çizilen yoldaş çubuğu", kare, kare >= 6 * 3 && kare % 6 == 0);

			String renkler = c.computeOnClient(mc -> {
				StringBuilder sb = new StringBuilder();
				for (int id : kimlik) {
					var e = mc.level.getEntity(id);
					int r = e == null ? 0 : CanCubugu.takimRengi(e);
					sb.append(r == CanCubugu.DOST ? "D" : r == CanCubugu.RAKIP ? "R" : "?");
				}
				return sb.toString();
			});
			kontrol("çubuk renkleri (D dost, R rakip)", renkler, renkler.equals("DDDDDR"));

			c.runOnClient(mc -> com.kuzencraft.sampiyonlar.client.MacHud.durum = com.kuzencraft.sampiyonlar.network.MacPayload.BOS);
			s.runOnServer(sv -> {
				YerlesikBirim.hepsiniTemizle();
				for (int id : kimlik) {
					if (sv.overworld().getEntity(id) instanceof Yoldas y) y.bitir();
				}
				Takimlar.katil(oyuncu(sv), null);
			});
		}
		bitir("Yoldaş çubuğu");
	}
}
