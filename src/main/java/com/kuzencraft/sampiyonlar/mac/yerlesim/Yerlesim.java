package com.kuzencraft.sampiyonlar.mac.yerlesim;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.KomutDili;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.HaritaOnarim;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.KalipAcPayload;
import com.kuzencraft.sampiyonlar.network.KalipOnayPayload;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Vadi'yi gerçek dünyaya yerleştirme işinin sunucu girişi (Ar-Ge 13 §2-3): komutlar, kalıp onayı ({@link KalipOnayPayload}),
 * doğrulama, yerleşim kaydı. İnşa ve kaldırma {@link Insaci}'de, yedek {@link Yedek}'te.
 * <p>
 * Komutlar (hepsi op): {@code /vadi yerlestir} (kalıp önizlemesi), {@code /vadi yerlestir <konum>} (önizlemesiz: bilgi + sohbette
 * tıklanır [Onayla] [İptal]), {@code /vadi yerlestir <konum> onay}, {@code /vadi yerlestir iptal}, {@code /vadi yerlesim durum},
 * {@code /vadi yerlesim kaldir [onay]}. {@code <konum>} = Vadi'nin merkezi, zemini o noktanın hizasında (ayak hizası; {@code ~ ~ ~}
 * = durduğun yer): köken = konum − (haritanın çerçevesinin ortası x, zemini, ortası z) ({@link #merkezden}). Yerleşim seçili haritayla
 * olur (SR ya da köprü haritası ARAM; {@link VadiYerlesimi#harita}); bir anda tek yerleşim.
 * <p>
 * Kayıt: {@code <dünya>/mineleague/yerlesim/yerlesim.json} (tek yerleşim; yedeği aynı klasörde). Yerleştirme ayrı boyut
 * kurulumunu silmez; etkin kurulum = son kurulan ({@link #etkin}): yerleşim bitince {@link #kaydet} maçı oraya bağlar,
 * {@code /vadi kur onay} ayrı boyutu yeniden etkin yapar. Kaldırınca yerleşimden önceki Vadi noktaları geri yazılır.
 */
public final class Yerlesim {
	/** Varsayılan haritada Vadi'nin merkezi (yerel, alanın ortası); genel hâli {@link #merkezX}. */
	public static final int MERKEZ_X = (VadiYerlesimi.YEREL_ALAN.minX() + VadiYerlesimi.YEREL_ALAN.maxX()) / 2;
	public static final int MERKEZ_Z = (VadiYerlesimi.YEREL_ALAN.minZ() + VadiYerlesimi.YEREL_ALAN.maxZ()) / 2;

	/** Haritanın merkezi (yerel, çerçevenin ortası). */
	public static int merkezX(com.kuzencraft.sampiyonlar.mac.HaritaTanimi t) {
		return (t.cerceve().minX() + t.cerceve().maxX()) / 2;
	}

	public static int merkezZ(com.kuzencraft.sampiyonlar.mac.HaritaTanimi t) {
		return (t.cerceve().minZ() + t.cerceve().maxZ()) / 2;
	}

	public static final String DURUM_INSA = "insa", DURUM_TAMAM = "tamam", DURUM_KALDIRMA = "kaldirma";

	/** Yerleşim kaydı (json). */
	public static final class Kayit {
		public String dunya;
		public int kx, ky, kz;
		/**
		 * {@link #DURUM_INSA}: inşa sürüyor ya da yarıda kaldı; {@link #DURUM_TAMAM}: kurulu; {@link #DURUM_KALDIRMA}: kaldırma
		 * sürüyor ya da yarıda kaldı. Tamam olmayan kayıt açılışta bildirilir ({@link #acilisDenetimi}).
		 */
		public String durum;
		/** Yerleşimin haritası ({@link VadiYerlesimi#harita}; null = varsayılan, eski kayıtlar). */
		public String harita;
		/** Yerleşimden önceki {@code sampiyonlar_vadi.json} (kaldırınca geri yazılır). */
		public String oncekiNoktalar;
		public long yedekBayt;

		public VadiYerlesimi yerlesim() {
			return new VadiYerlesimi(dunya, kx, ky, kz, harita);
		}
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Kayit onbellek;
	private static Path onbellekDosya;
	/** yerlesim.json var ama okunamadı: kayıt yok sayılmaz (yeni yerleşim eskisinin yedeğini ezmesin). */
	private static boolean kayitBozuk;
	/** Açılışta bulunan yarım iş ({@link #DURUM_INSA} / {@link #DURUM_KALDIRMA}; yoksa null): yetkili girişte bildirilir. */
	public static volatile String yarimIs;

	private Yerlesim() {}

	/** Mod açılışında (kayıtlar donmadan): inşacının bilet türü kaydolsun; açılış ve giriş bildirimleri. */
	public static void init() {
		Sampiyonlar.LOGGER.debug("Yerlesim: bilet {}", Insaci.BILET);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(Yerlesim::acilisDenetimi);
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler, gonderici, server) -> {
			ServerPlayer p = handler.getPlayer();
			if (yarimIs == null || Insaci.calisiyor() || p instanceof net.fabricmc.fabric.api.entity.FakePlayer || !yetkili(p)) return;
			Component c = yarimMesaji(server, KomutDili.dil(p));
			if (c != null) p.sendSystemMessage(c);
		});
	}

	/**
	 * Sunucu açılınca (F15): kayıt tamam değilse (inşa ya da kaldırma sunucu kapanırken / çökünce yarıda kaldı) konsola
	 * uyarı; yetkili oyunculara girişte tıklanır kaldırma satırı. Otomatik sürdürme yok: yarım iş kaldırılıp yeniden kurulur.
	 */
	public static void acilisDenetimi(MinecraftServer server) {
		Kayit k = kayit(server);
		yarimIs = k != null && !DURUM_TAMAM.equals(k.durum) ? (DURUM_KALDIRMA.equals(k.durum) ? DURUM_KALDIRMA : DURUM_INSA) : null;
		if (kayitBozuk) Sampiyonlar.LOGGER.warn("Vadi yerleşimi: yerlesim.json okunamadı ({}); yeni yerleştirme kapalı, dosyayı düzelt ya da sil",
				klasor(server).resolve("yerlesim.json"));
		if (yarimIs == null) return;
		Sampiyonlar.LOGGER.warn("Vadi yerleşimi yarıda kaldı ({}): {}, merkez {}; yedekle geri almak için /vadi yerlesim kaldir onay",
				DURUM_KALDIRMA.equals(yarimIs) ? "kaldırma" : "inşa", k.dunya, konumYazi(merkez(k.yerlesim())));
	}

	/** Yarım işin bildirimi (tıklanır [Kaldır] düğmesiyle); yarım iş yoksa null. */
	public static MutableComponent yarimMesaji(MinecraftServer server, String dil) {
		Kayit k = kayit(server);
		if (yarimIs == null || k == null || DURUM_TAMAM.equals(k.durum)) return null;
		String anahtar = DURUM_KALDIRMA.equals(yarimIs) ? "sampiyonlar.yerlesim.yarim_kaldirma" : "sampiyonlar.yerlesim.yarim_insa";
		MutableComponent c = Component.translatable(anahtar, k.dunya, konumYazi(merkez(k.yerlesim()))).withStyle(ChatFormatting.GOLD);
		return c.append(" ").append(dugme("sampiyonlar.yerlesim.kaldir_dugme", komut(dil, "vadi yerlesim kaldir", null), ChatFormatting.RED));
	}

	// --- Kayıt ---------------------------------------------------------------------------------------------------------

	public static Path klasor(MinecraftServer server) {
		return server.getWorldPath(LevelResource.ROOT).resolve("mineleague").resolve("yerlesim");
	}

	static Path yedekKlasoru(MinecraftServer server) {
		return klasor(server).resolve(Yedek.KLASOR);
	}

	/** Dünyadaki yerleşim kaydı (yoksa null). */
	public static Kayit kayit(MinecraftServer server) {
		Path dosya = klasor(server).resolve("yerlesim.json");
		if (!dosya.equals(onbellekDosya)) {
			onbellekDosya = dosya;
			onbellek = null;
			kayitBozuk = false;
			if (Files.exists(dosya)) {
				try (Reader r = Files.newBufferedReader(dosya, StandardCharsets.UTF_8)) {
					onbellek = GSON.fromJson(r, Kayit.class);
					if (onbellek == null || onbellek.dunya == null) throw new IOException("boş kayıt");
				} catch (IOException | RuntimeException e) {
					Sampiyonlar.LOGGER.error("yerlesim.json okunamadı", e);
					onbellek = null;
					kayitBozuk = true;
				}
			}
		}
		return onbellek;
	}

	/** Kayıt dosyası var ama okunamadı mı ({@link #kayit} sonrası)? */
	public static boolean kayitBozuk(MinecraftServer server) {
		kayit(server);
		return kayitBozuk;
	}

	/** Kaydı yazar: geçici dosya + taşıma (F15: yazarken çökme yarım json bırakmaz). */
	static void kayitYaz(MinecraftServer server, Kayit k) {
		Path dosya = klasor(server).resolve("yerlesim.json");
		onbellekDosya = dosya;
		onbellek = k;
		kayitBozuk = false;
		try {
			if (k == null) {
				Files.deleteIfExists(dosya);
				return;
			}
			Files.createDirectories(dosya.getParent());
			Path gecici = dosya.resolveSibling("yerlesim.json.tmp");
			try (Writer w = Files.newBufferedWriter(gecici, StandardCharsets.UTF_8)) {
				GSON.toJson(k, w);
			}
			Yedek.tasi(gecici, dosya);
		} catch (IOException e) {
			Sampiyonlar.LOGGER.error("yerlesim.json yazılamadı", e);
		}
	}

	/**
	 * Etkin Vadi kurulumu: kurulu yerleşim maç noktalarının boyutundaysa o; noktalar Vadi boyutundaysa {@link VadiYerlesimi#AYRI_BOYUT};
	 * ikisi de değilse null (ana dünyaya elle kurulmuş eski harita, özgün harita ya da hiç kurulum yok).
	 */
	public static VadiYerlesimi etkin(MinecraftServer server) {
		return VadiNoktalari.alanYerlesimi(server);
	}

	public static ServerLevel seviye(MinecraftServer server, VadiYerlesimi yer) {
		Identifier id = Identifier.tryParse(yer.dunya());
		return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
	}

	/**
	 * Yerleşimi etkin kurulum yapar: maç noktaları (hazır haritanın yerel ölçümleri) yerleşimin dünyasına ve kökenine bağlanır;
	 * {@link VadiNoktalari#kaydet} {@link VadiAlani}'yi ve istemcilerin alan paketini de günceller.
	 */
	public static void kaydet(MinecraftServer server, VadiYerlesimi yer) {
		VadiNoktalari n = VadiNoktalari.vadiHaritasi();
		n.yerlesimAyarla(yer);
		VadiNoktalari.kaydet(server, n);
	}

	static void kurmaBitti(MinecraftServer server, VadiYerlesimi yer, long yedekBayt) {
		Kayit k = kayit(server);
		if (k == null) k = yeniKayit(server, yer);
		k.durum = DURUM_TAMAM;
		yarimIs = null;
		k.yedekBayt = yedekBayt;
		kayitYaz(server, k);
		kaydet(server, yer);
	}

	static void kaldirmaBitti(MinecraftServer server) {
		Kayit k = kayit(server);
		if (k != null && k.yerlesim().equals(etkin(server))) {
			// Yerleşimden önceki noktalar (ayrı boyut, eski ana dünya haritası ya da hiç)
			VadiNoktalari n = null;
			try {
				if (k.oncekiNoktalar != null) n = GSON.fromJson(k.oncekiNoktalar, VadiNoktalari.class);
			} catch (RuntimeException e) {
				Sampiyonlar.LOGGER.error("Yerlesim: önceki noktalar okunamadı", e);
			}
			VadiNoktalari.kaydet(server, n != null ? n : new VadiNoktalari());
		}
		kayitYaz(server, null);
		yarimIs = null;
		// Yüzlerce dosyayı silmek bir tick'i uzatıyordu (Windows'ta ~100 ms): klasör hemen yeniden adlandırılır, arka planda silinir
		Path yedek = yedekKlasoru(server);
		try {
			if (Files.exists(yedek)) {
				Path cop = yedek.resolveSibling(Yedek.KLASOR + "_silinecek_" + System.currentTimeMillis());
				Files.move(yedek, cop);
				net.minecraft.util.Util.ioPool().execute(() -> {
					try {
						Yedek.sil(cop);
					} catch (IOException e) {
						Sampiyonlar.LOGGER.error("Yerlesim: eski yedek silinemedi", e);
					}
				});
			}
		} catch (IOException e) {
			Sampiyonlar.LOGGER.error("Yerlesim: yedek silinemedi", e);
		}
	}

	private static Kayit yeniKayit(MinecraftServer server, VadiYerlesimi yer) {
		Kayit k = new Kayit();
		k.dunya = yer.dunya();
		k.kx = yer.kx();
		k.ky = yer.ky();
		k.kz = yer.kz();
		k.harita = yer.harita();
		k.durum = DURUM_INSA;
		k.oncekiNoktalar = GSON.toJson(VadiNoktalari.get(server));
		return k;
	}

	// --- Yardımcılar -------------------------------------------------------------------------------------------------------

	public static boolean yetkili(ServerPlayer p) {
		return Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(p.createCommandSourceStack());
	}

	/** Konum (Vadi'nin merkezi, zemin hizası) → seçili haritanın yerleşimi. */
	public static VadiYerlesimi merkezden(ServerLevel level, BlockPos merkez) {
		var t = com.kuzencraft.sampiyonlar.mac.HaritaTanimi.hazir();
		return new VadiYerlesimi(level.dimension().identifier().toString(), merkez.getX() - merkezX(t), merkez.getY() - t.zemin(),
				merkez.getZ() - merkezZ(t), VadiYerlesimi.kimlik(t));
	}

	public static BlockPos merkez(VadiYerlesimi yer) {
		var t = yer.tanim();
		return new BlockPos(yer.kx() + merkezX(t), yer.ky() + t.zemin(), yer.kz() + merkezZ(t));
	}

	static String boyutYazi(long bayt) {
		return bayt >= 1_000_000 ? String.format(Locale.ROOT, "%.1f MB", bayt / 1e6) : String.format(Locale.ROOT, "%.0f KB", bayt / 1e3);
	}

	private static String konumYazi(BlockPos p) {
		return p.getX() + " " + p.getY() + " " + p.getZ();
	}

	/** Türkçe yolun ({@code "vadi yerlestir onay"}) alıcının dilindeki hâli, {@code araya} ikinci kelimeden sonra (koordinat). */
	private static String komut(String dil, String turkceYol, String araya) {
		String[] p = KomutDili.yol(dil, turkceYol).split(" ");
		StringBuilder sb = new StringBuilder("/");
		for (int i = 0; i < p.length; i++) {
			if (i > 0) sb.append(' ');
			sb.append(p[i]);
			if (i == 1 && araya != null) sb.append(' ').append(araya);
		}
		return sb.toString();
	}

	private static MutableComponent dugme(String anahtar, String komut, ChatFormatting renk) {
		return Component.translatable(anahtar).withStyle(st -> st.withColor(renk).withBold(true)
				.withClickEvent(new ClickEvent.RunCommand(komut)).withHoverEvent(new HoverEvent.ShowText(Component.literal(komut))));
	}

	// --- Doğrulama -----------------------------------------------------------------------------------------------------

	/** @return hata kodu ({@link Ceviri#kod}) ya da null */
	public static String dogrula(MinecraftServer server, ServerLevel level, VadiYerlesimi yer, ServerPlayer haric) {
		if (Mac.asama() != Mac.Asama.BEKLEME) return Ceviri.kod("sampiyonlar.yerlesim.macta");
		if (Insaci.calisiyor()) return Ceviri.kod("sampiyonlar.yerlesim.suruyor", (int) (Insaci.ilerleme() * 100));
		if (VadiHaritasi.kuruluyor() || HaritaOnarim.suruyor()) return Ceviri.kod("sampiyonlar.yerlesim.baska_is");
		String secim = com.kuzencraft.sampiyonlar.mac.HaritaSecimi.yerlesimHatasi(server);
		if (secim != null) return secim;
		if (!com.kuzencraft.sampiyonlar.mac.HaritaTanimi.tanimli()) return Ceviri.kod("sampiyonlar.vadi.hazir_yok");
		if (!VadiHaritasi.var()) return Ceviri.kod("sampiyonlar.yerlesim.paket_yok");
		if (level.dimension() == VadiBoyutu.ANAHTAR) return Ceviri.kod("sampiyonlar.yerlesim.vadi_boyutu");
		Kayit k = kayit(server);
		if (k == null && kayitBozuk) return Ceviri.kod("sampiyonlar.yerlesim.kayit_bozuk", klasor(server).resolve("yerlesim.json").toString());
		if (k != null) return Ceviri.kod("sampiyonlar.yerlesim.zaten_var", k.dunya, konumYazi(merkez(k.yerlesim())),
				komut(haric != null ? KomutDili.dil(haric) : KomutDili.VARSAYILAN_DIL, "vadi yerlesim kaldir", null));
		// Paketin yazılan y aralığı (ky + çerçevenin tabanı … tepesi; SR ky … ky+31) dünyanın içinde (C: KalipAraziTest dünyanın
		// dibine sıkıştırır: ky = minY olabilir)
		BoundingBox c = yer.yerelAlan();
		int enAz = level.getMinY() - c.minY() + yer.zemin(), enCok = level.getMaxY() - c.maxY() + yer.zemin();
		int zemin = yer.ky() + yer.zemin();
		if (zemin < enAz || zemin > enCok) return Ceviri.kod("sampiyonlar.yerlesim.yukseklik", enAz, enCok);
		BoundingBox a = yer.alan().inflatedBy(Insaci.YAMAC_EN_COK, 0, Insaci.YAMAC_EN_COK);
		var sinir = level.getWorldBorder();
		if (!sinir.isWithinBounds(a.minX(), a.minZ()) || !sinir.isWithinBounds(a.maxX() + 1, a.maxZ() + 1)
				|| !sinir.isWithinBounds(a.minX(), a.maxZ() + 1) || !sinir.isWithinBounds(a.maxX() + 1, a.minZ())) {
			return Ceviri.kod("sampiyonlar.yerlesim.sinir");
		}
		List<String> icerde = new ArrayList<>();
		for (ServerPlayer p : level.players()) {
			if (p == haric || p.isSpectator()) continue;
			if (p.getX() >= a.minX() && p.getX() <= a.maxX() + 1 && p.getZ() >= a.minZ() && p.getZ() <= a.maxZ() + 1) icerde.add(p.getGameProfile().name());
		}
		if (!icerde.isEmpty()) return Ceviri.kod("sampiyonlar.yerlesim.oyuncu_var", String.join(", ", icerde));
		return null;
	}

	// --- Komutlar ------------------------------------------------------------------------------------------------------

	private static int hata(CommandSourceStack src, String kod) {
		src.sendFailure(Ceviri.coz(kod));
		return 0;
	}

	/** {@code /vadi yerlestir}: oyuncunun istemcisinde kalıp (önizleme) modunu açar. */
	public static int kalipAc(CommandSourceStack src) {
		ServerPlayer p = src.getPlayer();
		String dil = KomutDili.dil(src);
		if (p == null) return hata(src, Ceviri.kod("sampiyonlar.yerlesim.oyuncu_gerekli", komut(dil, "vadi yerlestir onay", "x y z")));
		String secim = com.kuzencraft.sampiyonlar.mac.HaritaSecimi.yerlesimHatasi(src.getServer());
		if (secim != null) return hata(src, secim);
		if (!ServerPlayNetworking.canSend(p, KalipAcPayload.TYPE)) {
			return hata(src, Ceviri.kod("sampiyonlar.yerlesim.kalip_yok", komut(dil, "vadi yerlestir", "~ ~ ~")));
		}
		ServerPlayNetworking.send(p, new KalipAcPayload(true, java.util.Objects.requireNonNullElse(VadiYerlesimi.kimlik(com.kuzencraft.sampiyonlar.mac.HaritaTanimi.hazir()), "")));
		src.sendSuccess(() -> Component.translatable("sampiyonlar.yerlesim.kalip_acildi"), false);
		return 1;
	}

	/** {@code /vadi yerlestir iptal}: kalıbı kapatır. */
	public static int iptal(CommandSourceStack src) {
		ServerPlayer p = src.getPlayer();
		if (p != null && ServerPlayNetworking.canSend(p, KalipAcPayload.TYPE)) ServerPlayNetworking.send(p, new KalipAcPayload(false, ""));
		src.sendSuccess(() -> Component.translatable("sampiyonlar.yerlesim.iptal"), false);
		return 1;
	}

	/** {@code /vadi yerlestir <konum>}: doğrular, ne olacağını anlatır ve son onayı sorar. */
	public static int sor(CommandSourceStack src, BlockPos merkez) {
		ServerLevel level = src.getLevel();
		return sor(src, level, merkezden(level, merkez));
	}

	private static int sor(CommandSourceStack src, ServerLevel level, VadiYerlesimi yer) {
		String hata = dogrula(src.getServer(), level, yer, src.getPlayer());
		if (hata != null) return hata(src, hata);
		String dil = KomutDili.dil(src);
		BlockPos m = merkez(yer);
		BoundingBox a = yer.alan();
		String onay = komut(dil, "vadi yerlestir onay", konumYazi(m)), iptal = komut(dil, "vadi yerlestir iptal", null);
		MutableComponent c = Component.translatable("sampiyonlar.yerlesim.sor", yer.dunya(), konumYazi(m), a.getXSpan(), a.getZSpan(),
				a.minX() + " " + a.minZ(), a.maxX() + " " + a.maxZ(), Insaci.YAMAC_EN_AZ, Insaci.YAMAC_EN_COK,
				komut(dil, "vadi yerlesim kaldir", null));
		c.append(" ").append(dugme("sampiyonlar.yerlesim.onayla", onay, ChatFormatting.GREEN))
				.append(" ").append(dugme("sampiyonlar.yerlesim.vazgec", iptal, ChatFormatting.RED));
		src.sendSuccess(() -> c, false);
		return 1;
	}

	/** {@code /vadi yerlestir <konum> onay}: inşayı başlatır. */
	public static int yerlestir(CommandSourceStack src, BlockPos merkez) {
		MinecraftServer server = src.getServer();
		ServerLevel level = src.getLevel();
		VadiYerlesimi yer = merkezden(level, merkez);
		String hata = dogrula(server, level, yer, src.getPlayer());
		if (hata != null) return hata(src, hata);
		try {
			// Kaydı olmayan eski yedek (F15): silinmez, kenara alınır (kayıt kaybolmuş olabilir; elle geri yüklenebilsin)
			Path eski = yedekKlasoru(server);
			if (!Yedek.dosyalar(eski).isEmpty()) {
				Path kenar = eski.resolveSibling(Yedek.KLASOR + "_eski_" + System.currentTimeMillis());
				Files.move(eski, kenar);
				Sampiyonlar.LOGGER.warn("Yerlesim: kaydı olmayan eski yedek kenara alındı: {}", kenar);
			} else {
				Yedek.sil(eski);
			}
		} catch (IOException e) {
			return hata(src, Ceviri.kod("sampiyonlar.yerlesim.hata", e.getMessage()));
		}
		kayitYaz(server, yeniKayit(server, yer));
		VadiPaketi.hazirla(server);
		ServerPlayer p = src.getPlayer();
		if (p != null && ServerPlayNetworking.canSend(p, KalipAcPayload.TYPE)) ServerPlayNetworking.send(p, new KalipAcPayload(false, ""));
		Insaci.kur(src, level, yer, yedekKlasoru(server));
		src.sendSuccess(() -> Component.translatable("sampiyonlar.yerlesim.basladi", konumYazi(merkez(yer)), yer.dunya()), true);
		return 1;
	}

	/** {@code /vadi yerlesim kaldir}: ne olacağını anlatır ve onay sorar. */
	public static int kaldirSor(CommandSourceStack src) {
		MinecraftServer server = src.getServer();
		String hata = kaldirDogrula(server);
		if (hata != null) return hata(src, hata);
		Kayit k = kayit(server);
		String dil = KomutDili.dil(src);
		MutableComponent c = Component.translatable("sampiyonlar.yerlesim.kaldir_sor", k.dunya, konumYazi(merkez(k.yerlesim())),
				boyutYazi(Yedek.boyut(yedekKlasoru(server))));
		c.append(" ").append(dugme("sampiyonlar.yerlesim.onayla", komut(dil, "vadi yerlesim kaldir onay", null), ChatFormatting.GREEN));
		src.sendSuccess(() -> c, false);
		return 1;
	}

	private static String kaldirDogrula(MinecraftServer server) {
		Kayit k = kayit(server);
		if (k == null && kayitBozuk) return Ceviri.kod("sampiyonlar.yerlesim.kayit_bozuk", klasor(server).resolve("yerlesim.json").toString());
		if (k == null) return Ceviri.kod("sampiyonlar.yerlesim.yok");
		if (Mac.asama() != Mac.Asama.BEKLEME) return Ceviri.kod("sampiyonlar.yerlesim.macta");
		if (Insaci.calisiyor()) return Ceviri.kod("sampiyonlar.yerlesim.suruyor", (int) (Insaci.ilerleme() * 100));
		if (HaritaOnarim.suruyor()) return Ceviri.kod("sampiyonlar.yerlesim.baska_is");
		String secim = com.kuzencraft.sampiyonlar.mac.HaritaSecimi.yerlesimHatasi(server);
		if (secim != null) return secim;
		if (seviye(server, k.yerlesim()) == null) return Ceviri.kod("sampiyonlar.yerlesim.dunya_yok", k.dunya);
		return null;
	}

	/** {@code /vadi yerlesim kaldir onay}: yedeği geri yazmaya başlar. */
	public static int kaldir(CommandSourceStack src) {
		MinecraftServer server = src.getServer();
		String hata = kaldirDogrula(server);
		if (hata != null) return hata(src, hata);
		Kayit k = kayit(server);
		try {
			Insaci.kaldir(src, seviye(server, k.yerlesim()), k.yerlesim(), yedekKlasoru(server));
		} catch (IOException e) {
			return hata(src, Ceviri.kod("sampiyonlar.yerlesim.hata", e.getMessage()));
		}
		k.durum = DURUM_KALDIRMA; // yarıda kalırsa açılışta bildirilir
		kayitYaz(server, k);
		src.sendSuccess(() -> Component.translatable("sampiyonlar.yerlesim.kaldir_basladi", konumYazi(merkez(k.yerlesim()))), true);
		return 1;
	}

	/** {@code /vadi yerlesim durum}. */
	public static int durum(CommandSourceStack src) {
		MinecraftServer server = src.getServer();
		VadiYerlesimi e = etkin(server);
		Kayit k = kayit(server);
		Component etkinYazi = Component.translatable(e == null ? "sampiyonlar.yerlesim.etkin_yok"
				: e.ayriBoyut() ? "sampiyonlar.yerlesim.etkin_ayri" : "sampiyonlar.yerlesim.etkin_yerlesim");
		MutableComponent c;
		if (k == null) c = Component.translatable("sampiyonlar.yerlesim.durum_yok", etkinYazi);
		else c = Component.translatable("sampiyonlar.yerlesim.durum", k.dunya, konumYazi(merkez(k.yerlesim())), k.kx + " " + k.ky + " " + k.kz,
				Component.translatable(DURUM_TAMAM.equals(k.durum) ? "sampiyonlar.yerlesim.durum_tamam"
						: DURUM_KALDIRMA.equals(k.durum) ? "sampiyonlar.yerlesim.durum_kaldirma" : "sampiyonlar.yerlesim.durum_insa"),
				boyutYazi(Yedek.boyut(yedekKlasoru(server))), etkinYazi);
		if (Insaci.calisiyor()) c.append("\n").append(Component.translatable("sampiyonlar.yerlesim.durum_is", (int) (Insaci.ilerleme() * 100)));
		Insaci.Olcum o = Insaci.sonOlcum;
		if (o != null) c.append("\n").append(Component.translatable("sampiyonlar.yerlesim.olcum",
				Component.translatable(o.tur() == Insaci.Tur.KUR ? "sampiyonlar.yerlesim.tur_kur" : "sampiyonlar.yerlesim.tur_kaldir"),
				o.parca(), o.blok(), o.sureMs() / 1000, String.format(Locale.ROOT, "%.1f", o.enUzunTickMs())));
		MutableComponent son = c;
		src.sendSuccess(() -> son, false);
		return 1;
	}

	/** Kalıp önizlemesinde oyuncu yeri onayladı: doğrula, sohbette son onayı sor. */
	public static void kalipOnayi(KalipOnayPayload payload, ServerPlayer oyuncu) {
		if (!yetkili(oyuncu)) {
			Sampiyonlar.LOGGER.warn("Yerlesim: yetkisiz kalıp onayı ({})", oyuncu.getGameProfile().name());
			return;
		}
		ServerLevel level = oyuncu.level();
		BlockPos k = payload.koken();
		sor(oyuncu.createCommandSourceStack(), level, new VadiYerlesimi(level.dimension().identifier().toString(), k.getX(), k.getY(), k.getZ(),
				com.kuzencraft.sampiyonlar.mac.HaritaTanimi.hazir().kimlik()));
	}

	static {
		MacDurumu.sunucuDurunca("Yerlesim", () -> {
			onbellek = null;
			onbellekDosya = null;
			kayitBozuk = false;
			yarimIs = null;
		});
	}
}
