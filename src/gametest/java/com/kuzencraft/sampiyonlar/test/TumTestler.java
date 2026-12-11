package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Modifier;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.impl.client.gametest.TestInputImpl;
import net.fabricmc.fabric.impl.client.gametest.threading.ThreadingImpl;
import net.fabricmc.fabric.impl.client.gametest.util.WindowHooks;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

/**
 * Bütün istemci testlerinin tek giriş noktası (gametest {@code fabric.mod.json}'da yalnız bu sınıf var; liste bir daha
 * değişmez). Test sınıflarını sınıf yolundan bulur ({@code com.kuzencraft.sampiyonlar.test} paketindeki
 * {@code *Test} sınıfları, {@link FabricClientGameTest}), katmanını {@link Katman} notundan okur.
 *
 * <p>Fabric'in kendi koşucusundan farkı: düşen test sonrakileri durdurmaz. Her testten önce statik kancalar
 * ({@link TestSifirla}) ve oyun ayarları sıfırlanır; düşen testin açık bıraktığı dünya kapatılır. Sonda özet tablo
 * (log + {@code build/run/clientGameTest/test-ozeti.txt}) yazılır; bir test bile düştüyse koşu yine hata verir.
 *
 * <p>Seçim {@code -Ptest} ile ({@code -Dsampiyonlar.test}): {@code @hizli}, {@code @orta}, {@code @gece} (varsayılan),
 * {@code @elle}, {@code @deneme}, test adları ve {@code -Ad} (çıkar), virgülle karışık: {@code -Ptest=@orta,-GorusTest,BotOlcumTest}.
 * Sıra {@code -PtestSira=ters|karisik|karisik:<tohum>} ile değişir (testler sıradan bağımsız olmalı).
 */
public class TumTestler implements FabricClientGameTest {
	private static final String PAKET = "com.kuzencraft.sampiyonlar.test";
	private static final List<String> KATMANLAR = List.of(Katman.HIZLI, Katman.ORTA, Katman.GECE, Katman.ELLE, Katman.DENEME);

	// Testin kontrol(...) metotlarının saydığı ölçümler (o anki test için)
	private static int gecenOlcum, kalanOlcum;

	/** Test içindeki her ölçüm (kontrol) buraya bildirir: özet tablosundaki "geçen/kalan ölçüm". */
	public static void olcum(boolean tamam) {
		if (tamam) gecenOlcum++;
		else kalanOlcum++;
	}

	/**
	 * Hazır Vadi haritası (setin paketi, lol: sr.bin) isteyen test çağırır. Paket yoksa test "geçti" görünmesin: hata verir
	 * ({@code -PharitasizIzin} ile yalnız "atlandı"). Setin hazır haritası hiç yoksa (ozgun) yalnız "atlandı".
	 */
	/**
	 * Setin hazır harita <b>tanımını</b> (paketi değil) kullanan test çağırır: tanım yoksa (ozgun) yalnız "atlandı". Paket de
	 * gerekiyorsa {@link #haritaGerekli()}.
	 */
	public static void haritaTanimiGerekli() {
		if (!com.kuzencraft.sampiyonlar.mac.HaritaTanimi.tanimli()) throw new TestAtlandi("bu içerik setinin hazır haritası yok", false);
	}

	public static void haritaGerekli() {
		// Setin hazır haritası yok (ozgun, Iron Vale gelene kadar): hata değil, yalnız "atlandı"
		if (!com.kuzencraft.sampiyonlar.mac.HaritaTanimi.tanimli()) throw new TestAtlandi("bu içerik setinin hazır haritası yok", false);
		if (!VadiHaritasi.var()) {
			throw new TestAtlandi("harita paketi (" + VadiHaritasi.kaynak() + ") yok: ana klasörden kopyala ya da python araclar/harita_paketle.py --icerik=lol",
					!Boolean.getBoolean("sampiyonlar.haritasizIzin"));
		}
	}

	enum Durum {
		GECTI("GEÇTİ"), DUSTU("DÜŞTÜ"), ATLANDI("ATLANDI"), HATA("ATLANDI!"), KOSMADI("KOŞMADI");

		final String yazi;

		Durum(String yazi) {
			this.yazi = yazi;
		}

		boolean kirmizi() {
			return this == DUSTU || this == HATA || this == KOSMADI;
		}
	}

	record Sonuc(String ad, String katman, Durum durum, int gecen, int kalan, long ms, String not) {}

	@Override
	public void runTest(ClientGameTestContext context) {
		BaslangicBekcisi.basladi = true;
		// Testler arası statik durum: her test kendi dünyasını açar ama oyuncu UUID'si hep aynı (Player0). Dünya kapanırken
		// oyunun sıfırlama defteri (MacDurumu, SUNUCU_DUR evresi) bütün kayıtlı statik durumu temizler; testten önce
		// TestSifirla test kancalarını varsayılana döndürür.
		String secim = System.getProperty("sampiyonlar.test", "").trim();
		Map<String, Class<?>> hepsi = testleriBul();
		List<Class<?>> secilen = sec(secim, hepsi);
		String secimYazi = secim.isEmpty() ? varsayilanSecim() : secim;
		String sira = System.getProperty("sampiyonlar.testSira", "").trim();
		if (!sira.isEmpty()) {
			secilen = sirala(secilen, sira);
			secimYazi += " sıra=" + sira + (sira.startsWith("karisik") && !sira.contains(":") ? ":" + sonTohum : "");
		}
		yaz("=== " + secilen.size() + " test (" + secimYazi + "): " + String.join(", ", secilen.stream().map(Class::getSimpleName).toList()));

		List<Sonuc> sonuclar = new ArrayList<>();
		long basla = System.currentTimeMillis();
		boolean durdu = false;
		for (int i = 0; i < secilen.size(); i++) {
			Class<?> sinif = secilen.get(i);
			String ad = sinif.getSimpleName();
			if (durdu) {
				sonuclar.add(new Sonuc(ad, katman(sinif), Durum.KOSMADI, 0, 0, 0, "oyun önceki testten toparlanamadı"));
				continue;
			}
			yaz("=== [" + (i + 1) + "/" + secilen.size() + "] " + ad + " (" + katman(sinif) + ")");
			hazirla(context);
			gecenOlcum = 0;
			kalanOlcum = 0;
			long t0 = System.currentTimeMillis();
			Durum durum = Durum.GECTI;
			String not = "";
			try {
				((FabricClientGameTest) sinif.getDeclaredConstructor().newInstance()).runTest(context);
			} catch (TestAtlandi a) {
				durum = a.hata ? Durum.HATA : Durum.ATLANDI;
				not = a.getMessage();
			} catch (Throwable t) {
				durum = Durum.DUSTU;
				not = ilkSatir(t);
				yaz("!!! " + ad + " düştü:\n" + yigin(t));
			}
			// F34 (Ar-Ge 9 S4): HATA ölçümü olan test, bitir() ya da kendi throw'unu unuttuysa GEÇTİ görünmesin
			if (durum == Durum.GECTI && kalanOlcum > 0) {
				durum = Durum.DUSTU;
				not = kalanOlcum + " ölçüm HATA ama test hata atmadı (bitir() unutulmuş)";
			}
			// Fabric'in test sonu denetimi: dünya/sunucu açık kaldıysa kapat (düşen test try-with-resources dışında kaldıysa)
			String kalinti;
			try {
				kalinti = toparla(context);
			} catch (Throwable t) {
				kalinti = "toparlanamadı: " + ilkSatir(t);
				durdu = true;
			}
			if (kalinti != null) {
				if (durum == Durum.GECTI) durum = Durum.DUSTU;
				not = not.isEmpty() ? kalinti : not + " | " + kalinti;
			}
			long ms = System.currentTimeMillis() - t0;
			sonuclar.add(new Sonuc(ad, katman(sinif), durum, gecenOlcum, kalanOlcum, ms, not));
			yaz("=== " + ad + ": " + durum.yazi + " (" + sure(ms) + ", ölçüm " + gecenOlcum + "/" + kalanOlcum + ")" + (not.isEmpty() ? " " + not : ""));
			ozetYaz(sonuclar, secilen.size(), secimYazi, System.currentTimeMillis() - basla, false);
		}
		String ozet = ozetYaz(sonuclar, secilen.size(), secimYazi, System.currentTimeMillis() - basla, true);
		System.out.println(ozet);
		List<String> kirmizi = sonuclar.stream().filter(s -> s.durum.kirmizi()).map(s -> s.ad + " " + s.durum.yazi).toList();
		if (!kirmizi.isEmpty()) {
			throw new AssertionError(kirmizi.size() + " test başarısız: " + String.join(", ", kirmizi)
					+ " (özet: build/run/clientGameTest/test-ozeti.txt)");
		}
	}

	// --- Seçim -----------------------------------------------------------------------------------------------------

	private static String varsayilanSecim() {
		if (System.getProperty("sampiyonlar.vadiUret") != null) return "VadiUreticiTest";
		if (System.getProperty("sampiyonlar.harita") != null) return "HaritaTest";
		return "@gece";
	}

	static List<Class<?>> sec(String secim, Map<String, Class<?>> hepsi) {
		if (secim.isEmpty()) secim = varsayilanSecim();
		LinkedHashSet<Class<?>> sonuc = new LinkedHashSet<>();
		Set<Class<?>> cikar = new java.util.HashSet<>();
		List<String> bilinmeyen = new ArrayList<>();
		for (String parca : secim.split(",")) {
			String p = parca.trim();
			if (p.isEmpty()) continue;
			boolean eksi = p.startsWith("-");
			if (eksi) p = p.substring(1).trim();
			List<Class<?>> bunlar = new ArrayList<>();
			if (p.startsWith("@")) {
				String k = p.substring(1).toLowerCase(Locale.ROOT);
				if (k.equals("hepsi")) k = Katman.GECE;
				if (!KATMANLAR.contains(k)) {
					bilinmeyen.add(p);
					continue;
				}
				for (Class<?> c : katmanSirasiyla(hepsi)) if (katmanda(katman(c), k)) bunlar.add(c);
			} else {
				Class<?> c = hepsi.get(p);
				if (c == null) c = hepsi.get(p + "Test");
				if (c == null) {
					bilinmeyen.add(p);
					continue;
				}
				bunlar.add(c);
			}
			if (eksi) cikar.addAll(bunlar);
			else sonuc.addAll(bunlar);
		}
		if (!bilinmeyen.isEmpty()) {
			throw new IllegalArgumentException("Bilinmeyen test/katman: " + bilinmeyen + ". Katmanlar: @hizli, @orta, @gece, @elle, @deneme. Testler: "
					+ new TreeSet<>(hepsi.keySet()));
		}
		sonuc.removeAll(cikar);
		return new ArrayList<>(sonuc);
	}

	private static long sonTohum;

	/**
	 * T: testler arası sızıntı avı. {@code ters}: ters sıra; {@code karisik}: rastgele (tohum log'a yazılır);
	 * {@code karisik:<tohum>}: aynı karışık sırayı yeniden üretir.
	 */
	static List<Class<?>> sirala(List<Class<?>> secilen, String sira) {
		List<Class<?>> l = new ArrayList<>(secilen);
		if (sira.equals("ters")) {
			java.util.Collections.reverse(l);
		} else if (sira.startsWith("karisik")) {
			int iki = sira.indexOf(':');
			sonTohum = iki >= 0 ? Long.parseLong(sira.substring(iki + 1).trim()) : System.nanoTime();
			java.util.Collections.shuffle(l, new java.util.Random(sonTohum));
		} else if (!sira.equals("normal")) {
			throw new IllegalArgumentException("Bilinmeyen -PtestSira: " + sira + " (ters, karisik, karisik:<tohum>)");
		}
		return l;
	}

	/** {@code istenen} katmanı koşarken {@code testinKatmani} girer mi (katmanlar birikimli: @orta ⊃ @hizli). */
	static boolean katmanda(String testinKatmani, String istenen) {
		return switch (istenen) {
			case Katman.HIZLI -> testinKatmani.equals(Katman.HIZLI);
			case Katman.ORTA -> testinKatmani.equals(Katman.HIZLI) || testinKatmani.equals(Katman.ORTA);
			case Katman.GECE -> !testinKatmani.equals(Katman.ELLE) && !testinKatmani.equals(Katman.DENEME);
			default -> testinKatmani.equals(istenen);
		};
	}

	/** Hızlılar önce (erken geri bildirim), katman içinde ada göre. */
	private static List<Class<?>> katmanSirasiyla(Map<String, Class<?>> hepsi) {
		return hepsi.values().stream()
				.sorted(Comparator.<Class<?>>comparingInt(c -> KATMANLAR.indexOf(katman(c))).thenComparing(Class::getSimpleName))
				.toList();
	}

	static String katman(Class<?> c) {
		Katman k = c.getAnnotation(Katman.class);
		if (k == null) return Katman.ORTA;
		if (!KATMANLAR.contains(k.value())) throw new IllegalStateException(c.getSimpleName() + ": bilinmeyen katman " + k.value());
		return k.value();
	}

	// --- Keşif -----------------------------------------------------------------------------------------------------

	/** Paketteki bütün {@code *Test} sınıfları (ad → sınıf). Sınıf klasörü ya da jar. */
	static Map<String, Class<?>> testleriBul() {
		Map<String, Class<?>> testler = new java.util.TreeMap<>();
		String yol = PAKET.replace('.', '/');
		try {
			for (URL url : java.util.Collections.list(TumTestler.class.getClassLoader().getResources(yol))) {
				URI uri = url.toURI();
				if (uri.getScheme().equals("jar")) {
					FileSystem fs;
					try {
						fs = FileSystems.newFileSystem(uri, Map.of());
					} catch (java.nio.file.FileSystemAlreadyExistsException e) {
						fs = FileSystems.getFileSystem(uri);
					}
					ekle(fs.getPath(yol), testler);
				} else {
					ekle(Path.of(uri), testler);
				}
			}
		} catch (Exception e) {
			throw new IllegalStateException("Test sınıfları bulunamadı", e);
		}
		if (testler.isEmpty()) throw new IllegalStateException("Hiç test sınıfı bulunamadı (" + yol + ")");
		return testler;
	}

	private static void ekle(Path klasor, Map<String, Class<?>> testler) throws IOException {
		if (!Files.isDirectory(klasor)) return;
		try (Stream<Path> s = Files.list(klasor)) {
			for (Path p : s.toList()) {
				String dosya = p.getFileName().toString();
				if (!dosya.endsWith("Test.class") || dosya.contains("$")) continue;
				String ad = dosya.substring(0, dosya.length() - ".class".length());
				Class<?> c;
				try {
					c = Class.forName(PAKET + "." + ad, false, TumTestler.class.getClassLoader());
				} catch (ClassNotFoundException e) {
					continue;
				}
				if (c == TumTestler.class || !FabricClientGameTest.class.isAssignableFrom(c) || Modifier.isAbstract(c.getModifiers())) continue;
				testler.put(ad, c);
			}
		}
	}

	// --- Testler arası -------------------------------------------------------------------------------------------------

	private static void hazirla(ClientGameTestContext context) {
		TestSifirla.hepsi(context);
		opListesiniBosalt();
		context.restoreDefaultGameOptions();
		// T5: istemci testinde sunucu istemci karesine kilitli. Vanilya 10 dk girişsiz kalınca (ya da pencere simge
		// durumundayken) 10 fps'ye iner → sunucu 10 tps koşar, süreler ikiye katlanır, zamanlama ölçümleri kayar (Ar-Ge 3).
		// restoreDefaultGameOptions bunu geri açtığı için her testten önce.
		context.runOnClient(mc -> {
			mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
			if (mc.getWindow().isIconified()) org.lwjgl.sdl.SDLVideo.SDL_RestoreWindow(mc.getWindow().handle());
		});
	}

	/**
	 * Op listesi testler arasında sızmasın (F36, PaketDogrulamaTest'in "kararsız"lığının kök nedeni): tek oyunculu testin
	 * {@code op} komutu / {@code PlayerList.op} oyun klasöründeki {@code ops.json}'a yazar ve her test dünyasında oyuncu aynı
	 * (Player0 UUID'si). Sonra açılan ayrılmış sunucu aynı dosyayı okur: oyuncu baştan op olur, "op olmayan takımsız
	 * oyuncu" ölçümü düşer. Paralel testte sıraya bağlıydı (LobiTest / VadiDisiSampiyon*Test önce koştuysa), tek başına
	 * koşu temiz klasörde geçtiği için "yükte düştü" sanılıyordu. Her testten önce liste boşalır (sunucu kapalıyken).
	 */
	private static void opListesiniBosalt() {
		Path ops = FabricLoader.getInstance().getGameDir().resolve("ops.json");
		try {
			if (Files.exists(ops) && !Files.readString(ops).strip().equals("[]")) {
				yaz("ops.json önceki testten dolu kaldı, boşaltıldı");
				Files.writeString(ops, "[]", StandardCharsets.UTF_8);
			}
		} catch (IOException e) {
			yaz("ops.json boşaltılamadı: " + e);
		}
	}

	/**
	 * Fabric koşucusunun test sonu durumunu sağlar (tuşlar bırakılmış, pencere boyu, imleç ortada, dünya kapalı, ana
	 * ekran). @return test bir şey açık bıraktıysa açıklaması, temizse null
	 */
	private static String toparla(ClientGameTestContext context) {
		if (context.getInput() instanceof TestInputImpl girdi) girdi.clearKeysDown();
		context.runOnClient(mc -> ((WindowHooks) (Object) mc.getWindow()).fabric_resetSize());
		if (context.getInput() instanceof TestInputImpl girdi) {
			int w = context.computeOnClient(mc -> mc.getWindow().getScreenWidth());
			int h = context.computeOnClient(mc -> mc.getWindow().getScreenHeight());
			girdi.setCursorPos(w * 0.5, h * 0.5);
		}
		String kalinti = null;
		boolean dunyada = context.computeOnClient(mc -> mc.level != null || mc.getSingleplayerServer() != null) || ThreadingImpl.isServerRunning;
		if (dunyada) {
			kalinti = "test dünyayı açık bıraktı (kapatıldı)";
			context.runOnClient(mc -> {
				if (mc.level != null) {
					mc.level.disconnect(Component.translatable("menu.savingLevel"));
					mc.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")), false);
				}
			});
			// Fabric'in TestSingleplayerContext.close()'u gibi: sunucu iş parçacığı da bitsin
			context.waitFor(mc -> mc.level == null && mc.getSingleplayerServer() == null && !ThreadingImpl.isServerRunning, 20 * 120);
			context.waitTicks(1);
		}
		if (ThreadingImpl.isServerRunning) {
			throw new IllegalStateException("sunucu hâlâ açık");
		}
		boolean anaEkran = context.computeOnClient(mc -> mc.gui.screen() instanceof TitleScreen);
		if (!anaEkran) {
			context.setScreen(TitleScreen::new);
			if (kalinti == null) kalinti = "test ana ekranda bitmedi";
		}
		return kalinti;
	}

	// --- Özet --------------------------------------------------------------------------------------------------------

	private static String ozetYaz(List<Sonuc> sonuclar, int toplam, String secim, long ms, boolean bitti) {
		StringBuilder sb = new StringBuilder();
		sb.append("Test özeti — ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")))
				.append(", seçim: ").append(secim).append(", ").append(sonuclar.size()).append('/').append(toplam).append(" test, ")
				.append(sure(ms)).append(bitti ? "" : " (SÜRÜYOR)").append('\n');
		sb.append(String.format(Locale.ROOT, "%-9s %-22s %-7s %10s %7s  %s%n", "DURUM", "TEST", "KATMAN", "ÖLÇÜM +/-", "SÜRE", "NOT"));
		int[] say = new int[Durum.values().length];
		for (Sonuc s : sonuclar) {
			say[s.durum.ordinal()]++;
			String olcum = s.gecen + s.kalan == 0 ? "-" : s.gecen + "/" + s.kalan;
			sb.append(String.format(Locale.ROOT, "%-9s %-22s %-7s %10s %7s  %s%n", s.durum.yazi, s.ad, s.katman, olcum, sure(s.ms),
					s.not.length() > 200 ? s.not.substring(0, 200) + "…" : s.not));
		}
		sb.append(String.format(Locale.ROOT, "Toplam: %d geçti, %d düştü, %d atlandı, %d atlandı (hata sayılır), %d koşmadı%n",
				say[Durum.GECTI.ordinal()], say[Durum.DUSTU.ordinal()], say[Durum.ATLANDI.ordinal()], say[Durum.HATA.ordinal()],
				say[Durum.KOSMADI.ordinal()]));
		String metin = sb.toString();
		try {
			Files.writeString(FabricLoader.getInstance().getGameDir().resolve("test-ozeti.txt"), metin, StandardCharsets.UTF_8);
		} catch (IOException e) {
			yaz("test-ozeti.txt yazılamadı: " + e);
		}
		return metin;
	}

	private static String sure(long ms) {
		long sn = Math.round(ms / 1000.0);
		return sn / 60 + ":" + String.format(Locale.ROOT, "%02d", sn % 60);
	}

	private static String ilkSatir(Throwable t) {
		String m = t.getMessage();
		String s = t.getClass().getSimpleName() + (m == null ? "" : ": " + m);
		int nl = s.indexOf('\n');
		return nl < 0 ? s : s.substring(0, nl);
	}

	private static String yigin(Throwable t) {
		StringWriter w = new StringWriter();
		t.printStackTrace(new PrintWriter(w));
		return w.toString();
	}

	private static void yaz(String s) {
		System.out.println("[TESTLER] " + s);
	}
}
