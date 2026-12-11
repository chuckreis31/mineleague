package com.kuzencraft.sampiyonlar.test;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Epikler;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Orman;
import com.kuzencraft.sampiyonlar.mac.OrmanYavrusu;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.level.ServerPlayer;

/**
 * B5: Kırmızı güç savaş dışı can yenilemesi (%0.5 / %1 / %3 azami can; minyon olmayan savaşta durur) ve
 * Draconic güçlendirme paylaşımı (arma ruhu; wiki Red Brambleback / Crest of Cinders, V14.1'den beri): ruh yalnız Draconic kampta kalır;
 * öldüren yavru sahibiyse herhangi bir dost, değilse yalnız yavru sahibi dost alır; öldüren alamaz ({@code Orman.olumdeRuhBirak}).
 */
@Katman(Katman.HIZLI)
public class KirmiziPaylasimTest extends TestTabani {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(80.5, -60, 80.5, 180);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);

			JsonObject kg = LolVeri.orman().getAsJsonObject("kirmiziGuc");
			int aralikTick = (int) Math.round(kg.get("canYenilemeAralik").getAsDouble() * 20);
			int savasDisiTick = (int) Math.round(kg.get("canYenilemeSavasDisi").getAsDouble() * 20);
			var yenileBasamak = kg.getAsJsonArray("canYenilemeBasamak");
			var yenileOran = kg.getAsJsonArray("canYenilemeOran");
			double oranSv13 = yenileOran.get(yenileOran.size() - 1).getAsDouble();

			// Kırmızı güç ver ve canı yarıya indir (doğal regen'i sıfırla ki yalnız kırmızı güç ölçülsün)
			s.runCommand("tp @p 25.5 -60 0.5 0 0");
			c.waitTicks(2);
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				st(sv).seviye = 13;
				com.kuzencraft.sampiyonlar.stat.StatMotoru.uygula(p, st(sv));
				Orman.guclendir(p, "kirmizi");
				st(sv).kaliciAyarla("canYenilemeDuz", "test_sifirla", -st(sv).canYenileme());
				p.setHealth(p.getMaxHealth() * 0.5F);
			});

			// Savaşta yenilenme olmamalı
			int tick0 = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				int t = Math.max(Mac.oyunSuresi(), savasDisiTick + 200);
				t = ((t / aralikTick) + 1) * aralikTick;
				Mac.oyunSuresiAyarla(t - 1);
				Epikler.savasKaydi(p, sv.overworld().damageSources().generic());
				return t;
			});
			float canSavasOnce = s.computeOnServer(sv -> oyuncu(sv).getHealth());
			c.waitTicks(3);
			float canSavasSonra = s.computeOnServer(sv -> oyuncu(sv).getHealth());
			kontrol("kirmizi guc savastayken can yenilemez", Math.round(canSavasSonra - canSavasOnce),
					Math.abs(canSavasSonra - canSavasOnce) < 0.2F);

			// Savaş dışı (savasDisiTick+) ve aralikTick katında yenileme çalışır
			float canOnce = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.setHealth(p.getMaxHealth() * 0.5F);
				int t = tick0 + savasDisiTick + aralikTick;
				t = ((t / aralikTick) + 1) * aralikTick;
				Mac.oyunSuresiAyarla(t - 1);
				return p.getHealth();
			});
			c.waitTicks(3);
			float[] olcum = s.computeOnServer(sv -> new float[] {oyuncu(sv).getHealth(), oyuncu(sv).getMaxHealth()});
			float artis = olcum[0] - canOnce;
			float beklenen = (float) (olcum[1] * oranSv13);
			kontrol("kirmizi guc savas disi can yenilemesi (" + artis + " ~ " + beklenen + ")",
					Math.round(artis * 10), Math.abs(artis - beklenen) < Math.max(0.4F, beklenen * 0.35F));

			// Yama 26.1: 4 yenileme basamağının her biri (1, 4, 6, 11) doğru oranı uygular
			for (int bi = 0; bi < yenileBasamak.size() - 1; bi++) {
				int bSv = yenileBasamak.get(bi).getAsInt();
				double bOran = yenileOran.get(bi).getAsDouble();
				float bOnce = s.computeOnServer(sv -> {
					ServerPlayer p = oyuncu(sv);
					st(sv).seviye = bSv;
					com.kuzencraft.sampiyonlar.stat.StatMotoru.uygula(p, st(sv));
					st(sv).kaliciAyarla("canYenilemeDuz", "test_sifirla", 0);
					st(sv).kaliciAyarla("canYenilemeDuz", "test_sifirla", -st(sv).canYenileme());
					p.setHealth(p.getMaxHealth() * 0.5F);
					int t = ((Mac.oyunSuresi() / aralikTick) + 1) * aralikTick;
					Mac.oyunSuresiAyarla(t - 1);
					return p.getHealth();
				});
				c.waitTicks(3);
				float[] bOlc = s.computeOnServer(sv -> new float[] {oyuncu(sv).getHealth(), oyuncu(sv).getMaxHealth()});
				float bArtis = bOlc[0] - bOnce;
				float bBek = (float) (bOlc[1] * bOran);
				kontrol("kirmizi guc sv." + bSv + " yenilemesi (%" + (bOran * 100) + ")",
						Math.round(bArtis * 10), Math.abs(bArtis - bBek) < Math.max(0.25F, bBek * 0.35F));
			}
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				st(sv).seviye = 13;
				com.kuzencraft.sampiyonlar.stat.StatMotoru.uygula(p, st(sv));
				st(sv).kaliciAyarla("canYenilemeDuz", "test_sifirla", 0);
				st(sv).kaliciAyarla("canYenilemeDuz", "test_sifirla", -st(sv).canYenileme());
			});

			// Bulgu (g): yenileme can yenilenmesi yolundan geçer: Ağır Yara'yla azalır (heal mixin'i), uçan iyileşme sayısı yazmaz
			double agirYara = LolVeri.ekonomi().get("agirYara").getAsDouble();
			int[] sayiOnce = new int[1];
			float canYaraOnce = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				st(sv).geciciEkle("iyilesmeAzaltma", "agirYara", agirYara, 400, p.level().getGameTime());
				p.setHealth(p.getMaxHealth() * 0.5F);
				int t = ((Mac.oyunSuresi() / aralikTick) + 1) * aralikTick;
				Mac.oyunSuresiAyarla(t - 1);
				sayiOnce[0] = com.kuzencraft.sampiyonlar.stat.SavasSayilari.gonderilen;
				return p.getHealth();
			});
			c.waitTicks(3);
			float artisYara = s.computeOnServer(sv -> oyuncu(sv).getHealth()) - canYaraOnce;
			int sayiSonra = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.stat.SavasSayilari.gonderilen);
			float beklenenYara = (float) (beklenen * (1 - agirYara));
			kontrol("(g) Agir Yara altinda kirmizi guc yenilemesi %" + Math.round(agirYara * 100) + " azalir (" + artisYara + " ~ " + beklenenYara + ")",
					Math.round(artisYara * 10), artisYara > 0 && Math.abs(artisYara - beklenenYara) < Math.max(0.3F, beklenenYara * 0.1F));
			kontrol("(g) kirmizi guc yenilemesi ucan iyilesme sayisi yollamaz", sayiSonra - sayiOnce[0], sayiSonra == sayiOnce[0]);
			s.runOnServer(sv -> st(sv).geciciKaldir("agirYara"));

			// Paylaşım: yalnizOrmanci = true ise yavrusuz oyuncu ruhu alamaz; yalnizOrmanci = false ise alır
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Orman.sifirla(sv);
				FakePlayer ormanci = FakePlayer.get(sv.overworld(), new GameProfile(UUID.randomUUID(), "TestOrmanci"));
				kadroya(ormanci, Takimlar.MAVI);
				Orman.ruhBirak(p.position(), "kirmizi", ormanci, true);
			});
			c.waitTicks(3);
			boolean aldiYalniz = s.computeOnServer(sv -> Orman.gucuVar(oyuncu(sv), "kirmizi"));
			kontrol("yalnizOrmanci ruhu yavrusuz oyuncuya verilmez", aldiYalniz ? 1 : 0, !aldiYalniz);

			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				FakePlayer tamOrmanci = FakePlayer.get(sv.overworld(), new GameProfile(UUID.randomUUID(), "TamOrmanci"));
				kadroya(tamOrmanci, Takimlar.MAVI);
				Mac.istatistik(tamOrmanci).esyalar.set(0, "kor_yavrusu");
				OrmanYavrusu.odulAyarla(tamOrmanci, OrmanYavrusu.sonEvrimOdulu());
				boolean evrimli = OrmanYavrusu.evrim(tamOrmanci) >= 2;
				Orman.ruhBirak(p.position(), "kirmizi", tamOrmanci, !evrimli);
			});
			c.waitTicks(3);
			boolean aldiPaylasim = s.computeOnServer(sv -> Orman.gucuVar(oyuncu(sv), "kirmizi"));
			kontrol("tam evrimli ormancinin biraktigi ruhu yavrusuz dost alir", aldiPaylasim ? 1 : 0, aldiPaylasim);

			// (f) Ölüm anındaki kural (Orman.olumdeRuhBirak): oyuncu yavrusuz dost
			// 1. Draconic değil: öldürenin yavrusu tam evrimli olsa da ruh kalmaz
			int[] f1 = s.computeOnServer(sv -> {
				Orman.sifirla(sv);
				FakePlayer evrimli = FakePlayer.get(sv.overworld(), new GameProfile(UUID.randomUUID(), "RuhEvrimli"));
				kadroya(evrimli, Takimlar.MAVI);
				Mac.istatistik(evrimli).esyalar.set(0, "kor_yavrusu");
				OrmanYavrusu.odulAyarla(evrimli, OrmanYavrusu.sonEvrimOdulu());
				boolean birakti = Orman.olumdeRuhBirak(oyuncu(sv).position(), "kirmizi", evrimli, false);
				return new int[] {OrmanYavrusu.evrim(evrimli), birakti ? 1 : 0, Orman.ruhlar().size()};
			});
			kontrol("(f) Draconic olmayan kamp, tam evrimli yavru (evrim " + f1[0] + "): ruh kalmaz", f1[2], f1[0] == 2 && f1[1] == 0 && f1[2] == 0);

			// 2. Draconic, öldüren yavru sahibi: yavrusuz dost (oyuncu) alır
			s.runOnServer(sv -> {
				Orman.sifirla(sv);
				FakePlayer ormanci = FakePlayer.get(sv.overworld(), new GameProfile(UUID.randomUUID(), "RuhOrmanci"));
				kadroya(ormanci, Takimlar.MAVI);
				Mac.istatistik(ormanci).esyalar.set(0, "kor_yavrusu");
				Orman.olumdeRuhBirak(oyuncu(sv).position(), "kirmizi", ormanci, true);
			});
			c.waitTicks(3);
			boolean f2 = s.computeOnServer(sv -> Orman.gucuVar(oyuncu(sv), "kirmizi") && Orman.ruhlar().isEmpty());
			kontrol("(f) Draconic, olduren yavru sahibi: yavrusuz dost ruhu alir", f2 ? 1 : 0, f2);

			// 3. Draconic, öldüren yavrusuz koridorcu: yavrusuz dost (oyuncu) alamaz, ruh yerinde kalır
			s.runOnServer(sv -> {
				Orman.sifirla(sv);
				FakePlayer koridorcu = FakePlayer.get(sv.overworld(), new GameProfile(UUID.randomUUID(), "RuhKoridorcu"));
				kadroya(koridorcu, Takimlar.MAVI);
				Orman.olumdeRuhBirak(oyuncu(sv).position(), "kirmizi", koridorcu, true);
			});
			c.waitTicks(3);
			int[] f3 = s.computeOnServer(sv -> new int[] {Orman.gucuVar(oyuncu(sv), "kirmizi") ? 1 : 0, Orman.ruhlar().size()});
			kontrol("(f) Draconic, olduren yavrusuz: yavrusuz dost alamaz, ruh yerinde", f3[0], f3[0] == 0 && f3[1] == 1);

			// 4. Aynı ruh: oyuncu yavru alınca (ormancı) alır
			s.runOnServer(sv -> Mac.istatistik(oyuncu(sv)).esyalar.set(0, "kor_yavrusu"));
			c.waitTicks(3);
			boolean f4 = s.computeOnServer(sv -> Orman.gucuVar(oyuncu(sv), "kirmizi") && Orman.ruhlar().isEmpty());
			kontrol("(f) Draconic, olduren yavrusuz: yavru sahibi dost alir", f4 ? 1 : 0, f4);

			// 5. Öldürenin kendisi (yavru sahibi oyuncu) kendi bıraktığı ruhu alamaz
			s.runOnServer(sv -> {
				Orman.sifirla(sv);
				Orman.olumdeRuhBirak(oyuncu(sv).position(), "mavi", oyuncu(sv), true);
			});
			c.waitTicks(3);
			int[] f5 = s.computeOnServer(sv -> new int[] {Orman.gucuVar(oyuncu(sv), "mavi") ? 1 : 0, Orman.ruhlar().size()});
			kontrol("(f) olduren kendi ruhunu alamaz", f5[0], f5[0] == 0 && f5[1] == 1);
			s.runOnServer(sv -> Mac.istatistik(oyuncu(sv)).esyalar.set(0, ""));

			s.runOnServer(Mac::iptal);
		}
		bitir("Kırmızı güç ve paylaşım (B5)");
	}
}
