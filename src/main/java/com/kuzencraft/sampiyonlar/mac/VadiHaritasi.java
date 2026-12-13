package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mixin.EntityStorageErisim;
import com.kuzencraft.sampiyonlar.mixin.ServerLevelVarlikErisim;
import com.kuzencraft.sampiyonlar.mixin.VarlikYoneticisiErisim;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.EntityStorage;
import net.minecraft.world.level.chunk.storage.IOWorker;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;

/**
 * Hazır Sihirdar Vadisi haritası: {@code /vadi kur onay} bu haritayı Vadi boyutuna ({@link VadiBoyutu}) kurar.
 * <p>
 * Harita içerik setinindir ({@link HaritaTanimi}: paket adı, atıf, bütün noktalar). {@code lol} seti: Planet Minecraft'taki SR
 * haritası, {@code araclar/harita_paketle.py --icerik=lol} ile setin {@code data/sampiyonlar/vadi_haritasi/sr.bin} paketine
 * (1.16.1 biçimi) konur. Setin hazır haritası yoksa ({@code ozgun}, Iron Vale gelene kadar) {@code /vadi kur onay} bunu söyler. Kurulumda
 * her parça olduğu gibi Vadi boyutunun kayıt dosyalarına yazılır, oyun okurken DataFixer ile güncel sürüme çevirir. Blok blok
 * yerleştirme yok: 729 parça birkaç saniyede kurulur ve harita indirildiği gibi kalır. Üsler, koridorlar, kuleler, kamplar ve
 * çukurlar setin harita tanımındadır ({@link VadiNoktalari#vadiHaritasi()}); minimap dokusu da.
 * <p>
 * Kurulumdan önce Vadi boyutundaki herkes (maç dışında) eski yerine döner ve boyutun yüklü parçaları boşalana kadar beklenir;
 * yüklü bir parçanın üstüne yazılsaydı bellekteki eski hâli sonra dosyaya geri kaydedilirdi.
 */
public final class VadiHaritasi {
	/** Seçili haritanın paketinin jar yolu ({@link HaritaTanimi#paketYolu}); tanım yoksa olmayan bir dosya. */
	public static String kaynak() {
		return java.util.Objects.requireNonNullElse(HaritaTanimi.hazir().paketYolu(), HaritaTanimi.KLASOR + "paket.bin");
	}
	/** Paket alanının çevresinde temizlenen halka (parça): eski kurulumların (ör. VadiUretici) kalıntıları. */
	static final int TEMIZLIK_PAYI = 8;
	/** Yüklü parçaların boşalmasını en çok bu kadar bekle (tick). */
	private static final int BEKLEME_SINIRI = 20 * 30;

	public record Parca(int cx, int cz, byte sikistirma, byte[] veri) {}

	private static final class Is {
		final ServerLevel level;
		final List<Parca> parcalar;
		final CommandSourceStack kaynak;
		int bekleme;
		CompletableFuture<Void> yazma;
		final long baslangic = System.currentTimeMillis();

		Is(ServerLevel level, List<Parca> parcalar, CommandSourceStack kaynak) {
			this.level = level;
			this.parcalar = parcalar;
			this.kaynak = kaynak;
		}
	}

	/** Testler için: kurulumun varlık deposunu silmesini kapatır (0.34.6'daki davranışı ölçmek için). */
	public static boolean varlikDeposunuSil = true;

	private static Is is;
	private static boolean tickKayitli;

	private VadiHaritasi() {}

	/**
	 * Harita paketi modda var mı? (Setin hazır haritası yoksa hayır; geliştirme ortamında {@code araclar/harita_paketle.py}
	 * çalıştırılmamış olabilir.)
	 */
	public static boolean var() {
		if (!HaritaTanimi.tanimli()) return false;
		try (InputStream in = VadiHaritasi.class.getResourceAsStream(kaynak())) {
			return in != null;
		} catch (IOException e) {
			return false;
		}
	}

	public static List<Parca> oku() throws IOException {
		String kaynak = kaynak();
		try (InputStream ham = VadiHaritasi.class.getResourceAsStream(kaynak)) {
			if (ham == null) throw new IOException("harita paketi yok: " + kaynak);
			DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(ham));
			byte[] imza = new byte[4];
			in.readFully(imza);
			if (!"SRV1".equals(new String(imza, java.nio.charset.StandardCharsets.US_ASCII))) throw new IOException("bozuk harita paketi");
			int n = in.readInt();
			List<Parca> l = new ArrayList<>(n);
			for (int i = 0; i < n; i++) {
				int cx = in.readInt(), cz = in.readInt();
				byte s = in.readByte();
				byte[] veri = new byte[in.readInt()];
				in.readFully(veri);
				l.add(new Parca(cx, cz, s, veri));
			}
			return l;
		}
	}

	public static CompoundTag nbt(Parca p) throws IOException {
		InputStream in = new ByteArrayInputStream(p.veri());
		in = switch (p.sikistirma()) {
			case 1 -> new GZIPInputStream(in);
			case 2 -> new InflaterInputStream(in);
			case 3 -> in;
			default -> throw new IOException("bilinmeyen sıkıştırma " + p.sikistirma());
		};
		try (DataInputStream d = new DataInputStream(new java.io.BufferedInputStream(in))) {
			return NbtIo.read(d, NbtAccounter.unlimitedHeap());
		}
	}

	/** Yapımcı ve bağlantı (tıklanabilir; tanımın {@code kaynak} alanı). Kaynağı yazılmamış haritada boş. */
	public static Component atif() {
		HaritaTanimi t = HaritaTanimi.hazir();
		if (t.kaynakAdi() == null) return Component.empty();
		var m = Component.translatable("sampiyonlar.vadi.atif", t.kaynakAdi());
		if (t.kaynakAdres() == null) return m;
		return m.append(Component.translatable("sampiyonlar.vadi.atif_sayfa").setStyle(Style.EMPTY.withColor(ChatFormatting.AQUA).withUnderlined(true)
				.withClickEvent(new ClickEvent.OpenUrl(java.net.URI.create(t.kaynakAdres())))));
	}

	/** {@code /vadi kur}: ne yapacağını anlatır. */
	public static int bilgi(CommandSourceStack kaynak) {
		if (VadiBoyutu.seviye(kaynak.getServer()) == null) return boyutYok(kaynak);
		if (!HaritaTanimi.tanimli()) {
			kaynak.sendFailure(Component.translatable("sampiyonlar.vadi.hazir_yok"));
			return 0;
		}
		kaynak.sendSuccess(() -> Component.translatable(HaritaTanimi.hazir().metin("sampiyonlar.vadi.kur_bilgi")).append("\n").append(atif()), false);
		return 1;
	}

	private static int boyutYok(CommandSourceStack kaynak) {
		kaynak.sendFailure(Component.translatable("sampiyonlar.vadi.boyut_yok"));
		return 0;
	}

	/** {@code /vadi kur onay}. */
	public static int komut(CommandSourceStack kaynak) {
		String hata = baslat(kaynak);
		if (hata != null) {
			kaynak.sendFailure(com.kuzencraft.sampiyonlar.Ceviri.coz(hata));
			return 0;
		}
		kaynak.sendSuccess(() -> Component.translatable(HaritaTanimi.hazir().metin("sampiyonlar.vadi.kuruluyor")), true);
		return 1;
	}

	/** Kurulumu başlatır; hata varsa açıklamasını döndürür. */
	public static String baslat(CommandSourceStack kaynak) {
		MinecraftServer server = kaynak.getServer();
		ServerLevel level = VadiBoyutu.seviye(server);
		if (level == null) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.vadi.boyut_yuklenmemis");
		if (!HaritaTanimi.tanimli()) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.vadi.hazir_yok");
		if (is != null) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.vadi.zaten_kuruluyor");
		if (HaritaOnarim.suruyor()) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.vadi.onar_suruyor");
		if (Mac.asama() != Mac.Asama.BEKLEME) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.vadi.macta_kurulmaz");
		List<Parca> parcalar;
		try {
			parcalar = oku();
		} catch (IOException e) {
			Sampiyonlar.LOGGER.error("Vadi haritası okunamadı", e);
			return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.vadi.paket_okunamadi", e.getMessage());
		}
		// Vadi'deki herkes eski yerine (kayıt yoksa ana dünyanın doğma noktasına)
		for (ServerPlayer p : List.copyOf(level.players())) {
			if (!VadiBoyutu.don(p)) {
				var d = server.overworld().getRespawnData();
				var yer = d.pos();
				p.teleportTo(server.overworld(), yer.getX() + 0.5, yer.getY(), yer.getZ() + 0.5, Set.of(), d.yaw(), d.pitch(), true);
			}
		}
		is = new Is(level, parcalar, kaynak);
		if (!tickKayitli) {
			tickKayitli = true;
			ServerTickEvents.END_SERVER_TICK.register(VadiHaritasi::tick);
		}
		Sampiyonlar.LOGGER.info("VadiHaritasi: kurulum başladı, {} parça", parcalar.size());
		return null;
	}

	private static void tick(MinecraftServer server) {
		Is j = is;
		if (j == null) return;
		if (j.yazma == null) {
			// Yüklü parça kalmayana kadar bekle (oyuncular çıkınca birkaç saniyede boşalır)
			int yuklu = j.level.getChunkSource().getLoadedChunksCount();
			if (yuklu > 0 || !j.level.players().isEmpty() || varlikParcasi(j.level) > 0) {
				if (++j.bekleme > BEKLEME_SINIRI) {
					is = null;
					j.kaynak.sendFailure(Component.translatable("sampiyonlar.vadi.parca_yuklu", yuklu));
				}
				return;
			}
			j.yazma = yaz(j);
			return;
		}
		if (!j.yazma.isDone()) return;
		is = null;
		if (j.yazma.isCompletedExceptionally()) {
			j.kaynak.sendFailure(Component.translatable("sampiyonlar.vadi.yazilamadi"));
			return;
		}
		bitir(server, j);
	}

	/**
	 * Varlık yöneticisinin hâlâ takip ettiği parça sayısı: parça boşaldıktan sonra varlıkları bir sonraki tick'lerde kaydedilir
	 * (yüklenmesi süren parçanınkiler yüklenene kadar bekler). Bu kayıtlar silme işimizden sonra gelseydi eski varlıkları geri yazardı.
	 * Moonrise kendi varlık sistemini kullanır; bu harita orada boş kalır.
	 */
	private static int varlikParcasi(ServerLevel level) {
		// Moonrise varlık yöneticisini hiç kurmaz/alanlarını boş bırakır (0.34.6 testinde NullPointerException)
		var yonetici = ((ServerLevelVarlikErisim) level).sampiyonlar$varlikYoneticisi();
		var durumlar = yonetici == null ? null : ((VarlikYoneticisiErisim) yonetici).sampiyonlar$parcaDurumlari();
		return durumlar == null ? 0 : durumlar.size();
	}

	/**
	 * Varlık deposunun ({@code entities}) bölge dosyaları. Moonrise'da varlıklar kendi G/Ç sistemiyle yazılır; aynı dosyaya
	 * ikinci bir yoldan yazmamak için orada null (eski varlıkları {@link VadiBoyutu} yüklenince kaldırır).
	 */
	private static SimpleRegionStorage varlikDeposu(ServerLevel level) {
		if (!varlikDeposunuSil || FabricLoader.getInstance().isModLoaded("moonrise")) return null;
		var yonetici = ((ServerLevelVarlikErisim) level).sampiyonlar$varlikYoneticisi();
		if (yonetici == null) return null;
		var depo = ((VarlikYoneticisiErisim) yonetici).sampiyonlar$kaliciDepo();
		return depo instanceof EntityStorage e ? ((EntityStorageErisim) e).sampiyonlar$bolgeDeposu() : null;
	}

	/** Paketteki parçaları yazar, çevresindeki eski kurulum kalıntılarını ve alandaki bütün varlık kayıtlarını siler, diske işler. */
	private static CompletableFuture<Void> yaz(Is j) {
		var depo = j.level.getChunkSource().chunkMap;
		SimpleRegionStorage varliklar = varlikDeposu(j.level);
		List<CompletableFuture<Void>> l = new ArrayList<>();
		Set<Long> yazilan = new HashSet<>();
		int cx0 = Integer.MAX_VALUE, cz0 = Integer.MAX_VALUE, cx1 = Integer.MIN_VALUE, cz1 = Integer.MIN_VALUE;
		try {
			for (Parca p : j.parcalar) {
				CompoundTag t = nbt(p);
				ChunkPos pos = new ChunkPos(p.cx(), p.cz());
				ekle(l, depo.write(pos, t));
				yazilan.add(pos.pack());
				cx0 = Math.min(cx0, p.cx());
				cz0 = Math.min(cz0, p.cz());
				cx1 = Math.max(cx1, p.cx());
				cz1 = Math.max(cz1, p.cz());
			}
		} catch (IOException e) {
			Sampiyonlar.LOGGER.error("Vadi haritası parçası çözülemedi", e);
			return CompletableFuture.failedFuture(e);
		}
		// Eski kurulumların (düz zemin, VadiUretici) kalıntıları: boş veri = parça silinir, boş üretilir.
		// Varlıklar parçadan ayrı bir depoda: paket alanında da hepsi silinir (paketin kendi varlığı yok; eski kurulumdan kalan
		// domuz, koyun, minyon kayıtları yeniden kurulumda geri gelmesin).
		int silinenVarlik = 0;
		for (int x = cx0 - TEMIZLIK_PAYI; x <= cx1 + TEMIZLIK_PAYI; x++) {
			for (int z = cz0 - TEMIZLIK_PAYI; z <= cz1 + TEMIZLIK_PAYI; z++) {
				ChunkPos pos = new ChunkPos(x, z);
				if (!yazilan.contains(pos.pack())) ekle(l, depo.write(pos, () -> null));
				if (varliklar != null) {
					ekle(l, varliklar.write(pos, IOWorker.STORE_EMPTY));
					silinenVarlik++;
				}
			}
		}
		Sampiyonlar.LOGGER.info("VadiHaritasi: {} parçanın varlık kaydı silindi{}", silinenVarlik,
				varliklar != null ? "" : varlikDeposunuSil ? " (Moonrise: varlıklar yüklenince kaldırılır)" : " (test: silme kapalı)");
		return CompletableFuture.allOf(l.toArray(CompletableFuture[]::new)).thenCompose(v -> {
			CompletableFuture<Void> f = depo.synchronize(true);
			CompletableFuture<Void> g = varliklar != null ? varliklar.synchronize(true) : null;
			return CompletableFuture.allOf(f != null ? f : CompletableFuture.completedFuture(null),
					g != null ? g : CompletableFuture.completedFuture(null));
		});
	}

	/**
	 * Kayıt işini listeye ekler. Moonrise gibi parça sistemini değiştiren modlarda {@code write} işi kendi kuyruğuna alıp
	 * {@code null} döndürür (0.34.0'da bu çökme yaptı); o zaman beklenecek bir şey yoktur, {@code synchronize} kuyruğu boşaltır.
	 */
	private static void ekle(List<CompletableFuture<Void>> l, CompletableFuture<Void> f) {
		if (f != null) l.add(f);
	}

	private static void bitir(MinecraftServer server, Is j) {
		VadiNoktalari n = VadiNoktalari.vadiHaritasi();
		n.boyut = VadiBoyutu.ANAHTAR.identifier().toString();
		VadiNoktalari.kaydet(server, n);
		NexusEngeli.dunyayaUygula(j.level);
		HaritaOnarim.kuruldu();
		HaritaOnarim.yamaUygula(server); // harita yaması (yama.json): ham parçalara işlenmemiş, onarım hemen koyar
		NexusEngeli.yenile(server);
		long sn = (System.currentTimeMillis() - j.baslangic) / 1000;
		Sampiyonlar.LOGGER.info("VadiHaritasi: bitti, {} parça, {} sn", j.parcalar.size(), sn);
		j.kaynak.sendSuccess(() -> Component.translatable(HaritaTanimi.hazir().metin("sampiyonlar.vadi.kuruldu_harita"), j.parcalar.size(), sn).append("\n").append(atif()), true);
		// Kuranı mavi üsse götür (geldiği yer kaydedilir: /vadi don ile döner)
		if (j.kaynak.getEntity() instanceof ServerPlayer oyuncu && !Mac.mactaMi(oyuncu)) {
			VadiBoyutu.girisKaydet(oyuncu, j.level);
			oyuncu.teleportTo(j.level, n.mavi.x, VadiNoktalari.guvenliY(j.level, n.mavi.x, n.mavi.y, n.mavi.z), n.mavi.z, Set.of(),
					n.mavi.yaw, 0, true);
		}
	}

	/** Testler için: kurulum sürüyor mu? */
	public static boolean kuruluyor() {
		return is != null;
	}

	static { MacDurumu.kanca("VadiHaritasi.varlikDeposunuSil", () -> varlikDeposunuSil = true); } // sıfırlama defteri
}
