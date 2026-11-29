package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ModelAnimasyon;
import com.kuzencraft.sampiyonlar.champion.champions.KralMuhafizi;
import com.kuzencraft.sampiyonlar.client.model.Baglama;
import com.kuzencraft.sampiyonlar.client.model.Modeller;
import com.kuzencraft.sampiyonlar.client.model.SilahKemigi;
import com.kuzencraft.sampiyonlar.client.model.anim.AnimasyonDurumu;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;

/**
 * Kral Muhafızı 3B modeli (insan türünün bitmiş örneği, client/model/sampiyon/KralMuhafiziModeli): taşıma pozu (kılıç omza
 * yaslı; kol vanilya eşya tutma pozunda değil, silah kemiği dönük), düz vuruşun sıralı üç klibi (çapraz / ters / dikey),
 * Kesin Zafer'in güçlenen vuruşu kendi klibi ({@code ModelAnimasyon.OZEL}, sunucuda {@code KralMuhafizi.vurdu}), Yargı'nın
 * dönme klibi ölünce kesilir. Görüntü denetimi ModelTest'te ({@code python araclar/model_onizleme.py kral_muhafizi}).
 */
@Katman(Katman.ORTA)
public class KralMuhafiziModelTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		if (System.getProperty("sampiyonlar.harita") != null) return;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			hazirla("kral_muhafizi");
			c.runOnClient(mc -> mc.gui.setScreen(null));
			int ben = s.computeOnServer(sv -> oyuncu(sv).getId());
			int k = kukla(0, 2);
			c.waitTicks(5);
			tasimaPozu();
			duzVurusSirasi(ben, k);
			agirVurus(ben, k);
			yargiOlunceDurur(ben);
			temizle();
		}
		bitir("Kral Muhafızı modeli");
	}

	/** Klip yokken ana kol taşıma pozunda (vanilya eşya tutma pozu −18°, taşıma ≈ −32°), silah kemiği geriye dönük. */
	@SuppressWarnings({"rawtypes", "unchecked"})
	private void tasimaPozu() {
		float[] poz = c.computeOnClient(mc -> {
			AvatarRenderer cizici = (AvatarRenderer) mc.getEntityRenderDispatcher().getRenderer(mc.player);
			AvatarRenderState d = (AvatarRenderState) cizici.createRenderState(mc.player, 1F);
			PlayerModel m = (PlayerModel) cizici.getModel();
			m.setupAnim(d);
			return new float[] {m.rightArm.xRot * Mth.RAD_TO_DEG, ((SilahKemigi) m).sampiyonlar$silahKemigi().xRot * Mth.RAD_TO_DEG};
		});
		kontrol("tasima pozu: ana kol (derece, ~-32)", poz[0], poz[0] < -26 && poz[0] > -38);
		kontrol("tasima pozu: silah kemigi geriye (derece, ~60)", poz[1], poz[1] > 50 && poz[1] < 70);
	}

	/** Art arda üç düz vuruş sıralı bağlamanın üç farklı klibini oynatır. */
	private void duzVurusSirasi(int ben, int k) {
		Baglama duz = c.computeOnClient(mc -> Modeller.get("kral_muhafizi").baglama(ModelAnimasyon.DUZ_VURUS));
		kontrol("duz vurus sirali (3 klip)", duz.klipSayisi(), duz.klipSayisi() == 3);
		Set<Klip> gorulen = new HashSet<>();
		for (int i = 0; i < 3; i++) {
			bitmesiniBekle(ben);
			saldir(k);
			Klip klip = baslamasiniBekle(ben);
			if (duz.iceriyor(klip)) gorulen.add(klip);
		}
		kontrol("uc vurusta uc farkli savurma", gorulen.size(), gorulen.size() == 3);
	}

	/** Kesin Zafer'den sonraki vuruş düz vuruş klibi yerine ağır indirmeyi oynatır; ondan sonraki vuruş yine düz. */
	private void agirVurus(int ben, int k) {
		Klip agir = c.computeOnClient(mc -> Modeller.get("kral_muhafizi").baglama(ModelAnimasyon.OZEL + KralMuhafizi.ANIM_AGIR_VURUS).klip);
		bitmesiniBekle(ben);
		s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
		yetenek(0);
		c.waitTicks(2);
		bitmesiniBekle(ben);
		saldir(k);
		int t = 0;
		while (t++ < 20 && c.computeOnClient(mc -> AnimasyonDurumu.oynayan(ben) != agir)) c.waitTick();
		Klip q = c.computeOnClient(mc -> AnimasyonDurumu.oynayan(ben));
		kontrol("Q sonrasi vurus -> " + agir, String.valueOf(q), q == agir);
		bitmesiniBekle(ben);
		saldir(k);
		Klip sonra = baslamasiniBekle(ben);
		kontrol("guclenme bir vurusluk (sonraki vurus duz)", String.valueOf(sonra), sonra != null && sonra != agir);
	}

	/** Yargı dönerken ölünce sunucu dönme klibini keser (dirilince kaldığı yerden dönmesin). */
	private void yargiOlunceDurur(int ben) {
		Klip donme = c.computeOnClient(mc -> Modeller.get("kral_muhafizi").baglama(2).klip);
		bitmesiniBekle(ben);
		s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
		yetenek(2);
		int t = 0;
		while (t++ < 20 && c.computeOnClient(mc -> AnimasyonDurumu.oynayan(ben) != donme)) c.waitTick();
		boolean donuyor = c.computeOnClient(mc -> AnimasyonDurumu.oynayan(ben) == donme);
		kontrol("E -> donme klibi", donuyor, donuyor);
		s.runOnServer(sv -> AbilityManager.oyuncuOldu(oyuncu(sv)));
		t = 0;
		while (t++ < 10 && c.computeOnClient(mc -> AnimasyonDurumu.oynayan(ben) != null)) c.waitTick();
		boolean durdu = c.computeOnClient(mc -> AnimasyonDurumu.oynayan(ben) == null);
		kontrol("olunce donme klibi kesildi (" + t + " tick)", durdu, durdu);
	}

	private void bitmesiniBekle(int ben) {
		int t = 0;
		while (t++ < 40 && c.computeOnClient(mc -> AnimasyonDurumu.oynayan(ben) != null)) c.waitTick();
	}

	private Klip baslamasiniBekle(int ben) {
		int t = 0;
		while (t++ < 20 && c.computeOnClient(mc -> AnimasyonDurumu.oynayan(ben) == null)) c.waitTick();
		return c.computeOnClient(mc -> AnimasyonDurumu.oynayan(ben));
	}
}
