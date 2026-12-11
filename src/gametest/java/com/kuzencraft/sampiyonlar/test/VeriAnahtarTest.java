package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.nio.file.FileSystem;
import java.nio.file.FileSystemAlreadyExistsException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceInterpreter;
import org.objectweb.asm.tree.analysis.SourceValue;

/**
 * Ar-Ge 9 Ç7 / Ar-Ge 15 F37: json'da olmayan yetenek anahtarı kodda sessizce 0 okunur ({@code LolVeri.Yetenek.d}); yazım
 * hatası (ör. {@code "hasar"} yerine {@code "hsar"}) hiçbir testte düşmeden yeteneği sıfırlardı. Bu test şampiyon
 * sınıflarının bayt kodunu tarar (iç sınıflar ve lambda'lar dahil) ve her sabit anahtarlı okumanın o şampiyonun
 * json'unda bulunduğunu denetler:
 * <ul>
 *   <li>{@code durum.d / blok / tick(slot, "anahtar")} ({@code PlayerState}): slot sabitse o yetenekte, değişkense
 *       dört yetenekten birinde;</li>
 *   <li>{@code veri.pasif.d / blok("anahtar")} ve {@code veri.yetenek(n).d / blok("anahtar")} ({@code LolVeri.Yetenek}).</li>
 * </ul>
 * Ayrıca her kayıtlı şampiyonun json kaydı ve dört yeteneği var mı. Dünya açmaz (HIZLI, birkaç saniye).
 */
@Katman(Katman.HIZLI)
public class VeriAnahtarTest extends TestTabani {
	private static final String PAKET = "com/kuzencraft/sampiyonlar/champion/champions";
	private static final String DURUM = "com/kuzencraft/sampiyonlar/champion/PlayerState";
	private static final String YETENEK = "com/kuzencraft/sampiyonlar/stat/LolVeri$Yetenek";
	private static final String SAMPIYON = "com/kuzencraft/sampiyonlar/stat/LolVeri$Sampiyon";
	/** Slot değişken (parametre, döngü): anahtar dört yetenekten birinde olmalı. */
	private static final int HER_SLOT = -1;
	private static final int PASIF = -2;

	/** Bir okuma: hangi sınıfta, hangi slot (ya da HER_SLOT / PASIF), hangi anahtar. */
	record Okuma(String sinif, int slot, String anahtar) {}

	public VeriAnahtarTest() {
		super("VERIANAHTAR");
		bicim = "%.0f";
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		this.c = context;
		Map<String, String> sinifSampiyon = new HashMap<>(); // dış sınıfın iç adı → şampiyon kimliği
		int eksikKayit = 0;
		for (Champion ch : ChampionRegistry.all()) {
			if (!ch.getClass().getName().startsWith(PAKET.replace('/', '.'))) continue; // test kaydı (Kukla vb.)
			sinifSampiyon.put(ch.getClass().getName().replace('.', '/'), ch.id());
			LolVeri.Sampiyon v = LolVeri.get(ch.id());
			boolean tam = v != null;
			for (int i = 0; tam && i < 4; i++) tam = v.yetenek(i) != null;
			if (!tam) {
				eksikKayit++;
				satir("json kaydı ya da dört yeteneği eksik: " + ch.id());
			}
		}
		kontrol("her kayitli sampiyonun json kaydi ve 4 yetenegi var (" + sinifSampiyon.size() + " sampiyon)", eksikKayit, eksikKayit == 0);

		List<Okuma> okumalar = new ArrayList<>();
		int sinifSayisi = 0;
		for (Map.Entry<String, byte[]> e : siniflar().entrySet()) {
			String dis = e.getKey().contains("$") ? e.getKey().substring(0, e.getKey().indexOf('$')) : e.getKey();
			if (!sinifSampiyon.containsKey(dis)) continue; // ortak yardımcı (Veri kayıtları vb. iç sınıflar dışı)
			sinifSayisi++;
			tara(e.getKey(), e.getValue(), okumalar);
		}
		kontrol("taranan sinif (ic siniflar dahil)", sinifSayisi, sinifSayisi >= sinifSampiyon.size());
		// 1800'ü aşkın okuma var (Kasım 2026); tarama bozulup boş dönerse test de "temiz" görünmesin
		kontrol("bulunan sabit anahtarli okuma", okumalar.size(), okumalar.size() > 1000);

		Set<String> eksik = new TreeSet<>();
		for (Okuma o : okumalar) {
			String dis = o.sinif.contains("$") ? o.sinif.substring(0, o.sinif.indexOf('$')) : o.sinif;
			String id = sinifSampiyon.get(dis);
			LolVeri.Sampiyon v = LolVeri.get(id);
			if (v == null) continue; // yukarıda sayıldı
			boolean var = switch (o.slot) {
				case PASIF -> v.pasif.var(o.anahtar);
				case HER_SLOT -> herhangi(v, o.anahtar);
				// Dönüşümlü şampiyon (Parti 21, champion/Donusum): durum.d(Q, ...) ikinci formda yetenekler[4 + Q]'yu okur
				default -> o.slot < v.yetenekSayisi() && v.yetenek(o.slot).var(o.anahtar)
						|| o.slot < 3 && v.yetenekSayisi() > com.kuzencraft.sampiyonlar.champion.Donusum.VERI_BASI + o.slot
								&& v.yetenek(com.kuzencraft.sampiyonlar.champion.Donusum.VERI_BASI + o.slot).var(o.anahtar);
			};
			if (!var) {
				String yer = o.slot == PASIF ? "pasif" : o.slot == HER_SLOT ? "herhangi yetenek" : "yetenek " + o.slot;
				eksik.add(id + " → " + yer + ": \"" + o.anahtar + "\" (" + o.sinif.substring(o.sinif.lastIndexOf('/') + 1) + ")");
			}
		}
		for (String s : eksik) satir("json'da yok: " + s);
		kontrol("kodun okudugu her yetenek anahtari json'da var (eksik)", eksik.size(), eksik.isEmpty());
		bitir("Veri anahtarı");
	}

	/** Bir sınıfın bütün metotlarında PlayerState/LolVeri.Yetenek okumalarını bulur. */
	private static void tara(String ad, byte[] bayt, List<Okuma> okumalar) {
		ClassNode cn = new ClassNode();
		new ClassReader(bayt).accept(cn, 0);
		for (MethodNode m : cn.methods) {
			if (m.instructions.size() == 0) continue;
			Frame<SourceValue>[] kareler = null;
			for (AbstractInsnNode i : m.instructions) {
				if (!(i instanceof MethodInsnNode mi)) continue;
				boolean durumOkuma = mi.owner.equals(DURUM) && mi.desc.equals(mi.name.equals("tick") ? "(ILjava/lang/String;)I" : "(ILjava/lang/String;)D")
						&& (mi.name.equals("d") || mi.name.equals("blok") || mi.name.equals("tick"));
				boolean yetenekOkuma = mi.owner.equals(YETENEK) && (mi.name.equals("d") || mi.name.equals("blok"))
						&& mi.desc.startsWith("(Ljava/lang/String;");
				if (!durumOkuma && !yetenekOkuma) continue;
				if (kareler == null) {
					try {
						kareler = new Analyzer<>(new SourceInterpreter()).analyze(cn.name, m);
					} catch (AnalyzerException ex) {
						throw new IllegalStateException(ad + "." + m.name + " çözümlenemedi", ex);
					}
				}
				Frame<SourceValue> kare = kareler[m.instructions.indexOf(i)];
				if (kare == null) continue; // ulaşılmaz kod
				int argSayisi = org.objectweb.asm.Type.getArgumentCount(mi.desc);
				int ust = kare.getStackSize();
				// Yığında: [alıcı, arg0, arg1...]; durum: (slot, anahtar); yetenek: (anahtar[, derece])
				if (durumOkuma) {
					String anahtar = sabitMetin(kare.getStack(ust - 1));
					if (anahtar == null) continue;
					okumalar.add(new Okuma(ad, sabitSayi(kare.getStack(ust - 2)), anahtar));
				} else {
					String anahtar = sabitMetin(kare.getStack(ust - argSayisi));
					if (anahtar == null) continue;
					int slot = yetenekKaynagi(m, kareler, kare.getStack(ust - argSayisi - 1));
					if (slot != Integer.MIN_VALUE) okumalar.add(new Okuma(ad, slot, anahtar));
				}
			}
		}
	}

	/** Değer tek bir LDC "metin"den geliyorsa o metin. */
	private static String sabitMetin(SourceValue v) {
		if (v.insns.size() != 1) return null;
		return v.insns.iterator().next() instanceof LdcInsnNode l && l.cst instanceof String s ? s : null;
	}

	/** Değer tek bir tamsayı sabitinden geliyorsa o, değilse HER_SLOT. */
	private static int sabitSayi(SourceValue v) {
		if (v.insns.size() != 1) return HER_SLOT;
		AbstractInsnNode i = v.insns.iterator().next();
		if (i.getOpcode() >= Opcodes.ICONST_0 && i.getOpcode() <= Opcodes.ICONST_5) return i.getOpcode() - Opcodes.ICONST_0;
		if (i instanceof IntInsnNode n && (n.getOpcode() == Opcodes.BIPUSH || n.getOpcode() == Opcodes.SIPUSH)) return n.operand;
		if (i instanceof LdcInsnNode l && l.cst instanceof Integer n) return n;
		return HER_SLOT;
	}

	private static boolean herhangi(LolVeri.Sampiyon v, String anahtar) {
		for (int i = 0; i < v.yetenekSayisi(); i++) if (v.yetenek(i) != null && v.yetenek(i).var(anahtar)) return true;
		return false;
	}

	/**
	 * {@code LolVeri.Yetenek} alıcısı nereden: {@code .pasif} alanı → PASIF, {@code .yetenek(n)} → n (değişken → HER_SLOT);
	 * başka (yerel değişkende saklanmış vb.) → MIN_VALUE (atlanır).
	 */
	private static int yetenekKaynagi(MethodNode m, Frame<SourceValue>[] kareler, SourceValue alici) {
		if (alici.insns.size() != 1) return Integer.MIN_VALUE;
		AbstractInsnNode i = alici.insns.iterator().next();
		if (i instanceof FieldInsnNode f && f.owner.equals(SAMPIYON) && f.name.equals("pasif")) return PASIF;
		if (i instanceof MethodInsnNode mi && mi.owner.equals(SAMPIYON) && mi.name.equals("yetenek")) {
			Frame<SourceValue> k = kareler[m.instructions.indexOf(mi)];
			return k == null ? Integer.MIN_VALUE : sabitSayi(k.getStack(k.getStackSize() - 1));
		}
		return Integer.MIN_VALUE;
	}

	/** Şampiyon paketindeki bütün sınıf dosyaları (iç ad → bayt): sınıf klasörü ya da jar. */
	private static Map<String, byte[]> siniflar() {
		Map<String, byte[]> sonuc = new HashMap<>();
		try {
			for (URL url : Collections.list(VeriAnahtarTest.class.getClassLoader().getResources(PAKET))) {
				URI uri = url.toURI();
				Path klasor;
				if (uri.getScheme().equals("jar")) {
					FileSystem fs;
					try {
						fs = FileSystems.newFileSystem(uri, Map.of());
					} catch (FileSystemAlreadyExistsException ex) {
						fs = FileSystems.getFileSystem(uri);
					}
					klasor = fs.getPath(PAKET);
				} else {
					klasor = Path.of(uri);
				}
				if (!Files.isDirectory(klasor)) continue;
				try (Stream<Path> s = Files.list(klasor)) {
					for (Path p : s.toList()) {
						String dosya = p.getFileName().toString();
						if (!dosya.endsWith(".class")) continue;
						try (InputStream in = Files.newInputStream(p)) {
							sonuc.put(PAKET + "/" + dosya.substring(0, dosya.length() - 6), in.readAllBytes());
						}
					}
				}
			}
		} catch (IOException | java.net.URISyntaxException e) {
			throw new IllegalStateException("şampiyon sınıfları okunamadı", e);
		}
		return sonuc;
	}
}
