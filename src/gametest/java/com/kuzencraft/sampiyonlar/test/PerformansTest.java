package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Ayarlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Epikler;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Totemler;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;
import java.util.zip.Deflater;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.Connection;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.world.phys.Vec3;

/**
 * Tam dolu maçın sunucu maliyeti: hazır Vadi haritasında 10 şampiyon (1 gerçek istemci + 9 {@link FakePlayer}; sahte oyuncular
 * PlayerList'te olduğu için sis, minimap, HUD gibi oyuncu başına işler 10 kişi için çalışır), 20. dakika yoğunluğu (her dalgada
 * kuşatma, iki koridorda süper minyon), bütün orman kampları, ejderha + Baron, totemler; botlar koridor minyonlarına gidip saniyede
 * bir yetenek atar.
 * <p>
 * Ölçer: sunucu tick süresi (MSPT ort/p95/maks; hedef p95 &lt; 30 ms), örnekleyici profil (sunucu iş parçacığının yığını ~1 ms'de bir
 * okunur; en dıştaki mod çerçevesi = o işi başlatan sistem) ile sistem başına ms/tick, gerçek oyuncuya saniyede giden paket ve bayt
 * (yerel bağlantıda paketler kodlanmadığı için Netty'de oyunun kendi kodlayıcısıyla ayrı iş parçacığında ölçülür; 256 baytı aşan paket
 * zlib ile sıkıştırılmış sayılır, gerçek sunucudaki gibi). Sonuç: konsol "[PERF]" + build/run/clientGameTest/performans.txt.
 * <p>
 * Harita paketi (sr.bin) yoksa atlanır. Uzun sürer (~4 dk): {@code gradlew runClientGameTest -Ptest=PerformansTest}.
 */
@Katman(Katman.GECE)
public class PerformansTest extends TestTabani {
	/** Kabul eşiği (görev: 20 TPS rahat; p95 < 30 ms). */
	private static final double P95_ESIK = 30;
	private static final int PENCERE = 400, PENCERE_SAYISI = 5;
	private static final String[] KORIDOR = {"ust", "orta", "alt", "orta", "alt"};
	private static final String MOD_PAKET = "com.kuzencraft.sampiyonlar.";
	private static final String TEST_PAKET = "com.kuzencraft.sampiyonlar.test.";

	private final List<FakePlayer> botlar = new ArrayList<>();
	private final List<String> botKoridor = new ArrayList<>();
	private final List<String> rapor = new ArrayList<>();

	// --- Tick süresi (START → END_SERVER_TICK) ---
	private static volatile boolean tickOlc;
	private static long tickBas;
	private static final List<Long> TICKLER = new ArrayList<>();
	/** Ölçülen tick'lerin sunucu tick numarası → süresi (ns): yavaş tick dökümü için. */
	private static final Map<Integer, Long> TICK_SURE = new ConcurrentHashMap<>();
	private static boolean kayitli;

	/** Fabric'in FakePlayer'ı takımda görünmez (getTeam hep null); maç takımı skor tablosundan okusun. */
	private static final class Bot extends FakePlayer {
		Bot(ServerLevel level, GameProfile profil) {
			super(level, profil);
		}

		@Override
		public net.minecraft.world.scores.PlayerTeam getTeam() {
			return level().getScoreboard().getPlayersTeam(getScoreboardName());
		}
	}

	private void yaz(String s) {
		System.out.println("[PERF] " + s);
		rapor.add(s);
	}

	/** Bekçi: test 60 sn ilerlemezse bütün iş parçacıklarının yığınını bir kez döker (takılmayı bulmak için). */
	private static volatile long ilerleme = System.nanoTime();
	private static volatile boolean bekciDur;

	private static void bekciBaslat() {
		Thread t = new Thread(() -> {
			boolean doktu = false;
			while (!bekciDur) {
				try {
					Thread.sleep(5000);
				} catch (InterruptedException e) {
					return;
				}
				if (!doktu && System.nanoTime() - ilerleme > 60_000_000_000L) {
					doktu = true;
					StringBuilder sb = new StringBuilder("[PERF] BEKCI: 60 sn ilerleme yok, yigin dokumu:\n");
					Thread.getAllStackTraces().forEach((th, y) -> {
						if (!th.getName().contains("Server thread") && !th.getName().contains("Render thread")
								&& !th.getName().contains("Test thread")) return;
						sb.append("--- ").append(th.getName()).append(' ').append(th.getState()).append('\n');
						for (StackTraceElement e : y) sb.append("    at ").append(e).append('\n');
					});
					System.out.println(sb);
				}
			}
		}, "PerformansTest-bekci");
		t.setDaemon(true);
		t.start();
	}

	@Override
	public void runTest(ClientGameTestContext c) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		TumTestler.haritaGerekli();
		if (!kayitli) {
			kayitli = true;
			ServerTickEvents.START_SERVER_TICK.register(s -> tickBas = System.nanoTime());
			ServerTickEvents.END_SERVER_TICK.register(s -> {
				if (tickOlc) {
					long d = System.nanoTime() - tickBas;
					synchronized (TICKLER) {
						TICKLER.add(d);
					}
					TICK_SURE.put(s.getTickCount(), d);
				}
			});
		}
		minimapKodlama();
		bekciDur = false;
		ilerleme = System.nanoTime();
		bekciBaslat();
		try (TestSingleplayerContext dunya = c.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			TestServerContext sv = dunya.getServer();
			sv.runCommand("gamerule advance_time false");
			sv.runCommand("vadi kur onay");
			int bekle = 0;
			while (sv.computeOnServer(s -> VadiHaritasi.kuruluyor()) && bekle < 20 * 120) {
				c.waitTicks(10);
				bekle += 10;
			}
			yaz("harita kuruldu (" + bekle + " tick)");
			sv.runCommand("effect give @p minecraft:resistance infinite 255 true");
			sv.runCommand("execute in sampiyonlar:vadi run tp " + gercekAd(sv) + " " + TestHaritasi.merkez(100) + " 0 90");
			c.waitTicks(100);
			dunya.getConnection().waitForChunksRender();
			Thread sunucu = sv.computeOnServer(MinecraftServer::getRunningThread);

			Olcum bos = olc(c, sv, sunucu, 200, null);
			yaz("A (harita yuklu, mac yok, 1 oyuncu): " + bos.ozet());

			// --- 9 sahte oyuncu: mavi 4 (+ gerçek oyuncu), kırmızı 5; maç 20. dakikadan başlar ---
			sv.runOnServer(s -> {
				ServerLevel vadi = VadiBoyutu.seviye(s);
				ServerPlayer gercek = s.getPlayerList().getPlayers().getFirst();
				Takimlar.katil(gercek, Takimlar.MAVI);
				for (int i = 0; i < 9; i++) {
					FakePlayer b = new Bot(vadi, new GameProfile(UUID.nameUUIDFromBytes(("perf" + i).getBytes()), "Perf" + i));
					b.snapTo(gercek.getX() + i, gercek.getY(), gercek.getZ(), 0, 0);
					s.getPlayerList().getPlayers().add(b);
					vadi.addNewPlayer(b);
					Takimlar.katil(b, i < 4 ? Takimlar.MAVI : Takimlar.KIRMIZI);
					botlar.add(b);
					botKoridor.add(KORIDOR[i < 4 ? i + 1 : i - 4]);
				}
				Ayarlar.get().macYasakSuresi = 0;
				System.out.println("[PERF] mac baslat: " + Mac.baslat(s));
				List<Champion> hepsi = new ArrayList<>(ChampionRegistry.all());
				ModNetworking.sec(gercek, hepsi.getFirst().id());
				for (int i = 0; i < botlar.size(); i++) ModNetworking.sec(botlar.get(i), hepsi.get((i + 1) % hepsi.size()).id());
			});
			c.waitTicks(100);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			sv.runOnServer(s -> {
				for (FakePlayer b : botlar) {
					PlayerState st = AbilityManager.durum(b);
					if (st != null && st.statlar != null) Arrays.fill(st.statlar.derece, 1);
				}
				// 20. dakika: ejderha (5:00) + Baron (20:00) + bütün kamplar + yengeçler hemen doğar, dalgalarda kuşatma
				Mac.oyunSuresiAyarla(20 * 60 * 20 - 40);
				// süper minyon: kırmızının üst inhibitörü yıkık → mavi üste süper; mavinin alt inhibitörü yıkık → kırmızı alta süper
				inhibitorYik(s, Takimlar.KIRMIZI, "ust");
				inhibitorYik(s, Takimlar.MAVI, "alt");
				// totemler: her takım koridorlara 2 gizli + 1 kontrol totemi
				ServerLevel vadi = VadiBoyutu.seviye(s);
				VadiNoktalari n = VadiNoktalari.get(s);
				String[] kor = {"ust", "orta", "alt"};
				for (int i = 0; i < 3; i++) {
					List<Vec3> yol = n.koridor(kor[i]);
					if (yol.size() < 4) continue;
					Vec3 a = zeminde(vadi, yol.get(yol.size() / 3)), b = zeminde(vadi, yol.get(yol.size() * 2 / 3));
					Totemler.olustur(vadi, a, Takimlar.MAVI, i == 1, null, i == 1 ? -1 : 20 * 90);
					Totemler.olustur(vadi, b, Takimlar.KIRMIZI, i == 1, null, i == 1 ? -1 : 20 * 90);
				}
			});
			sv.runCommand("execute in sampiyonlar:vadi run tp " + gercekAd(sv) + " " + TestHaritasi.merkez(100) + " 0 90");
			for (int t = 0; t < 20 * 25; t += 5) { // dalgalar koridora yayılsın
				final int tick = t;
				sv.runOnServer(s -> botlariOynat(tick));
				c.waitTicks(5);
				ilerleme = System.nanoTime();
			}
			yaz("asama " + Mac.asama() + ", katilimci " + sv.computeOnServer(s -> Mac.katilimcilar(s).size()) + ", ejder "
					+ (Epikler.ejder() != null) + ", baron " + (Epikler.baron() != null) + ", super minyon dalgada: "
					+ sv.computeOnServer(s -> Yapilar.superMinyon(Takimlar.MAVI, "ust") + Yapilar.superMinyon(Takimlar.KIRMIZI, "alt")));

			// --- B: tam maç, profil açık ---
			Olcum mac = olc(c, sv, sunucu, PENCERE * PENCERE_SAYISI, this::botlariOynat);
			yaz("B (10 oyunculu mac, 20. dk, " + PENCERE * PENCERE_SAYISI / 20 + " sn): " + mac.ozet());
			yaz(sv.computeOnServer(PerformansTest::varliklar));
			mac.profilYaz(this::yaz);

			// --- Ağ: gerçek oyuncuya giden paketler (kodlama Netty iş parçacığında; MSPT'ye girmez) ---
			Ag ag = sv.computeOnServer(s -> Ag.tak(s, s.getPlayerList().getPlayers().getFirst()));
			for (int t = 0; t < 400; t += 5) {
				final int tick = t;
				sv.runOnServer(s -> botlariOynat(tick));
				c.waitTicks(5);
				ilerleme = System.nanoTime();
			}
			sv.runOnServer(s -> ag.cikar());
			ag.yaz(this::yaz, 400);

			// --- D: aynı maç + yoğun yerleşik birim (Parti 19: taret / bitki; her botun önünde 4, kendi hedefini seçip vurur) ---
			int birim = sv.computeOnServer(s -> {
				ServerLevel vadi = VadiBoyutu.seviye(s);
				int n = 0;
				for (FakePlayer b : botlar) {
					if (!b.isAlive()) continue;
					for (int k = 0; k < 4; k++) {
						var t = new com.kuzencraft.sampiyonlar.champion.YerlesikBirim.Tanim("perf_birim").omur(20 * 120).menzil(550).saldiriHizi(1.75)
								.hasar(20, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU).can(500).gorus(650);
						if (com.kuzencraft.sampiyonlar.champion.YerlesikBirim.kur(b, zeminde(vadi, b.position().add(k - 1.5, 0, 1.5)), t) != null) n++;
					}
				}
				return n;
			});
			int arama0 = com.kuzencraft.sampiyonlar.champion.YerlesikBirim.hedefAramasi;
			Olcum birimli = olc(c, sv, sunucu, PENCERE * 2, this::botlariOynat);
			yaz("D (B + " + birim + " yerlesik birim, " + PENCERE * 2 / 20 + " sn): " + birimli.ozet() + ", hedef aramasi "
					+ (com.kuzencraft.sampiyonlar.champion.YerlesikBirim.hedefAramasi - arama0));
			birimli.profilYaz(this::yaz);
			sv.runOnServer(s -> com.kuzencraft.sampiyonlar.champion.YerlesikBirim.hepsiniTemizle());
			c.waitTicks(10);

			// --- C: aynı maç, sahte oyuncular oyuncu listesinden çıkınca (oyuncu başına maliyet farkı) ---
			sv.runOnServer(s -> s.getPlayerList().getPlayers().removeAll(botlar));
			c.waitTicks(40);
			Olcum tek = olc(c, sv, sunucu, 200, null);
			yaz("C (ayni mac, botlar oyuncu listesinden cikti): " + tek.ozet());

			sv.runOnServer(s -> {
				s.getPlayerList().getPlayers().addAll(botlar);
				Mac.iptal(s);
				s.getPlayerList().getPlayers().removeAll(botlar);
				for (FakePlayer b : botlar) b.discard();
			});
			c.waitTicks(20);

			kontrol("10 oyunculu mac p95 MSPT < " + P95_ESIK + " ms", mac.p95, mac.p95 < P95_ESIK);
			kontrol("10 oyunculu mac + " + birim + " yerlesik birim p95 MSPT < " + P95_ESIK + " ms", birimli.p95, birimli.p95 < P95_ESIK);
		}
		try {
			Path dosya = Path.of("performans.txt").toAbsolutePath();
			Files.write(dosya, rapor, StandardCharsets.UTF_8);
			System.out.println("[PERF] rapor: " + dosya);
		} catch (IOException e) {
			System.out.println("[PERF] rapor yazilamadi: " + e);
		}
		bekciDur = true;
		if (!hatalar.isEmpty()) throw new AssertionError("Performans testi başarısız: " + hatalar);
	}

	/** Sıkı minimap tel biçimi: kodla-çöz aynı birimleri verir (konum 1/8 blok hassasiyetle). */
	private void minimapKodlama() {
		var MP = com.kuzencraft.sampiyonlar.network.MinimapPayload.class;
		List<com.kuzencraft.sampiyonlar.network.MinimapPayload.Birim> l = List.of(
				new com.kuzencraft.sampiyonlar.network.MinimapPayload.Birim((byte) 0, (byte) 1, 12345, 87.5f, -52.25f, "kasif", (byte) 77, (short) -3, "orman"),
				new com.kuzencraft.sampiyonlar.network.MinimapPayload.Birim((byte) 1, (byte) 0, 7, -1000.125f, 4000.875f, "", (byte) 100, (short) -1, ""),
				new com.kuzencraft.sampiyonlar.network.MinimapPayload.Birim((byte) 5, (byte) 1, 300000, 1.0f, 2.0f, "kontrol", (byte) 5, (short) -1, ""),
				new com.kuzencraft.sampiyonlar.network.MinimapPayload.Birim((byte) 4, (byte) 0, 2, 228.375f, 209.5f, "", (byte) 0, (short) -1, ""));
		var p = new com.kuzencraft.sampiyonlar.network.MinimapPayload((byte) 1, l);
		ByteBuf b = Unpooled.buffer();
		com.kuzencraft.sampiyonlar.network.MinimapPayload.CODEC.encode(b, p);
		int boy = b.readableBytes();
		var geri = com.kuzencraft.sampiyonlar.network.MinimapPayload.CODEC.decode(b);
		b.release();
		kontrol("minimap kodla-coz ayni (" + boy + " bayt, " + MP.getSimpleName() + ")", boy, geri.equals(p));
	}

	protected void kontrol(String ad, double olcum, boolean tamam) {
		TumTestler.olcum(tamam);
		yaz(ad + ": " + String.format(Locale.ROOT, "%.2f", olcum) + " -> " + (tamam ? "TAMAM" : "HATA"));
		if (!tamam) hatalar.add(ad + " = " + olcum);
	}

	/** Koridor noktasının y'si NaN'dır (arazi yüksekliği yürürken bulunur): totemi zemine koy. */
	private static Vec3 zeminde(ServerLevel level, Vec3 p) {
		int y = VadiNoktalari.yukseklik(level, net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				(int) Math.floor(p.x), (int) Math.floor(p.z));
		return new Vec3(p.x, y, p.z);
	}

	private static void inhibitorYik(MinecraftServer s, String takim, String koridor) {
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (y.isAlive() && y.takim().equals(takim) && y.tur().id.equals("inhibitor") && koridor.equals(y.koridor)) {
				y.kill(VadiNoktalari.seviye(s));
				return;
			}
		}
		System.out.println("[PERF] inhibitor bulunamadi: " + takim + " " + koridor);
	}

	/** Botlar: koridorlarındaki en yakın rakip minyona 4 blok yaklaşır, ona döner, saniyede bir yetenek atar. */
	private void botlariOynat(int tick) {
		List<Minyon> minyonlar = Minyonlar.canli();
		for (int i = 0; i < botlar.size(); i++) {
			FakePlayer b = botlar.get(i);
			if (!b.isAlive()) continue;
			String takim = Takimlar.takimi(b);
			Minyon hedef = null;
			double en = Double.MAX_VALUE;
			for (Minyon m : minyonlar) {
				if (m.takim().equals(takim) || !m.koridor.equals(botKoridor.get(i))) continue;
				double d = m.distanceToSqr(b);
				if (d < en) {
					en = d;
					hedef = m;
				}
			}
			if (hedef == null) continue;
			double dx = b.getX() - hedef.getX(), dz = b.getZ() - hedef.getZ();
			double uz = Math.max(0.01, Math.hypot(dx, dz));
			if (uz > 4) {
				double adim = Math.min(uz - 4, 1.8); // 5 tickte ~1.8 blok ≈ LoL hareket hızı
				b.setPos(b.getX() - dx / uz * adim, hedef.getY(), b.getZ() - dz / uz * adim);
				b.level().getChunkSource().move(b); // gerçek oyuncu gibi çevresindeki chunk'ları yüklesin
			}
			float yaw = (float) Math.toDegrees(Math.atan2(dx, -dz));
			b.setYRot(yaw);
			b.setYHeadRot(yaw);
			b.setXRot(0);
			if (tick % 20 == (i * 5) % 20) AbilityManager.useAbility(b, new YetenekKullanPayload((tick / 20 + i) % 4, 0, 0));
		}
	}

	private static String varliklar(MinecraftServer s) {
		ServerLevel vadi = VadiBoyutu.seviye(s);
		Map<String, Integer> say = new HashMap<>();
		int top = 0;
		for (var e : vadi.getAllEntities()) {
			top++;
			say.merge(e.getClass().getSimpleName(), 1, Integer::sum);
		}
		StringBuilder sb = new StringBuilder("varliklar: toplam " + top + " (minyon " + Minyonlar.canli().size() + ", totem "
				+ Totemler.canli().size() + ")");
		say.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(12)
				.forEach(e -> sb.append(", ").append(e.getKey()).append(' ').append(e.getValue()));
		return sb.toString();
	}

	// --- Ölçüm penceresi: tick süreleri + örnekleyici profil ---

	private interface Oynat {
		void oynat(int tick);
	}

	private Olcum olc(ClientGameTestContext c, TestServerContext sv, Thread sunucu, int tick, Oynat oynat) {
		synchronized (TICKLER) {
			TICKLER.clear();
		}
		TICK_SURE.clear();
		MinecraftServer server = sv.computeOnServer(s -> s);
		Profil p = new Profil(sunucu, server);
		tickOlc = true;
		p.start();
		for (int t = 0; t < tick; t += 5) {
			if (oynat != null) {
				final int tt = t;
				sv.runOnServer(s -> oynat.oynat(tt));
			}
			c.waitTicks(5);
			ilerleme = System.nanoTime();
		}
		tickOlc = false;
		p.dur = true;
		try {
			p.join();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		long[] t;
		synchronized (TICKLER) {
			t = TICKLER.stream().mapToLong(Long::longValue).toArray();
		}
		return new Olcum(t, p);
	}

	private static final class Olcum {
		final double ort, p95, maks;
		final int adet;
		final Profil profil;

		Olcum(long[] t, Profil profil) {
			Arrays.sort(t);
			this.adet = t.length;
			this.ort = t.length == 0 ? 0 : Arrays.stream(t).average().orElse(0) / 1e6;
			this.p95 = t.length == 0 ? 0 : t[Math.min(t.length - 1, (int) (t.length * 0.95))] / 1e6;
			this.maks = t.length == 0 ? 0 : t[t.length - 1] / 1e6;
			this.profil = profil;
		}

		String ozet() {
			return String.format(Locale.ROOT, "MSPT ort %.2f ms, p95 %.2f ms, maks %.2f ms (%d tick)", ort, p95, maks, adet);
		}

		/** Sistem başına ms/tick: örnek payı × ortalama tick süresi. */
		void profilYaz(java.util.function.Consumer<String> yaz) {
			long top = profil.tickte.sum();
			if (top == 0) return;
			yaz.accept(String.format(Locale.ROOT, "profil: %d ornek (tick icinde), ms/tick = pay x %.2f ms", top, ort));
			yaz.accept("-- sistem (en distaki mod cercevesi; mod disi = vanilya bolumu) --");
			tablo(yaz, profil.sistem, top, 30);
			yaz.accept("-- sicak nokta (en icteki mod metodu) --");
			tablo(yaz, profil.sicak, top, 25);
			yaz.accept("-- sistem > sicak nokta --");
			tablo(yaz, profil.cift, top, 25);
			yaz.accept("-- yol bulma (PathFinder) kimden --");
			tablo(yaz, profil.yolBulma, top, 10);
			yaz.accept("-- en yavas 6 tick (ornekler: sistem > sicak nokta) --");
			TICK_SURE.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue(), a.getValue())).limit(6).forEach(e -> {
				Map<String, Integer> o = profil.tickOrnek.getOrDefault(e.getKey(), Map.of());
				StringBuilder sb = new StringBuilder(String.format(Locale.ROOT, "  tick %d: %.1f ms ->", e.getKey(), e.getValue() / 1e6));
				o.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(4)
						.forEach(x -> sb.append(' ').append(x.getValue()).append("x ").append(x.getKey()).append(';'));
				yaz.accept(sb.toString());
			});
		}

		private void tablo(java.util.function.Consumer<String> yaz, Map<String, LongAdder> m, long top, int sinir) {
			m.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue().sum(), a.getValue().sum())).limit(sinir).forEach(e -> {
				double pay = e.getValue().sum() / (double) top;
				yaz.accept(String.format(Locale.ROOT, "  %6.2f ms  %5.1f%%  %s", pay * ort, pay * 100, e.getKey()));
			});
		}
	}

	/** Sunucu iş parçacığının yığınını ~1 ms'de bir okur; tickServer içindeki örnekleri sisteme göre sayar. */
	private static final class Profil extends Thread {
		final Thread hedef;
		volatile boolean dur;
		final LongAdder tickte = new LongAdder();
		final Map<String, LongAdder> sistem = new ConcurrentHashMap<>(), sicak = new ConcurrentHashMap<>(),
				yolBulma = new ConcurrentHashMap<>(), cift = new ConcurrentHashMap<>();

		final MinecraftServer server;
		/** Sunucu tick numarası → o tick'teki örnekler ("sistem > sıcak nokta" → sayı). */
		final Map<Integer, Map<String, Integer>> tickOrnek = new ConcurrentHashMap<>();

		Profil(Thread hedef, MinecraftServer server) {
			super("PerformansTest-profil");
			this.hedef = hedef;
			this.server = server;
			setDaemon(true);
		}

		@Override
		public void run() {
			while (!dur) {
				StackTraceElement[] y = hedef.getStackTrace();
				ornek(y);
				try {
					Thread.sleep(1);
				} catch (InterruptedException e) {
					return;
				}
			}
		}

		private void ornek(StackTraceElement[] y) {
			boolean tickte = false;
			for (StackTraceElement e : y) {
				if (e.getMethodName().equals("tickServer") && e.getClassName().endsWith("MinecraftServer")) {
					tickte = true;
					break;
				}
			}
			if (!tickte) return;
			this.tickte.increment();
			String dis = null, ic = null;
			for (StackTraceElement e : y) { // y[0] en içteki
				String k = e.getClassName();
				if (k.startsWith(MOD_PAKET) && !k.startsWith(TEST_PAKET)) {
					String ad = kisa(k) + "." + e.getMethodName();
					if (ic == null) ic = ad;
					dis = kisa(k).split("\\$")[0];
				} else if (k.contains("$Mixin") || e.getMethodName().contains("$sampiyonlar$")) {
					String ad = "mixin " + kisa(k) + "." + e.getMethodName();
					if (ic == null) ic = ad;
					dis = "mixin " + kisa(k);
				}
			}
			if (dis == null) dis = "[vanilya] " + vanilya(y);
			if (ic == null) ic = "[vanilya] " + (y.length > 0 ? kisa(y[0].getClassName()) + "." + y[0].getMethodName() : "?");
			sistem.computeIfAbsent(dis, a -> new LongAdder()).increment();
			sicak.computeIfAbsent(ic, a -> new LongAdder()).increment();
			cift.computeIfAbsent(dis + " > " + ic, a -> new LongAdder()).increment();
			for (StackTraceElement e : y) {
				if (e.getClassName().endsWith(".PathFinder")) {
					yolBulma.computeIfAbsent(dis, a -> new LongAdder()).increment();
					break;
				}
			}
			// tickServer sonunda getTickCount artmış olur: END olayındaki numara = bu örneğin tick'i + 1
			tickOrnek.computeIfAbsent(server.getTickCount() + 1, a -> new ConcurrentHashMap<>()).merge(dis + " > " + ic, 1, Integer::sum);
		}

		private static String kisa(String sinif) {
			return sinif.substring(sinif.lastIndexOf('.') + 1);
		}

		/** Mod dışı örneğin vanilya bölümü (en dıştan içe ilk tanınan aşama). */
		private static String vanilya(StackTraceElement[] y) {
			String bolum = "diger";
			for (int i = y.length - 1; i >= 0; i--) {
				String k = y[i].getClassName(), m = y[i].getMethodName();
				if (k.endsWith("ServerConnectionListener") || k.endsWith("ServerGamePacketListenerImpl")) bolum = "ag/paket isleme";
				else if (k.endsWith("ChunkMap$TrackedEntity") || k.endsWith("ServerEntity")) return "varlik takibi (paket)";
				else if (k.endsWith("ServerChunkCache") || k.endsWith("ChunkMap")) bolum = "chunk";
				else if (m.equals("tickNonPassenger") || m.equals("tickPassenger")) bolum = "varlik tick";
				else if (k.contains("PathNavigation") || k.contains("PathFinder")) return "yol bulma";
				else if (k.endsWith("ServerLevel") && m.equals("tick")) bolum = bolum.equals("diger") ? "dunya tick" : bolum;
				else if (k.endsWith("ServerScoreboard") || k.endsWith("PlayerList")) bolum = "oyuncu listesi/skor";
				else if (k.endsWith("ServerPlayer") && m.equals("doTick")) bolum = "oyuncu tick";
			}
			return bolum;
		}
	}

	/** Gerçek oyuncunun sunucu tarafı kanalına takılan sayaç: paket sayısı, kodlanmış ve sıkıştırılmış bayt (türe göre). */
	private static final class Ag extends ChannelOutboundHandlerAdapter {
		final Channel kanal;
		final ProtocolInfo<ClientGamePacketListener> protokol;
		final Map<String, long[]> tur = new ConcurrentHashMap<>(); // ad -> {adet, ham bayt, sıkışmış bayt}
		final AtomicLong hata = new AtomicLong();
		final Deflater zlib = new Deflater();
		final byte[] tampon = new byte[1 << 16];

		Ag(Channel kanal, MinecraftServer s) {
			this.kanal = kanal;
			this.protokol = GameProtocols.CLIENTBOUND_TEMPLATE.bind(RegistryFriendlyByteBuf.decorator(s.registryAccess()));
		}

		static Ag tak(MinecraftServer s, ServerPlayer p) {
			try {
				var f1 = ServerCommonPacketListenerImpl.class.getDeclaredField("connection");
				f1.setAccessible(true);
				Connection baglanti = (Connection) f1.get(p.connection);
				var f2 = Connection.class.getDeclaredField("channel");
				f2.setAccessible(true);
				Channel kanal = (Channel) f2.get(baglanti);
				Ag ag = new Ag(kanal, s);
				kanal.pipeline().addLast("perf_sayac", ag); // giden yazılar kuyruktan başa: ilk bu görür
				return ag;
			} catch (ReflectiveOperationException e) {
				throw new RuntimeException(e);
			}
		}

		void cikar() {
			kanal.eventLoop().execute(() -> kanal.pipeline().remove(this));
		}

		@Override
		public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
			if (msg instanceof Packet<?> p) say(p);
			super.write(ctx, msg, promise);
		}

		@SuppressWarnings("unchecked")
		private void say(Packet<?> p) {
			if (p instanceof BundlePacket<?> b) {
				for (Packet<?> alt : b.subPackets()) say(alt);
				return;
			}
			String ad = p instanceof ClientboundCustomPayloadPacket cp ? "payload " + cp.payload().type().id().getPath()
					: p instanceof net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket lp
							? "parcacik " + net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(lp.particle().getType()).getPath()
							: p.getClass().getSimpleName();
			long ham = 0, sikisik = 0;
			ByteBuf buf = Unpooled.buffer();
			try {
				protokol.codec().encode(buf, (Packet<? super ClientGamePacketListener>) p);
				ham = buf.readableBytes();
				sikisik = ham;
				if (ham >= 256) { // sunucu varsayılanı network-compression-threshold=256
					byte[] veri = new byte[(int) ham];
					buf.getBytes(0, veri);
					zlib.reset();
					zlib.setInput(veri);
					zlib.finish();
					long n = 0;
					while (!zlib.finished()) n += zlib.deflate(tampon);
					sikisik = n;
				}
				sikisik += uzunlukBasligi(sikisik) + 1; // paket uzunluğu + "sıkıştırılmamış boy" alanı
			} catch (Throwable e) {
				hata.incrementAndGet();
			} finally {
				buf.release();
			}
			long[] s = tur.computeIfAbsent(ad, a -> new long[3]);
			synchronized (s) {
				s[0]++;
				s[1] += ham;
				s[2] += sikisik;
			}
		}

		private static int uzunlukBasligi(long n) {
			int b = 1;
			while ((n >>>= 7) != 0) b++;
			return b;
		}

		void yaz(java.util.function.Consumer<String> yaz, int tick) {
			double sn = tick / 20.0;
			long adet = 0, ham = 0, sik = 0;
			for (long[] s : tur.values()) {
				adet += s[0];
				ham += s[1];
				sik += s[2];
			}
			yaz.accept(String.format(Locale.ROOT, "ag (gercek oyuncu, %.0f sn): %.0f paket/sn, %.1f KB/sn ham, %.1f KB/sn sikistirilmis"
					+ " (kodlanamayan %d)", sn, adet / sn, ham / sn / 1024, sik / sn / 1024, hata.get()));
			tur.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue()[2], a.getValue()[2])).limit(25).forEach(e -> {
				long[] s = e.getValue();
				yaz.accept(String.format(Locale.ROOT, "  %7.1f paket/sn  %7.2f KB/sn (ham %7.2f)  %s", s[0] / sn, s[2] / sn / 1024,
						s[1] / sn / 1024, e.getKey()));
			});
		}
	}
}
