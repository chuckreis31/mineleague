package com.kuzencraft.sampiyonlar.client.model;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.server.packs.resources.Resource;

/**
 * Model ile dokusu uyuşuyor mu (açılışta değil, test / önizleme): Java'daki {@code texOffs} + kutu ölçüleri ile
 * {@code araclar/model/<id>.py}'nin boyadığı yerler elle eşlenir; biri değişip öbürü unutulunca doku kayar. Pişmiş modelin
 * (ek parça, gövde, birinci şahıs kolu; ortak kurucuların eklediği parçalar dahil) her yüzünün doku dikdörtgeni toplanır:
 * <ul>
 *   <li><b>çakışma:</b> farklı kutuların yüzleri dokuda üst üste biniyor (aynı ölçülü kutuların aynı yeri paylaşması, ör. sağ /
 *       sol ayna, serbest);</li>
 *   <li><b>boyanmamış yüz:</b> yüzün dikdörtgeninde hiç opak piksel yok (betik o kutuyu boyamıyor ya da başka yere boyuyor);</li>
 *   <li><b>taşma:</b> yüz dokunun dışında.</li>
 * </ul>
 * {@code ModelAltyapiTest} bütün kayıtlı modellerde çağırır (sorun = test düşer, satırlar özette).
 */
public final class DokuDenetimi {
	private DokuDenetimi() {}

	private record Yuz(String kutu, int yon, float u0, float v0, float u1, float v1) {}

	/** Sorunlar (boşsa uyumlu). İstemci iş parçacığında çağrılır (kaynak yöneticisi). */
	public static List<String> denetle(ModelKaydi k) {
		List<Yuz> yuzler = new ArrayList<>();
		if (k.ek != null) topla("ek", k.ek.root(), yuzler);
		if (k.govde != null) topla("govde", k.govde.root(), yuzler);
		if (k.birinciSahisKolu != null) {
			for (Model.Simple kol : k.birinciSahisKolu) topla("birinci", kol.root(), yuzler);
		}
		List<String> sorun = new ArrayList<>();
		int en, boy;
		boolean[] opak;
		Optional<Resource> kaynak = Minecraft.getInstance().getResourceManager().getResource(k.doku);
		if (kaynak.isEmpty()) {
			sorun.add(k.sampiyon + ": doku yok (" + k.doku + "): python araclar/modeller.py " + k.sampiyon);
			return sorun;
		}
		try (InputStream in = kaynak.get().open(); NativeImage img = NativeImage.read(in)) {
			en = img.getWidth();
			boy = img.getHeight();
			opak = new boolean[en * boy];
			for (int y = 0; y < boy; y++) {
				for (int x = 0; x < en; x++) opak[y * en + x] = (img.getPixel(x, y) >>> 24) != 0;
			}
		} catch (Exception e) {
			sorun.add(k.sampiyon + ": doku okunamadı: " + e);
			return sorun;
		}
		// Taşma ve boyanmamış yüz
		for (Yuz y : yuzler) {
			if (alan(y) <= 0) continue;
			if (y.u0 < -1e-4F || y.v0 < -1e-4F || y.u1 > 1.0001F || y.v1 > 1.0001F) {
				sorun.add(k.sampiyon + ": " + y.kutu + " " + YONLER[y.yon] + " yüzü dokunun dışında (" + px(y, en, boy) + ")");
				continue;
			}
			int x0 = Math.round(y.u0 * en), x1 = Math.max(x0 + 1, Math.round(y.u1 * en));
			int y0 = Math.round(y.v0 * boy), y1 = Math.max(y0 + 1, Math.round(y.v1 * boy));
			boolean dolu = false;
			for (int yy = y0; yy < Math.min(y1, boy) && !dolu; yy++) {
				for (int xx = x0; xx < Math.min(x1, en); xx++) {
					if (opak[yy * en + xx]) {
						dolu = true;
						break;
					}
				}
			}
			if (!dolu) sorun.add(k.sampiyon + ": " + y.kutu + " " + YONLER[y.yon] + " yüzü boyanmamış (" + px(y, en, boy) + ")");
		}
		// Çakışma (kutu çifti başına bir satır)
		Set<String> ciftler = new LinkedHashSet<>();
		float esik = 0.25F / (en * (float) boy); // çeyrek doku pikselinden küçük örtüşme sayılmaz
		for (int i = 0; i < yuzler.size(); i++) {
			Yuz a = yuzler.get(i);
			if (alan(a) <= 0) continue;
			for (int j = i + 1; j < yuzler.size(); j++) {
				Yuz b = yuzler.get(j);
				if (alan(b) <= 0 || a.kutu.equals(b.kutu)) continue;
				if (a.u0 == b.u0 && a.v0 == b.v0 && a.u1 == b.u1 && a.v1 == b.v1) continue; // aynı yer: paylaşım (ayna, aynı ölçülü parça)
				float ox = Math.min(a.u1, b.u1) - Math.max(a.u0, b.u0), oy = Math.min(a.v1, b.v1) - Math.max(a.v0, b.v0);
				if (ox > 0 && oy > 0 && ox * oy > esik) {
					String cift = a.kutu.compareTo(b.kutu) < 0 ? a.kutu + " ↔ " + b.kutu : b.kutu + " ↔ " + a.kutu;
					if (ciftler.add(cift)) sorun.add(k.sampiyon + ": doku çakışması " + cift + " (" + px(a, en, boy) + " / " + px(b, en, boy) + ")");
				}
			}
		}
		return sorun;
	}

	/** Denetlenen yüz sayısı (test: denetimin gerçekten bir şey taradığını göstermek için). */
	public static int yuzSayisi(ModelKaydi k) {
		List<Yuz> yuzler = new ArrayList<>();
		if (k.ek != null) topla("ek", k.ek.root(), yuzler);
		if (k.govde != null) topla("govde", k.govde.root(), yuzler);
		if (k.birinciSahisKolu != null) {
			for (Model.Simple kol : k.birinciSahisKolu) topla("birinci", kol.root(), yuzler);
		}
		return yuzler.size();
	}

	private static final String[] YONLER = {"alt", "üst", "batı", "kuzey", "doğu", "güney"};

	private static void topla(String kok, ModelPart parca, List<Yuz> out) {
		parca.visit(new PoseStack(), (poz, yol, i, kup) -> {
			String ad = kok + (yol.isEmpty() ? "" : yol) + "#" + i;
			for (ModelPart.Polygon p : kup.polygons) {
				float u0 = Float.MAX_VALUE, v0 = Float.MAX_VALUE, u1 = -Float.MAX_VALUE, v1 = -Float.MAX_VALUE;
				for (ModelPart.Vertex v : p.vertices()) {
					u0 = Math.min(u0, v.u());
					v0 = Math.min(v0, v.v());
					u1 = Math.max(u1, v.u());
					v1 = Math.max(v1, v.v());
				}
				out.add(new Yuz(ad, yon(p), u0, v0, u1, v1));
			}
		});
	}

	private static int yon(ModelPart.Polygon p) {
		float x = p.normal().x(), y = p.normal().y(), z = p.normal().z();
		if (y < -0.5F) return 1; // MC'de y aşağı: −y normali "üst"
		if (y > 0.5F) return 0;
		if (x < -0.5F) return 2;
		if (x > 0.5F) return 4;
		return z < 0 ? 3 : 5;
	}

	private static float alan(Yuz y) {
		return (y.u1 - y.u0) * (y.v1 - y.v0);
	}

	private static String px(Yuz y, int en, int boy) {
		return String.format(java.util.Locale.ROOT, "%.1f,%.1f-%.1f,%.1f px", y.u0 * en, y.v0 * boy, y.u1 * en, y.v1 * boy);
	}
}
