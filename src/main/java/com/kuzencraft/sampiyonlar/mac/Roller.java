package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/**
 * LoL rolleri: Üst, Orman, Orta, Nişancı (alt), Destek. Lobide seçilir ({@link Lobi#rolSec}); seçim ekranındaki rol
 * düğmeleri yalnız filtre. Şampiyonu dayatmaz (off-role serbest; rol koridoru belirler); takım arkadaşlarına skor
 * tablosunda ve minimapte görünür. Orman seçen oyuncuya Çarpma kendiliğinden verilir, başka role geçince geri alınır.
 */
public final class Roller {
	private Roller() {}

	public record Rol(String id, String ad, String kisa, int renk) {
		/** Oyuncunun dilinde ad (yalnız istemcide). */
		public String adMetni() {
			return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.rol." + id);
		}

		/** Oyuncunun dilinde kısaltma (yalnız istemcide). */
		public String kisaMetni() {
			return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.rol." + id + ".kisa");
		}
	}

	public static final List<Rol> HEPSI = List.of(
			new Rol("ust", "Üst", "ÜST", 0xFFE0A050),
			new Rol("orman", "Orman", "ORM", 0xFF6AD06A),
			new Rol("orta", "Orta", "ORT", 0xFF6AB8FF),
			new Rol("alt", "Nişancı", "NİŞ", 0xFFFF7A6A),
			new Rol("destek", "Destek", "DES", 0xFFE8D06A));

	public static Rol bul(String id) {
		for (Rol r : HEPSI) if (r.id().equals(id)) return r;
		return null;
	}

	/** Skor tablosu sırası (LoL: Üst, Orman, Orta, Nişancı, Destek); rolsüz ya da bilinmeyen en sonda. */
	public static int sira(String id) {
		for (int i = 0; i < HEPSI.size(); i++) if (HEPSI.get(i).id().equals(id)) return i;
		return HEPSI.size();
	}

	/** Oyuncunun rolü ("" = yok). ARAM maçında rol yoktur (rol görevleri de işlemez): hep "". */
	public static String rol(ServerPlayer p) {
		if (MacModu.aram()) return "";
		String r = p.getAttached(Sampiyonlar.ROL);
		return r == null ? "" : r;
	}

	/** @return hata ya da null */
	public static String sec(ServerPlayer p, String id) {
		if (!id.isEmpty() && bul(id) == null) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.rol.bilinmeyen");
		if (Mac.asama() == Mac.Asama.OYUN && Mac.katilimciMi(p)) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.rol.macta_degismez");
		if (!id.isEmpty() && !Botlar.rolGecerli(id)) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.rol.aram_orman"); // ARAM: orman (ve Çarpma) yok
		String eski = rol(p);
		p.setAttached(Sampiyonlar.ROL, id);
		String[] b = SihirdarBuyuleri.secili(p);
		if ("orman".equals(id) && !b[0].equals("carpma") && !b[1].equals("carpma")) {
			// Sıçramayı koru: Çarpma öbür yuvaya
			SihirdarBuyuleri.sec(p, b[1].equals("sicrama") ? 0 : 1, "carpma");
		} else if (!"orman".equals(id) && "orman".equals(eski)) {
			for (int i = 0; i < 2; i++) {
				if (b[i].equals("carpma")) SihirdarBuyuleri.sec(p, i, b[1 - i].equals("tutusturma") ? "iyilestirme" : "tutusturma");
			}
		}
		SihirdarBuyuleri.gonder(p);
		return null;
	}
}
