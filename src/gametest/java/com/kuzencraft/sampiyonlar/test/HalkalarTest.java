package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.BuyuKalkani;
import com.kuzencraft.sampiyonlar.champion.Gorunmezlik;
import com.kuzencraft.sampiyonlar.client.efekt.Halkalar;
import com.kuzencraft.sampiyonlar.mac.Epikler;
import com.kuzencraft.sampiyonlar.mac.GeriCagir;
import com.kuzencraft.sampiyonlar.mac.Orman;
import com.kuzencraft.sampiyonlar.network.GorunumPayload;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;

/**
 * Ar-Ge 23 A3 dünya içi halkalar: Mavi, Kırmızı, Baron Eli, Ejderha Yönü, büyü kalkanı küresi, güçlendirilmiş geri çağırma
 * sarmalı rakipte çizilir (ekran görüntüsü); görünmez / sisteki rakibin halkası çizilmez; kendi halkam birinci şahısta
 * çizilmez, üçüncü şahısta çizilir; maç sıfırlanınca gider. Baron'lu minyon aurası bu testte yok (minyon kurulumu ayrı).
 */
@Katman(Katman.ORTA)
public class HalkalarTest extends GorunumOrtak {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			macKur(List.of());
			int id = rakipKur();
			s.runOnServer(sv -> {
				ServerPlayer f = bul(sv, RAKIP);
				Orman.guclendir(f, "mavi");
				Orman.guclendir(f, "kirmizi");
				Epikler.yonVer(f);
				baronEliVer(f);
				BuyuKalkani.ver(f, 200, 2000);
			});
			int t = istemciBitBekle(id, GorunumPayload.MAVI | GorunumPayload.BARON | GorunumPayload.BUYU_SIPERI, 40);
			kontrol("istemci: halka bitleri geldi", t, t >= 0);
			c.waitTicks(3);
			List<String> cizilen = c.computeOnClient(mc -> List.copyOf(Halkalar.CIZILEN));
			for (String tur : new String[] {"mavi", "kirmizi", "baron", "yon", "kalkan"}) {
				kontrol("rakipte " + tur + " halkasi cizildi", cizilen.toString(), cizilen.contains(id + ":" + tur));
			}
			ekran("rakip-halkalar");

			// Baron Eli'nin güçlendirdiği minyon: mor aura (minyon doğmazsa ölçüm yazılmaz, satırda belirtilir)
			int minyon = s.computeOnServer(sv -> {
				var m = com.kuzencraft.sampiyonlar.mac.Minyonlar.dogur(sv, com.kuzencraft.sampiyonlar.champion.Takimlar.KIRMIZI, "orta",
						com.kuzencraft.sampiyonlar.mac.Minyon.Tur.YAKIN, 600);
				if (m == null) return -1;
				m.snapTo(ACIK.x + 2.5, ACIK.y, ACIK.z, 180, 0);
				m.setNoAi(true);
				com.kuzencraft.sampiyonlar.mac.BaronEliMinyon.guclendir(m);
				return m.getId();
			});
			if (minyon < 0) {
				satir("minyon dogmadi (koridor yok): Baron'lu minyon aurasi olculmedi");
			} else {
				int tm = istemciBitBekle(minyon, GorunumPayload.BARON_MINYON, 40);
				kontrol("baronlu minyon biti", tm, tm >= 0);
				c.waitTicks(3);
				List<String> m2 = c.computeOnClient(mc -> List.copyOf(Halkalar.CIZILEN));
				kontrol("baronlu minyon aurasi cizildi", m2.toString(), m2.contains(minyon + ":baron_minyon"));
				ekran("baron-minyon");
			}

			// Güçlendirilmiş geri çağırma: Baron Eli + kanal → mor sarmal
			s.runOnServer(sv -> GeriCagir.baslat(bul(sv, RAKIP)));
			t = istemciBitBekle(id, GorunumPayload.GUCLU_DONUS, 40);
			kontrol("baronlu geri cagirma biti", t, t >= 0);
			c.waitTicks(10);
			cizilen = c.computeOnClient(mc -> List.copyOf(Halkalar.CIZILEN));
			kontrol("mor sarmal cizildi", cizilen.toString(), cizilen.contains(id + ":sarmal"));
			ekran("baron-geri-cagirma");
			s.runOnServer(sv -> GeriCagir.iptal(bul(sv, RAKIP), "hareket"));

			// Görünmez rakip: satırı gelmez, halkası çizilmez
			s.runOnServer(sv -> Gorunmezlik.ver(bul(sv, RAKIP), 200));
			int d = istemciSatirYokBekle(id, 40);
			kontrol("gorunmez rakibin satiri gitmez", d, d >= 0);
			cizilen = c.computeOnClient(mc -> List.copyOf(Halkalar.CIZILEN));
			kontrol("gorunmez rakibin halkasi yok", cizilen.toString(), cizilen.stream().noneMatch(x -> x.startsWith(id + ":")));
			s.runOnServer(sv -> Gorunmezlik.boz(bul(sv, RAKIP)));
			t = istemciBitBekle(id, GorunumPayload.MAVI, 40);
			kontrol("gorunmezlik bitince geri geldi", t, t >= 0);

			// Sis
			siseGotur();
			d = istemciSatirYokBekle(id, 40);
			kontrol("sisteki rakibin satiri gitmez", d, d >= 0);
			gorunureGetir();

			// Kendi halkam: birinci şahısta yok, üçüncü şahısta var
			int ben = s.computeOnServer(sv -> {
				Orman.guclendir(oyuncu(sv), "mavi");
				return oyuncu(sv).getId();
			});
			t = istemciBitBekle(ben, GorunumPayload.MAVI, 40);
			kontrol("kendi satirim geldi", t, t >= 0);
			c.waitTicks(2);
			cizilen = c.computeOnClient(mc -> List.copyOf(Halkalar.CIZILEN));
			kontrol("birinci sahista kendi halkam cizilmez", cizilen.toString(), !cizilen.contains(ben + ":mavi"));
			c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
			c.waitTicks(3);
			cizilen = c.computeOnClient(mc -> List.copyOf(Halkalar.CIZILEN));
			kontrol("ucuncu sahista kendi halkam cizilir", cizilen.toString(), cizilen.contains(ben + ":mavi"));
			c.takeScreenshot(ekranOnEki + "kendi-f5");
			c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));

			sifirlamaKontrol(id);
			kapat();
		}
		bitir("Halkalar");
	}
}
