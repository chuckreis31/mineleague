package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.kalkan.Kalkan;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import java.util.Properties;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Vadi kalkanı K1, gerçek bağlantıyla (ayrılmış sunucu, port 25599): (1) maçta düşüp dönen oyuncu kalkanda kalır (kasa
 * kalıcı, envanter boş, yabancı değiştirici yok, yeni oyuncu nesnesinde de yabancı değiştirici eklenemez); (2) maç biterken
 * çevrimdışı olan oyuncu girişte her şeyini geri alır; (3) sunucu "çöküşü": oyuncu çevrimdışıyken bellekteki maç gider
 * (sunucu duruşu sıfırlaması, kalkan çıkışı yapılmadan), girişte kasa dolu ve maç yok → her şey geri.
 */
@Katman(Katman.GECE)
public class KalkanBaglantiTest extends TestTabani {
	private static final Identifier YABANCI = YabanciTestModu.id("guc");

	public KalkanBaglantiTest() {
		super("KALKAN_BAGLANTI");
	}

	@Override
	public void runTest(ClientGameTestContext c) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = c;
		Properties ayar = new Properties();
		ayar.setProperty("server-port", port(25599));
		ayar.setProperty("level-name", "sampiyonlar_test_kalkan");
		Minyonlar.dalgalarKapali = true;
		Dukkan.pasifAltinKapali = true;
		try (TestDedicatedServerContext s = c.worldBuilder().createServer(ayar)) {
			TestDedicatedServerConnection baglanti = s.connect();
			baglanti.waitForChunksRender();
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runCommand("gamemode survival @a");
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 180);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");

			// --- Tur 1: maçta düşüp dönme ---
			macaGir(s);
			String macta = s.computeOnServer(sv -> durum(oyuncu(sv)));
			kontrol("mac: kalkanda, envanter bos, yabanci degistirici yok", macta, macta.equals("kalkan=true kilic=false gogus=false yabanci=false"));
			baglanti.close();
			c.waitTicks(30);
			baglanti = s.connect();
			baglanti.waitForChunksRender();
			c.waitTicks(20);
			String geri = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.getAttribute(Attributes.ATTACK_DAMAGE).addPermanentModifier(new AttributeModifier(YabanciTestModu.id("donus"), 2, AttributeModifier.Operation.ADD_VALUE));
				return durum(p) + " macta=" + Mac.mactaMi(p) + " engel=" + !p.getAttribute(Attributes.ATTACK_DAMAGE).hasModifier(YabanciTestModu.id("donus"));
			});
			kontrol("yeniden baglanma: kalkanda kalir, yeni oyuncu nesnesinde de yabanci degistirici eklenemez", geri,
					geri.equals("kalkan=true kilic=false gogus=false yabanci=false macta=true engel=true"));

			// --- Tur 2: maç biterken çevrimdışı → girişte geri ---
			baglanti.close();
			c.waitTicks(5);
			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			baglanti = s.connect();
			baglanti.waitForChunksRender();
			c.waitTicks(20);
			String sonra = s.computeOnServer(sv -> durum(oyuncu(sv)));
			kontrol("mac sonu cevrimdisi: girişte her sey geri", sonra, sonra.equals("kalkan=false kilic=true gogus=true yabanci=true"));

			// --- Tur 3: sunucu "çöküşü" (bellekteki maç gitti, kalkan çıkışı yapılmadı) → girişte geri ---
			macaGir(s);
			String ikinci = s.computeOnServer(sv -> durum(oyuncu(sv)));
			kontrol("ikinci mac: kalkanda", ikinci, ikinci.equals("kalkan=true kilic=false gogus=false yabanci=false"));
			baglanti.close();
			c.waitTicks(5);
			String cokus = s.computeOnServer(sv -> {
				MacDurumu.sunucuDur(sv); // sunucu duruşunun sıfırlaması: maç bellekten gider (oyuncu çevrimdışı: kasası diskte)
				return Mac.asama().toString();
			});
			kontrol("cokus: mac bellekten gitti", cokus, cokus.equals("BEKLEME"));
			baglanti = s.connect();
			baglanti.waitForChunksRender();
			c.waitTicks(20);
			String cokusSonra = s.computeOnServer(sv -> durum(oyuncu(sv)) + " tasan=" + oyuncu(sv).hasAttached(Kalkan.TASAN));
			kontrol("cokus: kasa dolu, mac yok → girişte her sey geri", cokusSonra, cokusSonra.equals("kalkan=false kilic=true gogus=true yabanci=true tasan=false"));
			baglanti.close();
		}
		bitir("Vadi kalkanı (bağlantı)");
	}

	/** Eşya + yabancı değiştirici verir (yoksa), maçı başlatır ve oyuna geçirir. */
	private void macaGir(TestDedicatedServerContext s) {
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			if (p.getInventory().getItem(0).isEmpty()) p.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
			if (p.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
			var o = p.getAttribute(Attributes.ATTACK_DAMAGE);
			if (!o.hasModifier(YABANCI)) o.addPermanentModifier(new AttributeModifier(YABANCI, 3, AttributeModifier.Operation.ADD_VALUE));
			String h = Mac.baslat(sv);
			if (h != null) System.out.println("[KALKAN_BAGLANTI] baslat hatasi: " + h);
		});
		c.waitTicks(5);
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), "kasif");
			Mac.kilitlendi(oyuncu(sv), "kasif");
			Mac.secimSayaci(2);
		});
		c.waitTicks(20);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		boolean oyunda = s.computeOnServer(sv -> Mac.asama() == Mac.Asama.OYUN && Mac.mactaMi(oyuncu(sv)));
		kontrol("mac basladi", oyunda ? 1 : 0, oyunda);
	}

	private static String durum(ServerPlayer p) {
		return "kalkan=" + Kalkan.kalkanda(p) + " kilic=" + p.getInventory().getItem(0).is(Items.DIAMOND_SWORD)
				+ " gogus=" + p.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE)
				+ " yabanci=" + p.getAttribute(Attributes.ATTACK_DAMAGE).hasModifier(YABANCI);
	}
}
