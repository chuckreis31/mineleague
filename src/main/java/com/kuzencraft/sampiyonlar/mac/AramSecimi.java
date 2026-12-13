package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.SecimDurumPayload;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * ARAM şampiyon seçimi (Ar-Ge 26 aşama 4d; wiki ARAM → Champion Select, V25.13'ten beri). Sayılar {@code lol/aram.json → secim}.
 * <ol>
 *   <li><b>Gösterim</b> ({@code gosterimSuresi} 15 sn): her katılımcıya iki takımda eşsiz {@code kartSayisi} (2) rastgele şampiyon,
 *       {@code ucuncuKartIhtimali} ile bir kart daha. Karta tıklayan onu alır; seçmediği kartları takımın <b>kulübesine</b> gider.
 *       Seçtikten {@code takasBeklemesi} (3) sn sonra yalnız kendi kartlarına (kulübeden) geçebilir; her geçişten sonra 3 sn bekler.
 *       Herkes seçince evre {@code erkenBitis} (3) sn sonra biter; seçmeyene kartlarından biri rastgele verilir.</li>
 *   <li><b>Son hazırlık</b> ({@code sonlandirmaSuresi} 45 sn): {@code kulubeKilidi} (3) sn sonra kulübedeki her şampiyon bütün takıma
 *       açılır. Geçen oyuncu 3 sn bekler; bıraktığı şampiyonu takım arkadaşları 3 sn alamaz.</li>
 * </ol>
 * Yasak, sıra ve rol yok; rakibin kartları, kulübesi ve seçimi görünmez (blind). Seçim {@link Mac#secimKontrol} →
 * {@link #kontrol} ile denetlenir, şampiyon {@code ModNetworking.sec} ile verilir, {@link Mac#kilitlendi} → {@link #secildi} kulübeyi günceller.
 */
public final class AramSecimi {
	private AramSecimi() {}

	public enum Evre { YOK, GOSTERIM, SONLANDIRMA }

	/** Katılımcının kartları ve seçimi. */
	private static final class Oyuncu {
		final String takim;
		final List<String> kartlar = new ArrayList<>();
		String secilen;
		/** Bir sonraki geçişin serbest olduğu tick (sunucu tick sayacı). */
		int bekleme;

		Oyuncu(String takim) {
			this.takim = takim;
		}
	}

	/** Kulübedeki şampiyon: kimin kartıydı, son bırakan ve takım arkadaşlarına serbest olduğu tick. */
	private record Yer(UUID sahip, UUID birakan, int serbest) {}

	private static Evre evre = Evre.YOK;
	private static int sayac;
	private static int sonlandirmaBas;
	private static boolean hizli;
	private static final Map<UUID, Oyuncu> OYUNCULAR = new LinkedHashMap<>();
	private static final Map<String, LinkedHashMap<String, Yer>> KULUBE = new HashMap<>();
	/** Testler: kart dağıtımının tohumu (null = rastgele). */
	public static Long tohum;

	private static JsonObject ayar() {
		JsonObject a = LolVeri.aram();
		return a.has("secim") ? a.getAsJsonObject("secim") : new JsonObject();
	}

	private static double d(String anahtar, double varsayilan) {
		JsonObject a = ayar();
		return a.has(anahtar) ? a.get(anahtar).getAsDouble() : varsayilan;
	}

	private static int tick(String anahtar) {
		return (int) Math.round(d(anahtar, 0) * 20);
	}

	private static int simdi(MinecraftServer server) {
		return server.getTickCount();
	}

	public static Evre evre() {
		return evre;
	}

	/** ARAM seçimi sürüyor mu? */
	public static boolean etkin() {
		return evre != Evre.YOK;
	}

	/** Şimdiki evrenin kalan süresi (tick). */
	public static int kalanTick() {
		return etkin() ? Math.max(0, sayac) : 0;
	}

	// --- Başlangıç -----------------------------------------------------------------------------------

	/** {@code Mac.baslat} (mod ARAM): kartları dağıtır, botlar hemen ilk kartını alır. */
	static void basla(MinecraftServer server, List<ServerPlayer> oyuncular) {
		sifirla();
		evre = Evre.GOSTERIM;
		sayac = Math.max(1, tick("gosterimSuresi"));
		Random r = tohum != null ? new Random(tohum) : new Random();
		List<String> havuz = new ArrayList<>();
		for (Champion c : ChampionRegistry.all()) havuz.add(c.id());
		Collections.shuffle(havuz, r);
		int kart = (int) Math.round(d("kartSayisi", 2));
		double ucuncu = d("ucuncuKartIhtimali", 0);
		int i = 0;
		for (ServerPlayer p : oyuncular) {
			Oyuncu o = new Oyuncu(Takimlar.takimi(p));
			int n = kart + (r.nextDouble() < ucuncu ? 1 : 0);
			for (int k = 0; k < n && i < havuz.size(); k++) o.kartlar.add(havuz.get(i++));
			OYUNCULAR.put(p.getUUID(), o);
			KULUBE.computeIfAbsent(o.takim, t -> new LinkedHashMap<>());
		}
		for (ServerPlayer p : oyuncular) {
			Oyuncu o = OYUNCULAR.get(p.getUUID());
			if (p instanceof Bot b && !o.kartlar.isEmpty()) {
				com.kuzencraft.sampiyonlar.network.ModNetworking.sec(p, o.kartlar.getFirst());
				Botlar.buyuAta(b, ChampionRegistry.get(o.kartlar.getFirst()), b.zeka.rol); // ARAM büyü çifti (Sıçrama + Tuttur)
			}
		}
	}

	// --- Kurallar ------------------------------------------------------------------------------------

	/** {@link Mac#secimKontrol} (ARAM seçiminde): bu şampiyona geçebilir mi? @return hata ({@code Ceviri.kod}) ya da null */
	static String kontrol(ServerPlayer p, Champion c) {
		Oyuncu o = OYUNCULAR.get(p.getUUID());
		if (o == null) return null;
		if (c == null) return Ceviri.kod("sampiyonlar.aram.secim.birakilmaz");
		if (c.id().equals(o.secilen)) return Ceviri.kod("sampiyonlar.aram.secim.zaten");
		int simdi = simdi(p.level().getServer());
		if (o.secilen == null) {
			return o.kartlar.contains(c.id()) ? null : Ceviri.kod("sampiyonlar.aram.secim.kartin_degil", Ceviri.sampiyon(c));
		}
		Yer y = KULUBE.getOrDefault(o.takim, new LinkedHashMap<>()).get(c.id());
		if (y == null) return Ceviri.kod("sampiyonlar.aram.secim.kulubede_yok", Ceviri.sampiyon(c));
		if (simdi < o.bekleme) return Ceviri.kod("sampiyonlar.aram.secim.bekle", saniye(o.bekleme - simdi));
		if (!p.getUUID().equals(y.sahip) && !kulubeAcik(simdi)) return Ceviri.kod("sampiyonlar.aram.secim.kilitli", Ceviri.sampiyon(c));
		if (!p.getUUID().equals(y.birakan) && simdi < y.serbest) return Ceviri.kod("sampiyonlar.aram.secim.bekle", saniye(y.serbest - simdi));
		return null;
	}

	private static String saniye(int tick) {
		return String.valueOf((tick + 19) / 20);
	}

	/** Takım arkadaşlarının kartları alınabilir mi (son hazırlıkta {@code kulubeKilidi} sn sonra)? */
	private static boolean kulubeAcik(int simdi) {
		return evre == Evre.SONLANDIRMA && simdi >= sonlandirmaBas + tick("kulubeKilidi");
	}

	/** {@link Mac#kilitlendi}: şampiyon verildi; ilk seçimde kalan kartlar kulübeye, geçişte eskisi kulübeye. */
	static void secildi(ServerPlayer p, String id) {
		Oyuncu o = OYUNCULAR.get(p.getUUID());
		if (o == null || id.equals(o.secilen)) return;
		MinecraftServer server = p.level().getServer();
		int simdi = simdi(server);
		LinkedHashMap<String, Yer> kulube = KULUBE.computeIfAbsent(o.takim, t -> new LinkedHashMap<>());
		int bekle = tick("takasBeklemesi");
		if (o.secilen == null) {
			for (String k : o.kartlar) if (!k.equals(id)) kulube.put(k, new Yer(p.getUUID(), null, 0));
		} else {
			kulube.remove(id);
			kulube.put(o.secilen, new Yer(sahibi(o.secilen, p.getUUID()), p.getUUID(), simdi + bekle));
		}
		o.secilen = id;
		o.bekleme = simdi + bekle;
		if (evre == Evre.GOSTERIM && hepsiSecti()) sayac = Math.min(sayac, Math.max(1, tick("erkenBitis")));
	}

	/** Bir şampiyonun ilk sahibi (kimin kartıydı; bulunamazsa {@code varsayilan}). */
	private static UUID sahibi(String id, UUID varsayilan) {
		for (Map.Entry<UUID, Oyuncu> en : OYUNCULAR.entrySet()) if (en.getValue().kartlar.contains(id)) return en.getKey();
		return varsayilan;
	}

	private static boolean hepsiSecti() {
		for (Oyuncu o : OYUNCULAR.values()) if (o.secilen == null) return false;
		return true;
	}

	// --- Tick ----------------------------------------------------------------------------------------

	/** {@code Mac.secimTick}: evreleri işletir. @return seçim bitti mi (maç başlamalı) */
	static boolean tick(MinecraftServer server) {
		if (--sayac > 0) return false;
		if (evre == Evre.GOSTERIM) {
			gosterimBitti(server);
			if (hizli) return true;
			evre = Evre.SONLANDIRMA;
			sonlandirmaBas = simdi(server);
			sayac = Math.max(1, tick("sonlandirmaSuresi"));
			for (ServerPlayer p : Mac.katilimcilar(server)) {
				p.sendSystemMessage(Component.translatable("sampiyonlar.aram.secim.sonlandirma", (int) Math.round(d("sonlandirmaSuresi", 0)),
						(int) Math.round(d("kulubeKilidi", 0))).withStyle(ChatFormatting.GOLD));
			}
			return false;
		}
		return true;
	}

	/** Gösterim bitti: seçmeyene kartlarından biri rastgele (çevrimdışıya ön seçim olarak, girişte verilir). */
	private static void gosterimBitti(MinecraftServer server) {
		Random r = new Random();
		for (Map.Entry<UUID, Oyuncu> en : OYUNCULAR.entrySet()) {
			Oyuncu o = en.getValue();
			if (o.secilen != null || o.kartlar.isEmpty()) continue;
			String id = o.kartlar.get(r.nextInt(o.kartlar.size()));
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			if (p != null) {
				com.kuzencraft.sampiyonlar.network.ModNetworking.sec(p, id);
				if (o.secilen != null) continue;
			}
			// Çevrimdışı (ya da verilemedi): ön seçim + kilit; maç girişte verir (Mac.gecKatil → sureDoldu)
			Mac.Istatistik s = Mac.istatistikUuid(en.getKey());
			if (s != null) {
				s.onSecim = id;
				s.kilitli = true;
			}
			LinkedHashMap<String, Yer> kulube = KULUBE.computeIfAbsent(o.takim, t -> new LinkedHashMap<>());
			for (String k : o.kartlar) if (!k.equals(id)) kulube.put(k, new Yer(en.getKey(), null, 0));
			o.secilen = id;
		}
	}

	/** Testler ({@code Mac.secimSayaci}): evre {@code tick} sonra biter, gösterim bitince son hazırlık atlanır. */
	static void testSayaci(int tick) {
		hizli = true;
		sayac = tick;
	}

	/** Testler: şimdiki evre {@code tick} sonra biter (gösterimden sonra son hazırlık da işler; {@link #testSayaci}'nın tersine). */
	public static void testSure(int tick) {
		sayac = tick;
	}

	/** Testler: oyuncunun kartlarına bu şampiyonu ekler (başkasının kartında / kulübede ise oradan alır). */
	public static void testKarti(ServerPlayer p, String id) {
		Oyuncu o = OYUNCULAR.get(p.getUUID());
		if (o == null || o.kartlar.contains(id)) return;
		for (Oyuncu b : OYUNCULAR.values()) b.kartlar.remove(id);
		for (LinkedHashMap<String, Yer> k : KULUBE.values()) k.remove(id);
		o.kartlar.addFirst(id);
	}

	// --- Durum (istemci + testler) ---------------------------------------------------------------------

	/** Oyuncunun kartları (testler, durum paketi). */
	public static List<String> kartlar(UUID u) {
		Oyuncu o = OYUNCULAR.get(u);
		return o == null ? List.of() : List.copyOf(o.kartlar);
	}

	/** Bu takımın kulübesi (sırayla). */
	public static List<String> kulube(String takim) {
		LinkedHashMap<String, Yer> k = KULUBE.get(takim);
		return k == null ? List.of() : List.copyOf(k.keySet());
	}

	/** Bu katılımcının göreceği kulübe: şampiyon + durum ({@link SecimDurumPayload.Kart}). */
	static List<SecimDurumPayload.Kart> kulubeDurumu(ServerPlayer p) {
		Oyuncu o = OYUNCULAR.get(p.getUUID());
		if (o == null) return List.of();
		int simdi = simdi(p.level().getServer());
		List<SecimDurumPayload.Kart> l = new ArrayList<>();
		for (Map.Entry<String, Yer> en : KULUBE.getOrDefault(o.takim, new LinkedHashMap<>()).entrySet()) {
			Yer y = en.getValue();
			int durum = !p.getUUID().equals(y.sahip) && !kulubeAcik(simdi) ? SecimDurumPayload.Kart.KILITLI
					: !p.getUUID().equals(y.birakan) && simdi < y.serbest ? SecimDurumPayload.Kart.BEKLIYOR : SecimDurumPayload.Kart.SERBEST;
			l.add(new SecimDurumPayload.Kart(en.getKey(), durum));
		}
		return l;
	}

	/** Bu katılımcının bir sonraki geçişine kalan saniye (0 = serbest). */
	static int beklemeSn(ServerPlayer p) {
		Oyuncu o = OYUNCULAR.get(p.getUUID());
		if (o == null || o.secilen == null) return 0;
		int k = o.bekleme - simdi(p.level().getServer());
		return k > 0 ? (k + 19) / 20 : 0;
	}

	/** Oyuncu ilk kartını seçti mi? */
	public static boolean secti(UUID u) {
		Oyuncu o = OYUNCULAR.get(u);
		return o != null && o.secilen != null;
	}

	static void sifirla() {
		evre = Evre.YOK;
		sayac = 0;
		sonlandirmaBas = 0;
		hizli = false;
		OYUNCULAR.clear();
		KULUBE.clear();
	}

	/** Oyuncunun şu anki şampiyonu (attachment) kaydedilenle aynı mı (testler). */
	public static String secilen(ServerPlayer p) {
		Oyuncu o = OYUNCULAR.get(p.getUUID());
		return o == null ? null : o.secilen != null ? o.secilen : p.getAttached(Sampiyonlar.SECILI_SAMPIYON);
	}

	static {
		MacDurumu.kaydet("AramSecimi", null, b -> sifirla(), b -> sifirla());
		MacDurumu.kanca("AramSecimi.tohum", () -> tohum = null);
	}
}
