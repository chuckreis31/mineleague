package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.EsyaHud;
import com.kuzencraft.sampiyonlar.client.IstatistikHud;
import com.kuzencraft.sampiyonlar.client.MacHud;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.client.StatHud;
import com.kuzencraft.sampiyonlar.client.TabEkrani;
import com.kuzencraft.sampiyonlar.network.EnvanterPayload;
import com.kuzencraft.sampiyonlar.network.IstatistikPayload;
import com.kuzencraft.sampiyonlar.network.MacPayload;
import com.kuzencraft.sampiyonlar.network.TabloPayload;
import com.kuzencraft.sampiyonlar.stat.IstatistikBilgisi;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.level.ServerPlayer;

/**
 * İstatistikler (Ar-Ge 23 A8): can/kaynak çubuğunun ucundaki saniyelik yenilenme sunucudaki {@code Statlar} ile aynı;
 * {@code C} genişletilmiş panelin değerleri hasar hesabının okuduğu bonuslardan (ölümcüllük, zırh delme... eklenince güncel);
 * tuş paneli açar/kapar (yalnız maçta); her satırın adı dilde var; hedef kutusunda incelenen şampiyonun eşyaları Tab
 * tablosundan (rakibinki son görüldüğü hâliyle). Görüntüler "istatistik-genis", "istatistik-hedef-esya".
 */
@Katman(Katman.HIZLI)
public class IstatistikGenisTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("gamerule spawn_mobs false");
			c.getInput().resizeWindow(1920, 1080);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			hazirla("alev_lordu");
			macta();
			c.waitTicks(12);

			// Yenilenme (saniyelik ×10) = Statlar'ın 5 sn'lik değeri / 5
			int[] yen = s.computeOnServer(sv -> new int[] {(int) Math.round(st(sv).canYenileme() / 5 * 10),
					(int) Math.round(st(sv).manaYenileme() / 5 * 10)});
			int[] gelen = c.computeOnClient(mc -> new int[] {SampiyonlarClient.stat.canYenilenme(), SampiyonlarClient.stat.kaynakYenilenme()});
			satir("yenilenme: sunucu " + yen[0] + "/" + yen[1] + " istemci " + gelen[0] + "/" + gelen[1] + " -> " + StatHud.yenilenmeYazisi(gelen[0]));
			kontrol("can ve mana yenilenmesi = Statlar", gelen[0], gelen[0] == yen[0] && gelen[1] == yen[1] && gelen[0] > 0);

			// Genişletilmiş değerler: bonus eklenince istemcide güncel
			s.runOnServer(sv -> {
				st(sv).kaliciAyarla("olumculluk", "test_genis", 12);
				st(sv).kaliciAyarla("yuzdeZirhDelme", "test_genis", 0.18);
				st(sv).kaliciAyarla("tumCanCalma", "test_genis", 0.08);
			});
			c.waitTicks(12);
			List<Integer> sunucu = s.computeOnServer(sv -> IstatistikBilgisi.ekDegerler(st(sv)));
			List<Integer> ek = c.computeOnClient(mc -> IstatistikHud.durum.ek());
			satir("genis: sunucu " + sunucu + " istemci " + ek);
			kontrol("genis panel degerleri = sunucu", ek.size(), ek.equals(sunucu) && ek.get(0) == 12 && ek.get(1) == 180 && ek.get(5) == 80);
			String yazi = c.computeOnClient(mc -> IstatistikHud.ekYazi(1, 180));
			kontrol("zirh delme yazisi %18 (" + yazi + ")", 1, yazi.contains("18") && yazi.contains("%"));
			List<String> eksik = c.computeOnClient(mc -> {
				List<String> l = new java.util.ArrayList<>();
				for (String a : IstatistikPayload.EK_ADLARI) {
					if (!net.minecraft.locale.Language.getInstance().has("sampiyonlar.istatistik.ek." + a)) l.add(a);
				}
				if (!net.minecraft.locale.Language.getInstance().has("key.sampiyonlar.istatistik_paneli")) l.add("tus");
				return l;
			});
			kontrol("genis panel satirlari dilde: eksik " + eksik, eksik.size(), eksik.isEmpty());

			// C tuşu: maçta açar/kapar
			boolean once = c.computeOnClient(mc -> IstatistikHud.genis);
			c.getInput().pressKey(o -> IstatistikHud.TUS);
			c.waitTicks(3);
			boolean acik = c.computeOnClient(mc -> IstatistikHud.genis);
			kontrol("C paneli acti", acik ? 1 : 0, acik != once);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot("istatistik-genis");
			c.getInput().pressKey(o -> IstatistikHud.TUS);
			c.waitTicks(3);
			boolean kapali = c.computeOnClient(mc -> IstatistikHud.genis);
			kontrol("C paneli kapadi", kapali ? 1 : 0, kapali == once);

			// Bulgu (j): C'ye taşınmış vanilya "basınca çalışan" tuşu (eşya atma) panel görünürken yutulur, panel yine açılır
			int yutulanOnce = c.computeOnClient(mc -> {
				mc.options.keyDrop.setKey(IstatistikHud.TUS.getDefaultKey());
				net.minecraft.client.KeyMapping.resetMapping();
				return SampiyonlarClient.yutulanVanilya;
			});
			c.getInput().pressKey(o -> IstatistikHud.TUS);
			c.waitTicks(3);
			boolean yineAcik = c.computeOnClient(mc -> IstatistikHud.genis);
			int yutulanSonra = c.computeOnClient(mc -> {
				mc.options.keyDrop.setKey(mc.options.keyDrop.getDefaultKey());
				net.minecraft.client.KeyMapping.resetMapping();
				return SampiyonlarClient.yutulanVanilya;
			});
			kontrol("(j) C'deki vanilya tusu yutuldu (+" + (yutulanSonra - yutulanOnce) + "), panel acildi", yutulanSonra - yutulanOnce,
					yutulanSonra > yutulanOnce && yineAcik != kapali);
			c.getInput().pressKey(o -> IstatistikHud.TUS);
			c.waitTicks(3);

			hedefEsyalari();
			s.runOnServer(sv -> {
				st(sv).kaliciAyarla("olumculluk", "test_genis", 0);
				st(sv).kaliciAyarla("yuzdeZirhDelme", "test_genis", 0);
				st(sv).kaliciAyarla("tumCanCalma", "test_genis", 0);
				Takimlar.katil(oyuncu(sv), null);
			});
		}
		bitir("Istatistik genis");
		if (!hatalar.isEmpty()) throw new AssertionError("İstatistik geniş: " + hatalar);
	}

	/** Hedef kutusu: incelenen rakip şampiyonun eşyaları Tab tablosundaki satırından; sayısal can. */
	private void hedefEsyalari() {
		int rakip = s.computeOnServer(sv -> {
			var l = sv.overworld();
			FakePlayer f = new FakePlayer(l, new GameProfile(UUID.nameUUIDFromBytes("genis:rakip".getBytes()), "GenisRakip")) {
				@Override
				public net.minecraft.world.scores.PlayerTeam getTeam() {
					return level().getScoreboard().getPlayersTeam(getScoreboardName());
				}
			};
			f.snapTo(0.5, -60, 4.5, 180, 0);
			var liste = sv.getPlayerList();
			liste.broadcastAll(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(f)));
			liste.getPlayers().add(f);
			liste.getPlayersByUUID().put(f.getUUID(), f);
			l.addNewPlayer(f);
			Takimlar.katil(f, Takimlar.KIRMIZI);
			AbilityManager.sampiyonSec(f, ChampionRegistry.get("golge_ustasi"));
			return f.getId();
		});
		// Sunucunun Tab tablosu (rakip satırı son görüldüğü hâliyle) yerine istemciye aynı biçimde bir satır
		List<String> esyalar = List.of("acemi_kilici", "", "", "", "", "", "");
		c.runOnClient(mc -> TabEkrani.tablo = new TabloPayload(List.of(new TabloPayload.Satir("GenisRakip", 1, "golge_ustasi", 5, 0, 0, 0,
				10, -1, 0, -1, esyalar, "", 0, "", ""))));
		s.runCommand("tp @p 0.5 -60 0.5 0 8");
		c.waitTicks(15);
		s.runOnServer(sv -> IstatistikBilgisi.incele(oyuncu(sv), rakip));
		c.waitTicks(10);
		List<String> es = c.computeOnClient(mc -> IstatistikHud.esyalari(mc.level.getEntity(rakip)));
		int secili = c.computeOnClient(mc -> IstatistikHud.secili());
		satir("hedef esyalari: " + es + " secili " + secili + " rakip " + rakip);
		kontrol("hedef kutusunda rakibin Tab satirindaki esya", es.size(), es.equals(List.of("acemi_kilici")));
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot("istatistik-hedef-esya");
		s.runOnServer(sv -> {
			if (sv.overworld().getEntity(rakip) instanceof ServerPlayer f) {
				AbilityManager.sampiyonSec(f, null);
				Takimlar.katil(f, null);
				f.level().removePlayerImmediately(f, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
				var liste = sv.getPlayerList();
				liste.getPlayers().remove(f);
				liste.getPlayersByUUID().remove(f.getUUID());
				liste.broadcastAll(new net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket(List.of(f.getUUID())));
				AbilityManager.durumuAt(f.getUUID());
			}
		});
		c.runOnClient(mc -> TabEkrani.tablo = TabloPayload.BOS);
	}

	private void macta() {
		c.runOnClient(mc -> {
			MacHud.durum = new MacPayload(com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN.ordinal(), 0, 600, 0, 0, 0, 0, 0, 0, 0, 0, -1, 100, 100);
			EsyaHud.durum = new EnvanterPayload(true, 500, List.of(), List.of(), false, "", 0, 0, List.of(), List.of(), false,
					EnvanterPayload.Yavru.YOK, "");
		});
	}
}
