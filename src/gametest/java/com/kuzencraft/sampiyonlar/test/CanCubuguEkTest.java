package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.BuyuKalkani;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.client.efekt.CanCubugu;
import com.kuzencraft.sampiyonlar.mac.Epikler;
import com.kuzencraft.sampiyonlar.network.GorunumPayload;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;

/**
 * Ar-Ge 23 A6 can çubuğu ekleri: Ejderha Yönü'm varken rakibin çubuğunda infaz çizgisi (oran json {@code epik.kadim.yon.infazEsik});
 * Ağır Yara simgesi; normal (emilim) ve büyü hasarı kalkanı ayrı miktarlarla; ani hasarda geriden eriyen iz önce eski oranda
 * durur, sonra yeni orana erir; sisteki rakibin satırı (infaz/kalkan) gelmez; maç sıfırlanınca gider.
 */
@Katman(Katman.ORTA)
public class CanCubuguEkTest extends GorunumOrtak {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			macKur(List.of());
			int id = rakipKur();

			// İnfaz eşiği: izleyene göre (Ejderha Yönü benim)
			double esik = s.computeOnServer(sv -> {
				Epikler.yonVer(oyuncu(sv));
				return LolVeri.epik().getAsJsonObject("kadim").getAsJsonObject("yon").get("infazEsik").getAsDouble();
			});
			GorunumPayload.Satir r = bekleSatir(id, x -> x.infaz() > 0);
			kontrol("infaz esigi (binde) json'dan", r == null ? -1 : r.infaz(), r != null && r.infaz() == (int) Math.round(esik * 1000));
			int benim = s.computeOnServer(sv -> oyuncu(sv).getId());
			GorunumPayload.Satir kendi = sunucuSatiri(benim);
			kontrol("kendi cubugumda infaz cizgisi yok", kendi == null ? 0 : kendi.infaz(), kendi == null || kendi.infaz() == 0);

			// Ağır Yara + kalkanlar
			s.runOnServer(sv -> {
				ServerPlayer f = bul(sv, RAKIP);
				f.setHealth(f.getMaxHealth() * 0.6F);
				AbilityManager.durum(f).statlar.geciciEkle("iyilesmeAzaltma", "can_cubugu_test", 0.4, 400, f.level().getGameTime());
				Destek.kalkan(f, 150, 400);
				BuyuKalkani.ver(f, 120, 400);
			});
			r = bekleSatir(id, x -> x.var(GorunumPayload.AGIR_YARA) && x.kalkan() > 0 && x.buyuKalkani() > 0);
			kontrol("agir yara + normal kalkan + buyu kalkani satirda", r == null ? -1 : r.kalkan(), r != null);
			int once = c.computeOnClient(mc -> CanCubugu.agirYaraCizilen);
			c.waitTicks(3);
			int sonra = c.computeOnClient(mc -> CanCubugu.agirYaraCizilen);
			kontrol("agir yara simgesi cizildi", sonra - once, sonra > once);
			ekran("infaz-yara-kalkan");

			// Eriyen iz: ani hasardan hemen sonra iz eski oranda, sonra yeni orana erir
			s.runOnServer(sv -> {
				ServerPlayer f = bul(sv, RAKIP);
				BuyuKalkani.kaldir(f);
				f.setAbsorptionAmount(0);
				f.setHealth(f.getMaxHealth());
			});
			c.waitTicks(10);
			s.runOnServer(sv -> bul(sv, RAKIP).setHealth(bul(sv, RAKIP).getMaxHealth() * 0.55F)); // ani kayıp (sahte oyuncu hasar hattından hasar almaz)
			c.waitTicks(3);
			float[] iz = c.computeOnClient(mc -> {
				var e = (net.minecraft.world.entity.LivingEntity) mc.level.getEntity(id);
				return new float[] {CanCubugu.izOrani(id), e.getHealth() / e.getMaxHealth()};
			});
			kontrol("hasardan hemen sonra iz eski oranda (oranin ustunde)", iz[0] - iz[1], iz[0] > iz[1] + 0.05F);
			ekran("eriyen-iz");
			c.waitTicks(50);
			float[] iz2 = c.computeOnClient(mc -> {
				var e = (net.minecraft.world.entity.LivingEntity) mc.level.getEntity(id);
				return new float[] {CanCubugu.izOrani(id), e.getHealth() / e.getMaxHealth()};
			});
			kontrol("sonra iz yeni orana eridi", iz2[0] - iz2[1], Math.abs(iz2[0] - iz2[1]) < 0.01F);

			// Sis
			siseGotur();
			GorunumPayload.Satir siste = sunucuSatiri(id);
			kontrol("sisteki rakibin infaz/kalkan satiri yok", siste == null ? 0 : 1, siste == null);
			int d = istemciSatirYokBekle(id, 40);
			kontrol("istemciden dustu", d, d >= 0);
			gorunureGetir();

			sifirlamaKontrol(id);
			kapat();
		}
		bitir("Can cubugu ekleri");
	}

	private GorunumPayload.Satir bekleSatir(int id, java.util.function.Predicate<GorunumPayload.Satir> k) {
		for (int i = 0; i < 40; i++) {
			GorunumPayload.Satir r = istemciSatiri(id);
			if (r != null && k.test(r)) return r;
			c.waitTick();
		}
		return null;
	}
}
