package com.kuzencraft.sampiyonlar.test;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.DestekGorevi;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Roller;
import com.kuzencraft.sampiyonlar.mac.Totemler;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;

/**
 * B1: Destek görev eşyası zinciri (Dünya Atlası → Rünik Pusula → Dünyaların Ödülü → 5 son yükseltme),
 * yük dolumu, yakında dost varken dürtme ve minyon infaz paylaşımı, eşya totemi ve üste dönünce şarj dolumu,
 * 5 son eşya pasifi (Kan Şarkısı / Zayıflığı Açığa Çıkar).
 */
@Katman(Katman.HIZLI)
public class DestekGoreviTest extends TestTabani {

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
				// Rakip dış kule: oyuncunun duracağı yerden (30.5, 0.5) menzil dışında (dürtme yapıya da işler)
				n.yapilar = new java.util.ArrayList<>(java.util.List.of(new VadiNoktalari.YapiNoktasi("kirmizi", "orta", "dis", 30.5, 45.5)));
				VadiNoktalari.kaydet(sv, n);
				Roller.sec(oyuncu(sv), "destek");
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif")); // menzilli destek denemesi
			c.waitTicks(70);

			JsonObject dg = LolVeri.ekonomi().getAsJsonObject("destekGorevi");
			int yukAralikTick = (int) Math.round(dg.get("yukAralik").getAsDouble() * 20);
			int atlasAltin = dg.get("atlasAltin").getAsInt();
			int pusulaAltin = dg.get("pusulaAltin").getAsInt();
			int pusulaEsik = dg.get("pusulaEsik").getAsInt();
			int odulEsik = dg.get("odulEsik").getAsInt();
			int pusulaTotem = dg.get("pusulaTotem").getAsInt();
			int sonTotem = dg.get("sonTotem").getAsInt();

			String alHata = s.computeOnServer(sv -> Dukkan.satinAl(oyuncu(sv), "dunya_atlasi"));
			kontrol("dunya atlasi satin alindi: " + alHata, alHata == null ? 1 : 0, alHata == null);
			c.waitTicks(3);
			int basYuk = s.computeOnServer(sv -> DestekGorevi.yuk(oyuncu(sv)));
			kontrol("dunya atlasi ilk yuk = 1", basYuk, basYuk == 1);

			// Üsten çık, yalnızken kuklaya vur → yük harcanmamalı
			s.runCommand("tp @p 30.5 -60 0.5 0 0");
			int rakipId = kukla(0, 3);
			c.waitTicks(2);
			saldir(rakipId);
			c.waitTicks(2);
			int yalnizGorev = s.computeOnServer(sv -> DestekGorevi.gorevAltini(oyuncu(sv)));
			kontrol("yakinda dost yokken durme altini verilmez", yalnizGorev, yalnizGorev == 0);

			// Dost kukla ekle → dürtme altını verilir ve yük 0 olur
			dostKukla(2, 0);
			c.waitTicks(2);
			saldir(rakipId);
			c.waitTicks(2);
			int[] durmeSonuc = s.computeOnServer(sv -> new int[] {
					DestekGorevi.gorevAltini(oyuncu(sv)),
					DestekGorevi.yuk(oyuncu(sv))
			});
			kontrol("dost varken durme altini ve yuk tuketimi", durmeSonuc[0], durmeSonuc[0] == atlasAltin && durmeSonuc[1] == 0);

			// Zaman ilerletince yeni yük dolar
			s.runOnServer(sv -> Mac.oyunSuresiAyarla(Mac.oyunSuresi() + yukAralikTick + 2));
			c.waitTicks(3);
			int dolanYuk = s.computeOnServer(sv -> DestekGorevi.yuk(oyuncu(sv)));
			kontrol("yuk suresi sonunda 1 yuk dolar", dolanYuk, dolanYuk == 1);

			// Minyon infaz eşiği ve paylaşımı
			int minyonId = s.computeOnServer(sv -> {
				Minyon m = Minyonlar.dogur(sv, Takimlar.KIRMIZI, "orta", Minyon.Tur.YAKIN, Mac.oyunSuresi());
				ServerPlayer p = oyuncu(sv);
				m.teleportTo(p.getX() + 1.5, p.getY(), p.getZ() + 2.0);
				m.setHealth((float) (m.getMaxHealth() * dg.get("minyonInfazUzak").getAsDouble() * 0.9));
				return m.getId();
			});
			c.waitTicks(2);
			int minyonOnce = s.computeOnServer(sv -> DestekGorevi.gorevAltini(oyuncu(sv)));
			s.runOnServer(sv -> {
				st(sv).sonrakiSaldiri = 0;
				OtomatikSaldiri.dene(oyuncu(sv), kuklaVarlik(sv, minyonId));
			});
			c.waitTicks(3);
			int minyonSonra = s.computeOnServer(sv -> DestekGorevi.gorevAltini(oyuncu(sv)));
			boolean minyonOldu = s.computeOnServer(sv -> sv.overworld().getEntity(minyonId) == null || !kuklaVarlik(sv, minyonId).isAlive());
			kontrol("minyon infaz edildi ve destek altini eklendi", minyonSonra - minyonOnce,
					minyonOldu && minyonSonra - minyonOnce == atlasAltin);

			// --- Bulgu (a): yük yalnız normal saldırı ya da yetenekle, saldırı/yetenek başına bir kez harcanır ---
			Runnable yukDoldur = () -> {
				s.runOnServer(sv -> {
					Mac.oyunSuresiAyarla(Mac.oyunSuresi() + yukAralikTick + 2);
					Kukla k = (Kukla) kuklaVarlik(sv, rakipId);
					if (k != null) k.setHealth(k.getMaxHealth());
				});
				c.waitTicks(3);
			};
			yukDoldur.run();
			yukDoldur.run();
			int[] a0 = s.computeOnServer(sv -> new int[] {DestekGorevi.yuk(oyuncu(sv)), DestekGorevi.gorevAltini(oyuncu(sv))});
			kontrol("(a) olcum oncesi 2 yuk var", a0[0], a0[0] == 2);
			// Ek (proc) hasar: eşya pasifi / yanma / kırmızı güç gibi → yük harcamaz
			float procKayip = s.computeOnServer(sv -> Hasar.procHasar(oyuncu(sv), kuklaVarlik(sv, rakipId), 60.0, Hasar.Tur.BUYU));
			int[] a1 = s.computeOnServer(sv -> new int[] {DestekGorevi.yuk(oyuncu(sv)), DestekGorevi.gorevAltini(oyuncu(sv))});
			kontrol("(a) ek (proc) hasar yuk harcamaz, altin vermez", a1[0], procKayip > 0 && a1[0] == a0[0] && a1[1] == a0[1]);
			// Yetenek kullanımı olmadan gelen yetenek hasarı (eski bir kullanımın süreli hasarı) → yük harcamaz
			s.runOnServer(sv -> Hasar.yetenek(oyuncu(sv), kuklaVarlik(sv, rakipId), 60.0, Hasar.Tur.BUYU));
			int[] a2 = s.computeOnServer(sv -> new int[] {DestekGorevi.yuk(oyuncu(sv)), DestekGorevi.gorevAltini(oyuncu(sv))});
			kontrol("(a) kullanimsiz yetenek hasari (sureli hasar tiki) yuk harcamaz", a2[0], a2[0] == a0[0] && a2[1] == a0[1]);
			// Bir yetenek kullanımı: ilk isabet bir yük harcar, aynı kullanımın sonraki isabetleri (süreli hasar) harcamaz
			double birikimOnce = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).odulBekleyen + Mac.istatistik(oyuncu(sv)).odulBirikim); // bekleyen savaş dışında hemen birikime işlenir
			s.runOnServer(sv -> {
				com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.yetenekKullanildi(oyuncu(sv), 0);
				Hasar.yetenek(oyuncu(sv), kuklaVarlik(sv, rakipId), 60.0, Hasar.Tur.BUYU);
			});
			c.waitTicks(2);
			int[] a3 = s.computeOnServer(sv -> new int[] {DestekGorevi.yuk(oyuncu(sv)), DestekGorevi.gorevAltini(oyuncu(sv))});
			kontrol("(a) yetenegin ilk isabeti 1 yuk harcar, durme altini verir", a3[1] - a0[1], a3[0] == a0[0] - 1 && a3[1] - a0[1] == atlasAltin);
			// Bulgu (e): destek eşyasının altını ödül birikimine GV olarak girer (altın / gvOrani)
			double birikimSonra = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).odulBekleyen + Mac.istatistik(oyuncu(sv)).odulBirikim);
			double gvOrani = LolVeri.ekonomi().getAsJsonObject("odul").get("gvOrani").getAsDouble();
			kontrol("(e) durme altini odul birikimine GV olarak yazildi", birikimSonra - birikimOnce,
					Math.abs(birikimSonra - birikimOnce - atlasAltin / gvOrani) < 1e-6);
			for (int i = 0; i < 3; i++) {
				s.runOnServer(sv -> Hasar.yetenek(oyuncu(sv), kuklaVarlik(sv, rakipId), 60.0, Hasar.Tur.BUYU));
				c.waitTicks(2);
			}
			int[] a4 = s.computeOnServer(sv -> new int[] {DestekGorevi.yuk(oyuncu(sv)), DestekGorevi.gorevAltini(oyuncu(sv))});
			kontrol("(a) ayni kullanimin sonraki 3 isabeti yuk harcamaz", a4[0], a4[0] == a3[0] && a4[1] == a3[1]);

			// --- Birleşim düzeltmesi 2: rakip toteme vurmak dürtme sayılmaz; rakip kuleye vurmak sayılır ---
			int totemId = s.computeOnServer(sv -> Totemler.olustur(sv.overworld(), oyuncu(sv).position().add(2, 0, 3), Takimlar.KIRMIZI,
					false, java.util.UUID.randomUUID(), 2000).getId());
			c.waitTicks(2);
			float totemKayip = s.computeOnServer(sv -> Hasar.ver(oyuncu(sv), (net.minecraft.world.entity.LivingEntity) sv.overworld().getEntity(totemId),
					60.0, Hasar.Tur.FIZIKSEL, true));
			int[] t1 = s.computeOnServer(sv -> new int[] {DestekGorevi.yuk(oyuncu(sv)), DestekGorevi.gorevAltini(oyuncu(sv))});
			kontrol("(birlesim 2) rakip toteme vurus (kayip " + totemKayip + ") yuk harcamaz, altin vermez", t1[0], t1[0] == a4[0] && t1[1] == a4[1]);
			s.runOnServer(sv -> {
				net.minecraft.world.entity.Entity t = sv.overworld().getEntity(totemId);
				if (t != null) t.discard();
			});
			float kuleKayip = s.computeOnServer(sv -> {
				for (com.kuzencraft.sampiyonlar.mac.VadiYapisi y : com.kuzencraft.sampiyonlar.mac.Yapilar.hepsi()) {
					if (Takimlar.KIRMIZI.equals(y.takim())) return Hasar.ver(oyuncu(sv), y, 60.0, Hasar.Tur.FIZIKSEL, true);
				}
				return -1F;
			});
			c.waitTicks(2);
			int[] t2 = s.computeOnServer(sv -> new int[] {DestekGorevi.yuk(oyuncu(sv)), DestekGorevi.gorevAltini(oyuncu(sv))});
			kontrol("(birlesim 2) rakip kuleye vurus (kayip " + kuleKayip + ") 1 yuk harcar, durme altini verir", t2[1] - t1[1],
					kuleKayip > 0 && t2[0] == t1[0] - 1 && t2[1] - t1[1] == atlasAltin);

			// 400g eşiğine ulaş → Rünik Pusula'ya otomatik dönüşüm
			for (int i = 0; i < 30; i++) {
				int g = s.computeOnServer(sv -> DestekGorevi.gorevAltini(oyuncu(sv)));
				if (g >= pusulaEsik) break;
				s.runOnServer(sv -> {
					Mac.oyunSuresiAyarla(Mac.oyunSuresi() + yukAralikTick + 2);
					Kukla k = (Kukla) kuklaVarlik(sv, rakipId);
					if (k != null) k.setHealth(k.getMaxHealth());
					st(sv).sonrakiSaldiri = 0;
				});
				c.waitTicks(2);
				saldir(rakipId);
				c.waitTicks(2);
			}
			boolean pusulaOldu = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).esyalar.contains("runik_pusula"));
			int pusulaSarj = s.computeOnServer(sv -> DestekGorevi.totemSarji(oyuncu(sv)));
			kontrol("400g esiginde Runik Pusula + 3 totem sarji", pusulaSarj, pusulaOldu && pusulaSarj == pusulaTotem);

			// Yama 26.16: Rünik Pusula dürtmesi pusulaAltin (21g) verir; yama 26.7 aşırı minyon cezası yok
			yukDoldur.run();
			int pusulaOnce = s.computeOnServer(sv -> DestekGorevi.gorevAltini(oyuncu(sv)));
			saldir(rakipId);
			c.waitTicks(2);
			int pusulaSonra = s.computeOnServer(sv -> DestekGorevi.gorevAltini(oyuncu(sv)));
			kontrol("runik pusula yuk harcamada +" + pusulaAltin + " altin verir", pusulaSonra - pusulaOnce,
					pusulaSonra - pusulaOnce == pusulaAltin);

			// Yama 26.7: destek eşyasıyla yük yokken çok minyon öldürmede aşırı minyon kesme cezası yok
			int[] minyonCezaYok = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				int taban = LolVeri.minyonlar().getAsJsonObject("turler").getAsJsonObject("yakin").get("altin").getAsInt();
				int kazanc = 0;
				for (int i = 0; i < 6; i++) {
					Minyon m = Minyonlar.dogur(sv, Takimlar.KIRMIZI, "orta", Minyon.Tur.YAKIN, Mac.oyunSuresi());
					m.teleportTo(p.getX() + 1.5, p.getY(), p.getZ() + 2.0);
					int onceA = Mac.istatistik(p).altin;
					m.setHealth(1F);
					Hasar.ver(p, m, 999.0, Hasar.Tur.FIZIKSEL, true);
					kazanc = Mac.istatistik(p).altin - onceA;
				}
				return new int[] {kazanc, taban};
			});
			kontrol("destek asiri minyon cezasi kalkti (6. minyon = " + minyonCezaYok[0] + "g == " + minyonCezaYok[1] + "g)",
					minyonCezaYok[0], minyonCezaYok[0] >= minyonCezaYok[1]);

			// Eşya yuvasını kullanarak görünmez totem dik → şarj düşer; fıskiyede dolar
			int totemOnce = s.computeOnServer(sv -> Totemler.canli().size());
			String kullHata = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				int yuva = Mac.istatistik(p).esyalar.indexOf("runik_pusula");
				return Dukkan.kullan(p, yuva);
			});
			c.waitTicks(2);
			int totemSonra = s.computeOnServer(sv -> Totemler.canli().size());
			int kalanSarj = s.computeOnServer(sv -> DestekGorevi.totemSarji(oyuncu(sv)));
			kontrol("esya yuvasindan totem dikildi ve sarj dustu: " + kullHata, kalanSarj,
					kullHata == null && totemSonra == totemOnce + 1 && kalanSarj == pusulaTotem - 1);

			// Üstteki fıskiyeye dön → şarj pusulaTotem'e dolar
			s.runCommand("tp @p 0.5 -60 0.5 0 0");
			c.waitTicks(12);
			int dolanSarj = s.computeOnServer(sv -> DestekGorevi.totemSarji(oyuncu(sv)));
			kontrol("fiskiyeye donunce totem sarji doldu", dolanSarj, dolanSarj == pusulaTotem);

			// 800g eşiğine ulaş → Dünyaların Ödülü + 4 şarj
			s.runCommand("tp @p 30.5 -60 0.5 0 0");
			c.waitTicks(2);

			// --- Birleşim düzeltmesi 1: şarj 0 iken üs dışında stat yenilemesi şarjı doldurmaz (yükseltme ve fıskiye doldurur) ---
			for (int i = 0; i < 400; i++) {
				int kalan = s.computeOnServer(sv -> {
					ServerPlayer p = oyuncu(sv);
					if (DestekGorevi.totemSarji(p) > 0) Dukkan.kullan(p, Mac.istatistik(p).esyalar.indexOf("runik_pusula")); // totem beklemesindeyken dikilmez
					return DestekGorevi.totemSarji(p);
				});
				if (kalan == 0) break;
				c.waitTick();
			}
			int bosSarj = s.computeOnServer(sv -> DestekGorevi.totemSarji(oyuncu(sv)));
			kontrol("(birlesim 1) us disinda butun totem sarjlari harcandi", bosSarj, bosSarj == 0);
			int[] yenilemeSonrasi = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Dukkan.statlariUygula(p); // Bisküvi, eşya yığını, rün gibi her stat yenilemesi buradan geçer
				Dukkan.statlariUygula(p);
				return new int[] {DestekGorevi.totemSarji(p), Mac.istatistik(p).adetler[Mac.istatistik(p).esyalar.indexOf("runik_pusula")]};
			});
			c.waitTicks(12); // fıskiye dışında tick de doldurmamalı
			int tickSonrasi = s.computeOnServer(sv -> DestekGorevi.totemSarji(oyuncu(sv)));
			kontrol("(birlesim 1) sarj 0 iken us disinda stat yenilemesi sarji doldurmaz", yenilemeSonrasi[0],
					yenilemeSonrasi[0] == 0 && yenilemeSonrasi[1] == 0 && tickSonrasi == 0);
			for (int i = 0; i < 35; i++) {
				int g = s.computeOnServer(sv -> DestekGorevi.gorevAltini(oyuncu(sv)));
				if (g >= odulEsik) break;
				s.runOnServer(sv -> {
					Mac.oyunSuresiAyarla(Mac.oyunSuresi() + yukAralikTick + 2);
					Kukla k = (Kukla) kuklaVarlik(sv, rakipId);
					if (k != null) k.setHealth(k.getMaxHealth());
				});
				c.waitTicks(2);
				saldir(rakipId);
				c.waitTicks(2);
			}
			boolean odulOldu = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).esyalar.contains("dunyanin_odulu"));
			int sonSarj = s.computeOnServer(sv -> DestekGorevi.totemSarji(oyuncu(sv)));
			kontrol("800g esiginde Dunyalarin Odulu + 4 sarj (yukseltme 0 sarjdan doldurur)", sonSarj, odulOldu && sonSarj == sonTotem);

			// Dükkândan Kan Şarkısı'na bedava yükseltme + Büyü Kılıcı / Zayıflığı Açığa Çıkar pasifi
			s.runCommand("tp @p 0.5 -60 0.5 0 0");
			c.waitTicks(2);
			int altinOnce = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin);
			String sonHata = s.computeOnServer(sv -> Dukkan.satinAl(oyuncu(sv), "kan_sarkisi"));
			c.waitTicks(2);
			int altinSonra = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin);
			boolean kanVar = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).esyalar.contains("kan_sarkisi"));
			kontrol("dunyanin odulu -> kan sarkisi bedava yukseltme: " + sonHata, altinSonra - altinOnce,
					sonHata == null && kanVar && altinSonra == altinOnce);

			s.runCommand("tp @p 30.5 -60 0.5 0 0");
			c.waitTicks(2);
			s.runOnServer(sv -> {
				Kukla k = (Kukla) kuklaVarlik(sv, rakipId);
				k.setHealth(k.getMaxHealth());
			});
			yetenek(0);
			c.waitTicks(2);
			saldir(rakipId);
			c.waitTicks(2);
			float kanHasar = kayip(rakipId);
			// Açığa çıkarma devredeyken gerçek hasar artışı ölçülür
			float ekUzak = (float) LolVeri.esya("kan_sarkisi").getAsJsonArray("pasifler").get(0).getAsJsonObject().get("zayiflikUzak").getAsDouble();
			float gercekSon = s.computeOnServer(sv -> Hasar.ver(oyuncu(sv), kuklaVarlik(sv, rakipId), 200.0, Hasar.Tur.GERCEK, false));
			float beklenenTaban = (float) (200.0 / Hasar.VANILLA_OLCEK);
			kontrol("kan sarkisi buyu kilici hasari ve zayiflik aciga cikarma artisi", Math.round(gercekSon * 10),
					kanHasar > 0.5F && gercekSon > beklenenTaban * (1 + ekUzak * 0.8F));

			temizle();
			s.runOnServer(Mac::iptal);
		}
		bitir("Destek görevi (B1)");
	}
}
