package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.KampPayload;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Gözetleme noktası (Ar-Ge 21 §14.1; haritanın imza mekaniği, yengecin hız türbesinin yerine): nehirdeki sabit noktanın
 * dairesinde tek başına duran takım noktayı ele geçirir, süre dolana ya da rakip alana kadar çevresini görür
 * ({@link EkGorus#kaynaklar} → {@link Sis}; duvar keser). Yerler {@link VadiNoktalari#gozetlemeler()} (hazır haritanın
 * "gozetleme" yuvaları), sayılar setin {@code imza.gozetleme} bloğu. İkisinden biri yoksa nokta kurulmaz ve özellik kapalıdır
 * (LoL kopyası / SR: {@link #acik()} false, hız türbesi çalışır).
 * <p>
 * Sis kuralı: görüş yalnız sahip takıma gider; sahiplik bilgisi takım başına <b>son görülen</b> hâliyle tutulur
 * ({@link Nokta#bilinen}): noktayı görmeyen takım minimapte en son gördüğü durumu görür. İlerleme yazısı yalnız dairedekilere.
 */
public final class Gozetleme {
	/** Denetim aralığı (tick): ilerleme bu adımla sayılır. */
	private static final int ADIM = 5;
	private static final int BEYAZ = 0xE8F4FF, DOST_RENK = 0x4A9AFF, RAKIP_RENK = 0xFF4A4A, ILERLEME_RENK = 0xFFD060;

	/** Bir gözetleme noktası ve durumu. */
	public static final class Nokta {
		public final Vec3 merkez;
		private String sahip, ilerleyen;
		private int bitis, ilerleme;
		private boolean cekisme;
		/** takım → o takımın bildiği sahip (yoksa: tarafsız biliyor). */
		private final Map<String, String> bilinen = new HashMap<>();

		Nokta(Vec3 merkez) {
			this.merkez = merkez;
		}

		/** Sahip takım; tarafsızsa null. */
		public String sahip() {
			return sahip;
		}

		/** Sahipliğin biteceği oyun tick'i (sahip yoksa anlamsız). */
		public int bitis() {
			return bitis;
		}

		/** Şu an ele geçirmekte olan takım (yoksa null) ve biriken tick. */
		public String ilerleyen() {
			return ilerleyen;
		}

		public int ilerleme() {
			return ilerleme;
		}

		public boolean cekisme() {
			return cekisme;
		}

		/** Bu takımın bildiği sahip (son gördüğü; tarafsız biliyorsa null). */
		public String bilinen(String takim) {
			return bilinen.get(takim);
		}
	}

	private static final List<Nokta> NOKTALAR = new ArrayList<>();
	private static JsonObject veri;

	private Gozetleme() {}

	/** Bu maçta gözetleme noktası var mı (haritada yuva + sette sayı)? Varsa yengecin hız türbesi kurulmaz. */
	public static boolean acik() {
		return !NOKTALAR.isEmpty();
	}

	public static List<Nokta> noktalar() {
		return Collections.unmodifiableList(NOKTALAR);
	}

	private static int tick(String anahtar) {
		return (int) Math.round(veri.get(anahtar).getAsDouble() * 20);
	}

	/** Noktalar maçın {@code acilis}. saniyesinde açılır; öncesinde ele geçirilemez. */
	public static boolean acildi() {
		return acik() && Mac.oyunSuresi() >= tick("acilis");
	}

	// --- Maç ------------------------------------------------------------------------------------------------

	public static void kur(MinecraftServer server) {
		sifirla();
		JsonObject v = LolVeri.imza("gozetleme");
		if (v == null) return; // sette sayı yok: özellik kapalı
		ServerLevel level = VadiNoktalari.seviye(server);
		for (VadiNoktalari.Us u : VadiNoktalari.get(server).gozetlemeler()) {
			NOKTALAR.add(new Nokta(new Vec3(u.x, VadiNoktalari.guvenliY(level, u.x, u.y - 4, u.z), u.z)));
		}
		if (!NOKTALAR.isEmpty()) veri = v;
	}

	public static void sifirla() {
		NOKTALAR.clear();
		veri = null;
	}

	public static void tick(MinecraftServer server, int oyunTick) {
		if (NOKTALAR.isEmpty() || oyunTick % ADIM != 0) return;
		ServerLevel level = VadiNoktalari.seviye(server);
		double r = veri.get("yaricapBlok").getAsDouble();
		int acilis = tick("acilis"), gereken = tick("eleGecirme"), kesme = tick("hasarKesme");
		boolean acik = oyunTick >= acilis;
		List<ServerPlayer> oyuncular = Mac.katilimcilar(server);
		for (Nokta n : NOKTALAR) {
			if (n.sahip != null && oyunTick >= n.bitis) sondu(server, n);
			// Dairedeki canlı şampiyonlar (oyuncu, bot, kukla), takım takım
			List<ServerPlayer> icerde = new ArrayList<>();
			Map<String, Boolean> ilerletir = new HashMap<>(); // takım → içinde savaşta olmayan biri var mı
			for (ServerPlayer p : oyuncular) {
				String t = Takimlar.takimi(p);
				if (t == null || p.level() != level || Mac.oluMu(p) || !p.isAlive() || p.isSpectator() || !icinde(n, p.position(), r)) continue;
				icerde.add(p);
				ilerletir.merge(t, oyunTick - Epikler.sonSavasMinyonsuz(p) >= kesme, Boolean::logicalOr);
			}
			for (Kukla k : level.getEntitiesOfClass(Kukla.class, new AABB(n.merkez, n.merkez).inflate(r, 4, r), Kukla::isAlive)) {
				if (k.getTeam() != null && icinde(n, k.position(), r)) ilerletir.merge(k.getTeam().getName(), true, Boolean::logicalOr);
			}
			n.cekisme = ilerletir.size() > 1;
			String tek = ilerletir.size() == 1 ? ilerletir.keySet().iterator().next() : null;
			if (!acik) {
				n.ilerleme = 0;
				n.ilerleyen = null;
			} else if (tek != null && !tek.equals(n.sahip)) {
				if (ilerletir.get(tek)) {
					if (!tek.equals(n.ilerleyen)) {
						n.ilerleyen = tek;
						n.ilerleme = 0;
					}
					n.ilerleme += ADIM;
					if (n.ilerleme >= gereken) eleGecir(server, level, n, tek);
				}
			} else if (!n.cekisme && n.ilerleme > 0) {
				// Dairede ilerleten kimse kalmadı: ilerleme iki kat hızla geri akar
				n.ilerleme = Math.max(0, n.ilerleme - 2 * ADIM);
				if (n.ilerleme == 0) n.ilerleyen = null;
			}
			// Son görülen sahiplik: sahibi her zaman bilir, noktayı gören takım günceller
			Vec3 goz = n.merkez.add(0, LolVeri.gorus("goz"), 0);
			for (String t : new String[] {Takimlar.MAVI, Takimlar.KIRMIZI}) {
				if (t.equals(n.sahip) || Sis.noktaGoruyor(t, level, goz)) ogren(n, t);
			}
			for (ServerPlayer p : icerde) yazi(p, n, oyunTick, acilis, gereken, kesme);
			if (oyunTick % (2 * ADIM) == 0) halka(level, n, r, acik, gereken, oyunTick);
		}
	}

	private static boolean icinde(Nokta n, Vec3 p, double r) {
		double dx = p.x - n.merkez.x, dz = p.z - n.merkez.z;
		return dx * dx + dz * dz <= r * r && Math.abs(p.y - n.merkez.y) <= 4;
	}

	private static void ogren(Nokta n, String takim) {
		if (n.sahip == null) n.bilinen.remove(takim);
		else n.bilinen.put(takim, n.sahip);
	}

	private static void eleGecir(MinecraftServer server, ServerLevel level, Nokta n, String takim) {
		String eski = n.sahip;
		int sure = tick("sure");
		n.sahip = takim;
		n.bitis = Mac.oyunSuresi() + sure;
		n.ilerleme = 0;
		n.ilerleyen = null;
		ogren(n, takim);
		if (eski != null) ogren(n, eski); // elinden alınan takım o ana kadar görüyordu
		String sn = String.valueOf(sure / 20);
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			String t = Takimlar.takimi(p);
			if (takim.equals(t)) p.sendSystemMessage(Component.translatable("sampiyonlar.imza.fener.alindi", sn).withStyle(ChatFormatting.AQUA));
			else if (eski != null && eski.equals(t)) p.sendSystemMessage(Component.translatable("sampiyonlar.imza.fener.kaybedildi").withStyle(ChatFormatting.RED));
		}
		// Konumlu ses sis süzgecinden geçer (SisSesMixin): görmeyen rakip duymaz
		level.playSound(null, n.merkez.x, n.merkez.y, n.merkez.z, SoundEvents.BEACON_ACTIVATE, SoundSource.NEUTRAL, 1.0F, 1.3F);
	}

	private static void sondu(MinecraftServer server, Nokta n) {
		String eski = n.sahip;
		n.sahip = null;
		ogren(n, eski);
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			if (eski.equals(Takimlar.takimi(p))) p.sendSystemMessage(Component.translatable("sampiyonlar.imza.fener.sondu").withStyle(ChatFormatting.GRAY));
		}
	}

	/** Dairedeki oyuncuya durum yazısı (ekranın altı). */
	private static void yazi(ServerPlayer p, Nokta n, int oyunTick, int acilis, int gereken, int kesme) {
		String t = Takimlar.takimi(p);
		Component c;
		if (oyunTick < acilis) {
			c = Component.translatable("sampiyonlar.imza.fener.kapali", String.valueOf((acilis - oyunTick + 19) / 20));
		} else if (t.equals(n.sahip)) {
			c = Component.translatable("sampiyonlar.imza.fener.sizde", String.valueOf(Math.max(0, n.bitis - oyunTick + 19) / 20));
		} else if (n.cekisme) {
			c = Component.translatable("sampiyonlar.imza.fener.cekisme");
		} else if (oyunTick - Epikler.sonSavasMinyonsuz(p) < kesme && !t.equals(n.ilerleyen)) {
			c = Component.translatable("sampiyonlar.imza.fener.kesildi");
		} else {
			c = Component.translatable("sampiyonlar.imza.fener.ilerleme", String.valueOf(Math.min(100, 100 * n.ilerleme / Math.max(1, gereken))));
		}
		p.sendOverlayMessage(c);
	}

	/**
	 * Yerdeki toz halkası. Sis süzgeçli takım tozuyla gider ({@link Takimlar#tozGoreli}: noktayı görmeyen oyuncuya hiç gitmez):
	 * tarafsız beyaz, sahipli takım renginde; ele geçirilirken ilerleme kadar yayı altın.
	 */
	private static void halka(ServerLevel level, Nokta n, double r, boolean acik, int gereken, int oyunTick) {
		int adet = 24, dolu = n.ilerleme > 0 ? Math.max(1, adet * n.ilerleme / Math.max(1, gereken)) : 0;
		String takim = n.sahip != null ? n.sahip : Takimlar.MAVI;
		for (int i = 0; i < adet; i++) {
			if (!acik && i % 3 != 0) continue; // kapalıyken seyrek
			double a = i * Math.PI * 2 / adet;
			int dost = n.sahip != null ? DOST_RENK : BEYAZ, rakip = n.sahip != null ? RAKIP_RENK : BEYAZ;
			if (i < dolu) dost = rakip = ILERLEME_RENK;
			Takimlar.tozGoreli(level, takim, dost, rakip, 1.2F, n.merkez.x + Math.cos(a) * r, n.merkez.y + 0.25, n.merkez.z + Math.sin(a) * r, 1, 0, 0, 0);
		}
		if (n.sahip != null) {
			Takimlar.tozGoreli(level, takim, DOST_RENK, RAKIP_RENK, 1.6F, n.merkez.x, n.merkez.y + 2.2, n.merkez.z, 3, 0.15, 0.4, 0.15);
		}
	}

	// --- Görüş ve minimap -----------------------------------------------------------------------------------

	/** Takımın sahip olduğu noktaların görüş kaynakları ({@link EkGorus#kaynaklar}). */
	static List<EkGorus.Kaynak> kaynaklar(String takim) {
		if (NOKTALAR.isEmpty()) return List.of();
		List<EkGorus.Kaynak> l = new ArrayList<>();
		for (Nokta n : NOKTALAR) {
			if (takim.equals(n.sahip)) l.add(new EkGorus.Kaynak(n.merkez.add(0, LolVeri.gorus("goz"), 0), veri.get("gorusBlok").getAsDouble(), 0, false));
		}
		return l;
	}

	/** Takımın bildiği hâliyle minimap işaretleri ({@link KampBilgisi#liste}); {@code canli} = nokta açıldı mı. */
	static List<KampPayload.Kamp> kamplar(String takim) {
		List<KampPayload.Kamp> l = new ArrayList<>(NOKTALAR.size());
		boolean acildi = acildi();
		for (Nokta n : NOKTALAR) l.add(kamp(n, takim, n.bilinen.get(takim), acildi));
		return l;
	}

	/** Gerçek durum, mavi takımın bakışıyla (tam görüşlü izleyici). */
	static List<KampPayload.Kamp> gercek() {
		List<KampPayload.Kamp> l = new ArrayList<>(NOKTALAR.size());
		boolean acildi = acildi();
		for (Nokta n : NOKTALAR) l.add(kamp(n, Takimlar.MAVI, n.sahip, acildi));
		return l;
	}

	private static KampPayload.Kamp kamp(Nokta n, String bakan, String sahip, boolean acildi) {
		byte tur = sahip == null ? KampPayload.GOZETLEME : sahip.equals(bakan) ? KampPayload.GOZETLEME_DOST : KampPayload.GOZETLEME_RAKIP;
		return new KampPayload.Kamp(tur, (int) Math.floor(n.merkez.x), (int) Math.floor(n.merkez.z), acildi);
	}

	/**
	 * Ortak sisteki izleyiciye gidecek işaret: iki takım aynı sahibi biliyorsa o (mavinin bakışıyla), yoksa tarafsız.
	 * {@code mavi} ve {@code kirmizi} aynı noktanın iki takım listesindeki kayıtları.
	 */
	static KampPayload.Kamp ortak(KampPayload.Kamp mavi, KampPayload.Kamp kirmizi) {
		boolean ayni = mavi.tur() == KampPayload.GOZETLEME_DOST && kirmizi.tur() == KampPayload.GOZETLEME_RAKIP
				|| mavi.tur() == KampPayload.GOZETLEME_RAKIP && kirmizi.tur() == KampPayload.GOZETLEME_DOST;
		return ayni ? mavi : new KampPayload.Kamp(KampPayload.GOZETLEME, mavi.x(), mavi.z(), mavi.canli());
	}

	static { MacDurumu.kaydet("Gozetleme", MacDurumu.DUNYA, null, b -> sifirla(), b -> sifirla()); } // sıfırlama defteri
}
