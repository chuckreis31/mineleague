package com.kuzencraft.sampiyonlar.test;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Kanama;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.EtkiHud;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.Orman;
import com.kuzencraft.sampiyonlar.network.EtkiPayload;
import com.kuzencraft.sampiyonlar.stat.EtkiListesi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.IstatistikBilgisi;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * Etki toplayıcı (Ar-Ge 23 A1): {@code stat/EtkiListesi} oyuncunun güçlendirme/zayıflatmalarını toplar ve
 * {@link EtkiPayload} ile istemciye yollar. Denetler: orman gücü (süre json'dan), Tutuşturma (Ağır Yara oranı json'dan),
 * kuklada KK ve kanama yükü, rakibin etkileri yalnız görünürken (görünmezlik = sis süzgeci), değişmeyen etki yeniden
 * gönderilmez, yeni sağlayıcı tek satırla bağlanır, maç sonunda sıfırlanır, şampiyonsuz oyuncuya paket yok (sessiz mod),
 * gelen her etkinin adı ve açıklaması dilde var.
 */
@Katman(Katman.HIZLI)
public class EtkiListesiTest extends TestTabani {
	private int rakip = -1;

	@Override
	public void runTest(ClientGameTestContext context) {
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("gamerule spawn_mobs false");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));

			boolean bos = s.computeOnServer(sv -> EtkiListesi.paket(oyuncu(sv)) == null);
			kontrol("sampiyonsuz: etki paketi yok (sessiz mod)", bos ? 1 : 0, bos);

			hazirla("alev_lordu");
			degisince();
			orman();
			tutusturma();
			kukla();
			esyaZehri();
			rakip();
			saglayici();
			ceviri();
			sifirlama();
			s.runOnServer(this::rakibiAt);
		}
		bitir("Etki listesi");
		if (!hatalar.isEmpty()) throw new AssertionError("Etki listesi: " + hatalar);
	}

	private static EtkiPayload.Etki bul(List<EtkiPayload.Etki> l, String id) {
		for (EtkiPayload.Etki e : l) if (e.id().equals(id)) return e;
		return null;
	}

	/** Mavi güç: güçlendirme, toplam süre json'daki süre; istemciye gelir. */
	private void orman() {
		s.runOnServer(sv -> Orman.guclendir(oyuncu(sv), "mavi"));
		c.waitTicks(12);
		int beklenen = s.computeOnServer(sv -> (int) Math.round(LolVeri.orman().getAsJsonObject("maviGuc").get("sure").getAsDouble() * 20));
		EtkiPayload.Etki sunucu = s.computeOnServer(sv -> bul(EtkiListesi.topla(oyuncu(sv)), "orman_mavi"));
		EtkiPayload.Etki istemci = c.computeOnClient(mc -> bul(EtkiHud.durum.kendi(), "orman_mavi"));
		satir("orman: sunucu " + sunucu + " istemci " + istemci);
		kontrol("mavi guc guclendirme, toplam = json suresi", beklenen,
				sunucu != null && sunucu.guclendirme() && sunucu.toplam() == beklenen && sunucu.kalan() > 0);
		int kalan = c.computeOnClient(mc -> {
			EtkiPayload.Etki e = bul(EtkiHud.durum.kendi(), "orman_mavi");
			return e == null ? 0 : EtkiHud.kalan(e);
		});
		kontrol("mavi guc istemcide", kalan, istemci != null && kalan > 0);
	}

	/** Rakip Tutuşturma: zayıflatma, açıklamadaki oran json'daki iyileşme azaltması. */
	private void tutusturma() {
		rakipKur();
		s.runOnServer(sv -> SihirdarBuyuleri.tutusturmaUygula((ServerPlayer) sv.overworld().getEntity(rakip), oyuncu(sv)));
		c.waitTicks(12);
		JsonObject b = s.computeOnServer(sv -> SihirdarBuyuleri.buyu("tutusturma"));
		String oran = String.valueOf(Math.round(b.get("iyilesmeAzaltma").getAsDouble() * 100));
		EtkiPayload.Etki e = c.computeOnClient(mc -> bul(EtkiHud.durum.kendi(), "tutusturma"));
		satir("tutusturma: " + e + " beklenen oran " + oran);
		kontrol("tutusturma zayiflatma + Agir Yara orani json", e == null ? 0 : 1,
				e != null && !e.guclendirme() && e.kalan() > 0 && e.arg().contains(oran));
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
	}

	/** Bulgu (j): Kalkan Kıran zehri (Engerek Dişi) rakibin etki listesinde, süresi ve eşya ikonuyla; süresi bitince çıkar. */
	private void esyaZehri() {
		int k = kukla(0, 3);
		var pasif = com.kuzencraft.sampiyonlar.stat.LolVeri.esya("engerek_disi").getAsJsonArray("pasifler").get(0).getAsJsonObject();
		int sure = (int) Math.round(pasif.get("sure").getAsDouble() * 20);
		EtkiPayload.Etki once = s.computeOnServer(sv -> bul(EtkiListesi.topla(kuklaVarlik(sv, k)), "kalkan_zehri"));
		EtkiPayload.Etki zehir = s.computeOnServer(sv -> {
			com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.guncelle(oyuncu(sv), List.of("engerek_disi"));
			Hasar.ver(oyuncu(sv), kuklaVarlik(sv, k), 20.0, Hasar.Tur.FIZIKSEL, true);
			return bul(EtkiListesi.topla(kuklaVarlik(sv, k)), "kalkan_zehri");
		});
		satir("esya zehri: " + zehir);
		kontrol("(j) esya zehri vurustan once yok, vurunca rakipte zayiflatma", zehir == null ? -1 : zehir.kalan(),
				once == null && zehir != null && !zehir.guclendirme() && zehir.kalan() > 0 && zehir.kalan() <= sure);
		kontrol("(j) esya zehri esya ikonu ve adiyla, oran argumaniyla", zehir == null ? "yok" : zehir.ikon(),
				zehir != null && zehir.ikon().equals("esya:engerek_disi") && zehir.ad().equals("sampiyonlar.esya.engerek_disi")
						&& zehir.aciklama().equals("sampiyonlar.etki.kalkan_zehri.aciklama") && zehir.arg().size() == 1);
		boolean dilde = c.computeOnClient(mc -> net.minecraft.locale.Language.getInstance().has("sampiyonlar.etki.kalkan_zehri.aciklama"));
		kontrol("(j) esya zehri aciklamasi dilde", dilde ? 1 : 0, dilde);
		c.waitTicks(sure + 3);
		boolean bitti = s.computeOnServer(sv -> bul(EtkiListesi.topla(kuklaVarlik(sv, k)), "kalkan_zehri") == null);
		kontrol("(j) esya zehri suresi bitince listeden cikar", bitti ? 1 : 0, bitti);
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.guncelle(oyuncu(sv), List.of()));
		temizle();
	}

	/** İncelenen kukla: sersemletme ve kanama yükü; inceleme bırakılınca gitmez. */
	private void kukla() {
		int k = kukla(0, 3);
		s.runOnServer(sv -> {
			var kk = kuklaVarlik(sv, k);
			KitleKontrol.sersemlet(kk, 60);
			Kanama.uygula(oyuncu(sv), kk, "etki_test", 3, 5, 60, 20, 0, Hasar.Tur.FIZIKSEL, 0);
			IstatistikBilgisi.incele(oyuncu(sv), k);
		});
		c.waitTicks(12);
		EtkiPayload d = c.computeOnClient(mc -> EtkiHud.durum);
		EtkiPayload.Etki ser = bul(d.hedefEtkileri(), "kk_sersem"), kan = bul(d.hedefEtkileri(), "kanama_etki_test");
		satir("kukla: hedef " + d.hedef() + " " + d.hedefEtkileri());
		kontrol("kuklada sersemletme zayiflatma", d.hedef(), d.hedef() == k && ser != null && !ser.guclendirme() && ser.kalan() > 0);
		kontrol("kuklada kanama 3 yuk", kan == null ? -1 : kan.yuk(), kan != null && kan.yuk() == 3);
		s.runOnServer(sv -> IstatistikBilgisi.incele(oyuncu(sv), -1));
		c.waitTicks(12);
		boolean gitti = c.computeOnClient(mc -> EtkiHud.durum.hedef() < 0 && EtkiHud.durum.hedefEtkileri().isEmpty());
		kontrol("inceleme birakilinca hedef etkisi yok", gitti ? 1 : 0, gitti);
		temizle();
	}

	/** Rakibin güçlendirmesi görünürken gelir, görünmezken (sis süzgeci) gelmez. */
	private void rakip() {
		s.runOnServer(sv -> {
			ServerPlayer f = (ServerPlayer) sv.overworld().getEntity(rakip);
			Orman.guclendir(f, "kirmizi");
			IstatistikBilgisi.incele(oyuncu(sv), rakip);
		});
		c.waitTicks(12);
		EtkiPayload d = c.computeOnClient(mc -> EtkiHud.durum);
		kontrol("gorunen rakibin kirmizi gucu gelir", d.hedef(), d.hedef() == rakip && bul(d.hedefEtkileri(), "orman_kirmizi") != null);
		s.runOnServer(sv -> {
			ServerPlayer f = (ServerPlayer) sv.overworld().getEntity(rakip);
			f.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 400, 0, false, false));
			f.setInvisible(true); // sahte oyuncu tick'lemez: bayrak elle
			IstatistikBilgisi.incele(oyuncu(sv), rakip);
		});
		c.waitTicks(12);
		boolean sunucu = s.computeOnServer(sv -> {
			EtkiPayload p = EtkiListesi.paket(oyuncu(sv));
			return p.hedef() < 0 && p.hedefEtkileri().isEmpty();
		});
		EtkiPayload d2 = c.computeOnClient(mc -> EtkiHud.durum);
		kontrol("gorunmez rakibin etkisi gitmez", d2.hedefEtkileri().size(), sunucu && bul(d2.hedefEtkileri(), "orman_kirmizi") == null);
		s.runOnServer(sv -> {
			ServerPlayer f = (ServerPlayer) sv.overworld().getEntity(rakip);
			f.removeAllEffects();
			f.setInvisible(false);
			IstatistikBilgisi.incele(oyuncu(sv), -1);
		});
	}

	/**
	 * İçerik değişmezken paket yalnız tazeleme aralığında gider (kalan süre azalsa da). Oyun saatine bağlı süreli bonusla
	 * ölçülür: maç dışında maç saati ({@code Mac.oyunSuresi}) durur, ona bağlı etkinin bitişi her pakette kayar.
	 */
	private void degisince() {
		s.runOnServer(sv -> st(sv).geciciEkle("saldiriHizi", "etki_test", 0.3, 400, oyuncu(sv).level().getGameTime()));
		c.waitTicks(15);
		int once = c.computeOnClient(mc -> EtkiHud.alinan);
		c.waitTicks(30);
		int sonra = c.computeOnClient(mc -> EtkiHud.alinan);
		EtkiPayload.Etki e = c.computeOnClient(mc -> bul(EtkiHud.durum.kendi(), "g_etki_test"));
		satir("degisince: 30 tick'te " + (sonra - once) + " paket; " + e);
		kontrol("degismeyen etkiler 30 tickte en cok 1 paket", sonra - once, sonra - once <= 1);
		kontrol("sureli stat bonusu guclendirme, +30%", e == null ? 0 : 1, e != null && e.guclendirme() && e.arg().contains("30%"));
		s.runOnServer(sv -> st(sv).geciciKaldir("etki_test"));
	}

	/** Yeni sağlayıcı tek satırla bağlanır (B'nin Atlas yükü / Üs Koruması böyle bağlanacak). */
	private void saglayici() {
		s.runOnServer(sv -> EtkiListesi.saglayici("test", (e, t) -> {
			if (e instanceof ServerPlayer) t.guclendirme("test_etki", 100).yuk(2).metin("sampiyonlar.etki.guclendirme", "sampiyonlar.etki.guclendirme");
		}));
		c.waitTicks(12);
		EtkiPayload.Etki e = c.computeOnClient(mc -> bul(EtkiHud.durum.kendi(), "test_etki"));
		kontrol("yeni saglayici istemciye ulasti", e == null ? 0 : e.yuk(), e != null && e.yuk() == 2);
		s.runOnServer(sv -> EtkiListesi.saglayiciKaldir("test"));
	}

	/** Gelen her etkinin adı ve açıklaması dilde var (I18n). */
	private void ceviri() {
		List<String> eksik = c.computeOnClient(mc -> {
			List<String> l = new java.util.ArrayList<>();
			for (EtkiPayload.Etki e : EtkiHud.durum.kendi()) {
				if (!net.minecraft.locale.Language.getInstance().has(e.ad())) l.add(e.ad());
				if (!net.minecraft.locale.Language.getInstance().has(e.aciklama())) l.add(e.aciklama());
			}
			return l;
		});
		kontrol("etki adlari/aciklamalari dilde: eksik " + eksik, eksik.size(), eksik.isEmpty());
	}

	/** Maç sonu: defterde kayıt var, güçler ve toplam süre izleri silinir. */
	private void sifirlama() {
		boolean kayit = MacDurumu.kayitlar().contains("EtkiListesi");
		kontrol("MacDurumu defterinde EtkiListesi", kayit ? 1 : 0, kayit);
		s.runOnServer(sv -> MacDurumu.macSonu(sv, List.of(oyuncu(sv))));
		c.waitTicks(12);
		boolean temiz = s.computeOnServer(sv -> bul(EtkiListesi.topla(oyuncu(sv)), "orman_mavi") == null);
		boolean istemci = c.computeOnClient(mc -> bul(EtkiHud.durum.kendi(), "orman_mavi") == null);
		kontrol("mac sonu orman gucu etkisi yok (sunucu + istemci)", temiz && istemci ? 1 : 0, temiz && istemci);
	}

	private void rakipKur() {
		if (rakip >= 0) return;
		rakip = s.computeOnServer(sv -> {
			ServerLevel l = sv.overworld();
			FakePlayer f = new FakePlayer(l, new GameProfile(UUID.nameUUIDFromBytes("etki:rakip".getBytes()), "EtkiRakip")) {
				@Override
				public net.minecraft.world.scores.PlayerTeam getTeam() {
					return level().getScoreboard().getPlayersTeam(getScoreboardName());
				}
			};
			f.snapTo(3.5, -60, 4.5, 180, 0);
			var liste = sv.getPlayerList();
			liste.broadcastAll(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(f)));
			liste.getPlayers().add(f);
			liste.getPlayersByUUID().put(f.getUUID(), f);
			l.addNewPlayer(f);
			Takimlar.katil(f, Takimlar.KIRMIZI);
			AbilityManager.sampiyonSec(f, ChampionRegistry.get("golge_ustasi"));
			return f.getId();
		});
		c.waitTicks(3);
	}

	private void rakibiAt(MinecraftServer sv) {
		if (rakip >= 0 && sv.overworld().getEntity(rakip) instanceof ServerPlayer f) {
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
