package com.kuzencraft.sampiyonlar.client;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.network.ObjektifPayload;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;

/**
 * Objektif zamanlayıcıları ve takımların ejderhaları (LoL'deki gibi herkese açık bilgi). Durum sunucudan gelir
 * ({@link ObjektifPayload}, mutlak oyun saniyesi); sayaç oyun süresinden hesaplanır. Çizimler özgün: her objektifin türüne
 * göre renkli yuvarlak içinde 7x7 piksel şekil. Hem Tab ekranı ({@link TabEkrani}) hem üst bilgi çubuğu ({@link MacHud}) kullanır.
 */
public final class ObjektifHud {
	public static volatile ObjektifPayload durum = ObjektifPayload.BOS;

	private static final int BEYAZ = 0xFFF0ECE0, GRI = 0xFF9A9A90, YESIL = 0xFF50E070;

	private ObjektifHud() {}

	// --- Şekiller (7x7; '#' dolu) -----------------------------------------------------------------------------------
	private static final String[] ALEV = {"...#...", "..##...", "..###.#", ".######", "#######", ".#####.", "..###.."};
	private static final String[] DAG = {"...#...", "..###..", "..###..", ".#####.", ".#####.", "#######", "#######"};
	private static final String[] DALGA = {".......", ".##..##", "#..##..", ".......", ".##..##", "#..##..", "......."};
	private static final String[] BULUT = {".......", "..###..", ".#####.", "#######", "#######", ".#####.", "......."};
	private static final String[] ELMAS = {"...#...", "..###..", ".#####.", "#######", ".#####.", "..###..", "...#..."};
	private static final String[] DAMLA = {"...#...", "...#...", "..###..", ".#####.", "#######", "#######", ".#####."};
	private static final String[] TAC = {"#.#.#.#", "#######", "#######", ".#####.", ".#####.", ".#####.", "......."};
	private static final String[] YILDIZ = {"...#...", "...#...", "#######", ".#####.", "..###..", ".##.##.", ".#...#."};
	private static final String[] BOYNUZ = {"#.....#", "##...##", ".#####.", "..###..", "..###..", ".#####.", "...#..."};
	private static final String[] KUMELER = {"..#.#..", ".#####.", "..###..", "#.#.#.#", "#######", ".#####.", "..#.#.."};
	private static final String[] GOZ = {".......", "..###..", ".#...#.", "###.###", ".#...#.", "..###..", "......."};

	/** Objektif türünün adı yoksa {@code null}: kimlik "ejder:tür", "kadim", "baron", "larva", "gozcu". */
	private static String[] sekil(String tur) {
		if (tur.startsWith(ObjektifPayload.EJDER)) {
			return switch (tur.substring(ObjektifPayload.EJDER.length())) {
				case "cehennem" -> ALEV;
				case "dag" -> DAG;
				case "okyanus" -> DALGA;
				case "bulut" -> BULUT;
				case "hextech" -> ELMAS;
				case "kimya" -> DAMLA;
				default -> ALEV;
			};
		}
		return switch (tur) {
			case ObjektifPayload.KADIM -> TAC;
			case ObjektifPayload.BARON -> BOYNUZ;
			case ObjektifPayload.LARVA -> KUMELER;
			case ObjektifPayload.GOZCU -> GOZ;
			default -> YILDIZ;
		};
	}

	/** Objektifin rengi (json'daki ejderha/Kadim/larva/Gözcü rengi; Baron mor). */
	public static int renk(String tur) {
		JsonObject e = LolVeri.epik();
		String hex = null;
		if (tur.startsWith(ObjektifPayload.EJDER)) {
			JsonObject t = e.getAsJsonObject("ejder").getAsJsonObject("turler").getAsJsonObject(tur.substring(ObjektifPayload.EJDER.length()));
			if (t != null && t.has("renk")) hex = t.get("renk").getAsString();
		} else if (e.has(tur) && e.get(tur).isJsonObject() && e.getAsJsonObject(tur).has("renk")) {
			hex = e.getAsJsonObject(tur).get("renk").getAsString();
		}
		if (hex == null) return tur.equals(ObjektifPayload.BARON) ? 0xFFB060F0 : 0xFFC0C0C0;
		try {
			return 0xFF000000 | Integer.parseInt(hex, 16);
		} catch (NumberFormatException ex) {
			return 0xFFC0C0C0;
		}
	}

	/** Ruh türünün rengi (ejderha türüyle aynı). */
	public static int ruhRengi(String ruh) {
		return renk(ObjektifPayload.EJDER + ruh);
	}

	/** Türün şeklini {@code boyut} (en az 9) piksellik renkli bir yuvaya çizer; {@code sonuk} gri çizer; {@code halka} dış çerçeve rengi. */
	public static void ikon(GuiGraphicsExtractor g, String tur, int x, int y, int boyut, boolean sonuk, int halka) {
		int renk = sonuk ? 0xFF505058 : renk(tur);
		g.fill(x, y, x + boyut, y + boyut, 0xFF0C1218);
		g.outline(x, y, boyut, boyut, halka);
		String[] s = sekil(tur);
		int ox = x + (boyut - 7) / 2, oy = y + (boyut - 7) / 2;
		for (int r = 0; r < 7; r++) {
			for (int c = 0; c < 7; c++) if (s[r].charAt(c) == '#') g.fill(ox + c, oy + r, ox + c + 1, oy + r + 1, renk);
		}
	}

	/** Ruh ikonu: ejderha rengiyle dolu yuva üzerinde parlak yıldız. */
	public static void ruhIkonu(GuiGraphicsExtractor g, String ruh, int x, int y, int boyut) {
		int renk = ruhRengi(ruh);
		g.fill(x, y, x + boyut, y + boyut, renk & 0x80FFFFFF | 0x80000000);
		g.outline(x, y, boyut, boyut, 0xFFF0C860);
		int ox = x + (boyut - 7) / 2, oy = y + (boyut - 7) / 2;
		for (int r = 0; r < 7; r++) {
			for (int c = 0; c < 7; c++) if (YILDIZ[r].charAt(c) == '#') g.fill(ox + c, oy + r, ox + c + 1, oy + r + 1, 0xFFFFFFFF);
		}
	}

	// --- Süre ---------------------------------------------------------------------------------------------------

	/** Objektifin doğmasına kalan saniye (sayaç yoksa/canlıysa 0). */
	public static int kalan(ObjektifPayload.Obj o) {
		return o.canli() ? 0 : Math.max(0, o.dogmaSn() - MacHud.durum.sureSn());
	}

	public static String sure(int sn) {
		return String.format("%d:%02d", sn / 60, sn % 60);
	}

	/** Objektifin yazısı: canlıysa "Canlı", sayaçtaysa kalan süre. */
	public static String yazi(ObjektifPayload.Obj o) {
		return o.canli() ? I18n.get("sampiyonlar.tab.objektif_canli") : sure(kalan(o));
	}

	/** Objektiflerin görünen listesi (sunucudan geldiği sırayla: ejderha, Baron, ...). */
	public static List<ObjektifPayload.Obj> liste() {
		return new ArrayList<>(durum.objektifler());
	}

	/** Bir objektifi ikon + yazı olarak çizer; dönüş: ayrılan genişlik. */
	public static int satirIci(GuiGraphicsExtractor g, Font f, ObjektifPayload.Obj o, int x, int y) {
		boolean canli = o.canli();
		ikon(g, o.tur(), x, y, 9, false, canli ? YESIL : 0xFF2A3440);
		String t = yazi(o);
		g.text(f, t, x + 11, y + 1, canli ? YESIL : kalan(o) <= 30 ? 0xFFFFD060 : BEYAZ, true);
		return 11 + f.width(t);
	}

	/** Üst bilgi çubuğunun altına küçük hâli: objektifler yan yana, ortalı. Dönüş: ayrılan yükseklik (0 = çizilmedi). */
	public static int ustSerit(GuiGraphicsExtractor g, Font f, int ortaX, int y) {
		List<ObjektifPayload.Obj> l = liste();
		if (l.isEmpty()) return 0;
		int ara = 8, w = -ara;
		for (var o : l) w += 11 + f.width(yazi(o)) + ara;
		int x = ortaX - w / 2 - 4;
		g.fill(x, y, x + w + 8, y + 13, 0xB0060A0E);
		g.fill(x, y + 12, x + w + 8, y + 13, AltPanel.KENAR);
		int cx = x + 4;
		for (var o : l) cx += satirIci(g, f, o, cx, y + 2) + ara;
		return 14;
	}
}
