package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.client.efekt.Gorunum;
import com.kuzencraft.sampiyonlar.client.efekt.Halkalar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Orman;
import com.kuzencraft.sampiyonlar.mac.OrmanCanavari;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.GorunumPayload;
import com.kuzencraft.sampiyonlar.stat.BirimGorunumu;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;

/**
 * Ar-Ge 23 A9 orman canavarı sabır çubuğu + çekme sınırı halkası: bekleyen kampta yok; vurulan canavarda kamp noktası ve tasma
 * yarıçapı (json {@code orman.tasma}) gelir, halka ve sabır çubuğu çizilir; çekildikçe sabır azalır; tasmayı aşınca "dönüyor";
 * kampa varınca satır gider. Sisteki kampın satırı o takıma gitmez. Sıfırlama mantığı değişmedi (OrmanTest ayrıca ölçer).
 */
@Katman(Katman.ORTA)
public class SabirTest extends GorunumOrtak {
	private static final double KAMP_Z = -12.5;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			macKur(List.of(new VadiNoktalari.KampNoktasi("kurtlar", BEN.x, KAMP_Z)));
			Mac.oyunSuresiAyarla(56 * 20);
			int t = bekle(60, sv -> kurt() != null);
			kontrol("kurt kampi dogdu", t, t >= 0);
			s.runCommand("tp @p " + BEN.x + " " + BEN.y + " " + (KAMP_Z + 5) + " 180 15");
			c.waitTicks(10);
			int id = s.computeOnServer(sv -> kurt().getId());
			GorunumPayload.Canavar bos = canavarSatiri(id);
			kontrol("bekleyen canavarin satiri yok", bos == null ? 0 : 1, bos == null);

			s.runOnServer(sv -> Hasar.ver(oyuncu(sv), kurt(), 30, Hasar.Tur.FIZIKSEL, true));
			GorunumPayload.Canavar k = istemciBekle(id, x -> !x.donuyor() && x.hedef() >= 0);
			double tasma = s.computeOnServer(sv -> LolVeri.blok(LolVeri.orman().get("tasma").getAsDouble()));
			kontrol("saldiran canavar: tasma json'dan", k == null ? -1 : k.tasma(), k != null && Math.abs(k.tasma() - tasma) < 1.0E-3);
			c.waitTicks(4);
			List<String> cizilen = c.computeOnClient(mc -> List.copyOf(Halkalar.CIZILEN));
			kontrol("cekme siniri halkasi cizildi", cizilen.toString(), cizilen.contains(id + ":cekme"));
			float s1 = c.computeOnClient(mc -> Halkalar.sonSabir);
			ekran("sabir-dolu");

			// Çek: kamptan uzaklaş, kurt peşimden gelir; sabır azalır
			s.runCommand("tp @p " + BEN.x + " " + BEN.y + " " + (KAMP_Z + 10) + " 180 20");
			c.waitTicks(40);
			float s2 = c.computeOnClient(mc -> Halkalar.sonSabir);
			kontrol("cekildikce sabir azaliyor", s1 - s2, s1 > 0.5F && s2 < s1 - 0.2F);
			ekran("sabir-azaldi");

			// Tasmayı aş: döner; kampa varınca satır gider
			s.runCommand("tp @p " + BEN.x + " " + BEN.y + " " + (KAMP_Z + 26) + " 180 0"); // görüşümde kalsın (sis), kurt tasmayı aşsın
			k = istemciBekle(id, GorunumPayload.Canavar::donuyor);
			kontrol("tasma asilinca donuyor", k == null ? 0 : 1, k != null);
			int d = -1;
			for (int i = 0; i < 300 && d < 0; i++) {
				if (c.computeOnClient(mc -> !Gorunum.canavarlar().containsKey(id))) d = i;
				else c.waitTick();
			}
			kontrol("kampa varinca satir gider", d, d >= 0);

			// Sis: kırmızı rakip kampı görmüyorken saldırgan canavarın satırı ona gitmez
			benBurada();
			s.runOnServer(sv -> Hasar.ver(oyuncu(sv), kurt(), 30, Hasar.Tur.FIZIKSEL, true));
			rakipKur();
			tasi(SIS);
			c.waitTicks(15);
			boolean[] sis = s.computeOnServer(sv -> {
				int kid = kurt().getId();
				boolean bende = BirimGorunumu.paket(oyuncu(sv)).canavarlar().stream().anyMatch(x -> x.kimlik() == kid);
				boolean onda = BirimGorunumu.paket(bul(sv, RAKIP)).canavarlar().stream().anyMatch(x -> x.kimlik() == kid);
				return new boolean[] {bende, onda};
			});
			kontrol("goren takima satir gider", sis[0], sis[0]);
			kontrol("sisteki takima satir gitmez", sis[1], !sis[1]);

			int kid = s.computeOnServer(sv -> kurt().getId());
			s.runOnServer(Mac::iptal);
			int z = -1;
			for (int i = 0; i < 60 && z < 0; i++) {
				if (c.computeOnClient(mc -> !Gorunum.canavarlar().containsKey(kid))) z = i;
				else c.waitTick();
			}
			kontrol("mac sifirlaninca canavar satiri yok", z, z >= 0);
			kapat();
		}
		bitir("Sabir");
	}

	private static OrmanCanavari kurt() {
		for (Orman.Kamp k : Orman.kamplar()) {
			for (OrmanCanavari m : k.uyeler()) if (m.tur().equals("buyuk_kurt") && m.isAlive()) return m;
		}
		return null;
	}

	private GorunumPayload.Canavar canavarSatiri(int id) {
		return s.computeOnServer((MinecraftServer sv) -> {
			for (GorunumPayload.Canavar r : BirimGorunumu.paket(oyuncu(sv)).canavarlar()) if (r.kimlik() == id) return r;
			return null;
		});
	}

	private GorunumPayload.Canavar istemciBekle(int id, java.util.function.Predicate<GorunumPayload.Canavar> k) {
		for (int i = 0; i < 80; i++) {
			GorunumPayload.Canavar r = c.computeOnClient(mc -> Gorunum.canavarlar().get(id));
			if (r != null && k.test(r)) return r;
			c.waitTick();
		}
		return null;
	}
}
