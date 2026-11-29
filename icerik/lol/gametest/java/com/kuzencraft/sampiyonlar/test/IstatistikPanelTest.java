package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.OlmezSavasci;
import com.kuzencraft.sampiyonlar.champion.champions.RuzgarKilici;
import com.kuzencraft.sampiyonlar.client.AltPanel;
import com.kuzencraft.sampiyonlar.client.EsyaHud;
import com.kuzencraft.sampiyonlar.client.IstatistikHud;
import com.kuzencraft.sampiyonlar.client.MacHud;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.client.efekt.CanCubugu;
import com.kuzencraft.sampiyonlar.network.EnvanterPayload;
import com.kuzencraft.sampiyonlar.network.IstatistikPayload;
import com.kuzencraft.sampiyonlar.network.MacPayload;
import com.kuzencraft.sampiyonlar.stat.IstatistikBilgisi;
import com.kuzencraft.sampiyonlar.stat.KaynakCubugu;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * İstatistik paneli ve kaynak çubukları (Ar-Ge 17 A1-A2). Kaynak: her json kaynak türü (mana, enerji, akış, can bedeli,
 * kaynaksız) ve pasif yük (Öfke) alt panelde ve başın üstündeki çubukta aynı türle çizilir ({@code stat/KaynakCubugu});
 * akış dolunca parlar. İstatistik kutusu: maçta portrenin solunda, değerleri sunucudaki {@code Statlar} ile aynı; nişangahtaki
 * rakip şampiyonun / kuklanın değerleri sol üstte; görünmez rakibin değeri gelmez; sohbet panelin üstüne kalkar; maç dışında
 * ve şampiyonsuzken kutu yok, paket yok (sessiz mod). Görüntüler "istatistik-*".
 */
@Katman(Katman.HIZLI)
public class IstatistikPanelTest extends TestTabani {
	/** Şampiyon, beklenen çubuk türü. */
	private static final String[][] KAYNAKLAR = {{"alev_lordu", "MANA"}, {"golge_ustasi", "ENERJI"}, {"ruzgar_kilici", "AKIS"},
			{"deli_hekim", "YOK"}, {"hancer_dansci", "YOK"}, {"olmez_savasci", "YUK"}};
	private final List<Integer> sahteler = new ArrayList<>();
	private String ben;

	public IstatistikPanelTest() {
		bicim = "%.0f";
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("gamerule spawn_mobs false");
			c.runOnClient(mc -> mc.options.particles().set(net.minecraft.server.level.ParticleStatus.MINIMAL));
			ben = s.computeOnServer(sv -> oyuncu(sv).getScoreboardName());
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));

			sessiz("sampiyonsuz");
			hazirla("alev_lordu");
			c.waitTicks(10);
			boolean disarida = c.computeOnClient(mc -> IstatistikHud.gorunur());
			kontrol("mac disinda istatistik kutusu yok", disarida ? 1 : 0, !disarida);

			c.getInput().resizeWindow(1920, 1080);
			kendiDegerleri();
			kaynaklar();
			basUstu();
			inceleme();
			c.getInput().resizeWindow(854, 480);
			sohbet();
			macBitti();
			s.runOnServer(this::sahteleriAt);
		}
		bitir("Istatistik paneli");
		if (!hatalar.isEmpty()) throw new AssertionError("İstatistik paneli: " + hatalar);
	}

	/** İstemciye "maç sürüyor, mavi takımdasın" de (sunucu maçı yok; CanCubuguTest / TanimaTest gibi). */
	private void macta() {
		c.runOnClient(mc -> {
			MacHud.durum = new MacPayload(com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN.ordinal(), 0, 600, 0, 0, 0, 0, 0, 0, 0, 0, -1, 100, 100);
			EsyaHud.durum = new EnvanterPayload(true, 500, List.of(), List.of(), false, "", 0, 0, List.of(), List.of(), false,
					EnvanterPayload.Yavru.YOK, "");
		});
	}

	/** Şampiyonsuz / maç dışı: kutu yok, inceleme paketi yok, sunucu paket hazırlamaz. */
	private void sessiz(String ne) {
		int once = c.computeOnClient(mc -> IstatistikHud.gonderilen);
		c.waitTicks(10);
		boolean gorunur = c.computeOnClient(mc -> IstatistikHud.gorunur());
		int sonra = c.computeOnClient(mc -> IstatistikHud.gonderilen);
		boolean paket = s.computeOnServer(sv -> IstatistikBilgisi.paket(oyuncu(sv)) != null);
		kontrol(ne + ": kutu yok, inceleme paketi yok, sunucu paketi yok", sonra - once, !gorunur && sonra == once && !paket);
	}

	/** Kutudaki değerler sunucudaki Statlar ile aynı; kutu görünür. */
	private void kendiDegerleri() {
		macta();
		c.waitTicks(15);
		List<Integer> sunucu = s.computeOnServer(sv -> IstatistikBilgisi.degerler(st(sv)));
		List<Integer> istemci = c.computeOnClient(mc -> IstatistikHud.durum.kendi());
		boolean gorunur = c.computeOnClient(mc -> IstatistikHud.gorunur());
		satir("kendi degerler: sunucu " + sunucu + " istemci " + istemci);
		kontrol("macta istatistik kutusu gorunur", gorunur ? 1 : 0, gorunur);
		kontrol("kutu degerleri = sunucu Statlar", istemci.size(), sunucu.equals(istemci));
		// Eşya bonusu gelince kutu güncellenir (yalnız değişince giden paket)
		s.runOnServer(sv -> st(sv).kaliciAyarla("ad", "test_istatistik", 40));
		c.waitTicks(12);
		int sg = c.computeOnClient(mc -> IstatistikHud.durum.kendi().get(IstatistikPayload.SG));
		int beklenen = s.computeOnServer(sv -> (int) Math.round(st(sv).ad()));
		kontrol("SG +40 sonra kutu guncel", sg, sg == beklenen && sg == sunucu.get(0) + 40);
		s.runOnServer(sv -> st(sv).kaliciAyarla("ad", "test_istatistik", 0));
	}

	/** Şampiyonun kaynağını görünür bir düzeye getir (akış/öfke dolu, mana/enerji yarım). */
	private static void kaynakDoldur(ServerPlayer p, String tur) {
		PlayerState d = AbilityManager.durum(p);
		if (d == null) return;
		Statlar st = d.statlar;
		switch (tur) {
			case "AKIS" -> RuzgarKilici.akisAyarla(d, 1);
			case "YUK" -> OlmezSavasci.ofkeAyarla(d, d.statlar.veri.pasif.d("enCok"));
			default -> st.mana = st.maxMana() * 0.55;
		}
	}

	/** Alt panel: her kaynak türü doğru çubukla (StatPayload.kaynak), ekran görüntüsü. */
	private void kaynaklar() {
		for (String[] k : KAYNAKLAR) {
			hazirla(k[0]);
			macta();
			s.runOnServer(sv -> kaynakDoldur(oyuncu(sv), k[1]));
			c.waitTicks(12);
			int[] i = c.computeOnClient(mc -> new int[] {SampiyonlarClient.stat.kaynak(), SampiyonlarClient.stat.mana(),
					SampiyonlarClient.stat.maxMana()});
			KaynakCubugu.Tur tur = KaynakCubugu.Tur.of(i[0]);
			boolean dogru = tur.name().equals(k[1]) && (tur.cubuk() == (i[2] > 0));
			kontrol("alt panel kaynak " + k[0] + " = " + k[1] + " (gelen " + tur + " " + i[1] + "/" + i[2] + ")", i[0], dogru);
			if (k[1].equals("AKIS") || k[1].equals("YUK")) {
				kontrol("alt panel " + k[0] + " dolu parliyor", i[1], tur.parlar(i[1], i[2]));
			}
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot("istatistik-kaynak-" + k[0]);
		}
	}

	/** Başın üstünde: aynı şampiyonların çubuğu aynı türle (CubukPayload), dost ve rakip. */
	private void basUstu() {
		hazirla("alev_lordu");
		macta();
		s.runOnServer(sv -> {
			ServerLevel l = sv.overworld();
			for (int i = 0; i < KAYNAKLAR.length; i++) {
				boolean mavi = i % 2 == 1;
				String ad = (mavi ? "Dost" : "Rakip") + i;
				FakePlayer f = new FakePlayer(l, new GameProfile(UUID.nameUUIDFromBytes(("istatistik:" + ad).getBytes()), ad)) {
					@Override
					public net.minecraft.world.scores.PlayerTeam getTeam() {
						return level().getScoreboard().getPlayersTeam(getScoreboardName());
					}
				};
				f.snapTo(i * 2.2 - 5.5 + 0.5, -60, 6.5, 180, 0);
				f.setYHeadRot(180);
				var liste = sv.getPlayerList();
				liste.broadcastAll(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(f)));
				liste.getPlayers().add(f);
				liste.getPlayersByUUID().put(f.getUUID(), f);
				l.addNewPlayer(f);
				Takimlar.katil(f, mavi ? Takimlar.MAVI : Takimlar.KIRMIZI);
				AbilityManager.sampiyonSec(f, ChampionRegistry.get(KAYNAKLAR[i][0]));
				sahteler.add(f.getId());
			}
		});
		c.waitTicks(5);
		s.runOnServer(sv -> {
			for (int i = 0; i < sahteler.size(); i++) {
				if (sv.overworld().getEntity(sahteler.get(i)) instanceof ServerPlayer f) kaynakDoldur(f, KAYNAKLAR[i][1]);
			}
		});
		c.waitTicks(15);
		for (int i = 0; i < sahteler.size(); i++) {
			int id = sahteler.get(i);
			String beklenen = KAYNAKLAR[i][1];
			String gelen = c.computeOnClient(mc -> {
				var e = mc.level.getEntity(id);
				return e instanceof net.minecraft.world.entity.LivingEntity le ? CanCubugu.kaynakTuru(CanCubugu.bilgi(le)).name() : "varlik yok";
			});
			kontrol("bas ustu kaynak " + KAYNAKLAR[i][0] + " = " + beklenen + " (gelen " + gelen + ")", i, gelen.equals(beklenen));
		}
		s.runCommand("tp " + ben + " 0.5 -60 0.5 0 8");
		c.waitTicks(6);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot("istatistik-cubuklar");
	}

	/** Nişangahtaki rakip şampiyon / kukla incelenir; görünmez rakip incelenemez. */
	private void inceleme() {
		// Rakip0 = alev_lordu (x = -5); başına bak
		int hedef = sahteler.get(0);
		macta();
		s.runCommand("tp " + ben + " -2.5 -60 1.5 facing -5 -60.5 6.5");
		c.waitTicks(15);
		int secili = c.computeOnClient(mc -> IstatistikHud.secili());
		IstatistikPayload d = c.computeOnClient(mc -> IstatistikHud.durum);
		List<Integer> sunucu = s.computeOnServer(sv -> IstatistikBilgisi.degerler(AbilityManager.durum((ServerPlayer) sv.overworld().getEntity(hedef)).statlar));
		satir("hedef: secili " + secili + " gelen " + d.hedef() + " " + d.hedefDegerleri() + " sunucu " + sunucu);
		kontrol("nisangahtaki rakip secildi", secili, secili == hedef);
		kontrol("hedefin degerleri = sunucu Statlar", d.hedef(), d.hedef() == hedef && d.hedefDegerleri().equals(sunucu));
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot("istatistik-hedef");

		// Nişangahtan çıkınca bir süre seçili kalır (LoL'de seçim), sonra düşer
		s.runCommand("tp " + ben + " -2.5 -60 1.5 0 -60");
		c.waitTicks(10);
		int kalan = c.computeOnClient(mc -> IstatistikHud.secili());
		kontrol("nisangahtan cikinca kisa sure secili", kalan, kalan == hedef);
		c.waitTicks(IstatistikHud.BEKLE + 15);
		boolean dustu = c.computeOnClient(mc -> IstatistikHud.secili() < 0 && !IstatistikHud.durum.hedefVar());
		kontrol("sure dolunca secim dustu", dustu ? 1 : 0, dustu);

		// Görünmez rakip: sunucu değer göndermez, seçim düşer (sis/görünmezlik kuralı)
		s.runCommand("tp " + ben + " -2.5 -60 1.5 facing -5 -60.5 6.5");
		c.waitTicks(12);
		s.runOnServer(sv -> {
			ServerPlayer f = (ServerPlayer) sv.overworld().getEntity(hedef);
			f.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 400, 0, false, false));
			f.setInvisible(true); // sahte oyuncu tick'lemez: etkinin bayrağı kendiliğinden kurulmaz
		});
		boolean sunucuVermez = s.computeOnServer(sv -> IstatistikBilgisi.hedefDegerleri(oyuncu(sv), sv.overworld().getEntity(hedef)) == null);
		// İstemci seçimi bıraksa da bırakmasa da sunucu göndermemeli: istemciye zorla bildir
		s.runOnServer(sv -> IstatistikBilgisi.incele(oyuncu(sv), hedef));
		c.waitTicks(12);
		boolean gelmedi = c.computeOnClient(mc -> !IstatistikHud.durum.hedefVar() || IstatistikHud.durum.hedef() != hedef);
		kontrol("gorunmez rakibin degeri gitmez", gelmedi ? 1 : 0, sunucuVermez && gelmedi);
		s.runOnServer(sv -> {
			ServerPlayer f = (ServerPlayer) sv.overworld().getEntity(hedef);
			f.removeAllEffects();
			f.setInvisible(false);
		});

		// Kukla (LoL ölçekli birim): zırh ve büyü direnci gelir, olmayan değer "-"
		int k = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), new net.minecraft.world.phys.Vec3(6.5, -60, 3.5), 180, Takimlar.KIRMIZI, false).getId());
		s.runCommand("tp " + ben + " 3.5 -60 0.5 facing 6.5 -60.6 3.5");
		c.waitTicks(15);
		IstatistikPayload kd = c.computeOnClient(mc -> IstatistikHud.durum);
		int zirh = s.computeOnServer(sv -> (int) Math.round(((Kukla) sv.overworld().getEntity(k)).zirh()));
		satir("kukla: gelen " + kd.hedef() + " " + kd.hedefDegerleri() + " zirh " + zirh);
		kontrol("kukla incelendi: zirh geldi, YG bilinmiyor", kd.hedef(), kd.hedef() == k && kd.hedefDegerleri().get(IstatistikPayload.ZIRH) == zirh
				&& kd.hedefDegerleri().get(IstatistikPayload.YG) == IstatistikPayload.BILINMIYOR);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot("istatistik-kukla");
		temizle();
	}

	/** Sohbet panelin (istatistik kutusu dahil) üstüne kalkar. */
	private void sohbet() {
		macta();
		s.runCommand("tp " + ben + " 0.5 -60 0.5 0 8");
		c.runOnClient(mc -> {
			mc.gui.hud.getChat().clearMessages(false);
			for (int i = 1; i <= 6; i++) mc.gui.hud.getChat().addClientSystemMessage(Component.literal("Sohbet satırı " + i + ": panelin üstünde mi?"));
		});
		c.waitTicks(5);
		int[] o = c.computeOnClient(mc -> {
			int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
			return new int[] {IstatistikHud.sohbetKaydirma(w, h), h - 40 - IstatistikHud.sohbetKaydirma(w, h), AltPanel.ust(w, h)};
		});
		satir("sohbet: kaydirma " + o[0] + ", sohbet alti " + o[1] + ", panel ustu " + o[2]);
		kontrol("sohbetin alti panelin ustunde", o[1], o[1] <= o[2]);
		c.takeScreenshot("istatistik-sohbet");
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
	}

	/** Maç bitti (istemci): kutu yok, sohbet yerinde; şampiyonu bırakınca sunucu paketi yok. */
	private void macBitti() {
		c.runOnClient(mc -> {
			MacHud.durum = MacPayload.BOS;
			EsyaHud.durum = EnvanterPayload.BOS;
		});
		c.waitTicks(5);
		int kaydirma = c.computeOnClient(mc -> IstatistikHud.sohbetKaydirma(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()));
		kontrol("mac bitince sohbet yerinde", kaydirma, kaydirma == 0);
		s.runOnServer(sv -> AbilityManager.sampiyonSec(oyuncu(sv), null));
		c.waitTicks(5);
		sessiz("sampiyon birakildi");
	}

	private void sahteleriAt(MinecraftServer sv) {
		for (int id : sahteler) {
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
