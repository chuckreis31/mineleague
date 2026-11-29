package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Baglam;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.CubukBilgisi;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Gorunmezlik;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.SancakPrensi;
import com.kuzencraft.sampiyonlar.client.efekt.CanCubugu;
import com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.CubukPayload;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Sisteki rakibin bilgisi istemciye gitmez (Ar-Ge 16 G2): (1) can çubuğunun seviye/kaynak bilgisi ({@code CubukBilgisi}):
 * görülen dost ve rakip gelir, sisteki ve görünmez rakip gelmez; (2) sahip kuralı ({@code GorselEfekt.sahipli}): sisteki
 * şampiyonun alan/ışın efekti kenarı görüşe değse de gitmez (21 Kasım: Sancak Prensi'nin bayrak alanı), görülen noktaya
 * düşen efekti ve görülen sahibin efekti gider; sahipsiz efektin eski kuralı (kenar görülürse gider) değişmez.
 */
@Katman(Katman.ORTA)
public class SisSahipTest extends TestTabani {
	/** Oyuncu kuzeye bakar; sis noktası 50 blok kuzeyde (şampiyon görüşü ≈ 24,5 blok), açık nokta 10 blok. */
	private static final Vec3 BEN = new Vec3(-100.5, -60, 0.5), SIS = new Vec3(-100.5, -60, -49.5), ACIK = new Vec3(-100.5, -60, -9.5);
	private final List<Integer> sahteler = new ArrayList<>();

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 180);
				n.kamplar = new ArrayList<>();
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> com.kuzencraft.sampiyonlar.network.ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			s.runCommand("tp @p " + BEN.x + " " + BEN.y + " " + BEN.z + " 180 0");
			int rakip = sahte("SahipRakip", "kirmizi", "sancak_prensi", SIS);
			int dost = sahte("SahipDost", "mavi", "sancak_prensi", new Vec3(-103.5, -60, -5.5));
			c.waitTicks(25);

			cubuk(rakip, dost);
			efektler(rakip, dost);
			geriCagir(rakip, dost);

			s.runOnServer(this::temizle);
			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Sis sahip: " + hatalar);
	}

	/** Can çubuğu bilgisi: sunucunun listesi ve istemciye gelen. */
	private void cubuk(int rakip, int dost) {
		boolean gizli = s.computeOnServer(sv -> Sis.gizliMi("mavi", (ServerPlayer) sv.overworld().getEntity(rakip)));
		kontrol("rakip siste (sunucu)", gizli ? 1 : 0, gizli);
		c.waitTicks(CubukBilgisi.ARALIK * 2);
		List<CubukPayload.Satir> l = s.computeOnServer(sv -> CubukBilgisi.satirlar(oyuncu(sv)));
		CubukPayload.Satir d = bul(l, dost);
		kontrol("cubuk: gorulen dostun satiri var (seviye > 0, mana)", d == null ? -1 : d.seviye(),
				d != null && d.seviye() > 0 && d.tur() == com.kuzencraft.sampiyonlar.stat.KaynakCubugu.Tur.MANA.ordinal() && d.maks() > 0 && d.kaynak() <= d.maks());
		kontrol("cubuk: sisteki rakibin satiri sunucuda listeye girmedi", bul(l, rakip) == null ? 0 : 1, bul(l, rakip) == null);
		boolean[] ist = c.computeOnClient(mc -> new boolean[] {bilgiVar(mc, dost), bilgiVar(mc, rakip)});
		kontrol("cubuk: istemcide dostun seviye/kaynak bilgisi var, sisteki rakibinki yok", ist[1] ? 1 : 0, ist[0] && !ist[1]);

		// Rakip görüşe girer: bilgisi gelir
		s.runOnServer(sv -> sv.overworld().getEntity(rakip).snapTo(ACIK.x + 2, ACIK.y, ACIK.z, 0, 0));
		boolean geldi = false;
		for (int i = 0; i < 40 && !geldi; i++) {
			c.waitTicks(1);
			geldi = c.computeOnClient(mc -> bilgiVar(mc, rakip));
		}
		kontrol("cubuk: gorus alanina giren rakibin bilgisi gelir", geldi ? 1 : 0, geldi);
		c.takeScreenshot("sis-sahip-cubuk");

		// Görünmez (görüşte ama LoL Invisibility): bilgisi düşer
		s.runOnServer(sv -> Gorunmezlik.ver((ServerPlayer) sv.overworld().getEntity(rakip), 200));
		boolean dustu = false;
		for (int i = 0; i < 40 && !dustu; i++) {
			c.waitTicks(1);
			dustu = !c.computeOnClient(mc -> bilgiVar(mc, rakip));
		}
		kontrol("cubuk: gorunmez rakibin bilgisi istemciden duser", dustu ? 1 : 0, dustu);
		s.runOnServer(sv -> {
			Gorunmezlik.kaldir((ServerPlayer) sv.overworld().getEntity(rakip));
			sv.overworld().getEntity(rakip).snapTo(SIS.x, SIS.y, SIS.z, 0, 0);
		});
		c.waitTicks(15);
		boolean yine = s.computeOnServer(sv -> Sis.gizliMi("mavi", (ServerPlayer) sv.overworld().getEntity(rakip)));
		kontrol("rakip yine siste", yine ? 1 : 0, yine);
	}

	/**
	 * Sahip kuralı. Alan merkezi sis noktasında, yarıçap 32: kenarı oyuncunun görüşüne (10 blok) uzanır. Sahipsiz: eski kural
	 * (kenar görülür, gider). Sisteki rakibin: gitmez. Görülen dostun: gider. Sisteki rakibin görülen noktadaki efekti: gider.
	 */
	private void efektler(int rakip, int dost) {
		int[] id = s.computeOnServer(sv -> {
			var l = sv.overworld();
			ServerPlayer r = (ServerPlayer) l.getEntity(rakip), d = (ServerPlayer) l.getEntity(dost);
			int[] sonuc = new int[5];
			sonuc[0] = GorselEfekt.yer(l, SancakPrensi.STIL_SP_BAYRAK, SIS, 32, 100);
			Baglam.icinde(r, () -> {
				sonuc[1] = GorselEfekt.yer(l, SancakPrensi.STIL_SP_BAYRAK, SIS, 32, 100);
				sonuc[2] = GorselEfekt.isin(l, SancakPrensi.STIL_SP_MIZRAK, SIS.add(0, 1, 0), ACIK.add(0, 1, 0), 0.6, 100);
				sonuc[3] = GorselEfekt.yer(l, SancakPrensi.STIL_SP_BAYRAK, ACIK, 2, 100);
			});
			Baglam.icinde(d, () -> sonuc[4] = GorselEfekt.yer(l, SancakPrensi.STIL_SP_BAYRAK, SIS, 32, 100));
			return sonuc;
		});
		c.waitTicks(8);
		boolean[] v = c.computeOnClient(mc -> new boolean[] {EfektMotoru.kimlikVar(id[0]), EfektMotoru.kimlikVar(id[1]),
				EfektMotoru.kimlikVar(id[2]), EfektMotoru.kimlikVar(id[3]), EfektMotoru.kimlikVar(id[4])});
		kontrol("efekt: sahipsiz alanin kenari gorulur, gelir (eski kural)", v[0] ? 1 : 0, v[0]);
		kontrol("efekt: sisteki rakibin kenari gorulen alani gelmez (bayrak sizintisi)", v[1] ? 1 : 0, !v[1]);
		kontrol("efekt: sisteki rakibin gorus alanina uzanan isini gelmez", v[2] ? 1 : 0, !v[2]);
		kontrol("efekt: sisteki rakibin gorulen noktadaki efekti gelir", v[3] ? 1 : 0, v[3]);
		kontrol("efekt: gorulen dostun ayni alani gelir", v[4] ? 1 : 0, v[4]);
		c.takeScreenshot("sis-sahip-efekt");
		// Süren efekt: sonradan da (5 tick'te bir yeniden deneme) gitmez, rakip görünmedikçe
		c.waitTicks(15);
		boolean sonra = c.computeOnClient(mc -> EfektMotoru.kimlikVar(id[1]));
		kontrol("efekt: sisteki rakibin alani yeniden denemede de gelmez", sonra ? 1 : 0, !sonra);
		s.runOnServer(sv -> {
			for (int i : id) GorselEfekt.bitir(sv.overworld(), i, SIS);
		});
	}

	/**
	 * Geri çağırma halkası/sesi (22 Kasım D8): geri çağıranı göremeyen izleyene gitmez. Sisteki rakip, görünmez rakip (görüşte
	 * ama Zehirli İzci gibi görünmez) halkasını göstermez; görünür olunca (görünmezlik bozulunca) yeniden gider; kendi takımı
	 * ve kendisi her zaman alır.
	 */
	private void geriCagir(int rakip, int dost) {
		java.util.function.Function<Integer, Boolean> benAlir = id -> s.computeOnServer(sv ->
				com.kuzencraft.sampiyonlar.mac.GeriCagir.izleyenler((ServerPlayer) sv.overworld().getEntity(id)).contains(oyuncu(sv)));
		// Rakip sisteyken (SIS noktası 50 blok)
		kontrol("geri cagirma: sisteki rakibin halkasi bana gitmez", benAlir.apply(rakip) ? 1 : 0, !benAlir.apply(rakip));
		// Görüşe gir
		s.runOnServer(sv -> sv.overworld().getEntity(rakip).snapTo(ACIK.x + 2, ACIK.y, ACIK.z, 0, 0));
		boolean gorulen = false;
		for (int i = 0; i < 40 && !gorulen; i++) {
			c.waitTicks(1);
			gorulen = benAlir.apply(rakip);
		}
		kontrol("geri cagirma: gorulen rakibin halkasi gider", gorulen ? 1 : 0, gorulen);
		// Görünmez: gitmez
		s.runOnServer(sv -> Gorunmezlik.ver((ServerPlayer) sv.overworld().getEntity(rakip), 400));
		boolean gizlendi = false;
		for (int i = 0; i < 40 && !gizlendi; i++) {
			c.waitTicks(1);
			gizlendi = !benAlir.apply(rakip);
		}
		kontrol("geri cagirma: gorunmez rakibin halkasi bana gitmez", gizlendi ? 1 : 0, gizlendi);
		// Kendi takımının görünmezi: her zaman alır
		s.runOnServer(sv -> Gorunmezlik.ver((ServerPlayer) sv.overworld().getEntity(dost), 400));
		c.waitTicks(10);
		kontrol("geri cagirma: gorunmez dostun halkasini ben (kendi takimi) alirim", 1, benAlir.apply(dost).booleanValue());
		// Görünmezlik bozulunca yeniden gider
		s.runOnServer(sv -> Gorunmezlik.boz((ServerPlayer) sv.overworld().getEntity(rakip)));
		boolean geri = false;
		for (int i = 0; i < 40 && !geri; i++) {
			c.waitTicks(1);
			geri = benAlir.apply(rakip);
		}
		kontrol("geri cagirma: gorunmezlik bozulunca halka yeniden gider", geri ? 1 : 0, geri);
		s.runOnServer(sv -> {
			Gorunmezlik.kaldir((ServerPlayer) sv.overworld().getEntity(dost));
			sv.overworld().getEntity(rakip).snapTo(SIS.x, SIS.y, SIS.z, 0, 0);
		});
		c.waitTicks(15);
	}

	private static boolean bilgiVar(net.minecraft.client.Minecraft mc, int id) {
		return mc.level.getEntity(id) instanceof net.minecraft.world.entity.LivingEntity e ? CanCubugu.bilgi(e) != null
				: CanCubugu.bilgiKimlik(id);
	}

	private static CubukPayload.Satir bul(List<CubukPayload.Satir> l, int id) {
		for (CubukPayload.Satir s : l) if (s.kimlik() == id) return s;
		return null;
	}

	/** Maç kadrosunda sahte şampiyon (GorusTest'teki gibi: oyuncu listesinde, takımlı). */
	private int sahte(String ad, String takim, String sampiyon, Vec3 yer) {
		int id = s.computeOnServer(sv -> {
			var l = sv.overworld();
			FakePlayer f = new FakePlayer(l, new GameProfile(UUID.nameUUIDFromBytes(("sissahip:" + ad).getBytes()), ad)) {
				@Override
				public net.minecraft.world.scores.PlayerTeam getTeam() {
					return level().getScoreboard().getPlayersTeam(getScoreboardName());
				}
			};
			f.snapTo(yer.x, yer.y, yer.z, 0, 0);
			var liste = sv.getPlayerList();
			liste.broadcastAll(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(f)));
			liste.getPlayers().add(f);
			liste.getPlayersByUUID().put(f.getUUID(), f);
			l.addNewPlayer(f);
			Takimlar.katil(f, takim);
			Mac.testSatiri(f.getUUID(), takim, ad, "");
			AbilityManager.sampiyonSec(f, ChampionRegistry.get(sampiyon));
			return f.getId();
		});
		sahteler.add(id);
		return id;
	}

	private void temizle(MinecraftServer sv) {
		for (int id : sahteler) {
			if (!(sv.overworld().getEntity(id) instanceof ServerPlayer f)) continue;
			AbilityManager.sampiyonSec(f, null);
			Takimlar.katil(f, null);
			Mac.testSatiri(f.getUUID(), null, null, null);
			f.level().removePlayerImmediately(f, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
			var liste = sv.getPlayerList();
			liste.getPlayers().remove(f);
			liste.getPlayersByUUID().remove(f.getUUID());
			liste.broadcastAll(new net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket(List.of(f.getUUID())));
			AbilityManager.durumuAt(f.getUUID());
		}
	}
}
