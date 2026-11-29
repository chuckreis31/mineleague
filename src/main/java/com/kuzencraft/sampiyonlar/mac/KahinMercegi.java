package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Mac.Istatistik;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

/**
 * Kâhin Merceği (LoL Oracle Lens, V26.01; değerler {@code lol_degerleri.json → gorus.mercek}): tuş eşyası. " tuşu bir şarj
 * harcar ve 8 sn sana eşlik eden bir <b>Süpürücü Dron</b> çağırır. Dronun yarıçapında (600 → 750 birim, sahibin seviyesi):
 * <ul>
 *   <li>rakip <b>gizli totemler</b> açığa çıkar (hedef alınır, kırılabilir) ve kapanır (görüş vermez); yarıçaptan
 *       çıktıktan sonra 2 sn daha sürer ({@link #acik});</li>
 *   <li>takımın göremediği rakip birimler (görünmez, sisteki, çalıdaki) <b>bulanık görüşle</b> sezilir: yalnız mercek
 *       sahibinin takımına siluet parçacığı (şampiyon kırmızı, şampiyon dışı koyu mor; totem açık mavi). Birim
 *       açığa çıkmaz, hedef alınamaz (wiki Invisibility: Oracle Lens).</li>
 * </ul>
 * 2 şarj, kullanımlar arası 5 sn, şarj dolumu ortalama şampiyon seviyesine göre 160 → 100 sn ({@link Totemler#tick}).
 */
public final class KahinMercegi {
	private KahinMercegi() {}

	public static final String ID = "kahin_mercegi";

	/** Oyuncu → dronun bittiği sunucu tick'i. */
	private static final Map<UUID, Integer> AKTIF = new HashMap<>();
	/** Oyuncu → bir sonraki kullanıma izin verilen sunucu tick'i (5 sn). */
	private static final Map<UUID, Integer> BEKLEME = new HashMap<>();
	/** Açığa çıkan rakip gizli totem (varlık kimliği) → açıklığın bittiği sunucu tick'i. */
	private static final Map<Integer, Integer> ACIK = new HashMap<>();

	private static final int TOTEM_RENGI = 0x8FD8FF, SAMPIYON_RENGI = 0xFF3030, DIGER_RENGI = 0x5A1E8C;

	static JsonObject v() {
		return LolVeri.gorus().getAsJsonObject("mercek");
	}

	static double d(String k) {
		return v().get(k).getAsDouble();
	}

	public static int sarjMaks() {
		return (int) d("sarj");
	}

	public static int sureTick() {
		return (int) Math.round(d("sure") * 20);
	}

	public static int beklemeTick() {
		return (int) Math.round(d("bekleme") * 20);
	}

	/** Şarj dolum süresi (tick): ortalama şampiyon seviyesine göre 160 → 100 sn. */
	public static int dolumTick(MinecraftServer server) {
		return (int) Math.round(Totemler.seviyeyle(server, d("dolumMaks"), d("dolumMin")) * 20);
	}

	/** Dronun yarıçapı (blok): sahibin seviyesine göre 600 → 750 birim. */
	public static double yaricap(ServerPlayer p) {
		PlayerState s = AbilityManager.durum(p);
		int sv = s == null || s.statlar == null ? 1 : s.statlar.seviye;
		return LolVeri.blok(LolVeri.seviyeArasi(d("yaricapMin"), d("yaricapMaks"), sv));
	}

	// --- Kullanım ---------------------------------------------------------------------------------------------

	/** " tuşu (yuvada mercek): dronu çağır. @return hata ya da null */
	public static String kullan(ServerPlayer p) {
		Istatistik s = Mac.istatistik(p);
		if (s == null || Mac.oluMu(p) || Mac.asama() != Mac.Asama.OYUN) return null;
		if (!ID.equals(s.esyalar.get(Totemler.YUVA))) return null;
		if (s.adetler[Totemler.YUVA] <= 0) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.mercek.sarj_yok", Totemler.dolumSn(p));
		int simdi = p.level().getServer().getTickCount();
		if (BEKLEME.getOrDefault(p.getUUID(), 0) > simdi) return null;
		if (s.adetler[Totemler.YUVA] >= sarjMaks()) Totemler.dolumBaslat(p);
		s.adetler[Totemler.YUVA]--;
		AKTIF.put(p.getUUID(), simdi + sureTick());
		BEKLEME.put(p.getUUID(), simdi + beklemeTick());
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6F, 1.8F);
		Dukkan.gonder(p);
		return null;
	}

	/** Dron şu an sahibine eşlik ediyor mu? */
	public static boolean aktif(ServerPlayer p) {
		Integer b = AKTIF.get(p.getUUID());
		return b != null && b > p.level().getServer().getTickCount();
	}

	/** Dronun kalan süresi (tick; yoksa 0). */
	public static int kalanTick(ServerPlayer p) {
		Integer b = AKTIF.get(p.getUUID());
		return b == null ? 0 : Math.max(0, b - p.level().getServer().getTickCount());
	}

	/** Bir sonraki kullanıma kalan tick (5 sn bekleme). */
	public static int beklemeKalan(ServerPlayer p) {
		Integer b = BEKLEME.get(p.getUUID());
		return b == null ? 0 : Math.max(0, b - p.level().getServer().getTickCount());
	}

	/** Bu gizli totem bir rakip merceğiyle açığa çıkmış (ve kapanmış) mı? */
	public static boolean acik(Totem t) {
		Integer b = ACIK.get(t.getId());
		return b != null && t.level().getServer() != null && b >= t.level().getServer().getTickCount();
	}

	static void sifirla() {
		AKTIF.clear();
		BEKLEME.clear();
		ACIK.clear();
	}

	// --- Tick -------------------------------------------------------------------------------------------------

	static void tick(MinecraftServer server) {
		int simdi = server.getTickCount();
		ACIK.values().removeIf(b -> b < simdi);
		int kalanAciga = (int) Math.round(d("kalanAciga") * 20);
		int siluet = Math.max(1, (int) Math.round(d("siluetAraligi") * 20));
		for (Iterator<Map.Entry<UUID, Integer>> it = AKTIF.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, Integer> en = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			if (p == null || en.getValue() <= simdi || Mac.oluMu(p) || !p.isAlive()) {
				it.remove();
				continue;
			}
			String takim = Takimlar.takimi(p);
			if (takim == null) continue;
			double r = yaricap(p);
			List<Totem> acilan = new ArrayList<>();
			for (Totem t : Totemler.canli()) {
				if (t.kontrol() || takim.equals(t.takim()) || t.level() != p.level()) continue;
				double dx = t.getX() - p.getX(), dz = t.getZ() - p.getZ();
				if (dx * dx + dz * dz <= r * r) {
					ACIK.put(t.getId(), simdi + kalanAciga);
					acilan.add(t);
				}
			}
			int sira = (simdi - en.getValue()) % siluet;
			if (sira == 0) gorsel(p, takim, r, acilan);
		}
	}

	/** Dron, yarıçap halkası ve sezilen rakiplerin siluetleri: yalnız sahibin takımına (sisten bağımsız; konumu biliyorlar). */
	private static void gorsel(ServerPlayer p, String takim, double r, List<Totem> acilan) {
		ServerLevel l = p.level();
		List<ServerPlayer> izleyenler = new ArrayList<>();
		for (ServerPlayer o : l.players()) if (takim.equals(Takimlar.takimi(o))) izleyenler.add(o);
		AABB alan = p.getBoundingBox().inflate(r, 4, r);
		List<LivingEntity> sezilen = l.getEntitiesOfClass(LivingEntity.class, alan, e -> e != p && e.isAlive() && sezilir(e, takim)
				&& (e.getX() - p.getX()) * (e.getX() - p.getX()) + (e.getZ() - p.getZ()) * (e.getZ() - p.getZ()) <= r * r);
		Sis.yapidan(() -> {
			for (ServerPlayer o : izleyenler) {
				// Dron: sahibinin omzunun üstünde dönen ışık
				double a = l.getGameTime() * 0.35;
				gonder(l, o, ParticleTypes.END_ROD, p.getX() + Math.cos(a) * 0.8, p.getY() + 2.3, p.getZ() + Math.sin(a) * 0.8, 1, 0, 0);
				// Yarıçap halkası (seyrek)
				int n = Math.max(16, (int) (r * 2));
				for (int i = 0; i < n; i++) {
					double b = Math.PI * 2 * i / n;
					gonder(l, o, new DustParticleOptions(TOTEM_RENGI, 0.8F), p.getX() + Math.cos(b) * r, p.getY() + 0.2, p.getZ() + Math.sin(b) * r, 1, 0, 0);
				}
				for (Totem t : acilan) gonder(l, o, new DustParticleOptions(TOTEM_RENGI, 1.2F), t.getX(), t.getY() + 0.5, t.getZ(), 6, 0.25, 0.3);
				for (LivingEntity e : sezilen) {
					int renk = e instanceof ServerPlayer || e instanceof Kukla ? SAMPIYON_RENGI : DIGER_RENGI;
					for (double y = 0.2; y < e.getBbHeight(); y += 0.35) {
						gonder(l, o, new DustParticleOptions(renk, 1.3F), e.getX(), e.getY() + y, e.getZ(), 2, e.getBbWidth() * 0.3, 0.08);
					}
				}
			}
		});
	}

	/** Mercekle sezilecek rakip: takımın şu an göremediği (görünmez, sisteki, çalıdaki) rakip şampiyon / minyon / kukla. */
	private static boolean sezilir(LivingEntity e, String takim) {
		String t;
		if (e instanceof ServerPlayer o) {
			if (!Mac.katilimciMi(o) || Mac.oluMu(o)) return false;
			t = Takimlar.takimi(o);
		} else if (e instanceof Minyon m) {
			t = m.takim();
		} else if (e instanceof Kukla && e.getTeam() != null) {
			t = e.getTeam().getName();
		} else {
			return false;
		}
		return t != null && !t.equals(takim) && (Sis.gizliMi(takim, e) || com.kuzencraft.sampiyonlar.champion.Gorunmezlik.aktif(e));
	}

	private static void gonder(ServerLevel l, ServerPlayer o, ParticleOptions tip, double x, double y, double z, int adet, double yay, double dikey) {
		l.sendParticles(o, tip, true, true, x, y, z, adet, yay, dikey, yay, 0);
	}

	/** Testler: sezilecek birim sayısı (siluet gösterilecekler). */
	public static int sezilenSayisi(ServerPlayer p) {
		String takim = Takimlar.takimi(p);
		if (takim == null) return 0;
		double r = yaricap(p);
		return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r, 4, r), e -> e != p && e.isAlive() && sezilir(e, takim)
				&& (e.getX() - p.getX()) * (e.getX() - p.getX()) + (e.getZ() - p.getZ()) * (e.getZ() - p.getZ()) <= r * r).size();
	}
}
