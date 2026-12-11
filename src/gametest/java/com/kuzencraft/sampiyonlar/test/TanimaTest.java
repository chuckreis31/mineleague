package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.efekt.SampiyonTanima;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Şampiyonu tanıma (Ar-Ge 8, İ7): 10 kişilik sahnede (5 dost, 5 rakip, 10 farklı şampiyon) isim etiketi "lakap · ad",
 * can çubuğunun solunda seviye kutusu (Ar-Ge 16 G2; eskiden portre), altında kaynak çubuğu ve şampiyonun vurgu şeridi. Ekran görüntüleri yakından, uzaktan, iç içe kümede ve
 * F1'de ("tanima-*"). Ölçümler: etiketin içeriği (gerçek render durumundan), duvar arkasındaki rakibin etiketi yok,
 * F1'de etiket yok, bütün şampiyonların vurgu rengi portreden okunuyor.
 */
@Katman(Katman.HIZLI)
public class TanimaTest extends TestTabani {
	private static final int KISI = 10;
	/** Kıpırdamadan durunca pasifiyle görünmez olan şampiyonlar (tanıma sahnesinde hep durgun). */
	private static final java.util.Set<String> DURUNCA_GIZLENEN = java.util.Set.of("zehirli_izci");
	private final List<Integer> kimlikler = new ArrayList<>();
	private final List<String> sampiyonlar = new ArrayList<>();
	/** Gerçek oyuncunun adı: "@p" sunucudan çalışınca en yakın sahte oyuncuyu seçebiliyor. */
	private String ben;

	@Override
	public void runTest(ClientGameTestContext context) {
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode creative @a");
			s.runCommand("time set 6000");
			s.runCommand("gamerule advance_time false");
			s.runCommand("gamerule spawn_mobs false");
			c.runOnClient(mc -> {
				mc.options.particles().set(net.minecraft.server.level.ParticleStatus.MINIMAL);
				mc.gui.hud.getChat().clearMessages(false);
			});
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			ben = s.computeOnServer(sv -> oyuncu(sv).getScoreboardName());
			// Okunurluk tam HD ekranda değerlendirilsin (854x480'de uzak etiketler zaten birkaç piksel)
			c.getInput().resizeWindow(1920, 1080);
			macBasla();
			renkler();
			doldur();
			c.waitTicks(30);
			// Farklı can düzeyleri (statlar şampiyon seçiminden sonra oturur)
			s.runOnServer(sv -> {
				for (int i = 0; i < kimlikler.size(); i++) {
					if (sv.overworld().getEntity(kimlikler.get(i)) instanceof ServerPlayer f) {
						f.setHealth(Math.max(1, f.getMaxHealth() * (0.25F + 0.75F * ((i * 7) % 10) / 9F)));
					}
				}
			});

			etiketler();
			seviyeler();
			// Takım savaşı dizilişi: önde 5 dost, arkada 5 rakip
			dizil(false);
			cek("tp " + ben + " 0.5 -60 -1.5 180 4", "tanima-yakin");
			cek("tp " + ben + " 0.5 -57 12.5 180 9", "tanima-uzak");
			cek("tp " + ben + " 0.5 -54 26.5 180 11", "tanima-cok-uzak");
			// İç içe küme: herkes 2x2 bloğun içinde; çubuklar/etiketler üst üste biniyor mu
			dizil(true);
			cek("tp " + ben + " 0.5 -58.5 1.5 180 10", "tanima-kume");
			// F1: etiketler gizli, çubuk + seviye kalır
			c.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
			dizil(false);
			cek("tp " + ben + " 0.5 -60 -1.5 180 4", "tanima-f1");
			int f1Etiket = cizilen().size() + c.computeOnClient(mc -> etiketSayisi(mc));
			c.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
			kontrol("F1: isim etiketi yok (cubuk + seviye kalir)", f1Etiket, f1Etiket == 0);
			duvarArkasi();

			c.getInput().resizeWindow(854, 480);
			s.runOnServer(this::temizle);
			c.runOnClient(mc -> com.kuzencraft.sampiyonlar.client.MacHud.durum = com.kuzencraft.sampiyonlar.network.MacPayload.BOS);
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Tanıma: " + hatalar);
	}

	/** Çubuklar ve maç etiketleri yalnız maçta: istemciye "maç sürüyor" de (CanCubuguTest gibi). */
	private void macBasla() {
		c.runOnClient(mc -> com.kuzencraft.sampiyonlar.client.MacHud.durum = new com.kuzencraft.sampiyonlar.network.MacPayload(
				com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN.ordinal(), 0, 600, 0, 0, 0, 0, 0, 0, 0, 0, -1, 100, 100));
	}

	/** Bütün şampiyonların vurgu rengi okunuyor; renkler yeterince çeşitli (portresi renksiz olan varsayılanı alır). */
	private void renkler() {
		List<String> satirlar = c.computeOnClient(mc -> {
			List<String> l = new ArrayList<>();
			for (Champion ch : ChampionRegistry.all()) l.add(ch.id() + "=" + String.format("%06X", SampiyonTanima.vurguRengi(ch.id())));
			return l;
		});
		System.out.println("[TANIMA] vurgu renkleri: " + satirlar);
		Set<String> farkli = new HashSet<>();
		int varsayilan = 0;
		for (String r : satirlar) {
			String renk = r.substring(r.indexOf('=') + 1);
			farkli.add(renk);
			if (Integer.parseInt(renk, 16) == SampiyonTanima.VARSAYILAN_VURGU) varsayilan++;
		}
		kontrol("vurgu rengi: farkli renk sayisi / " + satirlar.size(), farkli.size(), farkli.size() >= satirlar.size() / 2);
		kontrol("vurgu rengi: portresi renksiz (varsayilan) sampiyon", varsayilan, varsayilan <= 3);
	}

	/** 10 sahte oyuncu (Bot gibi: oyuncu listesinde, takımda, şampiyonlu), 10 farklı şampiyon, farklı can. */
	private void doldur() {
		List<Champion> hepsi = new ArrayList<>(ChampionRegistry.all());
		// Kayıttan aralıklı seç: hep ilk 10 değil, kadronun her yerinden. Durunca kendiliğinden görünmez olan
		// şampiyon (Teemo pasifi) atlanır: etiketi/seviyesi bilerek çizilmez, sayım bozulur (73 şampiyonda seçime girdi).
		for (int i = 0; i < KISI; i++) {
			int j = i * hepsi.size() / KISI;
			while (DURUNCA_GIZLENEN.contains(hepsi.get(j).id()) || sampiyonlar.contains(hepsi.get(j).id())) j = (j + 1) % hepsi.size();
			sampiyonlar.add(hepsi.get(j).id());
		}
		System.out.println("[TANIMA] sampiyonlar: " + sampiyonlar);
		s.runOnServer(sv -> {
			ServerLevel l = sv.overworld();
			for (int i = 0; i < KISI; i++) {
				boolean mavi = i < 5;
				String ad = (mavi ? "Mavi" : "Kirmizi") + (i % 5 + 1);
				FakePlayer f = new FakePlayer(l, new GameProfile(UUID.nameUUIDFromBytes(("tanima:" + ad).getBytes()), ad)) {
					@Override
					public net.minecraft.world.scores.PlayerTeam getTeam() {
						return level().getScoreboard().getPlayersTeam(getScoreboardName());
					}
				};
				f.snapTo(i - 4.5, -60, -6, 0, 0);
				var liste = sv.getPlayerList();
				liste.broadcastAll(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(f)));
				liste.getPlayers().add(f);
				liste.getPlayersByUUID().put(f.getUUID(), f);
				l.addNewPlayer(f);
				Takimlar.katil(f, mavi ? Takimlar.MAVI : Takimlar.KIRMIZI);
				AbilityManager.sampiyonSec(f, ChampionRegistry.get(sampiyonlar.get(i)));
				kimlikler.add(f.getId());
			}
		});
	}

	/** Önde dostlar (z=-6), arkada rakipler (z=-9); ya da hepsi iç içe (2x2 blok). Hepsi kameraya (güneye) bakar. */
	private void dizil(boolean kume) {
		s.runOnServer(sv -> {
			for (int i = 0; i < kimlikler.size(); i++) {
				var e = sv.overworld().getEntity(kimlikler.get(i));
				if (e == null) continue;
				double x, z;
				if (kume) {
					x = -0.3 + (i % 4) * 0.55;
					z = -6.5 - (i / 4) * 0.6;
				} else {
					boolean mavi = i < 5;
					x = (i % 5) * 2.2 - 3.9;
					z = mavi ? -6 : -9.5;
				}
				e.snapTo(x, -60, z, 0, 0);
				e.setYHeadRot(0);
				if (e instanceof ServerPlayer f) f.setYBodyRot(0);
			}
		});
		c.waitTicks(10);
	}

	/**
	 * Maçta: her şampiyonun etiketi çubuğun üstünde çizildi ("lakap · ad", lakap çevrilmiş adıyla) ve vanilla isim etiketi
	 * kapalı (iki kez yazılmasın). Maç dışında vanilla etiketi "lakap · ad" olur (gerçek render durumundan, mixin dahil).
	 */
	private void etiketler() {
		dizil(false);
		s.runCommand("tp " + ben + " 0.5 -60 -1.5 180 4");
		c.waitTicks(10);
		List<String> beklenen = c.computeOnClient(mc -> {
			List<String> l = new ArrayList<>();
			for (int i = 0; i < kimlikler.size(); i++) {
				String ad = mc.level.getEntity(kimlikler.get(i)) instanceof Player p ? p.getScoreboardName() : "?";
				l.add(Ceviri.sampiyonAdi(sampiyonlar.get(i)).getString() + " · " + ad);
			}
			return l;
		});
		List<String> cizilen = cizilen();
		System.out.println("[TANIMA] cizilen etiketler: " + cizilen);
		kontrol("mac: 10 etiket 'lakap · ad' cizildi (eksik: " + eksik(beklenen, cizilen) + ")", cizilen.size(),
				cizilen.size() == KISI && eksik(beklenen, cizilen).isEmpty());
		int vanilla = c.computeOnClient(mc -> etiketSayisi(mc));
		kontrol("mac: vanilla isim etiketi kapali (cift yazi yok)", vanilla, vanilla == 0);
		// Maç dışı: çubuk yok, vanilla etiket tek satır "lakap · ad"
		c.runOnClient(mc -> com.kuzencraft.sampiyonlar.client.MacHud.durum = com.kuzencraft.sampiyonlar.network.MacPayload.BOS);
		c.waitTicks(2);
		List<String> disi = c.computeOnClient(mc -> {
			List<String> l = new ArrayList<>();
			for (int id : kimlikler) if (mc.level.getEntity(id) instanceof Player p) l.add(String.valueOf(etiket(mc, p)));
			return l;
		});
		System.out.println("[TANIMA] mac disi etiketler: " + disi);
		kontrol("mac disi: vanilla etiket 'lakap · ad' (eksik: " + eksik(beklenen, disi) + ")", disi.size(),
				disi.size() == KISI && eksik(beklenen, disi).isEmpty());
		macBasla();
		c.waitTicks(2);
	}

	/**
	 * Seviye kutusu (Ar-Ge 16 G2): sunucunun seviyesi ({@code CubukPayload}) her şampiyonun çubuğunda çizildi; bir şampiyonun
	 * seviyesi değişince kutu da değişir. Kaynak bilgisi (mana/enerji) sunucunun statıyla aynı.
	 */
	private void seviyeler() {
		s.runOnServer(sv -> {
			if (sv.overworld().getEntity(kimlikler.get(0)) instanceof ServerPlayer f) AbilityManager.durum(f).statlar.seviye = 7;
		});
		c.waitTicks(com.kuzencraft.sampiyonlar.champion.CubukBilgisi.ARALIK * 2 + 2);
		List<String> cizilen = c.computeOnClient(mc -> new ArrayList<>(SampiyonTanima.SEVIYELER));
		System.out.println("[TANIMA] seviye kutulari: " + cizilen);
		String ilk = c.computeOnClient(mc -> Ceviri.sampiyonAdi(sampiyonlar.get(0)).getString()) + "=7";
		kontrol("seviye kutusu: 10 sampiyonda cizildi, degisen seviye (7) gorunuyor", cizilen.size(),
				cizilen.size() == KISI && cizilen.contains(ilk));
		// Kaynak: istemciye gelen tür ve en çok değer sunucudakiyle aynı
		List<String> sunucu = s.computeOnServer(sv -> {
			List<String> l = new ArrayList<>();
			for (int id : kimlikler) {
				var r = sv.overworld().getEntity(id) instanceof ServerPlayer f ? com.kuzencraft.sampiyonlar.champion.CubukBilgisi.satir(f) : null;
				l.add(r == null ? "-" : r.tur() + "/" + r.maks());
			}
			return l;
		});
		List<String> istemci = c.computeOnClient(mc -> {
			List<String> l = new ArrayList<>();
			for (int id : kimlikler) {
				var r = mc.level.getEntity(id) instanceof Player p ? com.kuzencraft.sampiyonlar.client.efekt.CanCubugu.bilgi(p) : null;
				l.add(r == null ? "-" : r.tur() + "/" + r.maks());
			}
			return l;
		});
		System.out.println("[TANIMA] kaynak (tur/maks) sunucu " + sunucu + " istemci " + istemci);
		kontrol("kaynak: istemcideki tur/maks sunucuyla ayni", 0, sunucu.equals(istemci) && !sunucu.contains("-"));
	}

	/** Beklenen etiketlerden çizilenlerde olmayanlar. */
	private static List<String> eksik(List<String> beklenen, List<String> cizilen) {
		List<String> l = new ArrayList<>(beklenen);
		l.removeAll(cizilen);
		return l;
	}

	/** Son karede çizilen şampiyon etiketleri (birkaç kare bekleyip). */
	private List<String> cizilen() {
		c.waitTicks(2);
		return c.computeOnClient(mc -> new ArrayList<>(SampiyonTanima.CIZILEN));
	}

	/** Duvar arkasındaki rakibin etiketi yok (sis kuralı korunuyor), dostunki var. */
	private void duvarArkasi() {
		dizil(false);
		// Rakip sırasının önüne (z=-8) duvar: dostlar duvarın önünde
		s.runCommand("fill -7 -60 -8 7 -56 -8 minecraft:stone");
		s.runCommand("tp " + ben + " 0.5 -60 -1.5 180 4");
		c.waitTicks(10);
		List<String> cizilen = cizilen();
		long dost = cizilen.stream().filter(e -> e.contains("Mavi")).count(), rakip = cizilen.stream().filter(e -> e.contains("Kirmizi")).count();
		c.takeScreenshot("tanima-duvar");
		kontrol("duvar arkasi: rakip etiketi yok (" + rakip + "), dost etiketi var (" + dost + ")", rakip, rakip == 0 && dost == 5);
		s.runCommand("fill -7 -60 -8 7 -56 -8 minecraft:air");
	}

	/** Vanilla isim etiketi olan sahte oyuncu sayısı. */
	private int etiketSayisi(Minecraft mc) {
		int n = 0;
		for (int id : kimlikler) if (mc.level.getEntity(id) instanceof Player p && etiket(mc, p) != null) n++;
		return n;
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static String etiket(Minecraft mc, Player p) {
		var r = (net.minecraft.client.renderer.entity.EntityRenderer) mc.getEntityRenderDispatcher().getRenderer(p);
		EntityRenderState st = r.createRenderState(p, 1F);
		return st.nameTag == null ? null : st.nameTag.getString();
	}

	private void cek(String tp, String ad) {
		s.runCommand(tp);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.waitTicks(8);
		c.takeScreenshot(ad);
	}

	private void temizle(MinecraftServer sv) {
		for (int id : kimlikler) {
			if (!(sv.overworld().getEntity(id) instanceof ServerPlayer f)) continue;
			AbilityManager.sampiyonSec(f, null);
			Takimlar.katil(f, null);
			f.level().removePlayerImmediately(f, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
			var liste = sv.getPlayerList();
			liste.getPlayers().remove(f);
			liste.getPlayersByUUID().remove(f.getUUID());
			liste.broadcastAll(new net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket(List.of(f.getUUID())));
			AbilityManager.durumuAt(f.getUUID());
		}
		Takimlar.katil(oyuncu(sv), null);
	}
}
