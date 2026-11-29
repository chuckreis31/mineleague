package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;

/**
 * Yalnız şampiyona atılan hedefli yetenek ({@code Hedefleme.nisanAlinanSampiyon}; 21 Kasım geri bildirimi, madde 17): Kara
 * Büyücü'nün ultisi (LoL Kara Büyücü R) nişangahtaki minyona atılmaz; minyonun arkasındaki düşman şampiyonu (kukla) bulur ve
 * vurur, minyon hasar almaz. Önünde yalnız minyon varken ulti harcanmaz (mana ve bekleme yerinde).
 */
@Katman(Katman.HIZLI)
public class SampiyonHedefTest extends TestTabani {
	private int minyonId = -1;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("effect give @a minecraft:resistance infinite 255 true");
			Minyonlar.dalgalarKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, -40.5, 0);
				n.kirmizi = new VadiNoktalari.Us(0.5, -60, 60.5, 180);
				VadiNoktalari.kaydet(sv, n);
				Takimlar.katil(oyuncu(sv), Takimlar.MAVI);
			});

			// --- 1. Önde yalnız minyon: ulti atılmaz, harcanmaz ---
			hazirlaUlti();
			minyonKoy(4.5);
			double mana0 = s.computeOnServer(sv -> durum(sv).statlar.mana);
			s.runOnServer(sv -> AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(3, 0, 0)));
			c.waitTicks(30);
			double mana1 = s.computeOnServer(sv -> durum(sv).statlar.mana);
			float minyonKayip = s.computeOnServer(this::minyonKaybi);
			kontrol("yalniz minyon: ulti atilmadi (mana " + mana0 + " -> " + mana1 + ", minyon kaybi " + minyonKayip + ")", minyonKayip,
					minyonKayip == 0 && Math.abs(mana1 - mana0) < 0.01);

			// --- 2. Minyonun arkasında düşman şampiyon (kukla): ulti kuklaya gider ---
			hazirlaUlti();
			int kukla = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), new Vec3(0.5, -60, 9.5), 180, Takimlar.KIRMIZI, false).getId());
			c.waitTicks(3);
			s.runOnServer(sv -> AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(3, 0, 0)));
			c.waitTicks(40);
			float kuklaKayip = kayip(kukla);
			minyonKayip = s.computeOnServer(this::minyonKaybi);
			kontrol("minyon onde, kukla arkada: ulti kuklayi vurdu (kukla " + kuklaKayip + "), minyon hasarsiz (" + minyonKayip + ")",
					kuklaKayip, kuklaKayip > 1 && minyonKayip == 0);

			s.runOnServer(sv -> {
				Kukla.temizle(sv);
				if (sv.overworld().getEntity(minyonId) instanceof Minyon m) m.discard();
			});
		}
		bitir("Sampiyon hedefi");
	}

	/** Oyuncu (0.5, -60, 0.5) +z'ye bakar, Kara Büyücü, ulti hazır, mana dolu (en yüksek değer: fazlası kırpılır). */
	private void hazirlaUlti() {
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		c.waitTicks(2);
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), "kara_buyucu");
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			var d = AbilityManager.durum(oyuncu(sv));
			if (d != null && d.statlar != null) d.statlar.mana = d.statlar.maxMana();
		});
		c.waitTicks(3);
	}

	private void minyonKoy(double z) {
		minyonId = s.computeOnServer(sv -> {
			Minyon m = Minyonlar.dogur(sv, Takimlar.KIRMIZI, "orta", Minyon.Tur.YAKIN, 600);
			if (m == null) return -1;
			m.snapTo(0.5, -60, z, 180, 0);
			m.setNoAi(true);
			return m.getId();
		});
		kontrol("minyon dogdu", minyonId, minyonId >= 0);
		c.waitTicks(3);
	}

	private float minyonKaybi(MinecraftServer sv) {
		return sv.overworld().getEntity(minyonId) instanceof Minyon m ? m.getMaxHealth() - m.getHealth() : -1F;
	}
}
