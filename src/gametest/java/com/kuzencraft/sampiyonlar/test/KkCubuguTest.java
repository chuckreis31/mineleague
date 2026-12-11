package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Alay;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.client.efekt.Gorunum;
import com.kuzencraft.sampiyonlar.client.efekt.KkCubugu;
import com.kuzencraft.sampiyonlar.network.GorunumPayload;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.locale.Language;

/**
 * Ar-Ge 23 A5 baş üstü KK çubuğu: sersemletilen / köklenen / alay edilen rakibin can çubuğunun altında daralan süre çubuğu ve
 * durum adı (SERSEMLEDİ / STUNNED: iki dilde); süre sunucunun kaydından (toplam, bitiş) gelir ve istemcide daralır; KK
 * bitince çubuk gider; sisteki rakibin KK'si gelmez; maç sıfırlanınca KK silinir.
 */
@Katman(Katman.ORTA)
public class KkCubuguTest extends GorunumOrtak {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			macKur(List.of());
			int id = rakipKur();

			s.runOnServer(sv -> KitleKontrol.sersemlet(bul(sv, RAKIP), 200));
			GorunumPayload.Satir r = kkBekle(id, KitleKontrol.KkTuru.SERSEM);
			kontrol("istemci: sersem KK geldi", r == null ? -1 : r.kk(), r != null);
			// Test istemcisi İngilizce başlar: önce EN, sonra TR, sonra eski dile dönülür
			String ilkDil = c.computeOnClient(mc -> mc.options.languageCode);
			dil("en_us");
			c.waitTicks(3);
			List<String> ad = c.computeOnClient(mc -> List.copyOf(KkCubugu.CIZILEN));
			kontrol("EN: STUNNED", ad.toString(), ad.contains("STUNNED"));
			float o1 = oran(id);
			ekran("stunned-en");
			c.waitTicks(25);
			float o2 = oran(id);
			kontrol("sure cubugu daraliyor", o1 - o2, o1 > o2 + 0.1F && o2 > 0);
			dil("tr_tr");
			c.waitTicks(3);
			ad = c.computeOnClient(mc -> List.copyOf(KkCubugu.CIZILEN));
			kontrol("TR: SERSEMLEDI yazildi", ad.toString(), ad.contains("SERSEMLEDİ"));
			ekran("sersem-tr");

			// KK bitince gider
			int t = -1;
			for (int i = 0; i < 260 && t < 0; i++) {
				if (c.computeOnClient(mc -> Gorunum.kk(Gorunum.satir(id), 0) == null)) t = i;
				else c.waitTick();
			}
			kontrol("KK bitince cubuk yok", t, t >= 0);

			// Kök ve alay: türün adı
			s.runOnServer(sv -> KitleKontrol.kokle(bul(sv, RAKIP), 80));
			r = kkBekle(id, KitleKontrol.KkTuru.KOK);
			kontrol("kok KK geldi", r == null ? -1 : r.kk(), r != null);
			s.runOnServer(sv -> Alay.alayEt(bul(sv, RAKIP), oyuncu(sv), 60));
			r = kkBekle(id, KitleKontrol.KkTuru.ALAY);
			kontrol("alay kokten once gelir (oncelik)", r == null ? -1 : r.kk(), r != null);
			c.waitTicks(3);
			ad = c.computeOnClient(mc -> List.copyOf(KkCubugu.CIZILEN));
			kontrol("ALAY EDILDI yazildi", ad.toString(), ad.contains("ALAY EDİLDİ"));
			ekran("alay");
			if (!"tr_tr".equals(ilkDil)) dil(ilkDil);

			// Sis: sisteki rakibin KK'si gelmez
			siseGotur();
			s.runOnServer(sv -> KitleKontrol.sersemlet(bul(sv, RAKIP), 100));
			c.waitTicks(15);
			GorunumPayload.Satir siste = sunucuSatiri(id);
			kontrol("sisteki rakibin KK satiri yok", siste == null ? 0 : siste.kk(), siste == null);
			gorunureGetir();
			r = kkBekle(id, KitleKontrol.KkTuru.SERSEM);
			kontrol("gorununce KK gelir", r == null ? -1 : r.kk(), r != null);

			sifirlamaKontrol(id);
			kapat();
		}
		bitir("KK cubugu");
	}

	private GorunumPayload.Satir kkBekle(int id, KitleKontrol.KkTuru tur) {
		for (int i = 0; i < 40; i++) {
			GorunumPayload.Satir r = istemciSatiri(id);
			if (r != null && r.kk() == tur.ordinal()) return r;
			c.waitTick();
		}
		return null;
	}

	private float oran(int id) {
		return c.computeOnClient(mc -> {
			float[] k = Gorunum.kk(Gorunum.satir(id), 0);
			return k == null ? -1F : k[0];
		});
	}

	private void dil(String dil) {
		c.runOnClient(mc -> {
			mc.options.languageCode = dil;
			mc.getLanguageManager().setSelected(dil);
			mc.reloadResourcePacks();
		});
		String hedef = dil.equals("tr_tr") ? "SERSEMLEDİ" : "STUNNED";
		c.waitFor(mc -> mc.gui.overlay() == null && Language.getInstance().getOrDefault("sampiyonlar.savas.kk.sersem").equals(hedef), 20 * 60);
	}
}
