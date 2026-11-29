package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.MacKaydi;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.mac.YenidenBaglanma;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.TicketStorage;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Maçtan dünyaya kalan izler (Ar-Ge 9 M3, M4, M8): koridor parçaları kalıcı olmayan biletle tutulur ({@code /forceload}
 * listesine girmez, maç bitince bırakılır) ve eski sürümden kalmış zorlanmış parçalar dünya başına bir kez temizlenir;
 * konum çubuğu oyun kuralı maçtan sonra eski değerine döner; sunucu maç sürerken durursa nexus referansı kalmaz ve oyuncu
 * girişte maç öncesi oyun moduna döner; arka kapı korumasının 3 sn'lik gecikmesi yapıya hiç vurulmamışken de işler.
 */
public class MacKalintiTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -90);
				n.kirmizi = new VadiNoktalari.Us(100.5, -60, 0.5, 90);
				n.yapilar = new ArrayList<>(List.of(new VadiNoktalari.YapiNoktasi("kirmizi", "orta", "dis", 55.5, 0.5)));
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");

			// --- M3: eski sürümün (setChunkForced) çökmeden kalan parçaları açılışta bir kez bırakılır ---
			String eski = s.computeOnServer(sv -> {
				ServerLevel level = sv.overworld();
				Path isaret = MacKaydi.klasor(sv).resolve(Minyonlar.ESKI_PARCA_ISARETI);
				try {
					Files.deleteIfExists(isaret);
				} catch (java.io.IOException e) {
					throw new IllegalStateException(e);
				}
				level.setChunkForced(2, 0, true); // koridorun üstünde: eski maçtan kalmış gibi
				level.setChunkForced(60, 60, true); // koridorun dışında: kullanıcının kendi /forceload'u
				int ilk = Minyonlar.eskiZorlananlariBirak(sv); // sunucu açılış kancasının çağırdığı
				boolean ic = level.getForceLoadedChunks().contains(ChunkPos.pack(2, 0)), dis = level.getForceLoadedChunks().contains(ChunkPos.pack(60, 60));
				level.setChunkForced(2, 0, true); // işaretten sonra zorlanan (kullanıcının): bir daha dokunulmaz
				int ikinci = Minyonlar.eskiZorlananlariBirak(sv);
				boolean sonra = level.getForceLoadedChunks().contains(ChunkPos.pack(2, 0));
				level.setChunkForced(2, 0, false);
				level.setChunkForced(60, 60, false);
				return ilk + " " + ic + " " + dis + " " + ikinci + " " + sonra + " " + Files.exists(isaret);
			});
			kontrol("eski zorlanmis koridor parcalari bir kez birakilir (koridor disi ve sonraki /forceload kalir)", eski,
					eski.equals("1 false true 0 true true"));

			// --- M3 + M4: maç başlar; parçalar biletli (kalıcı değil), konum çubuğu kapalı, maç öncesi mod ekte ---
			boolean kuralOnce = s.computeOnServer(sv -> sv.getGameRules().get(GameRules.LOCATOR_BAR));
			macBaslat();
			String macta = s.computeOnServer(sv -> {
				ServerLevel level = sv.overworld();
				ServerPlayer p = oyuncu(sv);
				return Mac.asama() + " parca=" + (Minyonlar.yukluParca() > 0) + " bilet=" + biletli(level, 6, 0) + " zorlanan=" + level.getForceLoadedChunks().size()
						+ " kalici=" + Minyonlar.MAC_BILETI.persist() + " kural=" + sv.getGameRules().get(GameRules.LOCATOR_BAR)
						+ " mod=" + p.gameMode() + " ek=" + p.getAttached(Mac.ONCEKI_MOD);
			});
			kontrol("macta: koridor parcalari kalici olmayan biletle yuklu, /forceload listesi bos, konum cubugu kapali, mac oncesi mod ekte", macta,
					kuralOnce && macta.equals("OYUN parca=true bilet=true zorlanan=0 kalici=false kural=false mod=ADVENTURE ek=SURVIVAL"));
			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			String sonra = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				return Mac.asama() + " parca=" + Minyonlar.yukluParca() + " bilet=" + biletli(sv.overworld(), 6, 0) + " kural=" + sv.getGameRules().get(GameRules.LOCATOR_BAR)
						+ " mod=" + p.gameMode() + " ek=" + p.getAttached(Mac.ONCEKI_MOD);
			});
			kontrol("mac bitince: biletler birakildi, konum cubugu eski degerinde (acik), oyun modu geri", sonra,
					sonra.equals("BEKLEME parca=0 bilet=false kural=true mod=SURVIVAL ek=null"));
			// Sunucu kuralı zaten kapalı tutuyorsa maç sonunda açılmaz
			s.runCommand("gamerule locator_bar false");
			macBaslat();
			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			boolean kapaliKaldi = s.computeOnServer(sv -> !sv.getGameRules().get(GameRules.LOCATOR_BAR));
			kontrol("konum cubugu mactan once kapaliysa mac sonunda kapali kalir", kapaliKaldi ? 1 : 0, kapaliKaldi);
			s.runCommand("gamerule locator_bar true");

			// --- M8: yapıya hiç vurulmadan yanından geçen minyon da "son minyon" sayılır: gidince 3 sn koruma yok ---
			macBaslat();
			int minyon = s.computeOnServer(sv -> {
				Kule k = kule();
				double r = LolVeri.blok(LolVeri.yapilar().get("arkaKapiMenzili").getAsDouble());
				Minyon m = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, Mac.oyunSuresi());
				m.setNoAi(true); // kuleye vurmasın (vuruş eski kodda da zamanı güncelliyordu); yalnız yakında dursun
				m.snapTo(k.getX() - (r - 2), k.getY(), k.getZ(), -90, 0); // koruma menzilinin içinde, kulenin atış menzilinin dışında
				return m.getId();
			});
			c.waitTicks(25); // periyodik tarama (10 tick) minyonu görsün; teste özgü sorgu yok
			boolean[] arka = new boolean[3];
			arka[0] = s.computeOnServer(sv -> {
				var m = sv.overworld().getEntity(minyon);
				if (m != null) m.discard();
				return Yapilar.arkaKapiAktif(kule());
			});
			c.waitTicks(30);
			arka[1] = s.computeOnServer(sv -> Yapilar.arkaKapiAktif(kule()));
			int geri = bekle(80, sv -> Yapilar.arkaKapiAktif(kule()));
			arka[2] = geri >= 0;
			satir("arka kapi: minyon gidince " + arka[0] + ", 1,5 sn sonra " + arka[1] + ", koruma " + (30 + geri) + " tick sonra dondu");
			kontrol("arka kapi: hic vurulmamis yapida da minyon gidince 3 sn koruma yok, sonra geri gelir", 30 + geri,
					!arka[0] && !arka[1] && arka[2] && 30 + geri >= 45 && 30 + geri <= 75);

			// --- M4: sunucu maç sürerken duruyor (bellekteki maç gider) → nexus referansı kalmaz, kural geri yazılır,
			//     oyuncu girişte maç öncesi oyun moduna döner (harita ana dünyada: dönüş kaydı yok) ---
			String durus = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				boolean nexusVardi = Mac.nexus("mavi") != null;
				MacDurumu.sunucuDur(sv);
				String ara = Mac.asama() + " nexus=" + nexusVardi + "/" + (Mac.nexus("mavi") == null && Mac.nexus("kirmizi") == null)
						+ " kural=" + sv.getGameRules().get(GameRules.LOCATOR_BAR) + " mod=" + p.gameMode() + " ek=" + p.getAttached(Mac.ONCEKI_MOD);
				YenidenBaglanma.geldi(p); // yeniden açılan sunucuya giriş
				return ara + " -> mod=" + p.gameMode() + " ek=" + p.getAttached(Mac.ONCEKI_MOD);
			});
			kontrol("sunucu macta durunca: nexus null, konum cubugu geri, giriste oyun modu mac oncesine doner", durus,
					durus.equals("BEKLEME nexus=true/true kural=true mod=ADVENTURE ek=SURVIVAL -> mod=SURVIVAL ek=null"));
		}
		bitir("Maç kalıntıları");
	}

	/** Oyuncuyla (mavi) maçı başlatır ve oyuna geçirir. */
	private void macBaslat() {
		String hata = s.computeOnServer(Mac::baslat);
		c.waitTicks(5);
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), "kasif");
			Mac.kilitlendi(oyuncu(sv), "kasif");
			Mac.secimSayaci(2);
		});
		c.waitTicks(15);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		if (hata != null || Mac.asama() != Mac.Asama.OYUN) kontrol("mac basladi", hata + " / " + Mac.asama(), false);
	}

	/** Bu parçada maç bölgesi bileti var mı? */
	private static boolean biletli(ServerLevel level, int cx, int cz) {
		TicketStorage depo = level.getDataStorage().get(TicketStorage.TYPE);
		if (depo == null) return false;
		return depo.getTickets(ChunkPos.pack(cx, cz)).stream().anyMatch(t -> t.getType() == Minyonlar.MAC_BILETI);
	}

	private static Kule kule() {
		for (VadiYapisi y : Yapilar.hepsi()) if (y instanceof Kule k && y.isAlive()) return k;
		throw new IllegalStateException("kule yok");
	}
}
