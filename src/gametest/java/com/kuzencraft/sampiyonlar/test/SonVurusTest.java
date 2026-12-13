package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.GorunumAyari;
import com.kuzencraft.sampiyonlar.client.efekt.SonVurusGostergesi;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.network.SonVurusPayload;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.SonVurus;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Son vuruş göstergesi (LoL "Last Hit Assist"; sunucu {@code stat/SonVurus}, istemci {@code client/efekt/SonVurusGostergesi}):
 * <ol>
 *   <li>Sunucu listesi: görünür rakip minyon var (hasar = {@code SonVurus.duzVurus}, adıma aşağı yuvarlı); dost minyon ve
 *       rakip süper minyon yok.</li>
 *   <li>Eşiğin üstünde (can = 2 × hasar) işaret yok; eşikte (can = 0,9 × hasar) çubuk beyaz çizilir (ekran görüntüleri
 *       {@code ustunde}, {@code esikte}).</li>
 *   <li>Ayar kapalıyken işaret yok.</li>
 *   <li>Gösterge doğru söyler: işaretliyken gerçek bir düz vuruş hasarı ({@code Hasar.ver}, otomatik) minyonu öldürür.</li>
 * </ol>
 */
@Katman(Katman.ORTA)
public class SonVurusTest extends GorunumOrtak {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			c.runOnClient(mc -> GorunumAyari.varsayilan());
			macKur(List.of());
			Vec3 yer = BEN.add(0, 0, -4);
			int rakip = s.computeOnServer(sv -> minyon(sv, Minyon.Tur.YAKIN, Takimlar.KIRMIZI, yer).getId());
			int dost = s.computeOnServer(sv -> minyon(sv, Minyon.Tur.YAKIN, Takimlar.MAVI, yer.add(-2, 0, 0)).getId());
			int superM = s.computeOnServer(sv -> minyon(sv, Minyon.Tur.SUPER, Takimlar.KIRMIZI, yer.add(2.5, 0, -1)).getId());
			c.waitTicks(10);

			// 1. Sunucu listesi
			float[] sunucu = s.computeOnServer(sv -> {
				var p = oyuncu(sv);
				SonVurusPayload pk = SonVurus.paket(p);
				float h = -1;
				boolean dostVar = false, superVar = false;
				for (SonVurusPayload.Satir r : pk.satirlar()) {
					if (r.kimlik() == rakip) h = r.hasar();
					dostVar |= r.kimlik() == dost;
					superVar |= r.kimlik() == superM;
				}
				double beklenen = SonVurus.duzVurus(p, AbilityManager.durum(p), (LivingEntity) sv.overworld().getEntity(rakip));
				return new float[] {h, (float) beklenen, dostVar ? 1 : 0, superVar ? 1 : 0};
			});
			System.out.println("[SON_VURUS] hasar " + sunucu[0] + " (ham " + sunucu[1] + ")");
			kontrol("rakip minyon listede, hasar > 0", sunucu[0], sunucu[0] > 0);
			kontrol("hasar duzVurus'un asagi yuvarlanmisi", sunucu[0], sunucu[0] <= sunucu[1] && sunucu[1] - sunucu[0] < 0.051);
			kontrol("dost minyon listede yok", sunucu[2], sunucu[2] == 0);
			kontrol("super minyon listede yok (LoL)", sunucu[3], sunucu[3] == 0);
			float hasar = sunucu[0];
			int t = -1;
			for (int i = 0; i <= 40 && t < 0; i++) {
				Float h = c.computeOnClient(mc -> SonVurusGostergesi.hasar(rakip));
				if (h != null && Math.abs(h - hasar) < 1.0E-4) t = i;
				else c.waitTick();
			}
			kontrol("istemciye hasar geldi", t, t >= 0);

			// 2. Eşiğin üstü / eşik
			canAyarla(rakip, hasar * 2);
			boolean ustunde = isaretli(rakip);
			kontrol("esigin ustunde isaret yok", ustunde ? 1 : 0, !ustunde);
			ekran("ustunde");
			canAyarla(rakip, hasar * 0.9F);
			boolean esikte = isaretli(rakip);
			kontrol("esikte isaret var", esikte ? 1 : 0, esikte);
			int once = c.computeOnClient(mc -> SonVurusGostergesi.cizilen);
			c.waitTicks(3);
			int sonra = c.computeOnClient(mc -> SonVurusGostergesi.cizilen);
			kontrol("cubuk gosterge rengiyle cizildi", sonra - once, sonra > once);
			ekran("esikte");

			// 3. Ayar kapalı
			c.runOnClient(mc -> GorunumAyari.get().sonVurusGostergesi = false);
			boolean kapali = isaretli(rakip);
			kontrol("ayar kapali: isaret yok", kapali ? 1 : 0, !kapali);
			c.runOnClient(mc -> GorunumAyari.varsayilan());

			// 4. Gerçek düz vuruş öldürür
			boolean oldu = s.computeOnServer(sv -> {
				var p = oyuncu(sv);
				var st = AbilityManager.durum(p).statlar;
				LivingEntity m = (LivingEntity) sv.overworld().getEntity(rakip);
				Hasar.ver(p, m, st.ad() + st.bonus("isabet"), Hasar.Tur.FIZIKSEL, true);
				return !m.isAlive();
			});
			kontrol("isaretli minyonu duz vurus oldurur", oldu ? 1 : 0, oldu);

			s.runOnServer(sv -> {
				for (var e : sv.overworld().getAllEntities()) if (e instanceof Minyon m) m.discard();
			});
			kapat();
		}
		c.runOnClient(mc -> GorunumAyari.varsayilan());
		bitir("Son vurus gostergesi");
	}

	private void canAyarla(int id, float can) {
		s.runOnServer(sv -> ((LivingEntity) sv.overworld().getEntity(id)).setHealth(can));
		c.waitTicks(3);
	}

	private boolean isaretli(int id) {
		return c.computeOnClient(mc -> {
			var e = mc.level.getEntity(id);
			return e instanceof LivingEntity m && SonVurusGostergesi.oldurur(m);
		});
	}

	/** Sis yalnız Minyonlar'ın canlı listesindeki minyonları görüş hesabına katar (dalgadan doğan gibi); test minyonu da girer. */
	@SuppressWarnings("unchecked")
	private static void canliyaEkle(Minyon m) {
		try {
			var f = com.kuzencraft.sampiyonlar.mac.Minyonlar.class.getDeclaredField("CANLI");
			f.setAccessible(true);
			((List<Minyon>) f.get(null)).add(m);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Yerinde duran (yapay zekâsız) minyon. */
	private static Minyon minyon(MinecraftServer sv, Minyon.Tur tur, String takim, Vec3 yer) {
		var level = sv.overworld();
		Minyon m = Sampiyonlar.MINYON.create(level, EntitySpawnReason.EVENT);
		m.snapTo(yer.x, yer.y, yer.z, 0, 0);
		m.kur(tur, takim, new ArrayList<>(List.of(yer, yer.add(0, 0, 0.01))), 0, 0);
		m.setNoAi(true);
		level.addFreshEntity(m);
		sv.getScoreboard().addPlayerToTeam(m.getScoreboardName(), Takimlar.takim(sv.getScoreboard(), takim));
		canliyaEkle(m);
		return m;
	}
}
