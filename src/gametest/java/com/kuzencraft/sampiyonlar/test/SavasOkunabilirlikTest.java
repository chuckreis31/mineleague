package com.kuzencraft.sampiyonlar.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru;
import com.kuzencraft.sampiyonlar.client.efekt.KatmanAnahtari;
import com.kuzencraft.sampiyonlar.mac.AramSecimi;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.BotZeka;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.impl.client.gametest.util.WindowHooks;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Savaş okunabilirliği ölçü sahnesi (Ar-Ge 27 aşama 0, teşhis altyapısı): ARAM köprüsünün ortasında 5'e 5 kalabalık savaş;
 * her koşuda aynı adla kareler ve ölçüm dosyası üretir. Sonraki düzeltme oturumları "öncesi / sonrası" kare çiftini bununla
 * alır ({@code python araclar/savas_olcum.py --karsilastir <önceki>}). Görünen davranışı değiştirmez; katman anahtarları
 * ve sayaçlar ({@code client/efekt/KatmanAnahtari}) yalnız buradan açılır.
 *
 * <p><b>Koşu:</b> {@code .\gradlew.bat runClientGameTest -Ptest=SavasOkunabilirlikTest} (yalnız adla; katman {@code @elle}).
 * Seçim: {@code -Psavas=yakin,serbest} (kadro adları ve/veya {@code serbest}; yoksa hepsi). Çıktı
 * {@code build/run/clientGameTest/savas-okunabilirlik/}: {@code <kadro>/<an>_<kamera>[_<katman>].png}, {@code olcum.json},
 * {@code olcum.txt}; pencere 1706×960, GUI ölçeği 2, FOV 90: kullanıcının oyun ayarıyla (2560×1440 tam ekran, GUI 3, FOV 90;
 * 12.12.2026) aynı oran, piksel sayısı yarısından az.
 *
 * <p><b>Sahne:</b> test oyuncusu mavide (kadronun ilk şampiyonu), 4 mavi + 5 kırmızı bot, iki takımdan birer minyon dalgası
 * (3 yakın + 3 büyücü). Herkes seviye 18, yetenekler en üst derecede, eşyasız. İki kip:
 * <ul>
 *   <li><b>sahneli</b> ({@link #KADROLAR}, her kadro ayrı): botlar elle sürülür ({@code BotZeka.elle}), takımlar köprünün iki
 *       yanından ({@value #BASLANGIC} blok) ortaya yürür, {@link #cizelge} ile sabit tick'lerde yetenek/saldırı atar
 *       (E 22., Q 38., W 54., R 74. tick'ten sonra kişi başına 2-3 tick kaydırmalı; ikinci tur 118-150; düz saldırı 12 tick'te
 *       bir). Oyuncu yakın dövüş yerinde (savaşın içi). Kare anları {@link #AN_TICK}: sakin / çarpışma / yoğun / son.</li>
 *   <li><b>serbest</b> ({@value #SERBEST_KADRO} kadrosu): botların kendi yapay zekâsı, {@value #SERBEST_SURE} tick; oyuncu
 *       savaşın 7 blok gerisinde izler, 5 sn'de bir kare. Belirlenimci değildir.</li>
 * </ul>
 * Kameralar (her an oyun duraklatılıp aynı tick'te, {@link Donduran}): {@code a-yakin} oyuncunun gözü (birinci şahıs, HUD açık; bakış savaşın ortasına),
 * {@code a-geride} 9 blok geriden aynı bakış (HUD açık; kamera ayrı bir işaretçi varlıkta, oyuncunun kendi modeli de görünür),
 * {@code b-arka} üçüncü şahıs, {@code c-yan} köprünün yanından yüksek açı, {@code d-kus} kuşbakışı (c ve d HUD'suz).
 * Yoğun anda {@code a-yakin}, {@code a-geride}, {@code c-yan} için her katman tek tek kapalı ({@link #KATMANLAR}).
 * {@value #GURULTULU} kadrosunda sahneden önce her şampiyon boş köprüde tek başına Q-W-E-R atar (stil gürültüsü).
 */
@Katman(Katman.ELLE)
public class SavasOkunabilirlikTest extends AramTabani {
	/** Kadro: 5 mavi (ilki test oyuncusu) + 5 kırmızı şampiyon kimliği. Yenisi = {@link #KADROLAR}'a tek satır. */
	public record Kadro(String ad, List<String> mavi, List<String> kirmizi) {
		String sampiyon(int i) {
			return i < 5 ? mavi.get(i) : kirmizi.get(i - 5);
		}
	}

	public static final List<Kadro> KADROLAR = List.of(
			// Yakın dövüşçü / suikastçı / tank çoğunluğu: herkes aynı noktaya giriyor (kullanıcının şikâyeti)
			new Kadro("yakin", List.of("kanli_balta", "golge_ustasi", "hancer_dansci", "lanetli_mumya", "gece_avcisi"),
					List.of("kral_muhafizi", "ring_patronu", "duman_ninja", "tas_dev", "firtina_ayisi")),
			// Görsel efekti en yoğunlar: alan büyücüleri, kalıcı yer alanları, büyük ultiler (stil sınıfı boyu + kit)
			new Kadro("gurultulu", List.of("alev_lordu", "fitil_cini", "isik_buyucusu", "diken_bahcivan", "zaman_bukucu"),
					List.of("agit_hortlagi", "korsan_kralice", "kara_buyucu", "yikik_kral", "ak_melek")),
			// Tipik ARAM: 2 büyücü, 1 nişancı, 1 tank, 1 destek karşılıklı
			new Kadro("karisik", List.of("tilki_buyucu", "demir_mucit", "kasif", "derin_dalgic", "peri_cadisi"),
					List.of("kurmali_bebek", "kor_kiz", "roketci", "demir_boynuz", "ruzgar_perisi")));
	static final String SERBEST_KADRO = "karisik";
	static final String GURULTULU = "gurultulu";

	/** Kullanıcının oyun ayarıyla orantılı pencere: 2560×1440 / GUI 3 = 1706×960 / GUI 2 (ölçekli arayüz 853×480). */
	static final int GENISLIK = 1706, YUKSEKLIK = 960, GUI_OLCEGI = 2, FOV = 90;
	/** Yan kaydırma (blok): oyuncu ortada, diğerleri iki yanda. */
	static final double[] YAN = {0, -2.2, 2.2, -4.4, 4.4};
	/** Ortadan uzaklık (blok, eksen boyunca): başlangıç, yakın dövüş yeri, menzilli yeri, minyon. */
	static final double BASLANGIC = 12, YAKIN_YER = 1.0, UZAK_YER = 6.5, MINYON_YER = 7;
	static final int YURUME = 21, SAHNE_SONU = 180, SERBEST_SURE = 500;
	static final int[] AN_TICK = {0, 40, 96, 176};
	static final String[] AN_AD = {"sakin", "carpisma", "yogun", "son"};
	static final String[] KAMERALAR = {"a-yakin", "a-geride", "b-arka", "c-yan", "d-kus"};
	static final String[] KATMAN_KAMERALARI = {"a-yakin", "a-geride", "c-yan"};
	static final String[] KATMANLAR = {"efektsiz", "parcaciksiz", "tozsuz", "cubuksuz", "yazisiz", "minyonsuz", "hudsuz", "yalinmodel", "tekrar", "tavansiz", "isaretsiz"};

	/** Bir atış: {@code tick}'te {@code kisi} (0 oyuncu, 1-4 mavi, 5-9 kırmızı) {@code slot}'u kullanır (-1 = düz saldırı). */
	public record Atis(int tick, int kisi, int slot) {}

	/** Sahneli kipin zaman çizelgesi (kadrodan bağımsız; atış hedefi: karşıdaki eş, öldüyse en yakın rakip; dost yeteneği: en az canlı dost). */
	public static List<Atis> cizelge() {
		List<Atis> l = new ArrayList<>();
		for (int i = 0; i < 10; i++) {
			int k = i % 5, s = i < 5 ? 0 : 1, o = 2 * k + s;
			int[][] plan = {{22, 2}, {38, 0}, {54, 1}, {74 + k, 3}, {118, 0}, {132, 2}, {146, 1}};
			for (int[] p : plan) l.add(new Atis(p[0] + o, i, p[1]));
			for (int t = 30 + o % 12; t < SAHNE_SONU - 4; t += 12) l.add(new Atis(t, i, -1));
		}
		l.sort((a, b) -> a.tick != b.tick ? Integer.compare(a.tick, b.tick) : Integer.compare(a.kisi, b.kisi));
		return l;
	}

	private final UUID[] kimlik = new UUID[10];
	/** Köprü ortası, zemin, eksen (mavi üs → kırmızı üs, birim) ve yanal birim vektör. */
	private double mx, mz, zeminY, ex, ez, lx, lz;
	private final Set<String> secilenler = new HashSet<>();
	private final Kadro ilk;
	private Path cikti;
	private final JsonArray kareler = new JsonArray();
	private final JsonObject kadroBilgi = new JsonObject();
	private final JsonArray stilGurultu = new JsonArray();
	/** Stil gürültüsü ölçümünde şampiyon → "Q+W-E+R+" (+ = bekleme başladı). */
	private final JsonObject stilAtis = new JsonObject();
	private final JsonObject meta = new JsonObject();
	/** Vadi boyutunun kimliği (tp komutları için). */
	private String boyut = "sampiyonlar:vadi";
	private int sahneTick;
	private String kipAdi = "";
	/** Atış sayacı: [kişi][0 saldırı, 1 Q, 2 W, 3 E, 4 R] = {denenen, başarılı}. */
	private int[][][] atisSayac;

	public SavasOkunabilirlikTest() {
		String p = System.getProperty("sampiyonlar.savas");
		if (p != null && !p.isBlank()) for (String x : p.split(",")) secilenler.add(x.trim());
		Kadro bas = KADROLAR.getFirst();
		for (Kadro k : KADROLAR) {
			if (secildi(k.ad())) {
				bas = k;
				break;
			}
		}
		if (secilenler.size() == 1 && secilenler.contains("serbest")) bas = kadro(SERBEST_KADRO);
		ilk = bas;
		sampiyon = ilk.sampiyon(0);
	}

	private boolean secildi(String ad) {
		return secilenler.isEmpty() || secilenler.contains(ad);
	}

	private static Kadro kadro(String ad) {
		for (Kadro k : KADROLAR) if (k.ad().equals(ad)) return k;
		throw new IllegalArgumentException(ad);
	}

	// --- Maç kurulumu ----------------------------------------------------------------------------------------------------

	@Override
	protected void macOncesi() {
		AramSecimi.tohum = 27L;
		s.runCommand("execute as @p run vadi katil mavi");
		s.runOnServer(sv -> {
			kimlik[0] = oyuncu(sv).getUUID();
			for (int i = 1; i < 10; i++) {
				Set<UUID> once = new HashSet<>();
				for (Bot b : Botlar.hepsi()) once.add(b.getUUID());
				String hata = Botlar.ekle(sv, i < 5 ? Takimlar.MAVI : Takimlar.KIRMIZI, ilk.sampiyon(i), BotZeka.Zorluk.ORTA);
				if (hata != null) System.out.println("[SAVASOKUNABILIRLIK] bot eklenemedi: " + hata);
				for (Bot b : Botlar.hepsi()) if (!once.contains(b.getUUID())) kimlik[i] = b.getUUID();
			}
		});
		int bot = 0;
		for (int i = 1; i < 10; i++) if (kimlik[i] != null) bot++;
		kontrol("9 bot eklendi", bot, bot == 9);
	}

	@Override
	protected void secim() {
		s.runOnServer(sv -> {
			for (int i = 1; i < 10; i++) {
				ServerPlayer b = kat(sv, i);
				if (b == null) continue;
				AramSecimi.testKarti(b, ilk.sampiyon(i));
				Mac.onSecimYap(b, ilk.sampiyon(i));
			}
		});
	}

	private ServerPlayer kat(MinecraftServer sv, int i) {
		return kimlik[i] == null ? null : sv.getPlayerList().getPlayer(kimlik[i]);
	}

	private static boolean canli(ServerPlayer p) {
		return p != null && p.isAlive() && !p.isSpectator() && !Mac.oluMu(p);
	}

	@Override
	protected void oyun() {
		cikti = FabricLoader.getInstance().getGameDir().resolve("savas-okunabilirlik");
		temizleCikti();
		int[] eskiAyar = c.computeOnClient(mc -> new int[] {mc.options.fov().get(), mc.options.guiScale().get()});
		c.runOnClient(mc -> {
			((WindowHooks) (Object) mc.getWindow()).fabric_resize(GENISLIK, YUKSEKLIK);
			mc.options.fov().set(FOV);
			mc.options.guiScale().set(GUI_OLCEGI);
			mc.resizeGui();
			// Kamera atlayınca yeni görünen parçalar saydamdan belirmesin; duraklatmadaki otomatik kayıt yazısı kareye girmesin
			mc.options.chunkSectionFadeInTime().set(0.0);
			mc.options.showAutosaveIndicator().set(false);
		});
		c.waitTicks(5);
		geometri();
		String[] ayar = c.computeOnClient(mc -> new String[] {mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight(),
				String.valueOf(mc.getWindow().getGuiScale()), String.valueOf(mc.options.fov().get()),
				mc.options.framerateLimit().get() + " (vsync " + mc.options.enableVsync().get() + ")", String.valueOf(mc.options.renderDistance().get())});
		meta.addProperty("cozunurluk", ayar[0]);
		meta.addProperty("guiOlcegi", ayar[1]);
		meta.addProperty("fov", ayar[2]);
		meta.addProperty("kareSiniri", ayar[3]);
		meta.addProperty("gorusMesafesi", ayar[4]);
		meta.addProperty("not", "Kare süresi istemcinin kendi ölçümü (Minecraft.getFrameTimeNs, CPU tarafı kare hazırlama + GPU gönderimi); "
				+ "test istemcisinde sunucu istemci karesine kilitli (tick başına bir kare), mutlak değer oyundakinden farklı, sakin/yoğun farkı anlamlı.");
		meta.addProperty("cizelge", cizelge().toString());
		long bas = System.currentTimeMillis();
		for (Kadro k : KADROLAR) {
			if (!secildi(k.ad())) continue;
			sahneli(k);
			yaz();
		}
		if (secildi("serbest")) {
			serbest(kadro(SERBEST_KADRO));
			yaz();
		}
		meta.addProperty("sureSn", (System.currentTimeMillis() - bas) / 1000);
		yaz();
		c.runOnClient(mc -> { // sonraki testler bu koşunun görüş açısını / arayüz ölçeğini devralmasın
			mc.options.fov().set(eskiAyar[0]);
			mc.options.guiScale().set(eskiAyar[1]);
			mc.resizeGui();
		});
		istemciyiBirak();
		satir("çıktı: " + cikti.toAbsolutePath());
	}

	private void temizleCikti() {
		try {
			if (Files.exists(cikti)) {
				try (var akis = Files.walk(cikti)) {
					for (Path p : akis.sorted(java.util.Comparator.reverseOrder()).toList()) {
						String ad = p.getFileName().toString();
						if (ad.endsWith(".png") || ad.endsWith(".json") || ad.endsWith(".txt")) Files.delete(p);
					}
				}
			}
			Files.createDirectories(cikti);
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
	}

	private void geometri() {
		double[] g = s.computeOnServer(sv -> {
			VadiNoktalari n = VadiNoktalari.get(sv);
			VadiNoktalari.Us a = n.us(Takimlar.MAVI), b = n.us(Takimlar.KIRMIZI);
			double cx = (a.x + b.x) / 2, cz = (a.z + b.z) / 2, dx = b.x - a.x, dz = b.z - a.z, l = Math.hypot(dx, dz);
			return new double[] {cx, cz, dx / l, dz / l, VadiNoktalari.oyuncuY(VadiNoktalari.seviye(sv), cx, a.y, cz)};
		});
		boyut = s.computeOnServer(sv -> VadiNoktalari.seviye(sv).dimension().identifier().toString());
		mx = g[0];
		mz = g[1];
		ex = g[2];
		ez = g[3];
		zeminY = g[4];
		lx = -ez;
		lz = ex;
		meta.addProperty("koprOrtasi", String.format(Locale.ROOT, "%.1f %.1f %.1f eksen %.2f,%.2f", mx, zeminY, mz, ex, ez));
	}

	/** Eksen boyunca {@code ileri} (mavi negatif), yana {@code yan} blok; y zemin. */
	private Vec3 nokta(double ileri, double yan) {
		return new Vec3(mx + ex * ileri + lx * yan, zeminY, mz + ez * ileri + lz * yan);
	}

	private Vec3 nokta(ServerLevel l, double ileri, double yan) {
		Vec3 n = nokta(ileri, yan);
		return new Vec3(n.x, VadiNoktalari.oyuncuY(l, n.x, zeminY, n.z), n.z);
	}

	private static float yaw(double dx, double dz) {
		return (float) Math.toDegrees(Math.atan2(-dx, dz));
	}

	/** Kişinin takım yönü: mavi −1 (eksenin gerisi), kırmızı +1. */
	private static int yon(int i) {
		return i < 5 ? -1 : 1;
	}

	private double baslangic(int i) {
		return yon(i) * BASLANGIC;
	}

	/** Savaş yeri (eksen boyunca): oyuncu ve yakın dövüşçüler ortada, menzilliler geride. */
	private double savasYeri(MinecraftServer sv, int i) {
		ServerPlayer p = kat(sv, i);
		boolean yakin = i == 0;
		if (!yakin && p != null) {
			PlayerState ps = AbilityManager.durum(p);
			yakin = ps != null && ps.statlar != null && ps.statlar.yakin();
		}
		return yon(i) * (yakin ? YAKIN_YER : UZAK_YER);
	}

	private String tp(ServerPlayer p, Vec3 v, float yaw, float pitch) {
		// Konsol komutu overworld'de çalışır: boyut yazılmazsa tp herkesi overworld'e taşır
		return String.format(Locale.ROOT, "execute in %s run tp %s %.3f %.3f %.3f %.2f %.2f", boyut, p.getScoreboardName(), v.x, v.y, v.z, yaw, pitch);
	}

	/**
	 * Kadroyu kurar: ölüler doğar, şampiyonlar seçilir (aynıysa durum yenilenir: yoldaş/tuzak kalkar), seviye 18 + en üst
	 * dereceler, can/mana dolu, beklemeler sıfır; herkes başlangıç yerine; minyon, kukla ve istemcideki efekt/parçacık silinir.
	 */
	private void kadroKur(Kadro k, boolean elle) {
		s.runOnServer(sv -> {
			for (int i = 0; i < 10; i++) {
				ServerPlayer p = kat(sv, i);
				Mac.Istatistik st = p == null ? null : Mac.istatistik(p);
				if (st != null && st.oluSure > 0) st.oluSure = 1;
			}
		});
		c.waitTicks(3);
		List<String> komutlar = s.computeOnServer(sv -> {
			for (Minyon m : new ArrayList<>(Minyonlar.canli())) m.discard();
			Kukla.temizle(sv);
			ServerLevel l = VadiNoktalari.seviye(sv);
			List<String> komut = new ArrayList<>();
			for (int i = 0; i < 10; i++) {
				ServerPlayer p = kat(sv, i);
				if (p == null) continue;
				Champion ch = ChampionRegistry.get(k.sampiyon(i));
				PlayerState ps = AbilityManager.durum(p);
				if (ps == null || ps.sampiyon != ch) AbilityManager.sampiyonSec(p, ch);
				else AbilityManager.durumuYenile(p);
				ps = AbilityManager.durum(p);
				ps.statlar.kumHavuzu();
				StatMotoru.uygula(p, ps.statlar);
				p.removeAllEffects();
				KitleKontrol.olumTemizle(p);
				AbilityManager.sayaclariSifirla(p);
				if (p instanceof Bot b) {
					b.zeka().elle = elle;
					b.zeka().elleYuru(null, 1, null);
				}
				komut.add(tp(p, nokta(l, baslangic(i), YAN[i % 5]), yaw(-yon(i) * ex, -yon(i) * ez), 0));
			}
			return komut;
		});
		for (String t : komutlar) s.runCommand(t);
		c.runOnClient(mc -> {
			EfektMotoru.temizle();
			mc.particleEngine.clearParticles();
			mc.gui.setScreen(null);
		});
		c.waitTicks(5);
		// Üsten köprüye ışınlanınca yeni parçalar gelir: oyuncunun ayağının altı derlenip görünene kadar bekle
		for (int i = 0; i < 200 && !c.computeOnClient(mc -> mc.levelRenderer.hasRenderedAllSections()
				&& mc.levelRenderer.isSectionCompiledAndVisible(mc.player.blockPosition().below(), 0)); i++) c.waitTick();
		iyiles();
		String durum = s.computeOnServer(sv -> {
			StringBuilder b = new StringBuilder();
			for (int i = 0; i < 10; i++) {
				ServerPlayer p = kat(sv, i);
				PlayerState ps = p == null ? null : AbilityManager.durum(p);
				b.append(i).append(':').append(ps == null ? "yok" : ps.sampiyon.id() + "/sv" + ps.statlar.seviye + "/R" + ps.statlar.derece[3]).append(' ');
			}
			return b.toString().trim();
		});
		boolean tamam = !durum.contains("yok") && !durum.contains("/R0");
		for (int i = 0; i < 10; i++) tamam &= durum.contains(i + ":" + k.sampiyon(i) + "/");
		kontrol(k.ad() + " kadrosu kuruldu (şampiyon, seviye, ulti)", durum, tamam);
	}

	private void iyiles() {
		s.runOnServer(sv -> {
			for (int i = 0; i < 10; i++) {
				ServerPlayer p = kat(sv, i);
				if (p == null) continue;
				p.setHealth(p.getMaxHealth());
				PlayerState ps = AbilityManager.durum(p);
				if (ps != null && ps.statlar != null) ps.statlar.mana = ps.statlar.maxMana();
				AbilityManager.sayaclariSifirla(p);
			}
		});
	}

	private void minyonlar() {
		s.runOnServer(sv -> {
			ServerLevel l = VadiNoktalari.seviye(sv);
			double[] yan = {-3, -1, 1, 3, -2, 2};
			for (String takim : new String[] {Takimlar.MAVI, Takimlar.KIRMIZI}) {
				int yonu = Takimlar.MAVI.equals(takim) ? -1 : 1;
				for (int j = 0; j < 6; j++) {
					Minyon m = Minyonlar.dogur(sv, takim, "orta", j < 3 ? Minyon.Tur.YAKIN : Minyon.Tur.BUYUCU, Mac.oyunSuresi());
					if (m == null) continue;
					Vec3 v = nokta(l, yonu * (MINYON_YER + (j < 3 ? 0 : 2)), yan[j]);
					m.snapTo(v.x, v.y, v.z, yaw(-yonu * ex, -yonu * ez), 0);
					m.setOldPosAndRot();
				}
			}
		});
	}

	// --- Sahneli kip -----------------------------------------------------------------------------------------------------

	private void sahneli(Kadro k) {
		kipAdi = k.ad();
		satir("kadro " + k.ad() + ": " + k.mavi() + " / " + k.kirmizi());
		kadroKur(k, true);
		if (GURULTULU.equals(k.ad())) {
			stilGurultusu(k);
			kadroKur(k, true);
		}
		atisSayac = new int[10][5][2];
		Map<Integer, List<Atis>> plan = new TreeMap<>();
		for (Atis a : cizelge()) plan.computeIfAbsent(a.tick(), t -> new ArrayList<>()).add(a);
		JsonArray seri = new JsonArray();
		Map<String, int[]> pencere = new LinkedHashMap<>();
		c.waitTicks(25);
		iyiles();
		for (int t = -20; t <= SAHNE_SONU; t++) {
			sahneTick = t;
			if (t == -4) minyonlar();
			if (t > 0) {
				hareket(t);
				List<Atis> bu = plan.get(t);
				if (bu != null) atislar(bu);
			}
			int an = Arrays.stream(AN_TICK).boxed().toList().indexOf(t);
			if (an >= 0) anCek(k.ad(), AN_AD[an], true);
			c.waitTick();
			seri.add(seriSatiri(t));
		}
		JsonObject bilgi = new JsonObject();
		bilgi.addProperty("mavi", String.join(",", k.mavi()));
		bilgi.addProperty("kirmizi", String.join(",", k.kirmizi()));
		bilgi.add("seri", seri);
		bilgi.add("anlar", anOzeti(seri));
		bilgi.add("atis", atisOzeti(k));
		kadroBilgi.add(k.ad(), bilgi);
	}

	/** Tick başına: kare süresi (ms), canlı efekt, savaş yazısı, toplam parçacık. */
	private JsonObject seriSatiri(int t) {
		double[] v = c.computeOnClient(mc -> {
			int efekt = 0, yazi = 0;
			for (int[] e : EfektMotoru.efektDokumu()) {
				if (e[1] == 4) yazi++;
				else if (e[1] != 5) efekt++;
			}
			return new double[] {mc.getFrameTimeNs() / 1.0e6, efekt, yazi, parcacikToplami(mc)};
		});
		JsonObject o = new JsonObject();
		o.addProperty("t", t);
		o.addProperty("ms", Math.round(v[0] * 100) / 100.0);
		o.addProperty("efekt", (int) v[1]);
		o.addProperty("yazi", (int) v[2]);
		o.addProperty("parcacik", (int) v[3]);
		return o;
	}

	private static int parcacikToplami(Minecraft mc) {
		String s = mc.particleEngine.countParticles();
		int i = s.lastIndexOf("T ");
		try {
			return i < 0 ? -1 : Integer.parseInt(s.substring(i + 2).trim());
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	/** Her an için kare süresi penceresi (sakin: sahneden önceki 20 tick; diğerleri an ± 10 tick) ve en çok yazı. */
	private JsonObject anOzeti(JsonArray seri) {
		JsonObject r = new JsonObject();
		for (int a = 0; a < AN_TICK.length; a++) {
			int t0 = a == 0 ? -20 : AN_TICK[a] - 10, t1 = a == 0 ? -1 : AN_TICK[a] + 10;
			List<Double> ms = new ArrayList<>();
			int yaziEnCok = 0, efektEnCok = 0;
			for (var e : seri) {
				JsonObject o = e.getAsJsonObject();
				int t = o.get("t").getAsInt();
				if (t < t0 || t > t1) continue;
				ms.add(o.get("ms").getAsDouble());
				yaziEnCok = Math.max(yaziEnCok, o.get("yazi").getAsInt());
				efektEnCok = Math.max(efektEnCok, o.get("efekt").getAsInt());
			}
			JsonObject o = new JsonObject();
			o.addProperty("tick", AN_TICK[a]);
			o.addProperty("pencere", t0 + ".." + t1);
			if (!ms.isEmpty()) {
				ms.sort(null);
				o.addProperty("kareMsOrt", Math.round(ms.stream().mapToDouble(x -> x).average().orElse(0) * 100) / 100.0);
				int n = Math.max(1, (int) Math.ceil(ms.size() * 0.05));
				o.addProperty("kareMsKotu5", Math.round(ms.subList(ms.size() - n, ms.size()).stream().mapToDouble(x -> x).average().orElse(0) * 100) / 100.0);
			}
			o.addProperty("yaziEnCok", yaziEnCok);
			o.addProperty("efektEnCok", efektEnCok);
			r.add(AN_AD[a], o);
		}
		int enCok = 0;
		for (var e : seri) enCok = Math.max(enCok, e.getAsJsonObject().get("yazi").getAsInt());
		r.addProperty("yaziSahneBoyuEnCok", enCok);
		return r;
	}

	private JsonObject atisOzeti(Kadro k) {
		JsonObject r = new JsonObject();
		String[] ad = {"saldiri", "Q", "W", "E", "R"};
		for (int i = 0; i < 10; i++) {
			StringBuilder b = new StringBuilder();
			for (int j = 0; j < 5; j++) b.append(ad[j]).append(' ').append(atisSayac[i][j][1]).append('/').append(atisSayac[i][j][0]).append(j < 4 ? ", " : "");
			r.addProperty(i + " " + k.sampiyon(i), b.toString());
		}
		return r;
	}

	/** Yürüyüş: botlar {@value #YURUME}. tick'e dek savaş yerine yürür, sonra yerinde durup hedefine bakar; oyuncu ışınlanarak ilerler. */
	private void hareket(int t) {
		// Herkes 20 tick'te başlangıçtan savaş yerine kayar (ışınlama adımları: bot yürüyüşü KK/yavaşlatmada yarım kalıyordu,
		// sahne her koşuda aynı olsun); sonra yerinde durup rakibine bakar, atılmalar/itmeler serbest.
		List<String> komut = s.computeOnServer(sv -> {
			ServerLevel l = VadiNoktalari.seviye(sv);
			List<String> isinla = new ArrayList<>();
			for (int i = 0; i < 10; i++) {
				ServerPlayer p = kat(sv, i);
				if (!canli(p)) continue;
				LivingEntity h = rakip(sv, i);
				if (p instanceof Bot b) b.zeka().elleYuru(null, 0.3, h);
				if (t <= YURUME) {
					double o = Math.min(1, t / 20.0), ileri = baslangic(i) + (savasYeri(sv, i) - baslangic(i)) * o;
					float yaw = i == 0 ? yaw(ex, ez) : yaw(-yon(i) * ex, -yon(i) * ez);
					isinla.add(tp(p, nokta(l, ileri, YAN[i % 5]), yaw, i == 0 ? 20 : 0));
				}
			}
			return isinla;
		});
		for (String k : komut) s.runCommand(k);
		// Oyuncunun yeteneği istemcide ekran açabilir (dost seçimi, harita hedefi): sahne ekransız sürer
		c.runOnClient(mc -> {
			if (mc.gui.screen() != null && !(mc.gui.screen() instanceof Donduran)) mc.gui.setScreen(null);
		});
	}

	private LivingEntity rakip(MinecraftServer sv, int i) {
		ServerPlayer es = kat(sv, (i < 5 ? 5 : 0) + i % 5);
		if (canli(es)) return es;
		ServerPlayer ben = kat(sv, i);
		LivingEntity en = null;
		double enD = Double.MAX_VALUE;
		for (int j = i < 5 ? 5 : 0, son = j + 5; j < son; j++) {
			ServerPlayer r = kat(sv, j);
			if (!canli(r) || ben == null) continue;
			double d = r.distanceToSqr(ben);
			if (d < enD) {
				enD = d;
				en = r;
			}
		}
		return en;
	}

	private LivingEntity dost(MinecraftServer sv, int i) {
		LivingEntity en = kat(sv, i);
		double enO = 2;
		for (int j = i < 5 ? 0 : 5, son = j + 5; j < son; j++) {
			ServerPlayer d = kat(sv, j);
			if (!canli(d)) continue;
			double o = d.getHealth() / Math.max(1, d.getMaxHealth());
			if (o < enO) {
				enO = o;
				en = d;
			}
		}
		return en;
	}

	private static void bak(ServerPlayer p, LivingEntity e, boolean ayak) {
		Vec3 g = p.getEyePosition();
		Vec3 h = ayak ? e.position() : e.getBoundingBox().getCenter();
		double dx = h.x - g.x, dy = h.y - g.y, dz = h.z - g.z;
		float y = yaw(dx, dz);
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		p.setYRot(y);
		p.setYHeadRot(y);
		p.setYBodyRot(y);
		p.setXRot(pitch);
	}

	private void atislar(List<Atis> bu) {
		s.runOnServer(sv -> {
			for (Atis a : bu) atis(sv, a.kisi(), a.slot());
		});
	}

	/** Bir atış (sunucuda): hedefe bakar, yeteneği botların kullandığı yoldan kullanır; başarı = bekleme başladı. */
	private void atis(MinecraftServer sv, int i, int slot) {
		ServerPlayer p = kat(sv, i);
		if (!canli(p)) return;
		PlayerState ps = AbilityManager.durum(p);
		if (ps == null) return;
		int sira = slot < 0 ? 0 : slot == 2 ? 3 : slot == 3 ? 4 : slot + 1;
		atisSayac[i][sira][0]++;
		if (slot < 0) {
			LivingEntity h = rakip(sv, i);
			if (h == null) return;
			bak(p, h, false);
			long once = ps.statlar.sonrakiSaldiri;
			OtomatikSaldiri.dene(p, h);
			if (ps.statlar.sonrakiSaldiri != once) atisSayac[i][sira][1]++;
			return;
		}
		Champion ch = ps.sampiyon;
		Nisan n = ch.nisan(slot, ps);
		boolean dostMu = n.tur() == Nisan.Tur.DOST;
		LivingEntity h = dostMu ? dost(sv, i) : rakip(sv, i);
		if (h == null) return;
		if (h != p) bak(p, h, n.tur() == Nisan.Tur.ALAN);
		Vec3 y = h.position().subtract(p.position());
		Vec3 yon = y.horizontalDistanceSqr() < 1.0E-6 ? Vec3.ZERO : new Vec3(y.x, 0, y.z).normalize();
		int once = ps.sayaclar[slot];
		AbilityManager.useAbility(p, new YetenekKullanPayload(slot, (float) yon.x, (float) yon.z,
				dostMu && h == p ? YetenekKullanPayload.BAYRAK_KENDINE : 0));
		if (ch.tutulabilir(slot)) AbilityManager.tusBirakildi(p, slot);
		if (ps.sayaclar[slot] != once) atisSayac[i][sira][1]++;
	}

	// --- Stil gürültüsü (boş köprüde tek tek) -------------------------------------------------------------------------------

	private void stilGurultusu(Kadro k) {
		for (int i = 0; i < 10; i++) {
			int ben = i;
			// Önceki atanın süren işleri (yoldaş, bitki, kanal, alan) bir sonrakinin ölçümüne sızmasın: durumlar yenilenir
			s.runOnServer(sv -> {
				for (Minyon m : new ArrayList<>(Minyonlar.canli())) m.discard();
				for (int j = 0; j < 10; j++) {
					ServerPlayer p = kat(sv, j);
					if (p == null) continue;
					AbilityManager.durumuYenile(p);
					PlayerState ps = AbilityManager.durum(p);
					ps.statlar.kumHavuzu();
					StatMotoru.uygula(p, ps.statlar);
					p.removeAllEffects();
					KitleKontrol.olumTemizle(p);
				}
			});
			// Diğerleri kendi üslerine doğru uzağa, atan ortada; rakip takımda bir kukla hedef
			List<String> komutlar = s.computeOnServer(sv -> {
				ServerLevel l = VadiNoktalari.seviye(sv);
				Kukla.temizle(sv);
				List<String> komut = new ArrayList<>();
				for (int j = 0; j < 10; j++) {
					ServerPlayer p = kat(sv, j);
					if (p == null) continue;
					if (j == ben) komut.add(tp(p, nokta(l, yon(j) * 3, 0), yaw(-yon(j) * ex, -yon(j) * ez), 15));
					// Oyuncu (mavi) yakında yanda durur: kırmızı atan onun görüşünde olmalı, yoksa sis efektleri istemciye yollamaz
					else if (j == 0) komut.add(tp(p, nokta(l, -10, 7), yaw(ex, ez), 0));
					else komut.add(tp(p, nokta(l, yon(j) * 34, YAN[j % 5]), yaw(-yon(j) * ex, -yon(j) * ez), 0));
					if (p instanceof Bot b) b.zeka().elleYuru(null, 1, null);
				}
				Vec3 kv = nokta(l, -yon(ben) * 3, 0);
				Kukla.koy(l, kv, yaw(yon(ben) * ex, yon(ben) * ez), ben < 5 ? Takimlar.KIRMIZI : Takimlar.MAVI, false);
				return komut;
			});
			for (String t : komutlar) s.runCommand(t);
			c.waitTicks(10);
			c.runOnClient(mc -> {
				EfektMotoru.temizle();
				mc.particleEngine.clearParticles();
			});
			iyiles();
			Map<Integer, int[]> stil = new TreeMap<>(); // stil → {en çok ilkel/kare, toplam, kare sayısı}
			int[] slotlar = {0, 1, 2, 3};
			StringBuilder atildi = new StringBuilder();
			for (int t = 0; t <= 60; t++) {
				int tt = t;
				if (t % 6 == 0 && t / 6 < 4) atildi.append("QWER".charAt(tt / 6)).append(s.computeOnServer(sv -> kuklayaAt(sv, ben, slotlar[tt / 6])) ? '+' : '-');
				c.runOnClient(mc -> {
					if (mc.gui.screen() != null && !(mc.gui.screen() instanceof Donduran)) mc.gui.setScreen(null);
					KatmanAnahtari.sayacSifirla();
				});
				if (t == 24) {
					dondur();
					kamera("c-yan");
					cek(GURULTULU + "-stil", k.sampiyon(ben) + "_c-yan", "c-yan", null, null);
					c.runOnClient(mc -> KatmanAnahtari.efektKapali = true);
					cek(GURULTULU + "-stil", k.sampiyon(ben) + "_c-yan_efektsiz", "c-yan", "efektsiz", null);
					istemciyiBirak();
					c.runOnClient(mc -> KatmanAnahtari.sayacSifirla());
				}
				c.waitTick();
				Map<Integer, Integer> kare = c.computeOnClient(mc -> {
					Map<Integer, Integer> m = new TreeMap<>();
					int n = Math.max(1, KatmanAnahtari.kare);
					for (var e : KatmanAnahtari.STIL_ILKEL.entrySet()) m.put(e.getKey(), e.getValue() / n);
					return m;
				});
				for (var e : kare.entrySet()) {
					int[] v = stil.computeIfAbsent(e.getKey(), x -> new int[3]);
					v[0] = Math.max(v[0], e.getValue());
					v[1] += e.getValue();
					v[2]++;
				}
			}
			stilAtis.addProperty(k.sampiyon(ben), atildi.toString());
			satir("stil gürültüsü " + k.sampiyon(ben) + ": " + atildi);
			for (var e : stil.entrySet()) {
				if (e.getKey() == 0) continue; // savaş yazıları
				JsonObject o = new JsonObject();
				o.addProperty("sampiyon", k.sampiyon(ben));
				o.addProperty("stil", e.getKey());
				String sahip = c.computeOnClient(mc -> EfektMotoru.stilSahibi(e.getKey()));
				o.addProperty("sahip", sahip);
				// Atanın kendi stili mi (sahnedeki diğer şampiyonların sürekli görselleri de sayılır: ör. pasif parıltısı)
				o.addProperty("kendi", "ORTAK".equals(sahip)
						|| sahip.equals(ChampionRegistry.get(k.sampiyon(ben)).getClass().getSimpleName() + "Efektleri"));
				o.addProperty("enCokIlkel", e.getValue()[0]);
				o.addProperty("ortIlkel", e.getValue()[2] == 0 ? 0 : Math.round(10.0 * e.getValue()[1] / e.getValue()[2]) / 10.0);
				o.addProperty("kareSayisi", e.getValue()[2]);
				o.addProperty("atis", atildi.toString());
				stilGurultu.add(o);
			}
			s.runOnServer(Kukla::temizle);
		}
	}

	/** Gürültü ölçümü: {@code ben} kuklaya {@code slot}'u atar (dost yeteneği kendine). */
	private boolean kuklayaAt(MinecraftServer sv, int ben, int slot) {
		ServerPlayer p = kat(sv, ben);
		if (!canli(p)) return false;
		PlayerState ps = AbilityManager.durum(p);
		Kukla hedef = null;
		for (Entity e : VadiNoktalari.seviye(sv).getAllEntities()) {
			if (e instanceof Kukla kk && kk.isAlive()) hedef = kk;
		}
		if (ps == null) return false;
		Nisan n = ps.sampiyon.nisan(slot, ps);
		boolean dostMu = n.tur() == Nisan.Tur.DOST;
		LivingEntity h = dostMu || hedef == null ? p : hedef;
		if (h != p) bak(p, h, n.tur() == Nisan.Tur.ALAN);
		Vec3 y = h.position().subtract(p.position());
		Vec3 yon = y.horizontalDistanceSqr() < 1.0E-6 ? new Vec3(-yon(ben) * ex, 0, -yon(ben) * ez) : new Vec3(y.x, 0, y.z).normalize();
		int once = ps.sayaclar[slot];
		AbilityManager.useAbility(p, new YetenekKullanPayload(slot, (float) yon.x, (float) yon.z, dostMu ? YetenekKullanPayload.BAYRAK_KENDINE : 0));
		if (ps.sampiyon.tutulabilir(slot)) AbilityManager.tusBirakildi(p, slot);
		return ps.sayaclar[slot] != once;
	}

	// --- Serbest kip -----------------------------------------------------------------------------------------------------

	private void serbest(Kadro k) {
		kipAdi = "serbest-" + k.ad();
		satir("serbest kip: " + k.ad());
		kadroKur(k, false);
		c.waitTicks(10);
		iyiles();
		minyonlar();
		JsonArray seri = new JsonArray();
		for (int t = 1; t <= SERBEST_SURE; t++) {
			sahneTick = t;
			if (t % 10 == 1) serbestIzle();
			if (t % 100 == 0) {
				double[] m = merkez();
				anCekSerbest(String.format(Locale.ROOT, "t%02d", t / 20), m);
			}
			c.waitTick();
			seri.add(seriSatiri(t));
		}
		JsonObject bilgi = new JsonObject();
		bilgi.addProperty("mavi", String.join(",", k.mavi()));
		bilgi.addProperty("kirmizi", String.join(",", k.kirmizi()));
		bilgi.add("seri", seri);
		kadroBilgi.add(kipAdi, bilgi);
		s.runOnServer(sv -> {
			for (Bot b : Botlar.hepsi()) b.zeka().elle = true;
		});
	}

	/** Canlı şampiyonların ortası (yoksa köprü ortası). */
	private double[] merkez() {
		return s.computeOnServer(sv -> {
			double x = 0, z = 0;
			int n = 0;
			for (int i = 0; i < 10; i++) {
				ServerPlayer p = kat(sv, i);
				if (i == 0 || !canli(p)) continue;
				x += p.getX();
				z += p.getZ();
				n++;
			}
			return n == 0 ? new double[] {mx, mz} : new double[] {x / n, z / n};
		});
	}

	/** Oyuncu ölüyse doğar; savaşın ortasının 7 blok gerisine (mavi taraf) geçip ortaya bakar. */
	private void serbestIzle() {
		double[] m = merkez();
		String komut = s.computeOnServer(sv -> {
			ServerPlayer p = kat(sv, 0);
			Mac.Istatistik st = Mac.istatistik(p);
			if (st != null && st.oluSure > 0) {
				st.oluSure = 1;
				return null;
			}
			double x = m[0] - ex * 7, z = m[1] - ez * 7;
			Vec3 v = new Vec3(x, VadiNoktalari.oyuncuY(VadiNoktalari.seviye(sv), x, zeminY, z), z);
			return tp(p, v, yaw(ex, ez), 20);
		});
		if (komut != null) s.runCommand(komut);
		c.runOnClient(mc -> {
			if (mc.gui.screen() != null && !(mc.gui.screen() instanceof Donduran)) mc.gui.setScreen(null);
		});
	}

	private void anCekSerbest(String an, double[] m) {
		dondur();
		for (String kam : new String[] {"a-yakin", "c-yan", "d-kus"}) {
			kamera(kam, m[0], m[1]);
			cek(kipAdi, an + "_" + kam, kam, null, an);
		}
		istemciyiBirak();
	}

	// --- Kareler ---------------------------------------------------------------------------------------------------------

	/** Görünmez duraklatma ekranı: tek oyunculu oyun durur (sunucu, efektler, parçacıklar), dünya ve HUD çizilmeye devam eder. */
	public static final class Donduran extends Screen {
		Donduran() {
			super(Component.literal("savas-dondur"));
		}

		@Override
		public boolean isPauseScreen() {
			return true;
		}

		@Override
		public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {}

		@Override
		public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float a) {}
	}

	private void dondur() {
		c.runOnClient(mc -> {
			mc.gui.setScreen(new Donduran());
			KatmanAnahtari.kesirDondur = true;
			KatmanAnahtari.zeminDokumu = true; // Ar-Ge 27 tur 6: ölçüme yer dolgusu dökümü
		});
		c.waitTick();
	}

	/**
	 * Kamera yer değiştirince parça görünürlük grafiği arka planda yeniden kurulur (SectionOcclusionGraph, birkaç kare);
	 * kurulmadan çekilen karede dünya da varlıklar da yoktur. Duraklatmada bekleniyor: oyun ilerlemez, yalnız kareler çizilir.
	 */
	private void dunyaCizilsin() {
		c.waitTicks(4);
		for (int i = 0; i < 60 && !c.computeOnClient(mc -> mc.levelRenderer.hasRenderedAllSections()); i++) c.waitTick();
	}

	/** Kamerayı oyuncuya, birinci şahsa, HUD'u ve bütün katmanları açığa döndürür, duraklatmayı kaldırır. */
	private void istemciyiBirak() {
		c.runOnClient(mc -> {
			mc.setCameraEntity(mc.player);
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			KatmanAnahtari.hepsiAcik();
			KatmanAnahtari.kesirDondur = false;
			if (mc.gui.screen() instanceof Donduran) mc.gui.setScreen(null);
		});
	}

	private void anCek(String kadro, String an, boolean katmanli) {
		dondur();
		int sunucuMinyon = s.computeOnServer(sv -> Minyonlar.canli().size());
		int istemciMinyon = c.computeOnClient(mc -> {
			int n = 0;
			for (Entity e : mc.level.entitiesForRendering()) if (e instanceof Minyon) n++;
			return n;
		});
		satir(kadro + " " + an + " (tick " + sahneTick + "): minyon sunucu " + sunucuMinyon + ", istemci " + istemciMinyon);
		for (String kam : KAMERALAR) {
			kamera(kam);
			cek(kadro, an + "_" + kam, kam, null, an);
		}
		if (katmanli && "yogun".equals(an)) {
			for (String kam : KATMAN_KAMERALARI) {
				for (String katmanAdi : KATMANLAR) {
					if ("hudsuz".equals(katmanAdi) && "c-yan".equals(kam)) continue; // c zaten HUD'suz
					kamera(kam);
					katman(katmanAdi);
					cek(kadro, an + "_" + kam + "_" + katmanAdi, kam, katmanAdi, an);
					c.runOnClient(mc -> KatmanAnahtari.hepsiAcik());
				}
			}
		}
		istemciyiBirak();
	}

	private void katman(String kat) {
		c.runOnClient(mc -> {
			switch (kat) {
				case "efektsiz" -> KatmanAnahtari.efektKapali = true;
				case "parcaciksiz" -> KatmanAnahtari.parcacikKapali = true;
				case "tozsuz" -> KatmanAnahtari.tozKapali = true;
				case "cubuksuz" -> KatmanAnahtari.cubukKapali = true;
				case "yazisiz" -> KatmanAnahtari.yaziKapali = true;
				case "minyonsuz" -> KatmanAnahtari.minyonKapali = true;
				case "hudsuz" -> hud(mc, false);
				case "tekrar" -> {} // aynı kare yeniden: gürültü tabanı (kapsam ölçüsünün sıfırı)
				case "isaretsiz" -> KatmanAnahtari.sahiplikKapali = true; // Ar-Ge 27 tur 6: mermi halkası / ışın şeridi kapalı
				case "tavansiz" -> KatmanAnahtari.zeminTavaniKapali = true; // Ar-Ge 27 tur 6: yer dolgusu toplam tavanı kapalı (aynı karede önce/sonra)
				case "yalinmodel" -> {
					KatmanAnahtari.efektKapali = KatmanAnahtari.parcacikKapali = KatmanAnahtari.cubukKapali = KatmanAnahtari.yaziKapali = true;
					hud(mc, false);
				}
				default -> throw new IllegalArgumentException(kat);
			}
		});
	}

	private static void hud(Minecraft mc, boolean acik) {
		if (mc.gui.hud.isHidden() == acik) mc.gui.hud.toggle();
	}

	private void kamera(String kam) {
		kamera(kam, mx, mz);
	}

	/** Kamerayı kurar; c ve d {@code (ox, oz)} noktasına bakar (sahneli: köprü ortası, serbest: savaşın ortası). */
	private void kamera(String kam, double ox, double oz) {
		c.runOnClient(mc -> {
			var pl = mc.player;
			float ileri = yaw(ex, ez);
			// Oyuncu kamerası savaşın ortasına bakar (itilen/sersemleyen oyuncunun bakışı sahne dışına kaymasın); çok yakınsa ileri
			double bx = ox - pl.getX(), bz = oz - pl.getZ(), bu = Math.sqrt(bx * bx + bz * bz);
			if (bu > 3) {
				bx /= bu;
				bz /= bu;
			} else {
				bx = ex;
				bz = ez;
			}
			float oyuncuYaw = yaw(bx, bz);
			// Eğim: savaşın ortasında gövde hizasına (zemin + 1) bakar, 5°–20° arası (yakında 20°: yerdeki efektler de görünür)
			double goz = pl.getY() + 1.62 - (zeminY + 1);
			float egim = (float) Mth.clamp(Math.toDegrees(Math.atan2(goz, Math.max(bu, 1))), 5, 20);
			float egimGeride = (float) Mth.clamp(Math.toDegrees(Math.atan2(goz, Math.max(bu, 1) + 9)), 5, 20);
			switch (kam) {
				case "a-yakin", "b-arka" -> {
					mc.setCameraEntity(pl);
					mc.options.setCameraType("a-yakin".equals(kam) ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
					bakis(pl, oyuncuYaw, egim);
					hud(mc, true);
				}
				case "a-geride" -> {
					// İşaretçi varlık: kameranın göz yüksekliği duraklatmada oyuncununki kalır (1,62), işaretçi ayak hizasında
					isaretci(mc, pl.getX() - bx * 9, pl.getY(), pl.getZ() - bz * 9, oyuncuYaw, egimGeride);
					mc.options.setCameraType(CameraType.FIRST_PERSON);
					hud(mc, true);
				}
				case "c-yan" -> {
					double yan = 18, yuk = 12;
					isaretci(mc, ox + lx * yan, zeminY + yuk - 1.62, oz + lz * yan, yaw(-lx, -lz), (float) Math.toDegrees(Math.atan2(yuk - 1, yan)));
					mc.options.setCameraType(CameraType.FIRST_PERSON);
					hud(mc, false);
				}
				case "d-kus" -> {
					isaretci(mc, ox, zeminY + 30 - 1.62, oz, ileri, 90);
					mc.options.setCameraType(CameraType.FIRST_PERSON);
					hud(mc, false);
				}
				default -> throw new IllegalArgumentException(kam);
			}
		});
	}

	private static void bakis(Entity e, float yaw, float pitch) {
		e.setYRot(yaw);
		e.setXRot(pitch);
		e.yRotO = yaw;
		e.xRotO = pitch;
		if (e instanceof LivingEntity l) {
			l.setYHeadRot(yaw);
			l.yHeadRotO = yaw;
		}
	}

	private static void isaretci(Minecraft mc, double x, double y, double z, float yaw, float pitch) {
		Marker m = new Marker(EntityTypes.MARKER, mc.level);
		m.snapTo(x, y, z, yaw, pitch);
		m.setOldPosAndRot();
		mc.setCameraEntity(m);
	}

	/** Bir kare: ekran görüntüsü (ad sabit) + o karenin ölçümleri {@link #kareler}'e. */
	private void cek(String klasor, String ad, String kam, String kat, String an) {
		Path hedef = cikti.resolve(klasor);
		try {
			Files.createDirectories(hedef);
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
		dunyaCizilsin();
		c.runOnClient(mc -> {
			mc.gui.hud.getChat().clearMessages(false);
			mc.gui.hud.clearTitles(); // maç başı başlığı (sakin an, maçın 3. sn'si) sahnenin parçası değil
			KatmanAnahtari.sayacSifirla();
		});
		c.takeScreenshot(TestScreenshotOptions.of(ad).withDestinationDir(hedef).disableCounterPrefix());
		JsonObject o = c.computeOnClient(SavasOkunabilirlikTest::olc);
		o.addProperty("klasor", klasor);
		o.addProperty("dosya", klasor + "/" + ad + ".png");
		o.addProperty("an", an == null ? ad : an);
		o.addProperty("kamera", kam);
		o.addProperty("katman", kat == null ? "hepsi" : kat);
		o.addProperty("tick", sahneTick);
		kareler.add(o);
	}

	/** Son çizilen karenin ölçümleri (istemci iş parçacığında, ekran görüntüsünden hemen sonra). */
	private static JsonObject olc(Minecraft mc) {
		JsonObject o = new JsonObject();
		int[] tur = new int[7];
		Map<String, Integer> sahip = new TreeMap<>();
		for (int[] e : EfektMotoru.efektDokumu()) {
			tur[e[1]]++;
			if (e[1] != 4 && e[1] != 5) sahip.merge(EfektMotoru.stilSahibi(e[0]).replace("Efektleri", ""), 1, Integer::sum);
		}
		o.addProperty("efekt", tur[0] + tur[1] + tur[2] + tur[3] + tur[6]);
		o.addProperty("efektMermi", tur[0]);
		o.addProperty("efektAlan", tur[1]);
		o.addProperty("efektIsin", tur[2]);
		o.addProperty("efektVarlik", tur[3]);
		o.addProperty("yazi", tur[4]);
		o.addProperty("altinYazisi", tur[5]);
		JsonObject sj = new JsonObject();
		sahip.forEach(sj::addProperty);
		o.add("efektSahip", sj);
		int kare = Math.max(1, KatmanAnahtari.kare);
		o.addProperty("cizilenKare", KatmanAnahtari.kare);
		o.addProperty("ilkel", KatmanAnahtari.ilkel / kare);
		JsonObject si = new JsonObject();
		KatmanAnahtari.STIL_ILKEL.forEach((k, v) -> si.addProperty(String.valueOf(k), v / kare));
		o.add("stilIlkel", si);
		o.addProperty("parcacikToplam", parcacikToplami(mc));
		o.addProperty("parcacikCizilen", KatmanAnahtari.parcacik / kare);
		o.addProperty("tozCizilen", KatmanAnahtari.toz / kare);
		o.addProperty("etiket", KatmanAnahtari.etiket / kare);
		// Ar-Ge 27 tur 6: yer dolgusu toplam opaklık tavanı (son kare): kayıt, kısılan, en yüksek ortalama kaplama, en küçük çarpan
		float[] zo = KatmanAnahtari.zeminOzeti();
		o.addProperty("zeminKayit", (int) zo[0]);
		o.addProperty("zeminKisilan", (int) zo[1]);
		o.addProperty("zeminEnCokKaplama", Math.round(zo[2] * 1000) / 1000.0);
		o.addProperty("zeminEnAzCarpan", Math.round(zo[3] * 100) / 100.0);
		o.addProperty("zeminTasan", (int) zo[4]); // mcZeminEnCokKayit üstü (kısılmadan çizilen)
		List<String> zd = KatmanAnahtari.ZEMIN_DOKUMU;
		if (!zd.isEmpty()) {
			JsonArray zj = new JsonArray();
			for (int i = 0; i < Math.min(zd.size(), 120); i++) zj.add(zd.get(i));
			o.add("zeminDokumu", zj);
		}
		// Can çubukları: ekran dikdörtgenleri, üst üste binen çiftler, 2 çubuk boyundan yakın (binmeyen) çiftler
		List<float[]> cub = new ArrayList<>(KatmanAnahtari.CUBUKLAR);
		int binen = 0, yakin = 0;
		for (int a = 0; a < cub.size(); a++) {
			for (int b = a + 1; b < cub.size(); b++) {
				float[] r = cub.get(a), q = cub.get(b);
				float bx = Math.max(r[0], q[0]) - Math.min(r[2], q[2]), by = Math.max(r[1], q[1]) - Math.min(r[3], q[3]);
				if (bx < 0 && by < 0) binen++;
				else if (Math.max(bx, by) < 2 * Math.min(r[3] - r[1], q[3] - q[1])) yakin++;
			}
		}
		o.addProperty("cubuk", cub.size());
		o.addProperty("cubukBinenCift", binen);
		o.addProperty("cubukYakinCift", yakin);
		JsonArray cj = new JsonArray();
		for (float[] r : cub) cj.add(String.format(Locale.ROOT, "%.0f,%.0f,%.0f,%.0f", r[0], r[1], r[2], r[3]));
		o.add("cubuklar", cj);
		// Görüş konisindeki varlıklar (son karenin kamerası)
		Camera cam = mc.gameRenderer.mainCamera();
		Vec3 kp = cam.position();
		double yr = Math.toRadians(cam.yRot()), xr = Math.toRadians(cam.xRot());
		Vec3 ileri = new Vec3(-Math.sin(yr) * Math.cos(xr), -Math.sin(xr), Math.cos(yr) * Math.cos(xr));
		int sampiyon = 0, minyon = 0, mermi = 0, diger = 0;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e == mc.getCameraEntity()) continue;
			if (e instanceof Player p && (p.isSpectator() || !p.isAlive())) continue;
			Vec3 p = e.getBoundingBox().getCenter();
			if (p.subtract(kp).dot(ileri) < 0.1) continue;
			Vec3 n = mc.gameRenderer.projectPointToScreen(p);
			if (Math.abs(n.x) > 1 || Math.abs(n.y) > 1) continue;
			if (e instanceof Player) sampiyon++;
			else if (e instanceof Minyon) minyon++;
			else if (e instanceof Projectile) mermi++;
			else diger++;
		}
		o.addProperty("gorusSampiyon", sampiyon);
		o.addProperty("gorusMinyon", minyon);
		o.addProperty("gorusMermiVarlik", mermi);
		o.addProperty("gorusDiger", diger);
		var kkp = mc.gameRenderer.mainCamera().position();
		o.addProperty("kameraKonum", String.format(Locale.ROOT, "%.1f %.1f %.1f / %.0f %.0f", kkp.x, kkp.y, kkp.z,
				mc.gameRenderer.mainCamera().yRot(), mc.gameRenderer.mainCamera().xRot()));
		o.addProperty("gorunurParca", mc.levelRenderer.visibleSections().size());
		return o;
	}

	// --- Ölçüm dosyası -----------------------------------------------------------------------------------------------------

	private void yaz() {
		JsonObject kok = new JsonObject();
		kok.addProperty("surum", 1);
		kok.add("meta", meta);
		kok.add("kadrolar", kadroBilgi);
		kok.add("kareler", kareler);
		kok.add("stilGurultu", stilGurultu);
		kok.add("stilAtis", stilAtis);
		try {
			Files.writeString(cikti.resolve("olcum.json"), new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(kok),
					StandardCharsets.UTF_8);
			Files.writeString(cikti.resolve("olcum.txt"), metin(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
	}

	private String metin() {
		StringBuilder b = new StringBuilder();
		b.append("Savaş okunabilirliği ölçümü (SavasOkunabilirlikTest)\n");
		meta.entrySet().forEach(e -> b.append("  ").append(e.getKey()).append(": ").append(e.getValue().getAsString()).append('\n'));
		b.append('\n');
		for (var k : kadroBilgi.entrySet()) {
			JsonObject o = k.getValue().getAsJsonObject();
			b.append("== ").append(k.getKey()).append(": ").append(o.get("mavi").getAsString()).append(" / ").append(o.get("kirmizi").getAsString()).append('\n');
			if (o.has("anlar")) {
				for (var a : o.getAsJsonObject("anlar").entrySet()) {
					if (!a.getValue().isJsonObject()) continue;
					JsonObject x = a.getValue().getAsJsonObject();
					b.append(String.format(Locale.ROOT, "  %-9s tick %3d  kare ort %s ms, en kötü %%5 %s ms  (pencere %s)%n", a.getKey(), x.get("tick").getAsInt(),
							x.has("kareMsOrt") ? x.get("kareMsOrt").getAsString() : "-", x.has("kareMsKotu5") ? x.get("kareMsKotu5").getAsString() : "-",
							x.get("pencere").getAsString()));
				}
			}
			if (o.has("atis")) {
				b.append("  atışlar (başarılı/denenen):\n");
				for (var a : o.getAsJsonObject("atis").entrySet()) b.append("    ").append(a.getKey()).append(": ").append(a.getValue().getAsString()).append('\n');
			}
		}
		b.append(String.format(Locale.ROOT, "%n%-46s %5s %5s %6s %6s %5s %5s %5s %5s %5s %5s%n", "kare", "efekt", "ilkel", "parçT", "parçÇ",
				"toz", "çubuk", "binen", "yakın", "etkt", "yazı"));
		for (var e : kareler) {
			JsonObject o = e.getAsJsonObject();
			b.append(String.format(Locale.ROOT, "%-46s %5d %5d %6d %6d %5d %5d %5d %5d %5d %5d  görüş ş%d m%d%n", o.get("dosya").getAsString(),
					o.get("efekt").getAsInt(), o.get("ilkel").getAsInt(), o.get("parcacikToplam").getAsInt(), o.get("parcacikCizilen").getAsInt(),
					o.get("tozCizilen").getAsInt(), o.get("cubuk").getAsInt(), o.get("cubukBinenCift").getAsInt(), o.get("cubukYakinCift").getAsInt(),
					o.get("etiket").getAsInt(), o.get("yazi").getAsInt(), o.get("gorusSampiyon").getAsInt(), o.get("gorusMinyon").getAsInt()));
		}
		if (!stilGurultu.isEmpty()) {
			b.append("\nStil gürültüsü (boş köprüde Q-W-E-R, kare başına ilkel):\n");
			List<JsonObject> l = new ArrayList<>();
			for (var e : stilGurultu) l.add(e.getAsJsonObject());
			l.sort((x, y) -> Integer.compare(y.get("enCokIlkel").getAsInt(), x.get("enCokIlkel").getAsInt()));
			for (JsonObject o : l) {
				b.append(String.format(Locale.ROOT, "  stil %5d %-24s %-16s en çok %4d, ort %6.1f, %d kare%n", o.get("stil").getAsInt(), o.get("sahip").getAsString(),
						o.get("sampiyon").getAsString(), o.get("enCokIlkel").getAsInt(), o.get("ortIlkel").getAsDouble(), o.get("kareSayisi").getAsInt()));
			}
		}
		return b.toString();
	}
}
