package com.kuzencraft.sampiyonlar.champion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Gölge kopyaları (Zed'in Yaşayan Gölge'si gibi): oyuncunun bir noktaya gönderdiği, belli süre duran, hedef alınamayan
 * kopyalar. Şampiyon, gölgelerin konumlarından yeteneklerini tekrarlar ({@link #golgeler}) ve gölgeyle yer değiştirebilir
 * ({@link #yerDegistir}). Gölge gönderildiği yere {@code hiz} ile kayar; yolda da konumu güncellenir (kayarken de taklit eder).
 * Görsel: kayarken {@code kaymaStili} mermisi, durunca {@code durusStili} yer efekti (silüet).
 */
public final class Golgeler {
	public static final class Golge {
		public final ServerPlayer sahip;
		/** Gölgeyi ayırt eden ad (ör. "w", "r"); aynı sahipte aynı türden en fazla bir gölge. */
		public final String tur;
		private Vec3 konum;
		private Vec3 varis;
		private final double hiz;
		private int kalan;
		private final int durusStili, kaymaStili;
		private int gorsel;

		private Golge(ServerPlayer sahip, String tur, Vec3 bas, Vec3 varis, double hiz, int sure, int durusStili, int kaymaStili) {
			this.sahip = sahip;
			this.tur = tur;
			this.konum = bas;
			this.varis = varis;
			this.hiz = hiz;
			this.kalan = sure;
			this.durusStili = durusStili;
			this.kaymaStili = kaymaStili;
		}

		/** Şu anki konum (ayak hizası). */
		public Vec3 konum() {
			return konum;
		}

		/** Göz hizası (yetenek tekrarlarının başlangıç noktası). */
		public Vec3 goz() {
			return konum.add(0, 1.5, 0);
		}

		public int kalan() {
			return kalan;
		}

		/** Hâlâ kayıyor mu? */
		public boolean kayiyor() {
			return varis != null;
		}
	}

	private static final Map<UUID, List<Golge>> GOLGELER = new HashMap<>();

	private Golgeler() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Golgeler::tick);
	}

	/**
	 * Gölge oluşturur: {@code bas}'tan {@code varis}'e {@code hiz} (blok/tick) ile kayar, {@code sure} tick sonra kaybolur.
	 * Aynı türden eski gölge varsa kaldırılır.
	 */
	public static Golge olustur(ServerPlayer sahip, String tur, Vec3 bas, Vec3 varis, double hiz, int sure, int durusStili, int kaymaStili) {
		Golge eski = bul(sahip, tur);
		if (eski != null) kaldir(eski);
		Golge g = new Golge(sahip, tur, bas, varis, hiz, sure, durusStili, kaymaStili);
		ServerLevel level = sahip.level();
		double mesafe = bas.distanceTo(varis);
		if (mesafe < 0.3) {
			g.varis = null;
			g.konum = varis;
			g.gorsel = GorselEfekt.yer(level, durusStili, varis, 1, sure);
		} else if (kaymaStili > 0) {
			g.gorsel = GorselEfekt.mermi(level, kaymaStili, bas.add(0, 0.1, 0), varis.subtract(bas), hiz, mesafe, 1, null);
		}
		GOLGELER.computeIfAbsent(sahip.getUUID(), k -> new ArrayList<>()).add(g);
		return g;
	}

	/** Sahibin bütün gölgeleri (kayanlar dahil). */
	public static List<Golge> golgeler(ServerPlayer sahip) {
		List<Golge> l = GOLGELER.get(sahip.getUUID());
		return l == null ? List.of() : List.copyOf(l);
	}

	public static Golge bul(ServerPlayer sahip, String tur) {
		for (Golge g : golgeler(sahip)) if (g.tur.equals(tur)) return g;
		return null;
	}

	public static void kaldir(Golge g) {
		List<Golge> l = GOLGELER.get(g.sahip.getUUID());
		if (l != null) l.remove(g);
		if (g.gorsel > 0) GorselEfekt.bitir(g.sahip.level(), g.gorsel, g.konum);
		g.gorsel = 0;
	}

	public static void hepsiniKaldir(ServerPlayer sahip) {
		for (Golge g : golgeler(sahip)) kaldir(g);
	}

	/**
	 * Oyuncu gölgeyle yer değiştirir (gölge oyuncunun eski yerine geçer). Gölge hâlâ kayıyorsa durduğu yer şu anki konumu olur.
	 * @return başarılı mı (gölgenin olduğu yere sığmıyorsa hayır)
	 */
	public static boolean yerDegistir(ServerPlayer oyuncu, Golge g) {
		ServerLevel level = oyuncu.level();
		Vec3 eski = oyuncu.position();
		Vec3 hedef = g.konum;
		AABB kutu = oyuncu.getBoundingBox().move(hedef.subtract(eski));
		if (!level.noCollision(oyuncu, kutu)) {
			hedef = hedef.add(0, 1, 0);
			if (!level.noCollision(oyuncu, oyuncu.getBoundingBox().move(hedef.subtract(eski)))) return false;
		}
		if (AtilmaEngeli.yereBagliMi(oyuncu)) return false; // yere bağlı: yer değiştirme olmaz
		Hareket.durdur(oyuncu);
		Hareket.isinlanNoktaya(oyuncu, hedef);
		if (g.gorsel > 0) GorselEfekt.bitir(level, g.gorsel, g.konum);
		g.varis = null;
		g.konum = eski;
		g.gorsel = GorselEfekt.yer(level, g.durusStili, eski, 1, g.kalan);
		level.playSound(null, hedef.x, hedef.y, hedef.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.6F, 0.6F);
		return true;
	}

	private static void tick(MinecraftServer server) {
		if (GOLGELER.isEmpty()) return;
		for (Iterator<Map.Entry<UUID, List<Golge>>> it = GOLGELER.entrySet().iterator(); it.hasNext();) {
			List<Golge> l = it.next().getValue();
			for (Iterator<Golge> gi = l.iterator(); gi.hasNext();) {
				Golge g = gi.next();
				ServerLevel level = g.sahip.level();
				if (g.sahip.isRemoved() || !g.sahip.isAlive() || --g.kalan <= 0) {
					if (g.gorsel > 0) GorselEfekt.bitir(level, g.gorsel, g.konum);
					gi.remove();
					continue;
				}
				if (g.varis != null) {
					Vec3 fark = g.varis.subtract(g.konum);
					double d = fark.length();
					if (d <= g.hiz) {
						g.konum = g.varis;
						g.varis = null;
						if (g.gorsel > 0) GorselEfekt.bitir(level, g.gorsel, g.konum);
						g.gorsel = GorselEfekt.yer(level, g.durusStili, g.konum, 1, g.kalan);
					} else {
						g.konum = g.konum.add(fark.scale(g.hiz / d));
					}
				}
			}
			if (l.isEmpty()) it.remove();
		}
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}) ve sunucu kapanışı: bütün oyuncuların gölgeleri kalkar (görselleri {@link GorselEfekt#hepsiniTemizle}). */
	public static void hepsiniTemizle() {
		GOLGELER.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("Golgeler", Golgeler::hepsiniTemizle); } // sıfırlama defteri
}
