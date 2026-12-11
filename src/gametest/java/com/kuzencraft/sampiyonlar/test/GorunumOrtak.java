package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.efekt.Gorunum;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.GorunumPayload;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.BirimGorunumu;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Ar-Ge 23 A-Dünya testlerinin ortak kurulumu (test değil: adı "Test" ile bitmez): maç, sahte rakip şampiyon (TabSisTest'teki
 * gibi oyuncu listesinde FakePlayer), görünür / sisteki konumlar ve görünüm verisinin (stat/BirimGorunumu) sunucu ve istemci
 * okumaları. Can çubukları ve halkalar maç ekranında çizilir; bu yüzden testler maçla koşar.
 */
abstract class GorunumOrtak extends TestTabani {
	/** Ben; görünür rakip (≈10 blok önümde, görüş içinde); sisteki rakip (40 blok: görüş dışı, çubuk menzili içinde). */
	static final Vec3 BEN = new Vec3(-100.5, -60, 0.5), ACIK = new Vec3(-100.5, -60, -6.5), SIS = new Vec3(-100.5, -60, -39.5);
	static final String RAKIP = "GorRakip";

	private final List<String> sahteler = new ArrayList<>();

	/** Maç (kamp listesiyle), şampiyon Kaşif, beni BEN'e (kuzeye bakar) koyar. */
	protected void macKur(List<VadiNoktalari.KampNoktasi> kamplar) {
		Minyonlar.dalgalarKapali = true;
		Dukkan.pasifAltinKapali = true;
		s.runOnServer(sv -> {
			VadiNoktalari n = new VadiNoktalari();
			n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
			n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 180);
			n.kamplar = new ArrayList<>(kamplar);
			VadiNoktalari.kaydet(sv, n);
		});
		s.runCommand("execute as @p run vadi katil mavi");
		s.computeOnServer(Mac::baslat);
		c.waitTicks(5);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
		int t = bekle(300, sv -> Mac.asama() == Mac.Asama.OYUN);
		kontrol("mac basladi", t, t >= 0);
		benBurada();
		c.waitTicks(70); // "MAÇ BAŞLADI" yazısı ekran görüntülerini örtmesin
	}

	protected void benBurada() {
		s.runCommand("tp @p " + BEN.x + " " + BEN.y + " " + BEN.z + " 180 0");
	}

	/** Görünür konumda sahte kırmızı rakip (Kaşif). @return varlık kimliği */
	protected int rakipKur() {
		int id = s.computeOnServer(sv -> sahte(sv, RAKIP, Takimlar.KIRMIZI, "kasif", ACIK).getId());
		c.waitTicks(15);
		return id;
	}

	protected void tasi(Vec3 yer) {
		s.runOnServer(sv -> bul(sv, RAKIP).snapTo(yer.x, yer.y, yer.z, 0, 0));
	}

	/** Rakibi sise götürür, mavi takım onu göremeyene dek bekler. */
	protected void siseGotur() {
		tasi(SIS);
		int t = bekle(60, sv -> Sis.gizliMi(Takimlar.MAVI, bul(sv, RAKIP)));
		kontrol("rakip siste (mavi gormuyor)", t, t >= 0);
	}

	protected void gorunureGetir() {
		tasi(ACIK);
		int t = bekle(60, sv -> !Sis.gizliMi(Takimlar.MAVI, bul(sv, RAKIP)));
		kontrol("rakip gorunur", t, t >= 0);
	}

	/** Sunucunun bana göndereceği satır (yoksa null). */
	protected GorunumPayload.Satir sunucuSatiri(int id) {
		return s.computeOnServer(sv -> {
			for (GorunumPayload.Satir r : BirimGorunumu.paket(oyuncu(sv)).satirlar()) if (r.kimlik() == id) return r;
			return null;
		});
	}

	/** İstemcideki satır (yoksa null). */
	protected GorunumPayload.Satir istemciSatiri(int id) {
		return c.computeOnClient(mc -> Gorunum.satir(id));
	}

	/** İstemcide satır şu bite (hepsine) sahip olana dek bekler. @return beklenen tick, gelmediyse -1 */
	protected int istemciBitBekle(int id, int bitler, int sinir) {
		for (int i = 0; i <= sinir; i++) {
			GorunumPayload.Satir r = istemciSatiri(id);
			if (r != null && (r.bitler() & bitler) == bitler) return i;
			c.waitTick();
		}
		return -1;
	}

	/** İstemcide satır silinene dek bekler. */
	protected int istemciSatirYokBekle(int id, int sinir) {
		for (int i = 0; i <= sinir; i++) {
			if (istemciSatiri(id) == null) return i;
			c.waitTick();
		}
		return -1;
	}

	protected static ServerPlayer bul(MinecraftServer sv, String ad) {
		return sv.getPlayerList().getPlayerByName(ad);
	}

	/** Oyuncu listesinde sahte şampiyon (TabSisTest'teki gibi). */
	protected ServerPlayer sahte(MinecraftServer sv, String ad, String takim, String sampiyon, Vec3 yer) {
		var l = sv.overworld();
		FakePlayer f = new FakePlayer(l, new GameProfile(UUID.nameUUIDFromBytes(("gorunum:" + ad).getBytes()), ad)) {
			@Override
			public net.minecraft.world.scores.PlayerTeam getTeam() {
				return level().getScoreboard().getPlayersTeam(getScoreboardName());
			}
		};
		f.snapTo(yer.x, yer.y, yer.z, 0, 0);
		var liste = sv.getPlayerList();
		liste.broadcastAll(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(f)));
		liste.getPlayers().add(f);
		liste.getPlayersByUUID().put(f.getUUID(), f);
		if (takim != null) kadroya(f, takim);
		l.addNewPlayer(f);
		if (sampiyon != null) AbilityManager.sampiyonSec(f, ChampionRegistry.get(sampiyon));
		sahteler.add(ad);
		return f;
	}

	/** Sahteleri kaldırır, maçtan ayrılır. */
	protected void kapat() {
		s.runOnServer(sv -> {
			var liste = sv.getPlayerList();
			for (String ad : sahteler) {
				ServerPlayer f = bul(sv, ad);
				if (f == null) continue;
				AbilityManager.sampiyonSec(f, null);
				Takimlar.katil(f, null);
				Mac.testSatiri(f.getUUID(), null, null, null);
				f.level().removePlayerImmediately(f, Entity.RemovalReason.DISCARDED);
				liste.getPlayers().remove(f);
				liste.getPlayersByUUID().remove(f.getUUID());
				liste.broadcastAll(new ClientboundPlayerInfoRemovePacket(List.of(f.getUUID())));
				AbilityManager.durumuAt(f.getUUID());
			}
		});
		sahteler.clear();
		c.waitTicks(5);
		s.runCommand("execute as @p run vadi ayril");
	}

	/** Maç sıfırlanınca (iptal) görünüm satırları istemciden gider (MacDurumu: orman güçleri, KK, kalkanlar silinir). */
	protected void sifirlamaKontrol(int id) {
		s.runOnServer(Mac::iptal);
		int guc = GorunumPayload.MAVI | GorunumPayload.KIRMIZI | GorunumPayload.BARON | GorunumPayload.YON | GorunumPayload.BUYU_SIPERI;
		int t = -1;
		for (int i = 0; i <= 60 && t < 0; i++) {
			GorunumPayload.Satir r = istemciSatiri(id);
			if (r == null || (r.bitler() & guc) == 0 && r.kk() == 0) t = i;
			else c.waitTick();
		}
		kontrol("mac sifirlaninca istemcide guc/KK yok (MacDurumu)", t, t >= 0);
	}

	/** Testler: rakibe Baron Eli (Epikler'in özel kaydına yansımayla; B'nin dosyasına yazma metodu eklenmez). */
	@SuppressWarnings("unchecked")
	protected static void baronEliVer(ServerPlayer p) {
		try {
			var f = com.kuzencraft.sampiyonlar.mac.Epikler.class.getDeclaredField("EL");
			f.setAccessible(true);
			((java.util.Map<UUID, int[]>) f.get(null)).put(p.getUUID(), new int[] {Mac.oyunSuresi() + 4000, 0, 0});
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Birinci şahıs ekran görüntüsü (sohbet temiz). */
	protected void ekran(String ad) {
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.waitTicks(2);
		c.takeScreenshot(ekranOnEki + ad);
	}
}
