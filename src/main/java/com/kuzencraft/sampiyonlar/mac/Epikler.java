package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.ObjektifPayload;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Ejderha ve Baron (Faz 3E, LoL 26.01+). Ejderha 5:00'te çıkar, ölünce 5 dk sonra yeni (rastgele) türle döner; öldüren
 * takıma kalıcı bir yük verir (türüne göre). Baron 20:00'de çıkar, ölünce 6 dk; öldüren takımın yaşayan üyelerine 3 dk
 * Baron Eli (SG/YG, yarı sürede geri çağırma, yakındaki minyonlar şampiyonlardan %50 az hasar alır, büyücü/kuşatma SG).
 * Değerler {@code lol_degerleri.json → epik}.
 */
public final class Epikler {
	private static EpikCanavar ejder, baron;
	private static int ejderDogacak = -1, baronDogacak = -1;
	private static String siradakiElement;
	/** takım → (ejderha türü → yük) */
	private static final Map<String, Map<String, Integer>> YUKLER = new HashMap<>();
	/** takım → aldığı ejderhalar, alınma sırasıyla (Tab ekranı) */
	private static final Map<String, List<String>> SIRA = new HashMap<>();
	/** oyuncu → Baron Eli bitişi (oyun tick'i) ve verildiği andaki SG/YG */
	private static final Map<UUID, int[]> EL = new HashMap<>();
	/** oyuncu → son savaş anı (hasar verdi ya da aldı) — Bulut ejderhasının "savaş dışı" hızı için */
	private static final Map<UUID, Integer> SON_SAVAS = new HashMap<>();
	/** Minyon dışı birimlerle son savaş (Gözcü Gözü'nün savaş beklemesi için). */
	private static final Map<UUID, Integer> SON_SAVAS_MINYONSUZ = new HashMap<>();
	private static Vec3 ejderYeri, baronYeri, baronYonu = new Vec3(0, 0, 1);
	/** Bu maçta çıkan ejderha türleri (sırayla) ve haritanın türü (3. ejderha). */
	private static final List<String> CIKANLAR = new ArrayList<>();
	private static String haritaElementi;
	/** takım → ejderha ruhu türü */
	private static final Map<String, String> RUH = new HashMap<>();
	/** Ruh alındıysa sıradaki ejderha Kadim. */
	private static boolean kadimSirasi;
	/** oyuncu → Ejderha Yönü bitişi */
	private static final Map<UUID, Integer> YON = new HashMap<>();

	private Epikler() {}

	private static JsonObject veri() {
		return LolVeri.epik();
	}

	public static EpikCanavar ejder() {
		return ejder;
	}

	public static EpikCanavar baron() {
		return baron;
	}

	/** Ejderha / Baron çukurunun yeri (haritada yoksa null); minimapteki epik kamp işareti ({@link KampBilgisi}). */
	public static Vec3 ejderYeri() {
		return ejderYeri;
	}

	public static Vec3 baronYeri() {
		return baronYeri;
	}

	public static int ejderDogacak() {
		return ejderDogacak;
	}

	public static int baronDogacak() {
		return baronDogacak;
	}

	/** Takımın aldığı ejderhalar, alınma sırasıyla. */
	public static List<String> ejderler(String takim) {
		return List.copyOf(SIRA.getOrDefault(takim, List.of()));
	}

	/** Testler için: takımın aldığı ejderha listesine ekle. */
	public static void ejderEkle(String takim, String element) {
		SIRA.computeIfAbsent(takim, t -> new ArrayList<>()).add(element);
	}

	/**
	 * Tab ekranı ve üst çubuk için herkese açık objektif durumu (LoL'deki gibi doğma zamanları bellidir): ejderha (sıradaki
	 * türüyle ya da Kadim), Baron, Larvalar, Vadi Gözcüsü; ve her takımın ejderhaları, ruhu, süren Kadim/Baron güçlendirmesi.
	 */
	public static ObjektifPayload objektifDurumu(MinecraftServer server) {
		List<ObjektifPayload.Obj> l = new ArrayList<>();
		if (ejderYeri != null) {
			boolean canli = ejder != null && ejder.isAlive();
			String tur = canli && ejder.kadim() || !canli && kadimSirasi ? ObjektifPayload.KADIM
					: ObjektifPayload.EJDER + (canli && ejder.element() != null ? ejder.element() : siradakiElement);
			l.add(objektif(tur, canli, ejderDogacak));
		}
		if (baronYeri != null) {
			l.add(objektif(ObjektifPayload.BARON, baron != null && baron.isAlive(), baronDogacak));
			if (Larvalar.dogacak() >= 0 || !Larvalar.larvalar().isEmpty()) {
				l.add(objektif(ObjektifPayload.LARVA, !Larvalar.larvalar().isEmpty(), Larvalar.dogacak()));
			}
			boolean gozcuVar = Gozcu.gozcu() != null && Gozcu.gozcu().isAlive();
			if (Gozcu.dogacak() >= 0 || gozcuVar) l.add(objektif(ObjektifPayload.GOZCU, gozcuVar, Gozcu.dogacak()));
		}
		int simdi = Mac.oyunSuresi();
		List<ObjektifPayload.Takim> t = new ArrayList<>();
		for (String takim : new String[] {Takimlar.MAVI, Takimlar.KIRMIZI}) {
			int kadim = 0, baronBitis = 0;
			if (server != null) {
				for (ServerPlayer p : Mac.katilimcilar(server)) {
					if (!takim.equals(Takimlar.takimi(p))) continue;
					Integer y = YON.get(p.getUUID());
					if (y != null && y > simdi) kadim = Math.max(kadim, (y + 19) / 20);
					int[] e = EL.get(p.getUUID());
					if (e != null && e[0] > simdi) baronBitis = Math.max(baronBitis, (e[0] + 19) / 20);
				}
			}
			t.add(new ObjektifPayload.Takim(ejderler(takim), RUH.getOrDefault(takim, ""), kadim, baronBitis));
		}
		return new ObjektifPayload(l, t);
	}

	private static ObjektifPayload.Obj objektif(String tur, boolean canli, int dogacakTick) {
		return new ObjektifPayload.Obj(tur, canli, canli || dogacakTick < 0 ? 0 : (dogacakTick + 19) / 20);
	}

	public static int yuk(String takim, String element) {
		return YUKLER.getOrDefault(takim, Map.of()).getOrDefault(element, 0);
	}

	/** Okuma (Ar-Ge 23 A1, {@code stat/EtkiListesi}): takımın bütün ejderha yükleri (tür → yük; kopya). */
	public static Map<String, Integer> yukler(String takim) {
		return takim == null ? Map.of() : Map.copyOf(YUKLER.getOrDefault(takim, Map.of()));
	}

	// --- Maç ------------------------------------------------------------------------------------------------

	public static void kur(MinecraftServer server) {
		sifirla(server);
		VadiNoktalari n = VadiNoktalari.get(server);
		ejderYeri = n.ejderCukuru() == null ? null : n.ejderCukuru().konum();
		baronYeri = n.baronCukuru() == null ? null : n.baronCukuru().konum();
		if (ejderYeri != null) ejderDogacak = (int) Math.round(veri().getAsJsonObject("ejder").get("ilk").getAsDouble() * 20);
		if (baronYeri != null) baronDogacak = (int) Math.round(veri().getAsJsonObject("baron").get("ilk").getAsDouble() * 20);
		baronYonu = baronYeri == null ? new Vec3(0, 0, 1) : EjderBolgesi.yatay(EjderBolgesi.orta(n).subtract(baronYeri));
		siradakiElement = sonrakiElementSec(server);
		Larvalar.kur(server);
		Gozcu.kur(server);
	}

	public static void sifirla(MinecraftServer server) {
		EpikIsler.sifirla();
		BaronKiti.sifirla(server);
		BaronEliMinyon.sifirla();
		Larvalar.sifirla(server);
		Gozcu.sifirla(server);
		EjderBolgesi.sifirla(server);
		CIKANLAR.clear();
		haritaElementi = null;
		RUH.clear();
		YON.clear();
		kadimSirasi = false;
		EjderRuhu.sifirla();
		if (ejder != null) ejder.discard();
		if (baron != null) baron.discard();
		ejder = baron = null;
		ejderDogacak = baronDogacak = -1;
		if (server != null) {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) bonuslariTemizle(p);
		}
		YUKLER.clear();
		SIRA.clear();
		EL.clear();
		SON_SAVAS.clear();
		SON_SAVAS_MINYONSUZ.clear();
	}

	/**
	 * LoL sırası: ilk iki ejderha birbirinden farklı rastgele; 3. ejderha ilk ikisinden farklı ve haritanın türü olur; sonrakiler
	 * hep o tür (ruh da o türde gelir).
	 */
	public static String sonrakiElementSec(MinecraftServer server) {
		if (haritaElementi != null) return haritaElementi;
		List<String> l = new ArrayList<>(veri().getAsJsonObject("ejder").getAsJsonObject("turler").keySet());
		l.removeAll(CIKANLAR);
		String secilen = l.get(VadiNoktalari.seviye(server).getRandom().nextInt(l.size()));
		// LoL: 2. ejderha ölüp 3.'nün türü belli olunca harita o türe dönüşür
		if (CIKANLAR.size() == 2) haritaElementi = secilen;
		return secilen;
	}

	/** Testler için: türlerin seçim sırasını baştan başlat. */
	public static void elementSirasiSifirla() {
		CIKANLAR.clear();
		haritaElementi = null;
	}

	/** Bir ejderha çıktı: sıraya yaz, 3.'sü haritanın türünü belirler. */
	public static void cikti(String element) {
		CIKANLAR.add(element);
		if (CIKANLAR.size() == 3) haritaElementi = element;
	}

	public static String haritaElementi() {
		return haritaElementi;
	}

	/** Takımın ejderha ruhu (yoksa null). */
	public static String ruh(String takim) {
		return takim == null ? null : RUH.get(takim);
	}

	/** Testler için: takıma ruh ver. */
	public static void ruhVer(String takim, String element) {
		RUH.put(takim, element);
	}

	public static boolean kadimSirasi() {
		return kadimSirasi;
	}

	public static boolean yonVar(ServerPlayer p) {
		Integer b = YON.get(p.getUUID());
		return b != null && b > Mac.oyunSuresi();
	}

	/** Okuma (Ar-Ge 23 A1): Ejderha Yönü'nün kalan süresi (tick; yoksa 0). */
	public static int yonKalan(ServerPlayer p) {
		Integer b = YON.get(p.getUUID());
		return b == null ? 0 : Math.max(0, b - Mac.oyunSuresi());
	}

	/** Testler için: Ejderha Yönü ver. */
	public static void yonVer(ServerPlayer p) {
		YON.put(p.getUUID(), Mac.oyunSuresi() + (int) Math.round(veri().getAsJsonObject("kadim").getAsJsonObject("yon").get("sure").getAsDouble() * 20));
	}

	/** Testler için: sıradaki ejderhanın türünü seç. */
	public static void siradakiElement(String e) {
		siradakiElement = e;
	}

	public static void tick(MinecraftServer server, int oyunTick) {
		ServerLevel level = VadiNoktalari.seviye(server);
		EpikIsler.tick(oyunTick);
		if (haritaElementi != null && EjderBolgesi.element() == null) EjderBolgesi.donustur(server, haritaElementi);
		EjderBolgesi.tick(server, oyunTick);
		Larvalar.tick(server, oyunTick);
		Gozcu.tick(server, oyunTick);
		BaronEliMinyon.tick(server, oyunTick);
		if (ejderDogacak >= 0 && oyunTick >= ejderDogacak) {
			ejderDogacak = -1;
			if (kadimSirasi) {
				ejder = dogur(level, "kadim", ejderYeri, Orman.ortalamaSeviye(server));
				duyur(server, Component.translatable("sampiyonlar.epik.kadim_belirdi")
						.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
			} else {
				cikti(siradakiElement);
				ejder = dogur(level, "ejder:" + siradakiElement, ejderYeri, Orman.ortalamaSeviye(server));
				JsonObject t = veri().getAsJsonObject("ejder").getAsJsonObject("turler").getAsJsonObject(siradakiElement);
				duyur(server, Component.translatable("sampiyonlar.epik.ejder_belirdi", com.kuzencraft.sampiyonlar.Ceviri.ejderAdi(siradakiElement), com.kuzencraft.sampiyonlar.Ceviri.ejderAciklamasi(siradakiElement),
						CIKANLAR.size() == 3 ? Component.translatable("sampiyonlar.epik.harita_turu") : "").withStyle(ChatFormatting.GOLD));
			}
		}
		if (baronDogacak >= 0 && oyunTick >= baronDogacak) {
			baronDogacak = -1;
			baron = dogur(level, "baron", baronYeri, Orman.ortalamaSeviye(server));
			if (baron != null) BaronKiti.dogdu(baron, level);
			duyur(server, Component.translatable("sampiyonlar.epik.baron_uyandi").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD)
					.append(BaronKiti.bicimAdi()));
		}
		if (oyunTick % 20 == 0) {
			for (ServerPlayer p : Mac.katilimcilar(server)) bonuslariUygula(p, oyunTick);
		}
		if (oyunTick % 100 == 0) okyanus(server);
		EL.values().removeIf(e -> e[0] <= oyunTick);
		YON.values().removeIf(b -> b <= oyunTick);
		EjderRuhu.tick(server, oyunTick);
		if (oyunTick % 20 == 0) EjderBolgesi.kaydiYazGerekirse(server);
	}

	private static EpikCanavar dogur(ServerLevel level, String tur, Vec3 yer, int seviye) {
		var tip = tur.equals("baron") ? Sampiyonlar.EPIK_BARON : Sampiyonlar.EPIK_EJDER;
		EpikCanavar c = tip.create(level, EntitySpawnReason.EVENT);
		if (c == null) return null;
		Vec3 ev = yer; // ejderha da yerde (0.57'ye kadar 1,5 blok yukarıda süzülürdü)
		boolean b = tur.equals("baron");
		if (b) c.yon = baronYonu;
		c.snapTo(ev.x, ev.y, ev.z, b ? (float) Math.toDegrees(Math.atan2(-baronYonu.x, baronYonu.z)) : 0, 0);
		c.kur(tur, ev, seviye);
		level.addFreshEntity(c);
		return c;
	}

	/** Görsel testler için: maç dışında bir epik canavar koy (yapay zekâsı maç dışında saldırmaz). */
	public static EpikCanavar testDogur(ServerLevel level, String tur, Vec3 yer, int seviye) {
		var tip = switch (tur) {
			case "baron" -> Sampiyonlar.EPIK_BARON;
			case "larva" -> Sampiyonlar.EPIK_LARVA;
			case "kiymik" -> Sampiyonlar.EPIK_KIYMIK;
			case "gozcu" -> Sampiyonlar.EPIK_GOZCU;
			default -> Sampiyonlar.EPIK_EJDER;
		};
		EpikCanavar c = tip.create(level, EntitySpawnReason.EVENT);
		if (c == null) return null;
		c.snapTo(yer.x, yer.y, yer.z, 180, 0);
		c.kur(tur, yer, seviye);
		level.addFreshEntity(c);
		return c;
	}

	// --- Ödüller ----------------------------------------------------------------------------------------------

	static void oldu(EpikCanavar c, DamageSource kaynak) {
		MinecraftServer server = ((ServerLevel) c.level()).getServer();
		if (Mac.asama() != Mac.Asama.OYUN) return;
		if (c.larva()) {
			Larvalar.oldu(c, kaynak);
			return;
		}
		if (c.gozcu()) {
			Gozcu.oldu(c, kaynak);
			return;
		}
		if (c.kiymik()) {
			if (kaynak.getEntity() instanceof ServerPlayer p && Mac.katilimciMi(p)) {
				Dukkan.altinVer(p, veri().getAsJsonObject("larva").getAsJsonObject("kiymik").get("altin").getAsInt());
			}
			return;
		}
		ServerPlayer olduren = kaynak.getEntity() instanceof ServerPlayer p && Mac.katilimciMi(p) ? p : null;
		MacSonu.epik(olduren == null ? null : Takimlar.takimi(olduren), c, olduren);
		Mac.canavarCs(olduren, veri().getAsJsonObject(c.baron() ? "baron" : c.kadim() ? "kadim" : "ejder"));
		if (c.baron()) {
			BaronKiti.oldu((ServerLevel) c.level());
			baron = null;
			baronDogacak = Mac.oyunSuresi() + (int) Math.round(veri().getAsJsonObject("baron").get("yeniden").getAsDouble() * 20);
			if (olduren != null) baronOdulu(server, olduren);
		} else if (c.kadim()) {
			ejder = null;
			ejderDogacak = Mac.oyunSuresi() + (int) Math.round(veri().getAsJsonObject("kadim").get("yeniden").getAsDouble() * 20);
			if (olduren != null) kadimOdulu(server, olduren);
		} else {
			ejder = null;
			ejderDogacak = Mac.oyunSuresi() + (int) Math.round(veri().getAsJsonObject("ejder").get("yeniden").getAsDouble() * 20);
			if (olduren != null) ejderOdulu(server, olduren, c);
			if (kadimSirasi) {
				ejderDogacak = Mac.oyunSuresi() + (int) Math.round(veri().getAsJsonObject("kadim").get("yeniden").getAsDouble() * 20);
			}
			siradakiElement = sonrakiElementSec(server);
		}
	}

	private static void ejderOdulu(MinecraftServer server, ServerPlayer olduren, EpikCanavar c) {
		JsonObject d = veri().getAsJsonObject("ejder");
		String takim = Takimlar.takimi(olduren);
		String el = c.element();
		YUKLER.computeIfAbsent(takim, t -> new HashMap<>()).merge(el, 1, Integer::sum);
		SIRA.computeIfAbsent(takim, t -> new ArrayList<>()).add(el);
		Dukkan.altinVer(olduren, d.get("altin").getAsInt(), Dukkan.bas(c));
		// TP 160 → 400: ejderhanın kendi seviye aralığında (6 → 18)
		int en = d.get("enAzSeviye").getAsInt();
		double tp = d.getAsJsonArray("tp").get(0).getAsDouble() + (d.getAsJsonArray("tp").get(1).getAsDouble() - d.getAsJsonArray("tp").get(0).getAsDouble())
				* Math.max(0, Math.min(1, (c.seviye() - en) / (double) (18 - en)));
		double r = LolVeri.blok(d.get("tpMenzil").getAsDouble());
		for (ServerPlayer p : Mac.yasayanDostlar(server, takim)) {
			if (p.distanceTo(c) > r && p != olduren) continue;
			PlayerState ps = AbilityManager.durum(p);
			if (ps != null && ps.statlar != null) StatMotoru.tpVer(p, ps.statlar, (int) Math.round(tp));
		}
		int toplam = 0;
		for (int v : YUKLER.get(takim).values()) toplam += v;
		JsonObject t = d.getAsJsonObject("turler").getAsJsonObject(el);
		int toplamSon = toplam;
		Takimlar.duyurGoreli(server, takim, dost -> Component.translatable(dost ? "sampiyonlar.epik.ejder_aldi.dost" : "sampiyonlar.epik.ejder_aldi.rakip", com.kuzencraft.sampiyonlar.Ceviri.ejderAdi(el),
				com.kuzencraft.sampiyonlar.Ceviri.ejderAciklamasi(el), toplamSon).withStyle(ChatFormatting.GOLD));
		// 4. ejderha: haritanın türünde Ejderha Ruhu; bundan sonra Kadim Ejderha çıkar
		if (toplam >= veri().getAsJsonObject("ruh").get("yukSayisi").getAsInt() && RUH.isEmpty()) {
			String ruh = haritaElementi != null ? haritaElementi : el;
			RUH.put(takim, ruh);
			kadimSirasi = true;
			JsonObject rt = d.getAsJsonObject("turler").getAsJsonObject(ruh);
			Takimlar.duyurGoreli(server, takim, dost -> Component.translatable(dost ? "sampiyonlar.epik.ruh.dost" : "sampiyonlar.epik.ruh.rakip",
					Component.translatable("sampiyonlar.ejder_ruh." + ruh)).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
		}
		for (ServerPlayer p : Mac.katilimcilar(server)) bonuslariUygula(p, Mac.oyunSuresi());
		Duyurular.epik(server, takim, olduren, "ejder");
		HedefOdulu.odulVer(server, takim, "ejder");
	}

	private static void kadimOdulu(MinecraftServer server, ServerPlayer olduren) {
		JsonObject k = veri().getAsJsonObject("kadim");
		String takim = Takimlar.takimi(olduren);
		Dukkan.altinVer(olduren, k.get("oldurmeAltin").getAsInt());
		int bitis = Mac.oyunSuresi() + (int) Math.round(k.getAsJsonObject("yon").get("sure").getAsDouble() * 20);
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			if (!takim.equals(Takimlar.takimi(p))) continue;
			Dukkan.altinVer(p, k.get("kureselAltin").getAsInt());
			PlayerState ps = AbilityManager.durum(p);
			if (ps != null && ps.statlar != null) StatMotoru.tpVer(p, ps.statlar, k.get("kureselTp").getAsInt());
			if (!Mac.oluMu(p)) YON.put(p.getUUID(), bitis);
		}
		Takimlar.duyurGoreli(server, takim, dost -> Component.translatable(dost ? "sampiyonlar.epik.kadim_kesti.dost" : "sampiyonlar.epik.kadim_kesti.rakip")
				.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
		Duyurular.epik(server, takim, olduren, "kadim");
		HedefOdulu.odulVer(server, takim, "ejder");
	}

	private static void baronOdulu(MinecraftServer server, ServerPlayer olduren) {
		JsonObject b = veri().getAsJsonObject("baron");
		JsonObject el = b.getAsJsonObject("el");
		String takim = Takimlar.takimi(olduren);
		Dukkan.altinVer(olduren, b.get("oldurmeAltin").getAsInt());
		double dk = Mac.oyunSuresi() / 1200.0;
		double oran = Math.max(0, Math.min(1, (dk - el.getAsJsonArray("dakika").get(0).getAsDouble())
				/ (el.getAsJsonArray("dakika").get(1).getAsDouble() - el.getAsJsonArray("dakika").get(0).getAsDouble())));
		int sg = (int) Math.round(el.getAsJsonArray("sg").get(0).getAsDouble() + (el.getAsJsonArray("sg").get(1).getAsDouble() - el.getAsJsonArray("sg").get(0).getAsDouble()) * oran);
		int yg = (int) Math.round(el.getAsJsonArray("yg").get(0).getAsDouble() + (el.getAsJsonArray("yg").get(1).getAsDouble() - el.getAsJsonArray("yg").get(0).getAsDouble()) * oran);
		int bitis = Mac.oyunSuresi() + (int) Math.round(el.get("sure").getAsDouble() * 20);
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			if (!takim.equals(Takimlar.takimi(p))) continue;
			Dukkan.altinVer(p, b.get("kureselAltin").getAsInt());
			PlayerState ps = AbilityManager.durum(p);
			if (ps != null && ps.statlar != null) StatMotoru.tpVer(p, ps.statlar, b.get("kureselTp").getAsInt());
			if (!Mac.oluMu(p)) EL.put(p.getUUID(), new int[] {bitis, sg, yg});
			bonuslariUygula(p, Mac.oyunSuresi());
		}
		Takimlar.duyurGoreli(server, takim, dost -> Component.translatable(dost ? "sampiyonlar.epik.baron_kesti.dost" : "sampiyonlar.epik.baron_kesti.rakip", sg, yg)
				.withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
		Duyurular.epik(server, takim, olduren, "baron");
		HedefOdulu.odulVer(server, takim, "baron");
		VadiNoktalari.seviye(server).playSound(null, olduren.getX(), olduren.getY(), olduren.getZ(), SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 1.0F, 1.0F);
	}

	/** Bir takımın kestiği toplam element ejderhası sayısı. */
	public static int takimEjderSayisi(String takim) {
		Map<String, Integer> m = YUKLER.get(takim);
		if (m == null) return 0;
		int t = 0;
		for (int v : m.values()) t += v;
		return t;
	}

	// --- Güçlendirmeler ---------------------------------------------------------------------------------------

	public static boolean baronEli(ServerPlayer p) {
		int[] e = EL.get(p.getUUID());
		return e != null && e[0] > Mac.oyunSuresi();
	}

	/** Okuma (Ar-Ge 23 A1): Baron Eli'nin kalan süresi (tick; yoksa 0). */
	public static int baronEliKalan(ServerPlayer p) {
		int[] e = EL.get(p.getUUID());
		return e == null ? 0 : Math.max(0, e[0] - Mac.oyunSuresi());
	}

	/** Şampiyon öldü: Baron Eli biter (LoL). Ejderha yükleri kalıcı. */
	static void olum(ServerPlayer p) {
		EjderBolgesi.olum(p); // cehennem korları
		YON.remove(p.getUUID()); // Ejderha Yönü de ölünce biter
		if (EL.remove(p.getUUID()) != null) bonuslariUygula(p, Mac.oyunSuresi());
	}

	public static void savasKaydi(LivingEntity kurban, DamageSource kaynak) {
		if (kurban instanceof ServerPlayer k) {
			SON_SAVAS.put(k.getUUID(), Mac.oyunSuresi());
			if (!(kaynak.getEntity() instanceof Minyon)) SON_SAVAS_MINYONSUZ.put(k.getUUID(), Mac.oyunSuresi());
			EjderRuhu.hasarAldi(k);
		}
		if (kaynak.getEntity() instanceof ServerPlayer s) {
			SON_SAVAS.put(s.getUUID(), Mac.oyunSuresi());
			if (!(kurban instanceof Minyon)) SON_SAVAS_MINYONSUZ.put(s.getUUID(), Mac.oyunSuresi());
		}
		Larvalar.hasar(kurban, kaynak); // Larva Dokunuşu / Açlığı
	}

	/** Oyuncunun son savaş anı (Bulut bölgesi "savaş dışı" hızı için). */
	public static int sonSavas(ServerPlayer p) {
		return SON_SAVAS.getOrDefault(p.getUUID(), -100000);
	}

	/** Oyuncunun minyon dışı bir birimle (şampiyon, canavar, yapı) son savaş anı. */
	public static int sonSavasMinyonsuz(ServerPlayer p) {
		return SON_SAVAS_MINYONSUZ.getOrDefault(p.getUUID(), -100000);
	}

	private static final String[] ANAHTAR_STATLAR = {"ad", "ap", "zirh", "buyuDirenci", "hareket", "yetenekHizi", "saldiriHizi", "iyilesmeGucu"};

	private static void bonuslariTemizle(ServerPlayer p) {
		PlayerState ps = AbilityManager.durum(p);
		if (ps == null || ps.statlar == null) return;
		for (String s : ANAHTAR_STATLAR) {
			ps.statlar.kaliciAyarla(s, "ejder", 0);
			ps.statlar.kaliciAyarla(s, "baron", 0);
		}
	}

	/** Takımın ejderha yüklerini ve Baron Elini oyuncunun istatistiklerine yaz (saniyede bir). */
	static void bonuslariUygula(ServerPlayer p, int simdi) {
		PlayerState ps = AbilityManager.durum(p);
		if (ps == null || ps.statlar == null) return;
		Statlar st = ps.statlar;
		bonuslariTemizle(p);
		Map<String, Integer> y = YUKLER.getOrDefault(Takimlar.takimi(p), Map.of());
		JsonObject tr = veri().getAsJsonObject("ejder").getAsJsonObject("turler");
		double adY = 0, apY = 0, zY = 0, bdY = 0, hiz = 0, yh = 0, sh = 0, ig = 0;
		for (Map.Entry<String, Integer> e : y.entrySet()) {
			JsonObject k = tr.getAsJsonObject(e.getKey()).getAsJsonObject("yuk");
			int n = e.getValue();
			adY += n * deger(k, "adYuzde");
			apY += n * deger(k, "apYuzde");
			zY += n * deger(k, "zirhYuzde");
			bdY += n * deger(k, "buyuDirenciYuzde");
			yh += n * deger(k, "yetenekHizi");
			sh += n * deger(k, "saldiriHizi");
			ig += n * deger(k, "iyilesmeGucu");
			if (simdi - SON_SAVAS.getOrDefault(p.getUUID(), -100000) > 100) hiz += n * deger(k, "savasDisiHiz");
		}
		// Bulut ruhu: kalıcı %15 hız
		if ("bulut".equals(RUH.get(Takimlar.takimi(p)))) hiz += veri().getAsJsonObject("ruh").getAsJsonObject("bulut").get("hiz").getAsDouble();
		int[] el = EL.get(p.getUUID());
		if (el != null && el[0] > simdi) {
			st.kaliciAyarla("ad", "baron", el[1]);
			st.kaliciAyarla("ap", "baron", el[2]);
		}
		// Yüzdeler ejderha bonusu hariç toplam değerin üstüne
		st.kaliciAyarla("ad", "ejder", st.ad() * adY);
		st.kaliciAyarla("ap", "ejder", st.ap() * apY);
		st.kaliciAyarla("zirh", "ejder", st.zirh() * zY);
		st.kaliciAyarla("buyuDirenci", "ejder", st.buyuDirenci() * bdY);
		st.kaliciAyarla("hareket", "ejder", hiz);
		st.kaliciAyarla("yetenekHizi", "ejder", yh);
		st.kaliciAyarla("saldiriHizi", "ejder", sh);
		st.kaliciAyarla("iyilesmeGucu", "ejder", ig);
	}

	private static double deger(JsonObject k, String ad) {
		return k.has(ad) ? k.get(ad).getAsDouble() : 0;
	}

	/** Okyanus: 5 sn'de eksik canın yük × %2'si. */
	private static void okyanus(MinecraftServer server) {
		JsonObject k = veri().getAsJsonObject("ejder").getAsJsonObject("turler").getAsJsonObject("okyanus").getAsJsonObject("yuk");
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			int n = yuk(Takimlar.takimi(p), "okyanus");
			if (n == 0 || Mac.oluMu(p) || !p.isAlive()) continue;
			p.heal((float) ((p.getMaxHealth() - p.getHealth()) * n * k.get("eksikCanYuzde").getAsDouble()));
		}
	}

	/** Baron Eli'nin güçlendirdiği minyon mu? ({@link BaronEliMinyon}) */
	public static boolean minyonGuclu(Minyon m) {
		return BaronEliMinyon.guclu(m);
	}

	private static void duyur(MinecraftServer server, Component c) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) p.sendSystemMessage(c);
	}

	static { MacDurumu.kaydet("Epikler", MacDurumu.DUNYA, null, b -> sifirla(b.server()), b -> sifirla(null)); } // sıfırlama defteri: + Gozcu, Larvalar, BaronKiti, BaronEliMinyon, EjderBolgesi (+ KimyaBitkileri), EjderRuhu, EpikIsler
}
