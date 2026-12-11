package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.AtisAyari;
import com.kuzencraft.sampiyonlar.client.IstemciDurumu;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Entity;

/**
 * B9 ("Yalnız şampiyonları hedefle" — Z tuşu):
 * <ul>
 *   <li>Z kapalıyken öndeki minyona vurur; Z açıkken ışın minyonun içinden geçip arkadaki şampiyonu (kukla) vurur.</li>
 *   <li>Hedefli yetenekler (Gece Avcısı E) Z açıkken minyonu atlayıp arkasındaki kuklayı vurur.</li>
 *   <li>Z açıkken nişangâh çevresinde çerçeve gösterilir; basılı tutma tercihi ve IstemciDurumu.sifirla() temizliği çalışır.</li>
 * </ul>
 */
@Katman(Katman.HIZLI)
public class YalnizSampiyonTest extends TestTabani {
	public YalnizSampiyonTest() {
		bicim = "%.1f";
	}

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

			// --- 1. Otomatik saldırı: önde minyon, arkada kukla ---
			hazirla("gece_avcisi");
			s.runCommand("tp @p 0.5 -60 0.5 0 14");
			int kuklaId = kukla(0, 6.5);
			int minyonId = s.computeOnServer(sv -> {
				Minyon m = Minyonlar.dogur(sv, Takimlar.KIRMIZI, "orta", Minyon.Tur.YAKIN, 600);
				m.snapTo(0.5, -60, 3.5, 180, 0);
				m.setNoAi(true);
				return m.getId();
			});
			c.waitTicks(4);

			// Z kapalı: öndeki minyonu vurur
			c.getInput().pressKey(o -> o.keyAttack);
			c.waitTicks(12);
			float mKayip0 = minyonKayip(minyonId);
			float kKayip0 = kayip(kuklaId);
			kontrol("Z kapali: ondeki minyon hasar aldi", mKayip0, mKayip0 > 0);
			kontrol("Z kapali: arkadaki kukla hasar almadi", kKayip0, kKayip0 == 0);

			// Z aç: nişangâh göstergesi ve ekran görüntüsü
			c.getInput().pressKey(SampiyonlarClient.YALNIZ_SAMPIYON_TUSU);
			c.waitTicks(3);
			boolean etkin = c.computeOnClient(mc -> SampiyonlarClient.yalnizSampiyonEtkin());
			kontrol("Z tusu ac/kapa etkin", etkin ? 1 : 0, etkin);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot("yalnizsampiyon-nisangah");

			// Saldırı sırasını sıfırla ve sol tıkla: minyonu atlayıp kuklayı vurmalı
			s.runOnServer(sv -> st(sv).sonrakiSaldiri = 0);
			float mCanOnce = minyonCan(minyonId);
			c.getInput().pressKey(o -> o.keyAttack);
			c.waitTicks(14);
			float mCanSonra = minyonCan(minyonId);
			float kKayip1 = kayip(kuklaId);
			kontrol("Z acik: minyon hasar almadi", mCanOnce - mCanSonra, Math.abs(mCanOnce - mCanSonra) < 0.01);
			kontrol("Z acik: arkadaki kukla normal vurusla vuruldu", kKayip1, kKayip1 > 0);

			// --- 2. Hedefli yetenek (Gece Avcısı E): Z açıkken minyonu atlayıp kuklayı vurur ---
			s.runOnServer(sv -> {
				AbilityManager.sayaclariSifirla(oyuncu(sv));
				st(sv).mana = st(sv).maxMana();
				if (sv.overworld().getEntity(kuklaId) instanceof Entity k) k.setPos(0.5, -60, 6.5);
				if (sv.overworld().getEntity(kuklaId) instanceof net.minecraft.world.entity.LivingEntity le) le.setHealth(le.getMaxHealth());
			});
			c.waitTicks(3);
			float mCanYetenekOnce = minyonCan(minyonId);
			c.runOnClient(mc -> SampiyonlarClient.hizliAtis = true);
			c.getInput().pressKey(SampiyonlarClient.TUSLAR[2]);
			c.waitTicks(10);
			float mCanYetenekSonra = minyonCan(minyonId);
			float kYetenekKayip = kayip(kuklaId);
			kontrol("Z acik yetenek: minyon hasar almadi", mCanYetenekOnce - mCanYetenekSonra, Math.abs(mCanYetenekOnce - mCanYetenekSonra) < 0.01);
			kontrol("Z acik yetenek: arkadaki kukla vuruldu", kYetenekKayip, kYetenekKayip > 0);

			// --- 3. Basılı tutma modu ve IstemciDurumu.sifirla() ---
			c.runOnClient(mc -> AtisAyari.get().yalnizSampiyonBasiliTut = true);
			c.waitTicks(2);
			boolean birakikken = c.computeOnClient(mc -> SampiyonlarClient.yalnizSampiyonEtkin());
			c.getInput().holdKey(SampiyonlarClient.YALNIZ_SAMPIYON_TUSU);
			c.waitTicks(2);
			boolean basiliyken = c.computeOnClient(mc -> SampiyonlarClient.yalnizSampiyonEtkin());
			c.getInput().releaseKey(SampiyonlarClient.YALNIZ_SAMPIYON_TUSU);
			c.waitTicks(2);
			boolean birakinca = c.computeOnClient(mc -> SampiyonlarClient.yalnizSampiyonEtkin());
			kontrol("basili tut modu: basiliyken acik, birakinca kapali", basiliyken ? 1 : 0, !birakikken && basiliyken && !birakinca);

			c.runOnClient(mc -> {
				AtisAyari.get().yalnizSampiyonBasiliTut = false;
				IstemciDurumu.sifirla();
			});
			c.waitTicks(2);
			boolean sifir = c.computeOnClient(mc -> SampiyonlarClient.yalnizSampiyonEtkin());
			kontrol("IstemciDurumu.sifirla() sonrasi kapali", sifir ? 1 : 0, !sifir);

			s.runOnServer(sv -> {
				if (sv.overworld().getEntity(minyonId) instanceof Minyon m) m.discard();
				Takimlar.katil(oyuncu(sv), null);
			});
			temizle();
		}
		bitir("Yalniz sampiyon");
	}

	private float minyonCan(int id) {
		return s.computeOnServer(sv -> sv.overworld().getEntity(id) instanceof Minyon m ? m.getHealth() : -1F);
	}

	private float minyonKayip(int id) {
		return s.computeOnServer(sv -> sv.overworld().getEntity(id) instanceof Minyon m ? m.getMaxHealth() - m.getHealth() : -1F);
	}
}
