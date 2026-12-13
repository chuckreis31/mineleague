package com.kuzencraft.sampiyonlar.champion;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.GeriCagir;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.OrmanCanavari;
import com.kuzencraft.sampiyonlar.network.BuyuDurumPayload;
import com.kuzencraft.sampiyonlar.network.IsinlanmaPayload;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Sihirdar büyüleri (LoL; G ve H tuşları, D/F Minecraft'ta yürüme tuşu): Sıçrama, Çarpma, Tutuşturma, İyileştirme,
 * Bariyer, Hayalet, Bitkinlik, Arındırma, Işınlanma (10:00'da Serbest Işınlanma). Bütün beklemeler sihirdar büyüsü
 * hızıyla kısalır ({@link Statlar#sihirdarBuyuHizi}, Berrak Çizmeler +10). Seçim oyuncuya kalıcı yazılır ({@link Sampiyonlar#SIHIRDAR_BUYULERI}),
 * şampiyon seçim ekranındaki düğmeden ya da {@code /sampiyon buyu} ile değişir. Değerler {@code lol_degerleri.json →
 * sihirdarBuyuleri}. Bekleme süreleri maç başında sıfırlanır; Çarpma maça 1 yükle başlar, 0:48'de ikinci yük gelir.
 */
public final class SihirdarBuyuleri {
	private static final class Durum {
		final long[] hazir = new long[2];
		int carpmaYuk = 2;
		long carpmaSonrakiYuk = -1;
		/** Işınlanma Serbest Işınlanma'ya dönüştü mü (maçta 10:00). */
		boolean serbest;
		/** Işınlanma: kanal ya da atılma sürüyorsa dolu. */
		Isinlanma tp;
		/** Mühürsüz Büyü Kitabı (rün): yuvaya geçici takılan büyü (null = asıl büyü) ve asıl büyünün arkada dolan beklemesi. */
		final String[] degisik = new String[2];
		final long[] asilHazir = new long[2];
		/** Hexflash (Hextech Işınlayıcı rünü): kendi beklemesi; süren kanalın başlangıcı (-1 = yok) ve yuvası. */
		long hexHazir;
		long hexBas = -1;
		int hexYuva;
	}

	/** Süren bir Işınlanma: önce kanal (yerinde, kilitli), sonra hedefe atılma (hedef alınamaz). */
	private static final class Isinlanma {
		final int yuva;
		final LivingEntity hedef;
		Vec3 hedefKonum;
		final Vec3 baslangic;
		final long kanalBitis;
		final int kanalTick;
		final boolean serbest;
		/** Atılma başladıysa başlangıç/bitiş zamanı ve çıkış noktası. */
		long atilmaBas = -1, atilmaBitis;
		Vec3 atilmaDan;

		Isinlanma(int yuva, LivingEntity hedef, Vec3 baslangic, long kanalBitis, int kanalTick, boolean serbest) {
			this.yuva = yuva;
			this.hedef = hedef;
			this.hedefKonum = hedef.position();
			this.baslangic = baslangic;
			this.kanalBitis = kanalBitis;
			this.kanalTick = kanalTick;
			this.serbest = serbest;
		}
	}

	private static final Identifier TP_HIZ_KILIT = Sampiyonlar.id("isinlanma_kilit_hiz");
	private static final Identifier TP_ZIPLAMA_KILIT = Sampiyonlar.id("isinlanma_kilit_ziplama");

	private record Yanma(UUID kaynak, LivingEntity hedef, double hasar, long zaman) {}

	private static final Map<UUID, Durum> DURUMLAR = new HashMap<>();
	/** Oyuncu → son İyileştirme ile iyileştirildiği zaman (35 sn içinde ikinci İyileştirme yarım). */
	private static final Map<UUID, Long> SON_IYILESTIRME = new HashMap<>();
	private static final List<Yanma> YANMALAR = new ArrayList<>();

	private SihirdarBuyuleri() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(SihirdarBuyuleri::tick);
		// Oyun zamanına bağlı durum (beklemeler, Işınlanma) başka dünyaya taşınmasın
		com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("SihirdarBuyuleri", b -> yanmalariTemizle(), b -> yanmalariTemizle(), b -> {
			MinecraftServer server = b.server();
			for (UUID u : DURUMLAR.keySet()) {
				ServerPlayer p = server.getPlayerList().getPlayer(u);
				if (p != null && DURUMLAR.get(u).tp != null) {
					kilit(p, false);
					Dokunulmazlik.kaldir(p);
				}
				if (p != null && DURUMLAR.get(u).hexBas >= 0) kilit(p, false); // Hexflash kanalı
			}
			DURUMLAR.clear();
			YANMALAR.clear();
			SON_IYILESTIRME.clear();
		});
	}

	private static JsonObject veri() {
		return LolVeri.sihirdarBuyuleri();
	}

	public static JsonObject buyu(String id) {
		JsonObject b = veri().getAsJsonObject("buyuler");
		return id != null && b.has(id) ? b.getAsJsonObject(id) : null;
	}

	/** Oyuncunun seçtiği iki büyü (G, H). */
	public static String[] secili(ServerPlayer p) {
		String s = p.getAttached(Sampiyonlar.SIHIRDAR_BUYULERI);
		String[] v = {veri().getAsJsonArray("varsayilan").get(0).getAsString(), veri().getAsJsonArray("varsayilan").get(1).getAsString()};
		if (s == null) return v;
		String[] a = s.split(",");
		if (a.length != 2 || buyu(a[0]) == null || buyu(a[1]) == null) a = v;
		return com.kuzencraft.sampiyonlar.mac.AramBuyuleri.duzelt(a, SihirdarBuyuleri::buyu, v); // bu modda seçilemeyen büyü yerine varsayılan
	}

	/** Seçim ekranında seçilebilen büyü mü? (Hexflash gibi rün büyüleri json "secilmez") */
	public static boolean secilebilir(String id) {
		JsonObject b = buyu(id);
		return b != null && !(b.has("secilmez") && b.get("secilmez").getAsBoolean())
				&& com.kuzencraft.sampiyonlar.mac.AramBuyuleri.uygun(b, com.kuzencraft.sampiyonlar.mac.AramBuyuleri.secimModu()); // json modlar/kapaliModlar
	}

	/** Yuvalarda şu an takılı büyüler: asıl seçim, Mühürsüz Büyü Kitabı'yla takılan geçici büyü onun yerine. */
	public static String[] takili(ServerPlayer p) {
		String[] s = secili(p).clone();
		Durum d = DURUMLAR.get(p.getUUID());
		if (d != null) for (int i = 0; i < 2; i++) if (d.degisik[i] != null) s[i] = d.degisik[i];
		return s;
	}

	/** Tuşlarda şu an kullanılan büyüler: {@link #takili}; Sıçrama beklemedeyken Hextech Işınlayıcı rünüyle Hexflash. */
	public static String[] etkin(ServerPlayer p) {
		String[] s = takili(p);
		Durum d = DURUMLAR.get(p.getUUID());
		if (d == null || !com.kuzencraft.sampiyonlar.stat.Runler.var(p, "hextech_cakma")) return s;
		double esik = com.kuzencraft.sampiyonlar.stat.Runler.run("hextech_cakma").get("esik").getAsDouble() * 20;
		long simdi = p.level().getGameTime();
		for (int i = 0; i < 2; i++) {
			if (s[i].equals("sicrama") && (d.hazir[i] - simdi > esik || d.hexBas >= 0 && d.hexYuva == i)) s[i] = "hexflash";
		}
		return s;
	}

	/**
	 * Mühürsüz Büyü Kitabı: yuvaya tek kullanımlık büyü tak (kurallar {@code Runler.kitapDegistir}'de). Asıl büyünün beklemesi
	 * arkada sürer; seçilen büyü {@code bekleme} tick beklemeyle gelir.
	 */
	public static void kitapTak(ServerPlayer p, int yuva, String id, int bekleme) {
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (d.degisik[yuva] == null) d.asilHazir[yuva] = d.hazir[yuva];
		d.degisik[yuva] = id;
		d.hazir[yuva] = simdi + bekleme;
		gonder(p);
	}

	/** Geçici büyü kullanıldı: yuva asıl büyüye döner (en az 10 sn beklemeyle; asıl büyünün kalan beklemesi daha uzunsa o). */
	private static void kitapKullanildi(ServerPlayer p, Durum d, int yuva) {
		if (d.degisik[yuva] == null) return;
		d.degisik[yuva] = null;
		long simdi = p.level().getGameTime();
		double sn = com.kuzencraft.sampiyonlar.stat.Runler.run("muhurlu_kitap").get("kullanimBekleme").getAsDouble();
		d.hazir[yuva] = Math.max(d.asilHazir[yuva], simdi + Math.round(sn * 20));
	}

	/** Bir yuvaya büyü seç; aynı büyü öbür yuvadaysa yer değiştirir. @return hata ya da null */
	public static String sec(ServerPlayer p, int yuva, String id) {
		if (yuva < 0 || yuva > 1 || !secilebilir(id)) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.buyu_mesaj.bilinmeyen");
		if (Mac.asama() == Mac.Asama.OYUN && Mac.katilimciMi(p)) {
			// Mühürsüz Büyü Kitabı: maçta tek kullanımlık büyü değişimi
			if (com.kuzencraft.sampiyonlar.stat.Runler.var(p, "muhurlu_kitap")) return com.kuzencraft.sampiyonlar.stat.Runler.kitapDegistir(p, yuva, id);
			return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.buyu_mesaj.macta_degismez");
		}
		String[] s = secili(p).clone();
		if (s[1 - yuva].equals(id)) s[1 - yuva] = s[yuva];
		s[yuva] = id;
		p.setAttached(Sampiyonlar.SIHIRDAR_BUYULERI, s[0] + "," + s[1]);
		durum(p).hazir[yuva] = 0;
		return null;
	}

	private static Durum durum(ServerPlayer p) {
		return DURUMLAR.computeIfAbsent(p.getUUID(), u -> new Durum());
	}

	/** Maç başı: beklemeler sıfır, Çarpma 1 yük (ikincisi 0:48'de). */
	public static void macBasi(ServerPlayer p) {
		Durum eski = DURUMLAR.get(p.getUUID());
		if (eski != null && (eski.tp != null || eski.hexBas >= 0)) kilit(p, false);
		Durum d = new Durum();
		JsonObject c = buyu("carpma");
		d.carpmaYuk = 1;
		d.carpmaSonrakiYuk = p.level().getGameTime() + (long) (c.get("ilkYukSaniye").getAsDouble() * 20);
		DURUMLAR.put(p.getUUID(), d);
	}

	public static void macSonu(ServerPlayer p) {
		Durum d = DURUMLAR.remove(p.getUUID());
		if (d != null && (d.tp != null || d.hexBas >= 0)) kilit(p, false);
	}

	private static int seviye(ServerPlayer p) {
		Statlar st = Hasar.statlar(p);
		return st == null ? 18 : st.seviye;
	}

	/** 1. seviye → 20. seviye doğrusal değer. */
	private static double ara(double sv1, double sv20, int sv) {
		return sv1 + (sv20 - sv1) * (Math.max(1, Math.min(20, sv)) - 1) / 19.0;
	}

	public static double tutusturmaHasari(int sv) {
		JsonObject h = buyu("tutusturma").getAsJsonObject("hasar");
		if (sv < h.get("ikinciArtisSeviye").getAsInt()) return h.get("sv1").getAsDouble() + h.get("ilkArtis").getAsDouble() * (sv - 1);
		return h.get("ikinciTaban").getAsDouble() + h.get("ikinciArtis").getAsDouble() * (sv - h.get("ikinciArtisSeviye").getAsInt());
	}

	public static double iyilestirmeMiktari(int sv) {
		JsonObject b = buyu("iyilestirme");
		return b.get("taban").getAsDouble() + b.get("seviyeBasi").getAsDouble() * sv;
	}

	public static double bariyerMiktari(int sv) {
		JsonObject b = buyu("bariyer");
		return ara(b.get("sv1").getAsDouble(), b.get("sv20").getAsDouble(), sv);
	}

	public static double hayaletHizi(int sv) {
		JsonObject b = buyu("hayalet");
		return ara(b.get("sv1").getAsDouble(), b.get("sv20").getAsDouble(), sv);
	}

	/** Sihirdar büyüsü hızıyla bekleme (sn): taban × 100 / (100 + hız). */
	public static double hizli(ServerPlayer p, double saniye) {
		Statlar st = Hasar.statlar(p);
		double h = st == null ? 0 : st.sihirdarBuyuHizi();
		return saniye * 100 / (100 + Math.max(0, h));
	}

	/** Büyünün bu oyuncu için beklemesi (sn, sihirdar büyüsü hızı dahil). Serbest Işınlanma: 330 − 10 × (seviye − 1), en az 240. */
	public static double bekleme(ServerPlayer p, String id) {
		double taban = buyu(id).get("bekleme").getAsDouble();
		if (id.equals("isinlanma") && serbestMi(p)) taban = serbestBekleme(seviye(p));
		return hizli(p, taban);
	}

	public static double serbestBekleme(int sv) {
		JsonObject s = buyu("isinlanma").getAsJsonObject("serbest");
		int son = s.get("beklemeSonSeviye").getAsInt();
		return s.get("beklemeSv1").getAsDouble() - s.get("beklemeAzalis").getAsDouble() * (Math.max(1, Math.min(son, sv)) - 1);
	}

	/** Işınlanma Serbest Işınlanma'ya dönüştü mü (maçta 10:00)? */
	public static boolean serbestMi(ServerPlayer p) {
		Durum d = DURUMLAR.get(p.getUUID());
		return d != null && d.serbest;
	}

	private static boolean serbestZamani(ServerPlayer p) {
		return Mac.asama() == Mac.Asama.OYUN && Mac.katilimciMi(p)
				&& Mac.oyunSuresi() >= buyu("isinlanma").getAsJsonObject("serbest").get("dakika").getAsDouble() * 60 * 20;
	}

	/** Işınlanma kanalı ya da atılması sürüyor mu (bu sırada yetenek, vuruş, büyü yok)? */
	public static boolean isinlaniyor(LivingEntity e) {
		Durum d = DURUMLAR.get(e.getUUID());
		return d != null && d.tp != null;
	}

	/** Üzerinde Tutuşturma yanması var mı (test)? */
	public static boolean yaniyor(LivingEntity e) {
		return YANMALAR.stream().anyMatch(y -> y.hedef() == e);
	}

	/** Işınlanma atılma aşamasında mı (test)? */
	public static boolean atiliyor(ServerPlayer p) {
		Durum d = DURUMLAR.get(p.getUUID());
		return d != null && d.tp != null && d.tp.atilmaBas >= 0;
	}

	/** Süren Işınlanma'nın hedefi ya da null (test). */
	public static LivingEntity tpHedefi(ServerPlayer p) {
		Durum d = DURUMLAR.get(p.getUUID());
		return d == null || d.tp == null ? null : d.tp.hedef;
	}

	/** Bir yuvanın kalan beklemesi (tick; test). */
	public static long kalanTick(ServerPlayer p, int yuva) {
		return Math.max(0, durum(p).hazir[yuva] - p.level().getGameTime());
	}

	/** Bir yuvanın durum pingi için kalan beklemesi (Hexflash ve Çarpma yükü dahil, tick). */
	public static long durumKalanTick(ServerPlayer p, int yuva) {
		if (yuva < 0 || yuva > 1) return 0;
		String[] s = etkin(p);
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if ("hexflash".equals(s[yuva])) return Math.max(0, d.hexHazir - simdi);
		long k = d.hazir[yuva] - simdi;
		if ("carpma".equals(s[yuva]) && d.carpmaYuk <= 0) k = Math.max(k, d.carpmaSonrakiYuk - simdi);
		return Math.max(0, k);
	}

	/** Testler için: iki yuvanın beklemesini sıfırla. */
	public static void beklemeSifirla(ServerPlayer p) {
		Durum d = durum(p);
		java.util.Arrays.fill(d.hazir, 0);
		java.util.Arrays.fill(d.asilHazir, 0);
		d.hexHazir = 0;
		gonder(p);
	}

	/** Antrenman aracı: tüm sihirdar büyüsü beklemelerini ve Çarpma yüklerini sıfırla. */
	public static void antrenmanBeklemeSifirla(ServerPlayer p) {
		Durum d = durum(p);
		d.carpmaYuk = 2;
		d.carpmaSonrakiYuk = 0;
		beklemeSifirla(p);
	}

	/** Çarpmanın yük sayısı (test ve HUD). */
	public static int carpmaYuku(ServerPlayer p) {
		return durum(p).carpmaYuk;
	}

	/** G (0) / H (1). */
	public static void kullan(ServerPlayer p, int yuva) {
		if (yuva < 0 || yuva > 1 || !p.isAlive() || p.isSpectator() || com.kuzencraft.sampiyonlar.mac.Izleyiciler.izleyiciMi(p)) return;
		if (AbilityManager.durum(p) == null) {
			p.sendOverlayMessage(Component.translatable("sampiyonlar.buyu_mesaj.once_sec"));
			return;
		}
		String id = etkin(p)[yuva];
		JsonObject b = buyu(id);
		Durum d = durum(p);
		// Bastırma bütün sihirdar büyülerini kapatır; Işınlanırken de bir şey yapılamaz
		if (KitleKontrol.bastirildiMi(p) || d.tp != null) return;
		long simdi = p.level().getGameTime();
		if (id.equals("hexflash")) {
			hexflash(p, d, yuva, b, simdi);
			return;
		}
		// Tuttur (ARAM): işaret sürerken ikinci basış atılmadır; bekleme sürerken de olur, kalan beklemeyi "iade" kadar kısaltır
		if (id.equals("kar_topu") && com.kuzencraft.sampiyonlar.mac.AramBuyuleri.isaretli(p)) {
			if ((KitleKontrol.sersemMi(p) || KitleKontrol.havadaMi(p)) || !com.kuzencraft.sampiyonlar.mac.AramBuyuleri.atil(p, b)) return;
			long iade = Math.round(bekleme(p, id) * 20 * b.get("iade").getAsDouble());
			d.hazir[yuva] = Math.max(simdi, d.hazir[yuva] - iade);
			GeriCagir.iptal(p, "büyü");
			gonder(p);
			return;
		}
		boolean carpma = id.equals("carpma");
		if (simdi < d.hazir[yuva] || carpma && d.carpmaYuk <= 0) {
			long kalan = carpma && d.carpmaYuk <= 0 ? Math.max(d.hazir[yuva], d.carpmaSonrakiYuk) - simdi : d.hazir[yuva] - simdi;
			p.sendOverlayMessage(Component.translatable("sampiyonlar.buyu_mesaj.hazir_degil", com.kuzencraft.sampiyonlar.Ceviri.buyuAdi(id), String.format("%.0f", kalan / 20.0)));
			com.kuzencraft.sampiyonlar.mac.Sesler.arayuz(p, com.kuzencraft.sampiyonlar.mac.ModSesleri.HAZIR_DEGIL, 0.5F, 1.0F);
			return;
		}
		// Sersemken/köklüyken sadece hareket büyüleri engellenir (LoL); Arındırma tam bunun için
		if (id.equals("sicrama") && (KitleKontrol.sersemMi(p) || KitleKontrol.havadaMi(p))) return;
		boolean oldu = switch (id) {
			case "sicrama" -> sicrama(p, b);
			case "carpma" -> carpma(p, b, d.degisik[yuva] != null);
			case "tutusturma" -> tutusturma(p, b);
			case "iyilestirme" -> iyilestirme(p, b);
			case "bariyer" -> bariyer(p, b);
			case "hayalet" -> hayalet(p, b);
			case "bitkinlik" -> bitkinlik(p, b);
			case "arindirma" -> arindirma(p);
			case "isinlanma" -> isinlanma(p, yuva);
			case "kar_topu" -> com.kuzencraft.sampiyonlar.mac.AramBuyuleri.karTopu(p, b);
			case "berrak_zihin" -> com.kuzencraft.sampiyonlar.mac.AramBuyuleri.berrakZihin(p, b);
			default -> false;
		};
		if (!oldu) return;
		com.kuzencraft.sampiyonlar.stat.Runler.buyuKullanildi(p, b.get("bekleme").getAsDouble()); // Bulut Pelerini
		com.kuzencraft.sampiyonlar.stat.EsyaPasifleriDestek.sihirdarBuyusuKullanildi(p);
		// Işınlanma'nın beklemesi atılma bitince başlar (LoL)
		if (!id.equals("isinlanma")) {
			d.hazir[yuva] = simdi + Math.round(bekleme(p, id) * 20);
			kitapKullanildi(p, d, yuva); // geçici büyü: yuva asıl büyüye döner
		}
		// Hextech Işınlayıcı: Sıçrama kullanılınca Hexflash da kendi beklemesine girer (wiki)
		if (id.equals("sicrama") && com.kuzencraft.sampiyonlar.stat.Runler.var(p, "hextech_cakma")) {
			d.hexHazir = Math.max(d.hexHazir, simdi + Math.round(hizli(p, buyu("hexflash").get("bekleme").getAsDouble()) * 20));
		}
		if (carpma) {
			if (d.carpmaYuk >= b.get("enFazlaYuk").getAsInt()) d.carpmaSonrakiYuk = simdi + Math.round(hizli(p, b.get("yukSuresi").getAsDouble()) * 20);
			d.carpmaYuk--;
		}
		if (!id.equals("arindirma") && !id.equals("bariyer")) GeriCagir.iptal(p, "büyü");
		gonder(p);
	}

	private static double blok(JsonObject b, String ad) {
		return LolVeri.blok(b.get(ad).getAsDouble());
	}

	private static boolean sicrama(ServerPlayer p, JsonObject b) {
		ServerLevel level = p.level();
		Vec3 once = p.position();
		Vec3 son = Hareket.isinlanDuvarAsar(p, p.getLookAngle(), blok(b, "menzil")); // LoL: ince duvarın ardına geçer
		if (son == null) { // yere bağlı (LoL "grounded"): Sıçrama kullanılamaz, bekleme başlamaz
			p.sendOverlayMessage(Component.translatable("sampiyonlar.kk.yere_bagli"));
			return false;
		}
		level.sendParticles(ParticleTypes.END_ROD, once.x, once.y + 1, once.z, 14, 0.3, 0.6, 0.3, 0.02);
		level.sendParticles(ParticleTypes.END_ROD, son.x, son.y + 1, son.z, 14, 0.3, 0.6, 0.3, 0.02);
		level.playSound(null, son.x, son.y, son.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 1.4F);
		return true;
	}

	private static LivingEntity hedef(ServerPlayer p, double menzil, java.util.function.Predicate<LivingEntity> uygun) {
		LivingEntity e = Hedefleme.nisangahtaki(p, menzil + 1, uygun);
		if (e != null) return e;
		// Nişangahta yoksa menzildeki en yakın uygun hedef (fareyle tıklamanın yerine)
		LivingEntity en = null;
		for (LivingEntity x : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(menzil), uygun::test)) {
			if (Math.max(0, x.distanceTo(p) - x.getBbWidth() / 2) > menzil) continue;
			if (en == null || x.distanceTo(p) < en.distanceTo(p)) en = x;
		}
		return en;
	}

	private static boolean carpma(ServerPlayer p, JsonObject b, boolean kitaptan) {
		// Orman yavrusu evrimi: Serbest Çarpma şampiyonlara da vurur (40 + yavaşlatma); İlkel Çarpma çevreye de
		boolean sampiyona = com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.carpmaSampiyona(p);
		LivingEntity t = hedef(p, blok(b, "menzil"), e -> e.isAlive() && (com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.canavarMi(e)
				|| e instanceof Minyon m && !m.takim().equals(Takimlar.takimi(p)) || sampiyona && dusmanSampiyon(p, e)));
		if (t == null) {
			p.sendOverlayMessage(Component.translatable("sampiyonlar.buyu_mesaj.carpma_yok"));
			return false;
		}
		if (t instanceof ServerPlayer) {
			com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.carpmaSampiyonVur(p, t);
		} else {
			double hasar = com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.carpmaHasari(p);
			if (kitaptan) hasar = com.kuzencraft.sampiyonlar.stat.Runler.kitapCarpmaHasari(p, hasar); // Mühürsüz Büyü Kitabı: 600/600/1000
			Hasar.procHasar(p, t, hasar, Hasar.Tur.GERCEK);
			com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.ilkelCarpma(p, t, hasar);
		}
		ServerLevel level = p.level();
		for (int i = 0; i < 12; i++) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, t.getX(), t.getY() + i * 0.4, t.getZ(), 3, 0.1, 0.1, 0.1, 0.05);
		level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.5F, 1.6F);
		return true;
	}

	private static boolean dusmanSampiyon(ServerPlayer p, LivingEntity e) {
		return e instanceof ServerPlayer s && s != p && Hasar.statlar(s) != null && KitleKontrol.dusmanMi(p, s);
	}

	private static boolean tutusturma(ServerPlayer p, JsonObject b) {
		LivingEntity t = hedef(p, blok(b, "menzil"), e -> dusmanSampiyon(p, e));
		if (t == null) {
			p.sendOverlayMessage(Component.translatable("sampiyonlar.buyu_mesaj.tutusturma_yok"));
			return false;
		}
		tutusturmaUygula(p, t);
		return true;
	}

	/** Tutuşturmayı hedefe uygula: 5 vuruşluk gerçek hasar + iyileşme azaltma (test de kullanır). */
	public static void tutusturmaUygula(ServerPlayer p, LivingEntity t) {
		JsonObject b = buyu("tutusturma");
		double toplam = tutusturmaHasari(seviye(p));
		long simdi = p.level().getGameTime();
		int sure = (int) Math.round(b.get("sure").getAsDouble() * 20);
		YANMALAR.removeIf(y -> y.hedef() == t && y.kaynak().equals(p.getUUID()));
		for (int i = 0; i < 5; i++) YANMALAR.add(new Yanma(p.getUUID(), t, toplam / 5, simdi + i * 21L));
		Statlar ts = Hasar.statlar(t);
		if (ts != null) ts.geciciEkle("iyilesmeAzaltma", "tutusturma", b.get("iyilesmeAzaltma").getAsDouble(), sure, simdi);
		p.level().playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.7F, 1.2F);
	}

	private static boolean iyilestirme(ServerPlayer p, JsonObject b) {
		double miktar = iyilestirmeMiktari(seviye(p));
		LivingEntity dost = Hedefleme.nisangahtaki(p, blok(b, "dostMenzil"), e -> e != p && e instanceof ServerPlayer && KitleKontrol.dostMu(p, e));
		if (dost == null) {
			double enAz = 1;
			for (ServerPlayer d : KitleKontrol.takimArkadaslari(p)) {
				if (d == p || d.distanceTo(p) > blok(b, "dostMenzil")) continue;
				double oran = d.getHealth() / d.getMaxHealth();
				if (oran < enAz) {
					enAz = oran;
					dost = d;
				}
			}
		}
		long simdi = p.level().getGameTime();
		int hizSure = (int) Math.round(b.get("hizSure").getAsDouble() * 20);
		for (LivingEntity e : dost == null ? List.<LivingEntity>of(p) : List.of(p, dost)) {
			Long son = SON_IYILESTIRME.get(e.getUUID());
			double m = son != null && simdi - son < b.get("tekrarSure").getAsDouble() * 20 ? miktar * b.get("tekrarOran").getAsDouble() : miktar;
			SON_IYILESTIRME.put(e.getUUID(), simdi);
			Destek.iyilestir(e, (float) m);
			Statlar st = Hasar.statlar(e);
			if (st != null) st.geciciEkle("hareket", "iyilestirme", b.get("hiz").getAsDouble(), hizSure, simdi);
		}
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.4F, 2.0F);
		return true;
	}

	private static boolean bariyer(ServerPlayer p, JsonObject b) {
		Destek.kalkan(p, (float) bariyerMiktari(seviye(p)), (int) Math.round(b.get("sure").getAsDouble() * 20));
		Gorsel.halka(p.level(), p.position().add(0, 1, 0), 0.9, 20, new DustParticleOptions(0xFFE07A, 1.2F));
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ARMOR_EQUIP_GOLD.value(), SoundSource.PLAYERS, 0.8F, 1.0F);
		return true;
	}

	private static boolean hayalet(ServerPlayer p, JsonObject b) {
		Statlar st = Hasar.statlar(p);
		if (st == null) return false;
		st.geciciEkle("hareket", "hayalet", hayaletHizi(seviye(p)), (int) Math.round(b.get("sure").getAsDouble() * 20), p.level().getGameTime());
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.6F, 1.4F);
		return true;
	}

	private static boolean bitkinlik(ServerPlayer p, JsonObject b) {
		LivingEntity t = hedef(p, blok(b, "menzil"), e -> dusmanSampiyon(p, e));
		if (t == null) {
			p.sendOverlayMessage(Component.translatable("sampiyonlar.buyu_mesaj.bitkinlik_yok"));
			return false;
		}
		bitkinlikUygula(p, t);
		return true;
	}

	/** Bitkinliği hedefe uygula: yavaşlatma + verdiği hasarı azaltma (test de kullanır). */
	public static void bitkinlikUygula(ServerPlayer p, LivingEntity t) {
		JsonObject b = buyu("bitkinlik");
		int sure = (int) Math.round(b.get("sure").getAsDouble() * 20);
		KitleKontrol.yavaslat(t, sure, b.get("yavaslatma").getAsDouble());
		Statlar ts = Hasar.statlar(t);
		if (ts != null) ts.geciciEkle("hasarCikisAzaltma", "bitkinlik", b.get("hasarAzaltma").getAsDouble(), sure, p.level().getGameTime());
		p.level().sendParticles(ParticleTypes.SQUID_INK, t.getX(), t.getY() + 1.5, t.getZ(), 12, 0.3, 0.3, 0.3, 0.01);
		p.level().playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.4F, 1.8F);
	}

	private static boolean arindirma(ServerPlayer p) {
		KitleKontrol.arindir(p);
		// Sihirdar büyüsü etkileri: Tutuşturma'nın yanması ve Bitkinlik kalkar; Tutuşturma'nın iyileşme azaltması kalır (wiki)
		YANMALAR.removeIf(y -> y.hedef() == p);
		Statlar st = Hasar.statlar(p);
		if (st != null) {
			st.geciciKaldir("bitkinlik");
			// LoL: 3 sn %75 sebat; Tenacity sayfası: B grubu, eşya sebatına (A) çarpımsal değil toplanır (Statlar.sebat)
			JsonObject b = buyu("arindirma");
			st.geciciEkle("sebatB", "arindirma", b.get("sebat").getAsDouble(), (int) Math.round(b.get("sebatSure").getAsDouble() * 20),
					p.level().getGameTime());
		}
		p.level().sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1, p.getZ(), 12, 0.4, 0.6, 0.4, 0);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.2F);
		return true;
	}

	// --- Işınlanma ----------------------------------------------------------------------------------------

	/** Işınlanılabilir mi: dost kule, minyon ya da totem (canlı, hedef alınabilir). */
	public static boolean isinlanmaHedefiMi(ServerPlayer p, Entity e) {
		String takim = Takimlar.takimi(p);
		if (takim == null || !(e instanceof LivingEntity l) || !l.isAlive() || Dokunulmazlik.aktif(l)) return false;
		String t = e instanceof com.kuzencraft.sampiyonlar.mac.Kule k ? k.takim()
				: e instanceof Minyon m ? m.takim()
				: e instanceof com.kuzencraft.sampiyonlar.mac.Totem x ? x.takim() : null;
		return takim.equals(t);
	}

	/**
	 * Nişangahtaki Işınlanma hedefi (menzil sınırsız): bakış ışınına en yakın dost kule/minyon/totem. Işına uzaklık en fazla
	 * 1.5 blok; 3000 birimden uzak hedeflerde LoL'deki gibi 400 birim tolerans.
	 */
	public static LivingEntity isinlanmaHedefi(ServerPlayer p) {
		JsonObject b = buyu("isinlanma");
		Vec3 goz = p.getEyePosition(), yon = p.getLookAngle();
		double uzak = blok(b, "uzakHedef"), tolerans = blok(b, "uzakTolerans");
		LivingEntity en = null;
		double enIyi = Double.MAX_VALUE;
		for (Entity e : p.level().getAllEntities()) {
			if (!isinlanmaHedefiMi(p, e)) continue;
			Vec3 fark = e.getBoundingBox().getCenter().subtract(goz);
			double ileri = fark.dot(yon);
			if (ileri <= 0) continue;
			double dik = fark.subtract(yon.scale(ileri)).length() - e.getBbWidth() / 2;
			if (dik > (ileri >= uzak ? tolerans : 1.5)) continue;
			// Işına yakın olan önce; eşitse yakın olan
			double puan = Math.max(0, dik) * 1000 + ileri;
			if (puan < enIyi) {
				enIyi = puan;
				en = (LivingEntity) e;
			}
		}
		return en;
	}

	private static boolean isinlanma(ServerPlayer p, int yuva) {
		if (KitleKontrol.kokluMu(p) || KitleKontrol.susturulduMu(p)) return false;
		// Maçta hedefi her zaman oyuncu haritadan seçer (bekleme tıklanınca başlar): nişangah seçimi menzilsiz olduğu için
		// duvarın ardındaki, bakıştan bloklarca yandaki birime kendiliğinden götürüyordu
		if (HaritaHedefi.haritadan(p) && ServerPlayNetworking.canSend(p, IsinlanmaPayload.TYPE)) {
			ServerPlayNetworking.send(p, new IsinlanmaPayload(yuva, IsinlanmaPayload.EKRAN_AC));
			return false;
		}
		LivingEntity hedef = isinlanmaHedefi(p);
		if (hedef == null) {
			p.sendOverlayMessage(Component.translatable("sampiyonlar.buyu_mesaj.isinlanma_yok"));
			return false;
		}
		isinlanmaBaslat(p, yuva, hedef);
		return true;
	}

	/**
	 * Harita ekranında tıklanan hedefe Işınlanma (istemciden varlık kimliği gelir). Sunucu hepsini yeniden doğrular: yuvada
	 * Işınlanma, bekleme bitmiş, kitle kontrolü yok; hedef dost kule/minyon/totem ve takımın görüşünde (sis).
	 */
	public static void haritadanIsinlan(ServerPlayer p, int yuva, int varlik) {
		if (yuva < 0 || yuva > 1 || !p.isAlive() || p.isSpectator() || AbilityManager.durum(p) == null || com.kuzencraft.sampiyonlar.mac.Izleyiciler.izleyiciMi(p)) return;
		if (!takili(p)[yuva].equals("isinlanma")) return;
		Durum d = durum(p);
		if (d.tp != null || KitleKontrol.bastirildiMi(p) || p.level().getGameTime() < d.hazir[yuva]) return;
		if (KitleKontrol.kokluMu(p) || KitleKontrol.susturulduMu(p)) return;
		Entity e = p.level().getEntity(varlik);
		String takim = Takimlar.takimi(p);
		if (!isinlanmaHedefiMi(p, e) || takim == null || com.kuzencraft.sampiyonlar.mac.Sis.gizliMi(takim, (LivingEntity) e)) {
			p.sendOverlayMessage(Component.translatable("sampiyonlar.buyu_mesaj.isinlanma_olmaz"));
			return;
		}
		isinlanmaBaslat(p, yuva, (LivingEntity) e);
	}

	/** Işınlanma kanalını başlat (test de kullanır; bekleme kontrolü yapmaz). */
	public static void isinlanmaBaslat(ServerPlayer p, int yuva, LivingEntity hedef) {
		Durum d = durum(p);
		int kanal = (int) Math.round(buyu("isinlanma").get("kanal").getAsDouble() * 20);
		d.tp = new Isinlanma(yuva, hedef, p.position(), p.level().getGameTime() + kanal, kanal, d.serbest);
		kilit(p, true);
		GeriCagir.iptal(p, "büyü");
		ServerLevel level = p.level();
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.4F, 1.6F);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.4F, 1.6F);
		gonder(p);
	}

	/** Kanal ve atılma sırasında yerinde tut: hareket ve zıplama kilidi (kitle kontrolden ayrı; Arındırma kaldırmaz). */
	private static void kilit(ServerPlayer p, boolean acik) {
		kilitAyarla(p, Attributes.MOVEMENT_SPEED, TP_HIZ_KILIT, acik);
		kilitAyarla(p, Attributes.JUMP_STRENGTH, TP_ZIPLAMA_KILIT, acik);
	}

	private static void kilitAyarla(ServerPlayer p, Holder<Attribute> attr, Identifier id, boolean acik) {
		AttributeInstance inst = p.getAttribute(attr);
		if (inst == null) return;
		inst.removeModifier(id);
		if (acik) inst.addTransientModifier(new AttributeModifier(id, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}

	/**
	 * Kanal kesildi (ölüm, sersemletme, kökleme, susturma, havaya kalkma, bastırma): tam bekleme. Wiki Channel: başkasının
	 * kestiği kanal beklemeyi iade etmez; Leaguepedia Teleport: kanal kesilirse tam bekleme.
	 */
	private static void isinlanmaKes(ServerPlayer p, Durum d, String sebep) {
		d.hazir[d.tp.yuva] = p.level().getGameTime() + Math.round(bekleme(p, "isinlanma") * 20);
		kitapKullanildi(p, d, d.tp.yuva);
		d.tp = null;
		kilit(p, false);
		p.sendOverlayMessage(Component.translatable("sampiyonlar.buyu_mesaj.isinlanma_kesildi", Component.translatable("sampiyonlar.buyu_mesaj.sebep." + sebep))
				.withStyle(ChatFormatting.GRAY));
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.5F, 1.4F);
		gonder(p);
	}

	/** Atılma süresi (tick): (enFazla − enAz) × mesafe / ölçek + enAz sn, en fazla enFazla. */
	public static int atilmaTick(boolean serbest, double mesafeBlok) {
		JsonObject b = buyu("isinlanma");
		JsonObject a = serbest ? b.getAsJsonObject("serbest").getAsJsonObject("atilma") : b.getAsJsonObject("atilma");
		double enAz = a.get("enAz").getAsDouble(), enFazla = a.get("enFazla").getAsDouble();
		double birim = mesafeBlok * LolVeri.birimBlok();
		return (int) Math.round(Math.min(enFazla, (enFazla - enAz) * birim / a.get("mesafe").getAsDouble() + enAz) * 20);
	}

	private static void isinlanmaTick(ServerPlayer p, Durum d, long simdi) {
		Isinlanma t = d.tp;
		ServerLevel level = p.level();
		if (!p.isAlive() || p.isSpectator()) {
			if (t.atilmaBas < 0) {
				isinlanmaKes(p, d, "oldun");
			} else {
				d.tp = null;
				kilit(p, false);
				Dokunulmazlik.kaldir(p);
			}
			return;
		}
		if (t.hedef.isAlive() && t.hedef.level() == level) t.hedefKonum = t.hedef.position(); // hedef ölürse son yerine (LoL)
		if (t.atilmaBas < 0) {
			String kes = KitleKontrol.bastirildiMi(p) ? "bastirildin" : KitleKontrol.havadaMi(p) ? "havaya_kalktin"
					: KitleKontrol.sersemMi(p) ? "sersemledin" : KitleKontrol.kokluMu(p) ? "koklendin"
					: KitleKontrol.susturulduMu(p) ? "susturuldun" : null;
			if (kes != null) {
				isinlanmaKes(p, d, kes);
				return;
			}
			Vec3 b = t.baslangic;
			if (p.position().distanceToSqr(b.x, p.getY(), b.z) > 0.0025) Hareket.yerlestir(p, new Vec3(b.x, p.getY(), b.z));
			if (simdi % 4 == 0) {
				level.sendParticles(ParticleTypes.PORTAL, p.getX(), p.getY() + 1, p.getZ(), 10, 0.4, 0.8, 0.4, 0.4);
				level.sendParticles(ParticleTypes.PORTAL, t.hedefKonum.x, t.hedefKonum.y + 1, t.hedefKonum.z, 10, 0.4, 0.8, 0.4, 0.4);
			}
			if (simdi < t.kanalBitis) return;
			// Atılma başlar: hedef alınamaz, mesafeye göre 0.5-5 sn (Serbest: 0.5-4)
			t.atilmaBas = simdi;
			t.atilmaDan = p.position();
			int sure = atilmaTick(t.serbest, t.atilmaDan.distanceTo(t.hedefKonum));
			t.atilmaBitis = simdi + sure;
			Dokunulmazlik.ver(p, sure + 1);
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 0.8F);
			gonder(p);
			return;
		}
		// Atılma: düz çizgide, ortası kavisli (araziye takılmasın); varışta hedefin yanında boş yer
		double f = Math.min(1, (simdi - t.atilmaBas) / (double) Math.max(1, t.atilmaBitis - t.atilmaBas));
		if (f < 1) {
			double kavis = Math.sin(Math.PI * f) * Math.min(8, t.atilmaDan.distanceTo(t.hedefKonum) / 6);
			Vec3 v = t.atilmaDan.lerp(t.hedefKonum, f).add(0, kavis, 0);
			Hareket.yerlestir(p, v);
			p.setDeltaMovement(Vec3.ZERO);
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, v.x, v.y + 1, v.z, 4, 0.2, 0.4, 0.2, 0.02);
			return;
		}
		Vec3 son = bosYer(p, t.hedefKonum);
		Hareket.yerlestir(p, son);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
		d.tp = null;
		kilit(p, false);
		Dokunulmazlik.kaldir(p); // varınca hemen hedef alınabilir (bitiş zamanı başka dünyaya taşınmasın)
		d.hazir[t.yuva] = simdi + Math.round(bekleme(p, "isinlanma") * 20);
		kitapKullanildi(p, d, t.yuva);
		if (t.serbest) {
			JsonObject s = buyu("isinlanma").getAsJsonObject("serbest");
			Statlar st = Hasar.statlar(p);
			if (st != null) st.geciciEkle("hareket", "isinlanma", s.get("hiz").getAsDouble(), (int) Math.round(s.get("hizSure").getAsDouble() * 20), simdi);
		}
		com.kuzencraft.sampiyonlar.mac.RolGorevi.isinlanmaVardi(p);
		com.kuzencraft.sampiyonlar.stat.EsyaPasifleriDestek.sihirdarBuyusuKullanildi(p);
		level.sendParticles(ParticleTypes.PORTAL, son.x, son.y + 1, son.z, 30, 0.5, 1, 0.5, 0.6);
		level.playSound(null, son.x, son.y, son.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
		gonder(p);
	}

	/** Hedefin yanında oyuncunun sığdığı ve altı dolu ilk nokta (hedefin içine değil). */
	private static Vec3 bosYer(ServerPlayer p, Vec3 hedef) {
		ServerLevel level = p.level();
		for (double r : new double[] {1.5, 2.5, 3.5}) {
			for (int i = 0; i < 8; i++) {
				double a = i * Math.PI / 4;
				for (double dy : new double[] {0, 1, -1, 2}) {
					Vec3 aday = hedef.add(Math.cos(a) * r, dy, Math.sin(a) * r);
					AABB kutu = p.getDimensions(p.getPose()).makeBoundingBox(aday);
					if (level.noCollision(p, kutu) && !level.noCollision(p, kutu.move(0, -0.6, 0))) return aday;
				}
			}
		}
		return hedef;
	}

	/**
	 * 10:00: Işınlanma → Serbest Işınlanma. LoL: dönüşümde 2 sn bekleme alır; kalan bekleme Serbest'in en uzun
	 * beklemesinden (330) fazlaysa ona iner.
	 */
	private static void serbestOl(ServerPlayer p, Durum d) {
		d.serbest = true;
		String[] s = secili(p);
		JsonObject sb = buyu("isinlanma").getAsJsonObject("serbest");
		long simdi = p.level().getGameTime();
		for (int i = 0; i < 2; i++) {
			if (!s[i].equals("isinlanma")) continue;
			d.hazir[i] = Math.max(d.hazir[i], simdi + Math.round(sb.get("ilkBekleme").getAsDouble() * 20));
			d.hazir[i] = Math.min(d.hazir[i], simdi + Math.round(hizli(p, sb.get("beklemeSv1").getAsDouble()) * 20));
			p.sendSystemMessage(Component.translatable("sampiyonlar.buyu_mesaj.serbest").withStyle(ChatFormatting.LIGHT_PURPLE));
		}
		gonder(p);
	}

	// --- Tick, istemciye ---------------------------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		long simdi = server.overworld().getGameTime();
		for (Iterator<Yanma> it = YANMALAR.iterator(); it.hasNext();) {
			Yanma y = it.next();
			if (simdi < y.zaman()) continue;
			it.remove();
			ServerPlayer p = server.getPlayerList().getPlayer(y.kaynak());
			if (p != null && y.hedef().isAlive()) {
				Hasar.procHasar(p, y.hedef(), y.hasar(), Hasar.Tur.GERCEK);
				p.level().sendParticles(ParticleTypes.FLAME, y.hedef().getX(), y.hedef().getY() + 1, y.hedef().getZ(), 6, 0.3, 0.5, 0.3, 0.01);
			}
		}
		JsonObject c = buyu("carpma");
		for (Map.Entry<UUID, Durum> e : new ArrayList<>(DURUMLAR.entrySet())) {
			Durum d = e.getValue();
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			if (d.carpmaYuk < c.get("enFazlaYuk").getAsInt() && d.carpmaSonrakiYuk >= 0 && simdi >= d.carpmaSonrakiYuk) {
				d.carpmaYuk++;
				double yuk = p != null ? hizli(p, c.get("yukSuresi").getAsDouble()) : c.get("yukSuresi").getAsDouble();
				d.carpmaSonrakiYuk = d.carpmaYuk < c.get("enFazlaYuk").getAsInt() ? simdi + Math.round(yuk * 20) : -1;
			}
			if (p == null) {
				d.tp = null;
				continue;
			}
			if (!d.serbest && serbestZamani(p)) serbestOl(p, d);
			if (d.tp != null) isinlanmaTick(p, d, p.level().getGameTime());
			if (d.hexBas >= 0) hexflashTick(p, d, p.level().getGameTime());
		}
		if (server.getTickCount() % 5 == 0) {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) if (AbilityManager.durum(p) != null) gonder(p);
		}
	}

	public static void gonder(ServerPlayer p) {
		if (!ServerPlayNetworking.canSend(p, BuyuDurumPayload.TYPE)) return;
		String[] s = etkin(p);
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		List<Integer> kalan = new ArrayList<>(), toplam = new ArrayList<>();
		for (int i = 0; i < 2; i++) {
			JsonObject b = buyu(s[i]);
			if (s[i].equals("hexflash")) {
				kalan.add((int) Math.max(0, d.hexHazir - simdi));
				toplam.add((int) Math.round(hizli(p, b.get("bekleme").getAsDouble()) * 20));
				continue;
			}
			long k = d.hazir[i] - simdi;
			if (s[i].equals("carpma") && d.carpmaYuk <= 0) k = Math.max(k, d.carpmaSonrakiYuk - simdi);
			kalan.add((int) Math.max(0, k));
			double sn = s[i].equals("carpma") && d.carpmaYuk <= 0 ? hizli(p, b.get("yukSuresi").getAsDouble()) : bekleme(p, s[i]);
			toplam.add((int) Math.round(sn * 20));
		}
		int kanal = 0, kanalToplam = 0;
		if (d.tp != null && d.tp.atilmaBas < 0) {
			kanal = (int) Math.max(0, d.tp.kanalBitis - simdi);
			kanalToplam = d.tp.kanalTick;
		} else if (d.hexBas >= 0) {
			kanalToplam = (int) Math.round(buyu("hexflash").get("kanal").getAsDouble() * 20);
			kanal = (int) Math.max(0, d.hexBas + kanalToplam - simdi);
		}
		ServerPlayNetworking.send(p, new BuyuDurumPayload(List.of(s[0], s[1]), kalan, toplam, d.carpmaYuk, kanal, kanalToplam, d.serbest));
	}

	// --- Hexflash (Hextech Işınlayıcı rünü) ---------------------------------------------------------------------

	/** Hexflash tuşu: kanal yoksa başlat; kanal en az 1 sn sürdüyse ışınlan, daha erken basıldıysa iptal (10 sn bekleme). */
	private static void hexflash(ServerPlayer p, Durum d, int yuva, JsonObject b, long simdi) {
		if (d.hexBas >= 0) {
			if (simdi - d.hexBas >= Math.round(b.get("enAzKanal").getAsDouble() * 20)) hexflashAtil(p, d, b, simdi);
			else hexflashBitir(p, d, simdi, b.get("savasBekleme").getAsDouble());
			return;
		}
		if (simdi < d.hexHazir) {
			p.sendOverlayMessage(Component.translatable("sampiyonlar.buyu_mesaj.hazir_degil", com.kuzencraft.sampiyonlar.Ceviri.buyuAdi("hexflash"),
					String.format("%.0f", (d.hexHazir - simdi) / 20.0)));
			com.kuzencraft.sampiyonlar.mac.Sesler.arayuz(p, com.kuzencraft.sampiyonlar.mac.ModSesleri.HAZIR_DEGIL, 0.5F, 1.0F);
			return;
		}
		// Yere bağlı, kökte, sersem, havada ya da susturulmuşken kullanılamaz (wiki)
		if (KitleKontrol.sersemMi(p) || KitleKontrol.havadaMi(p) || KitleKontrol.kokluMu(p) || KitleKontrol.susturulduMu(p)
				|| AtilmaEngeli.yereBagliMi(p)) {
			return;
		}
		d.hexBas = simdi;
		d.hexYuva = yuva;
		kilit(p, true); // hareket hızı 0
		GeriCagir.iptal(p, "büyü");
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6F, 1.6F);
		gonder(p);
	}

	private static void hexflashTick(ServerPlayer p, Durum d, long simdi) {
		JsonObject b = buyu("hexflash");
		if (!p.isAlive() || p.isSpectator() || KitleKontrol.sersemMi(p) || KitleKontrol.havadaMi(p) || KitleKontrol.kokluMu(p)
				|| KitleKontrol.susturulduMu(p) || KitleKontrol.bastirildiMi(p)) {
			hexflashBitir(p, d, simdi, b.get("savasBekleme").getAsDouble());
			return;
		}
		if (simdi % 4 == 0) p.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 4, 0.3, 0.5, 0.3, 0.05);
		if (simdi - d.hexBas >= Math.round(b.get("kanal").getAsDouble() * 20)) hexflashAtil(p, d, b, simdi); // kanal doldu: kendiliğinden
	}

	/** Işınlan: menzil kanal süresine göre 200 → 400 birim; varınca 0.25 sn %50 hız; bekleme 20 sn. */
	private static void hexflashAtil(ServerPlayer p, Durum d, JsonObject b, long simdi) {
		double kanal = b.get("kanal").getAsDouble() * 20;
		double t = Math.min(1, (simdi - d.hexBas) / kanal);
		double menzil = b.get("menzilEnAz").getAsDouble() + (b.get("menzilEnCok").getAsDouble() - b.get("menzilEnAz").getAsDouble()) * t;
		d.hexBas = -1;
		kilit(p, false);
		Vec3 once = p.position();
		Vec3 son = Hareket.isinlanDuvarAsar(p, p.getLookAngle(), LolVeri.blok(menzil));
		d.hexHazir = simdi + Math.round(hizli(p, b.get("bekleme").getAsDouble()) * 20);
		if (son != null) {
			Statlar st = Hasar.statlar(p);
			if (st != null) st.geciciEkle("hareket", "hexflash", b.get("hiz").getAsDouble(), (int) Math.round(b.get("hizSure").getAsDouble() * 20), simdi);
			ServerLevel level = p.level();
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, once.x, once.y + 1, once.z, 14, 0.3, 0.6, 0.3, 0.05);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, son.x, son.y + 1, son.z, 14, 0.3, 0.6, 0.3, 0.05);
			level.playSound(null, son.x, son.y, son.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7F, 1.8F);
			com.kuzencraft.sampiyonlar.stat.Runler.buyuKullanildi(p, b.get("bekleme").getAsDouble()); // Bulut Pelerini
		com.kuzencraft.sampiyonlar.stat.EsyaPasifleriDestek.sihirdarBuyusuKullanildi(p);
		}
		gonder(p);
	}

	/** Kanal iptal/kesildi: Hexflash {@code saniye} (10 sn) beklemeye girer. */
	private static void hexflashBitir(ServerPlayer p, Durum d, long simdi, double saniye) {
		d.hexBas = -1;
		kilit(p, false);
		d.hexHazir = Math.max(d.hexHazir, simdi + Math.round(hizli(p, saniye) * 20));
		gonder(p);
	}

	/** Hasar aldı ({@code Runler}): süren Hexflash kanalı kesilir (10 sn bekleme). */
	public static void hexflashKes(ServerPlayer p) {
		Durum d = DURUMLAR.get(p.getUUID());
		if (d != null && d.hexBas >= 0) hexflashBitir(p, d, p.level().getGameTime(), buyu("hexflash").get("savasBekleme").getAsDouble());
	}

	/** Şampiyon savaşına girdi ({@code Runler}): Hexflash 10 sn beklemeye girer (kalanı daha uzunsa o); süren kanal kesilir. */
	public static void hexflashSavas(ServerPlayer p) {
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (d.hexBas >= 0) {
			hexflashBitir(p, d, simdi, buyu("hexflash").get("savasBekleme").getAsDouble());
			return;
		}
		d.hexHazir = Math.max(d.hexHazir, simdi + Math.round(hizli(p, buyu("hexflash").get("savasBekleme").getAsDouble()) * 20));
	}

	/** Testler: Hexflash'ın kalan beklemesi (tick). */
	public static long hexflashKalan(ServerPlayer p) {
		return Math.max(0, durum(p).hexHazir - p.level().getGameTime());
	}

	/** Testler: Hexflash beklemesini sıfırla. */
	public static void hexflashHazirla(ServerPlayer p) {
		durum(p).hexHazir = 0;
	}

	/** Testler: Hexflash kanalı sürüyor mu? */
	public static boolean hexflashKanalda(ServerPlayer p) {
		Durum d = DURUMLAR.get(p.getUUID());
		return d != null && d.hexBas >= 0;
	}

	/** Seçim değişince oyuncuya bilgi. */
	public static void bildir(ServerPlayer p) {
		String[] s = secili(p);
		p.sendSystemMessage(Component.translatable("sampiyonlar.buyu_mesaj.secili", com.kuzencraft.sampiyonlar.Ceviri.buyuAdi(s[0]), com.kuzencraft.sampiyonlar.Ceviri.buyuAdi(s[1]))
				.withStyle(ChatFormatting.AQUA));
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}): süren tutuşturma yanmaları biter. */
	public static void yanmalariTemizle() {
		YANMALAR.clear();
	}
}
