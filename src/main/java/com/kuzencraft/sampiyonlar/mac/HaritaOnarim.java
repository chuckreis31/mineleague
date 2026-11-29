package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.yerlesim.Insaci;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiPaketi;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiSiniri;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import com.kuzencraft.sampiyonlar.mac.yerlesim.Yerlesim;
import java.util.ArrayDeque;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Vadi haritasının onarımı: yeni maç başlarken (seçim aşamasında, tick'lere yayılarak) ve {@code /vadi onar} ile harita
 * paketteki ({@link VadiHaritasi}) özgün hâline döner.
 * <p>
 * Referans = {@link VadiPaketi} (paket arka planda güncel sürüme çevrilip bellekte, <b>yerel</b> koordinatta). Haritada değişen
 * her blok bölümü (16³) {@link #degisti} ile "kirli" diye işaretlenir ({@code HaritaBlokMixin}; dünya koordinatı); maç başında
 * yalnız kirli bölümler referansla karşılaştırılır, farklı bloklar geri konur (komşu güncellemesi, düşen eşya ve blok varlığı
 * yan etkisi olmadan; tabela/sandık gibi blok varlıkları paketten gelir). Sunucu açıldıktan sonraki ilk onarım bütün haritayı
 * tarar: kayıt dışı kalan eski bozulmalar (bu sürümden önce yapılanlar, sunucu kapalıyken kaybolan işaretler) da düzelir.
 * <p>
 * İki kurulum (Ar-Ge 13): <b>ayrı boyut</b> ({@link VadiYerlesimi#AYRI_BOYUT}, köken 0) bugünkü gibi: paket alanının
 * çevresindeki temizlik halkası ({@link VadiHaritasi#TEMIZLIK_PAYI}) havadır (yalnız kirli bölümleri taranır).
 * <b>Gerçek dünyaya yerleşim</b> ({@link Yerlesim}): her dünya bloğu kökenle yerele çevrilip referansa bakılır; yalnız alan
 * ({@link VadiYerlesimi#alan()}) içi onarılır: paketin y aralığı paketteki hâline ({@link VadiPaketi#dunyaya} dönüşümüyle),
 * paketin üstü havaya (inşacı tavana kadar boşaltmıştı); alanın altı ve kenar yamacı dokunulmaz. Her onarımda (kirli de)
 * maskenin dışındaki sınır halkası ({@link VadiSiniri}) da yoklanır: eksik bariyer yerine konur (bu sürümden önce kurulmuş
 * yerleşime halka ilk maç başında böyle gelir; kaldırma onu da siler).
 * <p>
 * Kapsam: yalnız hazır harita kuruluysa ({@link VadiNoktalari#vadiMi()} ya da etkin yerleşim); özgün (VadiUretici)
 * haritalarda paket olmadığından onarım yok.
 */
public final class HaritaOnarim {
	/** Bir tick'te onarıma ayrılan süre (ms): maç başı takılmasın. */
	private static final long TICK_BUTCESI_MS = 15;
	private static final int BAYRAK = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;

	private static final class Is {
		final ServerLevel level;
		/** Onarılan kurulum (ayrı boyut ya da dünyadaki yerleşim). */
		final VadiYerlesimi yer;
		final CommandSourceStack kaynak;
		final boolean tam;
		/** Parça (dünya) → onarılacak bölüm dizinleri (null = hepsi). */
		final TreeMap<Long, Set<Integer>> bolumler;
		final ArrayDeque<Long> sira;
		/** Yerleşim: sınır halkasının parçaları (onarımdan sonra yoklanır). */
		final ArrayDeque<Long> halkaSira;
		final long baslangic = System.currentTimeMillis();
		int degisen, parca, bolum, halka;
		long harcanan;

		Is(ServerLevel level, VadiYerlesimi yer, CommandSourceStack kaynak, boolean tam, TreeMap<Long, Set<Integer>> bolumler) {
			this.level = level;
			this.yer = yer;
			this.kaynak = kaynak;
			this.tam = tam;
			this.bolumler = bolumler;
			this.sira = new ArrayDeque<>(bolumler.keySet());
			this.halkaSira = new ArrayDeque<>(yer.ayriBoyut() ? java.util.List.of() : VadiSiniri.parcalar(yer));
		}
	}

	/** Kirli bölümler (SectionPos.asLong, dünya koordinatı). Blok değişimi başka iş parçacığından da gelebilir. */
	private static final Set<Long> KIRLI = ConcurrentHashMap.newKeySet();
	private static Is is;
	/** Sunucu açıldığından beri bütün harita taranmadı: ilk onarım tam tarama yapar. */
	private static boolean tamTarama = true;
	/** Onarımın kendi koyduğu bloklar kirli sayılmasın. */
	private static boolean onariyor;
	/** Testler için: son onarımın sonucu. */
	public static volatile String sonSonuc = "";

	private HaritaOnarim() {}

	public static void init() {
		Yerlesim.init(); // inşacının bilet türü kayıtlar donmadan kaydolsun
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			tamTarama = true;
			KIRLI.clear();
			if (uygun(server)) VadiPaketi.hazirla(server);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			is = null;
			yamaBekleyen = null;
			KIRLI.clear();
		});
		ServerTickEvents.END_SERVER_TICK.register(HaritaOnarim::tick);
	}

	// --- Kirli bölümler ---------------------------------------------------------------------------------------------------

	/** {@code HaritaBlokMixin}: Vadi'de (ayrı boyut ya da yerleşim alanı) bir blok değişti; {@code pos} dünya koordinatı. */
	public static void degisti(BlockPos pos) {
		if (onariyor || Insaci.calisiyor()) return;
		KIRLI.add(SectionPos.asLong(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4));
	}

	/** Testler için: bu dünya noktasının bölümü kirli mi (sıradaki onarımda taranacak mı)? */
	public static boolean kirliMi(BlockPos pos) {
		return KIRLI.contains(SectionPos.asLong(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4));
	}

	/** {@link VadiHaritasi} kurulumu bitti: harita zaten paketteki hâlinde. */
	static void kuruldu() {
		KIRLI.clear();
		tamTarama = false;
	}

	/**
	 * {@link VadiHaritasi} kurulumundan sonra: ham parçalar yamasız ({@code yama.json}). Paket hazır olunca yamanın kutuları
	 * referanstan ({@link VadiPaketi}, yama uygulanmış) doğrudan yazılır (birkaç yüz blok; onarım işi açılmaz, maç başı onarımı
	 * beklemez). Sunucu o arada durursa: bölümler kirli işaretli, ilk maçın tam taraması da düzeltir. Ayrı boyutta köken 0.
	 */
	static void yamaUygula(MinecraftServer server) {
		for (BoundingBox k : VadiPaketi.yamaKutulari()) {
			for (int sx = k.minX() >> 4; sx <= k.maxX() >> 4; sx++)
				for (int sy = k.minY() >> 4; sy <= k.maxY() >> 4; sy++)
					for (int sz = k.minZ() >> 4; sz <= k.maxZ() >> 4; sz++) KIRLI.add(SectionPos.asLong(sx, sy, sz));
		}
		yamaBekleyen = server;
		VadiPaketi.hazirla(server);
	}

	/** Kurulumdan sonra yaması yazılacak sunucu (paket hazır olunca {@link #tick}). */
	private static MinecraftServer yamaBekleyen;

	/** Yamanın kutularını Vadi boyutuna referanstan yazar. @return değişen blok */
	private static int yamayiYaz(MinecraftServer server) {
		ServerLevel level = VadiBoyutu.seviye(server);
		if (level == null) return 0;
		int n = 0;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		onariyor = true;
		try {
			for (BoundingBox k : VadiPaketi.yamaKutulari()) {
				for (int x = k.minX(); x <= k.maxX(); x++)
					for (int y = k.minY(); y <= k.maxY(); y++)
						for (int z = k.minZ(); z <= k.maxZ(); z++) {
							BlockState olmali = VadiPaketi.blok(x, y, z);
							if (level.getBlockState(p.set(x, y, z)) == olmali) continue;
							level.setBlock(p, olmali, BAYRAK);
							n++;
						}
			}
		} finally {
			onariyor = false;
		}
		return n;
	}

	/** İnşacı ({@link Insaci}) yerleşimi kurdu ya da kaldırdı: harita paketteki hâlinde, eski kirli işaretler geçersiz. */
	public static void yerlesimDegisti() {
		is = null;
		kuruldu();
	}

	/** {@link VadiPaketi} referansına nexus bariyerlerini ekler (paket mac.yerlesim'de; NexusEngeli bu pakete özel). */
	public static void nexusEngeliUygula(ServerLevel vadi, int cx, int cz, LevelChunkSection[] bolumler) {
		NexusEngeli.referansaUygula(vadi, cx, cz, bolumler);
	}

	// --- Referans ----------------------------------------------------------------------------------------------------------

	/** Hazır harita kurulu mu (ayrı Vadi boyutunda ya da dünyaya yerleşik; onarılacak bir paket var mı)? */
	public static boolean uygun(MinecraftServer server) {
		return hedef(server) != null;
	}

	/** Onarılacak kurulum: etkin yerleşim (ayrı boyutsa hazır harita orada kurulu olmalı); yoksa null. */
	private static VadiYerlesimi hedef(MinecraftServer server) {
		if (!VadiHaritasi.var()) return null;
		VadiYerlesimi yer = Yerlesim.etkin(server);
		if (yer == null) return null;
		if (yer.ayriBoyut()) {
			if (VadiBoyutu.seviye(server) == null) return null;
			VadiNoktalari n = VadiNoktalari.get(server);
			return n.vadiMi() && VadiBoyutu.ANAHTAR.identifier().toString().equals(n.boyut) ? yer : null;
		}
		return Yerlesim.seviye(server, yer) != null ? yer : null;
	}

	private static ServerLevel seviye(MinecraftServer server, VadiYerlesimi yer) {
		return yer.ayriBoyut() ? VadiBoyutu.seviye(server) : Yerlesim.seviye(server, yer);
	}

	// --- Onarım ---------------------------------------------------------------------------------------------------------

	/** Yeni maç (seçim aşaması) başlıyor: kirli bölümleri onarmaya başla (ilk maçta bütün harita). */
	public static void macBasi(MinecraftServer server) {
		if (is != null || !uygun(server)) return;
		String hata = baslat(server, null, tamTarama);
		if (hata != null) Sampiyonlar.LOGGER.warn("HaritaOnarim: maç başı onarımı başlamadı: {}", hata);
	}

	/** Oyun başlıyor: süren onarım varsa hemen bitir (yapılar ve birimler onarılmış zemine konsun). */
	public static void hemenBitir() {
		Is j = is;
		if (j == null) return;
		try {
			VadiPaketi.hazirla(j.level.getServer()).join();
		} catch (RuntimeException e) {
			is = null;
			return;
		}
		calis(j, Long.MAX_VALUE);
		bitti(j);
	}

	/** {@code /vadi onar}: bütün haritayı paketle karşılaştırıp onarır. */
	public static int komut(CommandSourceStack kaynak) {
		String hata = baslat(kaynak.getServer(), kaynak, true);
		if (hata != null) {
			kaynak.sendFailure(com.kuzencraft.sampiyonlar.Ceviri.coz(hata));
			return 0;
		}
		kaynak.sendSuccess(() -> Component.translatable("sampiyonlar.vadi.onar_basladi"), true);
		return 1;
	}

	/** @return hata kodu ({@link com.kuzencraft.sampiyonlar.Ceviri#kod}) ya da null */
	public static String baslat(MinecraftServer server, CommandSourceStack kaynak, boolean tam) {
		VadiYerlesimi yer = hedef(server);
		if (yer == null) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.vadi.onar_yok");
		if (is != null) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.vadi.onar_suruyor");
		if (VadiHaritasi.kuruluyor() || Insaci.calisiyor()) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.vadi.zaten_kuruluyor");
		if (Mac.asama() == Mac.Asama.OYUN || Mac.asama() == Mac.Asama.BITTI) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.vadi.macta_olmaz");
		VadiPaketi.hazirla(server);
		is = new Is(seviye(server, yer), yer, kaynak, tam, new TreeMap<>());
		if (!tam) {
			for (Long s : KIRLI.toArray(Long[]::new)) {
				KIRLI.remove(s);
				long parca = ChunkPos.pack(SectionPos.x(s), SectionPos.z(s));
				int i = is.level.getSectionIndexFromSectionY(SectionPos.y(s));
				if (i < 0 || i >= is.level.getSectionsCount()) continue;
				is.bolumler.computeIfAbsent(parca, k -> new java.util.HashSet<>()).add(i);
			}
			is.sira.addAll(is.bolumler.keySet());
		} else {
			KIRLI.clear();
			tamTarama = false;
		}
		return null;
	}

	/** Onarım sürüyor mu? */
	public static boolean suruyor() {
		return is != null;
	}

	private static void tick(MinecraftServer server) {
		if (yamaBekleyen == server && VadiPaketi.hazir()) {
			yamaBekleyen = null;
			Sampiyonlar.LOGGER.info("HaritaOnarim: harita yaması yazıldı ({} blok)", yamayiYaz(server));
		}
		Is j = is;
		if (j == null) return;
		CompletableFuture<Void> h = VadiPaketi.hazirla(server);
		if (!h.isDone()) return;
		if (h.isCompletedExceptionally()) {
			is = null;
			if (j.kaynak != null) j.kaynak.sendFailure(Component.translatable("sampiyonlar.vadi.onar_hata"));
			return;
		}
		if (calis(j, TICK_BUTCESI_MS)) bitti(j);
	}

	/** Bütçe dolana kadar sıradaki parçaları onarır; iş bittiyse true. */
	private static boolean calis(Is j, long butceMs) {
		if (j.tam && j.sira.isEmpty() && j.parca == 0) j.sira.addAll(tamTaramaParcalari(j));
		long t0 = System.nanoTime();
		onariyor = true;
		try {
			while (!j.sira.isEmpty()) {
				long anahtar = j.sira.poll();
				if (j.yer.ayriBoyut()) onar(j, anahtar);
				else onarYerlesim(j, anahtar);
				j.parca++;
				if ((System.nanoTime() - t0) / 1_000_000 >= butceMs) break;
			}
			while (j.sira.isEmpty() && !j.halkaSira.isEmpty() && (System.nanoTime() - t0) / 1_000_000 < butceMs) {
				long anahtar = j.halkaSira.poll();
				j.halka += VadiSiniri.parcaDoldur(j.level, j.level.getChunk(ChunkPos.getX(anahtar), ChunkPos.getZ(anahtar)), j.yer);
			}
		} finally {
			onariyor = false;
			j.harcanan += System.nanoTime() - t0;
		}
		return j.sira.isEmpty() && j.halkaSira.isEmpty();
	}

	/**
	 * Tam taramanın parçaları. Ayrı boyut: paketin bütün parçaları; çevredeki temizlik halkası (kurulumda boşaltıldı) yalnız kirli
	 * işaretiyle taranır (boş parçaları yükleyip üretmek tam taramayı iki katından uzun sürdürüyordu). Yerleşim: alanın parçaları.
	 */
	private static java.util.Collection<Long> tamTaramaParcalari(Is j) {
		if (j.yer.ayriBoyut()) return new java.util.TreeSet<>(VadiPaketi.parcalar().keySet());
		BoundingBox a = j.yer.alan();
		java.util.List<Long> l = new java.util.ArrayList<>();
		for (int cz = a.minZ() >> 4; cz <= a.maxZ() >> 4; cz++)
			for (int cx = a.minX() >> 4; cx <= a.maxX() >> 4; cx++) if (maskeDeger(j.yer, cx, cz)) l.add(ChunkPos.pack(cx, cz));
		return l;
	}

	/** Parçanın (dünya) en az bir sütunu yerleşimin maskesinde mi? */
	private static boolean maskeDeger(VadiYerlesimi yer, int cx, int cz) {
		for (int z = cz << 4; z < (cz << 4) + 16; z++)
			for (int x = cx << 4; x < (cx << 4) + 16; x++) if (yer.maskedeDunya(x, z)) return true;
		return false;
	}

	/** Ayrı boyut: köken 0, parça = paket parçası (bugünkü davranış; bölüm dizini = Vadi boyutunun dizini = yerel bölüm y). */
	private static void onar(Is j, long anahtar) {
		int cx = ChunkPos.getX(anahtar), cz = ChunkPos.getZ(anahtar);
		int[] s = VadiPaketi.sinirlar();
		int pay = VadiHaritasi.TEMIZLIK_PAYI;
		if (cx < s[0] - pay || cx > s[2] + pay || cz < s[1] - pay || cz > s[3] + pay) return; // paket alanı dışı: dokunma
		VadiPaketi.Parca ref = VadiPaketi.parca(cx, cz);
		ServerLevel level = j.level;
		LevelChunk parca = level.getChunk(cx, cz);
		Set<Integer> secili = j.tam ? null : j.bolumler.get(anahtar);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		BlockState hava = Blocks.AIR.defaultBlockState();
		int n = level.getSectionsCount();
		for (int i = 0; i < n; i++) {
			if (secili != null && !secili.contains(i)) continue;
			int sy = level.getSectionYFromSectionIndex(i);
			int ri = VadiPaketi.YUKSEKLIK.getSectionIndexFromSectionY(sy);
			LevelChunkSection r = ref == null || ri < 0 || ri >= ref.bolumler().length ? null : ref.bolumler()[ri];
			LevelChunkSection simdi = parca.getSection(i);
			if (r == null && simdi.hasOnlyAir()) continue;
			j.bolum++;
			int y0 = SectionPos.sectionToBlockCoord(sy);
			for (int y = 0; y < 16; y++) {
				for (int z = 0; z < 16; z++) {
					for (int x = 0; x < 16; x++) {
						BlockState olmali = r == null ? hava : r.getBlockState(x, y, z);
						if (simdi.getBlockState(x, y, z) == olmali) continue;
						pos.set((cx << 4) + x, y0 + y, (cz << 4) + z);
						level.setBlock(pos, olmali, BAYRAK);
						j.degisen++;
						CompoundTag v = ref == null ? null : ref.varliklar().get(pos.asLong());
						if (v != null) {
							BlockEntity be = BlockEntity.loadStatic(pos.immutable(), olmali, v.copy(), level.registryAccess());
							if (be != null) level.setBlockEntity(be);
						}
					}
				}
			}
		}
	}

	/** {@link #onarYerlesim}: maskenin dışındaki sütun işareti. */
	private static final int MASKE_DISI = Integer.MIN_VALUE;

	/**
	 * Dünyadaki yerleşim: parça dünya koordinatında; her blok yerele çevrilip pakete bakılır. Yalnız maskenin sütunları
	 * ({@link VadiYerlesimi#maskede}); y'de paketin aralığı yerleşimdeki hâline ({@link VadiPaketi#yerlesimBlogu}: budama dahil),
	 * üstü havaya. Alanın altı (inşacının dolgusu) ve maskenin dışı (yamaç, doğal arazi) dokunulmaz.
	 */
	private static void onarYerlesim(Is j, long anahtar) {
		int cx = ChunkPos.getX(anahtar), cz = ChunkPos.getZ(anahtar);
		BoundingBox a = j.yer.alan();
		int bx0 = Math.max(a.minX(), cx << 4), bx1 = Math.min(a.maxX(), (cx << 4) + 15);
		int bz0 = Math.max(a.minZ(), cz << 4), bz1 = Math.min(a.maxZ(), (cz << 4) + 15);
		if (bx0 > bx1 || bz0 > bz1) return; // alan dışı: dokunma
		ServerLevel level = j.level;
		LevelChunk parca = level.getChunk(cx, cz);
		Set<Integer> secili = j.tam ? null : j.bolumler.get(anahtar);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		BlockState hava = Blocks.AIR.defaultBlockState();
		int kx = j.yer.kx(), ky = j.yer.ky(), kz = j.yer.kz();
		int altY = a.minY(), paketUst = a.maxY();
		// Sütun başına: maskenin dışı (MASKE_DISI) ya da budama zemini (VadiPaketi.budamaZemini, yerel)
		int[] budama = new int[256];
		boolean herhangi = false;
		for (int z = bz0; z <= bz1; z++) {
			for (int x = bx0; x <= bx1; x++) {
				int i = (z - bz0) * 16 + (x - bx0);
				if (!j.yer.maskedeDunya(x, z)) {
					budama[i] = MASKE_DISI;
					continue;
				}
				herhangi = true;
				budama[i] = VadiPaketi.budamaZemini(x - kx, z - kz);
			}
		}
		if (!herhangi) return;
		int n = level.getSectionsCount();
		for (int i = 0; i < n; i++) {
			if (secili != null && !secili.contains(i)) continue;
			int y0 = SectionPos.sectionToBlockCoord(level.getSectionYFromSectionIndex(i));
			if (y0 + 15 < altY) continue;
			LevelChunkSection simdi = parca.getSection(i);
			if (y0 > paketUst && simdi.hasOnlyAir()) continue;
			j.bolum++;
			for (int y = Math.max(y0, altY); y < y0 + 16; y++) {
				for (int z = bz0; z <= bz1; z++) {
					for (int x = bx0; x <= bx1; x++) {
						int sutun = (z - bz0) * 16 + (x - bx0);
						if (budama[sutun] == MASKE_DISI) continue; // maskenin dışı: doğal arazi, dokunma
						BlockState paketteki = y <= paketUst ? VadiPaketi.blok(x - kx, y - ky, z - kz) : hava;
						BlockState olmali = y <= paketUst ? VadiPaketi.yerlesimBlogu(x - kx, y - ky, z - kz, budama[sutun]) : hava;
						if (simdi.getBlockState(x & 15, y & 15, z & 15) == olmali) continue;
						pos.set(x, y, z);
						level.setBlock(pos, olmali, BAYRAK);
						j.degisen++;
						CompoundTag v = y <= paketUst && olmali == paketteki ? VadiPaketi.varlik(x - kx, y - ky, z - kz) : null;
						if (v != null) {
							CompoundTag kopya = v.copy();
							kopya.putInt("x", x);
							kopya.putInt("y", y);
							kopya.putInt("z", z);
							BlockEntity be = BlockEntity.loadStatic(pos.immutable(), olmali, kopya, level.registryAccess());
							if (be != null) level.setBlockEntity(be);
						}
					}
				}
			}
		}
	}

	private static void bitti(Is j) {
		if (is == j) is = null;
		long sn = (System.currentTimeMillis() - j.baslangic) / 1000;
		long ms = j.harcanan / 1_000_000;
		sonSonuc = (j.tam ? "tam" : "kirli") + " parca=" + j.parca + " bolum=" + j.bolum + " blok=" + j.degisen + " halka=" + j.halka + " islem=" + ms + "ms";
		Sampiyonlar.LOGGER.info("HaritaOnarim: {} ({} sn)", sonSonuc, sn);
		if (j.kaynak != null) j.kaynak.sendSuccess(() -> Component.translatable("sampiyonlar.vadi.onarildi", j.degisen, j.parca, sn), true);
	}
}
