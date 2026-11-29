package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Sesler;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Sesler (kullanıcı bildirimi: "üsteyken bile haritanın her yerindeki sesler duyuluyor, minyon vuruşları çok fazla").
 * İstemcide gerçekten çalınan sesler {@code SoundManager} dinleyicisiyle yakalanır (konum, duyulma mesafesi).
 * <ol>
 *   <li><b>Üs</b> (hazır Vadi haritası, botlu maç, 3. dakika dalgaları): üsteki oyuncu {@link Sesler#mesafe()}'den uzak
 *       hiçbir konumlu sesi duymaz; koridordaki minyon savaşını hiç duymaz.</li>
 *   <li><b>Minyon savaşının içinde</b>: minyon sesleri duyulur ama seyrek (ses düzeyi düşük, saniyede sınırlı).</li>
 *   <li><b>Sis</b> (düz dünya): 12 blok ötede duvarın arkasındaki (sisteki) rakip şampiyonun yetenek sesleri duyulmaz;
 *       duvar kalkınca duyulur.</li>
 * </ol>
 */
@Katman(Katman.GECE)
public class SesTest extends TestTabani {

	/** İstemcide çalınan bir ses (dinleyicinin o anki konumuyla). */
	record Calinan(String ad, double x, double y, double z, boolean konumlu, float duzey, float menzil, Vec3 dinleyen) {
		double uzaklik() {
			return dinleyen.distanceTo(new Vec3(x, y, z));
		}

		/** Doğrusal zayıflamada duyulur mu (menzil = istemcinin zayıflama mesafesi)? */
		boolean duyulur() {
			return !konumlu || uzaklik() < menzil;
		}

		Vec3 konum() {
			return new Vec3(x, y, z);
		}
	}

	private static final List<Calinan> KAYIT = new ArrayList<>();
	private static volatile boolean kayitAcik;
	private static boolean dinleyiciVar;

	private static void yaz(String s) {
		System.out.println("[SES] " + s);
	}

	protected static ServerPlayer oyuncu(MinecraftServer s) {
		for (ServerPlayer p : s.getPlayerList().getPlayers()) if (!(p instanceof Bot) && !(p instanceof FakePlayer)) return p;
		return null;
	}

	/** Minyon savaşının sesleri (Minyon: vuruş, atış, acı, ölüm). */
	private static boolean minyonSesi(String ad) {
		return ad.equals("minecraft:entity.player.attack.weak") || ad.equals("minecraft:entity.blaze.shoot")
				|| ad.equals("minecraft:item.crossbow.shoot") || ad.equals("minecraft:entity.generic.hurt")
				|| ad.equals("minecraft:entity.generic.death");
	}

	private void kayitBaslat() {
		c.runOnClient(mc -> {
			synchronized (KAYIT) {
				KAYIT.clear();
			}
			if (!dinleyiciVar) {
				dinleyiciVar = true;
				mc.getSoundManager().addListener((SoundInstance s, net.minecraft.client.sounds.WeighedSoundEvents e, float menzil) -> {
					if (!kayitAcik) return;
					Minecraft m = Minecraft.getInstance();
					if (m.player == null) return;
					boolean konumlu = !s.isRelative() && s.getAttenuation() != SoundInstance.Attenuation.NONE;
					synchronized (KAYIT) {
						KAYIT.add(new Calinan(s.getIdentifier().toString(), s.getX(), s.getY(), s.getZ(), konumlu, s.getVolume(), menzil,
								m.player.getEyePosition()));
					}
				});
			}
			kayitAcik = true;
		});
	}

	private List<Calinan> kayitBitir() {
		kayitAcik = false;
		synchronized (KAYIT) {
			return new ArrayList<>(KAYIT);
		}
	}

	/** Ad → [sayı, en yakın uzaklık, en uzak uzaklık] özeti. */
	private static String ozet(List<Calinan> l) {
		Map<String, double[]> m = new TreeMap<>();
		for (Calinan s : l) {
			double[] d = m.computeIfAbsent(s.ad().replace("minecraft:", ""), k -> new double[] {0, 1e9, 0});
			d[0]++;
			d[1] = Math.min(d[1], s.uzaklik());
			d[2] = Math.max(d[2], s.uzaklik());
		}
		StringBuilder sb = new StringBuilder();
		m.forEach((k, d) -> sb.append(String.format(java.util.Locale.ROOT, "%s×%d(%.0f-%.0f) ", k, (int) d[0], d[1], d[2])));
		return sb.toString().trim();
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		if (VadiHaritasi.var()) haritada();
		else yaz("harita paketi yok; üs/koridor bölümü atlandı");
		sisteki();
		if (!hatalar.isEmpty()) throw new AssertionError("SesTest: " + String.join("; ", hatalar));
		TumTestler.haritaGerekli(); // sisteki bölüm geçti; üs/koridor bölümü sr.bin olmadan koşmadı
	}

	// --- 1-2. Hazır haritada üs ve minyon savaşı ---------------------------------------------------------------

	private void haritada() {
		try (TestSingleplayerContext dunya = c.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			TestServerContext sv = dunya.getServer();
			sv.runCommand("vadi kur onay");
			int bekle = 0;
			while (sv.computeOnServer(s -> VadiHaritasi.kuruluyor()) && bekle < 20 * 90) {
				c.waitTicks(10);
				bekle += 10;
			}
			sv.runOnServer(s -> VadiNoktalari.unut());
			sv.runCommand("gamerule advance_time false");
			sv.runCommand("time set noon");
			sv.runCommand("execute as @p run vadi katil mavi");
			sv.runCommand("vadi bot doldur");
			c.waitTicks(20);
			sv.runOnServer(s -> com.kuzencraft.sampiyonlar.Ayarlar.get().macYasakSuresi = 0);
			String hata = sv.computeOnServer(Mac::baslat);
			kontrol("maç başladı", hata, hata == null);
			c.waitTicks(5);
			int t = 0;
			while (Mac.asama() != Mac.Asama.OYUN && t < 20 * 120) {
				c.runOnClient(mc -> mc.gui.setScreen(null));
				sv.runOnServer(s -> {
					ServerPlayer p = oyuncu(s);
					Mac.Istatistik ist = Mac.istatistik(p);
					if (ist == null || ist.kilitli) return;
					for (String id : new String[] {"kasif", "tas_dev", "gece_avcisi", "kilic_ustasi"}) {
						ModNetworking.sec(p, id);
						if (Mac.istatistik(p).kilitli) return;
					}
				});
				c.waitTicks(10);
				t += 10;
			}
			kontrol("oyun başladı", Mac.asama(), Mac.asama() == Mac.Asama.OYUN);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			sv.runCommand("effect give @p minecraft:resistance infinite 255 true");
			// 3. dakika: dalgalar hemen doğar, koridorlarda çarpışır
			sv.runOnServer(s -> Mac.oyunSuresiAyarla(20 * 60 * 3 - 40));
			c.waitTicks(20 * 25);

			// --- 1. Üs: oyuncu doğduğu yerde (çeşme) ---
			Vec3 us = sv.computeOnServer(s -> oyuncu(s).position());
			kayitBaslat();
			int savasan = 0;
			for (int i = 0; i < 15; i++) {
				c.waitTicks(20);
				savasan = Math.max(savasan, sv.computeOnServer(s -> {
					int n = 0;
					for (Minyon m : Minyonlar.canli()) if (m.hedef() instanceof Minyon) n++;
					return n;
				}));
			}
			List<Calinan> usta = kayitBitir();
			double sinir = sv.computeOnServer(s -> Sesler.mesafe());
			List<Calinan> uzak = new ArrayList<>(), minyon = new ArrayList<>();
			for (Calinan s : usta) {
				if (!s.konumlu()) continue;
				if (s.uzaklik() > sinir + 1.5 && s.duyulur()) uzak.add(s);
				if (minyonSesi(s.ad()) && s.duyulur()) minyon.add(s);
			}
			yaz("üs " + us + ": " + usta.size() + " ses; hepsi: " + ozet(usta));
			yaz("üs: " + sinir + " bloktan uzaktan duyulan: " + ozet(uzak));
			kontrol("üs: koridorlarda minyon savaşı sürüyor (hedefi minyon olan minyon)", savasan, savasan >= 4);
			kontrol("üs: " + Math.round(sinir) + " bloktan uzak konumlu ses duyulmaz", uzak.size(), uzak.isEmpty());
			kontrol("üs: minyon savaşı sesi duyulmaz", minyon.size(), minyon.isEmpty());

			// --- 2. Minyon savaşının içinde ---
			Vec3 savas = sv.computeOnServer(s -> {
				Minyon en = null;
				int enCok = -1;
				for (Minyon m : Minyonlar.canli()) {
					if (!(m.hedef() instanceof Minyon)) continue;
					int n = 0;
					for (Minyon o : Minyonlar.canli()) if (o.hedef() instanceof Minyon && o.distanceTo(m) < 8) n++;
					if (n > enCok) {
						enCok = n;
						en = m;
					}
				}
				return en == null ? null : en.position();
			});
			kontrol("savaş: çarpışan dalga bulundu", savas, savas != null);
			if (savas != null) {
				sv.runCommand(String.format(java.util.Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %.2f %.2f %.2f", savas.x, savas.y + 0.5, savas.z));
				c.waitTicks(10);
				int[] once = sv.computeOnServer(x -> new int[] {Sis.engellenenSes, Sesler.kisilanMinyonSesi});
				kayitBaslat();
				int sure = 20 * 8;
				int[] yakinMinyon = {0};
				for (int i = 0; i < sure / 20; i++) {
					c.waitTicks(20);
					yakinMinyon[0] = Math.max(yakinMinyon[0], sv.computeOnServer(s -> {
						int n = 0;
						for (Minyon m : Minyonlar.canli()) if (m.distanceTo(oyuncu(s)) < 12 && m.hedef() != null) n++;
						return n;
					}));
				}
				List<Calinan> savasta = kayitBitir();
				String ayrinti = sv.computeOnServer(x -> "sisin engellediği " + (Sis.engellenenSes - once[0]) + ", payı dolan minyon sesi "
						+ (Sesler.kisilanMinyonSesi - once[1]) + ", sis aktif " + Sis.aktif() + ", takım " + Takimlar.takimi(oyuncu(x))
						+ ", mod " + oyuncu(x).gameMode() + ", tick " + x.getTickCount());
				yaz("savaş ayrıntı: " + ayrinti);
				List<Calinan> mSes = new ArrayList<>();
				float enYuksek = 0;
				for (Calinan s : savasta) {
					if (minyonSesi(s.ad()) && s.duyulur()) {
						mSes.add(s);
						enYuksek = Math.max(enYuksek, s.duzey());
					}
				}
				double saniyede = mSes.size() / (sure / 20.0);
				double azami = sv.computeOnServer(s -> Sesler.minyonSaniyedeAzami());
				yaz("savaş: " + savasta.size() + " ses, yakında çarpışan minyon " + yakinMinyon[0] + "; " + ozet(savasta));
				kontrol("savaş: minyon sesleri duyulur", mSes.size(), yakinMinyon[0] >= 4 && mSes.size() > 0);
				kontrol(String.format(java.util.Locale.ROOT, "savaş: minyon sesi saniyede en çok %.1f", azami), saniyede, saniyede <= azami);
				kontrol("savaş: minyon sesi kısık (düzey ≤ 0.5)", enYuksek, enYuksek <= 0.5F);
			}
			sv.runOnServer(Mac::iptal);
			c.waitTicks(5);
			sv.runCommand("vadi bot temizle");
			sv.runCommand("execute as @p run vadi ayril");
		}
	}

	// --- 3. Sisteki rakibin yetenek sesi ---------------------------------------------------------------------------

	private void sisteki() {
		try (TestSingleplayerContext dunya = c.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			TestServerContext s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 180);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);
			kontrol("sis: maç başladı", Mac.asama(), Mac.asama() == Mac.Asama.OYUN);
			c.runOnClient(mc -> mc.gui.setScreen(null));

			// Oyuncu (-100, 0) kuzeye bakıyor; kırmızı şampiyon 12 blok kuzeyde; arada taş duvar
			s.runCommand("tp @p -100.5 -60 0.5 180 0");
			s.runCommand("fill -108 -60 -6 -93 -54 -6 minecraft:stone");
			Vec3 rakipYer = new Vec3(-100.5, -60, -11.5);
			int rakip = s.computeOnServer(sv -> {
				var l = sv.overworld();
				FakePlayer f = new FakePlayer(l, new GameProfile(UUID.fromString("00000000-0000-0000-0000-0000005e5001"), "SesSahte")) {
					@Override
					public net.minecraft.world.scores.PlayerTeam getTeam() {
						return level().getScoreboard().getPlayersTeam(getScoreboardName());
					}
				};
				f.snapTo(rakipYer.x, rakipYer.y, rakipYer.z, 0, 0);
				var liste = sv.getPlayerList();
				liste.broadcastAll(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(f)));
				liste.getPlayers().add(f);
				liste.getPlayersByUUID().put(f.getUUID(), f);
				l.addNewPlayer(f);
				Takimlar.katil(f, "kirmizi");
				Mac.testSatiri(f.getUUID(), "kirmizi", "SesSahte", ""); // maç kadrosuna da (takım yetmez, M1)
				AbilityManager.sampiyonSec(f, ChampionRegistry.get("gunes_muhafizi"));
				PlayerState st = AbilityManager.durum(f);
				if (st != null && st.statlar != null) Arrays.fill(st.statlar.derece, 1);
				return f.getId();
			});
			c.waitTicks(15);
			boolean sisli = !s.computeOnServer(sv -> Sis.noktaGoruyor("mavi", sv.overworld(), rakipYer.add(0, 1, 0)));
			kontrol("sis: duvarın arkasındaki rakip sisli", sisli ? 1 : 0, sisli);
			int sisteSes = yetenekSesleri(s, rakip, rakipYer);
			kontrol("sis: sisteki rakibin yetenek sesleri duyulmaz", sisteSes, sisteSes == 0);

			// Duvar kalkınca (görünür) aynı yetenekler duyulur (denetim)
			s.runCommand("fill -108 -60 -6 -93 -54 -6 minecraft:air");
			c.waitTicks(15);
			s.runOnServer(sv -> {
				PlayerState st = AbilityManager.durum((ServerPlayer) sv.overworld().getEntity(rakip));
				if (st != null) Arrays.fill(st.sayaclar, 0);
			});
			int acikSes = yetenekSesleri(s, rakip, rakipYer);
			kontrol("sis: görünen rakibin yetenek sesleri duyulur", acikSes, acikSes > 0);

			// Mesafe sınırı (sisten bağımsız: Sis.yapidan): düzeyi 3 olan ses vanilla'da 48 blok duyulurdu; 36 blok ötedeki
			// gelmez, 12 blok ötedeki gelir ama düzeyi mesafe/16'ya kısılmış (duyulma mesafesi en çok Sesler.mesafe())
			kayitBaslat();
			s.runOnServer(sv -> Sis.yapidan(() -> {
				var l = sv.overworld();
				ServerPlayer p = oyuncu(sv);
				l.playSound(null, p.getX() + 36, p.getY(), p.getZ(), net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(),
						net.minecraft.sounds.SoundSource.PLAYERS, 3F, 1F);
				l.playSound(null, p.getX() - 12, p.getY(), p.getZ(), net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(),
						net.minecraft.sounds.SoundSource.PLAYERS, 3F, 1F);
			}));
			c.waitTicks(10);
			List<Calinan> yuksek = kayitBitir();
			double sinir = s.computeOnServer(sv -> Sesler.mesafe());
			int patlama = 0, can = 0;
			float canMenzil = 0;
			for (Calinan k : yuksek) {
				if (k.ad().endsWith("entity.generic.explode") && k.duyulur()) patlama++;
				if (k.ad().endsWith("block.note_block.bell")) {
					can++;
					canMenzil = k.menzil();
				}
			}
			yaz("yüksek düzeyli sesler: " + ozet(yuksek));
			kontrol("mesafe: 36 blok ötedeki yüksek patlama duyulmaz", patlama, patlama == 0);
			kontrol("mesafe: 12 blok ötedeki yüksek ses duyulur, duyulma mesafesi <= " + Math.round(sinir), canMenzil,
					can == 1 && canMenzil <= sinir + 0.01);

			s.runOnServer(sv -> {
				ServerPlayer f = (ServerPlayer) sv.overworld().getEntity(rakip);
				AbilityManager.sampiyonSec(f, null);
				Takimlar.katil(f, null);
				Mac.testSatiri(f.getUUID(), null, null, null);
				f.level().removePlayerImmediately(f, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
				var liste = sv.getPlayerList();
				liste.getPlayers().remove(f);
				liste.getPlayersByUUID().remove(f.getUUID());
				liste.broadcastAll(new net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket(List.of(f.getUUID())));
				AbilityManager.durumuAt(f.getUUID());
				Mac.iptal(sv);
			});
			Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
			s.runCommand("execute as @p run vadi ayril");

			// Ar-Ge 9 U3: maç bitti, üst dünya artık maç dünyası değil: mesafe sınırı uygulanmaz. Az önce duyulmayan aynı
			// yüksek ses (düzey 3, vanilya menzili 48) 36 blok öteden duyulur.
			c.waitTicks(10);
			boolean macDunyasi = s.computeOnServer(sv -> Sesler.macDunyasi(sv.overworld()));
			kontrol("üst dünya, maç yok: ses kuralları kapalı", macDunyasi ? 1 : 0, !macDunyasi);
			kayitBaslat();
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				sv.overworld().playSound(null, p.getX() + 36, p.getY(), p.getZ(), net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(),
						net.minecraft.sounds.SoundSource.PLAYERS, 3F, 1F);
			});
			c.waitTicks(10);
			List<Calinan> serbest = kayitBitir();
			int uzakSes = 0;
			float uzakMenzil = 0;
			for (Calinan k : serbest) {
				if (k.ad().endsWith("entity.generic.explode") && k.duyulur()) {
					uzakSes++;
					uzakMenzil = k.menzil();
				}
			}
			yaz("üst dünya, maç yok: " + ozet(serbest));
			kontrol("üst dünya, maç yok: 36 blok ötedeki yüksek ses duyulur, duyulma mesafesi vanilya (48)", uzakMenzil,
					uzakSes == 1 && uzakMenzil > sinir + 1);
		}
	}

	/** Rakip Q ve W'yu kullanır; istemcide rakibin 4 blok çevresinden duyulan ses sayısı. */
	private int yetenekSesleri(TestServerContext s, int rakip, Vec3 yer) {
		kayitBaslat();
		s.runOnServer(sv -> {
			ServerPlayer f = (ServerPlayer) sv.overworld().getEntity(rakip);
			AbilityManager.useAbility(f, new YetenekKullanPayload(0, 0, 0));
			AbilityManager.useAbility(f, new YetenekKullanPayload(1, 0, 0));
		});
		c.waitTicks(30);
		List<Calinan> l = kayitBitir();
		int n = 0;
		for (Calinan k : l) if (k.konumlu() && k.duyulur() && k.konum().distanceTo(yer) < 4) n++;
		yaz("yetenek sesleri (rakip " + yer + "): " + ozet(l));
		return n;
	}
}
