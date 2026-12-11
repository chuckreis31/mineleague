package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.IzleyiciHud;
import com.kuzencraft.sampiyonlar.client.MinimapHud;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.IzleyiciYayini;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.IzleyiciIstekPayload;
import com.kuzencraft.sampiyonlar.network.IzleyiciPayload;
import com.kuzencraft.sampiyonlar.network.MinimapPayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/**
 * İzleyici yayın HUD'u (Ar-Ge 23 A15, {@code mac/IzleyiciYayini}, {@code client/IzleyiciHud}). Botlarla 5v5 maç; gerçek oyuncu
 * takımsız, op ve izleyici modunda (tam görüşlü izleyici). Ölçülenler: maç yokken paket yok (sessiz mod); oyunda 10 oyuncu
 * (5 + 5), değerler sunucuyla aynı (seviye, can, ulti beklemesi, büyüler, ölü botun doğma sayacı, takım değeri =
 * {@code Dukkan.deger} toplamı); I tuşu görüşü çevirir ve {@code Sis} izleyiciyi o tarafın sisine tabi tutar (gizlenen birim =
 * o takımdan gizli olan; minimap da o takımın paketi); oklar kamerayı sıradaki oyuncuya kilitler, aşağı ok bırakır.
 * Hile önlemi (paket düzeyinde): op yetkisi kalkınca (ortak sis) BOS gelir, sonra hiç paket gitmez, görüş/kamera isteği
 * reddedilir, sis ortak sise döner; kadroya yazılan oyuncu (maçtaki oyuncu) da paket almaz. Maç bitince BOS, maç sonu
 * sıfırlaması görüşü ve kamerayı bırakır. Ekran görüntüleri {@code izleyici-yayini-*}.
 */
public class IzleyiciYayiniTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		ekranOnEki = "izleyici-yayini-";
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -90);
				n.kirmizi = new VadiNoktalari.Us(100.5, -60, 0.5, 90);
				n.yapilar = new ArrayList<>();
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("vadi bot doldur kolay");
			c.waitTicks(40);
			int once = s.computeOnServer(sv -> IzleyiciYayini.gonderilen);
			kontrol("mac yokken: paket yok, sirit yok (sessiz mod)", once + "/" + c.computeOnClient(mc -> IzleyiciHud.durum.oyuncular().size()),
					once == 0 && c.computeOnClient(mc -> IzleyiciHud.durum.oyuncular().isEmpty()));

			String hata = s.computeOnServer(Mac::baslat);
			kontrol("baslat: botlu 5v5", hata, hata == null && Mac.asama() == Mac.Asama.SECIM);
			for (int t = 0; t < 400 && Mac.asama() != Mac.Asama.OYUN; t += 5) {
				s.runOnServer(sv -> Mac.secimSayaci(2));
				c.waitTicks(5);
			}
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				sv.getPlayerList().op(p.nameAndId()); // hakem / yayıncı: op + izleyici modu = tam görüş (guvenlik.json sis.takimsiz)
				p.setGameMode(GameType.SPECTATOR);
				p.teleportTo(50.5, -50, 0.5);
			});
			kontrol("oyuncu takimsiz ve tam goruslu izleyici", (Object) s.computeOnServer(sv -> Mac.katilimciMi(oyuncu(sv)) + "/" + Sis.serbestGorur(oyuncu(sv))),
					s.computeOnServer(sv -> !Mac.katilimciMi(oyuncu(sv)) && Sis.serbestGorur(oyuncu(sv)) && IzleyiciYayini.yetkili(oyuncu(sv))));

			// Bir botun ultisi beklemede, biri ölü: istemcideki değerler sunucuyla aynı olmalı
			int[] id = s.computeOnServer(sv -> {
				List<Bot> mavi = new ArrayList<>(), kirmizi = new ArrayList<>();
				for (Bot b : Botlar.hepsi()) (Takimlar.MAVI.equals(Takimlar.takimi(b)) ? mavi : kirmizi).add(b);
				var d = AbilityManager.durum(mavi.get(0));
				d.statlar.derece[3] = 1;
				d.sayaclar[3] = d.maksSayaclar[3] = 40 * 20;
				AbilityManager.sampiyonSec(kirmizi.get(0), ChampionRegistry.get("kor_kiz"));
				kirmizi.get(0).kill(kirmizi.get(0).level());
				return new int[] {mavi.get(0).getId(), kirmizi.get(0).getId()};
			});
			boolean geldi = false;
			for (int t = 0; t < 60 && !geldi; t++) {
				c.waitTick();
				geldi = c.computeOnClient(mc -> IzleyiciHud.durum.oyuncular().size() == 10
						&& IzleyiciHud.durum.oyuncular().stream().anyMatch(o -> o.id() == id[1] && o.olu()));
			}
			IzleyiciPayload d = c.computeOnClient(mc -> IzleyiciHud.durum);
			long mavi = d.oyuncular().stream().filter(o -> o.takim() == 0).count();
			kontrol("istemciye 10 oyuncu geldi (5 mavi + 5 kirmizi)", d.oyuncular().size() + " (" + mavi + " mavi)", geldi && mavi == 5);
			kontrol("sirit gorunur (maçin izleyicisi)", (Object) c.computeOnClient(mc -> IzleyiciHud.gorunur()), c.computeOnClient(mc -> IzleyiciHud.gorunur()));
			IzleyiciPayload.Oyuncu ulti = d.oyuncular().stream().filter(o -> o.id() == id[0]).findFirst().orElse(null);
			kontrol("ulti beklemesi sunucudakiyle ayni (kalan/toplam sn)", ulti == null ? "yok" : ulti.ulti() + "/" + ulti.ultiToplam(),
					ulti != null && ulti.ulti() > 0 && ulti.ulti() <= 40 && ulti.ultiToplam() == 40);
			IzleyiciPayload.Oyuncu olu = d.oyuncular().stream().filter(o -> o.id() == id[1]).findFirst().orElse(null);
			int dogma = s.computeOnServer(sv -> Botlar.hepsi().stream().filter(b -> b.getId() == id[1]).mapToInt(Mac::dogmaSaniye).findFirst().orElse(-1));
			kontrol("olu bot: dogma sayaci sunucuyla ayni (+-1 sn)", olu == null ? "yok" : olu.dogma() + " / sunucu " + dogma,
					olu != null && olu.olu() && Math.abs(olu.dogma() - dogma) <= 1 && "kor_kiz".equals(olu.sampiyon()));
			// Her satır: şampiyon, seviye, büyüler, can sunucuyla aynı
			String fark = s.computeOnServer(sv -> {
				for (IzleyiciPayload.Oyuncu o : d.oyuncular()) {
					ServerPlayer p = (ServerPlayer) oyuncu(sv).level().getEntity(o.id());
					if (p == null) return "varlik yok " + o.id();
					var ps = AbilityManager.durum(p);
					String[] b = SihirdarBuyuleri.takili(p);
					if (!o.sampiyon().equals(ps.sampiyon.id()) || o.seviye() != ps.statlar.seviye || !o.buyu1().equals(b[0])
							|| !o.buyu2().equals(b[1]) || !o.ad().equals(p.getScoreboardName())) return o.ad();
					if (!o.olu() && Math.abs(o.can() - Math.round(100 * p.getHealth() / p.getMaxHealth())) > 2) return o.ad() + " can";
				}
				return "";
			});
			kontrol("satirlar sunucuyla ayni (sampiyon, seviye, buyuler, ad, can)", fark, fark.isEmpty());
			int[] altin = s.computeOnServer(sv -> {
				int[] t = new int[2];
				for (ServerPlayer p : Mac.katilimcilar(sv)) t[Takimlar.MAVI.equals(Mac.katilimciTakimi(p)) ? 0 : 1] += Dukkan.deger(Mac.istatistik(p));
				return t;
			});
			kontrol("takim degerleri = Dukkan.deger toplami", d.maviAltin() + "/" + d.kirmiziAltin() + " sunucu " + altin[0] + "/" + altin[1],
					Math.abs(d.maviAltin() - altin[0]) <= 20 && Math.abs(d.kirmiziAltin() - altin[1]) <= 20 && d.maviAltin() > 0);
			c.takeScreenshot(ekranOnEki + "serit");

			// Taban: tam görüşte minimapte iki takımın bütün yaşayan şampiyonları (aşağıdaki takım görüşleri bundan az gösterir)
			// Tam görüş paketi gelene dek (op olmadan önce gelen ortak sis paketinde hiçbir ultinin bilgisi yok: o sayılmaz)
			for (int t = 0; t < 80 && c.computeOnClient(mc -> MinimapHud.durum().birimler().stream()
					.filter(u -> u.tur() == MinimapPayload.SAMPIYON && u.ulti() != -1).count() < 10); t++) c.waitTick();
			long tamCanli = c.computeOnClient(mc -> MinimapHud.durum().birimler().stream().filter(u -> u.tur() == MinimapPayload.SAMPIYON && !u.olu()).count());
			long tamUlti = c.computeOnClient(mc -> MinimapHud.durum().birimler().stream().filter(u -> u.tur() == MinimapPayload.SAMPIYON && u.ulti() != -1).count());
			satir("minimap (tam gorus): " + c.computeOnClient(mc -> MinimapHud.durum().birimler().stream()
					.map(u -> u.tur() + ":" + u.takim() + (u.olu() ? "o" : "") + ":" + u.ulti()).toList()));
			kontrol("tam gorus: minimapte 9 yasayan sampiyon, ultiler acik", tamCanli + " ulti " + tamUlti, tamCanli == 9 && tamUlti == 10);

			// Görüş: I → iki takım → mavi → kırmızı → tam
			String[] beklenen = {Sis.BIRLESIK, Takimlar.MAVI, Takimlar.KIRMIZI, null};
			for (int i = 0; i < 4; i++) {
				c.getInput().pressKey(IzleyiciHud.GORUS_TUSU);
				String hedef = beklenen[i];
				int t = bekle(40, sv -> java.util.Objects.equals(Sis.izleyenTakimi(oyuncu(sv)), hedef));
				kontrol("I tusu: gorus " + hedef, s.computeOnServer(sv -> String.valueOf(Sis.izleyenTakimi(oyuncu(sv)))), t >= 0);
				if (Takimlar.MAVI.equals(hedef)) gorusDenetle(Takimlar.MAVI);
				if (Takimlar.KIRMIZI.equals(hedef)) {
					gorusDenetle(Takimlar.KIRMIZI);
					c.takeScreenshot(ekranOnEki + "kirmizi-gorus");
				}
				if (Sis.BIRLESIK.equals(hedef)) {
					String b = s.computeOnServer(sv -> {
						for (Bot bot : Botlar.hepsi()) {
							boolean beklenenGizli = Sis.gizliMi(Takimlar.MAVI, bot) && Sis.gizliMi(Takimlar.KIRMIZI, bot);
							if (Sis.istemcidenGizle(oyuncu(sv), bot) != beklenenGizli) return bot.getScoreboardName();
						}
						return "";
					});
					kontrol("iki takim gorusu: yalniz iki takimdan da gizli olan gizlenir", b, b.isEmpty());
				}
			}
			int gorusIstemci = 0;
			for (int t = 0; t < 80 && (gorusIstemci = c.computeOnClient(mc -> (int) IzleyiciHud.durum.gorus())) != IzleyiciPayload.TAM; t++) c.waitTick();
			kontrol("tam goruse donunce istemci de tam gorur", gorusIstemci, gorusIstemci == IzleyiciPayload.TAM);

			// Kamera: sağ ok sıradaki oyuncu (listenin ilki), bir daha → ikincisi; aşağı ok bırakır
			// int dizisi: Integer ile Integer'ı ==/!= ile karşılaştırmak 127'yi aşan kimlikte (uzun test dizisi) nesneyi ölçüyordu
			int[] sira = d.oyuncular().stream().mapToInt(IzleyiciPayload.Oyuncu::id).toArray();
			satir("sira: " + java.util.Arrays.toString(sira));
			c.getInput().pressKey(IzleyiciHud.SONRAKI_TUSU);
			int t1 = bekle(40, sv -> oyuncu(sv).getCamera().getId() == sira[0]);
			kontrol("sag ok: kamera ilk oyuncuya kilitlendi", s.computeOnServer(sv -> oyuncu(sv).getCamera().getScoreboardName()), t1 >= 0);
			for (int t = 0; t < 80 && c.computeOnClient(mc -> IzleyiciHud.durum.kamera()) != sira[0]; t++) c.waitTick();
			c.getInput().pressKey(IzleyiciHud.SONRAKI_TUSU);
			int t2 = bekle(40, sv -> oyuncu(sv).getCamera().getId() == sira[1]);
			kontrol("sag ok tekrar: ikinci oyuncu", s.computeOnServer(sv -> oyuncu(sv).getCamera().getScoreboardName()), t2 >= 0);
			for (int t = 0; t < 80 && c.computeOnClient(mc -> IzleyiciHud.durum.kamera()) != sira[1]; t++) c.waitTick();
			kontrol("istemci kilitli oyuncuyu biliyor", c.computeOnClient(mc -> IzleyiciHud.durum.kamera()), c.computeOnClient(mc -> IzleyiciHud.durum.kamera()) == sira[1]);
			c.takeScreenshot(ekranOnEki + "kamera");
			c.getInput().pressKey(IzleyiciHud.ONCEKI_TUSU);
			int t3 = bekle(40, sv -> oyuncu(sv).getCamera().getId() == sira[0]);
			kontrol("sol ok: onceki oyuncu", t3, t3 >= 0);
			for (int t = 0; t < 80 && c.computeOnClient(mc -> IzleyiciHud.durum.kamera()) != sira[0]; t++) c.waitTick();
			c.getInput().pressKey(IzleyiciHud.BIRAK_TUSU);
			int t4 = bekle(40, sv -> oyuncu(sv).getCamera() == oyuncu(sv));
			kontrol("asagi ok: kamera birakildi", t4, t4 >= 0);

			// Çeviri: görünen metinler bu dilde var (iki dil DilTest + ceviri_denetim)
			String eksik = c.computeOnClient(mc -> {
				for (String k : new String[] {"sampiyonlar.izleyici.serit_ipucu", "sampiyonlar.izleyici.gorus_tam", "sampiyonlar.izleyici.gorus_ikisi",
						"sampiyonlar.izleyici.gorus_mavi", "sampiyonlar.izleyici.gorus_kirmizi", "sampiyonlar.izleyici.kamera_serbest",
						"key.sampiyonlar.izleyici_gorus", "key.sampiyonlar.izleyici_sonraki", "key.sampiyonlar.izleyici_onceki", "key.sampiyonlar.izleyici_birak"}) {
					if (!net.minecraft.locale.Language.getInstance().has(k)) return k;
				}
				return "";
			});
			kontrol("metinler dilde var", eksik, eksik.isEmpty());

			// Hile önlemi 1: kadroya yazılan (maçtaki) oyuncu yayını almaz
			s.runOnServer(sv -> Mac.testSatiri(oyuncu(sv).getUUID(), Takimlar.MAVI, oyuncu(sv).getScoreboardName(), ""));
			int bos = bosBekle();
			kontrol("kadrodaki oyuncu: BOS geldi, yetkisi yok", bos + " / " + s.computeOnServer(sv -> IzleyiciYayini.yetkili(oyuncu(sv))),
					bos >= 0 && !s.computeOnServer(sv -> IzleyiciYayini.yetkili(oyuncu(sv))));
			s.runOnServer(sv -> Mac.testSatiri(oyuncu(sv).getUUID(), null, null, null));
			for (int t = 0; t < 40 && c.computeOnClient(mc -> IzleyiciHud.durum.oyuncular().isEmpty()); t++) c.waitTick();
			kontrol("kadrodan cikinca yine gelir", c.computeOnClient(mc -> IzleyiciHud.durum.oyuncular().size()), !c.computeOnClient(mc -> IzleyiciHud.durum.oyuncular().isEmpty()));

			// Hile önlemi 2: op yetkisi kalkınca ortak sis: BOS, sonra hiç paket; istekler reddedilir
			c.getInput().pressKey(IzleyiciHud.GORUS_TUSU); // iki takım görüşü seçili kalsın: yetki kalkınca silinmeli
			bekle(40, sv -> Sis.BIRLESIK.equals(Sis.izleyenTakimi(oyuncu(sv))));
			s.runOnServer(sv -> sv.getPlayerList().deop(oyuncu(sv).nameAndId()));
			bos = bosBekle();
			kontrol("op degil (ortak sis): BOS geldi, sirit kapandi", bos, bos >= 0 && !c.computeOnClient(mc -> IzleyiciHud.gorunur()));
			int g0 = s.computeOnServer(sv -> IzleyiciYayini.gonderilen);
			c.waitTicks(40);
			int g1 = s.computeOnServer(sv -> IzleyiciYayini.gonderilen);
			kontrol("ortak sisteki izleyiciye 2 sn boyunca hic veri paketi gitmedi", g1 - g0, g1 == g0
					&& c.computeOnClient(mc -> IzleyiciHud.durum.oyuncular().isEmpty()));
			kontrol("ortak sise dondu, secili gorus silindi", (Object) s.computeOnServer(sv -> Sis.izleyenTakimi(oyuncu(sv)) + "/" + IzleyiciYayini.gorusAnahtari(oyuncu(sv))),
					s.computeOnServer(sv -> "*ortak".equals(Sis.izleyenTakimi(oyuncu(sv))) && IzleyiciYayini.gorusAnahtari(oyuncu(sv)) == null));
			int r0 = s.computeOnServer(sv -> IzleyiciYayini.reddedilen);
			c.runOnClient(mc -> {
				ClientPlayNetworking.send(new IzleyiciIstekPayload(IzleyiciIstekPayload.GORUS, IzleyiciPayload.MAVI));
				ClientPlayNetworking.send(new IzleyiciIstekPayload(IzleyiciIstekPayload.KAMERA, sira[5]));
			});
			int t5 = bekle(40, sv -> IzleyiciYayini.reddedilen >= r0 + 2);
			kontrol("yetkisiz istekler reddedildi (gorus mavi + kamera rakip)", s.computeOnServer(sv -> IzleyiciYayini.reddedilen - r0 + " / kamera "
					+ oyuncu(sv).getCamera().getScoreboardName() + " / sis " + Sis.izleyenTakimi(oyuncu(sv))),
					t5 >= 0 && s.computeOnServer(sv -> oyuncu(sv).getCamera() == oyuncu(sv) && "*ortak".equals(Sis.izleyenTakimi(oyuncu(sv)))));
			int istek0 = c.computeOnClient(mc -> IzleyiciHud.gonderilen);
			c.getInput().pressKey(IzleyiciHud.GORUS_TUSU);
			c.getInput().pressKey(IzleyiciHud.SONRAKI_TUSU);
			c.waitTicks(5);
			int istek1 = c.computeOnClient(mc -> IzleyiciHud.gonderilen);
			kontrol("sirit yokken tuslar paket yollamadi", istek1 - istek0, istek1 == istek0);

			// Yeniden op: kamera kilitliyken maç biter → BOS; iptalle maç sonu sıfırlaması kamerayı ve görüşü bırakır
			s.runOnServer(sv -> sv.getPlayerList().op(oyuncu(sv).nameAndId()));
			for (int t = 0; t < 60 && c.computeOnClient(mc -> IzleyiciHud.durum.oyuncular().isEmpty()); t++) c.waitTick();
			c.getInput().pressKey(IzleyiciHud.GORUS_TUSU);
			c.getInput().pressKey(IzleyiciHud.SONRAKI_TUSU);
			bekle(40, sv -> oyuncu(sv).getCamera() != oyuncu(sv) && IzleyiciYayini.gorusAnahtari(oyuncu(sv)) != null);
			kontrol("yeniden op: kamera kilitli, gorus secili", (Object) s.computeOnServer(sv -> oyuncu(sv).getCamera().getScoreboardName() + "/" + IzleyiciYayini.gorusAnahtari(oyuncu(sv))),
					s.computeOnServer(sv -> oyuncu(sv).getCamera() != oyuncu(sv) && IzleyiciYayini.gorusAnahtari(oyuncu(sv)) != null));
			s.runOnServer(sv -> Mac.bitir(sv, Takimlar.MAVI));
			bos = bosBekle();
			kontrol("mac bitince (BITTI) BOS: sirit kapandi", bos, bos >= 0);
			kontrol("mac bitince kamera ve gorus birakildi", (Object) s.computeOnServer(sv -> oyuncu(sv).getCamera().getScoreboardName() + "/" + IzleyiciYayini.gorusAnahtari(oyuncu(sv))),
					s.computeOnServer(sv -> oyuncu(sv).getCamera() == oyuncu(sv) && IzleyiciYayini.gorusAnahtari(oyuncu(sv)) == null));
			s.runOnServer(Mac::iptal);
			kontrol("sifirlama defterinde kayitli", MacDurumu.kayitlar().contains("IzleyiciYayini"), MacDurumu.kayitlar().contains("IzleyiciYayini"));
			int g2 = s.computeOnServer(sv -> IzleyiciYayini.gonderilen);
			c.waitTicks(30);
			kontrol("mac yokken yine paket yok", s.computeOnServer(sv -> IzleyiciYayini.gonderilen) - g2, s.computeOnServer(sv -> IzleyiciYayini.gonderilen) == g2);
			s.runOnServer(sv -> {
				oyuncu(sv).setGameMode(GameType.SURVIVAL);
				sv.getPlayerList().deop(oyuncu(sv).nameAndId());
			});
		}
		bitir("Izleyici yayini");
	}

	/** Seçili görüşte istemciden gizlenen birimler o takımdan gizli olanlarla aynı; minimap da o takımın paketi. */
	private void gorusDenetle(String takim) {
		c.waitTicks(12); // minimap yarım saniyede bir
		String b = s.computeOnServer(sv -> {
			for (Bot bot : Botlar.hepsi()) {
				if (Sis.istemcidenGizle(oyuncu(sv), bot) != (Sis.gizliMi(takim, bot) && !takim.equals(Takimlar.takimi(bot)))) return bot.getScoreboardName();
			}
			return "";
		});
		kontrol(takim + " gorusu: gizlenenler o takimdan gizli olanlar", b, b.isEmpty());
		int byte0 = Takimlar.MAVI.equals(takim) ? 0 : 1;
		long rakipGorunen = s.computeOnServer(sv -> Botlar.hepsi().stream().filter(bot -> !takim.equals(Takimlar.takimi(bot))
				&& !Mac.oluMu(bot) && !Sis.gizliMi(takim, bot)).count());
		long minimapRakip = c.computeOnClient(mc -> MinimapHud.durum().birimler().stream().filter(u -> u.tur() == MinimapPayload.SAMPIYON
				&& u.takim() != byte0 && !u.olu()).count());
		long ultiBilinen = c.computeOnClient(mc -> MinimapHud.durum().birimler().stream().filter(u -> u.tur() == MinimapPayload.SAMPIYON
				&& u.takim() != byte0 && !u.olu() && u.ulti() != -1).count());
		satir(takim + " gorusu: rakip gorunen " + rakipGorunen + ", minimapte " + minimapRakip);
		kontrol(takim + " gorusu: minimap o takimin paketi (rakip sayisi + rakip ultisi yok)", minimapRakip + "/" + rakipGorunen + " ulti " + ultiBilinen,
				Math.abs(minimapRakip - rakipGorunen) <= 1 && ultiBilinen == 0);
	}

	/** İstemcide şerit boşalana dek bekler (BOS geldi). @return beklenen tick ya da -1 */
	private int bosBekle() {
		for (int t = 0; t <= 60; t++) {
			if (c.computeOnClient(mc -> IzleyiciHud.durum.oyuncular().isEmpty())) return t;
			c.waitTick();
		}
		return -1;
	}
}
