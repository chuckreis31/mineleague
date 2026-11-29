package com.kuzencraft.sampiyonlar.mac.yerlesim;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;

/**
 * Vadi'ye giriş kapıları (kullanıcı isteği, 21 Kasım 2026): sunucu sahibinin elle bariyerle kapattığı bir açıklık maç yokken
 * açık (giriş yolu), maç sürerken (seçimden maç sonuna, {@link VadiSiniri} mantıksal sınırıyla aynı aralık) yine bariyerle dolu.
 * <ul>
 *   <li>Kayıt: {@code /vadi kapi ekle <köşe> <köşe>} kutudaki <b>bariyer</b> bloklarını kapı hücresi olarak kaydeder (kutudaki
 *       başka bloklara dokunulmaz); {@code liste}, {@code temizle}. Dünya klasöründe {@code mineleague/kapilar.json} (dünya
 *       koordinatı + boyut; yerleşim kaldırılınca da durur, gerekirse {@code temizle}).</li>
 *   <li>Eşitleme: saniyede bir, yalnız <b>yüklü</b> parçalardaki hücreler (parça yüklemez): maç yokken bariyer → hava, maçta
 *       değiştirilebilir hücre ({@link VadiSiniri#degistirilir}) → bariyer. Sunucu yeniden açılınca ya da parça sonradan yüklenince
 *       ilk eşitlemede doğru hâle gelir. Hücre halka sütunundaysa maç başı onarımı da doldurur (aynı sonuç).</li>
 * </ul>
 */
public final class VadiKapilari {
	private VadiKapilari() {}

	/** Kayıtlı hücre sınırı (yanlış kutu bütün halkayı kapı yapmasın). */
	public static final int EN_COK_HUCRE = 8192;
	/** Kayıt kutusunun en çok hacmi (blok). */
	public static final int EN_COK_HACIM = 262_144;
	private static final int ARALIK = 20;
	private static final int BAYRAK = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;
	private static final String DOSYA = "kapilar.json";

	/** Bir kapı: boyut + hücreler (dünya koordinatı). */
	public record Kapi(ResourceKey<Level> boyut, List<BlockPos> hucreler) {}

	private static @Nullable List<Kapi> kapilar;
	private static @Nullable Path yuklenen;
	/** Testler: eşitlemede değişen blok sayısı (toplam). */
	public static int degisen;

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(sv -> {
			if (sv.getTickCount() % ARALIK == 0) esitle(sv);
		});
	}

	/** Kapılar şu an kapalı mı olmalı: maç sürüyor (seçimden maç sonuna). */
	public static boolean kapaliOlmali() {
		return Mac.asama() != Mac.Asama.BEKLEME;
	}

	/** Bütün kapıları maç durumuna getirir (yalnız yüklü parçalar). @return değişen blok sayısı */
	public static int esitle(MinecraftServer sv) {
		List<Kapi> l = kapilar(sv);
		if (l.isEmpty() || Insaci.calisiyor()) return 0;
		boolean kapali = kapaliOlmali();
		int n = 0;
		for (Kapi k : l) {
			ServerLevel level = sv.getLevel(k.boyut());
			if (level == null) continue;
			for (BlockPos p : k.hucreler()) {
				if (!level.isLoaded(p)) continue;
				var s = level.getBlockState(p);
				if (kapali) {
					if (!VadiSiniri.degistirilir(s)) continue;
					level.setBlock(p, Blocks.BARRIER.defaultBlockState(), BAYRAK);
				} else {
					if (!s.is(Blocks.BARRIER)) continue;
					level.setBlock(p, Blocks.AIR.defaultBlockState(), BAYRAK);
				}
				n++;
			}
		}
		degisen += n;
		return n;
	}

	// --- Kayıt -----------------------------------------------------------------------------------------------------------

	/**
	 * Kutudaki (başka kapıda olmayan) bariyerleri yeni kapı olarak ekler; eklenen hücre sayısı {@code sayi[0]}'a yazılır.
	 * @return hata kodu ({@link Ceviri#kod}) ya da null
	 */
	public static @Nullable String ekle(ServerLevel level, BlockPos a, BlockPos b, int[] sayi) {
		BoundingBox kutu = BoundingBox.fromCorners(a, b);
		long hacim = (long) kutu.getXSpan() * kutu.getYSpan() * kutu.getZSpan();
		if (hacim > EN_COK_HACIM) return Ceviri.kod("sampiyonlar.vadi.kapi_buyuk", String.valueOf(hacim), String.valueOf(EN_COK_HACIM));
		MinecraftServer sv = level.getServer();
		List<Kapi> l = new ArrayList<>(kapilar(sv));
		int toplam = 0;
		for (Kapi k : l) toplam += k.hucreler().size();
		List<BlockPos> hucreler = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(a, b)) {
			if (!level.getBlockState(p).is(Blocks.BARRIER)) continue;
			boolean var = false;
			for (Kapi k : l) if (k.boyut().equals(level.dimension()) && k.hucreler().contains(p)) var = true;
			if (!var) hucreler.add(p.immutable());
		}
		if (hucreler.isEmpty()) return Ceviri.kod("sampiyonlar.vadi.kapi_bariyer_yok");
		if (toplam + hucreler.size() > EN_COK_HUCRE)
			return Ceviri.kod("sampiyonlar.vadi.kapi_cok", String.valueOf(toplam + hucreler.size()), String.valueOf(EN_COK_HUCRE));
		l.add(new Kapi(level.dimension(), List.copyOf(hucreler)));
		kaydet(sv, l);
		sayi[0] = hucreler.size();
		return null;
	}

	/** Bütün kapı kayıtlarını siler; açık hücreler yeniden bariyerle dolar (elle konduğu gibi kalıcı duvar olur). @return kapı sayısı */
	public static int temizle(MinecraftServer sv) {
		List<Kapi> l = kapilar(sv);
		int n = 0;
		for (Kapi k : l) {
			ServerLevel level = sv.getLevel(k.boyut());
			if (level == null) continue;
			for (BlockPos p : k.hucreler()) {
				if (VadiSiniri.degistirilir(level.getBlockState(p))) level.setBlock(p, Blocks.BARRIER.defaultBlockState(), BAYRAK);
			}
			n++;
		}
		kaydet(sv, List.of());
		return n;
	}

	/** Kayıtlı kapılar (dünya klasöründen, önbellekli). */
	public static List<Kapi> kapilar(MinecraftServer sv) {
		Path dosya = dosya(sv);
		if (kapilar != null && dosya.equals(yuklenen)) return kapilar;
		yuklenen = dosya;
		kapilar = oku(dosya);
		return kapilar;
	}

	private static Path dosya(MinecraftServer sv) {
		return sv.getWorldPath(LevelResource.ROOT).resolve("mineleague").resolve(DOSYA);
	}

	private static List<Kapi> oku(Path dosya) {
		if (Files.notExists(dosya)) return List.of();
		List<Kapi> l = new ArrayList<>();
		try {
			JsonElement e = JsonParser.parseString(Files.readString(dosya, StandardCharsets.UTF_8));
			for (JsonElement x : e.getAsJsonObject().getAsJsonArray("kapilar")) {
				JsonObject o = x.getAsJsonObject();
				ResourceKey<Level> boyut = ResourceKey.create(Registries.DIMENSION, Identifier.parse(o.get("boyut").getAsString()));
				List<BlockPos> h = new ArrayList<>();
				for (JsonElement p : o.getAsJsonArray("hucreler")) {
					JsonArray d = p.getAsJsonArray();
					h.add(new BlockPos(d.get(0).getAsInt(), d.get(1).getAsInt(), d.get(2).getAsInt()));
				}
				l.add(new Kapi(boyut, List.copyOf(h)));
			}
		} catch (IOException | RuntimeException ex) {
			Sampiyonlar.LOGGER.error("Vadi kapıları okunamadı ({}); kapı yok sayılıyor", dosya, ex);
			return List.of();
		}
		return List.copyOf(l);
	}

	private static void kaydet(MinecraftServer sv, List<Kapi> l) {
		Path dosya = dosya(sv);
		JsonObject kok = new JsonObject();
		kok.addProperty("_aciklama", "Vadi giriş kapıları (/vadi kapi): maç yokken bu hücreler açık (hava), maçta bariyer.");
		JsonArray d = new JsonArray();
		for (Kapi k : l) {
			JsonObject o = new JsonObject();
			o.addProperty("boyut", k.boyut().identifier().toString());
			JsonArray h = new JsonArray();
			for (BlockPos p : k.hucreler()) {
				JsonArray c = new JsonArray();
				c.add(p.getX());
				c.add(p.getY());
				c.add(p.getZ());
				h.add(c);
			}
			o.add("hucreler", h);
			d.add(o);
		}
		kok.add("kapilar", d);
		try {
			Files.createDirectories(dosya.getParent());
			Files.writeString(dosya, kok.toString(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			Sampiyonlar.LOGGER.error("Vadi kapıları yazılamadı ({})", dosya, e);
		}
		yuklenen = dosya;
		kapilar = List.copyOf(l);
	}

	static {
		MacDurumu.sunucuDurunca("VadiKapilari", () -> {
			kapilar = null;
			yuklenen = null;
		});
		MacDurumu.kanca("VadiKapilari.test", () -> degisen = 0);
	}
}
