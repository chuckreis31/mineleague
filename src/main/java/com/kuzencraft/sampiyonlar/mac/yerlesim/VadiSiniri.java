package com.kuzencraft.sampiyonlar.mac.yerlesim;

import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.HaritaTanimi;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Gerçek dünyaya kurulan Vadi'nin sınırı (kullanıcı, 21 Kasım 2026: maske haritanın kendi hattına kurulunca dış süs halkası
 * kalktı, çevre duvarının aralıklarından ve duvar hizasındaki doğal tepelerden dışarı çıkılıyordu). İki katman:
 * <ol>
 *   <li><b>Fiziksel:</b> maskenin hemen dışındaki sütunlarda ({@link VadiMaskesi#halkada}: maskeye 8-komşu, dışarıyla bağlı)
 *       görünmez bariyer halkası, yerel y {@link #HALKA_ALT}…{@link #HALKA_UST} (haritanın tepesi 31 + 4: en yüksek bloğun
 *       üstünde duran oyuncu zıplayıp aşamaz). Yalnız hava / sıvı / bitki / yaprak / çarpışmasız hücrelere konur
 *       ({@link #degistirilir}); doğal katı bloklar (taş, toprak, kütük) yerinde kalır, onlar da duvardır. {@link Insaci} kurarken
 *       koyar (sütunlar yedekte; kaldırma geri alır, yedekte olmayan bariyeri de siler), maç başı onarımı
 *       ({@code HaritaOnarim}) eksik hücreyi yeniden doldurur. Ayrı Vadi boyutunda halka yok (boyutun tamamı Vadi).
 *       <b>Doğal giriş</b> ({@link #girisSutunu}, kullanıcı kararı 22 Kasım 2026: kapı değil, kalıcı açıklık): halkanın bu
 *       yerel sütunlarına bariyer konmaz ({@link #bariyerSutunu}); eski kurulumda orada kalan bariyerleri onarım kaldırır.</li>
 *   <li><b>Mantıksal</b> (yedek güvence): maç sürerken (seçimden maç sonuna) kadrodaki oyuncu (bot dahil) maskenin dışına
 *       çıkarsa (yetenekle fırlama, inci, bariyeri bir yolla aşma) son durduğu maske içi noktaya, yoksa en yakın maske sütununa,
 *       o da yoksa üssüne geri alınır; eylem çubuğunda kısa uyarı. Seçimde / maç sonunda hiç içeri girmemiş oyuncu serbest;
 *       maç dışında herkes serbest (giriş kuralları {@link VadiGirisi}).</li>
 * </ol>
 */
public final class VadiSiniri {
	/**
	 * Varsayılan haritada halkanın yerel y aralığı (dahil): haritanın tabanından tepesinin ({@link VadiPaketi#YEREL_UST}) 4 blok
	 * üstüne. Genel kural ({@link #aralik(ServerLevel, VadiYerlesimi)}): haritanın çerçevesinin tabanı … tepesi + 4.
	 */
	public static final int HALKA_ALT = 0, HALKA_UST = VadiPaketi.YEREL_UST + 4;
	private static final int BAYRAK = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;
	/** Son durulan maske içi nokta en çok bu kadar uzaktaysa oraya dönülür (yoksa en yakın maske sütunu). */
	private static final double SON_NOKTA_SINIRI = 32;
	/** Eylem çubuğu uyarısı oyuncu başına en sık (tick). */
	private static final int UYARI_ARALIGI = 20;

	/** Testler: geri alma sayısı. */
	public static int geriAlmaSayisi;
	/** Testler: giriş sütunlarından kaldırılan bariyer sayısı (onarımda). */
	public static int girisTemizlenen;

	/**
	 * Yerel sütun doğal giriş açıklığında mı? Açıklıklar haritaya aittir: {@code harita.json → dogalGirisler}, <b>yerel</b>
	 * {@code {x0, z0, x1, z1}} (dahil; yerleşimle taşınır: dünya = yerel + köken); tanımda yoksa haritanın girişi yoktur (Iron Vale).
	 * SR'nin ölçüsü (kullanıcı, 21 Kasım maçı, Deneme sunucusu, yerleşim kökeni 1524 62 −2519): halkanın dünya x 1737–1738,
	 * z −2379…−2367 sütunlarında doğal bir geçit var; gösterdiği nokta 1736, 74, −2373 = yerel 212, 12, 146 (maskenin içi, geçidin
	 * ağzı). Yerel x 213–214, z 140–152; halkanın bu dikdörtgendeki 15 sütunu (x 213: z 143…151, x 214: z 140…143, 151, 152)
	 * bariyersiz kalır. Mantıksal sınır değişmez: maçta kadro maskenin dışına çıkamaz, yabancı giremez ({@link VadiGirisi}).
	 */
	public static boolean girisSutunu(int lx, int lz) {
		return girisSutunu(HaritaTanimi.varsayilan(), lx, lz);
	}

	/** {@link #girisSutunu(int, int)}, verilen haritanın açıklıklarıyla. */
	public static boolean girisSutunu(HaritaTanimi t, int lx, int lz) {
		for (int[] g : t.dogalGirisler()) if (lx >= g[0] && lx <= g[2] && lz >= g[1] && lz <= g[3]) return true;
		return false;
	}

	/** Bu yerel sütuna bariyer konur mu: sınır halkasında ve doğal giriş açıklığında değil (varsayılan harita). */
	public static boolean bariyerSutunu(int lx, int lz) {
		return bariyerSutunu(HaritaTanimi.varsayilan(), lx, lz);
	}

	public static boolean bariyerSutunu(HaritaTanimi t, int lx, int lz) {
		return VadiMaskesi.halkada(t, lx, lz) && !girisSutunu(t, lx, lz);
	}

	private VadiSiniri() {}

	// --- Fiziksel halka -------------------------------------------------------------------------------------------------

	/** Halka hücresi bariyerle doldurulur mu: hava, sıvı, bitki, yaprak (çürüyüp delik açmasın), çarpışmasız blok. */
	public static boolean degistirilir(BlockState s) {
		if (s.is(Blocks.BARRIER)) return false;
		return s.isAir() || s.liquid() || s.canBeReplaced() || s.is(BlockTags.LEAVES)
				|| s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
	}

	/** Halka hücresi geçit vermez mi: bariyer ya da yerinde kalan doğal katı blok? */
	public static boolean kapali(BlockState s) {
		return s.is(Blocks.BARRIER) || !degistirilir(s);
	}

	/** Varsayılan haritada dünya y aralığı (dahil) {alt, üst}, dünyanın sınırına kırpılmış. */
	public static int[] aralik(ServerLevel level, int ky) {
		return new int[] {Math.max(level.getMinY(), ky + HALKA_ALT), Math.min(level.getMaxY(), ky + HALKA_UST)};
	}

	/** Yerleşimin haritasında halkanın dünya y aralığı: çerçevenin tabanı … tepesi + 4 (köprü haritasında tabanın altı boş). */
	public static int[] aralik(ServerLevel level, VadiYerlesimi yer) {
		var c = yer.yerelAlan();
		return new int[] {Math.max(level.getMinY(), yer.ky() + c.minY()), Math.min(level.getMaxY(), yer.ky() + c.maxY() + 4)};
	}

	/** Bir halka sütununun boş hücrelerine bariyer koyar (komşu güncellemesiz; varsayılan harita). @return konan blok sayısı */
	public static int sutunDoldur(ServerLevel level, LevelChunk ch, int wx, int wz, int ky) {
		return doldur(level, ch, wx, wz, aralik(level, ky));
	}

	public static int sutunDoldur(ServerLevel level, LevelChunk ch, int wx, int wz, VadiYerlesimi yer) {
		return doldur(level, ch, wx, wz, aralik(level, yer));
	}

	private static int doldur(ServerLevel level, LevelChunk ch, int wx, int wz, int[] a) {
		BlockState bariyer = Blocks.BARRIER.defaultBlockState();
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int n = 0;
		for (int y = a[0]; y <= a[1]; y++) {
			if (!degistirilir(ch.getBlockState(p.set(wx, y, wz)))) continue;
			level.setBlock(p, bariyer, BAYRAK);
			n++;
		}
		return n;
	}

	/**
	 * Kaldırmada: halka aralığında, yedeğin geri yazdığı {@code [yedekAlt, yedekUst]} dışında kalan bariyerler havaya (halka
	 * yedeksiz eklendiyse: bu sürümden önce kurulmuş yerleşime maç başı onarımı koydu). @return değişen blok sayısı
	 */
	public static int sutunTemizle(ServerLevel level, LevelChunk ch, int wx, int wz, int ky, int yedekAlt, int yedekUst) {
		return temizle(level, ch, wx, wz, aralik(level, ky), yedekAlt, yedekUst);
	}

	public static int sutunTemizle(ServerLevel level, LevelChunk ch, int wx, int wz, VadiYerlesimi yer, int yedekAlt, int yedekUst) {
		return temizle(level, ch, wx, wz, aralik(level, yer), yedekAlt, yedekUst);
	}

	private static int temizle(ServerLevel level, LevelChunk ch, int wx, int wz, int[] a, int yedekAlt, int yedekUst) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int n = 0;
		for (int y = a[0]; y <= a[1]; y++) {
			if (yedekAlt <= yedekUst && y >= yedekAlt && y <= yedekUst) continue;
			if (!ch.getBlockState(p.set(wx, y, wz)).is(Blocks.BARRIER)) continue;
			level.setBlock(p, Blocks.AIR.defaultBlockState(), BAYRAK);
			n++;
		}
		return n;
	}

	/**
	 * Parçadaki (dünya) halka sütunlarını doldurur (maç başı onarımı); doğal giriş sütunlarında kalmış bariyerleri (giriş
	 * istisnasından önce kurulmuş yerleşim) kaldırır. @return konan blok sayısı
	 */
	public static int parcaDoldur(ServerLevel level, LevelChunk ch, VadiYerlesimi yer) {
		int cx = ch.getPos().x(), cz = ch.getPos().z(), n = 0, kalkan = 0;
		for (int z = cz << 4; z < (cz << 4) + 16; z++) {
			for (int x = cx << 4; x < (cx << 4) + 16; x++) {
				int lx = x - yer.kx(), lz = z - yer.kz();
				if (!VadiMaskesi.halkada(yer.tanim(), lx, lz)) continue;
				if (girisSutunu(yer.tanim(), lx, lz)) kalkan += sutunTemizle(level, ch, x, z, yer, 1, 0);
				else n += sutunDoldur(level, ch, x, z, yer);
			}
		}
		if (kalkan > 0) {
			girisTemizlenen += kalkan;
			com.kuzencraft.sampiyonlar.Sampiyonlar.LOGGER.info("Vadi sınırı: doğal giriş sütunlarından {} bariyer kaldırıldı (parça {}, {})", kalkan, cx, cz);
		}
		return n;
	}

	/** Halka sütunu olan parçalar (dünya, {@link net.minecraft.world.level.ChunkPos#pack}), sıralı. */
	public static java.util.List<Long> parcalar(VadiYerlesimi yer) {
		java.util.TreeSet<Long> s = new java.util.TreeSet<>();
		int[] h = VadiMaskesi.halkaSutunlari(yer.tanim());
		for (int i = 0; i < h.length; i += 2) {
			s.add(net.minecraft.world.level.ChunkPos.pack((h[i] + yer.kx()) >> 4, (h[i + 1] + yer.kz()) >> 4));
		}
		return java.util.List.copyOf(s);
	}

	// --- Mantıksal sınır ------------------------------------------------------------------------------------------------

	/** Oyuncu → son durduğu maske içi nokta (yerde), son uyarı tick'i. */
	private static final Map<UUID, Vec3> SON_NOKTA = new HashMap<>();
	private static final Map<UUID, Integer> SON_UYARI = new HashMap<>();

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(VadiSiniri::tick);
	}

	private static void tick(MinecraftServer sv) {
		if (Mac.asama() == Mac.Asama.BEKLEME) {
			if (!SON_NOKTA.isEmpty()) SON_NOKTA.clear();
			return;
		}
		VadiYerlesimi yer = VadiAlani.sunucuYerlesimi(sv);
		if (yer == null || yer.ayriBoyut()) return;
		ServerLevel level = Yerlesim.seviye(sv, yer);
		if (level == null) return;
		for (ServerPlayer p : sv.getPlayerList().getPlayers()) {
			if (p.level() != level || !Mac.katilimciMi(p)) continue;
			if (!p.isAlive() || p.isSpectator() || p.isCreative() || Mac.oluMu(p)) continue;
			if (VadiAlani.yatayIcinde(level, p.getX(), p.getZ())) {
				if (p.onGround()) SON_NOKTA.put(p.getUUID(), p.position());
				continue;
			}
			Vec3 son = SON_NOKTA.get(p.getUUID());
			// Seçimde / maç sonunda hiç içeri girmemiş oyuncu serbest; oyun sürerken kadro hep içeride
			if (son == null && Mac.asama() != Mac.Asama.OYUN) continue;
			geriAl(p, level, yer, son);
		}
	}

	/** Oyuncuyu maskenin içine geri alır. @return alındı mı */
	public static boolean geriAl(ServerPlayer p, ServerLevel level, VadiYerlesimi yer, Vec3 son) {
		Vec3 hedef = icNokta(p, level, yer, son);
		if (hedef == null) return false;
		p.stopRiding();
		Hareket.yerlestir(p, hedef);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
		geriAlmaSayisi++;
		int simdi = level.getServer().getTickCount();
		Integer onceki = SON_UYARI.get(p.getUUID());
		if (onceki == null || simdi - onceki >= UYARI_ARALIGI || simdi < onceki) {
			SON_UYARI.put(p.getUUID(), simdi);
			p.sendOverlayMessage(Component.translatable("sampiyonlar.vadigiris.cikilmaz").withStyle(ChatFormatting.RED));
		}
		return true;
	}

	/** Geri alınacak nokta: son durulan maske içi nokta (yakınsa), en yakın maske sütunu ya da takımın üssü. */
	static Vec3 icNokta(ServerPlayer p, ServerLevel level, VadiYerlesimi yer, Vec3 son) {
		if (son != null && Math.hypot(son.x - p.getX(), son.z - p.getZ()) <= SON_NOKTA_SINIRI
				&& yer.maskedeDunya(Mth.floor(son.x), Mth.floor(son.z))) return son;
		int[] e = VadiMaskesi.enYakin(yer.tanim(), Mth.floor(p.getX()) - yer.kx(), Mth.floor(p.getZ()) - yer.kz());
		if (e != null) {
			// En yakın maske sütunundan bir adım daha içeri (halkanın dibinde durmasın): yön = maske sütunu - oyuncu
			int x = e[0] + yer.kx(), z = e[1] + yer.kz();
			int dx = Integer.signum(x - Mth.floor(p.getX())), dz = Integer.signum(z - Mth.floor(p.getZ()));
			if (yer.maskedeDunya(x + dx, z + dz)) {
				x += dx;
				z += dz;
			}
			level.getChunk(x >> 4, z >> 4);
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			return new Vec3(x + 0.5, y, z + 0.5);
		}
		String takim = Takimlar.takimi(p);
		VadiNoktalari n = VadiNoktalari.get(level.getServer());
		if (takim == null || !n.hazir()) return null;
		VadiNoktalari.Us us = n.us(takim);
		return new Vec3(us.x, VadiNoktalari.oyuncuY(level, us.x, us.y, us.z), us.z);
	}

	static {
		// Sıfırlama defteri: maç başı/sonu ve sunucu duruşu son noktaları unutur
		MacDurumu.kaydet("VadiSiniri", MacDurumu.NORMAL, b -> SON_NOKTA.clear(), b -> SON_NOKTA.clear(), b -> {
			SON_NOKTA.clear();
			SON_UYARI.clear();
		});
		MacDurumu.kanca("VadiSiniri.test", () -> geriAlmaSayisi = girisTemizlenen = 0);
	}
}
